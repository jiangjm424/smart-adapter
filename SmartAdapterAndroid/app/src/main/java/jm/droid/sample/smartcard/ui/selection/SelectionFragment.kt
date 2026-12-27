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

package jm.droid.sample.smartcard.ui.selection

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.selection.SmartSelectionController
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.SelectionItemCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.launch

class SelectionFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val adapter: ISmartAdapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .register(
                SelectionItemCard(
                    selected = { selection.isSelected(it) },
                    toggle = { selection.toggleSelection(it) },
                ),
            )
            .stableIds()
            .build()
    }
    private val selection: SmartSelectionController by lazy {
        SmartSelectionController(adapter, keyProvider = { (it as SimpleItem).id })
    }

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        binding.description.setText(R.string.demo_selection_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        selection.setListener { state -> updateStatus(binding, state) }
        binding.configureActions(
            "Selection mode" to { selection.enterSelectionMode() },
            "Select all" to { selection.selectAll() },
            "Invert" to { selection.invertSelection() },
            "Exit" to { selection.exitSelectionMode() },
        )
        load(binding)
    }

    private fun load(binding: FragmentDemoListBinding) {
        binding.status.setText(R.string.demo_requesting)
        viewLifecycleScope.launch {
            runCatching {
                api.demoShowcases().parseDemoData().filterIsInstance<SimpleItem>()
            }.onSuccess { items ->
                selection.exitSelectionMode()
                adapter.submitData(items) { updateStatus(binding, selection.state) }
            }.onFailure { binding.status.text = it.message }
        }
    }

    private fun updateStatus(
        binding: FragmentDemoListBinding,
        state: SmartSelectionController.State,
    ) {
        binding.status.text = getString(
            R.string.demo_selection_status,
            if (state.selectionMode) "ON" else "OFF",
            state.selectedCount,
            state.selectableCount,
        )
    }
}
