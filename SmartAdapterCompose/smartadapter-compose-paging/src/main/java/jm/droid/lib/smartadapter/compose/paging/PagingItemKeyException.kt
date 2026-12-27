package jm.droid.lib.smartadapter.compose.paging

class PagingItemKeyException(itemClass: Class<*>) : IllegalArgumentException(
    "ComposeItemRenderer for ${itemClass.name} must return a non-null key when used with Paging.",
)
