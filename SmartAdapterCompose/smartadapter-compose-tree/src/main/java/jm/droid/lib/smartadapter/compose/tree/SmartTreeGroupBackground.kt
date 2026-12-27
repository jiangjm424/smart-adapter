package jm.droid.lib.smartadapter.compose.tree

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.smartTreeGroupBackground(
    state: LazyListState,
    controller: SmartTreeController,
    itemKey: (Any) -> Any,
    backgroundColor: Color,
    borderColor: Color = Color.Unspecified,
    borderWidth: Dp = 0.dp,
    horizontalInset: Dp = 16.dp,
    cornerRadius: Dp = 12.dp,
): Modifier = drawWithContent {
    val infoByKey = controller.visibleNodeInfoByItemKey(itemKey)
    val viewportStart = state.layoutInfo.viewportStartOffset.toFloat()
    val viewportEnd = state.layoutInfo.viewportEndOffset.toFloat()
    val radius = cornerRadius.toPx()
    val groups = linkedMapOf<Any, GroupBounds>()

    state.layoutInfo.visibleItemsInfo.forEach { item ->
        val node = infoByKey[item.key] ?: return@forEach
        val top = item.offset.toFloat()
        val bottom = top + item.size
        val bounds = groups.getOrPut(node.groupKey) { GroupBounds(top, bottom) }
        bounds.top = minOf(bounds.top, top)
        bounds.bottom = maxOf(bounds.bottom, bottom)
        bounds.hasStart = bounds.hasStart || node.groupPosition.isStart
        bounds.hasEnd = bounds.hasEnd || node.groupPosition.isEnd
    }

    groups.values.forEach { bounds ->
        val left = horizontalInset.toPx()
        val top = if (bounds.hasStart) bounds.top else viewportStart - radius
        val right = size.width - left
        val bottom = if (bounds.hasEnd) bounds.bottom else viewportEnd + radius
        val groupSize = Size(width = right - left, height = bottom - top)
        val groupOffset = Offset(left, top)
        val groupRadius = CornerRadius(radius)
        drawRoundRect(
            color = backgroundColor,
            topLeft = groupOffset,
            size = groupSize,
            cornerRadius = groupRadius,
        )
        if (borderColor != Color.Unspecified && borderWidth > 0.dp) {
            val strokeWidth = borderWidth.toPx()
            drawRoundRect(
                color = borderColor,
                topLeft = groupOffset + Offset(strokeWidth / 2, strokeWidth / 2),
                size = Size(groupSize.width - strokeWidth, groupSize.height - strokeWidth),
                cornerRadius = CornerRadius((radius - strokeWidth / 2).coerceAtLeast(0f)),
                style = Stroke(strokeWidth),
            )
        }
    }
    drawContent()
}

private class GroupBounds(
    var top: Float,
    var bottom: Float,
    var hasStart: Boolean = false,
    var hasEnd: Boolean = false,
)

private val TreeGroupPosition.isStart: Boolean
    get() = this == TreeGroupPosition.Start || this == TreeGroupPosition.Single

private val TreeGroupPosition.isEnd: Boolean
    get() = this == TreeGroupPosition.End || this == TreeGroupPosition.Single
