package jm.droid.lib.smartadapter.compose.gradle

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

class SmartAdapterComposePlugin : Plugin<Project> {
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
            val functionName = if (application) {
                "registerAllGeneratedComposeRenderers"
            } else {
                "register${moduleName}ComposeRenderers"
            }
            val loaderName = if (application) {
                "AllGeneratedComposeRendererLoader"
            } else {
                "${moduleName}ComposeRendererLoader"
            }
            val generateTask = project.tasks.register<GenerateComposeRendererRegistryTask>(
                "generate${variantNameCapitalized}SmartAdapterComposeRegistry",
            ) {
                if (application) classpath.from(dependencyClasspath)
                includeDependencies.set(application)
                localModule.set(modulePath)
                packageName.set(variant.namespace.map { "$it.smartadapter.generated" })
                this.functionName.set(functionName)
                this.loaderName.set(loaderName)
                outputDirectory.set(
                    project.layout.buildDirectory.dir(
                        "generated/smartadapter/composeRegistry/$variantName/kotlin",
                    ),
                )
            }
            variant.sources.java?.addGeneratedSourceDirectory(
                generateTask,
                GenerateComposeRendererRegistryTask::outputDirectory,
            )

            val verifyTask = if (application) {
                project.tasks.register<VerifyComposeRendererRegistryTask>(
                    "verify${variantNameCapitalized}SmartAdapterComposeRegistry",
                ) {
                    classpath.from(dependencyClasspath)
                    localMetadata.set(
                        project.layout.buildDirectory.dir("generated/ksp/$variantName/resources"),
                    )
                    markerFile.set(
                        project.layout.buildDirectory.file(
                            "intermediates/smartadapter/composeRegistry/$variantName/verified.txt",
                        ),
                    )
                }
            } else {
                null
            }

            project.pluginManager.withPlugin("com.google.devtools.ksp") {
                val localRegistrar =
                    "$KSP_GENERATED_PACKAGE.SmartComposeRendererRoot${moduleId.sha256Suffix()}"
                generateTask.configure {
                    localRegistrarName.set(localRegistrar)
                }
                verifyTask?.configure {
                    dependsOn("ksp${variantNameCapitalized}Kotlin")
                }
            }
            verifyTask?.let { task ->
                project.tasks.matching {
                    it.name == "compile${variantNameCapitalized}Kotlin"
                }.configureEach {
                    dependsOn(task)
                }
            }

            if (application) {
                val generateParserTask =
                    project.tasks.register<GenerateComposeDataParserRegistryTask>(
                        "generate${variantNameCapitalized}SmartAdapterComposeParserRegistry",
                    ) {
                        classpath.from(dependencyClasspath)
                        localModule.set(modulePath)
                        packageName.set(variant.namespace.map { "$it.smartadapter.generated" })
                        outputDirectory.set(
                            project.layout.buildDirectory.dir(
                                "generated/smartadapter/composeParserRegistry/" +
                                    "$variantName/kotlin",
                            ),
                        )
                    }
                variant.sources.java?.addGeneratedSourceDirectory(
                    generateParserTask,
                    GenerateComposeDataParserRegistryTask::outputDirectory,
                )

                val verifyParserTask =
                    project.tasks.register<VerifyComposeDataParserRegistryTask>(
                        "verify${variantNameCapitalized}SmartAdapterComposeParserRegistry",
                    ) {
                        classpath.from(dependencyClasspath)
                        localMetadata.set(
                            project.layout.buildDirectory.dir(
                                "generated/ksp/$variantName/resources",
                            ),
                        )
                        markerFile.set(
                            project.layout.buildDirectory.file(
                                "intermediates/smartadapter/composeParserRegistry/" +
                                    "$variantName/verified.txt",
                            ),
                        )
                }

                project.pluginManager.withPlugin("com.google.devtools.ksp") {
                    val localRegistrar =
                        "$KSP_GENERATED_PACKAGE.SmartComposeParserRoot" +
                            moduleId.sha256Suffix()
                    generateParserTask.configure {
                        localRegistrarName.set(localRegistrar)
                    }
                    verifyParserTask.configure {
                        dependsOn("ksp${variantNameCapitalized}Kotlin")
                    }
                }
                project.tasks.matching {
                    it.name == "compile${variantNameCapitalized}Kotlin"
                }.configureEach {
                    dependsOn(verifyParserTask)
                }
            }
        }
    }
}

