@file:Suppress("ktlint:standard:function-naming")

package jm.droid.sample.smartadapter.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import jm.droid.lib.smartadapter.compose.SmartComposeItemExtension
import jm.droid.lib.smartadapter.compose.SmartComposeRegistry
import jm.droid.lib.smartadapter.compose.interaction.SmartInteractionConfig
import jm.droid.lib.smartadapter.compose.interaction.SmartItemMutationHandler
import jm.droid.lib.smartadapter.compose.interaction.SmartMoveRequest
import jm.droid.lib.smartadapter.compose.interaction.SmartSwipeMenuState
import jm.droid.lib.smartadapter.compose.interaction.rememberSmartListInteractionState
import jm.droid.lib.smartadapter.compose.interaction.rememberSmartSwipeMenuState
import jm.droid.lib.smartadapter.compose.paging.smartItems
import jm.droid.lib.smartadapter.compose.selection.SmartSelectionController
import jm.droid.lib.smartadapter.compose.then
import jm.droid.lib.smartadapter.compose.tree.SmartExpansionController
import kotlinx.coroutines.CancellationException

private const val SINGLE_TYPE_PAGE_SIZE = 10
private const val PAGE_SIZE = 12
private const val TOTAL_PAGING_ITEMS = 55

private class SingleTypePagingSource<T : Any>(
    private val itemCount: Int,
    private val itemAt: (Int) -> T
) : PagingSource<Int, T>() {
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        val start = params.key ?: 0
        val end = (start + params.loadSize).coerceAtMost(itemCount)
        val items = (start until end).map(itemAt)
        return LoadResult.Page(
            data = items,
            prevKey = (start - SINGLE_TYPE_PAGE_SIZE).takeIf { it >= 0 },
            nextKey = end.takeIf { it < itemCount },
            itemsBefore = start,
            itemsAfter = itemCount - end
        )
    }

    override fun getRefreshKey(state: PagingState<Int, T>): Int? {
        val anchor = state.anchorPosition ?: return null
        return (anchor / SINGLE_TYPE_PAGE_SIZE) * SINGLE_TYPE_PAGE_SIZE
    }
}

@Composable
fun SingleTypePagingDemo(registry: SmartComposeRegistry) {
    val flow = remember {
        Pager(PagingConfig(pageSize = SINGLE_TYPE_PAGE_SIZE, enablePlaceholders = false)) {
            SingleTypePagingSource(itemCount = 60) { index ->
                SimpleItem(index + 1, "Single-style item #${index + 1}")
            }
        }.flow
    }
    val pagingItems = flow.collectAsLazyPagingItems()
    val status = "${pagingStateLabel(pagingItems)} · " +
        "Loaded items: ${pagingItems.itemSnapshotList.items.size}"
    DemoPageFrame(
        destination = DemoDestination.SingleTypePaging,
        status = status
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(pagingItems = pagingItems, registry = registry)
        }
    }
}

@Composable
fun PagingDemo(registry: SmartComposeRegistry) {
    val flow = remember {
        Pager(
            PagingConfig(
                pageSize = 12,
                initialLoadSize = 12,
                enablePlaceholders = true
            )
        ) {
            DemoPagingSource(demoServerApi)
        }.flow
    }
    val pagingItems = flow.collectAsLazyPagingItems()
    val snapshot = pagingItems.itemSnapshotList.items
    val itemCount = snapshot.count { it is SimpleItem }
    val sectionCount = snapshot.count { it is DemoSection }
    val status = "${pagingStateLabel(pagingItems)} · $itemCount items · $sectionCount sections"
    DemoPageFrame(
        destination = DemoDestination.Paging,
        status = status,
        actions = listOf(
            DemoAction("Refresh", pagingItems::refresh),
            DemoAction("Retry", pagingItems::retry)
        )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(
                pagingItems = pagingItems,
                registry = registry,
                headers = listOf(DemoHeader(1, "Paging header")),
                footers = listOf(DemoFooter(1, "Paging footer")),
                emptyContent = { EmptyContent() },
                placeholderContent = {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(modifier = Modifier.height(72.dp))
                    }
                }
            )
        }
    }
}

private class DemoPagingSource(private val api: DemoServerApi) : PagingSource<Int, Any>() {
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Any> {
        val start = params.key ?: 0
        return try {
            val data = api.demoPaging(PagingRequest(start, params.loadSize)).parseDemoData()
            LoadResult.Page(
                data = data,
                prevKey = (start - PAGE_SIZE).takeIf { it >= 0 },
                nextKey = (start + data.size).takeIf { data.size == params.loadSize },
                itemsBefore = start,
                itemsAfter = (TOTAL_PAGING_ITEMS - start - data.size).coerceAtLeast(0)
            )
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            LoadResult.Error(error)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, Any>): Int? {
        val anchor = state.anchorPosition ?: return null
        val page = state.closestPageToPosition(anchor) ?: return null
        return page.prevKey?.plus(PAGE_SIZE) ?: page.nextKey?.minus(PAGE_SIZE)
    }
}

private fun pagingStateLabel(items: LazyPagingItems<*>): String = when {
    items.loadState.refresh is LoadState.Loading -> "Refreshing"
    items.loadState.refresh is LoadState.Error -> "Refresh failed"
    items.loadState.append is LoadState.Loading -> "Loading next page"
    items.loadState.append is LoadState.Error -> "Append failed; tap Retry"
    items.loadState.append.endOfPaginationReached -> "All items loaded"
    else -> "Ready"
}

private class MutablePagingStore(initial: List<ManagedItem>) {
    private val items = initial.toMutableList()
    private var activeSource: PagingSource<Int, ManagedItem>? = null

