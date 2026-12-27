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

import com.android.tools.idea.wizard.template.Category
import com.android.tools.idea.wizard.template.Constraint
import com.android.tools.idea.wizard.template.FormFactor
import com.android.tools.idea.wizard.template.ModuleTemplateData
import com.android.tools.idea.wizard.template.PackageNameWidget
import com.android.tools.idea.wizard.template.Separator
import com.android.tools.idea.wizard.template.TemplateData
import com.android.tools.idea.wizard.template.TextFieldWidget
import com.android.tools.idea.wizard.template.WizardUiContext
import com.android.tools.idea.wizard.template.impl.defaultPackageNameParameter
import com.android.tools.idea.wizard.template.stringParameter
import com.android.tools.idea.wizard.template.template

val smartAdapterCardTemplate
    get() = template {
        name = "SmartAdapter Card"
        description = "Generate a SmartAdapter card, model, parser, and layout"
        minApi = 21
        category = Category.Other
        formFactor = FormFactor.Mobile
        screens = listOf(WizardUiContext.MenuEntry)

        val packageName = defaultPackageNameParameter
        val className = stringParameter {
            name = "Card Name"
            default = "Main"
            help = "Enter the name without the Card suffix, for example Main"
            constraints = listOf(Constraint.CLASS, Constraint.UNIQUE, Constraint.NONEMPTY)
        }
        val layoutName = stringParameter {
            name = "Layout Name"
            default = "main_card_layout"
            help = "Enter the layout resource name"
            constraints = listOf(Constraint.LAYOUT, Constraint.UNIQUE, Constraint.NONEMPTY)
            suggest = {
                className.value.replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), "_").lowercase() +
                    "_card_layout"
            }
        }
        val cardType = stringParameter {
            name = "Data Type"
            default = "1"
            help = "Enter the positive type ID agreed with the data provider"
            constraints = listOf(Constraint.NONEMPTY)
        }
        val cardModel = stringParameter {
            name = "Data Model"
            default = "MainDataModel"
            constraints = listOf(Constraint.CLASS, Constraint.NONEMPTY)
            suggest = { "${className.value}DataModel" }
        }

        widgets(
            TextFieldWidget(className),
            TextFieldWidget(layoutName),
            Separator,
            TextFieldWidget(cardModel),
            TextFieldWidget(cardType),
            PackageNameWidget(packageName),
        )

        recipe = { data: TemplateData ->
            smartAdapterCardRecipe(
                moduleData = data as ModuleTemplateData,
                className = className.value,
                layoutName = layoutName.value,
                packageName = packageName.value,
                modelName = cardModel.value,
                dataType = requireNotNull(cardType.value.toIntOrNull()) {
                    "Data Type must be an integer"
                },
            )
        }
    }
