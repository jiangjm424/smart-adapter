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

package jm.droid.lib.smartadapter.gradle

import com.android.build.api.variant.AndroidComponentsExtension
import com.google.devtools.ksp.gradle.KspExtension
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.util.Properties
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

class SmartAdapterRegistryPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.withPlugin("com.android.application") {
            configureAndroid(project, application = true)
        }
        project.pluginManager.withPlugin("com.android.library") {
            configureAndroid(project, application = false)
        }
    }

    private fun configureAndroid(project: Project, application: Boolean) {
        val modulePath = project.path
        val moduleId = "${project.rootProject.name}:$modulePath"
        project.pluginManager.withPlugin("com.google.devtools.ksp") {
            project.extensions.configure<KspExtension> {
                arg(MODULE_ID_OPTION, moduleId)
                arg(MODULE_PATH_OPTION, modulePath)
            }
        }

        @Suppress("UNCHECKED_CAST")
        val androidComponents = project.extensions.getByName("androidComponents")
            as AndroidComponentsExtension<*, *, *>
        androidComponents.onVariants { variant ->
            val variantName = variant.name
            val variantNameCapitalized = variantName.replaceFirstChar(Char::uppercaseChar)
            val dependencyClasspath = variant.runtimeConfiguration.incoming.artifactView {
                attributes.attribute(
                    ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE,
                    ArtifactTypeDefinition.JAR_TYPE,
                )
            }.files
            val moduleName = project.name.generatedTypeName()
            val delegateFunctionName = if (application) {
                "registerAllGeneratedDelegates"
            } else {
                "register${moduleName}Delegates"
            }
            val delegateLoaderName = if (application) {
                "AllGeneratedDelegateLoader"
            } else {
                "${moduleName}DelegateLoader"
            }
            val generateDelegateTask = project.tasks.register<GenerateDelegateRegistryTask>(
                "generate${variantNameCapitalized}SmartAdapterDelegateRegistry",
            ) {
                if (application) classpath.from(dependencyClasspath)
                includeDependencies.set(application)
                localModule.set(modulePath)
                packageName.set(variant.namespace.map { "$it.smartadapter.generated" })
                functionName.set(delegateFunctionName)
                loaderName.set(delegateLoaderName)
                outputDirectory.set(
                    project.layout.buildDirectory.dir(
                        "generated/smartadapter/delegateRegistry/$variantName/kotlin",
                    ),
                )
            }
            variant.sources.java?.addGeneratedSourceDirectory(
                generateDelegateTask,
                GenerateDelegateRegistryTask::outputDirectory,
            )

            val verifyDelegateTask = if (application) {
                project.tasks.register<VerifyDelegateRegistryTask>(
                    "verify${variantNameCapitalized}SmartAdapterDelegateRegistry",
                ) {
                    classpath.from(dependencyClasspath)
                    localMetadata.set(
                        project.layout.buildDirectory.dir("generated/ksp/$variantName/resources"),
                    )
                    markerFile.set(
                        project.layout.buildDirectory.file(
                            "intermediates/smartadapter/delegateRegistry/$variantName/verified.txt",
                        ),
                    )
                }
            } else {
                null
            }

            project.pluginManager.withPlugin("com.google.devtools.ksp") {
                val localRegistrar =
                    "$KSP_GENERATED_PACKAGE.SmartAdapterDelegateRoot${moduleId.sha256Suffix()}"
                generateDelegateTask.configure {
                    localRegistrarName.set(localRegistrar)
                }
                verifyDelegateTask?.configure {
                    dependsOn("ksp${variantNameCapitalized}Kotlin")
                }
            }
            verifyDelegateTask?.let { verifyTask ->
                project.tasks.matching {
                    it.name == "compile${variantNameCapitalized}Kotlin"
                }.configureEach {
                    dependsOn(verifyTask)
                }
            }

            if (application) {
                configureParserRegistry(
                    project = project,
                    variantName = variantName,
                    variantNameCapitalized = variantNameCapitalized,
                    dependencyClasspath = dependencyClasspath,
                    addGeneratedSources = { task ->
                        variant.sources.java?.addGeneratedSourceDirectory(
                            task,
                            GenerateParserRegistryTask::outputDirectory,
                        )
                    },
                )
            }
        }
    }

    private fun configureParserRegistry(
        project: Project,
        variantName: String,
        variantNameCapitalized: String,
        dependencyClasspath: FileCollection,
        addGeneratedSources: (org.gradle.api.tasks.TaskProvider<GenerateParserRegistryTask>) -> Unit,
    ) {
        val generateTask = project.tasks.register<GenerateParserRegistryTask>(
            "generate${variantNameCapitalized}SmartAdapterParserRegistry",
        ) {
            classpath.from(dependencyClasspath)
            outputDirectory.set(
                project.layout.buildDirectory.dir(
                    "generated/smartadapter/parserRegistry/$variantName/kotlin",
                ),
            )
        }
        val verifyTask = project.tasks.register<VerifyParserRegistryTask>(
            "verify${variantNameCapitalized}SmartAdapterParserRegistry",
        ) {
            classpath.from(dependencyClasspath)
            localMetadata.set(
                project.layout.buildDirectory.dir("generated/ksp/$variantName/resources"),
            )
            markerFile.set(
                project.layout.buildDirectory.file(
                    "intermediates/smartadapter/parserRegistry/$variantName/verified.txt",
                ),
            )
        }

        addGeneratedSources(generateTask)
        project.pluginManager.withPlugin("com.google.devtools.ksp") {
            val moduleId = "${project.rootProject.name}:${project.path}"
            val localRegistrar =
                "$KSP_GENERATED_PACKAGE.SmartAdapterParserRoot${moduleId.sha256Suffix()}"
            generateTask.configure {
                localRegistrarName.set(localRegistrar)
            }
            verifyTask.configure {
                dependsOn("ksp${variantNameCapitalized}Kotlin")
            }
        }
        project.tasks.matching {
            it.name == "compile${variantNameCapitalized}Kotlin"
        }.configureEach {
            dependsOn(verifyTask)
        }
    }
}

