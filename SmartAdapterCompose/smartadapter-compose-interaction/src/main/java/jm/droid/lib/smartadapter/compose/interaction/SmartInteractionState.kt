package jm.droid.lib.smartadapter.compose.interaction

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import jm.droid.lib.smartadapter.compose.SmartComposeItemExtension
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope
import jm.droid.lib.smartadapter.compose.SmartItemSection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Stable
class SmartInteractionState internal constructor(
    private val layoutInfo: SmartLayoutInfo,
    private val coroutineScope: CoroutineScope,
) : SmartComposeItemExtension {
    private val itemsByKey = mutableMapOf<Any, ItemRecord>()
    private var mutationHandler: SmartItemMutationHandler = object : SmartItemMutationHandler {}
    private var policy: SmartInteractionPolicy = SmartInteractionPolicy.AllowAll
    private var config by mutableStateOf(SmartInteractionConfig())
    private var layoutDirection = LayoutDirection.Ltr
    private var autoScrollThreshold = 0f
    private var activeDragDataIndex = -1
    private var activeDragItem: Any? = null
    private var dragOffset by mutableStateOf(Offset.Zero)
    private var swipeOffset by mutableFloatStateOf(0f)
    private var swipeWidth by mutableFloatStateOf(1f)
    private var autoScrollJob: Job? = null
    private var lastTargetKey: Any? = null

    var draggingItemKey by mutableStateOf<Any?>(null)
        private set

    var swipingItemKey by mutableStateOf<Any?>(null)
        private set

    internal fun update(
        mutationHandler: SmartItemMutationHandler,
        policy: SmartInteractionPolicy,
        config: SmartInteractionConfig,
        layoutDirection: LayoutDirection,
        autoScrollThreshold: Float,
    ) {
        this.mutationHandler = mutationHandler
        this.policy = policy
        this.config = config
        this.layoutDirection = layoutDirection
        this.autoScrollThreshold = autoScrollThreshold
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
        val dataIndex = requireNotNull(scope.position.dataIndex)
        val key = requireNotNull(scope.key) {
            "Interactive body items must provide a non-null stable key."
        }
        val itemState = remember(this, key) {
            SmartInteractionItemState(this, key, scope.item, dataIndex)
        }
        SideEffect {
            itemState.update(scope.item, dataIndex)
        }
        DisposableEffect(this, key) {
            itemsByKey[key] = ItemRecord(scope.item, dataIndex)
            onDispose {
                itemsByKey.remove(key)
                if (draggingItemKey == key) endDrag(itemState)
                if (swipingItemKey == key) resetSwipe()
            }
        }

        val dragModifier = if (config.dragEnabled && config.longPressDragEnabled) {
            Modifier.pointerInput(itemState) {
                detectDragGesturesAfterLongPress(
                    onDragStart = itemState::startDrag,
                    onDragEnd = itemState::endDrag,
                    onDragCancel = itemState::endDrag,
                ) { change, dragAmount ->
                    change.consume()
                    itemState.dragBy(dragAmount)
                }
            }
        } else {
            Modifier
        }
        val swipeModifier = if (itemState.swipeEnabled) {
            Modifier.pointerInput(itemState, config) {
                detectHorizontalDragGestures(
                    onDragStart = { startSwipe(itemState, size.width.toFloat()) },
                    onDragEnd = { endSwipe(itemState) },
                    onDragCancel = ::resetSwipe,
                ) { change, dragAmount ->
                    change.consume()
                    swipeBy(itemState, dragAmount, size.width.toFloat())
                }
            }
        } else {
            Modifier
        }

        CompositionLocalProvider(smartInteractionItemStateLocal provides itemState) {
            Box(
                modifier = Modifier
                    .zIndex(if (itemState.dragging) 1f else 0f)
                    .graphicsLayer {
                        val translation = itemState.translation
                        translationX = translation.x
                        translationY = translation.y
                    }
                    .then(dragModifier)
                    .then(swipeModifier),
            ) {
                content()
            }
        }
    }

    internal fun canDrag(item: Any, dataIndex: Int): Boolean {
        return config.dragEnabled && dataIndex >= 0 && policy.canDrag(item, dataIndex)
    }

    internal fun canSwipe(item: Any, dataIndex: Int): Boolean {
        return config.swipeEnabled && dataIndex >= 0 && config.allowedSwipeDirections.any { direction ->
            policy.canSwipe(item, dataIndex, direction)
        }
    }

    internal fun updateItem(key: Any, item: Any, dataIndex: Int) {
        itemsByKey[key] = ItemRecord(item, dataIndex)
        if (draggingItemKey == key) {
            activeDragItem = item
            activeDragDataIndex = dataIndex
        }
    }

    internal fun translation(key: Any): Offset {
        val drag = dragOffset.takeIf { draggingItemKey == key } ?: Offset.Zero
        val swipe = swipeOffset.takeIf { swipingItemKey == key } ?: 0f
        return Offset(drag.x + swipe, drag.y)
    }

    internal fun swipeProgress(key: Any): Float {
        if (swipingItemKey != key) return 0f
        return (swipeOffset / swipeWidth).coerceIn(-1f, 1f)
    }

    internal fun startDrag(state: SmartInteractionItemState, touchPosition: Offset) {
        if (!canDrag(state.item, state.dataIndex)) return
        resetSwipe()
        draggingItemKey = state.key
        activeDragItem = state.item
        activeDragDataIndex = state.dataIndex
        dragOffset = Offset.Zero
        lastTargetKey = null
    }

    internal fun dragBy(state: SmartInteractionItemState, amount: Offset) {
        if (draggingItemKey != state.key) return
        dragOffset += amount
        moveAcrossTarget(state.key)
        updateAutoScroll()
    }

    internal fun endDrag(state: SmartInteractionItemState) {
        if (draggingItemKey != state.key) return
        draggingItemKey = null
        activeDragItem = null
        activeDragDataIndex = -1
        dragOffset = Offset.Zero
        lastTargetKey = null
        autoScrollJob?.cancel()
        autoScrollJob = null
    }

    private fun startSwipe(state: SmartInteractionItemState, width: Float) {
        if (draggingItemKey != null || !canSwipe(state.item, state.dataIndex)) return
        swipingItemKey = state.key
        swipeWidth = width.coerceAtLeast(1f)
        swipeOffset = 0f
    }

    private fun swipeBy(state: SmartInteractionItemState, amount: Float, width: Float) {
        if (swipingItemKey != state.key) return
        swipeWidth = width.coerceAtLeast(1f)
        val next = (swipeOffset + amount).coerceIn(-swipeWidth, swipeWidth)
        val direction = directionFor(next)
        swipeOffset = if (
            direction == null ||
            direction !in config.allowedSwipeDirections ||
            !policy.canSwipe(state.item, state.dataIndex, direction)
        ) {
            0f
        } else {
            next
        }
    }

    private fun endSwipe(state: SmartInteractionItemState) {
        if (swipingItemKey != state.key) return
        val direction = directionFor(swipeOffset)
        if (
            direction != null &&
            kotlin.math.abs(swipeOffset) >= swipeWidth * config.swipeThreshold &&
            direction in config.allowedSwipeDirections &&
            policy.canSwipe(state.item, state.dataIndex, direction)
        ) {
            mutationHandler.remove(
                SmartRemoveRequest(
                    item = state.item,
                    dataIndex = state.dataIndex,
                    direction = direction,
                ),
            )
        }
        resetSwipe()
    }

    private fun resetSwipe() {
        swipingItemKey = null
        swipeOffset = 0f
        swipeWidth = 1f
    }

    private fun directionFor(offset: Float): SmartSwipeDirection? {
        if (offset == 0f) return null
        val movesRight = offset > 0f
        return if ((layoutDirection == LayoutDirection.Ltr) == movesRight) {
            SmartSwipeDirection.StartToEnd
        } else {
            SmartSwipeDirection.EndToStart
        }
    }

    private fun moveAcrossTarget(draggedKey: Any) {
        val visibleItems = layoutInfo.visibleItems()
        val dragged = visibleItems.firstOrNull { it.key == draggedKey } ?: return
        val center = dragged.center + dragOffset
        val target = visibleItems
            .asSequence()
            .filter { it.key != draggedKey && itemsByKey.containsKey(it.key) }
            .filter { candidate ->
                val record = itemsByKey.getValue(candidate.key)
                policy.canDrag(record.item, record.dataIndex)
            }
            .minByOrNull { candidate -> (candidate.center - center).getDistanceSquared() }
            ?: return
        if (!target.contains(center) || lastTargetKey == target.key) return

        val item = activeDragItem ?: return
        val targetRecord = itemsByKey[target.key] ?: return
        val fromIndex = activeDragDataIndex
        if (fromIndex == targetRecord.dataIndex) return
        val accepted = mutationHandler.move(
            SmartMoveRequest(
                item = item,
                target = targetRecord.item,
                fromDataIndex = fromIndex,
                toDataIndex = targetRecord.dataIndex,
            ),
        )
        if (accepted) {
            dragOffset += dragged.topLeft - target.topLeft
            activeDragDataIndex = targetRecord.dataIndex
            lastTargetKey = target.key
        }
    }

    private fun updateAutoScroll() {
        if (autoScrollJob?.isActive == true) return
        autoScrollJob = coroutineScope.launch {
            while (isActive && draggingItemKey != null) {
                val draggedKey = draggingItemKey ?: break
                val dragged = layoutInfo.visibleItems().firstOrNull { it.key == draggedKey } ?: break
                val centerY = dragged.center.y + dragOffset.y
                val delta = when {
                    centerY < layoutInfo.viewportStart() + autoScrollThreshold -> -16f
                    centerY > layoutInfo.viewportEnd() - autoScrollThreshold -> 16f
                    else -> break
                }
                val consumed = layoutInfo.scrollBy(delta)
                if (consumed == 0f) break
                dragOffset += Offset(0f, consumed)
                moveAcrossTarget(draggedKey)
            }
        }
    }

    private data class ItemRecord(
        val item: Any,
        val dataIndex: Int,
    )
}

