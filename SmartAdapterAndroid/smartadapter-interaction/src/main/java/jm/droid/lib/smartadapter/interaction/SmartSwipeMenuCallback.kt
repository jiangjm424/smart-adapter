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
import android.view.View
import android.view.ViewGroup
import androidx.annotation.IdRes
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.SmartAdapterHost
import kotlin.math.abs

class SmartSwipeMenuCallback(
    private val smartAdapter: SmartAdapterHost,
    private val menuMode: MenuMode,
    private val contentViewProvider: ContentViewProvider,
    private val menuContainerProvider: MenuContainerProvider,
    private val menuProvider: MenuProvider,
    private val menuActionListener: MenuActionListener,
    private val swipeDirections: Int = ItemTouchHelper.START or ItemTouchHelper.END,
    private val policy: Policy = Policy.AllowAll,
    private val openThreshold: Float = 0.5f,
    private val animationDuration: Long = 200L,
) : ItemTouchHelper.Callback(), RecyclerView.OnChildAttachStateChangeListener {
    constructor(
        smartAdapter: ISmartAdapter,
        menuMode: MenuMode,
        contentViewProvider: ContentViewProvider,
        menuContainerProvider: MenuContainerProvider,
        menuProvider: MenuProvider,
        menuActionListener: MenuActionListener,
        swipeDirections: Int = ItemTouchHelper.START or ItemTouchHelper.END,
        policy: Policy = Policy.AllowAll,
        openThreshold: Float = 0.5f,
        animationDuration: Long = 200L,
    ) : this(
        smartAdapter = smartAdapter as SmartAdapterHost,
        menuMode = menuMode,
        contentViewProvider = contentViewProvider,
        menuContainerProvider = menuContainerProvider,
        menuProvider = menuProvider,
        menuActionListener = menuActionListener,
        swipeDirections = swipeDirections,
        policy = policy,
        openThreshold = openThreshold,
        animationDuration = animationDuration,
    )

    private var recyclerView: RecyclerView? = null
    private var itemTouchHelper: ItemTouchHelper? = null
    private var openedHolder: RecyclerView.ViewHolder? = null
    private var openedDirection: Int = 0
    private var selectedHolder: RecyclerView.ViewHolder? = null
    private var gestureStartOffset: Float = 0f
    private var attachedMenuView: View? = null
    private var menuHolder: RecyclerView.ViewHolder? = null
    private var menuDirection: Int = 0
    private val actionDispatcher = MenuActionDispatcher { actionId, keepMenuOpen ->
        dispatchMenuAction(actionId, keepMenuOpen)
    }
    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            if (newState != RecyclerView.SCROLL_STATE_IDLE) closeOpenMenu()
        }
    }

    init {
        require(swipeDirections and (ItemTouchHelper.UP or ItemTouchHelper.DOWN) == 0) {
            "Swipe menus support horizontal directions only"
        }
        require(openThreshold in 0f..1f) { "openThreshold must be between 0 and 1" }
        require(animationDuration >= 0) { "animationDuration must not be negative" }
    }

    override fun getMovementFlags(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
    ): Int {
        val dataPosition = dataPosition(viewHolder) ?: return makeMovementFlags(0, 0)
        val item = smartAdapter.data.getOrNull(dataPosition) ?: return makeMovementFlags(0, 0)
        var directions = if (policy.canOpen(item, dataPosition)) swipeDirections else 0
        if (openedHolder === viewHolder) {
            directions = directions or oppositeDirection(openedDirection)
        }
        return makeMovementFlags(0, directions)
    }

    override fun onMove(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        target: RecyclerView.ViewHolder,
    ): Boolean = false

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
        resetHolder(viewHolder)
        if (selectedHolder === viewHolder) selectedHolder = null
        if (openedHolder === viewHolder) {
            dispatchClosed(viewHolder)
            openedHolder = null
            openedDirection = 0
        }
        val position = viewHolder.bindingAdapterPosition
        if (position != RecyclerView.NO_POSITION) {
            smartAdapter.adapter.notifyItemChanged(position)
        }
    }

    override fun getSwipeThreshold(viewHolder: RecyclerView.ViewHolder): Float = 2f

    override fun getSwipeEscapeVelocity(defaultValue: Float): Float = Float.MAX_VALUE

    override fun getSwipeVelocityThreshold(defaultValue: Float): Float = Float.MAX_VALUE

    override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
        super.onSelectedChanged(viewHolder, actionState)
        when {
            actionState == ItemTouchHelper.ACTION_STATE_SWIPE && viewHolder != null -> {
                startGesture(viewHolder)
            }

            actionState == ItemTouchHelper.ACTION_STATE_IDLE -> settleSelectedMenu()
        }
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
        if (
            actionState != ItemTouchHelper.ACTION_STATE_SWIPE ||
            !isCurrentlyActive ||
            selectedHolder !== viewHolder
        ) {
            return
        }
        val candidate = gestureStartOffset + dX
        val fallback = openedDirection.takeIf { it != 0 } ?: menuDirection
        val direction = direction(candidate, fallback)
        val width = menuWidth(viewHolder, direction)
        applyOffset(viewHolder, direction, constrainOffset(candidate, width), width)
    }

    override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
        super.clearView(recyclerView, viewHolder)
    }

    private fun startGesture(viewHolder: RecyclerView.ViewHolder) {
        if (openedHolder !== viewHolder) closeOpenMenu(animated = false)
        selectedHolder = viewHolder
        contentViewProvider.contentView(viewHolder).animate().cancel()
        attachMenu(viewHolder)
        attachedMenuView?.animate()?.cancel()
        gestureStartOffset = currentOffset(viewHolder)
    }

    private fun settleSelectedMenu() {
        val viewHolder = selectedHolder ?: return
        selectedHolder = null
        val currentOffset = currentOffset(viewHolder)
        val fallback = openedDirection.takeIf { it != 0 } ?: menuDirection
        val direction = direction(currentOffset, fallback)
        val width = menuWidth(viewHolder, direction)
        val shouldOpen = width > 0 && abs(currentOffset) >= width * openThreshold
        val wasOpened = openedHolder === viewHolder
        val previousDirection = openedDirection
        val target = if (shouldOpen) {
            if (direction == ItemTouchHelper.LEFT) -width else width
        } else {
            0f
        }
        animateOffset(viewHolder, direction, target, width) {
            if (!shouldOpen && openedHolder !== viewHolder && selectedHolder !== viewHolder) {
                detachMenu(viewHolder)
            }
        }
        if (shouldOpen) {
            openedHolder = viewHolder
            openedDirection = direction
            if (!wasOpened || previousDirection != direction) {
                if (wasOpened) dispatchClosed(viewHolder)
                dispatchOpened(viewHolder, direction)
            }
        } else if (wasOpened) {
            dispatchClosed(viewHolder)
            openedHolder = null
            openedDirection = 0
        }
    }

    fun closeOpenMenu(animated: Boolean = true): Boolean {
        val holder = openedHolder ?: return false
        val direction = openedDirection
        val width = menuWidth(holder, direction)
        if (animated) {
            animateOffset(holder, direction, 0f, width) {
                if (openedHolder !== holder && selectedHolder !== holder) detachMenu(holder)
            }
        } else {
            applyOffset(holder, direction, 0f, width)
            detachMenu(holder)
        }
        dispatchClosed(holder)
        openedHolder = null
        openedDirection = 0
        return true
    }

    fun detach() {
        closeOpenMenu(animated = false)
        selectedHolder?.let(::resetHolder)
        menuHolder?.let(::resetHolder)
        recyclerView?.removeOnScrollListener(scrollListener)
        recyclerView?.removeOnChildAttachStateChangeListener(this)
        itemTouchHelper?.attachToRecyclerView(null)
        itemTouchHelper = null
        recyclerView = null
        selectedHolder = null
    }

    override fun onChildViewAttachedToWindow(view: View) = Unit

    override fun onChildViewDetachedFromWindow(view: View) {
        val holder = when {
            openedHolder?.itemView === view -> openedHolder
            selectedHolder?.itemView === view -> selectedHolder
            menuHolder?.itemView === view -> menuHolder
            else -> null
        } ?: return
        resetHolder(holder)
        if (holder === openedHolder) dispatchClosed(holder)
        if (holder === openedHolder) {
            openedHolder = null
            openedDirection = 0
        }
        if (holder === selectedHolder) selectedHolder = null
    }

    internal fun attach(recyclerView: RecyclerView): ItemTouchHelper {
        if (this.recyclerView === recyclerView) return requireNotNull(itemTouchHelper)
        detach()
        this.recyclerView = recyclerView
        recyclerView.addOnScrollListener(scrollListener)
        recyclerView.addOnChildAttachStateChangeListener(this)
        return ItemTouchHelper(this).also {
            itemTouchHelper = it
            it.attachToRecyclerView(recyclerView)
        }
    }

    private fun attachMenu(viewHolder: RecyclerView.ViewHolder) {
        val container = menuContainerProvider.menuContainer(viewHolder)
        val content = contentViewProvider.contentView(viewHolder)
        require(content.parent === container) {
            "Swipe menu content and menu container must share the same direct parent"
        }
        if (menuHolder !== viewHolder) {
            menuHolder?.let(::detachMenu)
            val menuView = attachedMenuView
                ?: menuProvider.create(container, actionDispatcher).also {
                    attachedMenuView = it
                }
            require(menuView !== content) { "Swipe menu and content must be different views" }
            (menuView.parent as? ViewGroup)?.removeView(menuView)
            val contentIndex = container.indexOfChild(content)
            if (menuMode === FixedMenu) {
                container.addView(menuView, contentIndex)
            } else {
                container.addView(menuView)
            }
            menuView.visibility = if (menuMode === SlidingMenu) View.INVISIBLE else View.VISIBLE
            menuView.translationX = 0f
            menuHolder = viewHolder
            menuDirection = 0
        }
        val position = dataPosition(viewHolder)
        val item = position?.let(smartAdapter.data::getOrNull)
        if (item == null) {
            detachMenu(viewHolder)
            return
        }
        menuProvider.bind(requireNotNull(attachedMenuView), item, position)
    }

    private fun detachMenu(viewHolder: RecyclerView.ViewHolder) {
        if (menuHolder !== viewHolder) return
        attachedMenuView?.let { menuView ->
            menuView.animate().cancel()
            menuProvider.unbind(menuView)
            (menuView.parent as? ViewGroup)?.removeView(menuView)
            menuView.translationX = 0f
            menuView.visibility = View.VISIBLE
        }
        menuHolder = null
        menuDirection = 0
    }

    private fun menuWidth(viewHolder: RecyclerView.ViewHolder, direction: Int): Float {
        val menuView = attachedMenuView ?: return 0f
        return menuProvider.menuWidth(menuView, viewHolder, direction).coerceAtLeast(0f)
    }

    private fun currentOffset(viewHolder: RecyclerView.ViewHolder): Float {
        if (menuMode === FixedMenu) return contentViewProvider.contentView(viewHolder).translationX
        if (menuHolder !== viewHolder) return 0f
        val menuView = attachedMenuView ?: return 0f
        val direction = menuDirection.takeIf { it != 0 } ?: openedDirection
        if (direction == 0) return 0f
        val width = menuWidth(viewHolder, direction)
        return when (direction) {
            ItemTouchHelper.LEFT -> menuView.translationX - width
            ItemTouchHelper.RIGHT -> menuView.translationX + width
            else -> 0f
        }
    }

    private fun applyOffset(
        viewHolder: RecyclerView.ViewHolder,
        direction: Int,
        offset: Float,
        width: Float,
    ) {
        menuDirection = direction
        if (menuMode === FixedMenu) {
            contentViewProvider.contentView(viewHolder).translationX = offset
            return
        }
        contentViewProvider.contentView(viewHolder).translationX = 0f
        attachedMenuView?.apply {
            translationX = slidingMenuTranslation(direction, offset, width)
            visibility = View.VISIBLE
        }
    }

    private fun animateOffset(
        viewHolder: RecyclerView.ViewHolder,
        direction: Int,
        offset: Float,
        width: Float,
        endAction: () -> Unit,
    ) {
        menuDirection = direction
        val target = if (menuMode === FixedMenu) {
            contentViewProvider.contentView(viewHolder)
        } else {
            contentViewProvider.contentView(viewHolder).translationX = 0f
            requireNotNull(attachedMenuView).apply { visibility = View.VISIBLE }
        }
        val translation = if (menuMode === FixedMenu) {
            offset
        } else {
            slidingMenuTranslation(direction, offset, width)
        }
        target.animate().cancel()
        target.animate()
            .translationX(translation)
            .setDuration(animationDuration)
            .withEndAction(endAction)
            .start()
    }

    private fun resetHolder(viewHolder: RecyclerView.ViewHolder) {
        contentViewProvider.contentView(viewHolder).apply {
            animate().cancel()
            translationX = 0f
        }
        detachMenu(viewHolder)
    }

    private fun dispatchMenuAction(@IdRes actionId: Int, keepMenuOpen: Boolean) {
        val holder = openedHolder ?: return
        val direction = openedDirection
        val position = dataPosition(holder)
        val item = position?.let(smartAdapter.data::getOrNull)
        if (item == null) {
            closeOpenMenu(animated = false)
            return
        }
        if (!keepMenuOpen) closeOpenMenu(animated = false)
        menuActionListener.onMenuAction(item, position, direction, actionId)
    }

    private fun slidingMenuTranslation(direction: Int, offset: Float, width: Float): Float {
        return if (direction == ItemTouchHelper.LEFT) width + offset else -width + offset
    }

    private fun direction(offset: Float, fallback: Int): Int {
        return when {
            offset < 0 -> ItemTouchHelper.LEFT
            offset > 0 -> ItemTouchHelper.RIGHT
            fallback != 0 -> fallback
            else -> ItemTouchHelper.LEFT
        }
    }

    private fun constrainOffset(candidate: Float, width: Float): Float {
        return when {
            gestureStartOffset < 0f -> candidate.coerceIn(-width, 0f)
            gestureStartOffset > 0f -> candidate.coerceIn(0f, width)
            else -> candidate.coerceIn(-width, width)
        }
    }

    private fun oppositeDirection(direction: Int): Int {
        return when (direction) {
            ItemTouchHelper.LEFT -> ItemTouchHelper.RIGHT
            ItemTouchHelper.RIGHT -> ItemTouchHelper.LEFT
            else -> 0
        }
    }

    private fun dataPosition(viewHolder: RecyclerView.ViewHolder): Int? {
        val adapterPosition = viewHolder.bindingAdapterPosition
        if (adapterPosition == RecyclerView.NO_POSITION) return null
        return smartAdapter.dataPositionOf(adapterPosition)
    }

    private fun dispatchOpened(viewHolder: RecyclerView.ViewHolder, direction: Int) {
        val position = dataPosition(viewHolder) ?: return
        val item = smartAdapter.data.getOrNull(position) ?: return
        policy.onOpened(item, position, direction)
    }

    private fun dispatchClosed(viewHolder: RecyclerView.ViewHolder) {
        val position = dataPosition(viewHolder) ?: return
        val item = smartAdapter.data.getOrNull(position) ?: return
        policy.onClosed(item, position)
    }

    sealed interface MenuMode

    data object FixedMenu : MenuMode

    data object SlidingMenu : MenuMode

    fun interface ContentViewProvider {
        fun contentView(viewHolder: RecyclerView.ViewHolder): View
    }

    fun interface MenuContainerProvider {
        fun menuContainer(viewHolder: RecyclerView.ViewHolder): ViewGroup
    }

    interface MenuProvider {
        fun create(parent: ViewGroup, dispatcher: MenuActionDispatcher): View

        fun bind(menuView: View, item: Any, dataPosition: Int) = Unit

        fun menuWidth(
            menuView: View,
            viewHolder: RecyclerView.ViewHolder,
            direction: Int,
        ): Float

        fun unbind(menuView: View) = Unit
    }

    fun interface MenuActionDispatcher {
        fun dispatch(@IdRes actionId: Int, keepMenuOpen: Boolean)

        fun dispatch(@IdRes actionId: Int) = dispatch(actionId, false)
    }

    fun interface MenuActionListener {
        fun onMenuAction(
            item: Any,
            dataPosition: Int,
            direction: Int,
            @IdRes actionId: Int,
        )
    }

    interface Policy {
        fun canOpen(item: Any, dataPosition: Int): Boolean = true

        fun onOpened(item: Any, dataPosition: Int, direction: Int) = Unit

        fun onClosed(item: Any, dataPosition: Int) = Unit

        data object AllowAll : Policy
    }
}

fun RecyclerView.attachSmartSwipeMenu(callback: SmartSwipeMenuCallback): ItemTouchHelper {
    return callback.attach(this)
}
