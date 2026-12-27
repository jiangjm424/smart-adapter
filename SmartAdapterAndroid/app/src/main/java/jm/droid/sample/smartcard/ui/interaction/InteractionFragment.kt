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

package jm.droid.sample.smartcard.ui.interaction

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.sample.smartcard.smartadapter.generated.registerAllGeneratedDelegates
import jm.droid.lib.smartadapter.interaction.SmartItemTouchCallback
import jm.droid.lib.smartadapter.interaction.attachSmartItemTouchHelper
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.DemoFooter
import jm.droid.sample.smartcard.cards.DemoFooterCard
import jm.droid.sample.smartcard.cards.DemoHeader
import jm.droid.sample.smartcard.cards.DemoHeaderCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.launch

class InteractionFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .registerAllGeneratedDelegates()
            .register(DemoHeaderCard())
            .register(DemoFooterCard())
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
        binding.description.setText(R.string.demo_interaction_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        binding.configureActions("Reset" to { loadInitialData(binding) })
        binding.list.attachSmartItemTouchHelper(
            SmartItemTouchCallback(
                smartAdapter = adapter,
                policy = object : SmartItemTouchCallback.Policy {
                    override fun canDrag(item: Any, dataPosition: Int): Boolean {
                        return (item as? SimpleItem)?.id?.rem(4) != 0
                    }

                    override fun canSwipe(item: Any, dataPosition: Int): Boolean {
                        return canDrag(item, dataPosition)
                    }

                    override fun onMoved(item: Any, fromPosition: Int, toPosition: Int) {
                        binding.status.text = getString(
                            R.string.demo_interaction_moved,
                            label(item),
                            fromPosition,
                            toPosition,
                        )
                    }

                    override fun onSwiped(item: Any, dataPosition: Int, direction: Int) {
                        binding.status.text = getString(
                            R.string.demo_interaction_removed,
                            label(item),
                            adapter.data.size,
                        )
                    }
                },
            ),
        )
        loadInitialData(binding)
    }

    private fun loadInitialData(binding: FragmentDemoListBinding) {
        viewLifecycleScope.launch {
            runCatching { api.demoInteraction().parseDemoData() }
                .onSuccess { models ->
                    adapter.setHeaders(models.filterIsInstance<DemoHeader>())
                    adapter.setFooters(models.filterIsInstance<DemoFooter>())
                    adapter.submitData(models.filterIsInstance<SimpleItem>())
                    binding.status.setText(R.string.demo_interaction_initial_status)
                }
                .onFailure { binding.status.text = it.message }
        }
    }

    private fun label(item: Any): String {
        return (item as? SimpleItem)?.let { "item #${it.id}" } ?: "item"
    }
}
