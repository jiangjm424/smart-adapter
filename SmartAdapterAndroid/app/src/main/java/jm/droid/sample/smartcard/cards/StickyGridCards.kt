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
import jm.droid.lib.model.GridPageFooter
import jm.droid.lib.model.GridPageHeader
import jm.droid.lib.model.GridProduct
import jm.droid.lib.model.GridSection
import jm.droid.lib.smartadapter.core.ViewBindingDelegate
import jm.droid.sample.smartcard.databinding.StickyGridFooterCardLayoutBinding
import jm.droid.sample.smartcard.databinding.StickyGridHeaderCardLayoutBinding
import jm.droid.sample.smartcard.databinding.StickyGridProductCardLayoutBinding
import jm.droid.sample.smartcard.databinding.StickyGridSectionCardLayoutBinding

class StickyGridHeaderCard :
    ViewBindingDelegate<GridPageHeader, StickyGridHeaderCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): StickyGridHeaderCardLayoutBinding {
        return StickyGridHeaderCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<StickyGridHeaderCardLayoutBinding>) = Unit

    override fun onBindItem(
        view: StickyGridHeaderCardLayoutBinding,
        pos: Int,
        item: GridPageHeader,
    ) {
        view.title.text = item.title
        view.subtitle.text = item.subtitle
    }

    override fun spanCount(oldCount: Int): Int = oldCount

    override fun areItemsTheSame(oldItem: GridPageHeader, newItem: GridPageHeader): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: GridPageHeader): Long = 600_000L + item.id
}

class StickyGridSectionCard :
    ViewBindingDelegate<GridSection, StickyGridSectionCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): StickyGridSectionCardLayoutBinding {
        return StickyGridSectionCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<StickyGridSectionCardLayoutBinding>) = Unit

    override fun onBindItem(
        view: StickyGridSectionCardLayoutBinding,
        pos: Int,
        item: GridSection,
    ) {
        view.title.text = item.title
    }

    override fun spanCount(oldCount: Int): Int = oldCount

    override fun areItemsTheSame(oldItem: GridSection, newItem: GridSection): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: GridSection): Long = 610_000L + item.id
}

class StickyGridProductCard :
    ViewBindingDelegate<GridProduct, StickyGridProductCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): StickyGridProductCardLayoutBinding {
        return StickyGridProductCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<StickyGridProductCardLayoutBinding>) = Unit

    override fun onBindItem(
        view: StickyGridProductCardLayoutBinding,
        pos: Int,
        item: GridProduct,
    ) {
        view.title.text = item.title
        view.price.text = item.price
    }

    override fun areItemsTheSame(oldItem: GridProduct, newItem: GridProduct): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: GridProduct): Long = 620_000L + item.id
}

class StickyGridFooterCard :
    ViewBindingDelegate<GridPageFooter, StickyGridFooterCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): StickyGridFooterCardLayoutBinding {
        return StickyGridFooterCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<StickyGridFooterCardLayoutBinding>) = Unit

    override fun onBindItem(
        view: StickyGridFooterCardLayoutBinding,
        pos: Int,
        item: GridPageFooter,
    ) {
        view.text.text = item.text
    }

    override fun spanCount(oldCount: Int): Int = oldCount

    override fun areItemsTheSame(oldItem: GridPageFooter, newItem: GridPageFooter): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: GridPageFooter): Long = 630_000L + item.id
}