@Composable
fun rememberSmartListInteractionState(
    listState: LazyListState,
    mutationHandler: SmartItemMutationHandler,
    policy: SmartInteractionPolicy = SmartInteractionPolicy.AllowAll,
    config: SmartInteractionConfig = SmartInteractionConfig(),
): SmartInteractionState {
    val coroutineScope = rememberCoroutineScope()
    val interaction = remember(listState) {
        SmartInteractionState(LazyListLayoutInfo(listState), coroutineScope)
    }
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    SideEffect {
        interaction.update(mutationHandler, policy, config, layoutDirection, threshold)
    }
    return interaction
}

@Composable
fun rememberSmartGridInteractionState(
    gridState: LazyGridState,
    mutationHandler: SmartItemMutationHandler,
    policy: SmartInteractionPolicy = SmartInteractionPolicy.AllowAll,
    config: SmartInteractionConfig = SmartInteractionConfig(),
): SmartInteractionState {
    val coroutineScope = rememberCoroutineScope()
    val interaction = remember(gridState) {
        SmartInteractionState(LazyGridLayoutInfo(gridState), coroutineScope)
    }
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    SideEffect {
        interaction.update(mutationHandler, policy, config, layoutDirection, threshold)
    }
    return interaction
}

internal interface SmartLayoutInfo {
    fun visibleItems(): List<VisibleItem>

