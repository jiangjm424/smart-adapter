package jm.droid.lib.smartadapter.compose.paging

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import jm.droid.lib.smartadapter.compose.SmartComposeEvent
import jm.droid.lib.smartadapter.compose.SmartComposeItemExtension
import jm.droid.lib.smartadapter.compose.SmartComposeRegistry
import jm.droid.lib.smartadapter.compose.SmartItemPosition
import jm.droid.lib.smartadapter.compose.SmartResolvedItem

fun <T : Any> LazyListScope.smartItems(
    pagingItems: LazyPagingItems<T>,
    registry: SmartComposeRegistry,
    headers: List<Any> = emptyList(),
    footers: List<Any> = emptyList(),
    emptyContent: (@Composable () -> Unit)? = null,
    placeholderContent: (@Composable (SmartItemPosition) -> Unit)? = null,
    extension: SmartComposeItemExtension? = null,
    onEvent: (SmartComposeEvent) -> Unit = {},
) {
    val prepared = preparePagingContent(
        pagingItems = pagingItems,
        registry = registry,
        headers = headers,
        footers = footers,
        hasEmptyContent = emptyContent != null,
    )
    prepared.headers.forEach { appendResolvedItem(it, extension, onEvent) }
    if (prepared.showEmpty) {
        item(contentType = EmptyPagingContentType) {
            emptyContent?.invoke()
        }
    } else {
        appendPagingBody(pagingItems, prepared, placeholderContent, extension, onEvent)
    }
    prepared.footers.forEach { appendResolvedItem(it, extension, onEvent) }
}

fun <T : Any> LazyGridScope.smartItems(
    pagingItems: LazyPagingItems<T>,
    registry: SmartComposeRegistry,
    headers: List<Any> = emptyList(),
    footers: List<Any> = emptyList(),
    emptyContent: (@Composable () -> Unit)? = null,
    placeholderContent: (@Composable (SmartItemPosition) -> Unit)? = null,
    extension: SmartComposeItemExtension? = null,
    onEvent: (SmartComposeEvent) -> Unit = {},
) {
    val prepared = preparePagingContent(
        pagingItems = pagingItems,
        registry = registry,
        headers = headers,
        footers = footers,
        hasEmptyContent = emptyContent != null,
    )
    prepared.headers.forEach { appendResolvedItem(it, extension, onEvent) }
    if (prepared.showEmpty) {
        item(
            span = { GridItemSpan(maxLineSpan) },
            contentType = EmptyPagingContentType,
        ) {
            emptyContent?.invoke()
        }
    } else {
        appendPagingBody(pagingItems, prepared, placeholderContent, extension, onEvent)
    }
    prepared.footers.forEach { appendResolvedItem(it, extension, onEvent) }
}

private fun LazyListScope.appendResolvedItem(
    item: SmartResolvedItem,
    extension: SmartComposeItemExtension?,
    onEvent: (SmartComposeEvent) -> Unit,
) {
    if (item.isSticky) {
        stickyHeader(
            key = item.key,
            contentType = item.contentType,
        ) {
            item.Content(extension, onEvent)
        }
    } else {
        item(
            key = item.key,
            contentType = item.contentType,
        ) {
            item.Content(extension, onEvent)
        }
    }
}

private fun LazyGridScope.appendResolvedItem(
    item: SmartResolvedItem,
    extension: SmartComposeItemExtension?,
    onEvent: (SmartComposeEvent) -> Unit,
) {
    if (item.isSticky) {
        stickyHeader(
            key = item.key,
            contentType = item.contentType,
        ) {
            item.Content(extension, onEvent)
        }
    } else {
        item(
            key = item.key,
            span = { GridItemSpan(item.span(maxLineSpan)) },
            contentType = item.contentType,
        ) {
            item.Content(extension, onEvent)
        }
    }
}

