import jm.compile.setupComposeLibraryModule

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

setupComposeLibraryModule(name = "jm.droid.lib.smartadapter.compose.interaction")

dependencies {
    api(project(":smartadapter-compose"))
}
