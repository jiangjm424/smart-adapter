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
import jm.droid.lib.model.HomeArticle
import jm.droid.lib.model.HomeHero
import jm.droid.lib.model.HomeNotice
import jm.droid.lib.smartadapter.core.ViewBindingDelegate
import jm.droid.sample.smartcard.databinding.DynamicHomeArticleCardLayoutBinding
import jm.droid.sample.smartcard.databinding.DynamicHomeHeroCardLayoutBinding
import jm.droid.sample.smartcard.databinding.DynamicHomeNoticeCardLayoutBinding

class DynamicHomeHeroCard : ViewBindingDelegate<HomeHero, DynamicHomeHeroCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): DynamicHomeHeroCardLayoutBinding {
        return DynamicHomeHeroCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<DynamicHomeHeroCardLayoutBinding>) = Unit

    override fun onBindItem(view: DynamicHomeHeroCardLayoutBinding, pos: Int, item: HomeHero) {
        view.title.text = item.title
        view.subtitle.text = item.subtitle
    }

    override fun areItemsTheSame(oldItem: HomeHero, newItem: HomeHero): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: HomeHero): Long = 400_000L + item.id
}

class DynamicHomeNoticeCard : ViewBindingDelegate<HomeNotice, DynamicHomeNoticeCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): DynamicHomeNoticeCardLayoutBinding {
        return DynamicHomeNoticeCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<DynamicHomeNoticeCardLayoutBinding>) = Unit

    override fun onBindItem(view: DynamicHomeNoticeCardLayoutBinding, pos: Int, item: HomeNotice) {
        view.text.text = item.text
    }

    override fun areItemsTheSame(oldItem: HomeNotice, newItem: HomeNotice): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getItemId(item: HomeNotice): Long = 410_000L + item.id
}

class DynamicHomeArticleCard :
    ViewBindingDelegate<HomeArticle, DynamicHomeArticleCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): DynamicHomeArticleCardLayoutBinding {
        return DynamicHomeArticleCardLayoutBinding.inflate(
            LayoutInflater.from(context),
            parent,
            false,
        )
    }

    override fun onConfigViewHolder(holder: Holder<DynamicHomeArticleCardLayoutBinding>) = Unit

    override fun onBindItem(
        view: DynamicHomeArticleCardLayoutBinding,
        pos: Int,
        item: HomeArticle,
    ) {
        bind(view, item)
    }

    override fun onBindItem(
        view: DynamicHomeArticleCardLayoutBinding,
        pos: Int,
        item: HomeArticle,
        payloads: List<Any>,
    ) {
        if (HomeArticleChanged in payloads) bind(view, item)
        else super.onBindItem(view, pos, item, payloads)
    }

    override fun areItemsTheSame(oldItem: HomeArticle, newItem: HomeArticle): Boolean {
        return oldItem.id == newItem.id
    }

    override fun getChangePayload(oldItem: HomeArticle, newItem: HomeArticle): Any? {
        return if (oldItem != newItem) HomeArticleChanged else null
    }

    override fun getItemId(item: HomeArticle): Long = 420_000L + item.id

    private fun bind(view: DynamicHomeArticleCardLayoutBinding, item: HomeArticle) {
        view.category.text = item.category
        view.title.text = item.title
        view.summary.text = item.summary
    }

    private data object HomeArticleChanged
}
