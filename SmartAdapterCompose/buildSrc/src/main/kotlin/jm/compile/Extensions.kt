package jm.compile

import org.gradle.api.Project

val Project.minSdk: Int
    get() = intProperty("minSdk")

val Project.targetSdk: Int
    get() = intProperty("targetSdk")

val Project.compileSdk: Int
    get() = intProperty("compileSdk")

val Project.javaVersion: Int
    get() = intProperty("javaVersion")

val Project.javaToolchainVersion: Int
    get() = intProperty("javaToolchainVersion")

private fun Project.intProperty(name: String): Int =
    providers.gradleProperty(name).get().toInt()
