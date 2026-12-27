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

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.view.View
import androidx.annotation.Px
import androidx.recyclerview.widget.RecyclerView
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

class TreeGroupBackgroundDecoration(
    private val treeController: SmartTreeController,
    private val background: Drawable,
    @Px private val horizontalInset: Int = 0,
    private val clipChildrenToGroupBounds: Boolean = false,
) : RecyclerView.ItemDecoration() {

    private val nodeInfoByView = WeakHashMap<View, VisibleTreeNodeInfo>()
    private val clippedChildren: MutableSet<View> =
        Collections.newSetFromMap(WeakHashMap())
    private val groupHeightAnimations = mutableMapOf<Any, GroupHeightAnimation>()
    private var drawGeneration = 0L

    init {
        require(horizontalInset >= 0) { "horizontalInset must not be negative." }
    }

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        drawGeneration++
        val groups = linkedMapOf<Any, GroupBounds>()
        val visibleChildren = mutableListOf<VisibleChild>()
        for (index in 0 until parent.childCount) {
            val child = parent.getChildAt(index)
            val holder = parent.getChildViewHolder(child)
            val adapterPosition = holder.bindingAdapterPosition
            val currentHolder = if (adapterPosition == RecyclerView.NO_POSITION) {
                null
            } else {
                parent.findViewHolderForAdapterPosition(adapterPosition)
            }
            val presentedInfo = if (
                adapterPosition != RecyclerView.NO_POSITION &&
                (currentHolder == null || currentHolder === holder)
            ) {
                treeController.visibleNodeInfoAtAdapterPosition(adapterPosition)
            } else {
                null
            }
            if (clipChildrenToGroupBounds && presentedInfo != null) {
                nodeInfoByView[child] = presentedInfo
            }
            val info = presentedInfo ?: nodeInfoByView[child]?.takeIf {
                clipChildrenToGroupBounds
            } ?: continue
            val bounds = groups.getOrPut(info.groupKey) { GroupBounds(info.groupKey) }
            val translationY = child.translationY
            val visualTop = floor(child.top + translationY).toInt()
            val visualBottom = ceil(child.bottom + translationY).toInt()
            if (presentedInfo != null) {
                bounds.firstAdapterPosition = minOf(bounds.firstAdapterPosition, adapterPosition)
            }
            bounds.top = minOf(bounds.top, visualTop)
            bounds.bottom = maxOf(bounds.bottom, visualBottom)
            if (presentedInfo != null && info.groupPosition.isStart) {
                bounds.startVisible = true
                bounds.layoutStartTop = child.top
                bounds.visualStartTop = visualTop
            }
            if (presentedInfo != null && info.groupPosition.isEnd) {
                bounds.endVisible = true
                bounds.layoutEndBottom = child.bottom
            }
            visibleChildren += VisibleChild(child, info.groupKey, visualTop)
        }

        val left = parent.paddingLeft + horizontalInset
        val right = parent.width - parent.paddingRight - horizontalInset
        if (left >= right) {
            clearClips()
            return
        }
        val orderedGroups = groups.values.sortedBy(GroupBounds::firstAdapterPosition)
        orderedGroups.forEachIndexed { index, bounds ->
            bounds.drawTop = if (bounds.startVisible) {
                bounds.visualStartTop ?: bounds.top
            } else {
                -parent.height
            }
            val followingBottom = orderedGroups.getOrNull(index + 1)?.let(bounds::bottomBefore)
            val animatedBottom = if (clipChildrenToGroupBounds) {
                bounds.animatedBottom(parent)
            } else {
                null
            }
            bounds.drawBottom = followingBottom ?: if (bounds.endVisible) {
                animatedBottom ?: bounds.bottom
            } else {
                parent.height * 2
            }
            background.setBounds(left, bounds.drawTop, right, bounds.drawBottom)
            background.draw(canvas)
        }
        if (clipChildrenToGroupBounds) {
            clipChildren(visibleChildren, groups)
        }
    }

    private fun GroupBounds.animatedBottom(parent: RecyclerView): Int? {
        val startTop = layoutStartTop ?: return null
        val endBottom = layoutEndBottom ?: return null
        val visualTop = visualStartTop ?: return null
        val targetHeight = (endBottom - startTop).coerceAtLeast(0)
        val animation = groupHeightAnimations.getOrPut(groupKey) {
            GroupHeightAnimation(targetHeight.toFloat())
        }
        val wasObservedInPreviousDraw = animation.lastObservedGeneration == drawGeneration - 1
        animation.lastObservedGeneration = drawGeneration
        if (animation.targetHeight != targetHeight) {
            animation.animator?.cancel()
            animation.targetHeight = targetHeight
            val duration = parent.itemAnimator?.moveDuration ?: 0L
            if (!wasObservedInPreviousDraw || duration == 0L) {
                animation.currentHeight = targetHeight.toFloat()
                animation.animator = null
            } else {
                animation.animator = ValueAnimator.ofFloat(
                    animation.currentHeight,
                    targetHeight.toFloat(),
                ).apply {
                    this.duration = duration
                    addUpdateListener {
                        animation.currentHeight = it.animatedValue as Float
                        parent.postInvalidateOnAnimation()
                    }
                    start()
                }
            }
        }
        return visualTop + animation.currentHeight.roundToInt()
    }

    private fun clipChildren(
        visibleChildren: List<VisibleChild>,
        groups: Map<Any, GroupBounds>,
    ) {
        val visibleViews = visibleChildren.mapTo(mutableSetOf(), VisibleChild::view)
        clippedChildren.removeAll { view ->
            if (view in visibleViews) return@removeAll false
            view.clipBounds = null
            true
        }
        visibleChildren.forEach { child ->
            val bounds = groups[child.groupKey] ?: return@forEach
            val clipTop = (bounds.drawTop - child.visualTop).coerceIn(0, child.view.height)
            val clipBottom = (bounds.drawBottom - child.visualTop)
                .coerceIn(clipTop, child.view.height)
            if (clipTop == 0 && clipBottom == child.view.height) {
                child.view.clipBounds = null
                clippedChildren.remove(child.view)
            } else {
                child.view.clipBounds = Rect(0, clipTop, child.view.width, clipBottom)
                clippedChildren += child.view
            }
        }
    }

    private fun clearClips() {
        clippedChildren.forEach { it.clipBounds = null }
        clippedChildren.clear()
    }

    private class GroupBounds(val groupKey: Any) {
        var top: Int = Int.MAX_VALUE
        var bottom: Int = Int.MIN_VALUE
        var firstAdapterPosition: Int = Int.MAX_VALUE
        var startVisible: Boolean = false
        var endVisible: Boolean = false
        var layoutStartTop: Int? = null
        var layoutEndBottom: Int? = null
        var visualStartTop: Int? = null
        var drawTop: Int = Int.MIN_VALUE
        var drawBottom: Int = Int.MAX_VALUE

        fun bottomBefore(next: GroupBounds): Int? {
            if (!endVisible || !next.startVisible) return null
            val endBottom = layoutEndBottom ?: return null
            val nextLayoutTop = next.layoutStartTop ?: return null
            val nextVisualTop = next.visualStartTop ?: return null
            val restingGap = nextLayoutTop - endBottom
            if (restingGap < 0) return null
            return (nextVisualTop - restingGap).coerceAtLeast(visualStartTop ?: top)
        }
    }

    private class GroupHeightAnimation(initialHeight: Float) {
        var currentHeight: Float = initialHeight
        var targetHeight: Int = initialHeight.roundToInt()
        var animator: ValueAnimator? = null
        var lastObservedGeneration: Long = Long.MIN_VALUE
    }

    private data class VisibleChild(
        val view: View,
        val groupKey: Any,
        val visualTop: Int,
    )

    private val TreeGroupPosition.isStart: Boolean
        get() = this == TreeGroupPosition.Single || this == TreeGroupPosition.Start

    private val TreeGroupPosition.isEnd: Boolean
        get() = this == TreeGroupPosition.Single || this == TreeGroupPosition.End
}
