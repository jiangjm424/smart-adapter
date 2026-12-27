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

import jm.droid.lib.smartadapter.ISmartAdapter

class SmartTreeController(
    private val smartAdapter: ISmartAdapter,
) {
    private var roots: List<TreeNode> = emptyList()
    private val nodesByKey = linkedMapOf<Any, TreeNode>()
    private val expandedKeys = mutableSetOf<Any>()
    private var visibleItemsSnapshot: List<Any> = emptyList()
    private var visibleNodeInfoSnapshot: List<VisibleTreeNodeInfo> = emptyList()
    private var presentedNodeInfoSnapshot: List<VisibleTreeNodeInfo> = emptyList()

    val visibleItems: List<Any>
        get() = visibleItemsSnapshot

    fun visibleNodeInfoAt(dataPosition: Int): VisibleTreeNodeInfo? {
        return visibleNodeInfoSnapshot.getOrNull(dataPosition)
    }

    fun submit(
        roots: List<TreeNode>,
        preserveExpansion: Boolean = true,
        initialExpandedKeys: Set<Any> = emptySet(),
        commitCallback: (() -> Unit)? = null,
    ) {
        val oldKeys = nodesByKey.keys.toSet()
        val newNodes = index(roots)
        this.roots = roots.toList()
        nodesByKey.clear()
        nodesByKey.putAll(newNodes)

        if (preserveExpansion) {
            expandedKeys.retainAll(newNodes.keys)
        } else {
            expandedKeys.clear()
        }
        val keysToInitialize = if (preserveExpansion) {
            initialExpandedKeys - oldKeys
        } else {
            initialExpandedKeys
        }
        keysToInitialize.filterTo(expandedKeys) { newNodes[it]?.children?.isNotEmpty() == true }
        submitVisibleItems(commitCallback)
    }

    fun toggle(key: Any): Boolean {
        val node = expandableNode(key) ?: return false
        if (!expandedKeys.add(node.key)) expandedKeys.remove(node.key)
        submitVisibleItems()
        return true
    }

    fun expand(key: Any): Boolean {
        val node = expandableNode(key) ?: return false
        if (!expandedKeys.add(node.key)) return false
        submitVisibleItems()
        return true
    }

    fun collapse(key: Any): Boolean {
        val node = expandableNode(key) ?: return false
        if (!expandedKeys.remove(node.key)) return false
        submitVisibleItems()
        return true
    }

    fun expandAll() {
        expandedKeys.clear()
        nodesByKey.values
            .filter { it.children.isNotEmpty() }
            .forEach { expandedKeys += it.key }
        submitVisibleItems()
    }

    fun collapseAll() {
        if (expandedKeys.isEmpty()) return
        expandedKeys.clear()
        submitVisibleItems()
    }

    fun isExpanded(key: Any): Boolean = key in expandedKeys

    private fun expandableNode(key: Any): TreeNode? {
        return nodesByKey[key]?.takeIf { it.children.isNotEmpty() }
    }

    internal fun visibleNodeInfoAtAdapterPosition(adapterPosition: Int): VisibleTreeNodeInfo? {
        val dataPosition = smartAdapter.dataPositionOf(adapterPosition) ?: return null
        return presentedNodeInfoSnapshot.getOrNull(dataPosition)
    }

    private fun submitVisibleItems(commitCallback: (() -> Unit)? = null) {
        val entries = flatten()
        visibleItemsSnapshot = entries.map(VisibleEntry::item)
        visibleNodeInfoSnapshot = entries.map(VisibleEntry::info)
        val submittedNodeInfo = visibleNodeInfoSnapshot
        smartAdapter.submitData(visibleItemsSnapshot) {
            presentedNodeInfoSnapshot = submittedNodeInfo
            commitCallback?.invoke()
        }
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
