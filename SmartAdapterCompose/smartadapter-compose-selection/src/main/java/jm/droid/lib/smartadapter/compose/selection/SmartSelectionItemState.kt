package jm.droid.lib.smartadapter.compose.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope

class SmartSelectionItemState internal constructor(
    val selectionMode: Boolean,
    val selected: Boolean,
    val selectable: Boolean,
    private val toggleSelection: () -> Boolean,
) {
    fun toggle(): Boolean = toggleSelection()
}

internal val LocalSmartSelectionItemState = compositionLocalOf<SmartSelectionItemState?> { null }

val SmartComposeItemScope.selectionState: SmartSelectionItemState?
    @Composable get() = LocalSmartSelectionItemState.current
