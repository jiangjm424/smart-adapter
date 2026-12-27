import jm.compile.setupKotlinJvmModule

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-library`
}

setupKotlinJvmModule()

dependencies {
    compileOnly(libs.ksp.api)
}
