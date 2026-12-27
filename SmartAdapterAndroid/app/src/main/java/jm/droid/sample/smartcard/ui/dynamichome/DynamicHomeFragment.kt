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

package jm.droid.sample.smartcard.ui.dynamichome

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.DemoCardEvent
import jm.droid.sample.smartcard.cards.DemoError
import jm.droid.sample.smartcard.cards.DemoLoading
import jm.droid.sample.smartcard.cards.DynamicHomeArticleCard
import jm.droid.sample.smartcard.cards.DynamicHomeHeroCard
import jm.droid.sample.smartcard.cards.DynamicHomeNoticeCard
import jm.droid.sample.smartcard.cards.EmptyStateCard
import jm.droid.sample.smartcard.cards.ErrorStateCard
import jm.droid.sample.smartcard.cards.LoadingStateCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.TemplateResponse
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class DynamicHomeFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .register(DynamicHomeHeroCard())
            .register(DynamicHomeNoticeCard())
            .register(DynamicHomeArticleCard())
            .register(LoadingStateCard())
            .register(ErrorStateCard())
            .emptyDelegate(EmptyStateCard())
            .addCardEventListener { event, _, _ ->
                if (event == DemoCardEvent.Retry) currentBinding?.let(::loadInitial)
            }
            .stableIds()
            .build()
    }
    private var currentBinding: FragmentDemoListBinding? = null
    private var loadJob: Job? = null

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        currentBinding = binding
        binding.description.setText(R.string.demo_dynamic_home_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        binding.configureActions(
            "Reload" to { loadInitial(binding) },
            "Update" to { load(binding, api::demoDynamicHomeUpdated) },
            "Empty" to { load(binding, api::demoDynamicHomeEmpty) },
            "Invalid" to { load(binding, api::invalidTemplates) },
        )
        loadInitial(binding)
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        currentBinding = null
        super.onDestroyView()
    }

    private fun loadInitial(binding: FragmentDemoListBinding) {
        load(binding, api::demoDynamicHome)
    }

    private fun load(
        binding: FragmentDemoListBinding,
        request: suspend () -> TemplateResponse,
    ) {
        loadJob?.cancel()
        adapter.submitData(listOf(DemoLoading))
        binding.status.setText(R.string.demo_requesting)
        loadJob = viewLifecycleScope.launch {
            runCatching { request().parseDemoData() }
                .onSuccess { models ->
                    adapter.submitData(models) {
                        binding.status.text = getString(
                            R.string.demo_dynamic_home_status,
                            models.size,
                        )
                    }
                }
                .onFailure { error ->
                    val message = error.message ?: getString(R.string.demo_load_failed)
                    adapter.submitData(listOf(DemoError(message)))
                    binding.status.text = message
                }
        }
    }
}
