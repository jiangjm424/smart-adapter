package jm.droid.lib.servermock

import com.google.gson.Gson
import java.util.concurrent.atomic.AtomicBoolean
import jm.droid.lib.mock.server.core.IMockResponse
import jm.droid.lib.mock.server.core.MockResponseWrapper
import jm.droid.lib.mock.server.core.toBuffer
import jm.droid.lib.mock.server.corpus.ICorpus
import okio.Buffer

private const val TYPE_SIMPLE = 1
private const val TYPE_FEATURE = 2
private const val TYPE_SECTION = 3
private const val TYPE_HEADER = 5
private const val TYPE_FOOTER = 6
private const val TYPE_TREE_NODE = 7
private const val TYPE_HOME_HERO = 101
private const val TYPE_HOME_NOTICE = 102
private const val TYPE_HOME_ARTICLE = 103
private const val TYPE_MANAGED_ITEM = 201
private const val TYPE_GRID_HEADER = 301
private const val TYPE_GRID_SECTION = 302
private const val TYPE_GRID_PRODUCT = 303
private const val TYPE_GRID_FOOTER = 304
private const val TYPE_COMMENT_NODE = 401

private val failFirstPagingAppend = AtomicBoolean(true)

class DemoCore : DemoResponse(corePayloads())

class DemoDiff : DemoResponse(simpleItems(1..5, "Stable item"))

class DemoPaging : IMockResponse {
    override fun generateResponse(params: Buffer, iCorpus: ICorpus): MockResponseWrapper {
        val request = Gson().fromJson(params.readUtf8(), PagingRequestMock::class.java)
        if (request.offset > 0 && failFirstPagingAppend.compareAndSet(true, false)) {
            return MockResponseWrapper(httpCode = 503, buffer = "Mocked append failure".toBuffer())
        }
        val payloads = pagingPayloads()
        val start = request.offset.coerceIn(0, payloads.size)
        val end = (start + request.limit.coerceAtLeast(1)).coerceAtMost(payloads.size)
        return MockResponseWrapper(
            buffer = DemoResponseMock(payloads.subList(start, end)).toBuffer()
        )
    }
}

class DemoHeaderFooter : DemoResponse(headerFooterPayloads())

class DemoStates :
    DemoResponse(
        listOf(header(0, "Header remains visible")) +
            simpleItems(1..5, "Content item") +
            footer(0, "Footer remains visible")
    )

class DemoStatesFailure : IMockResponse {
    override fun generateResponse(params: Buffer, iCorpus: ICorpus): MockResponseWrapper =
        MockResponseWrapper(httpCode = 503, buffer = "Mocked request failure".toBuffer())
}

class DemoInteraction :
    DemoResponse(
        listOf(header(0, "Header: gestures disabled")) +
            (1..12).map { id ->
                val suffix = if (id % 4 == 0) " · locked" else " · drag or swipe"
                simpleItem(id, "Item #$id$suffix")
            } +
            footer(0, "Footer: gestures disabled")
    )

class DemoTree : DemoResponse(treePayloads())

class DemoShowcases :
    DemoResponse(
        (1..18).map { id ->
            val text = "Server item #$id${" · detail".repeat(id % 3)}"
            payload(TYPE_SIMPLE, mapOf("id" to id, "text" to text))
        }
    )

class Templates :
    DemoResponse(
        listOf(
            payload(
                TYPE_SIMPLE,
                mapOf("id" to 301, "text" to "SimpleItem parsed from server data")
            ),
            payload(
                TYPE_FEATURE,
                mapOf(
                    "id" to 302,
                    "title" to "Second template type",
                    "description" to "The payload selected DemoFeatureParser."
                )
            ),
            payload(
                TYPE_SIMPLE,
                mapOf("id" to 303, "text" to "One response can mix model types")
            )
        )
    )

class InvalidTemplates :
    DemoResponse(
        listOf(payload(999, mapOf("message" to "No parser is registered for this type")))
    )

class DemoDynamicHome : DemoResponse(dynamicHomePayloads(updated = false))

class DemoDynamicHomeUpdated : DemoResponse(dynamicHomePayloads(updated = true))

class DemoDynamicHomeEmpty : DemoResponse(emptyList())

class DemoBatchManagement : DemoResponse(batchManagementPayloads())

class DemoStickyGrid : DemoResponse(stickyGridPayloads())

class DemoCommentTree : DemoResponse(commentTreePayloads(updated = false))

class DemoCommentTreeUpdated : DemoResponse(commentTreePayloads(updated = true))

