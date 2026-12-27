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
import jm.droid.lib.model.SimpleItem
import jm.droid.lib.smartadapter.SmartAdapterDelegate
import jm.droid.lib.smartadapter.core.ViewBindingDelegate
import jm.droid.sample.smartcard.databinding.SimpleItemCardLayoutBinding

@SmartAdapterDelegate
class SimpleItemCard : ViewBindingDelegate<SimpleItem, SimpleItemCardLayoutBinding>() {
    override fun onConfigViewHolder(holder: Holder<SimpleItemCardLayoutBinding>) {
        holder.itemView.setOnClickListener {
            val data = holder.data as? SimpleItem ?: return@setOnClickListener
            val pos = holder.bindingAdapterPosition
            sendEvent(DemoCardEvent.ItemClicked(data), pos, data)
        }
    }

    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): SimpleItemCardLayoutBinding {
        return SimpleItemCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onBindItem(view: SimpleItemCardLayoutBinding, pos: Int, item: SimpleItem) {
        view.text.text = item.text
    }

    override fun areItemsTheSame(oldItem: SimpleItem, newItem: SimpleItem): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: SimpleItem): Long = item.id.toLong()

    override fun areContentsTheSame(oldItem: SimpleItem, newItem: SimpleItem): Boolean {
        return oldItem == newItem
    }

    override fun getChangePayload(oldItem: SimpleItem, newItem: SimpleItem): Any? {
        return if (oldItem.text != newItem.text) TextChanged else null
    }

    override fun onBindItem(
        view: SimpleItemCardLayoutBinding,
        pos: Int,
        item: SimpleItem,
        payloads: List<Any>,
    ) {
        if (TextChanged in payloads) {
            view.text.text = item.text
        } else {
            super.onBindItem(view, pos, item, payloads)
        }
    }

    private data object TextChanged
}
