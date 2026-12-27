@file:Suppress("ktlint:standard:function-naming")

package jm.droid.sample.smartadapter.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import jm.droid.lib.smartadapter.compose.SmartComposeRegistry
import jm.droid.lib.smartadapter.compose.SmartListContent
import jm.droid.lib.smartadapter.compose.animation.SmartItemAnimation
import jm.droid.lib.smartadapter.compose.animation.rememberSmartItemAnimationExtension
import jm.droid.lib.smartadapter.compose.animation.rememberSmartItemAnimationState
import jm.droid.lib.smartadapter.compose.interaction.SmartInteractionConfig
import jm.droid.lib.smartadapter.compose.interaction.SmartItemMutationHandler
import jm.droid.lib.smartadapter.compose.interaction.SmartRemoveRequest
import jm.droid.lib.smartadapter.compose.interaction.SmartSwipeMenuRevealMode
import jm.droid.lib.smartadapter.compose.interaction.SmartSwipeMenuState
import jm.droid.lib.smartadapter.compose.interaction.rememberSmartListInteractionState
import jm.droid.lib.smartadapter.compose.interaction.rememberSmartSwipeMenuState
import jm.droid.lib.smartadapter.compose.selection.SmartSelectionController
import jm.droid.lib.smartadapter.compose.smartItems
import jm.droid.lib.smartadapter.compose.tree.SmartTreeController
import jm.droid.lib.smartadapter.compose.tree.TreeNode
import jm.droid.lib.smartadapter.compose.tree.smartTreeGroupBackground

internal data class SwipeMenuActions(
    val state: SmartSwipeMenuState,
    val revealMode: SmartSwipeMenuRevealMode,
    val onOpened: (SwipeMenuItem) -> Unit,
    val onMore: (SwipeMenuItem) -> Unit,
    val onDelete: (SwipeMenuItem) -> Unit
)

internal val LocalSwipeMenuActions = compositionLocalOf<SwipeMenuActions?> { null }

@Composable
fun TreeDemo(registry: SmartComposeRegistry, grouped: Boolean) {
    val controller = remember(grouped) { SmartTreeController() }
    var reloadGeneration by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(grouped, reloadGeneration) {
        runCatching {
            demoServerApi.demoTree().parseDemoData().filterIsInstance<TreeNode>()
        }.onSuccess { roots ->
            controller.submit(
                roots = roots.map { if (grouped) it.asGroupedTree() else it },
                preserveExpansion = false,
                initialExpandedKeys = setOf(100)
            )
            status = "Visible nodes: ${controller.visibleItems.size} · tap a parent row to toggle"
        }.onFailure { status = it.message ?: "Load failed." }
    }
    val items = controller.visibleItems
    val listState = rememberLazyListState()
    val destination = if (grouped) DemoDestination.GroupedTree else DemoDestination.Tree
    val displayedStatus = if (status.startsWith("Visible nodes:")) {
        "Visible nodes: ${items.size} · tap a parent row to toggle"
    } else {
        status
    }
    DemoPageFrame(
        destination = destination,
        status = displayedStatus,
        actions = listOf(
            DemoAction("Expand all", controller::expandAll),
            DemoAction("Collapse all", controller::collapseAll),
            DemoAction("Reset") {
                reloadGeneration += 1
                status = "Requesting server-mock endpoint…"
            }
        )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (grouped) {
                        Modifier.smartTreeGroupBackground(
                            state = listState,
                            controller = controller,
                            itemKey = { item -> "tree-${(item as TreeDemoItem).key}" },
                            backgroundColor = MaterialTheme.colorScheme.surface,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            borderWidth = 1.dp
                        )
                    } else {
                        Modifier
                    }
                ),
            state = listState
        ) {
            smartItems(
                content = SmartListContent(items = items),
                registry = registry,
                extension = controller
            )
        }
    }
}

