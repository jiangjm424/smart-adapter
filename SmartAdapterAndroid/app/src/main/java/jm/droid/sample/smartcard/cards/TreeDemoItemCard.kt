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
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.databinding.SimpleItemCardLayoutBinding

data class TreeDemoItem(
    val key: Int,
    val text: String,
    val grouped: Boolean,
)

@SmartAdapterDelegate
class TreeDemoItemCard : ViewBindingDelegate<TreeDemoItem, SimpleItemCardLayoutBinding>() {
    override fun onConfigViewHolder(holder: Holder<SimpleItemCardLayoutBinding>) {
        holder.itemView.setOnClickListener {
            val item = holder.data as? TreeDemoItem ?: return@setOnClickListener
            sendEvent(DemoCardEvent.TreeItemClicked(item.key), holder.bindingAdapterPosition, item)
        }
    }

    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): SimpleItemCardLayoutBinding {
        return SimpleItemCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onBindItem(view: SimpleItemCardLayoutBinding, pos: Int, item: TreeDemoItem) {
        view.item.setBackgroundResource(if (item.grouped) 0 else R.drawable.bg_card)
        view.text.text = item.text
    }

    override fun areItemsTheSame(oldItem: TreeDemoItem, newItem: TreeDemoItem): Boolean {
        return oldItem.key == newItem.key
    }

    override fun getItemId(item: TreeDemoItem): Long = 300_000L + item.key
}
