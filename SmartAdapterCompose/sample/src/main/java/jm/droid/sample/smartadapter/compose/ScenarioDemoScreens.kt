@file:Suppress("ktlint:standard:function-naming")

package jm.droid.sample.smartadapter.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import jm.droid.lib.smartadapter.compose.SmartComposeRegistry
import jm.droid.lib.smartadapter.compose.SmartListContent
import jm.droid.lib.smartadapter.compose.smartItems
import jm.droid.lib.smartadapter.compose.tree.SmartTreeController
import jm.droid.lib.smartadapter.compose.tree.TreeNode

private enum class HomeScenario {
    Initial,
    Updated,
    Empty,
    Invalid
}

@Composable
fun DynamicHomeDemo(registry: SmartComposeRegistry) {
    var scenario by remember { mutableStateOf(HomeScenario.Initial) }
    var generation by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<Any>>(listOf(DemoLoading)) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(scenario, generation) {
        items = listOf(DemoLoading)
        status = "Requesting server-mock endpoint…"
        val result = runCatching {
            val response = when (scenario) {
                HomeScenario.Initial -> demoServerApi.demoDynamicHome()
                HomeScenario.Updated -> demoServerApi.demoDynamicHomeUpdated()
                HomeScenario.Empty -> demoServerApi.demoDynamicHomeEmpty()
                HomeScenario.Invalid -> demoServerApi.invalidTemplates()
            }
            response.parseDemoData()
        }
        result.onSuccess {
            items = it
            status = "Parsed server response · Models: ${it.size}"
        }.onFailure {
            val message = it.message ?: "Load failed."
            items = listOf(DemoError(message))
            status = message
        }
    }
    fun load(next: HomeScenario) {
        scenario = next
        generation += 1
    }
    DemoPageFrame(
        destination = DemoDestination.DynamicHome,
        status = status,
        actions = listOf(
            DemoAction("Reload") { load(HomeScenario.Initial) },
            DemoAction("Update") { load(HomeScenario.Updated) },
            DemoAction("Empty") { load(HomeScenario.Empty) },
            DemoAction("Invalid") { load(HomeScenario.Invalid) }
        )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(
                content = SmartListContent(items),
                registry = registry,
                emptyContent = { EmptyContent() },
                onEvent = { if (it.value == DemoEvent.Retry) load(HomeScenario.Initial) }
            )
        }
    }
}

@Composable
fun StickyGridDemo(registry: SmartComposeRegistry) {
    var reload by remember { mutableIntStateOf(0) }
    var content by remember { mutableStateOf(SmartListContent(items = emptyList())) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(reload) {
        runCatching { demoServerApi.demoStickyGrid().parseDemoData() }
            .onSuccess { models ->
                content = SmartListContent(
                    headers = models.filterIsInstance<GridPageHeader>(),
                    items = models.filterNot { it is GridPageHeader || it is GridPageFooter },
                    footers = models.filterIsInstance<GridPageFooter>()
                )
                val sectionCount = content.items.count { it is GridSection }
                val productCount = content.items.count { it is GridProduct }
                status = "Sections: $sectionCount · Products: $productCount"
            }
            .onFailure { status = it.message ?: "Load failed." }
    }
    DemoPageFrame(
        destination = DemoDestination.StickyGrid,
        status = status,
        actions = listOf(
            DemoAction("Reload") {
                status = "Requesting server-mock endpoint…"
                reload += 1
            }
        )
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            smartItems(content = content, registry = registry)
        }
    }
}

@Composable
fun CommentTreeDemo(registry: SmartComposeRegistry) {
    val controller = remember { SmartTreeController() }
    var updated by remember { mutableStateOf(false) }
    var preserveExpansion by remember { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }
    var rootCount by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Requesting server-mock endpoint…") }
    LaunchedEffect(updated, generation) {
        runCatching {
            val response = if (updated) {
                demoServerApi.demoCommentTreeUpdated()
            } else {
                demoServerApi.demoCommentTree()
            }
            response.parseDemoData().filterIsInstance<TreeNode>()
        }.onSuccess { roots ->
            rootCount = roots.size
            controller.submit(
                roots = roots,
                preserveExpansion = preserveExpansion,
                initialExpandedKeys = setOf(1000)
            )
            status = "Threads: $rootCount · Visible comments: ${controller.visibleItems.size}"
        }.onFailure { status = it.message ?: "Load failed." }
    }
    val items = controller.visibleItems
    fun submit(nextUpdated: Boolean, shouldPreserveExpansion: Boolean) {
        updated = nextUpdated
        preserveExpansion = shouldPreserveExpansion
        generation += 1
        status = "Requesting server-mock endpoint…"
    }
    DemoPageFrame(
        destination = DemoDestination.CommentTree,
        status = if (status.startsWith("Threads:")) {
            "Threads: $rootCount · Visible comments: ${items.size}"
        } else {
            status
        },
        actions = listOf(
            DemoAction("Expand all", controller::expandAll),
            DemoAction("Collapse all", controller::collapseAll),
            DemoAction("Refresh") { submit(nextUpdated = true, shouldPreserveExpansion = true) },
            DemoAction("Reset") { submit(nextUpdated = false, shouldPreserveExpansion = false) }
        )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            smartItems(
                content = SmartListContent(items),
                registry = registry,
                extension = controller
            )
        }
    }
}
