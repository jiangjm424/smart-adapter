import jm.compile.setupComposeAppModule

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.jiangjm424.mockserver") version "2.0.0"
    alias(libs.plugins.ksp)
    id("io.github.jiangjm424.smartadapter.compose")
}

setupComposeAppModule(name = "jm.droid.sample.smartadapter.compose") {
    defaultConfig {
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    ksp(project(":smartadapter-compose-ksp"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(project(":smartadapter-compose"))
    implementation(project(":smartadapter-compose-animation"))
    implementation(project(":smartadapter-compose-data-parser"))
    implementation(project(":smartadapter-compose-interaction"))
    implementation(project(":smartadapter-compose-paging"))
    implementation(project(":smartadapter-compose-selection"))
    implementation(project(":smartadapter-compose-tree"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.squareup.moshi.runtime)
    implementation(libs.squareup.okhttp.runtime)
    implementation(libs.squareup.retrofit.converter.moshi)
    implementation(libs.squareup.retrofit.runtime)

    debugImplementation(project(":server-mock"))
    debugImplementation(libs.androidx.compose.ui.tooling)
}
