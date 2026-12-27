package jm.droid.lib.smartadapter.compose.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import jm.droid.lib.smartadapter.compose.SmartComposeItemExtension
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope
import jm.droid.lib.smartadapter.compose.SmartItemSection

@Stable
class SmartSelectionController(
    private val itemsProvider: () -> List<Any>,
    private val keyProvider: (item: Any) -> Any,
    private val selectable: (item: Any) -> Boolean = { true },
) : SmartComposeItemExtension {
    private var selectedKeys by mutableStateOf(emptySet<Any>())

    var selectionMode by mutableStateOf(false)
        private set

    val selectedItems: List<Any>
        get() {
            val snapshot = currentSelectableItems()
            return snapshot.filter { keyProvider(it) in selectedKeys }
        }

    val selectedCount: Int
        get() = selectedItems.size

    val selectableCount: Int
        get() = currentSelectableItems().size

    val state: SmartSelectionState
        get() {
            val snapshot = currentSelectableItems()
            return SmartSelectionState(
                selectionMode = selectionMode,
                selectedCount = snapshot.count { keyProvider(it) in selectedKeys },
                selectableCount = snapshot.size,
            )
        }

    fun enterSelectionMode(): Boolean {
        if (selectionMode) return false
        selectionMode = true
        return true
    }

    fun exitSelectionMode(clearSelection: Boolean = true): Boolean {
        if (!selectionMode && (!clearSelection || selectedKeys.isEmpty())) return false
        selectionMode = false
        if (clearSelection) selectedKeys = emptySet()
        return true
    }

    fun toggleSelection(item: Any): Boolean {
        if (!selectable(item)) return false
        selectionMode = true
        val key = keyProvider(item)
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
        return true
    }

    fun setSelected(item: Any, selected: Boolean): Boolean {
        if (!selectable(item)) return false
        val key = keyProvider(item)
        if ((key in selectedKeys) == selected) return false
        selectedKeys = if (selected) selectedKeys + key else selectedKeys - key
        if (selected) selectionMode = true
        return true
    }

    fun isSelected(item: Any): Boolean {
        return selectable(item) && keyProvider(item) in selectedKeys
    }

    fun selectAll(): Boolean {
        val keys = currentSelectableItems().mapTo(linkedSetOf(), keyProvider)
        val nextKeys = selectedKeys + keys
        if (selectionMode && nextKeys == selectedKeys) return false
        selectedKeys = nextKeys
        selectionMode = true
        return true
    }

    fun invertSelection(): Boolean {
        val keys = currentSelectableItems().mapTo(linkedSetOf(), keyProvider)
        val inverted = keys.filterTo(linkedSetOf()) { it !in selectedKeys }
        if (selectionMode && selectedKeys == inverted) return false
        selectedKeys = inverted
        selectionMode = true
        return true
    }

    fun clearSelection(): Boolean {
        if (selectedKeys.isEmpty()) return false
        selectedKeys = emptySet()
        return true
    }

    @Composable
    override fun Content(
        scope: SmartComposeItemScope,
        content: @Composable () -> Unit,
    ) {
        if (scope.position.section != SmartItemSection.BODY) {
            content()
            return
        }
        CompositionLocalProvider(
            LocalSmartSelectionItemState provides SmartSelectionItemState(
                selectionMode = selectionMode,
                selected = isSelected(scope.item),
                selectable = selectable(scope.item),
                toggleSelection = { toggleSelection(scope.item) },
            ),
            content = content,
        )
    }

    private fun currentSelectableItems(): List<Any> {
        val items = itemsProvider().filter(selectable)
        val keys = mutableSetOf<Any>()
        items.forEach { item ->
            val key = keyProvider(item)
            require(keys.add(key)) {
                "Selection key $key is not unique in the current data snapshot."
            }
        }
        return items
    }
}

data class SmartSelectionState(
    val selectionMode: Boolean,
    val selectedCount: Int,
    val selectableCount: Int,
)
