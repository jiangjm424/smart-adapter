package jm.droid.lib.smartadapter.compose.ksp

import com.google.devtools.ksp.getConstructors
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeParameter
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.validate
import java.security.MessageDigest

class SmartComposeRendererProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor {
        return SmartComposeRendererProcessor(
            codeGenerator = environment.codeGenerator,
            logger = environment.logger,
            moduleIdentity = environment.options[MODULE_ID_OPTION],
            modulePath = environment.options[MODULE_PATH_OPTION],
        )
    }

    private companion object {
        const val MODULE_ID_OPTION = "smartadapter.compose.moduleId"
        const val MODULE_PATH_OPTION = "smartadapter.compose.modulePath"
    }
}

private class SmartComposeRendererProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val moduleIdentity: String?,
    private val modulePath: String?,
) : SymbolProcessor {
    private var generated = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        if (generated) return emptyList()
        val symbols = resolver.getSymbolsWithAnnotation(ANNOTATION_NAME).toList()
        val deferred = symbols.filterNot(KSAnnotated::validate)
        if (deferred.isNotEmpty()) return deferred

        val renderers = symbols
            .mapNotNull { validateRenderer(it as? KSClassDeclaration) }
            .sortedBy(RendererDeclaration::name)
        val hasDuplicateModels = validateUniqueModels(renderers)
        if ((renderers.isEmpty() && moduleIdentity == null) || hasDuplicateModels) {
            return emptyList()
        }

        val registrarName = registrarName(renderers)
        generateRegistrar(renderers, registrarName)
        generateMetadata(renderers, registrarName)
        generated = true
        return emptyList()
    }

    private fun validateRenderer(declaration: KSClassDeclaration?): RendererDeclaration? {
        if (declaration == null) {
            logger.error("@SmartComposeRenderer can only annotate classes")
            return null
        }
        val qualifiedName = declaration.qualifiedName?.asString()
        val model = rendererModel(declaration)
        val error = when {
            declaration.classKind != ClassKind.CLASS -> "must annotate a class"
            Modifier.ABSTRACT in declaration.modifiers -> "cannot annotate an abstract class"
            Modifier.PRIVATE in declaration.modifiers -> "cannot annotate a private class"
            Modifier.INNER in declaration.modifiers -> "cannot annotate an inner class"
            declaration.typeParameters.isNotEmpty() -> "cannot annotate a generic class"
            !hasCallableNoArgConstructor(declaration) -> "requires a callable no-arg constructor"
            model == null -> "must extend ComposeItemRenderer with a concrete model type"
            qualifiedName == null -> "requires a qualified class name"
            else -> null
        }
        if (error != null) {
            logger.error("@SmartComposeRenderer $error", declaration)
            return null
        }
        return RendererDeclaration(
            name = requireNotNull(qualifiedName),
            model = requireNotNull(model),
            source = declaration,
        )
    }

    private fun hasCallableNoArgConstructor(declaration: KSClassDeclaration): Boolean {
        return declaration.getConstructors().any { constructor ->
            Modifier.PRIVATE !in constructor.modifiers &&
                Modifier.PROTECTED !in constructor.modifiers &&
                constructor.parameters.all { it.hasDefault }
        }
    }

    private fun rendererModel(declaration: KSClassDeclaration): String? {
        return declaration.superTypes.firstNotNullOfOrNull {
            findRendererModel(it.resolve(), emptyMap())
        }
    }

    private fun findRendererModel(
        type: KSType,
        substitutions: Map<String, KSType>,
    ): String? {
        val declaration = type.declaration as? KSClassDeclaration ?: return null
        val arguments = type.arguments.map { argument ->
            argument.type?.resolve()?.substitute(substitutions)
        }
        if (declaration.qualifiedName?.asString() == RENDERER_NAME) {
            return arguments.firstOrNull()?.declaration?.qualifiedName?.asString()
        }
        val nextSubstitutions = declaration.typeParameters
            .zip(arguments)
            .mapNotNull { (parameter, argument) ->
                argument?.let { parameter.name.asString() to it }
            }
            .toMap()
        return declaration.superTypes.firstNotNullOfOrNull {
            findRendererModel(it.resolve(), nextSubstitutions)
        }
    }

    private fun KSType.substitute(substitutions: Map<String, KSType>): KSType {
        val parameter = declaration as? KSTypeParameter ?: return this
        return substitutions[parameter.name.asString()] ?: this
    }

    private fun validateUniqueModels(renderers: List<RendererDeclaration>): Boolean {
        val conflicts = renderers.groupBy(RendererDeclaration::model).filterValues { it.size > 1 }
        conflicts.forEach { (model, declarations) ->
            val names = declarations.joinToString { it.name }
            declarations.forEach {
                logger.error(
                    "Duplicate @SmartComposeRenderer model $model: $names",
                    it.source,
                )
            }
        }
        return conflicts.isNotEmpty()
    }

    private fun registrarName(renderers: List<RendererDeclaration>): String {
        val identity = moduleIdentity ?: renderers.joinToString("|") { "${it.model}:${it.name}" }
        return "SmartComposeRendererRoot${identity.sha256Suffix()}"
    }

    private fun generateRegistrar(
        renderers: List<RendererDeclaration>,
        registrarName: String,
    ) {
        val files = renderers.mapNotNull { it.source.containingFile }.toTypedArray()
        codeGenerator.createNewFile(
            dependencies = Dependencies(aggregating = true, *files),
            packageName = GENERATED_PACKAGE,
            fileName = registrarName,
        ).bufferedWriter().use { writer ->
            writer.appendLine("package $GENERATED_PACKAGE")
            writer.appendLine()
            writer.appendLine("import jm.droid.lib.smartadapter.compose.SmartComposeRendererRegistrar")
            writer.appendLine("import jm.droid.lib.smartadapter.compose.SmartComposeRendererRegistry")
            writer.appendLine()
            writer.appendLine("public class $registrarName : SmartComposeRendererRegistrar {")
            writer.appendLine("    override fun register(registry: SmartComposeRendererRegistry) {")
            renderers.forEach {
                writer.appendLine(
                    "        registry.registerRenderer(${it.model}::class.java, ${it.name}())",
                )
            }
            writer.appendLine("    }")
            writer.appendLine("}")
        }
    }

    private fun generateMetadata(
        renderers: List<RendererDeclaration>,
        registrarName: String,
    ) {
        val files = renderers.mapNotNull { it.source.containingFile }.toTypedArray()
        codeGenerator.createNewFileByPath(
            dependencies = Dependencies(aggregating = true, *files),
            path = "$METADATA_DIRECTORY/$registrarName",
            extensionName = "properties",
        ).bufferedWriter().use { writer ->
            writer.appendLine("module=${modulePath ?: registrarName}")
            writer.appendLine("registrar=$GENERATED_PACKAGE.$registrarName")
            renderers.forEachIndexed { index, renderer ->
                writer.appendLine("renderer.$index=${renderer.name}")
                writer.appendLine("model.$index=${renderer.model}")
            }
        }
    }

    private data class RendererDeclaration(
        val name: String,
        val model: String,
        val source: KSClassDeclaration,
    )

    private companion object {
        const val ANNOTATION_NAME = "jm.droid.lib.smartadapter.compose.SmartComposeRenderer"
        const val RENDERER_NAME = "jm.droid.lib.smartadapter.compose.ComposeItemRenderer"
        const val GENERATED_PACKAGE = "jm.droid.lib.smartadapter.compose.generated"
        const val METADATA_DIRECTORY = "META-INF/smartadapter-compose/renderers"
    }
}

private fun String.sha256Suffix(): String {
    return MessageDigest.getInstance("SHA-256")
        .digest(toByteArray())
        .take(6)
        .joinToString("") { "%02X".format(it) }
}