    @Synchronized
    fun newPagingSource(): PagingSource<Int, ManagedItem> = StorePagingSource(this).also {
        activeSource = it
    }

    @Synchronized
    fun replace(newItems: List<ManagedItem>) {
        items.clear()
        items.addAll(newItems)
        invalidate()
    }

    @Synchronized
    fun move(item: ManagedItem, target: ManagedItem): Boolean {
        val from = items.indexOfFirst { it.id == item.id }
        val to = items.indexOfFirst { it.id == target.id }
        if (from < 0 || to < 0) return false
        items.add(to, items.removeAt(from))
        invalidate()
        return true
    }

    @Synchronized
    fun remove(item: ManagedItem): Boolean {
        val removed = items.removeAll { it.id == item.id }
        if (removed) invalidate()
        return removed
    }

    @Synchronized
    fun page(start: Int, size: Int): List<ManagedItem> {
        if (start !in 0..items.size) return emptyList()
        return items.subList(start, (start + size).coerceAtMost(items.size)).toList()
    }

    @Synchronized
    fun size(): Int = items.size

    private fun invalidate() {
        activeSource?.invalidate()
        activeSource = null
    }
}

private class StorePagingSource(private val store: MutablePagingStore) :
    PagingSource<Int, ManagedItem>() {
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, ManagedItem> {
        val start = params.key ?: 0
        val items = store.page(start, params.loadSize)
        return LoadResult.Page(
            data = items,
            prevKey = (start - PAGE_SIZE).takeIf { it >= 0 },
            nextKey = (start + items.size).takeIf { it < store.size() }
        )
    }

    override fun getRefreshKey(state: PagingState<Int, ManagedItem>): Int? {
        val anchor = state.anchorPosition ?: return null
        return (anchor / PAGE_SIZE) * PAGE_SIZE
    }
}

internal data class ManagedMenuActions(
    val state: SmartSwipeMenuState,
    val delete: (ManagedItem) -> Unit
)

internal val LocalManagedMenuActions = compositionLocalOf<ManagedMenuActions?> {
    null
}

@Composable
fun BatchManagementDemo(registry: SmartComposeRegistry) {
    val store = remember { MutablePagingStore(emptyList()) }
    var serverStatus by remember { mutableStateOf("Requesting server-mock endpoint…") }
    var serverLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching {
            demoServerApi.demoBatchManagement().parseDemoData().filterIsInstance<ManagedItem>()
        }.onSuccess {
            store.replace(it)
            serverLoaded = true
        }.onFailure { serverStatus = it.message ?: "Load failed." }
    }
    val flow = remember {
        Pager<Int, ManagedItem>(
            config = PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false),
            pagingSourceFactory = store::newPagingSource
        ).flow
    }
    val pagingItems = flow.collectAsLazyPagingItems()
    val loadedItems = pagingItems.itemSnapshotList.items
    val selection = remember {
        SmartSelectionController(
            itemsProvider = { pagingItems.itemSnapshotList.items },
            keyProvider = { (it as ManagedItem).id },
            selectable = { it is ManagedItem }
        )
    }
    val expansion = remember {
        SmartExpansionController(
            itemsProvider = { pagingItems.itemSnapshotList.items },
            keyProvider = { (it as ManagedItem).id },
            expandable = { it is ManagedItem }
        )
    }
    var menuMode by remember { mutableStateOf(true) }
    val menuState = rememberSmartSwipeMenuState()
    val listState = rememberLazyListState()
    val interaction = rememberSmartListInteractionState(
        listState = listState,
        mutationHandler = object : SmartItemMutationHandler {
            override fun move(request: SmartMoveRequest): Boolean =
                store.move(request.item as ManagedItem, request.target as ManagedItem)
        },
        config = SmartInteractionConfig(swipeEnabled = false)
    )
    val baseExtension: SmartComposeItemExtension = selection then expansion
    val extension = if (menuMode) baseExtension else baseExtension then interaction
    fun delete(item: ManagedItem) {
        menuState.close()
        selection.setSelected(item, false)
        store.remove(item)
    }
    val menuActions = ManagedMenuActions(menuState, ::delete)
    val status = if (serverLoaded) {
        val mode = if (menuMode) "MENU" else "SORT"
        val expandedCount = loadedItems.count(expansion::isExpanded)
        "Mode: $mode · Selected: ${selection.selectedCount} / ${selection.selectableCount} · " +
            "Expanded: $expandedCount"
    } else {
        serverStatus
    }
    DemoPageFrame(
        destination = DemoDestination.BatchManagement,
        status = status,
        actions = listOf(
            DemoAction("Select all", selection::selectAll),
            DemoAction("Invert", selection::invertSelection),
            DemoAction("Exit", selection::exitSelectionMode),
            DemoAction(if (menuMode) "Sort mode" else "Menu mode") {
                menuState.close()
                menuMode = !menuMode
            }
        )
    ) {
        CompositionLocalProvider(
            LocalManagedMenuActions provides menuActions.takeIf { menuMode }
        ) {
            LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
                smartItems(
                    pagingItems = pagingItems,
                    registry = registry,
                    extension = extension
                )
            }
        }
    }
}
