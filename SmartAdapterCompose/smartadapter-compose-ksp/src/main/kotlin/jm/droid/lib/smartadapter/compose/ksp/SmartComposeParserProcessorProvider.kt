package jm.droid.lib.smartadapter.compose.ksp

import com.google.devtools.ksp.getAllSuperTypes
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
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.validate
import java.security.MessageDigest

class SmartComposeParserProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        SmartComposeParserProcessor(
            codeGenerator = environment.codeGenerator,
            logger = environment.logger,
            moduleIdentity = environment.options[MODULE_ID_OPTION],
            modulePath = environment.options[MODULE_PATH_OPTION]
        )

    private companion object {
        const val MODULE_ID_OPTION = "smartadapter.compose.moduleId"
        const val MODULE_PATH_OPTION = "smartadapter.compose.modulePath"
    }
}

private class SmartComposeParserProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val moduleIdentity: String?,
    private val modulePath: String?
) : SymbolProcessor {
    private var generated = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        if (generated) return emptyList()
        if (
            resolver.getClassDeclarationByName(
                resolver.getKSNameFromString(DATA_PARSER_NAME)
            ) == null
        ) {
            generated = true
            return emptyList()
        }
        val symbols = resolver.getSymbolsWithAnnotation(ANNOTATION_NAME).toList()
        val deferred = symbols.filterNot(KSAnnotated::validate)
        if (deferred.isNotEmpty()) return deferred

        val parsers = symbols.mapNotNull { validateParser(it as? KSClassDeclaration) }
        val hasDuplicateTypes = validateUniqueTypes(parsers)
        if ((parsers.isEmpty() && moduleIdentity == null) || hasDuplicateTypes) {
            return emptyList()
        }

        val sortedParsers = parsers.sortedWith(
            compareBy(
                ParserDeclaration::type,
                ParserDeclaration::name
            )
        )
        val registrarName = registrarName(sortedParsers)
        generateRegistrar(sortedParsers, registrarName)
        generateMetadata(sortedParsers, registrarName)
        generated = true
        return emptyList()
    }

    private fun validateParser(declaration: KSClassDeclaration?): ParserDeclaration? {
        if (declaration == null) {
            logger.error("@SmartComposeParser can only annotate classes or objects")
            return null
        }
        val qualifiedName = declaration.qualifiedName?.asString()
        val type = declaration.annotations
            .first {
                it.annotationType.resolve().declaration.qualifiedName?.asString() == ANNOTATION_NAME
            }
            .arguments
            .first { it.name?.asString() == "type" }
            .value as Int
        val error = when {
            declaration.classKind != ClassKind.CLASS && declaration.classKind != ClassKind.OBJECT ->
                "must annotate a class or object"

            Modifier.ABSTRACT in declaration.modifiers -> "cannot annotate an abstract class"

            Modifier.PRIVATE in declaration.modifiers -> "cannot annotate a private class"

            Modifier.INNER in declaration.modifiers -> "cannot annotate an inner class"

            declaration.typeParameters.isNotEmpty() -> "cannot annotate a generic class"

            type <= 0 -> "requires type greater than 0"

            !isDataParser(declaration) -> "must implement SmartComposeDataParser"

            !hasCallableNoArgConstructor(declaration) -> "requires a callable no-arg constructor"

            qualifiedName == null -> "requires a qualified class name"

            else -> null
        }
        if (error != null) {
            logger.error("@SmartComposeParser $error", declaration)
            return null
        }
        return ParserDeclaration(
            type = type,
            name = requireNotNull(qualifiedName),
            objectDeclaration = declaration.classKind == ClassKind.OBJECT,
            source = declaration
        )
    }

    private fun isDataParser(declaration: KSClassDeclaration): Boolean =
        declaration.getAllSuperTypes().any {
            it.declaration.qualifiedName?.asString() == DATA_PARSER_NAME
        }

    private fun hasCallableNoArgConstructor(declaration: KSClassDeclaration): Boolean {
        if (declaration.classKind == ClassKind.OBJECT) return true
        return declaration.getConstructors().any { constructor ->
            Modifier.PRIVATE !in constructor.modifiers && constructor.parameters.all {
                it.hasDefault
            }
        }
    }

    private fun validateUniqueTypes(parsers: List<ParserDeclaration>): Boolean {
        val conflicts = parsers.groupBy(ParserDeclaration::type).filterValues { it.size > 1 }
        conflicts.forEach { (type, declarations) ->
            val names = declarations.joinToString { it.name }
            declarations.forEach {
                logger.error("Duplicate @SmartComposeParser type $type: $names", it.source)
            }
        }
        return conflicts.isNotEmpty()
    }

    private fun registrarName(parsers: List<ParserDeclaration>): String {
        val identity = moduleIdentity ?: parsers.joinToString("|") { "${it.type}:${it.name}" }
        return "SmartComposeParserRoot${identity.parserSha256Suffix()}"
    }

    private fun generateRegistrar(parsers: List<ParserDeclaration>, registrarName: String) {
        val files = parsers.mapNotNull { it.source.containingFile }.toTypedArray()
        codeGenerator.createNewFile(
            dependencies = Dependencies(aggregating = true, *files),
            packageName = GENERATED_PACKAGE,
            fileName = registrarName
        ).bufferedWriter().use { writer ->
            writer.appendLine("package $GENERATED_PACKAGE")
            writer.appendLine()
            writer.appendLine(
                "import jm.droid.lib.smartadapter.compose.parser.SmartComposeDataParserRegistrar"
            )
            writer.appendLine(
                "import jm.droid.lib.smartadapter.compose.parser.SmartComposeDataParserRegistry"
            )
            writer.appendLine()
            writer.appendLine("public class $registrarName : SmartComposeDataParserRegistrar {")
            writer.appendLine(
                "    override fun register(builder: SmartComposeDataParserRegistry.Builder) {"
            )
            parsers.forEach { parser ->
                val parserValue = if (parser.objectDeclaration) parser.name else "${parser.name}()"
                writer.appendLine("        builder.register(${parser.type}, $parserValue)")
            }
            writer.appendLine("    }")
            writer.appendLine("}")
        }
    }

    private fun generateMetadata(parsers: List<ParserDeclaration>, registrarName: String) {
        val files = parsers.mapNotNull { it.source.containingFile }.toTypedArray()
        codeGenerator.createNewFileByPath(
            dependencies = Dependencies(aggregating = true, *files),
            path = "$METADATA_DIRECTORY/$registrarName",
            extensionName = "properties"
        ).bufferedWriter().use { writer ->
            writer.appendLine("module=${modulePath ?: registrarName}")
            writer.appendLine("registrar=$GENERATED_PACKAGE.$registrarName")
            parsers.forEachIndexed { index, parser ->
                writer.appendLine("parser.$index=${parser.name}")
                writer.appendLine("type.$index=${parser.type}")
            }
        }
    }

    private data class ParserDeclaration(
        val type: Int,
        val name: String,
        val objectDeclaration: Boolean,
        val source: KSClassDeclaration
    )

    private companion object {
        const val ANNOTATION_NAME =
            "jm.droid.lib.smartadapter.compose.parser.SmartComposeParser"
        const val DATA_PARSER_NAME =
            "jm.droid.lib.smartadapter.compose.parser.SmartComposeDataParser"
        const val GENERATED_PACKAGE = "jm.droid.lib.smartadapter.compose.generated"
        const val METADATA_DIRECTORY = "META-INF/smartadapter-compose/parsers"
    }
}

private fun String.parserSha256Suffix(): String = MessageDigest.getInstance("SHA-256")
    .digest(toByteArray())
    .take(6)
    .joinToString("") { "%02X".format(it) }
