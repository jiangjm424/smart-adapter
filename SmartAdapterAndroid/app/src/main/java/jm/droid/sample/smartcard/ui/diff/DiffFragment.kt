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

package jm.droid.sample.smartcard.ui.diff

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.sample.smartcard.smartadapter.generated.registerAllGeneratedDelegates
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.launch

class DiffFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private var nextId = 1
    private var updateCount = 0
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .registerAllGeneratedDelegates()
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
        binding.description.setText(R.string.demo_diff_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        binding.configureActions(
            "Update first" to { updateFirst(binding) },
            "Append" to { append(binding) },
            "Remove last" to { removeLast(binding) },
            "Shuffle" to { shuffle(binding) },
        )
        viewLifecycleScope.launch {
            runCatching { api.demoDiff().parseDemoData().filterIsInstance<SimpleItem>() }
                .onSuccess { items ->
                    nextId = (items.maxOfOrNull(SimpleItem::id) ?: 0) + 1
                    adapter.submitData(items) {
                        updateStatus(binding, "Server snapshot committed")
                    }
                }
                .onFailure { binding.status.text = it.message }
        }
    }

    private fun updateFirst(binding: FragmentDemoListBinding) {
        val first = adapter.data.firstOrNull() as? SimpleItem ?: return
        updateCount += 1
        adapter.updateDataAt(0, first.copy(text = "Payload update #$updateCount"))
        updateStatus(binding, "Updated id=${first.id}; only text changed")
    }

    private fun append(binding: FragmentDemoListBinding) {
        val item = SimpleItem(nextId, "Appended item #$nextId")
        nextId += 1
        adapter.appendData(item)
        updateStatus(binding, "Appended id=${item.id}")
    }

    private fun removeLast(binding: FragmentDemoListBinding) {
        val position = adapter.data.lastIndex
        val removed = adapter.removeDataAt(position) as? SimpleItem ?: return
        updateStatus(binding, "Removed id=${removed.id}")
    }

    private fun shuffle(binding: FragmentDemoListBinding) {
        adapter.submitData(adapter.data.shuffled()) {
            updateStatus(binding, "Shuffled immutable snapshot committed")
        }
    }

    private fun updateStatus(binding: FragmentDemoListBinding, action: String) {
        binding.status.text = getString(R.string.demo_diff_status, action, adapter.data.size)
    }
}
