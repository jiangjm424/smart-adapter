/*
 * Copyright 2026 The Jmdroid Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import jm.compile.javaToolchainVersion
import jm.compile.javaVersion
import jm.compile.setupKotlinJvmModule
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("java-library")
}

setupKotlinJvmModule()

dependencies {
    compileOnly(libs.ksp.api)
}

java {
    sourceCompatibility = JavaVersion.toVersion(project.javaVersion)
    targetCompatibility = JavaVersion.toVersion(project.javaVersion)
}

kotlin {
    jvmToolchain(project.javaToolchainVersion)
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(project.javaVersion))
    }
}
