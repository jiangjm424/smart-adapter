package jm.droid.lib.smartadapter.compose.tree

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import jm.droid.lib.smartadapter.compose.SmartComposeItemExtension
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope
import jm.droid.lib.smartadapter.compose.SmartItemSection

@Stable
class SmartTreeController : SmartComposeItemExtension {
    private var roots by mutableStateOf(emptyList<TreeNode>())
    private var nodesByKey: Map<Any, TreeNode> = emptyMap()
    private var expandedKeys by mutableStateOf(emptySet<Any>())
    private val visibleEntries by derivedStateOf(::flatten)

    val visibleItems: List<Any>
        get() = visibleEntries.map(VisibleEntry::item)

    fun visibleNodeInfoAt(dataPosition: Int): VisibleTreeNodeInfo? {
        return visibleEntries.getOrNull(dataPosition)?.info
    }

    internal fun visibleNodeInfoByItemKey(
        itemKey: (Any) -> Any,
    ): Map<Any, VisibleTreeNodeInfo> {
        return visibleEntries.associate { entry -> itemKey(entry.item) to entry.info }
    }

    fun submit(
        roots: List<TreeNode>,
        preserveExpansion: Boolean = true,
        initialExpandedKeys: Set<Any> = emptySet(),
    ) {
        val oldKeys = nodesByKey.keys
        val newNodes = index(roots)
        this.roots = roots.toList()
        nodesByKey = newNodes

        val preservedKeys = if (preserveExpansion) expandedKeys.intersect(newNodes.keys) else emptySet()
        val keysToInitialize = if (preserveExpansion) {
            initialExpandedKeys - oldKeys
        } else {
            initialExpandedKeys
        }
        expandedKeys = preservedKeys + keysToInitialize.filter { key ->
            newNodes[key]?.children?.isNotEmpty() == true
        }
    }

    fun toggle(key: Any): Boolean {
        val node = expandableNode(key) ?: return false
        expandedKeys = if (node.key in expandedKeys) {
            expandedKeys - node.key
        } else {
            expandedKeys + node.key
        }
        return true
    }

    fun expand(key: Any): Boolean {
        val node = expandableNode(key) ?: return false
        if (node.key in expandedKeys) return false
        expandedKeys = expandedKeys + node.key
        return true
    }

    fun collapse(key: Any): Boolean {
        val node = expandableNode(key) ?: return false
        if (node.key !in expandedKeys) return false
        expandedKeys = expandedKeys - node.key
        return true
    }

    fun expandAll(): Boolean {
        val nextKeys = nodesByKey.values
            .filterTo(linkedSetOf()) { it.children.isNotEmpty() }
            .mapTo(linkedSetOf(), TreeNode::key)
        if (expandedKeys == nextKeys) return false
        expandedKeys = nextKeys
        return true
    }

    fun collapseAll(): Boolean {
        if (expandedKeys.isEmpty()) return false
        expandedKeys = emptySet()
        return true
    }

    fun isExpanded(key: Any): Boolean = key in expandedKeys

    @Composable
    override fun Content(
        scope: SmartComposeItemScope,
        content: @Composable () -> Unit,
    ) {
        val dataIndex = scope.position.dataIndex
        val entry = dataIndex?.let(visibleEntries::getOrNull)
        if (
            scope.position.section != SmartItemSection.BODY ||
            entry == null ||
            entry.item !== scope.item
        ) {
            content()
            return
        }
        val node = nodesByKey.getValue(entry.info.nodeKey)
        CompositionLocalProvider(
            LocalSmartTreeItemState provides SmartTreeItemState(
                info = entry.info,
                expanded = node.key in expandedKeys,
                expandable = node.children.isNotEmpty(),
                toggleExpansion = { toggle(node.key) },
            ),
            content = content,
        )
    }

    private fun expandableNode(key: Any): TreeNode? {
        return nodesByKey[key]?.takeIf { it.children.isNotEmpty() }
    }

    private fun flatten(): List<VisibleEntry> = buildList {
        fun MutableList<VisibleEntry>.append(node: TreeNode, groupKey: Any, depth: Int) {
            add(
                VisibleEntry(
                    item = node.item,
                    info = VisibleTreeNodeInfo(
                        nodeKey = node.key,
                        groupKey = groupKey,
                        depth = depth,
                        groupPosition = TreeGroupPosition.Middle,
                    ),
                ),
            )
            if (node.key in expandedKeys) {
                node.children.forEach { append(it, groupKey, depth + 1) }
            }
        }

        roots.forEach { root ->
            val group = mutableListOf<VisibleEntry>()
            group.append(root, root.key, 0)
            group.forEachIndexed { index, entry ->
                val groupPosition = when {
                    group.size == 1 -> TreeGroupPosition.Single
                    index == 0 -> TreeGroupPosition.Start
                    index == group.lastIndex -> TreeGroupPosition.End
                    else -> TreeGroupPosition.Middle
                }
                add(entry.copy(info = entry.info.copy(groupPosition = groupPosition)))
            }
        }
    }

    private fun index(roots: List<TreeNode>): Map<Any, TreeNode> {
        val result = linkedMapOf<Any, TreeNode>()
        fun append(node: TreeNode) {
            require(result.put(node.key, node) == null) {
                "Tree node key must be unique: ${node.key}"
            }
            node.children.forEach(::append)
        }
        roots.forEach(::append)
        return result
    }

    private data class VisibleEntry(
        val item: Any,
        val info: VisibleTreeNodeInfo,
    )
}
