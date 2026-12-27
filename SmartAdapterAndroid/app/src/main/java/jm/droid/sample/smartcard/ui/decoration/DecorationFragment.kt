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

package jm.droid.sample.smartcard.ui.decoration

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.decoration.addSmartItemDecoration
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.DecorationItemCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.launch

class DecorationFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .register(DecorationItemCard())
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
        binding.description.setText(R.string.demo_decoration_description)
        binding.list.adapter = adapter.adapter
        val spacing = (12 * resources.displayMetrics.density).toInt()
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
        binding.configureActions(
            "Linear" to { showLinear(binding) },
            "Grid" to { showGrid(binding) },
            "Staggered" to { showStaggered(binding) },
            "Reload" to { load(binding) },
        )
        showLinear(binding)
        load(binding)
    }

    private fun showLinear(binding: FragmentDemoListBinding) {
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        updateStatus(binding, "Linear")
    }

    private fun showGrid(binding: FragmentDemoListBinding) {
        binding.list.layoutManager = GridLayoutManager(requireContext(), 2)
        updateStatus(binding, "Grid")
    }

    private fun showStaggered(binding: FragmentDemoListBinding) {
        binding.list.layoutManager = StaggeredGridLayoutManager(
            2,
            StaggeredGridLayoutManager.VERTICAL,
        )
        updateStatus(binding, "Staggered")
    }

    private fun load(binding: FragmentDemoListBinding) {
        viewLifecycleScope.launch {
            runCatching {
                api.demoShowcases().parseDemoData().filterIsInstance<SimpleItem>()
            }.onSuccess { items ->
                adapter.submitData(items) {
                    val layout = when (binding.list.layoutManager) {
                        is StaggeredGridLayoutManager -> "Staggered"
                        is GridLayoutManager -> "Grid"
                        else -> "Linear"
                    }
                    updateStatus(binding, layout)
                }
            }.onFailure { binding.status.text = it.message }
        }
    }

    private fun updateStatus(binding: FragmentDemoListBinding, layout: String) {
        binding.status.text = getString(
            R.string.demo_decoration_status,
            layout,
            adapter.data.size,
        )
    }
}
