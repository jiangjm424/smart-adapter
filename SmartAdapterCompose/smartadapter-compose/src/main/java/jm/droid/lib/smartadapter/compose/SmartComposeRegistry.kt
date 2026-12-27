package jm.droid.lib.smartadapter.compose

import android.util.Log
import androidx.compose.runtime.Composable

class SmartComposeRegistry private constructor(
    private val entries: List<RendererEntry<*>>,
    private val onMissingDelegate: ((Int, Any) -> Unit)?,
) {
    fun resolve(item: Any, position: SmartItemPosition): SmartResolvedItem {
        return SmartResolvedItem(item, position, rendererFor(item), ::reportMissingDelegate)
    }

    /** Stable key the registered renderer assigns to [item], or `null` when it has none or is unregistered. */
    fun keyOf(item: Any): Any? = rendererFor(item)?.key(item)

    private fun rendererFor(item: Any): RendererEntry<*>? {
        return entries.firstOrNull { it.modelClass == item.javaClass }
            ?: entries.firstOrNull { it.modelClass.isAssignableFrom(item.javaClass) }
    }

    private fun reportMissingDelegate(position: Int, item: Any) {
        val listener = onMissingDelegate
        if (listener != null) {
            listener(position, item)
        } else {
            Log.e(
                "SmartAdapterCompose",
                "No ComposeItemRenderer registered for ${item.javaClass.name} at " +
                    "display index $position. Registered types: " +
                    entries.joinToString { it.modelClass.name }.ifEmpty { "none" },
            )
        }
    }

    class Builder : SmartComposeRendererRegistry {
        private val entries = mutableListOf<RendererEntry<*>>()
        private var onMissingDelegate: ((Int, Any) -> Unit)? = null

        inline fun <reified T : Any> register(renderer: ComposeItemRenderer<T>): Builder {
            return register(T::class.java, renderer)
        }

        fun <T : Any> register(
            modelClass: Class<T>,
            renderer: ComposeItemRenderer<T>,
        ): Builder = apply { registerRenderer(modelClass, renderer) }

        override fun <T : Any> registerRenderer(
            modelClass: Class<T>,
            renderer: ComposeItemRenderer<T>,
        ) {
            entries.removeAll { it.modelClass == modelClass }
            entries += RendererEntry(modelClass, renderer)
        }

        /**
         * 兜底项成功组合后报告，position 包含 Header，item 为原始对象。
         * 重复组合可能重复报告；回调仅用于记录或上报，不要同步修改列表。
         */
        fun onMissingDelegate(listener: (position: Int, item: Any) -> Unit): Builder = apply {
            onMissingDelegate = listener
        }

        fun build(): SmartComposeRegistry = SmartComposeRegistry(entries.toList(), onMissingDelegate)
    }
}

fun smartComposeRegistry(
    block: SmartComposeRegistry.Builder.() -> Unit,
): SmartComposeRegistry = SmartComposeRegistry.Builder().apply(block).build()

internal class RendererEntry<T : Any>(
    val modelClass: Class<T>,
    private val renderer: ComposeItemRenderer<T>,
) {
    fun key(item: Any): Any? = renderer.key(cast(item))

    fun contentType(item: Any): Any? = renderer.contentType(cast(item))

    fun isSticky(item: Any): Boolean = renderer.isSticky(cast(item))

    fun span(item: Any, maxLineSpan: Int): Int {
        return renderer.span(cast(item), maxLineSpan)
    }

    @Composable
    fun Content(item: Any, scope: SmartComposeItemScope) {
        renderer.Content(cast(item), scope)
    }

    private fun cast(item: Any): T = requireNotNull(modelClass.cast(item))
}
