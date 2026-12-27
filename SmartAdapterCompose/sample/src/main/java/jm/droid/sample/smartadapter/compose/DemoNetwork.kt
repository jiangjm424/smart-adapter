package jm.droid.sample.smartadapter.compose

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import jm.droid.lib.smartadapter.compose.parser.SmartComposeDataParser
import jm.droid.lib.smartadapter.compose.parser.SmartComposeDataPayload
import jm.droid.lib.smartadapter.compose.parser.SmartComposeParser
import jm.droid.lib.smartadapter.compose.parser.smartComposeDataParserRegistry
import jm.droid.lib.smartadapter.compose.tree.TreeNode
import jm.droid.sample.smartadapter.compose.smartadapter.generated.registerAllGeneratedComposeDataParsers
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST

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

internal val demoServerApi: DemoServerApi by lazy {
    val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    Retrofit.Builder()
        .baseUrl("https://example.com/")
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .client(OkHttpClient.Builder().build())
        .build()
        .create(DemoServerApi::class.java)
}

internal interface DemoServerApi {
    @POST("jm/droid/lib/servermock/demoCore")
    suspend fun demoCore(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoDiff")
    suspend fun demoDiff(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoPaging")
    suspend fun demoPaging(@Body request: PagingRequest): TemplateResponse

    @POST("jm/droid/lib/servermock/demoHeaderFooter")
    suspend fun demoHeaderFooter(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoStates")
    suspend fun demoStates(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoStatesFailure")
    suspend fun demoStatesFailure(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoInteraction")
    suspend fun demoInteraction(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoTree")
    suspend fun demoTree(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoShowcases")
    suspend fun demoShowcases(): TemplateResponse

    @POST("jm/droid/lib/servermock/templates")
    suspend fun templates(): TemplateResponse

    @POST("jm/droid/lib/servermock/invalidTemplates")
    suspend fun invalidTemplates(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoDynamicHome")
    suspend fun demoDynamicHome(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoDynamicHomeUpdated")
    suspend fun demoDynamicHomeUpdated(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoDynamicHomeEmpty")
    suspend fun demoDynamicHomeEmpty(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoBatchManagement")
    suspend fun demoBatchManagement(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoStickyGrid")
    suspend fun demoStickyGrid(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoCommentTree")
    suspend fun demoCommentTree(): TemplateResponse

    @POST("jm/droid/lib/servermock/demoCommentTreeUpdated")
    suspend fun demoCommentTreeUpdated(): TemplateResponse
}

internal data class TemplateResponse(val templates: List<SmartComposeDataPayload>)

internal data class PagingRequest(val offset: Int, val limit: Int)

internal fun TemplateResponse.parseDemoData(): List<Any> = demoDataParser.parse(templates)

private val demoDataParser = smartComposeDataParserRegistry {
    registerAllGeneratedComposeDataParsers()
}

@SmartComposeParser(TYPE_SIMPLE)
internal object SimpleItemDataParser : SmartComposeDataParser<SimpleItem> {
    override fun parse(data: Any): SimpleItem {
        val values = data.asMap()
        val id = values.int("id")
        val text = values.string("text")
        return SimpleItem(
            id = id,
            text = text,
            locked = id % 4 == 0,
            variableHeight = "detail" in text
        )
    }
}

@SmartComposeParser(TYPE_FEATURE)
internal object FeatureItemDataParser : SmartComposeDataParser<FeatureItem> {
    override fun parse(data: Any): FeatureItem {
        val values = data.asMap()
        return FeatureItem(values.int("id"), values.string("title"), values.string("description"))
    }
}

@SmartComposeParser(TYPE_SECTION)
internal object DemoSectionDataParser : SmartComposeDataParser<DemoSection> {
    override fun parse(data: Any): DemoSection {
        val values = data.asMap()
        return DemoSection(values.int("id"), values.string("title"), sticky = true)
    }
}

@SmartComposeParser(TYPE_HEADER)
internal object DemoHeaderDataParser : SmartComposeDataParser<DemoHeader> {
    override fun parse(data: Any): DemoHeader {
        val values = data.asMap()
        return DemoHeader(values.int("id"), values.string("title"))
    }
}

@SmartComposeParser(TYPE_FOOTER)
internal object DemoFooterDataParser : SmartComposeDataParser<DemoFooter> {
    override fun parse(data: Any): DemoFooter {
        val values = data.asMap()
        return DemoFooter(values.int("id"), values.string("title"))
    }
}

@SmartComposeParser(TYPE_TREE_NODE)
internal object TreeNodeDataParser : SmartComposeDataParser<TreeNode> {
    override fun parse(data: Any): TreeNode = data.asMap().treeNode()
}

@SmartComposeParser(TYPE_HOME_HERO)
internal object HomeHeroDataParser : SmartComposeDataParser<HomeHero> {
    override fun parse(data: Any): HomeHero {
        val values = data.asMap()
        return HomeHero(values.int("id"), values.string("title"), values.string("subtitle"))
    }
}

@SmartComposeParser(TYPE_HOME_NOTICE)
internal object HomeNoticeDataParser : SmartComposeDataParser<HomeNotice> {
    override fun parse(data: Any): HomeNotice {
        val values = data.asMap()
        return HomeNotice(values.int("id"), values.string("text"))
    }
}

@SmartComposeParser(TYPE_HOME_ARTICLE)
internal object HomeArticleDataParser : SmartComposeDataParser<HomeArticle> {
    override fun parse(data: Any): HomeArticle {
        val values = data.asMap()
        return HomeArticle(
            values.int("id"),
            values.string("category"),
            values.string("title"),
            values.string("summary")
        )
    }
}

@SmartComposeParser(TYPE_MANAGED_ITEM)
internal object ManagedItemDataParser : SmartComposeDataParser<ManagedItem> {
    override fun parse(data: Any): ManagedItem {
        val values = data.asMap()
        return ManagedItem(values.int("id"), values.string("title"), values.string("description"))
    }
}

@SmartComposeParser(TYPE_GRID_HEADER)
internal object GridPageHeaderDataParser : SmartComposeDataParser<GridPageHeader> {
    override fun parse(data: Any): GridPageHeader {
        val values = data.asMap()
        return GridPageHeader(values.int("id"), values.string("title"), values.string("subtitle"))
    }
}

@SmartComposeParser(TYPE_GRID_SECTION)
internal object GridSectionDataParser : SmartComposeDataParser<GridSection> {
    override fun parse(data: Any): GridSection {
        val values = data.asMap()
        return GridSection(values.int("id"), values.string("title"))
    }
}

@SmartComposeParser(TYPE_GRID_PRODUCT)
internal object GridProductDataParser : SmartComposeDataParser<GridProduct> {
    override fun parse(data: Any): GridProduct {
        val values = data.asMap()
        return GridProduct(values.int("id"), values.string("title"), values.string("price"))
    }
}

@SmartComposeParser(TYPE_GRID_FOOTER)
internal object GridPageFooterDataParser : SmartComposeDataParser<GridPageFooter> {
    override fun parse(data: Any): GridPageFooter {
        val values = data.asMap()
        return GridPageFooter(values.int("id"), values.string("text"))
    }
}

@SmartComposeParser(TYPE_COMMENT_NODE)
internal object CommentNodeDataParser : SmartComposeDataParser<TreeNode> {
    override fun parse(data: Any): TreeNode = data.asMap().commentNode(depth = 0)
}

private fun Any.asMap(): Map<*, *> = this as Map<*, *>

private fun Map<*, *>.int(key: String): Int = (get(key) as Number).toInt()

private fun Map<*, *>.string(key: String): String = get(key) as String

private fun Map<*, *>.children(): List<Map<*, *>> =
    (get("children") as? List<*>)?.map { it as Map<*, *> }.orEmpty()

private fun Map<*, *>.treeNode(): TreeNode = TreeNode(
    key = int("key"),
    item = TreeDemoItem(int("key"), string("text")),
    children = children().map { it.treeNode() }
)

private fun Map<*, *>.commentNode(depth: Int): TreeNode {
    val childMaps = children()
    return TreeNode(
        key = int("key"),
        item = CommentItem(
            key = int("key"),
            author = string("author"),
            message = string("message"),
            likes = int("likes"),
            replyCount = childMaps.size,
            depth = depth
        ),
        children = childMaps.map { it.commentNode(depth + 1) }
    )
}
