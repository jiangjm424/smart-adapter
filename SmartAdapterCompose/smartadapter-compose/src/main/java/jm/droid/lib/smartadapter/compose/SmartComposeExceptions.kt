package jm.droid.lib.smartadapter.compose

class DuplicateItemKeyException(
    key: Any,
    firstPosition: SmartItemPosition,
    duplicatePosition: SmartItemPosition,
) : IllegalArgumentException(
    "Item key '$key' is duplicated at display indices " +
        "${firstPosition.index} and ${duplicatePosition.index}. " +
        "Keys must be unique across headers, body items, and footers.",
)
