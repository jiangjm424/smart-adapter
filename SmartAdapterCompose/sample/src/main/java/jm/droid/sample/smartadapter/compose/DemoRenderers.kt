package jm.droid.sample.smartadapter.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jm.droid.lib.smartadapter.compose.ComposeItemRenderer
import jm.droid.lib.smartadapter.compose.SmartComposeItemScope
import jm.droid.lib.smartadapter.compose.SmartComposeRenderer
import jm.droid.lib.smartadapter.compose.interaction.interactionState
import jm.droid.lib.smartadapter.compose.interaction.SmartSwipeMenu
import jm.droid.lib.smartadapter.compose.interaction.smartDragHandle
import jm.droid.lib.smartadapter.compose.selection.selectionState
import jm.droid.lib.smartadapter.compose.tree.expansionState
import jm.droid.lib.smartadapter.compose.tree.treeState

@SmartComposeRenderer
class SimpleItemRenderer : ComposeItemRenderer<SimpleItem>() {
    override fun key(item: SimpleItem): Any = "simple-${item.id}"

    @Composable
    override fun Content(item: SimpleItem, scope: SmartComposeItemScope) {
        val selection = scope.selectionState
        val interaction = scope.interactionState
        Card(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth()
                .heightIn(min = if (item.variableHeight) (68 + item.id % 3 * 28).dp else 72.dp)
                .alpha(if (selection?.selected == true) 0.58f else 1f)
                .clickable {
                    if (selection != null) selection.toggle()
                    else scope.sendEvent(DemoEvent.ItemClicked(item))
                },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selection?.selected == true) "✓ ${item.text}" else item.text,
                        style = MaterialTheme.typography.bodyLarge,
                        fontStyle = FontStyle.Italic,
                    )
                    item.detail?.let {
                        Text(
                            text = it,
                            modifier = Modifier.padding(top = 4.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (interaction?.dragEnabled == true) {
                    Text(
                        text = "Drag",
                        modifier = Modifier.smartDragHandle(interaction),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else if (item.locked) {
                    Text(
                        text = "Locked",
                        color = MaterialTheme.colorScheme.outline,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@SmartComposeRenderer
class FeatureItemRenderer : ComposeItemRenderer<FeatureItem>() {
    override fun key(item: FeatureItem): Any = "feature-${item.id}"

    @Composable
    override fun Content(item: FeatureItem, scope: SmartComposeItemScope) {
        Card(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(item.title, fontWeight = FontWeight.SemiBold)
                Text(
                    item.description,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@SmartComposeRenderer
class DemoSectionRenderer : ComposeItemRenderer<DemoSection>() {
    override fun key(item: DemoSection): Any = "section-${item.id}"

    override fun isSticky(item: DemoSection): Boolean = item.sticky

    override fun span(item: DemoSection, maxLineSpan: Int): Int = maxLineSpan

    @Composable
    override fun Content(item: DemoSection, scope: SmartComposeItemScope) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(
                item.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@SmartComposeRenderer
class DemoHeaderRenderer : ComposeItemRenderer<DemoHeader>() {
    override fun key(item: DemoHeader): Any = "header-${item.id}"

    override fun span(item: DemoHeader, maxLineSpan: Int): Int = maxLineSpan

    @Composable
    override fun Content(item: DemoHeader, scope: SmartComposeItemScope) {
        Text(
            item.text,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@SmartComposeRenderer
class DemoFooterRenderer : ComposeItemRenderer<DemoFooter>() {
    override fun key(item: DemoFooter): Any = "footer-${item.id}"

    override fun span(item: DemoFooter, maxLineSpan: Int): Int = maxLineSpan

    @Composable
    override fun Content(item: DemoFooter, scope: SmartComposeItemScope) {
        Text(
            item.text,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@SmartComposeRenderer
class LoadingRenderer : ComposeItemRenderer<DemoLoading>() {
    override fun key(item: DemoLoading): Any = "loading"

    override fun span(item: DemoLoading, maxLineSpan: Int): Int = maxLineSpan

    @Composable
    override fun Content(item: DemoLoading, scope: SmartComposeItemScope) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
            Text("Loading…", modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@SmartComposeRenderer
class ErrorRenderer : ComposeItemRenderer<DemoError>() {
    override fun key(item: DemoError): Any = "error"

    override fun span(item: DemoError, maxLineSpan: Int): Int = maxLineSpan

    @Composable
    override fun Content(item: DemoError, scope: SmartComposeItemScope) {
        Card(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .clickable { scope.sendEvent(DemoEvent.Retry) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Load failed. Tap to retry.", fontWeight = FontWeight.SemiBold)
                Text(item.message, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@SmartComposeRenderer
class TreeDemoItemRenderer : ComposeItemRenderer<TreeDemoItem>() {
    override fun key(item: TreeDemoItem): Any = "tree-${item.key}"

    @Composable
    override fun Content(item: TreeDemoItem, scope: SmartComposeItemScope) {
        val tree = scope.treeState
        val label = when {
            tree?.expandable != true -> item.text
            tree.expanded -> "▼ ${item.text}"
            else -> "▶ ${item.text}"
        }
        if (item.grouped) {
            Text(
                text = label,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = tree?.expandable == true) { tree?.toggle() }
                    .padding(
                        start = (32 + (tree?.info?.depth ?: 0) * 20).dp,
                        end = 32.dp,
                        top = 16.dp,
                        bottom = 16.dp,
                    ),
            )
            return
        }
        Card(
            modifier = Modifier
                .padding(
                    start = (16 + (tree?.info?.depth ?: 0) * 20).dp,
                    end = 16.dp,
                    top = 5.dp,
                    bottom = 5.dp,
                )
                .fillMaxWidth()
                .clickable(enabled = tree?.expandable == true) { tree?.toggle() },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Text(
                text = label,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@SmartComposeRenderer
class HomeHeroRenderer : ComposeItemRenderer<HomeHero>() {
    override fun key(item: HomeHero): Any = "hero-${item.id}"

    @Composable
    override fun Content(item: HomeHero, scope: SmartComposeItemScope) {
        Card(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(item.subtitle, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@SmartComposeRenderer
class HomeNoticeRenderer : ComposeItemRenderer<HomeNotice>() {
    override fun key(item: HomeNotice): Any = "notice-${item.id}"

    @Composable
    override fun Content(item: HomeNotice, scope: SmartComposeItemScope) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .fillMaxWidth(),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(item.text, modifier = Modifier.padding(12.dp))
        }
    }
}

@SmartComposeRenderer
class HomeArticleRenderer : ComposeItemRenderer<HomeArticle>() {
    override fun key(item: HomeArticle): Any = "home-article-${item.id}"

    @Composable
    override fun Content(item: HomeArticle, scope: SmartComposeItemScope) {
        Card(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(item.category, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                Text(item.title, modifier = Modifier.padding(top = 4.dp), fontWeight = FontWeight.SemiBold)
                Text(item.summary, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@SmartComposeRenderer
class ManagedItemRenderer : ComposeItemRenderer<ManagedItem>() {
    override fun key(item: ManagedItem): Any = "managed-${item.id}"

    @Composable
    override fun Content(item: ManagedItem, scope: SmartComposeItemScope) {
        val selection = scope.selectionState
        val expansion = scope.expansionState
        val cardContent: @Composable () -> Unit = {
            Card(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .clickable { selection?.toggle() },
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (selection?.selected == true) "✓ ${item.title}" else item.title,
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (expansion?.expanded == true) "Collapse" else "Expand",
                            modifier = Modifier.clickable { expansion?.toggle() },
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    AnimatedVisibility(expansion?.expanded == true) {
                        Text(item.description, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
        val menuActions = LocalManagedMenuActions.current
        if (menuActions == null) {
            cardContent()
        } else {
            SmartSwipeMenu(
                key = item.id,
                state = menuActions.state,
                menuContent = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { menuActions.delete(item) }) { Text("Delete") }
                    }
                },
                content = { cardContent() },
            )
        }
    }
}

@SmartComposeRenderer
class SwipeMenuItemRenderer : ComposeItemRenderer<SwipeMenuItem>() {
    override fun key(item: SwipeMenuItem): Any = "swipe-menu-${item.id}"

    @Composable
    override fun Content(item: SwipeMenuItem, scope: SmartComposeItemScope) {
        val actions = LocalSwipeMenuActions.current
        if (actions == null) {
            Text(item.text, modifier = Modifier.fillMaxWidth().padding(16.dp))
            return
        }
        SmartSwipeMenu(
            key = item.id,
            state = actions.state,
            revealMode = actions.revealMode,
            onOpened = { actions.onOpened(item) },
            menuContent = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { actions.onMore(item) }) { Text("More") }
                    TextButton(onClick = { actions.onDelete(item) }) { Text("Delete") }
                }
            },
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Text(
                    item.text,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@SmartComposeRenderer
class GridPageHeaderRenderer : ComposeItemRenderer<GridPageHeader>() {
    override fun key(item: GridPageHeader): Any = "grid-header-${item.id}"

    override fun span(item: GridPageHeader, maxLineSpan: Int): Int = maxLineSpan

    @Composable
    override fun Content(item: GridPageHeader, scope: SmartComposeItemScope) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(item.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@SmartComposeRenderer
class GridSectionRenderer : ComposeItemRenderer<GridSection>() {
    override fun key(item: GridSection): Any = "grid-section-${item.id}"

    override fun isSticky(item: GridSection): Boolean = true

    override fun span(item: GridSection, maxLineSpan: Int): Int = maxLineSpan

    @Composable
    override fun Content(item: GridSection, scope: SmartComposeItemScope) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(item.title, modifier = Modifier.fillMaxWidth().padding(12.dp), fontWeight = FontWeight.Bold)
        }
    }
}

@SmartComposeRenderer
class GridProductRenderer : ComposeItemRenderer<GridProduct>() {
    override fun key(item: GridProduct): Any = "product-${item.id}"

    @Composable
    override fun Content(item: GridProduct, scope: SmartComposeItemScope) {
        Card(modifier = Modifier.padding(5.dp).fillMaxWidth().heightIn(min = 112.dp)) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(item.title, fontWeight = FontWeight.SemiBold)
                Text(item.price, modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@SmartComposeRenderer
class GridPageFooterRenderer : ComposeItemRenderer<GridPageFooter>() {
    override fun key(item: GridPageFooter): Any = "grid-footer-${item.id}"

    override fun span(item: GridPageFooter, maxLineSpan: Int): Int = maxLineSpan

    @Composable
    override fun Content(item: GridPageFooter, scope: SmartComposeItemScope) {
        Text(item.text, modifier = Modifier.fillMaxWidth().padding(20.dp), style = MaterialTheme.typography.bodySmall)
    }
}

@SmartComposeRenderer
class CommentItemRenderer : ComposeItemRenderer<CommentItem>() {
    override fun key(item: CommentItem): Any = "comment-${item.key}"

    @Composable
    override fun Content(item: CommentItem, scope: SmartComposeItemScope) {
        val tree = scope.treeState
        Card(
            modifier = Modifier
                .padding(start = (16 + item.depth * 20).dp, end = 16.dp, top = 5.dp, bottom = 5.dp)
                .fillMaxWidth()
                .clickable(enabled = tree?.expandable == true) { tree?.toggle() },
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row {
                    Text(item.author, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text("♥ ${item.likes}", color = Color(0xFFE64A67))
                }
                Text(item.message, modifier = Modifier.padding(top = 6.dp))
                if (item.replyCount > 0) {
                    Text(
                        "${if (tree?.expanded == true) "▼" else "▶"} ${item.replyCount} replies",
                        modifier = Modifier.padding(top = 6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyContent() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("No content", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
