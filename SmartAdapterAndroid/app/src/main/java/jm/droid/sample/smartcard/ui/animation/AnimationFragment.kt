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

package jm.droid.sample.smartcard.ui.animation

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.animation.SmartItemAnimation
import jm.droid.lib.smartadapter.animation.SmartItemAnimationController
import jm.droid.lib.smartadapter.animation.SmartItemAnimations
import jm.droid.lib.smartadapter.animation.installItemAnimation
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.DecorationItemCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.launch

class AnimationFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val adapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .register(DecorationItemCard())
            .stableIds()
            .build()
    }
    private var animationController: SmartItemAnimationController? = null
    private var animationLabel: String = "Fade"

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        binding.description.setText(R.string.demo_animation_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        binding.configureActions(
            "Fade" to { install(binding, "Fade", SmartItemAnimations.fadeIn()) },
            "Slide" to { install(binding, "Slide", SmartItemAnimations.slideFromBottom()) },
            "Scale" to { install(binding, "Scale", SmartItemAnimations.scaleIn()) },
            "Replay" to { animationController?.reset(reanimateVisibleItems = true) },
        )
        install(binding, "Fade", SmartItemAnimations.fadeIn())
        load(binding)
    }

    override fun onDestroyView() {
        animationController?.detach()
        animationController = null
        super.onDestroyView()
    }

    private fun install(
        binding: FragmentDemoListBinding,
        label: String,
        strategy: SmartItemAnimation,
    ) {
        animationLabel = label
        animationController?.detach()
        animationController = binding.list.installItemAnimation(
            animation = strategy,
            duration = 350,
            delayBetweenItems = 35,
        )
        binding.status.text = getString(R.string.demo_animation_status, label, adapter.data.size)
    }

    private fun load(binding: FragmentDemoListBinding) {
        viewLifecycleScope.launch {
            runCatching {
                api.demoShowcases().parseDemoData().filterIsInstance<SimpleItem>()
            }.onSuccess { items ->
                animationController?.reset()
                adapter.submitData(items) {
                    binding.status.text = getString(
                        R.string.demo_animation_status,
                        animationLabel,
                        items.size,
                    )
                }
            }.onFailure { binding.status.text = it.message }
        }
    }
}