    fun viewportStart(): Float

    fun viewportEnd(): Float

    suspend fun scrollBy(pixels: Float): Float
}

private class LazyListLayoutInfo(
    private val state: LazyListState,
) : SmartLayoutInfo {
    override fun visibleItems(): List<VisibleItem> {
        val width = state.layoutInfo.viewportSize.width.toFloat()
        return state.layoutInfo.visibleItemsInfo.map { item ->
            VisibleItem(
                key = item.key,
                topLeft = Offset(0f, item.offset.toFloat()),
                width = width,
                height = item.size.toFloat(),
            )
        }
    }

    override fun viewportStart(): Float = state.layoutInfo.viewportStartOffset.toFloat()

    override fun viewportEnd(): Float = state.layoutInfo.viewportEndOffset.toFloat()

    override suspend fun scrollBy(pixels: Float): Float = state.scrollBy(pixels)
}

private class LazyGridLayoutInfo(
    private val state: LazyGridState,
) : SmartLayoutInfo {
    override fun visibleItems(): List<VisibleItem> {
        return state.layoutInfo.visibleItemsInfo.map { item ->
            VisibleItem(
                key = item.key,
                topLeft = Offset(item.offset.x.toFloat(), item.offset.y.toFloat()),
                width = item.size.width.toFloat(),
                height = item.size.height.toFloat(),
            )
        }
    }

    override fun viewportStart(): Float = state.layoutInfo.viewportStartOffset.toFloat()

    override fun viewportEnd(): Float = state.layoutInfo.viewportEndOffset.toFloat()

    override suspend fun scrollBy(pixels: Float): Float = state.scrollBy(pixels)
}

internal data class VisibleItem(
    val key: Any,
    val topLeft: Offset,
    val width: Float,
    val height: Float,
) {
    val center: Offset
        get() = topLeft + Offset(width / 2f, height / 2f)

    fun contains(point: Offset): Boolean {
        return point.x in topLeft.x..(topLeft.x + width) &&
            point.y in topLeft.y..(topLeft.y + height)
    }
}
