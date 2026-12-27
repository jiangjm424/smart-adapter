package jm.droid.lib.smartadapter.compose

data class SmartListContent(
    val items: List<Any>,
    val headers: List<Any> = emptyList(),
    val footers: List<Any> = emptyList(),
)
