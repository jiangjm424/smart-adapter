@file:Suppress("ktlint:standard:function-naming")

package jm.droid.sample.smartadapter.compose

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import jm.droid.lib.smartadapter.compose.SmartComposeRegistry
import jm.droid.lib.smartadapter.compose.smartComposeRegistry
import jm.droid.sample.smartadapter.compose.smartadapter.generated.registerAllGeneratedComposeRenderers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                SmartAdapterDemoApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartAdapterDemoApp() {
    var destination by remember { mutableStateOf(DemoDestination.SingleType) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val registry = remember {
        smartComposeRegistry {
            registerAllGeneratedComposeRenderers()
        }
    }
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "SmartAdapter",
                        modifier = Modifier.padding(start = 28.dp, top = 28.dp, end = 28.dp),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Compose showcase",
                        modifier = Modifier.padding(start = 28.dp, top = 4.dp, bottom = 20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    DemoGroup.entries.forEach { group ->
                        Text(
                            group.title,
                            modifier = Modifier.padding(start = 28.dp, top = 18.dp, bottom = 6.dp),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge
                        )
                        DemoDestination.entries.filter { it.group == group }.forEach { item ->
                            NavigationDrawerItem(
                                label = { Text(item.title) },
                                selected = item == destination,
                                onClick = {
                                    destination = item
                                    coroutineScope.launch { drawerState.close() }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(destination.title) },
                    navigationIcon = {
                        IconButton(onClick = { coroutineScope.launch { drawerState.open() } }) {
                            Text("☰", style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                )
            }
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
            ) {
                DemoDestinationContent(destination, registry)
            }
        }
    }
}

@Composable
private fun DemoDestinationContent(destination: DemoDestination, registry: SmartComposeRegistry) {
    when (destination) {
        DemoDestination.SingleType -> SingleTypeDemo(registry)
        DemoDestination.CoreBasics -> CoreBasicsDemo(registry)
        DemoDestination.Diff -> DiffDemo(registry)
        DemoDestination.HeaderFooter -> HeaderFooterDemo(registry)
        DemoDestination.StickyHeader -> StickyHeaderDemo(registry)
        DemoDestination.States -> StatesDemo(registry)
        DemoDestination.Interaction -> InteractionDemo(registry)
        DemoDestination.Tree -> TreeDemo(registry, grouped = false)
        DemoDestination.GroupedTree -> TreeDemo(registry, grouped = true)
        DemoDestination.Selection -> SelectionDemo(registry)
        DemoDestination.Decoration -> DecorationDemo(registry)
        DemoDestination.Animation -> AnimationDemo(registry)
        DemoDestination.SwipeMenu -> SwipeMenuDemo(registry)
        DemoDestination.Templates -> TemplatesDemo(registry)
        DemoDestination.SingleTypePaging -> SingleTypePagingDemo(registry)
        DemoDestination.Paging -> PagingDemo(registry)
        DemoDestination.BatchManagement -> BatchManagementDemo(registry)
        DemoDestination.DynamicHome -> DynamicHomeDemo(registry)
        DemoDestination.StickyGrid -> StickyGridDemo(registry)
        DemoDestination.CommentTree -> CommentTreeDemo(registry)
    }
}

@Preview(showBackground = true)
@Composable
private fun SmartAdapterDemoPreview() {
    MaterialTheme {
        SmartAdapterDemoApp()
    }
}
