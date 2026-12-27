import com.diffplug.gradle.spotless.SpotlessExtension
import kotlinx.validation.ApiValidationExtension
import org.jetbrains.dokka.gradle.DokkaExtension

plugins {
    alias(libs.plugins.binary.compatibility)
    alias(libs.plugins.dokka)
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.spotless)
}

val publicModules = listOf(
    "smartadapter-compose",
    "smartadapter-compose-animation",
    "smartadapter-compose-data-parser",
    "smartadapter-compose-interaction",
    "smartadapter-compose-ksp",
    "smartadapter-compose-paging",
    "smartadapter-compose-selection",
    "smartadapter-compose-tree"
)

extensions.configure<ApiValidationExtension> {
    ignoredProjects.add("sample")
}

dependencies {
    publicModules.forEach { module ->
        dokka(project(":$module"))
    }
}

subprojects {
    pluginManager.withPlugin("org.jetbrains.dokka") {
        extensions.configure<DokkaExtension> {
            dokkaSourceSets.configureEach {
                if (name != "main" && name != "androidJvm") {
                    suppress.set(true)
                }
            }
        }
    }
}

allprojects {
    group = providers.gradleProperty("POM_GROUP_ID").get()
    version = providers.gradleProperty("POM_VERSION").get()

    apply(plugin = "com.diffplug.spotless")

    extensions.configure<SpotlessExtension> {
        ratchetFrom("7f35b45f0ee2441d2ff8f41cfe2437bed7a0a4e1")
        kotlin {
            target("src/**/*.kt")
            if (project === rootProject) {
                target("buildSrc/src/**/*.kt", "smartadapter-compose-gradle-plugin/src/**/*.kt")
            }
            ktlint(libs.versions.ktlint.get()).editorConfigOverride(
                mapOf("ktlint_code_style" to "android_studio")
            )
            endWithNewline()
            leadingTabsToSpaces()
            trimTrailingWhitespace()
        }
        kotlinGradle {
            target("*.gradle.kts")
            if (project === rootProject) {
                target(
                    "*.gradle.kts",
                    "buildSrc/*.gradle.kts",
                    "smartadapter-compose-gradle-plugin/*.gradle.kts"
                )
            }
            ktlint(libs.versions.ktlint.get()).editorConfigOverride(
                mapOf("ktlint_code_style" to "android_studio")
            )
            endWithNewline()
            leadingTabsToSpaces()
            trimTrailingWhitespace()
        }
        format("xml") {
            target("src/**/*.xml")
            endWithNewline()
            leadingTabsToSpaces()
            trimTrailingWhitespace()
        }
    }
}
