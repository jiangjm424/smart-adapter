package jm.droid.lib.smartadapter.compose.interaction

data class SmartMoveRequest(
    val item: Any,
    val target: Any,
    val fromDataIndex: Int,
    val toDataIndex: Int,
)

data class SmartRemoveRequest(
    val item: Any,
    val dataIndex: Int,
    val direction: SmartSwipeDirection,
)

interface SmartItemMutationHandler {
    fun move(request: SmartMoveRequest): Boolean = false

    fun remove(request: SmartRemoveRequest): Boolean = false
}

interface SmartInteractionPolicy {
    fun canDrag(item: Any, dataIndex: Int): Boolean = true

    fun canSwipe(
        item: Any,
        dataIndex: Int,
        direction: SmartSwipeDirection,
    ): Boolean = true

    data object AllowAll : SmartInteractionPolicy
}

enum class SmartSwipeDirection {
    StartToEnd,
    EndToStart,
}

data class SmartInteractionConfig(
    val dragEnabled: Boolean = true,
    val swipeEnabled: Boolean = true,
    val longPressDragEnabled: Boolean = true,
    val swipeThreshold: Float = 0.35f,
    val allowedSwipeDirections: Set<SmartSwipeDirection> = SmartSwipeDirection.entries.toSet(),
) {
    init {
        require(swipeThreshold in 0f..1f) {
            "swipeThreshold must be between 0 and 1."
        }
    }
}
