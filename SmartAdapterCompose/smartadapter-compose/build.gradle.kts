import jm.compile.setupComposeLibraryModule

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

setupComposeLibraryModule(name = "jm.droid.lib.smartadapter.compose")

dependencies {
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.foundation)
}
