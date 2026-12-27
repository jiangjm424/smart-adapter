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
import jm.droid.lib.smartadapter.core.ViewBindingDelegate
import jm.droid.lib.smartadapter.selection.SelectionChangedPayload
import jm.droid.sample.smartcard.databinding.ShowcaseItemCardLayoutBinding
import jm.droid.sample.smartcard.databinding.SwipeMenuItemCardLayoutBinding

class SelectionItemCard(
    private val selected: (SimpleItem) -> Boolean,
    private val toggle: (SimpleItem) -> Unit,
) : ViewBindingDelegate<SimpleItem, ShowcaseItemCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): ShowcaseItemCardLayoutBinding {
        return ShowcaseItemCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<ShowcaseItemCardLayoutBinding>) {
        holder.itemView.setOnClickListener {
            (holder.data as? SimpleItem)?.let(toggle)
        }
    }

    override fun onBindItem(
        view: ShowcaseItemCardLayoutBinding,
        pos: Int,
        item: SimpleItem,
    ) {
        bindSelection(view, item)
    }

    override fun onBindItem(
        view: ShowcaseItemCardLayoutBinding,
        pos: Int,
        item: SimpleItem,
        payloads: List<Any>,
    ) {
        if (SelectionChangedPayload in payloads) {
            bindSelection(view, item)
        } else {
            super.onBindItem(view, pos, item, payloads)
        }
    }

    override fun areItemsTheSame(oldItem: SimpleItem, newItem: SimpleItem): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: SimpleItem): Long = item.id.toLong()

    private fun bindSelection(view: ShowcaseItemCardLayoutBinding, item: SimpleItem) {
        val isSelected = selected(item)
        view.item.alpha = if (isSelected) 0.55f else 1f
        view.text.text = if (isSelected) "✓ ${item.text}" else item.text
    }
}

class DecorationItemCard : ViewBindingDelegate<SimpleItem, ShowcaseItemCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): ShowcaseItemCardLayoutBinding {
        return ShowcaseItemCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<ShowcaseItemCardLayoutBinding>) = Unit

    override fun onBindItem(
        view: ShowcaseItemCardLayoutBinding,
        pos: Int,
        item: SimpleItem,
    ) {
        val density = view.root.resources.displayMetrics.density
        view.root.layoutParams.height = ((72 + item.id % 3 * 28) * density).toInt()
        view.text.text = item.text
    }

    override fun areItemsTheSame(oldItem: SimpleItem, newItem: SimpleItem): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: SimpleItem): Long = item.id.toLong()
}

class SwipeMenuItemCard : ViewBindingDelegate<SimpleItem, SwipeMenuItemCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): SwipeMenuItemCardLayoutBinding {
        return SwipeMenuItemCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<SwipeMenuItemCardLayoutBinding>) = Unit

    override fun onBindItem(
        view: SwipeMenuItemCardLayoutBinding,
        pos: Int,
        item: SimpleItem,
    ) {
        view.swipeContent.translationX = 0f
        view.text.text = item.text
    }

    override fun areItemsTheSame(oldItem: SimpleItem, newItem: SimpleItem): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: SimpleItem): Long = item.id.toLong()
}
