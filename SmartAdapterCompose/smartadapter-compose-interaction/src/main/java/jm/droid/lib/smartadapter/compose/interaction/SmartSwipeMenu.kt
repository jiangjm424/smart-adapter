package jm.droid.lib.smartadapter.compose.interaction

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.abs

enum class SmartSwipeMenuRevealMode {
    FixedMenu,
    SlidingMenu,
}

@Stable
class SmartSwipeMenuState internal constructor() {
    var openKey by mutableStateOf<Any?>(null)
        private set

    fun open(key: Any): Boolean {
        if (openKey == key) return false
        openKey = key
        return true
    }

    fun close(): Boolean {
        if (openKey == null) return false
        openKey = null
        return true
    }

    fun isOpen(key: Any): Boolean = openKey == key
}

@Composable
fun rememberSmartSwipeMenuState(): SmartSwipeMenuState = remember { SmartSwipeMenuState() }

@Composable
fun SmartSwipeMenu(
    key: Any,
    state: SmartSwipeMenuState,
    modifier: Modifier = Modifier,
    menuWidth: Dp = 144.dp,
    enabled: Boolean = true,
    threshold: Float = 0.35f,
    revealMode: SmartSwipeMenuRevealMode = SmartSwipeMenuRevealMode.FixedMenu,
    onOpened: () -> Unit = {},
    menuContent: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    require(threshold in 0f..1f) { "threshold must be between 0 and 1." }
    val widthPx = with(LocalDensity.current) { menuWidth.toPx() }
    var offset by remember(key, widthPx) {
        mutableFloatStateOf(if (state.isOpen(key)) -widthPx else 0f)
    }
    var dragging by remember(key) { mutableStateOf(false) }
    val restingOffset = if (state.isOpen(key)) -widthPx else 0f
    LaunchedEffect(restingOffset, dragging) {
        if (!dragging) {
            animate(
                initialValue = offset,
                targetValue = restingOffset,
                animationSpec = tween(durationMillis = 200, easing = LinearOutSlowInEasing),
            ) { value, _ -> offset = value }
        }
    }
    val swipeModifier = if (enabled) {
        Modifier.pointerInput(key, widthPx, threshold) {
            detectHorizontalDragGestures(
                onDragStart = { dragging = true },
                onDragCancel = { dragging = false },
                onDragEnd = {
                    val shouldOpen = abs(offset) >= widthPx * threshold
                    if (shouldOpen) {
                        if (state.open(key)) onOpened()
                    } else {
                        state.close()
                    }
                    dragging = false
                },
            ) { change, dragAmount ->
                change.consume()
                offset = (offset + dragAmount).coerceIn(-widthPx, 0f)
            }
        }
    } else {
        Modifier
    }
    val menuTranslation = when (revealMode) {
        SmartSwipeMenuRevealMode.FixedMenu -> 0f
        SmartSwipeMenuRevealMode.SlidingMenu -> widthPx + offset
    }
    val contentTranslation = when (revealMode) {
        SmartSwipeMenuRevealMode.FixedMenu -> offset
        SmartSwipeMenuRevealMode.SlidingMenu -> 0f
    }
    Box(modifier = modifier.fillMaxWidth().clipToBounds()) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(menuWidth)
                .graphicsLayer { translationX = menuTranslation }
                .zIndex(if (revealMode == SmartSwipeMenuRevealMode.SlidingMenu) 1f else 0f),
            content = menuContent,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = contentTranslation }
                .zIndex(if (revealMode == SmartSwipeMenuRevealMode.FixedMenu) 1f else 0f)
                .then(swipeModifier),
            content = content,
        )
    }
}
