package jm.droid.lib.smartadapter.compose.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import jm.droid.lib.smartadapter.compose.SmartComposeItemExtension
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope
import kotlinx.coroutines.delay

enum class SmartItemAnimation {
    FadeIn,
    SlideFromBottom,
    ScaleIn,
}

@Stable
class SmartItemAnimationState internal constructor() {
    private val animatedKeys = mutableSetOf<Any>()
    internal var replayToken by mutableIntStateOf(0)
        private set

    fun replay() {
        animatedKeys.clear()
        replayToken++
    }

    /**
     * Marks [keys] as already animated so they appear without an entry animation. Call it with the
     * keys of the initial content when only later insertions should animate.
     */
    fun markAnimated(keys: Iterable<Any>) {
        animatedKeys.addAll(keys)
    }

    internal fun wasAnimated(key: Any): Boolean = key in animatedKeys

    internal fun markAnimated(key: Any) {
        animatedKeys += key
    }
}

@Composable
fun rememberSmartItemAnimationState(): SmartItemAnimationState {
    return remember { SmartItemAnimationState() }
}

@Composable
fun rememberSmartItemAnimationExtension(
    state: SmartItemAnimationState,
    animation: SmartItemAnimation,
    durationMillis: Int = 350,
    delayBetweenItemsMillis: Int = 35,
    maxStaggeredPosition: Int = 10,
): SmartComposeItemExtension {
    require(durationMillis >= 0) { "durationMillis must not be negative." }
    require(delayBetweenItemsMillis >= 0) { "delayBetweenItemsMillis must not be negative." }
    require(maxStaggeredPosition >= 0) { "maxStaggeredPosition must not be negative." }
    val slideDistance = with(LocalDensity.current) { 24.dp.roundToPx() }
    return remember(
        state,
        animation,
        durationMillis,
        delayBetweenItemsMillis,
        maxStaggeredPosition,
        slideDistance,
    ) {
        SmartItemAnimationExtension(
            state = state,
            animation = animation,
            durationMillis = durationMillis,
            delayBetweenItemsMillis = delayBetweenItemsMillis,
            maxStaggeredPosition = maxStaggeredPosition,
            slideDistance = slideDistance,
        )
    }
}

private class SmartItemAnimationExtension(
    private val state: SmartItemAnimationState,
    private val animation: SmartItemAnimation,
    private val durationMillis: Int,
    private val delayBetweenItemsMillis: Int,
    private val maxStaggeredPosition: Int,
    private val slideDistance: Int,
) : SmartComposeItemExtension {
    @Composable
    override fun Content(scope: SmartComposeItemScope, content: @Composable () -> Unit) {
        val replayToken = state.replayToken
        val itemKey = scope.key ?: scope.position.index
        key(itemKey, replayToken) {
            val shouldAnimate = !state.wasAnimated(itemKey)
            val visibleAtOnce = !shouldAnimate || durationMillis == 0
            val progress = remember { Animatable(if (visibleAtOnce) 1f else 0f) }
            val delayMillis = delayBetweenItemsMillis * scope.position.index.coerceAtMost(maxStaggeredPosition)
            LaunchedEffect(itemKey, replayToken) {
                if (shouldAnimate) {
                    state.markAnimated(itemKey)
                    delay(delayMillis.toLong())
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = durationMillis,
                            easing = LinearOutSlowInEasing,
                        ),
                    )
                }
            }
            Box(
                modifier = Modifier.graphicsLayer {
                    when (animation) {
                        SmartItemAnimation.FadeIn -> alpha = progress.value
                        SmartItemAnimation.SlideFromBottom -> {
                            translationY = slideDistance * (1f - progress.value)
                        }
                        SmartItemAnimation.ScaleIn -> {
                            alpha = progress.value
                            scaleX = 0.8f + 0.2f * progress.value
                            scaleY = 0.8f + 0.2f * progress.value
                        }
                    }
                },
            ) {
                content()
            }
        }
    }
}
