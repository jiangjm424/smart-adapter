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

package jm.droid.lib.smartadapter.tree

import jm.droid.lib.smartadapter.SmartAdapterHost

class SmartExpansionController(
    private val smartAdapter: SmartAdapterHost,
    private val keyProvider: (item: Any) -> Any,
    private val expandable: (item: Any) -> Boolean = { true },
) {
    private val expandedKeys = linkedSetOf<Any>()

    fun toggle(item: Any): Boolean {
        return setExpanded(item, !isExpanded(item))
    }

    fun setExpanded(item: Any, expanded: Boolean): Boolean {
        if (!expandable(item)) return false
        val key = keyProvider(item)
        val changed = if (expanded) expandedKeys.add(key) else expandedKeys.remove(key)
        if (!changed) return false
        notifyItem(key)
        return true
    }

    fun isExpanded(item: Any): Boolean {
        return expandable(item) && keyProvider(item) in expandedKeys
    }

    fun expandAll(): Boolean {
        val keys = smartAdapter.data
            .filter(expandable)
            .mapTo(linkedSetOf(), keyProvider)
        val changedKeys = keys.filterNotTo(linkedSetOf()) { it in expandedKeys }
        if (changedKeys.isEmpty()) return false
        expandedKeys.addAll(changedKeys)
        notifyItems(changedKeys)
        return true
    }

    fun collapseAll(): Boolean {
        if (expandedKeys.isEmpty()) return false
        val changedKeys = expandedKeys.toSet()
        expandedKeys.clear()
        notifyItems(changedKeys)
        return true
    }

    private fun notifyItems(keys: Set<Any>) {
        smartAdapter.data.forEachIndexed { dataPosition, item ->
            if (expandable(item) && keyProvider(item) in keys) notifyItem(dataPosition)
        }
    }

    private fun notifyItem(key: Any) {
        val dataPosition = smartAdapter.data.indexOfFirst {
            expandable(it) && keyProvider(it) == key
        }
        if (dataPosition != -1) notifyItem(dataPosition)
    }

    private fun notifyItem(dataPosition: Int) {
        val adapterPosition = smartAdapter.adapterPositionOf(dataPosition) ?: return
        smartAdapter.adapter.notifyItemChanged(adapterPosition, ExpansionChangedPayload)
    }
}

data object ExpansionChangedPayload
