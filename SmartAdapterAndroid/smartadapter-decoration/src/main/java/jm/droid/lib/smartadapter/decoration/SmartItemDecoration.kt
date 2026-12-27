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

package jm.droid.lib.smartadapter.decoration

import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.view.View
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import jm.droid.lib.smartadapter.stick.StickItemLayoutManager
import kotlin.math.roundToInt

class SmartItemDecoration(
    horizontalSpacing: Int = 0,
    verticalSpacing: Int = 0,
    private val verticalDivider: Drawable? = null,
    private val horizontalDivider: Drawable? = null,
    private val includeEdge: Boolean = false,
) : RecyclerView.ItemDecoration() {
    private val resolvedHorizontalSpacing = spacing(
        horizontalSpacing,
        verticalDivider?.intrinsicWidth,
    )
    private val resolvedVerticalSpacing = spacing(
        verticalSpacing,
        horizontalDivider?.intrinsicHeight,
    )
    private val itemOffsets = Rect()
    private val itemBounds = Rect()

    init {
        require(horizontalSpacing >= 0) { "horizontalSpacing must not be negative" }
        require(verticalSpacing >= 0) { "verticalSpacing must not be negative" }
    }

    override fun getItemOffsets(
        outRect: Rect,
        view: View,
        parent: RecyclerView,
        state: RecyclerView.State,
    ) {
        val position = parent.getChildAdapterPosition(view)
        val info = layoutInfo(parent, view, position) ?: return
        if (info.orientation == RecyclerView.VERTICAL) {
            applyCrossAxis(outRect, resolvedHorizontalSpacing, info, horizontal = true)
            applyMainAxis(outRect, resolvedVerticalSpacing, info, horizontal = false)
        } else {
            applyMainAxis(outRect, resolvedHorizontalSpacing, info, horizontal = true)
            applyCrossAxis(outRect, resolvedVerticalSpacing, info, horizontal = false)
        }
    }

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        if (verticalDivider == null && horizontalDivider == null) return
        val stickLayoutManager = parent.layoutManager as? StickItemLayoutManager
        repeat(parent.childCount) { index ->
            val child = parent.getChildAt(index)
            drawDecoration(
                canvas,
                child,
                parent,
                state,
                drawMainAxis = stickLayoutManager?.isHover(child) != true,
            )
        }
    }

    private fun drawDecoration(
        canvas: Canvas,
        child: View,
        parent: RecyclerView,
        state: RecyclerView.State,
        drawMainAxis: Boolean,
    ) {
        itemOffsets.setEmpty()
        getItemOffsets(itemOffsets, child, parent, state)
        childBounds(child, itemBounds)
        val orientation = when (val manager = parent.layoutManager) {
            is LinearLayoutManager -> manager.orientation
            is StaggeredGridLayoutManager -> manager.orientation
            else -> return
        }
        if (drawMainAxis || orientation == RecyclerView.VERTICAL) {
            verticalDivider?.let { drawVerticalDivider(canvas, it, child, itemBounds, itemOffsets) }
        }
        if (drawMainAxis || orientation == RecyclerView.HORIZONTAL) {
            horizontalDivider?.let {
                drawHorizontalDivider(canvas, it, child, itemBounds, itemOffsets)
            }
        }
    }

    private fun drawVerticalDivider(
        canvas: Canvas,
        divider: Drawable,
        child: View,
        bounds: Rect,
        offsets: Rect,
    ) {
        val translationX = child.translationX.roundToInt()
        val translationY = child.translationY.roundToInt()
        if (offsets.left > 0) {
            divider.setBounds(
                bounds.left - offsets.left + translationX,
                bounds.top - offsets.top + translationY,
                bounds.left + translationX,
                bounds.bottom + offsets.bottom + translationY,
            )
            divider.draw(canvas)
        }
        if (offsets.right > 0) {
            divider.setBounds(
                bounds.right + translationX,
                bounds.top - offsets.top + translationY,
                bounds.right + offsets.right + translationX,
                bounds.bottom + offsets.bottom + translationY,
            )
            divider.draw(canvas)
        }
    }

    private fun drawHorizontalDivider(
        canvas: Canvas,
        divider: Drawable,
        child: View,
        bounds: Rect,
        offsets: Rect,
    ) {
        val translationX = child.translationX.roundToInt()
        val translationY = child.translationY.roundToInt()
        if (offsets.top > 0) {
            divider.setBounds(
                bounds.left - offsets.left + translationX,
                bounds.top - offsets.top + translationY,
                bounds.right + offsets.right + translationX,
                bounds.top + translationY,
            )
            divider.draw(canvas)
        }
        if (offsets.bottom > 0) {
            divider.setBounds(
                bounds.left - offsets.left + translationX,
                bounds.bottom + translationY,
                bounds.right + offsets.right + translationX,
                bounds.bottom + offsets.bottom + translationY,
            )
            divider.draw(canvas)
        }
    }

    private fun childBounds(child: View, outBounds: Rect) {
        val params = child.layoutParams as RecyclerView.LayoutParams
        outBounds.set(
            child.left - params.leftMargin,
            child.top - params.topMargin,
            child.right + params.rightMargin,
            child.bottom + params.bottomMargin,
        )
    }

    private fun applyCrossAxis(
        outRect: Rect,
        spacing: Int,
        info: LayoutInfo,
        horizontal: Boolean,
    ) {
        if (spacing == 0) return
        val start: Int
        val end: Int
        if (includeEdge) {
            start = spacing - spacing * info.spanIndex / info.spanCount
            end = spacing * (info.spanIndex + info.spanSize) / info.spanCount
        } else {
            start = spacing * info.spanIndex / info.spanCount
            end = spacing - spacing * (info.spanIndex + info.spanSize) / info.spanCount
        }
        if (horizontal) {
            outRect.left = start
            outRect.right = end
        } else {
            outRect.top = start
            outRect.bottom = end
        }
    }

    private fun applyMainAxis(
        outRect: Rect,
        spacing: Int,
        info: LayoutInfo,
        horizontal: Boolean,
    ) {
        if (spacing == 0) return
        val start = if (includeEdge && info.groupIndex == 0) spacing else 0
        val end = if (includeEdge || info.groupIndex < info.groupCount - 1) spacing else 0
        if (horizontal) {
            outRect.left = start
            outRect.right = end
        } else {
            outRect.top = start
            outRect.bottom = end
        }
    }

    private fun layoutInfo(parent: RecyclerView, view: View, position: Int): LayoutInfo? {
        if (position == RecyclerView.NO_POSITION) return null
        val itemCount = parent.adapter?.itemCount ?: return null
        if (itemCount == 0) return null
        return when (val manager = parent.layoutManager) {
            is GridLayoutManager -> {
                val spanCount = manager.spanCount
                val lookup = manager.spanSizeLookup
                val groupIndex = lookup.getSpanGroupIndex(position, spanCount)
                LayoutInfo(
                    orientation = manager.orientation,
                    spanIndex = lookup.getSpanIndex(position, spanCount),
                    spanSize = lookup.getSpanSize(position),
                    spanCount = spanCount,
                    groupIndex = groupIndex,
                    groupCount = lookup.getSpanGroupIndex(itemCount - 1, spanCount) + 1,
                )
            }

            is StaggeredGridLayoutManager -> {
                val spanCount = manager.spanCount
                val params = view.layoutParams as StaggeredGridLayoutManager.LayoutParams
                val groupIndex = position / spanCount
                LayoutInfo(
                    orientation = manager.orientation,
                    spanIndex = if (params.isFullSpan) 0 else params.spanIndex,
                    spanSize = if (params.isFullSpan) spanCount else 1,
                    spanCount = spanCount,
                    groupIndex = groupIndex,
                    groupCount = (itemCount + spanCount - 1) / spanCount,
                )
            }

            is LinearLayoutManager -> LayoutInfo(
                orientation = manager.orientation,
                spanIndex = 0,
                spanSize = 1,
                spanCount = 1,
                groupIndex = position,
                groupCount = itemCount,
            )

            else -> null
        }
    }

    private fun spacing(configured: Int, intrinsic: Int?): Int {
        return if (configured > 0) configured else intrinsic?.coerceAtLeast(0) ?: 0
    }

    private data class LayoutInfo(
        val orientation: Int,
        val spanIndex: Int,
        val spanSize: Int,
        val spanCount: Int,
        val groupIndex: Int,
        val groupCount: Int,
    )
}

fun RecyclerView.addSmartItemDecoration(
    horizontalSpacing: Int = 0,
    verticalSpacing: Int = 0,
    verticalDivider: Drawable? = null,
    horizontalDivider: Drawable? = null,
    includeEdge: Boolean = false,
): SmartItemDecoration {
    val decoration = SmartItemDecoration(
        horizontalSpacing = horizontalSpacing,
        verticalSpacing = verticalSpacing,
        verticalDivider = verticalDivider,
        horizontalDivider = horizontalDivider,
        includeEdge = includeEdge,
    )
    addItemDecoration(decoration)
    return decoration
}
