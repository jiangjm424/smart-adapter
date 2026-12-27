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

package jm.droid.sample.smartcard.cards

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import jm.droid.lib.smartadapter.SmartAdapterDelegate
import jm.droid.lib.smartadapter.core.ViewBindingDelegate
import jm.droid.sample.smartcard.databinding.DemoFeatureCardLayoutBinding
import jm.droid.sample.smartcard.databinding.DemoSectionCardLayoutBinding

data class DemoFeature(
    val id: Int,
    val title: String,
    val description: String,
)

data class DemoSection(
    val id: Int,
    val title: String,
)

@SmartAdapterDelegate
class DemoFeatureCard : ViewBindingDelegate<DemoFeature, DemoFeatureCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): DemoFeatureCardLayoutBinding {
        return DemoFeatureCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<DemoFeatureCardLayoutBinding>) = Unit

    override fun onBindItem(view: DemoFeatureCardLayoutBinding, pos: Int, item: DemoFeature) {
        view.title.text = item.title
        view.description.text = item.description
    }

    override fun areItemsTheSame(oldItem: DemoFeature, newItem: DemoFeature): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: DemoFeature): Long = 100_000L + item.id
}

class DemoSectionCard : ViewBindingDelegate<DemoSection, DemoSectionCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): DemoSectionCardLayoutBinding {
        return DemoSectionCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<DemoSectionCardLayoutBinding>) = Unit

    override fun onBindItem(view: DemoSectionCardLayoutBinding, pos: Int, item: DemoSection) {
        view.title.text = item.title
    }

    override fun spanCount(oldCount: Int): Int = oldCount

    override fun areItemsTheSame(oldItem: DemoSection, newItem: DemoSection): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: DemoSection): Long = -100_000L - item.id
}