abstract class GenerateParserRegistryTask : DefaultTask() {
    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    @get:Input
    @get:Optional
    abstract val localRegistrarName: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val documents = ParserMetadataReader.read(classpath.files)
        validateUniqueTypes(documents)
        val registrars = buildList {
            addAll(documents.map(ParserMetadataDocument::registrar))
            localRegistrarName.orNull?.let(::add)
        }.distinct().sorted()
        val outputRoot = outputDirectory.get().asFile
        outputRoot.deleteRecursively()
        val outputFile = outputRoot.resolve(PARSER_GENERATED_SOURCE_PATH)
        outputFile.parentFile.mkdirs()
        outputFile.writeText(generatedSource(registrars))
    }

    private fun generatedSource(registrars: List<String>): String {
        return buildString {
            appendLine("package $KSP_GENERATED_PACKAGE")
            appendLine()
            appendLine("import jm.droid.lib.smartadapter.parser.DataParserManager")
            appendLine()
            appendLine("public object GeneratedParserLoader {")
            appendLine("    @JvmStatic")
            appendLine("    public fun load(builder: DataParserManager.Builder) {")
            registrars.forEach { registrar ->
                appendLine("        $registrar().register(builder)")
            }
            appendLine("    }")
            appendLine("}")
            appendLine()
            appendLine("public fun DataParserManager.Builder.registerGeneratedParsers(): DataParserManager.Builder =")
            appendLine("    apply { GeneratedParserLoader.load(this) }")
        }
    }
}

abstract class VerifyParserRegistryTask : DefaultTask() {
    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    @get:InputDirectory
    @get:Optional
    abstract val localMetadata: DirectoryProperty

    @get:OutputFile
    abstract val markerFile: RegularFileProperty

    @TaskAction
    fun verify() {
        val inputs = classpath.files + listOfNotNull(localMetadata.orNull?.asFile)
        validateUniqueTypes(ParserMetadataReader.read(inputs))
        val marker = markerFile.get().asFile
        marker.parentFile.mkdirs()
        marker.writeText("verified")
    }
}

abstract class GenerateDelegateRegistryTask : DefaultTask() {
    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    @get:Input
    abstract val includeDependencies: Property<Boolean>

    @get:Input
    abstract val localModule: Property<String>

    @get:Input
    @get:Optional
    abstract val localRegistrarName: Property<String>

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val functionName: Property<String>

    @get:Input
    abstract val loaderName: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val documents = if (includeDependencies.get()) {
            DelegateMetadataReader.read(classpath.files)
        } else {
            emptyList()
        }
        validateUniqueModels(documents)
        val registrars = buildList {
            addAll(documents.map { DelegateRegistrar(it.module, it.registrar) })
            localRegistrarName.orNull?.let {
                add(DelegateRegistrar(localModule.get(), it))
            }
        }.distinctBy(DelegateRegistrar::registrar)
            .sortedWith(compareBy(DelegateRegistrar::module, DelegateRegistrar::registrar))
        val outputRoot = outputDirectory.get().asFile
        outputRoot.deleteRecursively()
        val outputFile = outputRoot.resolve(
            packageName.get().replace('.', '/') + "/${loaderName.get()}.kt",
        )
        outputFile.parentFile.mkdirs()
        outputFile.writeText(generatedSource(registrars))
    }

    private fun generatedSource(registrars: List<DelegateRegistrar>): String {
        return buildString {
            appendLine("package ${packageName.get()}")
            appendLine()
            appendLine("import jm.droid.lib.smartadapter.SmartAdapterDelegateRegistry")
            appendLine()
            appendLine("public object ${loaderName.get()} {")
            appendLine("    @JvmStatic")
            appendLine("    public fun load(registry: SmartAdapterDelegateRegistry) {")
            registrars.forEach { registrar ->
                appendLine("        // ${registrar.module.replaceLineBreaks()}")
                appendLine("        ${registrar.registrar}().register(registry)")
            }
            appendLine("    }")
            appendLine("}")
            appendLine()
            appendLine(
                "public fun <T : SmartAdapterDelegateRegistry> " +
                    "T.${functionName.get()}(): T =",
            )
            appendLine("    apply { ${loaderName.get()}.load(this) }")
        }
    }
}

