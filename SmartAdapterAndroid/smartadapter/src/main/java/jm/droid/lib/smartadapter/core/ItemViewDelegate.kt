/*
 * Copyright 2022 The Jmdroid Project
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

package jm.droid.lib.smartadapter.core

import android.content.Context
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.RecyclerView.ViewHolder

abstract class ItemViewDelegate<T : Any, VH : ViewHolder> {

    internal var mOnCardEvent: OnCardEvent? = null

    abstract fun onCreateViewHolder(context: Context, parent: ViewGroup): VH

    abstract fun onConfigViewHolder(holder: VH)

    abstract fun onBindViewHolder(holder: VH, pos: Int, item: T)

    open fun onBindViewHolder(holder: VH, pos: Int, item: T, payloads: List<Any>) {
        onBindViewHolder(holder, pos, item)
    }

    open fun areItemsTheSame(oldItem: T, newItem: T): Boolean = oldItem == newItem

    open fun areContentsTheSame(oldItem: T, newItem: T): Boolean = oldItem == newItem

    open fun getChangePayload(oldItem: T, newItem: T): Any? = null

    @Suppress("UNUSED_PARAMETER")
    open fun getItemId(item: T): Long = RecyclerView.NO_ID

    open fun spanCount(oldCount: Int) = 1

    open fun onViewRecycled(holder: VH) {}

    open fun onFailedToRecycleView(holder: VH): Boolean {
        return false
    }

    open fun onViewAttachedToWindow(holder: VH) {}

    open fun onViewDetachedFromWindow(holder: VH) {}

    fun sendEvent(event: Any, pos: Int, item: T) {
        mOnCardEvent?.onCardEvent(event, pos, item)
    }

    fun interface OnCardEvent {
        fun onCardEvent(event: Any, pos: Int, item: Any)
    }
}