@Composable
fun SelectionDemo(registry: SmartComposeRegistry) {
    var items by remember { mutableStateOf(emptyList<SimpleItem>()) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(Unit) {
        runCatching { demoServerApi.demoShowcases().parseDemoData().filterIsInstance<SimpleItem>() }
            .onSuccess {
                items = it
                status = "Ready"
            }
            .onFailure { status = it.message ?: "Load failed." }
    }
    val selection = remember {
        SmartSelectionController(
            itemsProvider = { items },
            keyProvider = { (it as SimpleItem).id },
            selectable = { it is SimpleItem }
        )
    }
    val state = selection.state
    DemoPageFrame(
        destination = DemoDestination.Selection,
        status = if (items.isEmpty()) {
            status
        } else {
            "Selection mode: ${if (state.selectionMode) "ON" else "OFF"} · Selected: ${state.selectedCount} / ${state.selectableCount}"
        },
        actions = listOf(
            DemoAction("Selection mode", selection::enterSelectionMode),
            DemoAction("Select all", selection::selectAll),
            DemoAction("Invert", selection::invertSelection),
            DemoAction("Exit", selection::exitSelectionMode)
        )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(
                content = SmartListContent(items = items),
                registry = registry,
                extension = selection
            )
        }
    }
}

private enum class DecorationLayout(val label: String) {
    Linear("Linear"),
    Grid("Grid"),
    Staggered("Staggered")
}

@Composable
fun DecorationDemo(registry: SmartComposeRegistry) {
    var layout by remember { mutableStateOf(DecorationLayout.Linear) }
    var reload by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf(emptyList<SimpleItem>()) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(reload) {
        runCatching { demoServerApi.demoShowcases().parseDemoData().filterIsInstance<SimpleItem>() }
            .onSuccess {
                items = it
                status = "Loaded ${it.size} server items"
            }
            .onFailure { status = it.message ?: "Load failed." }
    }
    DemoPageFrame(
        destination = DemoDestination.Decoration,
        status = if (items.isEmpty()) status else "Layout: ${layout.label} · Items: ${items.size}",
        actions = listOf(
            DemoAction("Linear") { layout = DecorationLayout.Linear },
            DemoAction("Grid") { layout = DecorationLayout.Grid },
            DemoAction("Staggered") { layout = DecorationLayout.Staggered },
            DemoAction("Reload") {
                status = "Requesting server-mock endpoint…"
                reload += 1
            }
        )
    ) {
        when (layout) {
            DecorationLayout.Linear -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                smartItems(SmartListContent(items), registry)
            }

            DecorationLayout.Grid -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                smartItems(SmartListContent(items), registry)
            }

            DecorationLayout.Staggered -> LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalItemSpacing = 12.dp
            ) {
                smartItems(SmartListContent(items), registry, laneCount = 2)
            }
        }
    }
}

@Composable
fun AnimationDemo(registry: SmartComposeRegistry) {
    var strategy by remember { mutableStateOf(SmartItemAnimation.FadeIn) }
    var items by remember { mutableStateOf(emptyList<SimpleItem>()) }
    var loadStatus by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(Unit) {
        runCatching { demoServerApi.demoShowcases().parseDemoData().filterIsInstance<SimpleItem>() }
            .onSuccess {
                items = it
                loadStatus = "Loaded ${it.size} server items"
            }
            .onFailure { loadStatus = it.message ?: "Load failed." }
    }
    val animationState = rememberSmartItemAnimationState()
    val extension = rememberSmartItemAnimationExtension(animationState, strategy)
    val strategyLabel = when (strategy) {
        SmartItemAnimation.FadeIn -> "Fade"
        SmartItemAnimation.SlideFromBottom -> "Slide"
        SmartItemAnimation.ScaleIn -> "Scale"
    }
    val status = if (items.isEmpty()) {
        loadStatus
    } else {
        "Strategy: $strategyLabel · Items: ${items.size}"
    }
    DemoPageFrame(
        destination = DemoDestination.Animation,
        status = status,
        actions = listOf(
            DemoAction("Fade") {
                strategy = SmartItemAnimation.FadeIn
                animationState.replay()
            },
            DemoAction("Slide") {
                strategy = SmartItemAnimation.SlideFromBottom
                animationState.replay()
            },
            DemoAction("Scale") {
                strategy = SmartItemAnimation.ScaleIn
                animationState.replay()
            },
            DemoAction("Replay", animationState::replay),
            DemoAction("Shuffle") { items = items.shuffled() }
        )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(
                content = SmartListContent(items),
                registry = registry,
                extension = extension,
                itemModifier = { Modifier.animateItem() }
            )
        }
    }
}

private enum class SwipeDemoMode {
    Drawing,
    Menu
}