abstract class VerifyDelegateRegistryTask : DefaultTask() {
    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    @get:InputDirectory
    @get:Optional
    abstract val localMetadata: DirectoryProperty

    @get:OutputFile
    abstract val markerFile: RegularFileProperty

    @TaskAction
    fun verify() {
        val inputs = classpath.files + listOfNotNull(localMetadata.orNull?.asFile)
        validateUniqueModels(DelegateMetadataReader.read(inputs))
        val marker = markerFile.get().asFile
        marker.parentFile.mkdirs()
        marker.writeText("verified")
    }
}

private object ParserMetadataReader {
    fun read(inputs: Collection<File>): List<ParserMetadataDocument> {
        return MetadataFiles.read(inputs, PARSER_METADATA_DIRECTORY).map { file ->
            val properties = file.properties()
            val registrar = properties.getProperty("registrar")
                ?: throw GradleException(
                    "Missing registrar in SmartAdapter parser metadata: ${file.origin}",
                )
            val parsers = properties.indices("type.").map { index ->
                val type = properties.getProperty("type.$index")?.toIntOrNull()
                    ?: throw GradleException(
                        "Invalid type.$index in SmartAdapter parser metadata: ${file.origin}",
                    )
                val parser = properties.getProperty("parser.$index")
                    ?: throw GradleException(
                        "Missing parser.$index in SmartAdapter parser metadata: ${file.origin}",
                    )
                ParserMetadata(type, parser, file.origin)
            }
            ParserMetadataDocument(registrar, parsers)
        }
    }
}

private object DelegateMetadataReader {
    fun read(inputs: Collection<File>): List<DelegateMetadataDocument> {
        return MetadataFiles.read(inputs, DELEGATE_METADATA_DIRECTORY).map { file ->
            val properties = file.properties()
            val module = properties.getProperty("module")
                ?: throw GradleException(
                    "Missing module in SmartAdapter delegate metadata: ${file.origin}",
                )
            val registrar = properties.getProperty("registrar")
                ?: throw GradleException(
                    "Missing registrar in SmartAdapter delegate metadata: ${file.origin}",
                )
            val delegates = properties.indices("model.").map { index ->
                val model = properties.getProperty("model.$index")
                    ?: throw GradleException(
                        "Missing model.$index in SmartAdapter delegate metadata: ${file.origin}",
                    )
                val delegate = properties.getProperty("delegate.$index")
                    ?: throw GradleException(
                        "Missing delegate.$index in SmartAdapter delegate metadata: ${file.origin}",
                    )
                DelegateMetadata(model, delegate, module, file.origin)
            }
            DelegateMetadataDocument(module, registrar, delegates)
        }
    }
}

private object MetadataFiles {
    fun read(inputs: Collection<File>, directory: String): List<MetadataFile> {
        return inputs.sortedBy(File::getAbsolutePath).flatMap { readInput(it, directory) }
    }

    private fun readInput(input: File, directory: String): List<MetadataFile> {
        return when {
            input.isDirectory -> readDirectory(input, directory)
            input.extension == "jar" -> readZip(input, directory, includeNestedJars = false)
            input.extension == "aar" -> readZip(input, directory, includeNestedJars = true)
            else -> emptyList()
        }
    }

    private fun readDirectory(directory: File, metadataPath: String): List<MetadataFile> {
        val metadataDirectory = directory.resolve(metadataPath)
        if (!metadataDirectory.isDirectory) return emptyList()
        return metadataDirectory.walkTopDown()
            .filter { it.isFile && it.extension == "properties" }
            .map { file ->
                MetadataFile(
                    file.readBytes(),
                    "${directory.path}!/${file.relativeTo(directory).path}",
                )
            }
            .toList()
    }

