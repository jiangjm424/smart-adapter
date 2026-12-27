package jm.droid.lib.smartadapter.compose.interaction

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope

class SmartInteractionItemState internal constructor(
    private val owner: SmartInteractionState,
    internal val key: Any,
    item: Any,
    dataIndex: Int,
) {
    internal var item: Any = item
    internal var dataIndex: Int = dataIndex

    val dragging: Boolean
        get() = owner.draggingItemKey == key

    val swiping: Boolean
        get() = owner.swipingItemKey == key

    val dragEnabled: Boolean
        get() = owner.canDrag(item, dataIndex)

    val swipeEnabled: Boolean
        get() = owner.canSwipe(item, dataIndex)

    val swipeProgress: Float
        get() = owner.swipeProgress(key)

    internal val translation: Offset
        get() = owner.translation(key)

    internal fun update(item: Any, dataIndex: Int) {
        this.item = item
        this.dataIndex = dataIndex
        owner.updateItem(key, item, dataIndex)
    }

    internal fun startDrag(touchPosition: Offset) {
        owner.startDrag(this, touchPosition)
    }

    internal fun dragBy(amount: Offset) {
        owner.dragBy(this, amount)
    }

    internal fun endDrag() {
        owner.endDrag(this)
    }
}

private val LocalSmartInteractionItemState = compositionLocalOf<SmartInteractionItemState?> { null }

val SmartComposeItemScope.interactionState: SmartInteractionItemState?
    @Composable get() = LocalSmartInteractionItemState.current

fun Modifier.smartDragHandle(
    state: SmartInteractionItemState?,
): Modifier {
    if (state == null || !state.dragEnabled) return this
    return pointerInput(state) {
        detectDragGestures(
            onDragStart = state::startDrag,
            onDragEnd = state::endDrag,
            onDragCancel = state::endDrag,
        ) { change, dragAmount ->
            change.consume()
            state.dragBy(dragAmount)
        }
    }
}

internal val smartInteractionItemStateLocal = LocalSmartInteractionItemState
