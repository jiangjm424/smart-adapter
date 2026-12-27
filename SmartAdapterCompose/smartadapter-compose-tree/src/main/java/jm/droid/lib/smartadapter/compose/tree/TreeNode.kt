package jm.droid.lib.smartadapter.compose.tree

data class TreeNode(
    val key: Any,
    val item: Any,
    val children: List<TreeNode> = emptyList(),
)

data class VisibleTreeNodeInfo(
    val nodeKey: Any,
    val groupKey: Any,
    val depth: Int,
    val groupPosition: TreeGroupPosition,
)

enum class TreeGroupPosition {
    Single,
    Start,
    Middle,
    End,
}
