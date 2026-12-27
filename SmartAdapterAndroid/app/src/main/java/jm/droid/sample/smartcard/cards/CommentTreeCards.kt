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
import jm.droid.lib.smartadapter.core.ViewBindingDelegate
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.databinding.CommentReplyCardLayoutBinding
import jm.droid.sample.smartcard.databinding.CommentRootCardLayoutBinding

data class CommentRootItem(
    val key: Int,
    val author: String,
    val message: String,
    val likes: Int,
    val replyCount: Int,
)

data class CommentReplyItem(
    val key: Int,
    val author: String,
    val message: String,
    val likes: Int,
    val depth: Int,
    val replyCount: Int,
)

sealed interface CommentTreeEvent {
    data class Toggle(val key: Int) : CommentTreeEvent
}

class CommentRootCard : ViewBindingDelegate<CommentRootItem, CommentRootCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): CommentRootCardLayoutBinding {
        return CommentRootCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<CommentRootCardLayoutBinding>) {
        holder.itemView.setOnClickListener {
            val item = holder.data as? CommentRootItem ?: return@setOnClickListener
            sendEvent(CommentTreeEvent.Toggle(item.key), holder.bindingAdapterPosition, item)
        }
    }

    override fun onBindItem(
        view: CommentRootCardLayoutBinding,
        pos: Int,
        item: CommentRootItem,
    ) {
        bind(view, item)
    }

    override fun onBindItem(
        view: CommentRootCardLayoutBinding,
        pos: Int,
        item: CommentRootItem,
        payloads: List<Any>,
    ) {
        if (CommentChanged in payloads) {
            bind(view, item)
        } else {
            super.onBindItem(view, pos, item, payloads)
        }
    }

    override fun areItemsTheSame(oldItem: CommentRootItem, newItem: CommentRootItem): Boolean {
        return oldItem.key == newItem.key
    }

    override fun getChangePayload(oldItem: CommentRootItem, newItem: CommentRootItem): Any? {
        return if (oldItem != newItem) CommentChanged else null
    }

    override fun getItemId(item: CommentRootItem): Long = 700_000L + item.key

    private fun bind(view: CommentRootCardLayoutBinding, item: CommentRootItem) {
        view.author.text = item.author
        view.message.text = item.message
        view.likes.text = view.root.context.getString(R.string.demo_comment_likes, item.likes)
        view.replies.text = view.root.context.getString(
            R.string.demo_comment_replies,
            item.replyCount,
        )
        view.replies.visibility = if (item.replyCount == 0) View.GONE else View.VISIBLE
    }
}

class CommentReplyCard : ViewBindingDelegate<CommentReplyItem, CommentReplyCardLayoutBinding>() {
    override fun onCreateViewBinding(
        context: Context,
        parent: ViewGroup,
    ): CommentReplyCardLayoutBinding {
        return CommentReplyCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    override fun onConfigViewHolder(holder: Holder<CommentReplyCardLayoutBinding>) {
        holder.itemView.setOnClickListener {
            val item = holder.data as? CommentReplyItem ?: return@setOnClickListener
            sendEvent(CommentTreeEvent.Toggle(item.key), holder.bindingAdapterPosition, item)
        }
    }

    override fun onBindItem(
        view: CommentReplyCardLayoutBinding,
        pos: Int,
        item: CommentReplyItem,
    ) {
        bind(view, item)
    }

    override fun onBindItem(
        view: CommentReplyCardLayoutBinding,
        pos: Int,
        item: CommentReplyItem,
        payloads: List<Any>,
    ) {
        if (CommentChanged in payloads) {
            bind(view, item)
        } else {
            super.onBindItem(view, pos, item, payloads)
        }
    }

    override fun areItemsTheSame(oldItem: CommentReplyItem, newItem: CommentReplyItem): Boolean {
        return oldItem.key == newItem.key
    }

    override fun getChangePayload(oldItem: CommentReplyItem, newItem: CommentReplyItem): Any? {
        return if (oldItem != newItem) CommentChanged else null
    }

    override fun getItemId(item: CommentReplyItem): Long = 710_000L + item.key

    private fun bind(view: CommentReplyCardLayoutBinding, item: CommentReplyItem) {
        val density = view.root.resources.displayMetrics.density
        view.content.setPadding(
            ((16 + item.depth * 20) * density).toInt(),
            (12 * density).toInt(),
            (16 * density).toInt(),
            (12 * density).toInt(),
        )
        view.author.text = item.author
        view.message.text = item.message
        view.likes.text = view.root.context.getString(R.string.demo_comment_likes, item.likes)
        view.replies.text = view.root.context.getString(
            R.string.demo_comment_replies,
            item.replyCount,
        )
        view.replies.visibility = if (item.replyCount == 0) View.GONE else View.VISIBLE
    }
}

private data object CommentChanged
