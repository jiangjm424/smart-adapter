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
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import jm.droid.lib.smartadapter.R

abstract class ViewBindingDelegate<T : Any, VB : ViewBinding> :
    ItemViewDelegate<T, ViewBindingDelegate.Holder<VB>>() {

    private val View.holder: Holder<VB>
        get() {
            return holder(this) ?: throw IllegalAccessException(
                """
                The view holder property can only be called after onCreateView()!
                """.trimIndent(),
            )
        }

    protected val View.layoutPosition: Int get() = holder.layoutPosition

    protected val View.absoluteAdapterPosition: Int get() = holder.absoluteAdapterPosition

    protected val View.bindingAdapterPosition: Int get() = holder.bindingAdapterPosition

    abstract fun onCreateViewBinding(context: Context, parent: ViewGroup): VB

    abstract fun onBindItem(view: VB, pos: Int, item: T)

    open fun onBindItem(view: VB, pos: Int, item: T, payloads: List<Any>) {
        onBindItem(view, pos, item)
    }

    private fun onBindItem(holder: Holder<VB>, view: VB, pos: Int, item: T) {
        holder.itemView.setTag(R.id.tag_view_holder, holder)
        holder._data = item
        onBindItem(view, pos, item)
    }

    private fun onBindItem(holder: Holder<VB>, view: VB, pos: Int, item: T, payloads: List<Any>) {
        holder.itemView.setTag(R.id.tag_view_holder, holder)
        holder._data = item
        onBindItem(view, pos, item, payloads)
    }

    protected fun getRecyclerLayoutParams(view: View): RecyclerView.LayoutParams {
        return (view.layoutParams as RecyclerView.LayoutParams)
    }

    private fun holder(view: View): Holder<VB>? {
        @Suppress("UNCHECKED_CAST")
        return view.getTag(R.id.tag_view_holder) as? Holder<VB>
    }

    override fun onCreateViewHolder(context: Context, parent: ViewGroup): Holder<VB> {
        return Holder(onCreateViewBinding(context, parent)).apply {
            onConfigViewHolder(this)
        }
    }

    override fun onViewRecycled(holder: Holder<VB>) {
        super.onViewRecycled(holder)
        holder._data = null
    }

    override fun onBindViewHolder(holder: Holder<VB>, pos: Int, item: T) =
        onBindItem(holder, holder.binding, pos, item)

    override fun onBindViewHolder(holder: Holder<VB>, pos: Int, item: T, payloads: List<Any>) =
        onBindItem(holder, holder.binding, pos, item, payloads)

    class Holder<V : ViewBinding>(val binding: V) : RecyclerView.ViewHolder(binding.root) {
        internal var _data: Any? = null
        val data: Any?
            get() = _data
    }
}
