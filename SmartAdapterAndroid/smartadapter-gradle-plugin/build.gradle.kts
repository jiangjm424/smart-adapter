import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar
import java.util.Properties
import org.gradle.kotlin.dsl.mavenPublishing
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
    alias(libs.plugins.dokka)
    alias(libs.plugins.maven.publish.base)
}

val sharedPomProperties = Properties().apply {
    rootDir.resolve("../gradle.properties").inputStream().use(::load)
}
sharedPomProperties.forEach { (name, value) ->
    if (findProperty(name.toString()) == null) {
        extensions.extraProperties.set(name.toString(), value)
    }
}

val smartAdapterPluginId = "io.github.jiangjm424.smartadapter"
group = smartAdapterPluginId
version = property("POM_VERSION").toString()

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

dependencies {
    compileOnly("com.android.tools.build:gradle:8.7.0")
    compileOnly("com.google.devtools.ksp:symbol-processing-gradle-plugin:1.9.24-1.0.20")
}

gradlePlugin {
    isAutomatedPublishing = false
    plugins {
        create("smartAdapterRegistry") {
            id = smartAdapterPluginId
            implementationClass =
                "jm.droid.lib.smartadapter.gradle.SmartAdapterRegistryPlugin"
        }
    }
}

mavenPublishing {
    pomFromGradleProperties()
    publishToMavenCentral()
    if ((findProperty("RELEASE_SIGNING_ENABLED") as String?)?.toBoolean() == true) {
        signAllPublications()
    }
    configure(JavaLibrary(JavadocJar.Javadoc()))
    coordinates(artifactId = "$smartAdapterPluginId.gradle.plugin")
}
