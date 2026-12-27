@file:Suppress("ktlint:standard:function-naming")

package jm.droid.sample.smartadapter.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import jm.droid.lib.smartadapter.compose.SmartComposeEvent
import jm.droid.lib.smartadapter.compose.SmartComposeRegistry
import jm.droid.lib.smartadapter.compose.SmartListContent
import jm.droid.lib.smartadapter.compose.interaction.SmartInteractionPolicy
import jm.droid.lib.smartadapter.compose.interaction.SmartItemMutationHandler
import jm.droid.lib.smartadapter.compose.interaction.SmartMoveRequest
import jm.droid.lib.smartadapter.compose.interaction.SmartRemoveRequest
import jm.droid.lib.smartadapter.compose.interaction.SmartSwipeDirection
import jm.droid.lib.smartadapter.compose.interaction.rememberSmartListInteractionState
import jm.droid.lib.smartadapter.compose.smartItems

@Composable
fun SingleTypeDemo(registry: SmartComposeRegistry) {
    val items = remember { (1..20).map { SimpleItem(it, "Single-style item #$it") } }
    DemoPageFrame(
        destination = DemoDestination.SingleType,
        status = "Items: ${items.size}"
    ) {
        SmartList(items = items, registry = registry)
    }
}

@Composable
fun CoreBasicsDemo(registry: SmartComposeRegistry) {
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    var items by remember { mutableStateOf<List<Any>>(listOf(DemoLoading)) }
    LaunchedEffect(Unit) {
        runCatching { demoServerApi.demoCore().parseDemoData() }
            .onSuccess {
                items = it
                status = "Tap a SimpleItem to receive a typed event."
            }
            .onFailure {
                items = listOf(DemoError(it.message ?: "Load failed."))
                status = it.message ?: "Load failed."
            }
    }
    DemoPageFrame(DemoDestination.CoreBasics, status) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(
                content = SmartListContent(items = items),
                registry = registry,
                onEvent = { event ->
                    val clicked = event.value as? DemoEvent.ItemClicked
                    if (clicked != null) status = clicked.item.text
                }
            )
        }
    }
}

@Composable
fun DiffDemo(registry: SmartComposeRegistry) {
    var items by remember { mutableStateOf(emptyList<SimpleItem>()) }
    var nextId by remember { mutableIntStateOf(1) }
    var updateCount by remember { mutableIntStateOf(0) }
    var action by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(Unit) {
        runCatching { demoServerApi.demoDiff().parseDemoData().filterIsInstance<SimpleItem>() }
            .onSuccess {
                items = it
                nextId = (it.maxOfOrNull(SimpleItem::id) ?: 0) + 1
                action = "Server snapshot committed"
            }
            .onFailure { action = it.message ?: "Load failed." }
    }
    DemoPageFrame(
        destination = DemoDestination.Diff,
        status = "$action · Body size: ${items.size}",
        actions = listOf(
            DemoAction("Update first") {
                val first = items.firstOrNull() ?: return@DemoAction
                updateCount += 1
                items = items.toMutableList().apply {
                    this[0] = first.copy(text = "Payload update #$updateCount")
                }
                action = "Updated id=${first.id}; only text changed"
            },
            DemoAction("Append") {
                val item = SimpleItem(nextId, "Appended item #$nextId")
                nextId += 1
                items = items + item
                action = "Appended id=${item.id}"
            },
            DemoAction("Remove last") {
                val removed = items.lastOrNull() ?: return@DemoAction
                items = items.dropLast(1)
                action = "Removed id=${removed.id}"
            },
            DemoAction("Shuffle") {
                items = items.shuffled()
                action = "Shuffled immutable snapshot committed"
            }
        )
    ) {
        SmartList(items = items, registry = registry)
    }
}

