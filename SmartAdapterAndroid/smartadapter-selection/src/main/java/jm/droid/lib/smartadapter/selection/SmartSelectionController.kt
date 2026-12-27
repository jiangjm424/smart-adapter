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

package jm.droid.lib.smartadapter.selection

import androidx.recyclerview.widget.RecyclerView
import jm.droid.lib.smartadapter.SmartAdapterHost

class SmartSelectionController(
    private val smartAdapter: SmartAdapterHost,
    private val keyProvider: (item: Any) -> Any,
    private val selectable: (item: Any) -> Boolean = { true },
) {
    private val selectedKeys = linkedSetOf<Any>()
    private var listener: Listener? = null
    private val dataObserver = object : RecyclerView.AdapterDataObserver() {
        override fun onChanged() = dispatchState()

        override fun onItemRangeChanged(positionStart: Int, itemCount: Int) = dispatchState()

        override fun onItemRangeChanged(positionStart: Int, itemCount: Int, payload: Any?) {
            if (payload !== SelectionChangedPayload) dispatchState()
        }

        override fun onItemRangeInserted(positionStart: Int, itemCount: Int) = dispatchState()

        override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) = dispatchState()

        override fun onItemRangeMoved(fromPosition: Int, toPosition: Int, itemCount: Int) {
            dispatchState()
        }
    }

    var selectionMode: Boolean = false
        private set

    val selectedItems: List<Any>
        get() = smartAdapter.data.filter(::isSelected)

    val selectedCount: Int
        get() = selectedItems.size

    val selectableCount: Int
        get() = smartAdapter.data.count(selectable)

    val state: State
        get() = State(selectionMode, selectedCount, selectableCount)

    init {
        smartAdapter.adapter.registerAdapterDataObserver(dataObserver)
    }

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    fun dispose() {
        smartAdapter.adapter.unregisterAdapterDataObserver(dataObserver)
        listener = null
    }

    fun enterSelectionMode(): Boolean {
        if (selectionMode) return false
        selectionMode = true
        dispatchChange()
        return true
    }

    fun exitSelectionMode(clearSelection: Boolean = true): Boolean {
        if (!selectionMode && (!clearSelection || selectedKeys.isEmpty())) return false
        selectionMode = false
        if (clearSelection) selectedKeys.clear()
        dispatchChange()
        return true
    }

    fun toggleSelection(item: Any): Boolean {
        if (!selectable(item)) return false
        selectionMode = true
        val key = keyProvider(item)
        if (!selectedKeys.add(key)) selectedKeys.remove(key)
        dispatchChange()
        return true
    }

    fun setSelected(item: Any, selected: Boolean): Boolean {
        if (!selectable(item)) return false
        val changed = if (selected) {
            selectedKeys.add(keyProvider(item))
        } else {
            selectedKeys.remove(keyProvider(item))
        }
        if (!changed) return false
        if (selected) selectionMode = true
        dispatchChange()
        return true
    }

    fun isSelected(item: Any): Boolean {
        return selectable(item) && keyProvider(item) in selectedKeys
    }

    fun selectAll(): Boolean {
        val keys = currentSelectableKeys()
        val changed = selectedKeys.addAll(keys) || !selectionMode
        if (!changed) return false
        selectionMode = true
        dispatchChange()
        return true
    }

    fun invertSelection(): Boolean {
        val keys = currentSelectableKeys()
        val inverted = keys.filterTo(linkedSetOf()) { it !in selectedKeys }
        val changed = selectedKeys != inverted || !selectionMode
        if (!changed) return false
        selectedKeys.clear()
        selectedKeys.addAll(inverted)
        selectionMode = true
        dispatchChange()
        return true
    }

    fun clearSelection(): Boolean {
        if (selectedKeys.isEmpty()) return false
        selectedKeys.clear()
        dispatchChange()
        return true
    }

    private fun currentSelectableKeys(): Set<Any> {
        return smartAdapter.data.filter(selectable).mapTo(linkedSetOf(), keyProvider)
    }

    private fun dispatchChange() {
        val adapter = smartAdapter.adapter
        adapter.notifyItemRangeChanged(0, adapter.itemCount, SelectionChangedPayload)
        dispatchState()
    }

    private fun dispatchState() {
        listener?.onSelectionChanged(state)
    }

    data class State(
        val selectionMode: Boolean,
        val selectedCount: Int,
        val selectableCount: Int,
    )

    fun interface Listener {
        fun onSelectionChanged(state: State)
    }
}

data object SelectionChangedPayload
