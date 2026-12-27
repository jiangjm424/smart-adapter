/*
 * Copyright 2026 The Jmdroid Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package jm.droid.lib.smartadapter.ksp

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

internal class SmartAdapterDelegateProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor {
        return SmartAdapterDelegateProcessor(
            codeGenerator = environment.codeGenerator,
            logger = environment.logger,
            moduleIdentity = environment.options[MODULE_ID_OPTION],
            modulePath = environment.options[MODULE_PATH_OPTION],
        )
    }

    private companion object {
        const val MODULE_ID_OPTION = "smartadapter.moduleId"
        const val MODULE_PATH_OPTION = "smartadapter.modulePath"
    }
}

private class SmartAdapterDelegateProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val moduleIdentity: String?,
    private val modulePath: String?,
) : SymbolProcessor {
    private var generated = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        if (generated) return emptyList()
        val symbols = resolver
            .getSymbolsWithAnnotation(ANNOTATION_NAME)
            .toList()
        val deferred = symbols.filterNot(KSAnnotated::validate)
        if (deferred.isNotEmpty()) return deferred

        val delegates = symbols
            .mapNotNull { validateDelegate(it as? KSClassDeclaration) }
            .sortedBy(DelegateDeclaration::name)
        validateUniqueModels(delegates)
        val hasDuplicateModels = delegates
            .groupingBy(DelegateDeclaration::model)
            .eachCount()
            .any { it.value > 1 }
        if ((delegates.isEmpty() && moduleIdentity == null) || hasDuplicateModels) {
            return emptyList()
        }

        val registrarName = registrarName(delegates)
        generateRegistrar(delegates, registrarName)
        generateMetadata(delegates, registrarName)
        generated = true
        return emptyList()
    }

    private fun validateDelegate(declaration: KSClassDeclaration?): DelegateDeclaration? {
        if (declaration == null) {
            logger.error("@SmartAdapterDelegate can only annotate classes")
            return null
        }
        val qualifiedName = declaration.qualifiedName?.asString()
        val model = delegateModel(declaration)
        val error = when {
            declaration.classKind != ClassKind.CLASS -> "must annotate a class"
            Modifier.ABSTRACT in declaration.modifiers -> "cannot annotate an abstract class"
            Modifier.PRIVATE in declaration.modifiers -> "cannot annotate a private class"
            Modifier.INNER in declaration.modifiers -> "cannot annotate an inner class"
            declaration.typeParameters.isNotEmpty() -> "cannot annotate a generic class"
            !hasCallableNoArgConstructor(declaration) -> "requires a callable no-arg constructor"
            model == null -> "must extend ItemViewDelegate with a concrete model type"
            qualifiedName == null -> "requires a qualified class name"
            else -> null
        }
        if (error != null) {
            logger.error("@SmartAdapterDelegate $error", declaration)
            return null
        }
        return DelegateDeclaration(
            name = requireNotNull(qualifiedName),
            model = requireNotNull(model),
            source = declaration,
        )
    }

    private fun hasCallableNoArgConstructor(declaration: KSClassDeclaration): Boolean {
        val constructor = declaration.primaryConstructor ?: return true
        if (Modifier.PRIVATE in constructor.modifiers) return false
        return constructor.parameters.all { it.hasDefault }
    }

    private fun delegateModel(declaration: KSClassDeclaration): String? {
        return declaration.superTypes.firstNotNullOfOrNull {
            findDelegateModel(it.resolve(), emptyMap())
        }
    }

    private fun findDelegateModel(
        type: KSType,
        substitutions: Map<String, KSType>,
    ): String? {
        val declaration = type.declaration as? KSClassDeclaration ?: return null
        val arguments = type.arguments.map { argument ->
            argument.type?.resolve()?.substitute(substitutions)
        }
        if (declaration.qualifiedName?.asString() == ITEM_VIEW_DELEGATE_NAME) {
            return arguments.firstOrNull()?.declaration?.qualifiedName?.asString()
        }
        val nextSubstitutions = declaration.typeParameters
            .zip(arguments)
            .mapNotNull { (parameter, argument) ->
                argument?.let { parameter.name.asString() to it }
            }
            .toMap()
        return declaration.superTypes.firstNotNullOfOrNull {
            findDelegateModel(it.resolve(), nextSubstitutions)
        }
    }

    private fun KSType.substitute(substitutions: Map<String, KSType>): KSType {
        val parameter = declaration as? KSTypeParameter ?: return this
        return substitutions[parameter.name.asString()] ?: this
    }

    private fun validateUniqueModels(delegates: List<DelegateDeclaration>) {
        delegates.groupBy(DelegateDeclaration::model)
            .filterValues { it.size > 1 }
            .forEach { (model, conflicts) ->
                val names = conflicts.joinToString { it.name }
                conflicts.forEach {
                    logger.error(
                        "Duplicate @SmartAdapterDelegate model $model: $names",
                        it.source,
                    )
                }
            }
    }

    private fun registrarName(delegates: List<DelegateDeclaration>): String {
        val identity = moduleIdentity ?: delegates.joinToString("|") { "${it.model}:${it.name}" }
        return "SmartAdapterDelegateRoot${identity.delegateSha256Suffix()}"
    }

    private fun generateRegistrar(
        delegates: List<DelegateDeclaration>,
        registrarName: String,
    ) {
        val files = delegates.mapNotNull { it.source.containingFile }.toTypedArray()
        codeGenerator.createNewFile(
            dependencies = Dependencies(aggregating = true, *files),
            packageName = GENERATED_PACKAGE,
            fileName = registrarName,
        ).bufferedWriter().use { writer ->
            writer.appendLine("package $GENERATED_PACKAGE")
            writer.appendLine()
            writer.appendLine("import jm.droid.lib.smartadapter.IDelegateRegistrar")
            writer.appendLine("import jm.droid.lib.smartadapter.SmartAdapterDelegateRegistry")
            writer.appendLine()
            writer.appendLine("public class $registrarName : IDelegateRegistrar {")
            writer.appendLine("    override fun register(registry: SmartAdapterDelegateRegistry) {")
            delegates.forEach {
                writer.appendLine(
                    "        registry.registerDelegate(${it.model}::class.java, ${it.name}())",
                )
            }
            writer.appendLine("    }")
            writer.appendLine("}")
        }
    }

    private fun generateMetadata(
        delegates: List<DelegateDeclaration>,
        registrarName: String,
    ) {
        val files = delegates.mapNotNull { it.source.containingFile }.toTypedArray()
        codeGenerator.createNewFileByPath(
            dependencies = Dependencies(aggregating = true, *files),
            path = "$METADATA_DIRECTORY/$registrarName",
            extensionName = "properties",
        ).bufferedWriter().use { writer ->
            writer.appendLine("module=${modulePath ?: registrarName}")
            writer.appendLine("registrar=$GENERATED_PACKAGE.$registrarName")
            delegates.forEachIndexed { index, delegate ->
                writer.appendLine("delegate.$index=${delegate.name}")
                writer.appendLine("model.$index=${delegate.model}")
            }
        }
    }

    private data class DelegateDeclaration(
        val name: String,
        val model: String,
        val source: KSClassDeclaration,
    )

    private companion object {
        const val ANNOTATION_NAME = "jm.droid.lib.smartadapter.SmartAdapterDelegate"
        const val ITEM_VIEW_DELEGATE_NAME =
            "jm.droid.lib.smartadapter.core.ItemViewDelegate"
        const val GENERATED_PACKAGE = "jm.droid.lib.smartadapter.generated"
        const val METADATA_DIRECTORY = "META-INF/smartadapter/delegates"
    }
}

private fun String.delegateSha256Suffix(): String {
    return MessageDigest.getInstance("SHA-256")
        .digest(toByteArray())
        .take(6)
        .joinToString("") { "%02X".format(it) }
}