abstract class GenerateComposeRendererRegistryTask : DefaultTask() {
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
            RendererMetadataReader.read(classpath.files)
        } else {
            emptyList()
        }
        validateUniqueModels(documents)
        val registrars = buildList {
            addAll(documents.map { Registrar(it.module, it.registrar) })
            localRegistrarName.orNull?.let { add(Registrar(localModule.get(), it)) }
        }.distinctBy(Registrar::name)
            .sortedWith(compareBy(Registrar::module, Registrar::name))
        val outputRoot = outputDirectory.get().asFile
        outputRoot.deleteRecursively()
        val outputFile = outputRoot.resolve(
            packageName.get().replace('.', '/') + "/${loaderName.get()}.kt",
        )
        outputFile.parentFile.mkdirs()
        outputFile.writeText(generatedSource(registrars))
    }

    private fun generatedSource(registrars: List<Registrar>): String {
        return buildString {
            appendLine("package ${packageName.get()}")
            appendLine()
            appendLine("import jm.droid.lib.smartadapter.compose.SmartComposeRendererRegistry")
            appendLine()
            appendLine("public object ${loaderName.get()} {")
            appendLine("    @JvmStatic")
            appendLine("    public fun load(registry: SmartComposeRendererRegistry) {")
            registrars.forEach { registrar ->
                appendLine("        // ${registrar.module.replaceLineBreaks()}")
                appendLine("        ${registrar.name}().register(registry)")
            }
            appendLine("    }")
            appendLine("}")
            appendLine()
            appendLine(
                "public fun <T : SmartComposeRendererRegistry> " +
                    "T.${functionName.get()}(): T =",
            )
            appendLine("    apply { ${loaderName.get()}.load(this) }")
        }
    }
}

abstract class VerifyComposeRendererRegistryTask : DefaultTask() {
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
        validateUniqueModels(RendererMetadataReader.read(inputs))
        val marker = markerFile.get().asFile
        marker.parentFile.mkdirs()
        marker.writeText("verified")
    }
}

abstract class GenerateComposeDataParserRegistryTask : DefaultTask() {
    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    @get:Input
    abstract val localModule: Property<String>

    @get:Input
    @get:Optional
    abstract val localRegistrarName: Property<String>

    @get:Input
    abstract val packageName: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val documents = ParserMetadataReader.read(classpath.files)
        validateUniqueParserTypes(documents)
        val registrars = buildList {
            addAll(documents.map { Registrar(it.module, it.registrar) })
            if (MetadataFiles.contains(classpath.files, DATA_PARSER_CLASS_PATH)) {
                localRegistrarName.orNull?.let { add(Registrar(localModule.get(), it)) }
            }
        }.distinctBy(Registrar::name)
            .sortedWith(compareBy(Registrar::module, Registrar::name))
        val outputRoot = outputDirectory.get().asFile
        outputRoot.deleteRecursively()
        val outputFile = outputRoot.resolve(
            packageName.get().replace('.', '/') + "/AllGeneratedComposeDataParserLoader.kt",
        )
        outputFile.parentFile.mkdirs()
        outputFile.writeText(generatedSource(registrars))
    }

    private fun generatedSource(registrars: List<Registrar>): String {
        if (registrars.isEmpty()) return "package ${packageName.get()}\n"
        return buildString {
            appendLine("package ${packageName.get()}")
            appendLine()
            appendLine(
                "import jm.droid.lib.smartadapter.compose.parser.SmartComposeDataParserRegistry",
            )
            appendLine()
            appendLine("public object AllGeneratedComposeDataParserLoader {")
            appendLine("    @JvmStatic")
            appendLine(
                "    public fun load(builder: SmartComposeDataParserRegistry.Builder) {",
            )
            registrars.forEach { registrar ->
                appendLine("        // ${registrar.module.replaceLineBreaks()}")
                appendLine("        ${registrar.name}().register(builder)")
            }
            appendLine("    }")
            appendLine("}")
            appendLine()
            appendLine(
                "public fun SmartComposeDataParserRegistry.Builder." +
                    "registerAllGeneratedComposeDataParsers(): " +
                    "SmartComposeDataParserRegistry.Builder =",
            )
            appendLine("    apply { AllGeneratedComposeDataParserLoader.load(this) }")
        }
    }
}

abstract class VerifyComposeDataParserRegistryTask : DefaultTask() {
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
        validateUniqueParserTypes(ParserMetadataReader.read(inputs))
        val marker = markerFile.get().asFile
        marker.parentFile.mkdirs()
        marker.writeText("verified")
    }
}

private object RendererMetadataReader {
    fun read(inputs: Collection<File>): List<RendererMetadataDocument> {
        return MetadataFiles.read(inputs, RENDERER_METADATA_DIRECTORY).map { file ->
            val properties = file.properties()
            val module = properties.getProperty("module")
                ?: throw GradleException(
                    "Missing module in SmartAdapter Compose metadata: ${file.origin}",
                )
            val registrar = properties.getProperty("registrar")
                ?: throw GradleException(
                    "Missing registrar in SmartAdapter Compose metadata: ${file.origin}",
                )
            val renderers = properties.indices("model.").map { index ->
                val model = properties.getProperty("model.$index")
                    ?: throw GradleException(
                        "Missing model.$index in SmartAdapter Compose metadata: ${file.origin}",
                    )
                val renderer = properties.getProperty("renderer.$index")
                    ?: throw GradleException(
                        "Missing renderer.$index in SmartAdapter Compose metadata: ${file.origin}",
                    )
                RendererMetadata(model, renderer, module, file.origin)
            }
            RendererMetadataDocument(module, registrar, renderers)
        }
    }
}

