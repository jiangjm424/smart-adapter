pluginManagement {
    includeBuild("smartadapter-compose-gradle-plugin")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "SmartAdapterCompose"

include(":smartadapter-compose")
include(":smartadapter-compose-animation")
include(":smartadapter-compose-paging")
include(":smartadapter-compose-selection")
include(":smartadapter-compose-tree")
include(":smartadapter-compose-interaction")
include(":smartadapter-compose-data-parser")
include(":smartadapter-compose-ksp")
include(":sample")
include(":server-mock")
