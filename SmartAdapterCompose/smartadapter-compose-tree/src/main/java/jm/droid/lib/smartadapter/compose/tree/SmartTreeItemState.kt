package jm.droid.lib.smartadapter.compose.tree

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope

class SmartTreeItemState internal constructor(
    val info: VisibleTreeNodeInfo,
    val expanded: Boolean,
    val expandable: Boolean,
    private val toggleExpansion: () -> Boolean,
) {
    fun toggle(): Boolean = toggleExpansion()
}

internal val LocalSmartTreeItemState = compositionLocalOf<SmartTreeItemState?> { null }

val SmartComposeItemScope.treeState: SmartTreeItemState?
    @Composable get() = LocalSmartTreeItemState.current
