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

package jm.droid.sample.smartcard.ui.core

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.stick.StickLinearLayoutManager
import jm.droid.sample.smartcard.smartadapter.generated.registerAllGeneratedDelegates
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.DemoSection
import jm.droid.sample.smartcard.cards.DemoSectionCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.ui.configureActions

class StickyHeaderFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .registerAllGeneratedDelegates()
            .stickyDelegate(DemoSectionCard())
            .stableIds()
            .build()
    }

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding = FragmentDemoListBinding.inflate(inflater, parent, false)

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        binding.description.setText(R.string.demo_sticky_header_description)
        binding.configureActions()
        binding.status.setText(R.string.demo_sticky_header_status)
        binding.list.layoutManager = StickLinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        adapter.submitData(
            buildList {
                repeat(4) { section ->
                    add(DemoSection(section, "Section ${section + 1}"))
                    repeat(6) { row ->
                        val id = section * 10 + row + 1
                        add(SimpleItem(id, "Item $id in section ${section + 1}"))
                    }
                }
            },
        )
    }
}