@Composable
fun HeaderFooterDemo(registry: SmartComposeRegistry) {
    var headers by remember { mutableStateOf(emptyList<DemoHeader>()) }
    var footers by remember { mutableStateOf(emptyList<DemoFooter>()) }
    var items by remember { mutableStateOf(emptyList<Any>()) }
    var nextHeaderId by remember { mutableIntStateOf(1) }
    var nextFooterId by remember { mutableIntStateOf(1) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(Unit) {
        runCatching { demoServerApi.demoHeaderFooter().parseDemoData() }
            .onSuccess { models ->
                headers = models.filterIsInstance<DemoHeader>()
                footers = models.filterIsInstance<DemoFooter>()
                items = models.filterNot { it is DemoHeader || it is DemoFooter }
                nextHeaderId = (headers.maxOfOrNull(DemoHeader::id) ?: 0) + 1
                nextFooterId = (footers.maxOfOrNull(DemoFooter::id) ?: 0) + 1
                status = "Headers: ${headers.size} · Body: ${items.size} · Footers: ${footers.size}"
            }
            .onFailure { status = it.message ?: "Load failed." }
    }
    DemoPageFrame(
        destination = DemoDestination.HeaderFooter,
        status = status,
        actions = listOf(
            DemoAction("Add header") {
                headers = headers + DemoHeader(nextHeaderId, "Header #$nextHeaderId")
                nextHeaderId += 1
                status = "Headers: ${headers.size} · Body: ${items.size} · Footers: ${footers.size}"
            },
            DemoAction("Remove header") {
                if (headers.isNotEmpty()) headers = headers.dropLast(1)
                status = "Headers: ${headers.size} · Body: ${items.size} · Footers: ${footers.size}"
            },
            DemoAction("Add footer") {
                footers = footers + DemoFooter(nextFooterId, "Footer #$nextFooterId")
                nextFooterId += 1
                status = "Headers: ${headers.size} · Body: ${items.size} · Footers: ${footers.size}"
            },
            DemoAction("Remove footer") {
                if (footers.isNotEmpty()) footers = footers.dropLast(1)
                status = "Headers: ${headers.size} · Body: ${items.size} · Footers: ${footers.size}"
            }
        )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(
                content = SmartListContent(headers = headers, items = items, footers = footers),
                registry = registry
            )
        }
    }
}

@Composable
fun StickyHeaderDemo(registry: SmartComposeRegistry) {
    val items = remember {
        buildList {
            repeat(4) { section ->
                add(DemoSection(section, "Section ${section + 1}", sticky = true))
                repeat(6) { row ->
                    val id = section * 10 + row + 1
                    add(SimpleItem(id, "Item $id in section ${section + 1}"))
                }
            }
        }
    }
    DemoPageFrame(
        destination = DemoDestination.StickyHeader,
        status = "Scroll the list to observe sticky section headers."
    ) {
        SmartList(items = items, registry = registry)
    }
}

private enum class DemoContentState {
    Loading,
    Empty,
    Error,
    Content
}

