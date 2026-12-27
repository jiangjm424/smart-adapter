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

package jm.droid.sample.smartcard.ui.paging

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.paging.pagingEnable
import jm.droid.lib.smartadapter.stick.StickLinearLayoutManager
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.DemoFooter
import jm.droid.sample.smartcard.cards.DemoFooterCard
import jm.droid.sample.smartcard.cards.DemoHeader
import jm.droid.sample.smartcard.cards.DemoHeaderCard
import jm.droid.sample.smartcard.cards.DemoSection
import jm.droid.sample.smartcard.cards.DemoSectionCard
import jm.droid.sample.smartcard.cards.LoadingPlaceholderCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.PagingRequest
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.smartadapter.generated.registerAllGeneratedDelegates
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class PagingFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val pagingFlow by lazy {
        Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                initialLoadSize = PAGE_SIZE,
                enablePlaceholders = true,
            ),
            pagingSourceFactory = { DemoPagingSource(api) },
        ).flow
    }
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .pagingEnable()
            .placeholder(LoadingPlaceholderCard())
            .registerAllGeneratedDelegates()
            .register(DemoHeaderCard())
            .register(DemoFooterCard())
            .stickyDelegate(DemoSectionCard())
            .build()
    }

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        binding.description.setText(R.string.demo_paging_description)
        binding.list.layoutManager = StickLinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        adapter.setHeaders(listOf(DemoHeader("Paging header")))
        adapter.setFooters(listOf(DemoFooter("Paging footer")))
        binding.configureActions(
            "Refresh" to adapter::refresh,
            "Retry" to adapter::retry,
        )
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) {
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var latestStates: CombinedLoadStates? = null
                launch {
                    pagingFlow.collectLatest { adapter.submitData(it) }
                }
                launch {
                    adapter.loadStateFlow.collectLatest { states ->
                        latestStates = states
                        updateStatus(binding, states)
                    }
                }
                launch {
                    adapter.onPagesUpdatedFlow.collectLatest {
                        latestStates?.let { states -> updateStatus(binding, states) }
                    }
                }
            }
        }
    }

    private fun updateStatus(
        binding: FragmentDemoListBinding,
        states: CombinedLoadStates,
    ) {
        val state = when {
            states.refresh is LoadState.Loading -> "Refreshing"
            states.refresh is LoadState.Error -> "Refresh failed"
            states.append is LoadState.Loading -> "Loading next page"
            states.append is LoadState.Error -> "Append failed; tap Retry"
            states.append.endOfPaginationReached -> "All items loaded"
            else -> "Ready"
        }
        binding.status.text = getString(
            R.string.demo_paging_status,
            state,
            adapter.data.count { it is SimpleItem },
            adapter.data.count { it is DemoSection },
        )
    }

    private class DemoPagingSource(
        private val api: IServerApi,
    ) : PagingSource<Int, Any>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Any> {
            val start = params.key ?: 0
            return try {
                val data = api.demoPaging(PagingRequest(start, params.loadSize)).parseDemoData()
                LoadResult.Page(
                    data = data,
                    prevKey = (start - PAGE_SIZE).takeIf { it >= 0 },
                    nextKey = (start + data.size).takeIf { data.size == params.loadSize },
                    itemsBefore = start,
                    itemsAfter = (TOTAL_ITEM_COUNT - start - data.size).coerceAtLeast(0),
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                LoadResult.Error(error)
            }
        }

        override fun getRefreshKey(state: PagingState<Int, Any>): Int? {
            val anchor = state.anchorPosition ?: return null
            val page = state.closestPageToPosition(anchor) ?: return null
            return page.prevKey?.plus(PAGE_SIZE) ?: page.nextKey?.minus(PAGE_SIZE)
        }
    }

    private companion object {
        const val PAGE_SIZE = 12
        const val TOTAL_ITEM_COUNT = 55
    }
}
