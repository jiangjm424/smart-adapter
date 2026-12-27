package jm.droid.lib.smartadapter.compose

import androidx.compose.runtime.Composable

internal sealed interface PreparedItem {
    val position: SmartItemPosition
    val key: Any?
    val contentType: Any?
    val sticky: Boolean

    @Composable
    fun Content(
        emptyContent: (@Composable () -> Unit)?,
        extension: SmartComposeItemExtension?,
        onEvent: (SmartComposeEvent) -> Unit,
    )

    fun span(maxLineSpan: Int): Int
}

internal class PreparedRenderedItem(
    private val resolved: SmartResolvedItem,
) : PreparedItem {
    override val position: SmartItemPosition = resolved.position
    override val key: Any? = resolved.key
    override val contentType: Any? = resolved.contentType
    override val sticky: Boolean = resolved.isSticky

    @Composable
    override fun Content(
        emptyContent: (@Composable () -> Unit)?,
        extension: SmartComposeItemExtension?,
        onEvent: (SmartComposeEvent) -> Unit,
    ) {
        resolved.Content(extension, onEvent)
    }

    override fun span(maxLineSpan: Int): Int = resolved.span(maxLineSpan)
}

internal class PreparedEmptyItem(
    override val position: SmartItemPosition,
) : PreparedItem {
    override val key: Any? = null
    override val contentType: Any = EmptyContentType
    override val sticky: Boolean = false

    @Composable
    override fun Content(
        emptyContent: (@Composable () -> Unit)?,
        extension: SmartComposeItemExtension?,
        onEvent: (SmartComposeEvent) -> Unit,
    ) {
        emptyContent?.invoke()
    }

    override fun span(maxLineSpan: Int): Int = maxLineSpan
}

private data object EmptyContentType

internal fun SmartListContent.prepareItems(
    registry: SmartComposeRegistry,
    includeEmpty: Boolean,
): List<PreparedItem> {
    val prepared = buildList {
        fun append(items: List<Any>, section: SmartItemSection) {
            items.forEachIndexed { sectionIndex, item ->
                val position = SmartItemPosition(
                    index = size,
                    section = section,
                    sectionIndex = sectionIndex,
                    dataIndex = sectionIndex.takeIf { section == SmartItemSection.BODY },
                )
                add(
                    PreparedRenderedItem(
                        resolved = registry.resolve(item, position),
                    ),
                )
            }
        }

        append(headers, SmartItemSection.HEADER)
        if (items.isEmpty() && includeEmpty) {
            add(
                PreparedEmptyItem(
                    SmartItemPosition(
                        index = size,
                        section = SmartItemSection.BODY,
                        sectionIndex = 0,
                        dataIndex = null,
                    ),
                ),
            )
        } else {
            append(items, SmartItemSection.BODY)
        }
        append(footers, SmartItemSection.FOOTER)
    }
    validateUniqueKeys(prepared)
    return prepared
}

private fun validateUniqueKeys(items: List<PreparedItem>) {
    val positionsByKey = mutableMapOf<Any, SmartItemPosition>()
    items.forEach { item ->
        val key = item.key ?: return@forEach
        val previous = positionsByKey.put(key, item.position)
        if (previous != null) {
            throw DuplicateItemKeyException(key, previous, item.position)
        }
    }
}