@Composable
fun StatesDemo(registry: SmartComposeRegistry) {
    var state by remember { mutableStateOf(DemoContentState.Error) }
    var content by remember { mutableStateOf(emptyList<SimpleItem>()) }
    var headers by remember { mutableStateOf(emptyList<DemoHeader>()) }
    var footers by remember { mutableStateOf(emptyList<DemoFooter>()) }
    var requestGeneration by remember { mutableIntStateOf(0) }
    var failRequest by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf("The first request intentionally failed.") }
    LaunchedEffect(requestGeneration) {
        state = DemoContentState.Loading
        runCatching {
            if (failRequest) demoServerApi.demoStatesFailure() else demoServerApi.demoStates()
        }.mapCatching(TemplateResponse::parseDemoData)
            .onSuccess { models ->
                content = models.filterIsInstance<SimpleItem>()
                headers = models.filterIsInstance<DemoHeader>()
                footers = models.filterIsInstance<DemoFooter>()
                state = DemoContentState.Content
            }
            .onFailure {
                errorMessage = it.message ?: "Load failed."
                state = DemoContentState.Error
            }
    }
    fun loadContent() {
        failRequest = false
        requestGeneration += 1
    }
    val items: List<Any> = when (state) {
        DemoContentState.Loading -> listOf(DemoLoading)
        DemoContentState.Empty -> emptyList()
        DemoContentState.Error -> listOf(DemoError(errorMessage))
        DemoContentState.Content -> content
    }
    val status = when (state) {
        DemoContentState.Loading -> "State: Loading"
        DemoContentState.Empty -> "State: Empty"
        DemoContentState.Error -> "State: Error · tap the error row to retry"
        DemoContentState.Content -> "State: Content · Body size: ${content.size}"
    }
    DemoPageFrame(
        destination = DemoDestination.States,
        status = status,
        actions = listOf(
            DemoAction("Loading") { state = DemoContentState.Loading },
            DemoAction("Empty") { state = DemoContentState.Empty },
            DemoAction("Content", ::loadContent)
        )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(
                content = SmartListContent(
                    headers = headers,
                    items = items,
                    footers = footers
                ),
                registry = registry,
                emptyContent = { EmptyContent() },
                onEvent = { event ->
                    if (event.value == DemoEvent.Retry) loadContent()
                }
            )
        }
    }
}

@Composable
fun InteractionDemo(registry: SmartComposeRegistry) {
    var items by remember { mutableStateOf(emptyList<SimpleItem>()) }
    var headers by remember { mutableStateOf(emptyList<DemoHeader>()) }
    var footers by remember { mutableStateOf(emptyList<DemoFooter>()) }
    var reloadGeneration by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(reloadGeneration) {
        runCatching { demoServerApi.demoInteraction().parseDemoData() }
            .onSuccess { models ->
                headers = models.filterIsInstance<DemoHeader>()
                footers = models.filterIsInstance<DemoFooter>()
                items = models.filterIsInstance<SimpleItem>()
                status = "${items.size} body items · every fourth item is locked"
            }
            .onFailure { status = it.message ?: "Load failed." }
    }
    val listState = rememberLazyListState()
    val interaction = rememberSmartListInteractionState(
        listState = listState,
        mutationHandler = object : SmartItemMutationHandler {
            override fun move(request: SmartMoveRequest): Boolean {
                if (request.fromDataIndex !in items.indices ||
                    request.toDataIndex !in items.indices
                ) {
                    return false
                }
                items = items.toMutableList().apply {
                    add(request.toDataIndex, removeAt(request.fromDataIndex))
                }
                status = "Moved item from ${request.fromDataIndex} to ${request.toDataIndex}"
                return true
            }

            override fun remove(request: SmartRemoveRequest): Boolean {
                if (request.dataIndex !in items.indices) return false
                val removed = items[request.dataIndex]
                items = items.toMutableList().apply { removeAt(request.dataIndex) }
                status = "Removed ${removed.text} · Remaining: ${items.size}"
                return true
            }
        },
        policy = object : SmartInteractionPolicy {
            override fun canDrag(item: Any, dataIndex: Int): Boolean =
                (item as? SimpleItem)?.locked == false

            override fun canSwipe(
                item: Any,
                dataIndex: Int,
                direction: SmartSwipeDirection
            ): Boolean = canDrag(item, dataIndex)
        }
    )
    DemoPageFrame(
        destination = DemoDestination.Interaction,
        status = status,
        actions = listOf(
            DemoAction("Reset") {
                reloadGeneration += 1
                status = "Requesting server-mock endpoint…"
            }
        )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
            smartItems(
                content = SmartListContent(
                    headers = headers,
                    items = items,
                    footers = footers
                ),
                registry = registry,
                extension = interaction
            )
        }
    }
}

@Composable
private fun SmartList(
    items: List<Any>,
    registry: SmartComposeRegistry,
    onEvent: (SmartComposeEvent) -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Top
    ) {
        smartItems(
            content = SmartListContent(items = items),
            registry = registry,
            onEvent = onEvent
        )
    }
}
