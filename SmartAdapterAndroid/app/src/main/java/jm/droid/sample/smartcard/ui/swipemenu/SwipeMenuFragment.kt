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

package jm.droid.sample.smartcard.ui.swipemenu

import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.interaction.SmartItemTouchCallback
import jm.droid.lib.smartadapter.interaction.SmartSwipeMenuCallback
import jm.droid.lib.smartadapter.interaction.attachSmartItemTouchHelper
import jm.droid.lib.smartadapter.interaction.attachSmartSwipeMenu
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.SwipeMenuItemCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.launch

class SwipeMenuFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private var currentBinding: FragmentDemoListBinding? = null
    private var touchHelper: ItemTouchHelper? = null
    private var menuCallback: SmartSwipeMenuCallback? = null
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .register(SwipeMenuItemCard())
            .stableIds()
            .build()
    }

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        currentBinding = binding
        binding.description.setText(R.string.demo_swipe_menu_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        binding.configureActions(
            "Draw & dismiss" to { showDrawingMode(binding) },
            "Fixed menu" to { showMenuMode(binding, SmartSwipeMenuCallback.FixedMenu) },
            "Sliding menu" to { showMenuMode(binding, SmartSwipeMenuCallback.SlidingMenu) },
            "Close menu" to { menuCallback?.closeOpenMenu() },
        )
        showDrawingMode(binding)
        load(binding)
    }

    override fun onDestroyView() {
        touchHelper?.attachToRecyclerView(null)
        menuCallback?.detach()
        touchHelper = null
        menuCallback = null
        currentBinding = null
        super.onDestroyView()
    }

    private fun showDrawingMode(binding: FragmentDemoListBinding) {
        detachTouchHelper()
        val callback = SmartItemTouchCallback(
            smartAdapter = adapter,
            dragDirections = 0,
            policy = object : SmartItemTouchCallback.Policy {
                override fun canDrag(item: Any, dataPosition: Int): Boolean = false

                override fun onSwiped(item: Any, dataPosition: Int, direction: Int) {
                    binding.status.text = getString(
                        R.string.demo_swipe_removed,
                        (item as SimpleItem).text,
                        adapter.data.size,
                    )
                }
            },
        ).setDrawing(
            SwipeBackgroundDrawing(
                ContextCompat.getColor(requireContext(), R.color.colorPrimary),
            ),
        )
        touchHelper = binding.list.attachSmartItemTouchHelper(callback)
        binding.status.setText(R.string.demo_swipe_drawing_status)
    }

    private fun showMenuMode(
        binding: FragmentDemoListBinding,
        menuMode: SmartSwipeMenuCallback.MenuMode,
    ) {
        detachTouchHelper()
        val callback = SmartSwipeMenuCallback(
            smartAdapter = adapter,
            menuMode = menuMode,
            contentViewProvider = { holder -> holder.itemView.findViewById(R.id.swipeContent) },
            menuContainerProvider = { holder -> holder.itemView as ViewGroup },
            menuProvider = object : SmartSwipeMenuCallback.MenuProvider {
                override fun create(
                    parent: ViewGroup,
                    dispatcher: SmartSwipeMenuCallback.MenuActionDispatcher,
                ) = LayoutInflater.from(parent.context).inflate(
                    R.layout.swipe_menu_layout,
                    parent,
                    false,
                ).apply {
                    findViewById<android.view.View>(R.id.more).setOnClickListener {
                        dispatcher.dispatch(R.id.more)
                    }
                    findViewById<android.view.View>(R.id.delete).setOnClickListener {
                        dispatcher.dispatch(R.id.delete)
                    }
                }

                override fun menuWidth(
                    menuView: android.view.View,
                    viewHolder: RecyclerView.ViewHolder,
                    direction: Int,
                ): Float = menuView.layoutParams.width.toFloat()
            },
            menuActionListener = { item, _, _, actionId ->
                when (actionId) {
                    R.id.more -> showMore(item as SimpleItem)
                    R.id.delete -> delete(item as SimpleItem)
                }
            },
            swipeDirections = ItemTouchHelper.START,
            policy = object : SmartSwipeMenuCallback.Policy {
                override fun onOpened(item: Any, dataPosition: Int, direction: Int) {
                    binding.status.text = getString(
                        R.string.demo_swipe_menu_opened,
                        (item as SimpleItem).text,
                    )
                }
            },
        )
        menuCallback = callback
        binding.list.attachSmartSwipeMenu(callback)
        binding.status.setText(
            if (menuMode === SmartSwipeMenuCallback.FixedMenu) {
                R.string.demo_swipe_fixed_menu_status
            } else {
                R.string.demo_swipe_sliding_menu_status
            },
        )
    }

    private fun detachTouchHelper() {
        touchHelper?.attachToRecyclerView(null)
        menuCallback?.detach()
        touchHelper = null
        menuCallback = null
    }

    private fun showMore(item: SimpleItem) {
        currentBinding?.status?.text = getString(R.string.demo_swipe_more, item.text)
    }

    private fun delete(item: SimpleItem) {
        adapter.removeData(item)
        currentBinding?.status?.text = getString(
            R.string.demo_swipe_removed,
            item.text,
            adapter.data.size,
        )
    }

    private fun load(binding: FragmentDemoListBinding) {
        menuCallback?.closeOpenMenu(animated = false)
        viewLifecycleScope.launch {
            runCatching {
                api.demoShowcases().parseDemoData().filterIsInstance<SimpleItem>()
            }.onSuccess(adapter::submitData)
                .onFailure { binding.status.text = it.message }
        }
    }
}

private class SwipeBackgroundDrawing(color: Int) : SmartItemTouchCallback.Drawing {
    private val backgroundPaint = Paint().apply { this.color = color }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = android.graphics.Color.WHITE
        textSize = 16f
        textAlign = Paint.Align.CENTER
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
        if (actionState != ItemTouchHelper.ACTION_STATE_SWIPE || dX == 0f) return
        val item = viewHolder.itemView
        val left = if (dX > 0) item.left.toFloat() else item.right + dX
        val right = if (dX > 0) item.left + dX else item.right.toFloat()
        canvas.drawRect(left, item.top.toFloat(), right, item.bottom.toFloat(), backgroundPaint)
        val baseline = item.top + item.height / 2f - (textPaint.descent() + textPaint.ascent()) / 2
        canvas.drawText("Remove", (left + right) / 2, baseline, textPaint)
    }
}
