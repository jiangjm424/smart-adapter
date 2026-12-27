package jm.droid.sample.smartadapter.compose

data class SimpleItem(
    val id: Int,
    val text: String,
    val detail: String? = null,
    val locked: Boolean = false,
    val variableHeight: Boolean = false
)

data class FeatureItem(val id: Int, val title: String, val description: String)

data class DemoSection(val id: Int, val title: String, val sticky: Boolean = false)

data class DemoHeader(val id: Int, val text: String)

data class DemoFooter(val id: Int, val text: String)

data object DemoLoading

data class DemoError(val message: String)

data class TreeDemoItem(val key: Int, val text: String, val grouped: Boolean = false)

data class HomeHero(val id: Int, val title: String, val subtitle: String)

data class HomeNotice(val id: Int, val text: String)

data class HomeArticle(val id: Int, val category: String, val title: String, val summary: String)

data class ManagedItem(val id: Int, val title: String, val description: String)

data class SwipeMenuItem(val id: Int, val text: String)

data class GridPageHeader(val id: Int, val title: String, val subtitle: String)

data class GridSection(val id: Int, val title: String)

data class GridProduct(val id: Int, val title: String, val price: String)

data class GridPageFooter(val id: Int, val text: String)

data class CommentItem(
    val key: Int,
    val author: String,
    val message: String,
    val likes: Int,
    val replyCount: Int,
    val depth: Int
)

sealed interface DemoEvent {
    data class ItemClicked(val item: SimpleItem) : DemoEvent

    data object Retry : DemoEvent

    data class More(val item: Any) : DemoEvent

    data class Delete(val item: Any) : DemoEvent
}
