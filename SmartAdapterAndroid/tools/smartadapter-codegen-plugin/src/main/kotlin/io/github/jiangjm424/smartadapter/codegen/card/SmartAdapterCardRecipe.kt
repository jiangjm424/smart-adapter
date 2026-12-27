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
import com.android.tools.idea.wizard.template.escapeKotlinIdentifier

fun RecipeExecutor.smartAdapterCardRecipe(
    moduleData: ModuleTemplateData,
    className: String,
    layoutName: String,
    packageName: String,
    modelName: String,
    dataType: Int,
) {
    require(dataType > 0) { "Data Type must be greater than 0" }

    val (projectData, srcOut, resOut) = moduleData
    val applicationPackage = projectData.applicationPackage
        ?.takeIf(String::isNotEmpty)
        ?: escapeKotlinIdentifier(packageName)
    val cardName = "${className}Card"
    val bindingName = layoutName
        .split('_')
        .joinToString(separator = "") { it.replaceFirstChar(Char::uppercaseChar) } + "Binding"

    configureSmartAdapter(moduleData)

    save(
        smartAdapterCardSource(
            applicationPackage = applicationPackage,
            packageName = packageName,
            cardName = cardName,
            bindingName = bindingName,
            modelName = modelName,
            dataType = dataType,
        ),
        srcOut.resolve("$cardName.kt"),
    )
    save(
        smartAdapterCardLayout(),
        resOut.resolve("layout/$layoutName.xml"),
    )
    save(
        smartAdapterCardModel(packageName, modelName),
        srcOut.resolve("model/$modelName.kt"),
    )
    open(srcOut.resolve("$cardName.kt"))
}
