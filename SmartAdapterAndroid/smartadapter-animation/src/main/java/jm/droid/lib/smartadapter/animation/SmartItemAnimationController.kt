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

package jm.droid.lib.smartadapter.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.TimeInterpolator
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.recyclerview.widget.RecyclerView
import java.util.WeakHashMap

class SmartItemAnimationController(
    private val recyclerView: RecyclerView,
    private val animation: SmartItemAnimation,
    private val duration: Long = 300L,
    private val delayBetweenItems: Long = 30L,
    private val animateOnce: Boolean = true,
    private val interpolator: TimeInterpolator = DecelerateInterpolator(),
) : RecyclerView.OnChildAttachStateChangeListener {
    private val animatedKeys = mutableSetOf<Long>()
    private val runningAnimations = WeakHashMap<View, AnimatorSet>()
    private var attached = true

    init {
        require(duration >= 0) { "duration must not be negative" }
        require(delayBetweenItems >= 0) { "delayBetweenItems must not be negative" }
        recyclerView.addOnChildAttachStateChangeListener(this)
        repeat(recyclerView.childCount) { index -> animate(recyclerView.getChildAt(index)) }
    }

    override fun onChildViewAttachedToWindow(view: View) {
        animate(view)
    }

    override fun onChildViewDetachedFromWindow(view: View) {
        runningAnimations.remove(view)?.end()
    }

    @JvmOverloads
    fun reset(reanimateVisibleItems: Boolean = false) {
        animatedKeys.clear()
        if (reanimateVisibleItems) {
            repeat(recyclerView.childCount) { index -> animate(recyclerView.getChildAt(index)) }
        }
    }

    fun detach() {
        if (!attached) return
        attached = false
        recyclerView.removeOnChildAttachStateChangeListener(this)
        runningAnimations.values.toList().forEach(AnimatorSet::end)
        runningAnimations.clear()
    }

    private fun animate(view: View) {
        if (!attached) return
        val holder = recyclerView.getChildViewHolder(view)
        val position = holder.bindingAdapterPosition
        if (position == RecyclerView.NO_POSITION) return
        val adapter = recyclerView.adapter ?: return
        val key = if (adapter.hasStableIds()) adapter.getItemId(position) else position.toLong()
        if (animateOnce && key in animatedKeys) return
        val animators = animation.createAnimators(view)
        if (animators.isEmpty()) return
        if (animateOnce) animatedKeys += key
        runningAnimations.remove(view)?.end()
        AnimatorSet().apply {
            playTogether(animators)
            duration = this@SmartItemAnimationController.duration
            startDelay = delayBetweenItems * position.coerceAtMost(MAX_STAGGERED_POSITION)
            interpolator = this@SmartItemAnimationController.interpolator
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        runningAnimations.remove(view)
                    }
                },
            )
            runningAnimations[view] = this
            start()
        }
    }

    private companion object {
        const val MAX_STAGGERED_POSITION = 10
    }
}

@JvmOverloads
fun RecyclerView.installItemAnimation(
    animation: SmartItemAnimation,
    duration: Long = 300L,
    delayBetweenItems: Long = 30L,
    animateOnce: Boolean = true,
    interpolator: TimeInterpolator = DecelerateInterpolator(),
): SmartItemAnimationController {
    return SmartItemAnimationController(
        recyclerView = this,
        animation = animation,
        duration = duration,
        delayBetweenItems = delayBetweenItems,
        animateOnce = animateOnce,
        interpolator = interpolator,
    )
}
