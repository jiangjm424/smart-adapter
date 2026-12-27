package jm.droid.lib.smartadapter.compose

import androidx.compose.runtime.Composable

abstract class ComposeItemRenderer<T : Any> {
    open fun key(item: T): Any? = null

    open fun contentType(item: T): Any = item.javaClass

    open fun isSticky(item: T): Boolean = false

    open fun span(item: T, maxLineSpan: Int): Int = 1

    @Composable
    abstract fun Content(item: T, scope: SmartComposeItemScope)
}
