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

package jm.droid.sample.smartcard.ui.batchmanagement

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import jm.droid.lib.model.ManagedItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.interaction.SmartItemTouchCallback
import jm.droid.lib.smartadapter.interaction.SmartSwipeMenuCallback
import jm.droid.lib.smartadapter.interaction.attachSmartItemTouchHelper
import jm.droid.lib.smartadapter.interaction.attachSmartSwipeMenu
import jm.droid.lib.smartadapter.paging.ISmartPagingAdapter
import jm.droid.lib.smartadapter.paging.SmartPagingMutationHandler
import jm.droid.lib.smartadapter.paging.pagingEnable
import jm.droid.lib.smartadapter.selection.SmartSelectionController
import jm.droid.lib.smartadapter.tree.SmartExpansionController
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.BatchManagementCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class BatchManagementFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val store = MutablePagingStore()
    private val pagingFlow by lazy {
        Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                initialLoadSize = PAGE_SIZE,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = store::newPagingSource,
        ).flow
    }
    private val adapter: ISmartPagingAdapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .pagingEnable()
            .mutationHandler(
                object : SmartPagingMutationHandler {
                    override fun canMove(item: Any, dataPosition: Int): Boolean {
                        return item is ManagedItem
                    }

                    override fun canRemove(item: Any, dataPosition: Int): Boolean {
                        return item is ManagedItem
                    }

                    override fun move(
                        item: Any,
                        target: Any,
                        fromPosition: Int,
                        toPosition: Int,
                    ): Boolean {
                        return store.move(item as ManagedItem, target as ManagedItem)
                    }

                    override fun remove(item: Any, dataPosition: Int): Boolean {
                        return store.remove(item as ManagedItem)
                    }
                },
            )
            .register(
                BatchManagementCard(
                    selected = { selection.isSelected(it) },
                    toggle = { selection.toggleSelection(it) },
                    expanded = { expansion.isExpanded(it) },
                    toggleExpansion = ::toggleExpansion,
                ),
            )
            .build()
    }
    private val selection: SmartSelectionController by lazy {
        SmartSelectionController(
            smartAdapter = adapter,
            keyProvider = { (it as ManagedItem).id },
            selectable = { it is ManagedItem },
        )
    }
    private val expansion: SmartExpansionController by lazy {
        SmartExpansionController(
            smartAdapter = adapter,
            keyProvider = { (it as ManagedItem).id },
            expandable = { it is ManagedItem },
        )
    }
    private var currentBinding: FragmentDemoListBinding? = null
    private var loadJob: Job? = null
    private var dragHelper: ItemTouchHelper? = null
    private var swipeMenu: SmartSwipeMenuCallback? = null
    private var menuMode = true

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) {
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                pagingFlow.collectLatest(adapter::submitData)
            }
        }
    }

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        currentBinding = binding
        binding.description.setText(R.string.demo_batch_management_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        selection.setListener { updateStatus(binding) }
        binding.configureActions(
            "Select all" to { selection.selectAll() },
            "Invert" to { selection.invertSelection() },
            "Exit" to { selection.exitSelectionMode() },
            "Sort mode" to { toggleGestureMode(binding) },
        )
        attachMenuMode(binding)
        load(binding)
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        dragHelper?.attachToRecyclerView(null)
        dragHelper = null
        swipeMenu?.detach()
        swipeMenu = null
        selection.setListener(null)
        currentBinding = null
        super.onDestroyView()
    }

    private fun load(binding: FragmentDemoListBinding) {
        loadJob?.cancel()
        selection.exitSelectionMode()
        binding.status.setText(R.string.demo_requesting)
        loadJob = viewLifecycleScope.launch {
            runCatching {
                api.demoBatchManagement().parseDemoData().filterIsInstance<ManagedItem>()
            }.onSuccess { items ->
                store.replace(items)
                updateStatus(binding)
            }.onFailure { error ->
                val message = error.message ?: getString(R.string.demo_load_failed)
                binding.status.text = message
            }
        }
    }

    private fun toggleGestureMode(binding: FragmentDemoListBinding) {
        if (menuMode) attachSortMode(binding) else attachMenuMode(binding)
    }

    private fun attachMenuMode(binding: FragmentDemoListBinding) {
        dragHelper?.attachToRecyclerView(null)
        dragHelper = null
        swipeMenu?.detach()
        swipeMenu = SmartSwipeMenuCallback(
            smartAdapter = adapter,
            menuMode = SmartSwipeMenuCallback.FixedMenu,
            contentViewProvider = { holder -> holder.itemView.findViewById(R.id.swipe_content) },
            menuContainerProvider = { holder -> holder.itemView as ViewGroup },
            menuProvider = object : SmartSwipeMenuCallback.MenuProvider {
                override fun create(
                    parent: ViewGroup,
                    dispatcher: SmartSwipeMenuCallback.MenuActionDispatcher,
                ): View {
                    return LayoutInflater.from(parent.context).inflate(
                        R.layout.batch_management_swipe_menu_layout,
                        parent,
                        false,
                    ).apply {
                        setOnClickListener { dispatcher.dispatch(R.id.delete) }
                    }
                }

                override fun menuWidth(
                    menuView: View,
                    viewHolder: RecyclerView.ViewHolder,
                    direction: Int,
                ): Float = menuView.layoutParams.width.toFloat()
            },
            menuActionListener = { item, _, _, actionId ->
                if (actionId == R.id.delete) deleteItem(item as ManagedItem)
            },
            swipeDirections = ItemTouchHelper.START,
            policy = object : SmartSwipeMenuCallback.Policy {
                override fun canOpen(item: Any, dataPosition: Int): Boolean {
                    return item is ManagedItem
                }
            },
        ).also(binding.list::attachSmartSwipeMenu)
        menuMode = true
        binding.quaternaryAction.setText(R.string.demo_sort_mode)
        updateStatus(binding)
    }

    private fun attachSortMode(binding: FragmentDemoListBinding) {
        swipeMenu?.detach()
        swipeMenu = null
        dragHelper?.attachToRecyclerView(null)
        dragHelper = binding.list.attachSmartItemTouchHelper(
            SmartItemTouchCallback(
                smartAdapter = adapter,
                swipeDirections = 0,
                itemViewSwipeEnabled = false,
                policy = object : SmartItemTouchCallback.Policy {
                    override fun canDrag(item: Any, dataPosition: Int): Boolean {
                        return item is ManagedItem
                    }

                    override fun onMoved(item: Any, fromPosition: Int, toPosition: Int) {
                        updateStatus(binding)
                    }
                },
            ),
        )
        menuMode = false
        binding.quaternaryAction.setText(R.string.demo_menu_mode)
        updateStatus(binding)
    }

    private fun deleteItem(item: ManagedItem) {
        val binding = currentBinding ?: return
        selection.setSelected(item, false)
        val position = adapter.data.indexOfFirst { (it as? ManagedItem)?.id == item.id }
        if (position >= 0) adapter.removeDataAt(position)
        updateStatus(binding)
    }

    private fun toggleExpansion(item: ManagedItem) {
        if (expansion.toggle(item)) currentBinding?.let(::updateStatus)
    }

    private fun updateStatus(binding: FragmentDemoListBinding) {
        binding.status.text = getString(
            R.string.demo_batch_management_status,
            if (menuMode) "MENU" else "SORT",
            selection.selectedCount,
            selection.selectableCount,
            adapter.data.count(expansion::isExpanded),
        )
    }

    private class MutablePagingStore {
        private val items = mutableListOf<ManagedItem>()
        private var source: PagingSource<Int, Any>? = null

        @Synchronized
        fun newPagingSource(): PagingSource<Int, Any> {
            return StorePagingSource(this).also { source = it }
        }

        @Synchronized
        fun replace(data: List<ManagedItem>) {
            items.clear()
            items.addAll(data)
            invalidate()
        }

        @Synchronized
        fun move(item: ManagedItem, target: ManagedItem): Boolean {
            val fromPosition = items.indexOfFirst { it.id == item.id }
            val toPosition = items.indexOfFirst { it.id == target.id }
            if (fromPosition == -1 || toPosition == -1) return false
            items.add(toPosition, items.removeAt(fromPosition))
            invalidate()
            return true
        }

        @Synchronized
        fun remove(item: ManagedItem): Boolean {
            val removed = items.removeAll { it.id == item.id }
            if (removed) invalidate()
            return removed
        }

        @Synchronized
        fun page(start: Int, loadSize: Int): List<ManagedItem> {
            if (start !in 0..items.size) return emptyList()
            return items.subList(start, (start + loadSize).coerceAtMost(items.size)).toList()
        }

        @Synchronized
        fun size(): Int = items.size

        private fun invalidate() {
            source?.invalidate()
            source = null
        }
    }

    private class StorePagingSource(
        private val store: MutablePagingStore,
    ) : PagingSource<Int, Any>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Any> {
            val start = params.key ?: 0
            val data = store.page(start, params.loadSize)
            return LoadResult.Page(
                data = data,
                prevKey = (start - PAGE_SIZE).takeIf { it >= 0 },
                nextKey = (start + data.size).takeIf { it < store.size() },
            )
        }

        override fun getRefreshKey(state: PagingState<Int, Any>): Int? {
            val anchor = state.anchorPosition ?: return null
            val page = state.closestPageToPosition(anchor) ?: return null
            return page.prevKey?.plus(PAGE_SIZE) ?: page.nextKey?.minus(PAGE_SIZE)
        }
    }

    private companion object {
        const val PAGE_SIZE = 10
    }
}
