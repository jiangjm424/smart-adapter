package jm.droid.lib.smartadapter.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * [itemModifier] wraps every emitted item, including sticky headers and empty content, so callers
 * can apply lazy-layout modifiers such as `Modifier.animateItem()` that are only available inside
 * the item scope. Pass `null` to render item content without a wrapper.
 */
fun LazyListScope.smartItems(
    content: SmartListContent,
    registry: SmartComposeRegistry,
    emptyContent: (@Composable () -> Unit)? = null,
    extension: SmartComposeItemExtension? = null,
    itemModifier: (LazyItemScope.(SmartItemPosition) -> Modifier)? = null,
    onEvent: (SmartComposeEvent) -> Unit = {},
) {
    val items = content.prepareItems(registry, includeEmpty = emptyContent != null)
    appendListItems(items, emptyContent, extension, itemModifier, onEvent)
}

fun LazyGridScope.smartItems(
    content: SmartListContent,
    registry: SmartComposeRegistry,
    emptyContent: (@Composable () -> Unit)? = null,
    extension: SmartComposeItemExtension? = null,
    itemModifier: (LazyGridItemScope.(SmartItemPosition) -> Modifier)? = null,
    onEvent: (SmartComposeEvent) -> Unit = {},
) {
    val items = content.prepareItems(registry, includeEmpty = emptyContent != null)
    appendGridItems(items, emptyContent, extension, itemModifier, onEvent)
}

fun LazyStaggeredGridScope.smartItems(
    content: SmartListContent,
    registry: SmartComposeRegistry,
    laneCount: Int,
    emptyContent: (@Composable () -> Unit)? = null,
    extension: SmartComposeItemExtension? = null,
    itemModifier: (LazyStaggeredGridItemScope.(SmartItemPosition) -> Modifier)? = null,
    onEvent: (SmartComposeEvent) -> Unit = {},
) {
    require(laneCount > 0) { "laneCount must be greater than zero." }
    val items = content.prepareItems(registry, includeEmpty = emptyContent != null)
    require(items.none(PreparedItem::sticky)) {
        "Sticky items are not supported by LazyVerticalStaggeredGrid."
    }
    var index = 0
    while (index < items.size) {
        val start = index
        val hasKeys = items[start].key != null
        while (index < items.size && (items[index].key != null) == hasKeys) {
            index++
        }
        items(
            count = index - start,
            key = if (hasKeys) {
                { localIndex -> requireNotNull(items[start + localIndex].key) }
            } else {
                null
            },
            contentType = { localIndex -> items[start + localIndex].contentType },
            span = { localIndex ->
                val span = items[start + localIndex].span(laneCount)
                require(span == 1 || span == laneCount) {
                    "Staggered grid items must use one lane or all $laneCount lanes; was $span."
                }
                if (span == laneCount) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane
            },
        ) { localIndex ->
            val item = items[start + localIndex]
            ItemHost(itemModifier?.invoke(this, item.position)) {
                item.Content(emptyContent, extension, onEvent)
            }
        }
    }
}

@Composable
private fun ItemHost(modifier: Modifier?, content: @Composable () -> Unit) {
    if (modifier == null) {
        content()
    } else {
        Box(modifier) { content() }
    }
}

private fun LazyListScope.appendListItems(
    prepared: List<PreparedItem>,
    emptyContent: (@Composable () -> Unit)?,
    extension: SmartComposeItemExtension?,
    itemModifier: (LazyItemScope.(SmartItemPosition) -> Modifier)?,
    onEvent: (SmartComposeEvent) -> Unit,
) {
    var index = 0
    while (index < prepared.size) {
        val item = prepared[index]
        if (item.sticky) {
            stickyHeader(
                key = item.key,
                contentType = item.contentType,
            ) {
                ItemHost(itemModifier?.invoke(this, item.position)) {
                    item.Content(emptyContent, extension, onEvent)
                }
            }
            index++
            continue
        }

        val start = index
        val hasKeys = item.key != null
        while (
            index < prepared.size &&
            !prepared[index].sticky &&
            (prepared[index].key != null) == hasKeys
        ) {
            index++
        }
        items(
            count = index - start,
            key = if (hasKeys) {
                { localIndex -> requireNotNull(prepared[start + localIndex].key) }
            } else {
                null
            },
            contentType = { localIndex -> prepared[start + localIndex].contentType },
        ) { localIndex ->
            val current = prepared[start + localIndex]
            ItemHost(itemModifier?.invoke(this, current.position)) {
                current.Content(emptyContent, extension, onEvent)
            }
        }
    }
}

private fun LazyGridScope.appendGridItems(
    prepared: List<PreparedItem>,
    emptyContent: (@Composable () -> Unit)?,
    extension: SmartComposeItemExtension?,
    itemModifier: (LazyGridItemScope.(SmartItemPosition) -> Modifier)?,
    onEvent: (SmartComposeEvent) -> Unit,
) {
    var index = 0
    while (index < prepared.size) {
        val item = prepared[index]
        if (item.sticky) {
            stickyHeader(
                key = item.key,
                contentType = item.contentType,
            ) {
                ItemHost(itemModifier?.invoke(this, item.position)) {
                    item.Content(emptyContent, extension, onEvent)
                }
            }
            index++
            continue
        }

        val start = index
        val hasKeys = item.key != null
        while (
            index < prepared.size &&
            !prepared[index].sticky &&
            (prepared[index].key != null) == hasKeys
        ) {
            index++
        }
        items(
            count = index - start,
            key = if (hasKeys) {
                { localIndex -> requireNotNull(prepared[start + localIndex].key) }
            } else {
                null
            },
            span = { localIndex ->
                GridItemSpan(prepared[start + localIndex].span(maxLineSpan))
            },
            contentType = { localIndex -> prepared[start + localIndex].contentType },
        ) { localIndex ->
            val current = prepared[start + localIndex]
            ItemHost(itemModifier?.invoke(this, current.position)) {
                current.Content(emptyContent, extension, onEvent)
            }
        }
    }
}