@Composable
fun SwipeMenuDemo(registry: SmartComposeRegistry) {
    var mode by remember { mutableStateOf(SwipeDemoMode.Drawing) }
    var revealMode by remember { mutableStateOf(SmartSwipeMenuRevealMode.FixedMenu) }
    var items by remember { mutableStateOf(emptyList<SimpleItem>()) }
    var reloadGeneration by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(reloadGeneration) {
        runCatching { demoServerApi.demoShowcases().parseDemoData().filterIsInstance<SimpleItem>() }
            .onSuccess {
                items = it
                status = "Mode: custom drawing · swipe either direction to remove"
            }
            .onFailure { status = it.message ?: "Load failed." }
    }
    val menuState = rememberSmartSwipeMenuState()
    val listState = rememberLazyListState()
    val interaction = rememberSmartListInteractionState(
        listState = listState,
        mutationHandler = object : SmartItemMutationHandler {
            override fun remove(request: SmartRemoveRequest): Boolean {
                val item = request.item as? SimpleItem ?: return false
                items = items.filterNot { it.id == item.id }
                status = "Removed ${item.text} · Remaining: ${items.size}"
                return true
            }
        },
        config = SmartInteractionConfig(dragEnabled = false, swipeEnabled = true)
    )
    val menuItems = items.map { SwipeMenuItem(it.id, it.text) }
    val actions = SwipeMenuActions(
        state = menuState,
        revealMode = revealMode,
        onOpened = { status = "Menu opened for ${it.text}" },
        onMore = {
            menuState.close()
            status = "More selected for ${it.text}"
        },
        onDelete = { item ->
            menuState.close()
            items = items.filterNot { it.id == item.id }
            status = "Removed ${item.text} · Remaining: ${items.size}"
        }
    )
    DemoPageFrame(
        destination = DemoDestination.SwipeMenu,
        status = status,
        actions = listOf(
            DemoAction("Draw & dismiss") {
                menuState.close()
                mode = SwipeDemoMode.Drawing
                status = "Mode: custom drawing · swipe either direction to remove"
            },
            DemoAction("Item slides") {
                menuState.close()
                mode = SwipeDemoMode.Menu
                revealMode = SmartSwipeMenuRevealMode.FixedMenu
                status = "Mode: fixed menu · item follows the swipe"
            },
            DemoAction("Menu slides") {
                menuState.close()
                mode = SwipeDemoMode.Menu
                revealMode = SmartSwipeMenuRevealMode.SlidingMenu
                status = "Mode: fixed item · menu follows the swipe"
            },
            DemoAction("Close menu", menuState::close),
            DemoAction("Reload") {
                menuState.close()
                status = "Requesting server-mock endpoint…"
                reloadGeneration += 1
            }
        )
    ) {
        CompositionLocalProvider(LocalSwipeMenuActions provides actions) {
            LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
                smartItems(
                    content = SmartListContent(
                        items = if (mode == SwipeDemoMode.Drawing) items else menuItems
                    ),
                    registry = registry,
                    extension = interaction.takeIf { mode == SwipeDemoMode.Drawing }
                )
            }
        }
    }
}

@Composable
fun TemplatesDemo(registry: SmartComposeRegistry) {
    var invalid by remember { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<Any>>(listOf(DemoLoading)) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(invalid, generation) {
        items = listOf(DemoLoading)
        status = "Requesting server-mock endpoint…"
        runCatching {
            val response = if (invalid) {
                demoServerApi.invalidTemplates()
            } else {
                demoServerApi.templates()
            }
            response.parseDemoData()
        }.onSuccess {
            items = it
            status = "HTTP response parsed · Models: ${it.size}"
        }.onFailure {
            val message = it.message ?: "Load failed."
            items = listOf(DemoError(message))
            status = message
        }
    }
    fun load(nextInvalid: Boolean) {
        invalid = nextInvalid
        generation += 1
    }
    DemoPageFrame(
        destination = DemoDestination.Templates,
        status = status,
        actions = listOf(
            DemoAction("Load templates") { load(nextInvalid = false) },
            DemoAction("Load unknown type") { load(nextInvalid = true) }
        )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(
                content = SmartListContent(items),
                registry = registry,
                emptyContent = { EmptyContent() },
                onEvent = { if (it.value == DemoEvent.Retry) load(nextInvalid = false) }
            )
        }
    }
}

private fun TreeNode.asGroupedTree(): TreeNode = copy(
    item = (item as TreeDemoItem).copy(grouped = true),
    children = children.map { it.asGroupedTree() }
)
