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

package jm.droid.sample.smartcard.ui.states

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
import jm.droid.sample.smartcard.cards.DemoCardEvent
import jm.droid.sample.smartcard.cards.DemoError
import jm.droid.sample.smartcard.cards.DemoFooter
import jm.droid.sample.smartcard.cards.DemoFooterCard
import jm.droid.sample.smartcard.cards.DemoHeader
import jm.droid.sample.smartcard.cards.DemoHeaderCard
import jm.droid.sample.smartcard.cards.DemoLoading
import jm.droid.sample.smartcard.cards.EmptyStateCard
import jm.droid.sample.smartcard.cards.ErrorStateCard
import jm.droid.sample.smartcard.cards.LoadingStateCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.launch

class StatesFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private var content: List<SimpleItem> = emptyList()
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .registerAllGeneratedDelegates()
            .register(DemoHeaderCard())
            .register(DemoFooterCard())
            .register(LoadingStateCard())
            .register(ErrorStateCard())
            .emptyDelegate(EmptyStateCard())
            .addCardEventListener { event, _, _ ->
                if (event == DemoCardEvent.Retry) currentBinding?.let(::loadContent)
            }
            .build()
    }
    private var currentBinding: FragmentDemoListBinding? = null

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        currentBinding = binding
        binding.description.setText(R.string.demo_states_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        binding.configureActions(
            "Loading" to { submitLoading(binding) },
            "Empty" to { submitEmpty(binding) },
            "Content" to { submitContent(binding) },
        )
        loadContent(binding, useFailureScenario = true)
    }

    override fun onDestroyView() {
        currentBinding = null
        super.onDestroyView()
    }

    private fun submitLoading(binding: FragmentDemoListBinding) {
        adapter.submitData(listOf(DemoLoading))
        binding.status.setText(R.string.demo_state_loading_status)
    }

    private fun submitEmpty(binding: FragmentDemoListBinding) {
        adapter.submitData(emptyList())
        binding.status.setText(R.string.demo_state_empty_status)
    }

    private fun submitError(binding: FragmentDemoListBinding, message: String) {
        adapter.submitData(listOf(DemoError(message)))
        binding.status.setText(R.string.demo_state_error_status)
    }

    private fun submitContent(binding: FragmentDemoListBinding? = currentBinding) {
        adapter.submitData(content)
        binding?.status?.text = getString(R.string.demo_state_content_status, content.size)
    }

    private fun loadContent(
        binding: FragmentDemoListBinding,
        useFailureScenario: Boolean = false,
    ) {
        submitLoading(binding)
        viewLifecycleScope.launch {
            runCatching {
                if (useFailureScenario) api.demoStatesFailure() else api.demoStates()
            }.mapCatching { it.parseDemoData() }
                .onSuccess { models ->
                    content = models.filterIsInstance<SimpleItem>()
                    adapter.setHeaders(models.filterIsInstance<DemoHeader>())
                    adapter.setFooters(models.filterIsInstance<DemoFooter>())
                    submitContent(binding)
                }
                .onFailure { error ->
                    submitError(binding, error.message ?: getString(R.string.demo_load_failed))
                }
        }
    }
}