open class DemoResponse(private val payloads: List<DemoPayloadMock>) : IMockResponse {
    override fun generateResponse(params: Buffer, iCorpus: ICorpus): MockResponseWrapper =
        MockResponseWrapper(buffer = DemoResponseMock(payloads).toBuffer())
}

private fun corePayloads(): List<DemoPayloadMock> = listOf(
    section(1, "KSP registered renderers"),
    feature(1, "Multiple types", "Each model class selects its own renderer."),
    feature(2, "Stable keys", "Keys stay unique across every registered type."),
    section(2, "Grid span lookup"),
    simpleItem(1, "Tap: Simple item A"),
    simpleItem(2, "Tap: Simple item B"),
    feature(3, "Half width", "Regular cards consume one of two spans."),
    feature(4, "Full width section", "Section renderers consume every span."),
    section(3, "Sticky data type"),
    simpleItem(3, "Scroll the section to the top"),
    simpleItem(4, "Only DemoSection is sticky"),
    feature(5, "Typed events", "Simple items emit DemoEvent.ItemClicked."),
    feature(6, "Compose", "Renderers own strongly typed composable content.")
)

private fun pagingPayloads(): List<DemoPayloadMock> = buildList {
    repeat(5) { sectionIndex ->
        add(section(sectionIndex, "Paged section ${sectionIndex + 1}"))
        repeat(10) { row ->
            val id = sectionIndex * 10 + row
            add(simpleItem(id, "Paged item ${id + 1}"))
        }
    }
}

private fun headerFooterPayloads(): List<DemoPayloadMock> = buildList {
    add(header(1, "Header #1"))
    repeat(3) { section ->
        add(section(section, "Sticky section ${section + 1}"))
        repeat(4) { row ->
            val id = section * 10 + row
            add(simpleItem(id, "Body item ${section + 1}.${row + 1}"))
        }
    }
    add(footer(1, "Footer #1"))
}

private fun treePayloads(): List<DemoPayloadMock> = listOf(
    treeNode(
        key = 100,
        text = "Tap to toggle: SmartAdapter",
        children = listOf(
            treeNodeData(101, "  Core adapter"),
            treeNodeData(102, "  Interaction extension"),
            treeNodeData(
                key = 103,
                text = "  Tap to toggle: Data extensions",
                children = listOf(
                    treeNodeData(104, "    Tree controller"),
                    treeNodeData(105, "    Server templates"),
                    treeNodeData(
                        key = 106,
                        text = "    Tap to toggle: Code generation",
                        children = listOf(treeNodeData(107, "      KSP registry"))
                    )
                )
            )
        )
    ),
    treeNode(
        key = 200,
        text = "Tap to toggle: Host application",
        children = listOf(
            treeNodeData(201, "  Activity / screen"),
            treeNodeData(202, "  Lazy layout")
        )
    )
)

private fun dynamicHomePayloads(updated: Boolean): List<DemoPayloadMock> {
    val articles = if (updated) {
        listOf(
            homeArticle(
                21,
                "Release",
                "SmartAdapter Compose is ready",
                "The feed changed through immutable snapshots."
            ),
            homeArticle(
                22,
                "Guide",
                "Build a mixed server-driven list",
                "Every response item selects its parser by type."
            ),
            homeArticle(
                24,
                "New",
                "A newly inserted article",
                "This row only exists in the updated response."
            )
        )
    } else {
        listOf(
            homeArticle(
                21,
                "Release",
                "SmartAdapter Compose is ready",
                "The initial response comes entirely from server-mock."
            ),
            homeArticle(
                22,
                "Guide",
                "Build a mixed server-driven list",
                "Every response item selects its parser by type."
            ),
            homeArticle(
                23,
                "Design",
                "Keep item contracts explicit",
                "Stable keys and immutable models keep updates predictable."
            )
        )
    }
    return listOf(
        payload(
            TYPE_HOME_HERO,
            mapOf(
                "id" to 1,
                "title" to if (updated) "A refreshed home feed" else "A server-driven home feed",
                "subtitle" to "Hero, notice and article models share one SmartAdapter."
            )
        ),
        payload(
            TYPE_HOME_NOTICE,
            mapOf(
                "id" to 11,
                "text" to if (updated) {
                    "Update received from a second mock endpoint"
                } else {
                    "All business content is generated by server-mock"
                }
            )
        )
    ) + articles
}

private fun batchManagementPayloads(): List<DemoPayloadMock> = (1..12).map { id ->
    payload(
        TYPE_MANAGED_ITEM,
        mapOf(
            "id" to id,
            "title" to "Saved item #$id",
            "description" to if (id % 3 == 0) {
                "Downloaded · ready offline"
            } else {
                "Synced from server-mock"
            }
        )
    )
}

