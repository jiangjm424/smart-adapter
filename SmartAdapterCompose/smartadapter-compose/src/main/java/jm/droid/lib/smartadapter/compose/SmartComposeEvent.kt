package jm.droid.lib.smartadapter.compose

enum class SmartItemSection {
    HEADER,
    BODY,
    FOOTER,
}

data class SmartItemPosition(
    val index: Int,
    val section: SmartItemSection,
    val sectionIndex: Int,
    val dataIndex: Int?,
)

data class SmartComposeEvent(
    val value: Any,
    val item: Any,
    val position: SmartItemPosition,
)

class SmartComposeItemScope internal constructor(
    val position: SmartItemPosition,
    val item: Any,
    val key: Any?,
    private val onEvent: (SmartComposeEvent) -> Unit,
) {
    fun sendEvent(value: Any) {
        onEvent(SmartComposeEvent(value, item, position))
    }
}
