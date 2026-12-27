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

package jm.droid.sample.smartcard.ui.slideshow

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.sample.smartcard.smartadapter.generated.registerAllGeneratedDelegates
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.DemoCardEvent
import jm.droid.sample.smartcard.cards.DemoError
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

class SlideshowFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .registerAllGeneratedDelegates()
            .register(LoadingStateCard())
            .register(ErrorStateCard())
            .emptyDelegate(EmptyStateCard())
            .addCardEventListener { event, _, _ ->
                if (event == DemoCardEvent.Retry) currentBinding?.let { load(it, false) }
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
        binding.description.setText(R.string.demo_templates_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        binding.configureActions(
            "Load templates" to { load(binding, false) },
            "Load unknown type" to { load(binding, true) },
        )
        load(binding, false)
    }

    override fun onDestroyView() {
        currentBinding = null
        super.onDestroyView()
    }

    private fun load(binding: FragmentDemoListBinding, invalid: Boolean) {
        adapter.submitData(listOf(DemoLoading))
        binding.status.setText(R.string.demo_templates_requesting)
        viewLifecycleScope.launch {
            runCatching {
                val response = if (invalid) api.invalidTemplates() else api.templates()
                response.parseDemoData()
            }.onSuccess { models ->
                adapter.submitData(models)
                binding.status.text = getString(R.string.demo_templates_success, models.size)
            }.onFailure { error ->
                val message = error.message ?: getString(R.string.demo_load_failed)
                adapter.submitData(listOf(DemoError(message)))
                binding.status.text = message
            }
        }
    }
}
