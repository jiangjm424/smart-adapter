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

package jm.droid.sample.smartcard.ui.core

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.recyclerview.widget.LinearLayoutManager
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.paging.pagingEnable
import jm.droid.sample.smartcard.smartadapter.generated.registerAllGeneratedDelegates
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class SingleTypeFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .registerAllGeneratedDelegates()
            .stableIds()
            .build()
    }

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding = FragmentDemoListBinding.inflate(inflater, parent, false)

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        binding.description.setText(R.string.demo_single_type_description)
        binding.configureActions()
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        val items = (1..20).map { SimpleItem(it, "Single-style item #$it") }
        adapter.submitData(items)
        binding.status.text = getString(R.string.demo_single_type_status, items.size)
    }
}

class SingleTypePagingFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val pagingFlow by lazy {
        Pager(
            config = PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false),
            pagingSourceFactory = { SingleStylePagingSource() },
        ).flow
    }
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .pagingEnable()
            .registerAllGeneratedDelegates()
            .build()
    }

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding = FragmentDemoListBinding.inflate(inflater, parent, false)

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        binding.description.setText(R.string.demo_single_type_paging_description)
        binding.configureActions()
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) {
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { pagingFlow.collectLatest(adapter::submitData) }
                launch {
                    adapter.loadStateFlow.collectLatest { states ->
                        val state = when {
                            states.refresh is androidx.paging.LoadState.Loading -> "Loading"
                            states.refresh is androidx.paging.LoadState.Error -> "Load failed"
                            states.append is androidx.paging.LoadState.Loading -> "Loading more"
                            states.append.endOfPaginationReached -> "Complete"
                            else -> "Ready"
                        }
                        binding.status.text = getString(
                            R.string.demo_single_type_paging_status,
                            state,
                            adapter.data.size,
                        )
                    }
                }
            }
        }
    }

    private class SingleStylePagingSource : PagingSource<Int, SimpleItem>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, SimpleItem> {
            val start = params.key ?: 0
            val end = minOf(start + params.loadSize, ITEM_COUNT)
            val data = (start until end).map { index ->
                SimpleItem(index + 1, "Single-style item #${index + 1}")
            }
            return LoadResult.Page(
                data = data,
                prevKey = (start - params.loadSize).takeIf { it >= 0 },
                nextKey = end.takeIf { it < ITEM_COUNT },
            )
        }

        override fun getRefreshKey(state: PagingState<Int, SimpleItem>): Int? {
            return state.anchorPosition?.let { anchor ->
                state.closestPageToPosition(anchor)?.let { page ->
                    page.prevKey?.plus(PAGE_SIZE) ?: page.nextKey?.minus(PAGE_SIZE)
                }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 10
        const val ITEM_COUNT = 60
    }
}
