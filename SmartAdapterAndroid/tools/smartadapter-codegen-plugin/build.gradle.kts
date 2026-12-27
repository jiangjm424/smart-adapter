plugins {
    java
    alias(libs.plugins.kotlin)
    alias(libs.plugins.gradle.intellij)
}

fun propertyProvider(key: String) = providers.gradleProperty(key)

group = propertyProvider("pluginGroup").get()
version = propertyProvider("pluginVersion").get()

repositories {
    mavenCentral()
}

dependencies {
    compileOnly(files("lib/wizard-template.jar"))
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    kotlinOptions.jvmTarget = "11"
}

intellij {
    pluginName.set(propertyProvider("pluginName"))
    version.set(propertyProvider("platformVersion"))
    type.set(propertyProvider("platformType"))
    plugins.set(propertyProvider("platformPlugins").map {
        it.split(',').map(String::trim).filter(String::isNotEmpty)
    })
}

tasks {
    wrapper {
        gradleVersion = propertyProvider("gradleVersion").get()
    }

    patchPluginXml {
        version.set(propertyProvider("pluginVersion"))
        sinceBuild.set(propertyProvider("pluginSinceBuild"))
        untilBuild.set(propertyProvider("pluginUntilBuild"))
    }

    buildSearchableOptions {
        enabled = false
    }
}
