pluginManagement {
    includeBuild("smartadapter-gradle-plugin")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// Public modules
include(
    "smartadapter",
    "smartadapter-animation",
    "smartadapter-decoration",
    "smartadapter-interaction",
    "smartadapter-ksp",
    "smartadapter-paging",
    "smartadapter-selection",
    "smartadapter-data-parser",
    "smartadapter-tree",
)

// Private modules
include(
    "app",
    "data-model",
    "server-mock",
)