    private fun readZip(
        file: File,
        directory: String,
        includeNestedJars: Boolean,
    ): List<MetadataFile> {
        return try {
            ZipFile(file).use { zip ->
                buildList {
                    zip.entries().asSequence().forEach { entry ->
                        when {
                            isMetadata(entry.name, directory) -> add(
                                MetadataFile(
                                    zip.getInputStream(entry).readBytes(),
                                    "${file.path}!/${entry.name}",
                                ),
                            )
                            includeNestedJars && entry.name.endsWith(".jar") -> addAll(
                                readNestedJar(
                                    bytes = zip.getInputStream(entry).readBytes(),
                                    origin = "${file.path}!/${entry.name}",
                                    directory = directory,
                                ),
                            )
                        }
                    }
                }
            }
        } catch (error: Exception) {
            throw GradleException("Unable to read SmartAdapter metadata from ${file.path}", error)
        }
    }

    private fun readNestedJar(
        bytes: ByteArray,
        origin: String,
        directory: String,
    ): List<MetadataFile> {
        return ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            buildList {
                var entry = zip.nextEntry
                while (entry != null) {
                    if (isMetadata(entry.name, directory)) {
                        add(MetadataFile(zip.readBytes(), "$origin!/${entry.name}"))
                    }
                    entry = zip.nextEntry
                }
            }
        }
    }

    private fun isMetadata(path: String, directory: String): Boolean {
        return path.startsWith("$directory/") && path.endsWith(".properties")
    }
}

private fun validateUniqueTypes(documents: List<ParserMetadataDocument>) {
    documents.flatMap(ParserMetadataDocument::parsers)
        .groupBy(ParserMetadata::type)
        .filterValues { it.size > 1 }
        .takeIf(Map<Int, List<ParserMetadata>>::isNotEmpty)
        ?.let { conflicts ->
            val message = conflicts.entries.joinToString("\n") { (type, parsers) ->
                buildString {
                    appendLine("Duplicate SmartAdapter parser type $type:")
                    parsers.forEach { parser ->
                        appendLine(" - ${parser.parser} (${parser.origin})")
                    }
                }.trimEnd()
            }
            throw GradleException(message)
        }
}

private fun validateUniqueModels(documents: List<DelegateMetadataDocument>) {
    documents.flatMap(DelegateMetadataDocument::delegates)
        .groupBy(DelegateMetadata::model)
        .filterValues { it.size > 1 }
        .takeIf(Map<String, List<DelegateMetadata>>::isNotEmpty)
        ?.let { conflicts ->
            val message = conflicts.entries.joinToString("\n") { (model, delegates) ->
                buildString {
                    appendLine("Duplicate SmartAdapter delegate model $model:")
                    delegates.forEach { delegate ->
                        appendLine(
                            " - ${delegate.module} -> ${delegate.delegate} (${delegate.origin})",
                        )
                    }
                }.trimEnd()
            }
            throw GradleException(message)
        }
}

private fun String.sha256Suffix(): String {
    return MessageDigest.getInstance("SHA-256")
        .digest(toByteArray())
        .take(6)
        .joinToString("") { "%02X".format(it) }
}

private fun String.generatedTypeName(): String {
    val identifier = split(Regex("[^A-Za-z0-9]+"))
        .filter(String::isNotEmpty)
        .joinToString("") { it.replaceFirstChar(Char::uppercaseChar) }
    return if (identifier.firstOrNull()?.isDigit() == true) "Module$identifier" else identifier
}

private fun String.replaceLineBreaks(): String = replace('\n', ' ').replace('\r', ' ')

private fun Properties.indices(prefix: String): List<Int> {
    return stringPropertyNames()
        .mapNotNull { key -> key.removePrefix(prefix).takeIf { key.startsWith(prefix) } }
        .map(String::toInt)
        .sorted()
}

private fun MetadataFile.properties(): Properties {
    return Properties().apply { ByteArrayInputStream(bytes).use(::load) }
}

private data class MetadataFile(
    val bytes: ByteArray,
    val origin: String,
)

private data class ParserMetadataDocument(
    val registrar: String,
    val parsers: List<ParserMetadata>,
)

private data class ParserMetadata(
    val type: Int,
    val parser: String,
    val origin: String,
)

private data class DelegateMetadataDocument(
    val module: String,
    val registrar: String,
    val delegates: List<DelegateMetadata>,
)

private data class DelegateMetadata(
    val model: String,
    val delegate: String,
    val module: String,
    val origin: String,
)

private data class DelegateRegistrar(
    val module: String,
    val registrar: String,
)

private const val MODULE_ID_OPTION = "smartadapter.moduleId"
private const val MODULE_PATH_OPTION = "smartadapter.modulePath"
private const val KSP_GENERATED_PACKAGE = "jm.droid.lib.smartadapter.generated"
private const val PARSER_GENERATED_SOURCE_PATH =
    "jm/droid/lib/smartadapter/generated/GeneratedParserLoader.kt"
private const val PARSER_METADATA_DIRECTORY = "META-INF/smartadapter/parsers"
private const val DELEGATE_METADATA_DIRECTORY = "META-INF/smartadapter/delegates"
