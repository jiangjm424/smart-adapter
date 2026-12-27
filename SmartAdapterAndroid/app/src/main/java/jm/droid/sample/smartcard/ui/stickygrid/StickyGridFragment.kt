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

package jm.droid.sample.smartcard.ui.stickygrid

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import jm.droid.lib.model.GridPageFooter
import jm.droid.lib.model.GridPageHeader
import jm.droid.lib.model.GridProduct
import jm.droid.lib.model.GridSection
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.decoration.addSmartItemDecoration
import jm.droid.lib.smartadapter.stick.StickGridLayoutManager
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.StickyGridFooterCard
import jm.droid.sample.smartcard.cards.StickyGridHeaderCard
import jm.droid.sample.smartcard.cards.StickyGridProductCard
import jm.droid.sample.smartcard.cards.StickyGridSectionCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class StickyGridFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .register(StickyGridHeaderCard())
            .stickyDelegate(StickyGridSectionCard())
            .register(StickyGridProductCard())
            .register(StickyGridFooterCard())
            .stableIds()
            .build()
    }
    private var loadJob: Job? = null

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        binding.description.setText(R.string.demo_sticky_grid_description)
        binding.list.layoutManager = StickGridLayoutManager(requireContext(), 2)
        binding.list.adapter = adapter.adapter
        val spacing = (10 * resources.displayMetrics.density).toInt()
        binding.list.addSmartItemDecoration(
            horizontalSpacing = spacing,
            verticalSpacing = spacing,
            verticalDivider = ContextCompat.getDrawable(
                requireContext(),
                R.drawable.divider_vertical,
            ),
            horizontalDivider = ContextCompat.getDrawable(
                requireContext(),
                R.drawable.divider_horizontal,
            ),
            includeEdge = true,
        )
        binding.configureActions("Reload" to { load(binding) })
        load(binding)
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        super.onDestroyView()
    }

    private fun load(binding: FragmentDemoListBinding) {
        loadJob?.cancel()
        binding.status.setText(R.string.demo_requesting)
        loadJob = viewLifecycleScope.launch {
            runCatching { api.demoStickyGrid().parseDemoData() }
                .onSuccess { models ->
                    adapter.setHeaders(models.filterIsInstance<GridPageHeader>())
                    adapter.setFooters(models.filterIsInstance<GridPageFooter>())
                    val body = models.filter { it is GridSection || it is GridProduct }
                    adapter.submitData(body) {
                        binding.status.text = getString(
                            R.string.demo_sticky_grid_status,
                            body.count { it is GridSection },
                            body.count { it is GridProduct },
                        )
                    }
                }
                .onFailure { binding.status.text = it.message }
        }
    }
}
