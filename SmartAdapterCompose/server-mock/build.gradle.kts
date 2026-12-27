import jm.compile.setupAndroidLibraryModule

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

setupAndroidLibraryModule(name = "jm.droid.lib.servermock")

dependencies {
    api("io.github.jiangjm424:mock-server-api:2.0.0")
    implementation(libs.gson)
}
