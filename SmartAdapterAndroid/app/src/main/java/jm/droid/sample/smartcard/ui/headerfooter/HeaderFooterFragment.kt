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

package jm.droid.sample.smartcard.ui.headerfooter

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.sample.smartcard.smartadapter.generated.registerAllGeneratedDelegates
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.DemoFooter
import jm.droid.sample.smartcard.cards.DemoFooterCard
import jm.droid.sample.smartcard.cards.DemoHeader
import jm.droid.sample.smartcard.cards.DemoHeaderCard
import jm.droid.sample.smartcard.cards.DemoSectionCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.launch

class HeaderFooterFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private var nextHeaderId = 1
    private var nextFooterId = 1
    private var headerCount = 0
    private var footerCount = 0
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .registerAllGeneratedDelegates()
            .register(DemoHeaderCard())
            .register(DemoFooterCard())
            .register(DemoSectionCard())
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
        binding.description.setText(R.string.demo_header_footer_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        binding.configureActions(
            "Add header" to { addHeader(binding) },
            "Remove header" to { removeHeader(binding) },
            "Add footer" to { addFooter(binding) },
            "Remove footer" to { removeFooter(binding) },
        )
        viewLifecycleScope.launch {
            runCatching { api.demoHeaderFooter().parseDemoData() }
                .onSuccess { models ->
                    val headers = models.filterIsInstance<DemoHeader>()
                    val footers = models.filterIsInstance<DemoFooter>()
                    nextHeaderId = (headers.maxOfOrNull { it.id } ?: 0) + 1
                    nextFooterId = (footers.maxOfOrNull { it.id } ?: 0) + 1
                    headerCount = headers.size
                    footerCount = footers.size
                    adapter.setHeaders(headers)
                    adapter.setFooters(footers)
                    adapter.submitData(
                        models.filterNot { it is DemoHeader || it is DemoFooter },
                    )
                    updateStatus(binding)
                }
                .onFailure { binding.status.text = it.message }
        }
    }

    private fun addHeader(binding: FragmentDemoListBinding) {
        adapter.appendHeader(DemoHeader("Header #$nextHeaderId", nextHeaderId))
        nextHeaderId += 1
        headerCount += 1
        updateStatus(binding)
    }

    private fun removeHeader(binding: FragmentDemoListBinding) {
        if (headerCount == 0) return
        adapter.removeHeaderAt(headerCount - 1)
        headerCount -= 1
        updateStatus(binding)
    }

    private fun addFooter(binding: FragmentDemoListBinding) {
        adapter.appendFooter(DemoFooter("Footer #$nextFooterId", nextFooterId))
        nextFooterId += 1
        footerCount += 1
        updateStatus(binding)
    }

    private fun removeFooter(binding: FragmentDemoListBinding) {
        if (footerCount == 0) return
        adapter.removeFooterAt(footerCount - 1)
        footerCount -= 1
        updateStatus(binding)
    }

    private fun updateStatus(binding: FragmentDemoListBinding) {
        binding.status.text = getString(
            R.string.demo_header_footer_status,
            headerCount,
            adapter.data.size,
            footerCount,
        )
    }
}
