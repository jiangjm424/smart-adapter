package jm.compile

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import com.vanniktech.maven.publish.AndroidSingleVariantLibrary
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinJvm
import com.vanniktech.maven.publish.MavenPublishBaseExtension
import java.util.Properties
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

fun Project.setupComposeLibraryModule(name: String, action: LibraryExtension.() -> Unit = {}) {
    setupDocumentation()
    pluginManager.apply("com.vanniktech.maven.publish.base")
    setupPublishing {
        configure(AndroidSingleVariantLibrary())
    }
    extensions.configure<LibraryExtension> {
        namespace = name
        compileSdk = project.compileSdk
        defaultConfig {
            minSdk = project.minSdk
        }
        setupCompose(JavaVersion.toVersion(project.javaVersion))
        action()
    }
    setupKotlinToolchain()
}

fun Project.setupAndroidLibraryModule(name: String, action: LibraryExtension.() -> Unit = {}) {
    extensions.configure<LibraryExtension> {
        namespace = name
        compileSdk = project.compileSdk
        defaultConfig {
            minSdk = project.minSdk
        }
        compileOptions {
            sourceCompatibility = JavaVersion.toVersion(project.javaVersion)
            targetCompatibility = JavaVersion.toVersion(project.javaVersion)
        }
        action()
    }
    setupKotlinToolchain()
}

fun Project.setupComposeAppModule(name: String, action: ApplicationExtension.() -> Unit = {}) {
    extensions.configure<ApplicationExtension> {
        namespace = name
        compileSdk = project.compileSdk
        defaultConfig {
            applicationId = name
            minSdk = project.minSdk
            targetSdk = project.targetSdk
        }
        setupCompose(JavaVersion.toVersion(project.javaVersion))
        action()
    }
    setupKotlinToolchain()
}

fun Project.setupKotlinJvmModule() {
    setupDocumentation()
    pluginManager.apply("com.vanniktech.maven.publish.base")
    setupPublishing {
        configure(KotlinJvm(javadocJar = JavadocJar.Dokka("dokkaGeneratePublicationHtml")))
    }
    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = JavaVersion.toVersion(project.javaVersion)
        targetCompatibility = JavaVersion.toVersion(project.javaVersion)
    }
    setupKotlinToolchain()
}

private fun LibraryExtension.setupCompose(javaVersion: JavaVersion) {
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = javaVersion
        targetCompatibility = javaVersion
    }
}

private fun ApplicationExtension.setupCompose(javaVersion: JavaVersion) {
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = javaVersion
        targetCompatibility = javaVersion
    }
}

private fun Project.setupKotlinToolchain() {
    extensions.configure<KotlinBaseExtension> {
        jvmToolchain(project.javaToolchainVersion)
    }
    val target = JvmTarget.fromTarget(javaVersion.toString())
    tasks.withType(KotlinJvmCompile::class.java).configureEach {
        compilerOptions.jvmTarget.set(target)
    }
}

private fun Project.setupDocumentation() {
    pluginManager.apply("org.jetbrains.dokka")
}

private fun Project.setupPublishing(action: MavenPublishBaseExtension.() -> Unit) {
    Properties().apply {
        file("gradle.properties").inputStream().use(::load)
    }.forEach { (name, value) ->
        extensions.extraProperties.set(name.toString(), value)
    }
    extensions.configure<MavenPublishBaseExtension> {
        pomFromGradleProperties()
        publishToMavenCentral()
        if (property("RELEASE_SIGNING_ENABLED").toString().toBoolean()) {
            signAllPublications()
        }
        action()
        coordinates(
            groupId = property("POM_GROUP_ID").toString(),
            artifactId = property("POM_ARTIFACT_ID").toString(),
            version = property("POM_VERSION").toString()
        )
    }
}
