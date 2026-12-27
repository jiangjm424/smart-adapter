import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar
import java.util.Properties

plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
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

val smartAdapterPluginId = "io.github.jiangjm424.smartadapter.compose"
group = smartAdapterPluginId
version = property("POM_VERSION").toString()

dependencies {
    compileOnly(libs.gradlePlugin.android)
    compileOnly(libs.gradlePlugin.ksp)
}

gradlePlugin {
    isAutomatedPublishing = false
    plugins {
        create("smartAdapterComposeRegistry") {
            id = smartAdapterPluginId
            implementationClass =
                "jm.droid.lib.smartadapter.compose.gradle.SmartAdapterComposePlugin"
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
