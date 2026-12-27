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

package io.github.jiangjm424.smartadapter.codegen.card

import com.android.tools.idea.wizard.template.ModuleTemplateData
import com.android.tools.idea.wizard.template.RecipeExecutor

private const val SMART_ADAPTER_VERSION = "1.0.0"
private const val SMART_ADAPTER_PLUGIN_VERSION = "1.0.1"
private const val CONSTRAINT_LAYOUT_VERSION = "2.1.4"
private const val SMART_ADAPTER_MODULE = "smartadapter"
private const val DATA_PARSER_MODULE = "smartadapter-data-parser"
private const val KSP_MODULE = "smartadapter-ksp"

internal fun RecipeExecutor.configureSmartAdapter(moduleData: ModuleTemplateData) {
    val kotlinVersion = moduleData.projectTemplateData.kotlinVersion
        .takeIf(String::isNotBlank)
        ?: error("The project Kotlin version is required to configure KSP")
    val projectRoot = moduleData.projectTemplateData.rootDir
    val usesLocalModules = listOf(
        SMART_ADAPTER_MODULE,
        DATA_PARSER_MODULE,
        KSP_MODULE,
    ).all { projectRoot.resolve(it).isDirectory }

    setViewBinding(true)
    applyPlugin(
        "io.github.jiangjm424.smartadapter",
        SMART_ADAPTER_PLUGIN_VERSION.takeUnless { usesLocalModules },
        SMART_ADAPTER_PLUGIN_VERSION.takeUnless { usesLocalModules },
    )
    applyPlugin(
        "com.google.devtools.ksp",
        "$kotlinVersion-+",
        null,
    )
    if (usesLocalModules) {
        addModuleDependency("implementation", SMART_ADAPTER_MODULE, moduleData.rootDir)
        addModuleDependency("implementation", DATA_PARSER_MODULE, moduleData.rootDir)
        addModuleDependency("ksp", KSP_MODULE, moduleData.rootDir)
    } else {
        addDependencyCompat(
            "io.github.jiangjm424:$SMART_ADAPTER_MODULE:$SMART_ADAPTER_VERSION",
            "implementation",
        )
        addDependencyCompat(
            "io.github.jiangjm424:$DATA_PARSER_MODULE:$SMART_ADAPTER_VERSION",
            "implementation",
        )
        addDependencyCompat(
            "io.github.jiangjm424:$KSP_MODULE:$SMART_ADAPTER_VERSION",
            "ksp",
        )
    }
    addDependencyCompat(
        "androidx.constraintlayout:constraintlayout:$CONSTRAINT_LAYOUT_VERSION",
        "implementation",
    )
}

private fun RecipeExecutor.addDependencyCompat(
    coordinate: String,
    configuration: String,
) {
    val methods = javaClass.methods.filter { it.name == "addDependency" }
    val method = methods
        .firstOrNull { it.parameterCount == 6 }
        ?: methods.firstOrNull { it.parameterCount == 5 }
        ?: error("The current Android Studio does not support adding Gradle dependencies")
    val arguments = when (method.parameterCount) {
        6 -> arrayOf(coordinate, configuration, null, null, false, null)
        else -> arrayOf(coordinate, configuration, null, null, false)
    }

    runCatching { method.invoke(this, *arguments) }
        .getOrElse { cause ->
            throw IllegalStateException(
                "Failed to add Gradle dependency $coordinate",
                cause.cause ?: cause,
            )
        }
}