private fun stickyGridPayloads(): List<DemoPayloadMock> = buildList {
    add(
        payload(
            TYPE_GRID_HEADER,
            mapOf(
                "id" to 1,
                "title" to "Weekly catalog",
                "subtitle" to "Header, sticky sections and products share one two-column grid."
            )
        )
    )
    repeat(4) { section ->
        add(
            payload(
                TYPE_GRID_SECTION,
                mapOf("id" to section + 1, "title" to "Category ${section + 1}")
            )
        )
        repeat(6) { product ->
            val id = section * 10 + product + 1
            add(
                payload(
                    TYPE_GRID_PRODUCT,
                    mapOf("id" to id, "title" to "Product $id", "price" to "$${19 + id}.00")
                )
            )
        }
    }
    add(payload(TYPE_GRID_FOOTER, mapOf("id" to 1, "text" to "End of the server-mock catalog")))
}

private fun commentTreePayloads(updated: Boolean): List<DemoPayloadMock> {
    val firstReplies = buildList {
        add(commentNodeData(1001, "Bob", "The generated parser keeps the screen small.", 5))
        add(
            commentNodeData(
                1002,
                "Cara",
                if (updated) {
                    "Refresh changed this reply without collapsing the thread."
                } else {
                    "Tap this reply to reveal a nested answer."
                },
                if (updated) 9 else 7,
                children = listOf(
                    commentNodeData(
                        1003,
                        "Dan",
                        "Nested replies are flattened into independent cards.",
                        3
                    )
                )
            )
        )
        if (updated) {
            add(
                commentNodeData(
                    1004,
                    "Grace",
                    "This reply arrived from the updated mock response.",
                    1
                )
            )
        }
    }
    return listOf(
        payload(
            TYPE_COMMENT_NODE,
            commentNodeData(
                1000,
                "Alice",
                "How would you build a reusable comment thread?",
                if (updated) 24 else 20,
                firstReplies
            )
        ),
        payload(
            TYPE_COMMENT_NODE,
            commentNodeData(
                2000,
                "Eve",
                "A second root comment proves that expansion is keyed per thread.",
                if (updated) 13 else 12,
                listOf(commentNodeData(2001, "Frank", "Each node key remains globally unique.", 4))
            )
        )
    )
}

private fun homeArticle(
    id: Int,
    category: String,
    title: String,
    summary: String
): DemoPayloadMock = payload(
    TYPE_HOME_ARTICLE,
    mapOf("id" to id, "category" to category, "title" to title, "summary" to summary)
)

private fun simpleItems(range: IntRange, label: String): List<DemoPayloadMock> =
    range.map { id -> simpleItem(id, "$label #$id") }

private fun simpleItem(id: Int, text: String): DemoPayloadMock =
    payload(TYPE_SIMPLE, mapOf("id" to id, "text" to text))

private fun feature(id: Int, title: String, description: String): DemoPayloadMock =
    payload(TYPE_FEATURE, mapOf("id" to id, "title" to title, "description" to description))

private fun section(id: Int, title: String): DemoPayloadMock =
    payload(TYPE_SECTION, mapOf("id" to id, "title" to title))

private fun header(id: Int, title: String): DemoPayloadMock =
    payload(TYPE_HEADER, mapOf("id" to id, "title" to title))

private fun footer(id: Int, title: String): DemoPayloadMock =
    payload(TYPE_FOOTER, mapOf("id" to id, "title" to title))

private fun treeNode(
    key: Int,
    text: String,
    children: List<Map<String, Any>> = emptyList()
): DemoPayloadMock = payload(TYPE_TREE_NODE, treeNodeData(key, text, children))

private fun treeNodeData(
    key: Int,
    text: String,
    children: List<Map<String, Any>> = emptyList()
): Map<String, Any> = mapOf("key" to key, "text" to text, "children" to children)

private fun commentNodeData(
    key: Int,
    author: String,
    message: String,
    likes: Int,
    children: List<Map<String, Any>> = emptyList()
): Map<String, Any> = mapOf(
    "key" to key,
    "author" to author,
    "message" to message,
    "likes" to likes,
    "children" to children
)

private fun payload(type: Int, data: Any): DemoPayloadMock = DemoPayloadMock(type, data)

private data class DemoResponseMock(val templates: List<DemoPayloadMock>)

private data class PagingRequestMock(val offset: Int, val limit: Int)

data class DemoPayloadMock(val type: Int, val data: Any)
