package jm.droid.lib.smartadapter.compose

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class SmartResolvedItem internal constructor(
    private val item: Any,
    val position: SmartItemPosition,
    private val renderer: RendererEntry<*>?,
    private val onMissingDelegate: (Int, Any) -> Unit,
) {
    val itemClass: Class<*> = item.javaClass

    val key: Any? = if (renderer == null) {
        "@smartadapter/missing:$item:${position.index}"
    } else {
        renderer.key(item)
    }

    val contentType: Any? = if (renderer == null) MissingRendererContentType else renderer.contentType(item)

    val isSticky: Boolean = renderer?.isSticky(item) ?: false

    fun span(maxLineSpan: Int): Int {
        val span = renderer?.span(item, maxLineSpan) ?: 1
        require(span in 1..maxLineSpan) {
            "Renderer for ${item.javaClass.name} returned span $span at display index " +
                "${position.index}; expected a value in 1..$maxLineSpan."
        }
        return span
    }

    @Composable
    fun Content(
        extension: SmartComposeItemExtension? = null,
        onEvent: (SmartComposeEvent) -> Unit = {},
    ) {
        if (renderer == null) {
            Spacer(Modifier.requiredSize(0.dp))
            SideEffect { onMissingDelegate(position.index, item) }
            return
        }
        val scope = SmartComposeItemScope(position, item, key, onEvent)
        if (extension == null) {
            renderer.Content(item, scope)
        } else {
            extension.Content(scope) {
                renderer.Content(item, scope)
            }
        }
    }
}

private data object MissingRendererContentType
