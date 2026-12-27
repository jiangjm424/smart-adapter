import jm.compile.setupComposeLibraryModule

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

setupComposeLibraryModule(name = "jm.droid.lib.smartadapter.compose.paging")

dependencies {
    api(project(":smartadapter-compose"))
    api(libs.androidx.paging.compose)
}
