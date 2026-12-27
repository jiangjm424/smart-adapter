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

package jm.droid.sample.smartcard.ui

import android.view.View
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding

fun FragmentDemoListBinding.configureActions(
    vararg actions: Pair<String, () -> Unit>,
) {
    val buttons = listOf(primaryAction, secondaryAction, tertiaryAction, quaternaryAction)
    buttons.forEachIndexed { index, button ->
        val action = actions.getOrNull(index)
        button.visibility = if (action == null) View.GONE else View.VISIBLE
        if (action != null) {
            button.text = action.first
            button.setOnClickListener { action.second() }
        }
    }
    controlPanel.visibility = if (actions.isEmpty()) View.GONE else View.VISIBLE
}
