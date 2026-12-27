package jm.droid.lib.smartadapter.compose.tree

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import jm.droid.lib.smartadapter.compose.SmartComposeItemExtension
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope
import jm.droid.lib.smartadapter.compose.SmartItemSection

@Stable
class SmartExpansionController(
    private val itemsProvider: () -> List<Any>,
    private val keyProvider: (item: Any) -> Any,
    private val expandable: (item: Any) -> Boolean = { true },
) : SmartComposeItemExtension {
    private var expandedKeys by mutableStateOf(emptySet<Any>())

    fun toggle(item: Any): Boolean = setExpanded(item, !isExpanded(item))

    fun setExpanded(item: Any, expanded: Boolean): Boolean {
        if (!expandable(item)) return false
        val key = keyProvider(item)
        if ((key in expandedKeys) == expanded) return false
        expandedKeys = if (expanded) expandedKeys + key else expandedKeys - key
        return true
    }

    fun isExpanded(item: Any): Boolean {
        return expandable(item) && keyProvider(item) in expandedKeys
    }

    fun expandAll(): Boolean {
        val keys = currentExpandableItems().mapTo(linkedSetOf(), keyProvider)
        val nextKeys = expandedKeys + keys
        if (nextKeys == expandedKeys) return false
        expandedKeys = nextKeys
        return true
    }

    fun collapseAll(): Boolean {
        if (expandedKeys.isEmpty()) return false
        expandedKeys = emptySet()
        return true
    }

    @Composable
    override fun Content(
        scope: SmartComposeItemScope,
        content: @Composable () -> Unit,
    ) {
        if (scope.position.section != SmartItemSection.BODY) {
            content()
            return
        }
        CompositionLocalProvider(
            LocalSmartExpansionItemState provides SmartExpansionItemState(
                expanded = isExpanded(scope.item),
                expandable = expandable(scope.item),
                toggleExpansion = { toggle(scope.item) },
            ),
            content = content,
        )
    }

    private fun currentExpandableItems(): List<Any> {
        val items = itemsProvider().filter(expandable)
        val keys = mutableSetOf<Any>()
        items.forEach { item ->
            val key = keyProvider(item)
            require(keys.add(key)) {
                "Expansion key $key is not unique in the current data snapshot."
            }
        }
        return items
    }
}

class SmartExpansionItemState internal constructor(
    val expanded: Boolean,
    val expandable: Boolean,
    private val toggleExpansion: () -> Boolean,
) {
    fun toggle(): Boolean = toggleExpansion()
}

private val LocalSmartExpansionItemState = compositionLocalOf<SmartExpansionItemState?> { null }

val SmartComposeItemScope.expansionState: SmartExpansionItemState?
    @Composable get() = LocalSmartExpansionItemState.current
