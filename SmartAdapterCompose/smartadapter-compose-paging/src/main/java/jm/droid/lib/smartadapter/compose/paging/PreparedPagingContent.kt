package jm.droid.lib.smartadapter.compose.paging

import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import java.util.IdentityHashMap
import jm.droid.lib.smartadapter.compose.DuplicateItemKeyException
import jm.droid.lib.smartadapter.compose.SmartComposeRegistry
import jm.droid.lib.smartadapter.compose.SmartItemPosition
import jm.droid.lib.smartadapter.compose.SmartItemSection
import jm.droid.lib.smartadapter.compose.SmartResolvedItem

internal class PreparedPagingContent<T : Any>(
    val headers: List<SmartResolvedItem>,
    val bodyByIndex: Map<Int, SmartResolvedItem>,
    private val bodyByIdentity: IdentityHashMap<T, SmartResolvedItem>,
    val footers: List<SmartResolvedItem>,
    val showEmpty: Boolean,
    private val headerCount: Int,
    private val registry: SmartComposeRegistry,
) {
    val stickyBodyIndices: List<Int> = bodyByIndex
        .filterValues(SmartResolvedItem::isSticky)
        .keys
        .sorted()

    fun positionFor(dataIndex: Int): SmartItemPosition {
        return SmartItemPosition(
            index = headerCount + dataIndex,
            section = SmartItemSection.BODY,
            sectionIndex = dataIndex,
            dataIndex = dataIndex,
        )
    }

    fun resolveBody(item: T, dataIndex: Int): SmartResolvedItem {
        return bodyByIndex[dataIndex] ?: registry.resolve(item, positionFor(dataIndex))
    }

    fun itemKey(pagingItems: LazyPagingItems<T>): (Int) -> Any {
        val defaultKey = pagingItems.itemKey()
        return { dataIndex ->
            val item = pagingItems.peek(dataIndex)
            if (item == null) {
                defaultKey(dataIndex)
            } else {
                val resolved = resolveBody(item, dataIndex)
                resolved.key ?: throw PagingItemKeyException(resolved.itemClass)
            }
        }
    }

    fun contentTypeFor(item: T): Any? {
        return bodyByIdentity[item]?.contentType
            ?: registry.resolve(
                item,
                SmartItemPosition(
                    index = -1,
                    section = SmartItemSection.BODY,
                    sectionIndex = -1,
                    dataIndex = null,
                ),
            ).contentType
    }
}

internal fun <T : Any> preparePagingContent(
    pagingItems: LazyPagingItems<T>,
    registry: SmartComposeRegistry,
    headers: List<Any>,
    footers: List<Any>,
    hasEmptyContent: Boolean,
): PreparedPagingContent<T> {
    val resolvedHeaders = headers.mapIndexed { index, item ->
        registry.resolve(
            item,
            SmartItemPosition(
                index = index,
                section = SmartItemSection.HEADER,
                sectionIndex = index,
                dataIndex = null,
            ),
        )
    }
    val bodyByIndex = linkedMapOf<Int, SmartResolvedItem>()
    val bodyByIdentity = IdentityHashMap<T, SmartResolvedItem>()
    val snapshot = pagingItems.itemSnapshotList
    snapshot.items.forEachIndexed { localIndex, item ->
        val dataIndex = snapshot.placeholdersBefore + localIndex
        val resolved = registry.resolve(
            item,
            SmartItemPosition(
                index = headers.size + dataIndex,
                section = SmartItemSection.BODY,
                sectionIndex = dataIndex,
                dataIndex = dataIndex,
            ),
        )
        bodyByIndex[dataIndex] = resolved
        bodyByIdentity[item] = resolved
    }
    val showEmpty = hasEmptyContent && pagingItems.itemCount == 0
    val bodyDisplayCount = if (showEmpty) 1 else pagingItems.itemCount
    val resolvedFooters = footers.mapIndexed { index, item ->
        registry.resolve(
            item,
            SmartItemPosition(
                index = headers.size + bodyDisplayCount + index,
                section = SmartItemSection.FOOTER,
                sectionIndex = index,
                dataIndex = null,
            ),
        )
    }
    validateUniqueKnownKeys(resolvedHeaders + bodyByIndex.values + resolvedFooters)
    return PreparedPagingContent(
        headers = resolvedHeaders,
        bodyByIndex = bodyByIndex,
        bodyByIdentity = bodyByIdentity,
        footers = resolvedFooters,
        showEmpty = showEmpty,
        headerCount = headers.size,
        registry = registry,
    )
}

private fun validateUniqueKnownKeys(items: List<SmartResolvedItem>) {
    val positionsByKey = mutableMapOf<Any, SmartItemPosition>()
    items.forEach { item ->
        val key = item.key ?: return@forEach
        val previous = positionsByKey.put(key, item.position)
        if (previous != null) {
            throw DuplicateItemKeyException(key, previous, item.position)
        }
    }
}