private fun <T : Any> LazyListScope.appendPagingBody(
    pagingItems: LazyPagingItems<T>,
    prepared: PreparedPagingContent<T>,
    placeholderContent: (@Composable (SmartItemPosition) -> Unit)?,
    extension: SmartComposeItemExtension?,
    onEvent: (SmartComposeEvent) -> Unit,
) {
    val key = prepared.itemKey(pagingItems)
    val contentType = pagingItems.itemContentType(prepared::contentTypeFor)
    var start = 0
    prepared.stickyBodyIndices.forEach { stickyIndex ->
        appendPagingSegment(
            pagingItems = pagingItems,
            prepared = prepared,
            start = start,
            endExclusive = stickyIndex,
            key = key,
            contentType = contentType,
            placeholderContent = placeholderContent,
            extension = extension,
            onEvent = onEvent,
        )
        val stickyItem = requireNotNull(prepared.bodyByIndex[stickyIndex])
        stickyHeader(
            key = stickyItem.key ?: throw PagingItemKeyException(stickyItem.itemClass),
            contentType = stickyItem.contentType,
        ) {
            stickyItem.Content(extension, onEvent)
        }
        start = stickyIndex + 1
    }
    appendPagingSegment(
        pagingItems = pagingItems,
        prepared = prepared,
        start = start,
        endExclusive = pagingItems.itemCount,
        key = key,
        contentType = contentType,
        placeholderContent = placeholderContent,
        extension = extension,
        onEvent = onEvent,
    )
}

private fun <T : Any> LazyGridScope.appendPagingBody(
    pagingItems: LazyPagingItems<T>,
    prepared: PreparedPagingContent<T>,
    placeholderContent: (@Composable (SmartItemPosition) -> Unit)?,
    extension: SmartComposeItemExtension?,
    onEvent: (SmartComposeEvent) -> Unit,
) {
    val key = prepared.itemKey(pagingItems)
    val contentType = pagingItems.itemContentType(prepared::contentTypeFor)
    var start = 0
    prepared.stickyBodyIndices.forEach { stickyIndex ->
        appendPagingSegment(
            pagingItems = pagingItems,
            prepared = prepared,
            start = start,
            endExclusive = stickyIndex,
            key = key,
            contentType = contentType,
            placeholderContent = placeholderContent,
            extension = extension,
            onEvent = onEvent,
        )
        val stickyItem = requireNotNull(prepared.bodyByIndex[stickyIndex])
        stickyHeader(
            key = stickyItem.key ?: throw PagingItemKeyException(stickyItem.itemClass),
            contentType = stickyItem.contentType,
        ) {
            stickyItem.Content(extension, onEvent)
        }
        start = stickyIndex + 1
    }
    appendPagingSegment(
        pagingItems = pagingItems,
        prepared = prepared,
        start = start,
        endExclusive = pagingItems.itemCount,
        key = key,
        contentType = contentType,
        placeholderContent = placeholderContent,
        extension = extension,
        onEvent = onEvent,
    )
}

private fun <T : Any> LazyListScope.appendPagingSegment(
    pagingItems: LazyPagingItems<T>,
    prepared: PreparedPagingContent<T>,
    start: Int,
    endExclusive: Int,
    key: (Int) -> Any,
    contentType: (Int) -> Any?,
    placeholderContent: (@Composable (SmartItemPosition) -> Unit)?,
    extension: SmartComposeItemExtension?,
    onEvent: (SmartComposeEvent) -> Unit,
) {
    if (start >= endExclusive) return
    items(
        count = endExclusive - start,
        key = { localIndex -> key(start + localIndex) },
        contentType = { localIndex -> contentType(start + localIndex) },
    ) { localIndex ->
        val dataIndex = start + localIndex
        val item = pagingItems[dataIndex]
        if (item == null) {
            placeholderContent?.invoke(prepared.positionFor(dataIndex))
        } else {
            prepared.resolveBody(item, dataIndex).Content(extension, onEvent)
        }
    }
}

private fun <T : Any> LazyGridScope.appendPagingSegment(
    pagingItems: LazyPagingItems<T>,
    prepared: PreparedPagingContent<T>,
    start: Int,
    endExclusive: Int,
    key: (Int) -> Any,
    contentType: (Int) -> Any?,
    placeholderContent: (@Composable (SmartItemPosition) -> Unit)?,
    extension: SmartComposeItemExtension?,
    onEvent: (SmartComposeEvent) -> Unit,
) {
    if (start >= endExclusive) return
    items(
        count = endExclusive - start,
        key = { localIndex -> key(start + localIndex) },
        span = { localIndex ->
            val dataIndex = start + localIndex
            GridItemSpan(prepared.bodyByIndex[dataIndex]?.span(maxLineSpan) ?: 1)
        },
        contentType = { localIndex -> contentType(start + localIndex) },
    ) { localIndex ->
        val dataIndex = start + localIndex
        val item = pagingItems[dataIndex]
        if (item == null) {
            placeholderContent?.invoke(prepared.positionFor(dataIndex))
        } else {
            prepared.resolveBody(item, dataIndex).Content(extension, onEvent)
        }
    }
}

private data object EmptyPagingContentType
