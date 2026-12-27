/*
 * Copyright 2026 The Jmdroid Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package jm.droid.lib.smartadapter.interaction

import android.graphics.Canvas
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.SmartAdapterHost
import jm.droid.lib.smartadapter.SmartAdapterItemMutations

class SmartItemTouchCallback(
    private val smartAdapter: SmartAdapterHost,
    private val dragDirections: Int = ItemTouchHelper.UP or ItemTouchHelper.DOWN,
    private val swipeDirections: Int = ItemTouchHelper.START or ItemTouchHelper.END,
    private val policy: Policy = Policy.AllowAll,
    private val longPressDragEnabled: Boolean = true,
    private val itemViewSwipeEnabled: Boolean = true,
) : ItemTouchHelper.Callback() {
    private val mutations = requireNotNull(smartAdapter as? SmartAdapterItemMutations) {
        "SmartItemTouchCallback requires SmartAdapterItemMutations support."
    }
    private var drawing: Drawing? = null

    constructor(
        smartAdapter: ISmartAdapter,
        dragDirections: Int = ItemTouchHelper.UP or ItemTouchHelper.DOWN,
        swipeDirections: Int = ItemTouchHelper.START or ItemTouchHelper.END,
        policy: Policy = Policy.AllowAll,
        longPressDragEnabled: Boolean = true,
        itemViewSwipeEnabled: Boolean = true,
    ) : this(
        smartAdapter = smartAdapter as SmartAdapterHost,
        dragDirections = dragDirections,
        swipeDirections = swipeDirections,
        policy = policy,
        longPressDragEnabled = longPressDragEnabled,
        itemViewSwipeEnabled = itemViewSwipeEnabled,
    )

    fun setDrawing(drawing: Drawing?) = apply {
        this.drawing = drawing
    }

    override fun isLongPressDragEnabled(): Boolean = longPressDragEnabled

    override fun isItemViewSwipeEnabled(): Boolean = itemViewSwipeEnabled

    override fun getMovementFlags(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
    ): Int {
        val dataPosition = dataPosition(viewHolder) ?: return makeMovementFlags(0, 0)
        val item = smartAdapter.data.getOrNull(dataPosition) ?: return makeMovementFlags(0, 0)
        val dragFlags = if (
            mutations.canMoveData(item, dataPosition) && policy.canDrag(item, dataPosition)
        ) {
            dragDirections
        } else {
            0
        }
        val swipeFlags = if (
            mutations.canRemoveData(item, dataPosition) && policy.canSwipe(item, dataPosition)
        ) {
            swipeDirections
        } else {
            0
        }
        return makeMovementFlags(dragFlags, swipeFlags)
    }

    override fun onMove(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        target: RecyclerView.ViewHolder,
    ): Boolean {
        val fromPosition = dataPosition(viewHolder) ?: return false
        val toPosition = dataPosition(target) ?: return false
        val data = smartAdapter.data
        val item = data.getOrNull(fromPosition) ?: return false
        val targetItem = data.getOrNull(toPosition) ?: return false
        if (!policy.canDrag(item, fromPosition) || !policy.canDrag(targetItem, toPosition)) {
            return false
        }
        if (!mutations.moveData(fromPosition, toPosition)) return false
        policy.onMoved(item, fromPosition, toPosition)
        return true
    }

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
        val adapterPosition = viewHolder.bindingAdapterPosition
        val dataPosition = smartAdapter.dataPositionOf(adapterPosition)
        val item = dataPosition?.let(smartAdapter.data::getOrNull)
        if (dataPosition == null || item == null || !policy.canSwipe(item, dataPosition)) {
            if (adapterPosition != RecyclerView.NO_POSITION) {
                smartAdapter.adapter.notifyItemChanged(adapterPosition)
            }
            return
        }
        val removed = mutations.removeDataAt(dataPosition) ?: return
        policy.onSwiped(removed, dataPosition, direction)
    }

    override fun onChildDraw(
        canvas: Canvas,
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        dX: Float,
        dY: Float,
        actionState: Int,
        isCurrentlyActive: Boolean,
    ) {
        drawing?.onChildDraw(
            canvas,
            recyclerView,
            viewHolder,
            dX,
            dY,
            actionState,
            isCurrentlyActive,
        )
        super.onChildDraw(
            canvas,
            recyclerView,
            viewHolder,
            dX,
            dY,
            actionState,
            isCurrentlyActive,
        )
    }

    override fun onChildDrawOver(
        canvas: Canvas,
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        dX: Float,
        dY: Float,
        actionState: Int,
        isCurrentlyActive: Boolean,
    ) {
        super.onChildDrawOver(
            canvas,
            recyclerView,
            viewHolder,
            dX,
            dY,
            actionState,
            isCurrentlyActive,
        )
        drawing?.onChildDrawOver(
            canvas,
            recyclerView,
            viewHolder,
            dX,
            dY,
            actionState,
            isCurrentlyActive,
        )
    }

    override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
        super.clearView(recyclerView, viewHolder)
        drawing?.clearView(recyclerView, viewHolder)
    }

    override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
        super.onSelectedChanged(viewHolder, actionState)
        drawing?.onSelectedChanged(viewHolder, actionState)
    }

    private fun dataPosition(viewHolder: RecyclerView.ViewHolder): Int? {
        val adapterPosition = viewHolder.bindingAdapterPosition
        if (adapterPosition == RecyclerView.NO_POSITION) return null
        return smartAdapter.dataPositionOf(adapterPosition)
    }

    interface Policy {
        fun canDrag(item: Any, dataPosition: Int): Boolean = true

        fun canSwipe(item: Any, dataPosition: Int): Boolean = true

        fun onMoved(item: Any, fromPosition: Int, toPosition: Int) = Unit

        fun onSwiped(item: Any, dataPosition: Int, direction: Int) = Unit

        data object AllowAll : Policy
    }

    interface Drawing {
        fun onChildDraw(
            canvas: Canvas,
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            dX: Float,
            dY: Float,
            actionState: Int,
            isCurrentlyActive: Boolean,
        ) = Unit

        fun onChildDrawOver(
            canvas: Canvas,
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            dX: Float,
            dY: Float,
            actionState: Int,
            isCurrentlyActive: Boolean,
        ) = Unit

        fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) = Unit

        fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) = Unit
    }
}

fun RecyclerView.attachSmartItemTouchHelper(
    callback: SmartItemTouchCallback,
): ItemTouchHelper {
    return ItemTouchHelper(callback).also { it.attachToRecyclerView(this) }
}
