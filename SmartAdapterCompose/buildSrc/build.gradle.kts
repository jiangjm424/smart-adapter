plugins {
    `kotlin-dsl-base`
}

repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    implementation(libs.gradlePlugin.android)
    implementation(libs.gradlePlugin.kotlin)
    implementation(libs.gradlePlugin.kotlinCompose)
    implementation(libs.gradlePlugin.mavenPublish)
}