private object ParserMetadataReader {
    fun read(inputs: Collection<File>): List<ParserMetadataDocument> {
        return MetadataFiles.read(inputs, PARSER_METADATA_DIRECTORY).map { file ->
            val properties = file.properties()
            val module = properties.getProperty("module")
                ?: throw GradleException(
                    "Missing module in SmartAdapter Compose parser metadata: ${file.origin}",
                )
            val registrar = properties.getProperty("registrar")
                ?: throw GradleException(
                    "Missing registrar in SmartAdapter Compose parser metadata: ${file.origin}",
                )
            val parsers = properties.indices("type.").map { index ->
                val type = properties.getProperty("type.$index")?.toIntOrNull()
                    ?: throw GradleException(
                        "Missing or invalid type.$index in SmartAdapter Compose parser " +
                            "metadata: ${file.origin}",
                    )
                val parser = properties.getProperty("parser.$index")
                    ?: throw GradleException(
                        "Missing parser.$index in SmartAdapter Compose parser metadata: " +
                            file.origin,
                    )
                ParserMetadata(type, parser, module, file.origin)
            }
            ParserMetadataDocument(module, registrar, parsers)
        }
    }
}

private object MetadataFiles {
    fun read(inputs: Collection<File>, directory: String): List<MetadataFile> {
        return inputs.sortedBy(File::getAbsolutePath).flatMap { readInput(it, directory) }
    }

    fun contains(inputs: Collection<File>, path: String): Boolean {
        return inputs.any { input ->
            when {
                input.isDirectory -> input.resolve(path).isFile
                input.extension == "jar" -> ZipFile(input).use { it.getEntry(path) != null }
                else -> false
            }
        }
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
            throw GradleException(
                "Unable to read SmartAdapter Compose metadata from ${file.path}",
                error,
            )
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

private fun validateUniqueModels(documents: List<RendererMetadataDocument>) {
    documents.flatMap(RendererMetadataDocument::renderers)
        .groupBy(RendererMetadata::model)
        .filterValues { it.size > 1 }
        .takeIf(Map<String, List<RendererMetadata>>::isNotEmpty)
        ?.let { conflicts ->
            val message = conflicts.entries.joinToString("\n") { (model, renderers) ->
                buildString {
                    appendLine("Duplicate SmartAdapter Compose renderer model $model:")
                    renderers.forEach { renderer ->
                        appendLine(
                            " - ${renderer.module} -> ${renderer.renderer} (${renderer.origin})",
                        )
                    }
                }.trimEnd()
            }
            throw GradleException(message)
        }
}

private fun validateUniqueParserTypes(documents: List<ParserMetadataDocument>) {
    documents.flatMap(ParserMetadataDocument::parsers)
        .groupBy(ParserMetadata::type)
        .filterValues { it.size > 1 }
        .takeIf(Map<Int, List<ParserMetadata>>::isNotEmpty)
        ?.let { conflicts ->
            val message = conflicts.entries.joinToString("\n") { (type, parsers) ->
                buildString {
                    appendLine("Duplicate SmartAdapter Compose parser type $type:")
                    parsers.forEach { parser ->
                        appendLine(
                            " - ${parser.module} -> ${parser.parser} (${parser.origin})",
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

private data class RendererMetadataDocument(
    val module: String,
    val registrar: String,
    val renderers: List<RendererMetadata>,
)

private data class RendererMetadata(
    val model: String,
    val renderer: String,
    val module: String,
    val origin: String,
)

private data class ParserMetadataDocument(
    val module: String,
    val registrar: String,
    val parsers: List<ParserMetadata>,
)

private data class ParserMetadata(
    val type: Int,
    val parser: String,
    val module: String,
    val origin: String,
)

private data class Registrar(
    val module: String,
    val name: String,
)

private const val MODULE_ID_OPTION = "smartadapter.compose.moduleId"
private const val MODULE_PATH_OPTION = "smartadapter.compose.modulePath"
private const val KSP_GENERATED_PACKAGE = "jm.droid.lib.smartadapter.compose.generated"
private const val RENDERER_METADATA_DIRECTORY = "META-INF/smartadapter-compose/renderers"
private const val PARSER_METADATA_DIRECTORY = "META-INF/smartadapter-compose/parsers"
private const val DATA_PARSER_CLASS_PATH =
    "jm/droid/lib/smartadapter/compose/parser/SmartComposeDataParserRegistry.class"
