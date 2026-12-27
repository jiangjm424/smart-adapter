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
import android.view.View
import android.view.ViewGroup
import jm.droid.lib.model.ManagedItem
import jm.droid.lib.smartadapter.core.ViewBindingDelegate
import jm.droid.lib.smartadapter.selection.SelectionChangedPayload
import jm.droid.lib.smartadapter.tree.ExpansionChangedPayload
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.databinding.BatchManagementCardLayoutBinding

class BatchManagementCard(
    private val selected: (ManagedItem) -> Boolean,
    private val toggle: (ManagedItem) -> Unit,
    private val expanded: (ManagedItem) -> Boolean,
    private val toggleExpansion: (ManagedItem) -> Unit,
) : ViewBindingDelegate<ManagedItem, BatchManagementCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): BatchManagementCardLayoutBinding {
        return BatchManagementCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<BatchManagementCardLayoutBinding>) {
        holder.binding.swipeContent.setOnClickListener {
            (holder.data as? ManagedItem)?.let(toggle)
        }
        holder.binding.expansionAction.setOnClickListener {
            (holder.data as? ManagedItem)?.let(toggleExpansion)
        }
    }

    override fun onBindItem(
        view: BatchManagementCardLayoutBinding,
        pos: Int,
        item: ManagedItem,
    ) {
        view.title.text = item.title
        view.description.text = item.description
        view.swipeContent.translationX = 0f
        bindSelection(view, item)
        bindExpansion(view, item)
    }

    override fun onBindItem(
        view: BatchManagementCardLayoutBinding,
        pos: Int,
        item: ManagedItem,
        payloads: List<Any>,
    ) {
        val selectionChanged = SelectionChangedPayload in payloads
        val expansionChanged = ExpansionChangedPayload in payloads
        if (selectionChanged) bindSelection(view, item)
        if (expansionChanged) bindExpansion(view, item)
        if (!selectionChanged && !expansionChanged) super.onBindItem(view, pos, item, payloads)
    }

    override fun areItemsTheSame(oldItem: ManagedItem, newItem: ManagedItem): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: ManagedItem): Long = 500_000L + item.id

    private fun bindSelection(view: BatchManagementCardLayoutBinding, item: ManagedItem) {
        val isSelected = selected(item)
        view.selectionMark.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE
        view.swipeContent.alpha = if (isSelected) 0.65f else 1f
    }

    private fun bindExpansion(view: BatchManagementCardLayoutBinding, item: ManagedItem) {
        val isExpanded = expanded(item)
        view.description.visibility = if (isExpanded) View.VISIBLE else View.GONE
        view.expansionAction.setText(
            if (isExpanded) R.string.demo_collapse else R.string.demo_expand,
        )
    }
}
