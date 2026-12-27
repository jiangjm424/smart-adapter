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
import jm.droid.lib.smartadapter.model.EmptyDataModel
import jm.droid.lib.smartadapter.paging.PagingPlaceholder
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.databinding.EmptyCardLayoutBinding
import jm.droid.sample.smartcard.databinding.Foot1CardLayoutBinding
import jm.droid.sample.smartcard.databinding.Head1CardLayoutBinding
import jm.droid.sample.smartcard.databinding.SimpleItemCardLayoutBinding

data class DemoHeader(val title: String, val id: Int = 0)

data class DemoFooter(val title: String, val id: Int = 0)

data object DemoLoading

data class DemoError(val message: String)

sealed interface DemoCardEvent {
    data class ItemClicked(val item: SimpleItem) : DemoCardEvent

    data class TreeItemClicked(val key: Int) : DemoCardEvent

    data class Navigate(val destinationId: Int) : DemoCardEvent

    data object Retry : DemoCardEvent
}

class DemoHeaderCard : ViewBindingDelegate<DemoHeader, Head1CardLayoutBinding>() {
    override fun onCreateViewBinding(context: Context, parent: ViewGroup): Head1CardLayoutBinding {
        return Head1CardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<Head1CardLayoutBinding>) = Unit

    override fun onBindItem(view: Head1CardLayoutBinding, pos: Int, item: DemoHeader) {
        view.text.text = item.title
    }

    override fun getItemId(item: DemoHeader): Long = Long.MIN_VALUE + item.id
}

class DemoFooterCard : ViewBindingDelegate<DemoFooter, Foot1CardLayoutBinding>() {
    override fun onCreateViewBinding(context: Context, parent: ViewGroup): Foot1CardLayoutBinding {
        return Foot1CardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<Foot1CardLayoutBinding>) = Unit

    override fun onBindItem(view: Foot1CardLayoutBinding, pos: Int, item: DemoFooter) {
        view.text.text = item.title
    }

    override fun getItemId(item: DemoFooter): Long = Long.MIN_VALUE + 10_000L + item.id
}

class EmptyStateCard : ViewBindingDelegate<EmptyDataModel, EmptyCardLayoutBinding>() {
    override fun onCreateViewBinding(context: Context, parent: ViewGroup): EmptyCardLayoutBinding {
        return EmptyCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<EmptyCardLayoutBinding>) = Unit

    override fun onBindItem(view: EmptyCardLayoutBinding, pos: Int, item: EmptyDataModel) {
        view.text.setText(R.string.demo_no_content)
    }

    override fun getItemId(item: EmptyDataModel): Long = Long.MIN_VALUE + 2
}

class LoadingStateCard : ViewBindingDelegate<DemoLoading, EmptyCardLayoutBinding>() {
    override fun onCreateViewBinding(context: Context, parent: ViewGroup): EmptyCardLayoutBinding {
        return EmptyCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<EmptyCardLayoutBinding>) = Unit

    override fun onBindItem(view: EmptyCardLayoutBinding, pos: Int, item: DemoLoading) {
        view.text.setText(R.string.demo_loading)
    }

    override fun getItemId(item: DemoLoading): Long = Long.MIN_VALUE + 3
}

class LoadingPlaceholderCard :
    ViewBindingDelegate<PagingPlaceholder, SimpleItemCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): SimpleItemCardLayoutBinding {
        return SimpleItemCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<SimpleItemCardLayoutBinding>) = Unit

    override fun onBindItem(
        view: SimpleItemCardLayoutBinding,
        pos: Int,
        item: PagingPlaceholder,
    ) {
        view.text.setText(R.string.demo_loading)
    }
}

class ErrorStateCard : ViewBindingDelegate<DemoError, EmptyCardLayoutBinding>() {
    override fun onCreateViewBinding(context: Context, parent: ViewGroup): EmptyCardLayoutBinding {
        return EmptyCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<EmptyCardLayoutBinding>) {
        holder.itemView.setOnClickListener {
            val item = holder.data as? DemoError ?: return@setOnClickListener
            sendEvent(DemoCardEvent.Retry, holder.bindingAdapterPosition, item)
        }
    }

    override fun onBindItem(view: EmptyCardLayoutBinding, pos: Int, item: DemoError) {
        view.text.text = item.message
    }

    override fun getItemId(item: DemoError): Long = Long.MIN_VALUE + 4
}
