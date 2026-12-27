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

import android.view.ViewGroup
import androidx.annotation.IntRange
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.model.EmptyDataModel

internal class SmartAdapterImpl(
    private val types: DelegateManager,
    private val stickyClazz: Class<*>?,
    private val emptyDelegate: Boolean = false,
    stableIds: Boolean = false,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>(), ISmartAdapter {

    private val headers: MutableList<Any> = mutableListOf()
    private val headSize: Int
        get() = headers.size

    private val items: MutableList<Any> = mutableListOf()
    private val dataSize: Int
        get() = items.size

    private val footers: MutableList<Any> = mutableListOf()
    private val footSize: Int
        get() = footers.size

    private var presentedHeadSize: Int = 0
    private var presentedDataSize: Int = 0
    private val differ = AsyncListDiffer(this, DelegateItemDiffCallback(types))

    override val data: List<Any>
        get() = items.toList()

    init {
        setHasStableIds(stableIds)
        submitSnapshot()
    }

    override fun getItemViewType(position: Int): Int {
        return types.firstIndexOf(item(position).javaClass)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        indexViewType: Int,
    ): RecyclerView.ViewHolder {
        return types.delegateAt(indexViewType).onCreateViewHolder(parent.context, parent)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = item(position)
        getOutDelegateByViewHolder(holder).onBindViewHolder(holder, position, item)
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
        payloads: List<Any>,
    ) {
        if (payloads.isEmpty()) {
            onBindViewHolder(holder, position)
            return
        }
        val item = item(position)
        getOutDelegateByViewHolder(holder).onBindViewHolder(holder, position, item, payloads)
    }

    override fun getItemCount(): Int = differ.currentList.size

    override fun getItemId(position: Int): Long {
        val item = item(position)
        val itemViewType = getItemViewType(position)
        // 兜底卡片按位置分配独立 ID，避免多个未注册项共用 NO_ID。
        if (itemViewType == -1) return Long.MIN_VALUE + position
        return getOutDelegateByViewHolder(itemViewType).getItemId(item)
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        getOutDelegateByViewHolder(holder).onViewRecycled(holder)
    }

    override fun onFailedToRecycleView(holder: RecyclerView.ViewHolder): Boolean {
        return getOutDelegateByViewHolder(holder).onFailedToRecycleView(holder)
    }

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        getOutDelegateByViewHolder(holder).onViewAttachedToWindow(holder)
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        getOutDelegateByViewHolder(holder).onViewDetachedFromWindow(holder)
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        val layoutManager = recyclerView.layoutManager
        if (layoutManager is GridLayoutManager) {
            val oldCount = layoutManager.spanCount
            layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int {
                    val delegate = types.delegateAt(getItemViewType(position))
                    return delegate.spanCount(oldCount)
                }
            }
        }
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
    }

    private fun getOutDelegateByViewHolder(
        viewType: Int,
    ): ItemViewDelegate<Any, RecyclerView.ViewHolder> {
        return types.delegateAt(viewType)
    }

    private fun getOutDelegateByViewHolder(
        holder: RecyclerView.ViewHolder,
    ): ItemViewDelegate<Any, RecyclerView.ViewHolder> {
        return getOutDelegateByViewHolder(holder.itemViewType)
    }

    private fun item(position: Int): Any {
        return differ.currentList[position]
    }

    private fun snapshot(): List<Any> {
        val body = if (items.isEmpty() && emptyDelegate) {
            listOf(EmptyDataModel.obtain())
        } else {
            items
        }
        return buildList(headSize + body.size + footSize) {
            addAll(headers)
            addAll(body)
            addAll(footers)
        }
    }

    private fun submitSnapshot(commitCallback: (() -> Unit)? = null) {
        val submittedHeadSize = headSize
        val submittedDataSize = dataSize
        differ.submitList(snapshot()) {
            presentedHeadSize = submittedHeadSize
            presentedDataSize = submittedDataSize
            commitCallback?.invoke()
        }
    }

    override val adapter: RecyclerView.Adapter<*>
        get() = this

    override fun setData(data: List<Any>) {
        submitData(data)
    }

    override fun submitData(data: List<Any>, commitCallback: (() -> Unit)?) {
        items.clear()
        items.addAll(data)
        submitSnapshot(commitCallback)
    }

    override fun appendData(data: List<Any>, @IntRange(from = -1) offset: Int) {
        require(offset >= -1) { "offset must be -1 or greater" }
        if (data.isEmpty()) return
        val index = if (offset == -1 || offset >= dataSize) dataSize else offset
        items.addAll(index, data)
        submitSnapshot()
    }

    override fun removeDataAt(@IntRange(from = 0) pos: Int): Any? {
        if (pos !in items.indices) return null
        val item = items.removeAt(pos)
        submitSnapshot()
        return item
    }

    override fun removeData(data: Any): Any? {
        val dataPos = items.indexOf(data)
        if (dataPos == -1) return null
        items.removeAt(dataPos)
        submitSnapshot()
        return data
    }

    override fun updateDataAt(@IntRange(from = 0) pos: Int, data: Any) {
        if (pos !in items.indices) return
        items[pos] = data
        submitSnapshot()
    }

    override fun moveData(
        @IntRange(from = 0) fromPosition: Int,
        @IntRange(from = 0) toPosition: Int,
    ): Boolean {
        if (fromPosition !in items.indices || toPosition !in items.indices) return false
        if (fromPosition == toPosition) return true
        val item = items.removeAt(fromPosition)
        items.add(toPosition, item)
        submitSnapshot()
        return true
    }

    override fun dataPositionOf(adapterPosition: Int): Int? {
        val dataPosition = adapterPosition - presentedHeadSize
        return dataPosition.takeIf { it in 0 until presentedDataSize }
    }

    override fun adapterPositionOf(dataPosition: Int): Int? {
        return (presentedHeadSize + dataPosition)
            .takeIf { dataPosition in 0 until presentedDataSize }
    }

    override fun setHeaders(data: List<Any>) {
        headers.clear()
        headers.addAll(data)
        submitSnapshot()
    }

    override fun appendHeader(data: List<Any>, offset: Int) {
        require(offset >= -1) { "offset must be -1 or greater" }
        if (data.isEmpty()) return
        val index = if (offset == -1 || offset > headSize) headSize else offset
        headers.addAll(index, data)
        submitSnapshot()
    }

    override fun removeHeaderAt(@IntRange(from = 0) pos: Int): Any? {
        if (pos !in headers.indices) return null
        val old = headers.removeAt(pos)
        submitSnapshot()
        return old
    }

    override fun removeHeader(data: Any): Any? {
        val index = headers.indexOf(data)
        if (index == -1) return null
        headers.removeAt(index)
        submitSnapshot()
        return data
    }

    override fun updateHeaderAt(@IntRange(from = 0) pos: Int, data: Any) {
        if (pos !in headers.indices) return
        headers[pos] = data
        submitSnapshot()
    }

    override fun setFooters(data: List<Any>) {
        footers.clear()
        footers.addAll(data)
        submitSnapshot()
    }

    override fun appendFooter(data: List<Any>, offset: Int) {
        require(offset >= -1) { "offset must be -1 or greater" }
        if (data.isEmpty()) return
        val index = if (offset == -1 || offset > footSize) footSize else offset
        footers.addAll(index, data)
        submitSnapshot()
    }

    override fun removeFooterAt(pos: Int): Any? {
        if (pos !in footers.indices) return null
        val old = footers.removeAt(pos)
        submitSnapshot()
        return old
    }

    override fun removeFooter(data: Any): Any? {
        val index = footers.indexOf(data)
        if (index == -1) return null
        footers.removeAt(index)
        submitSnapshot()
        return data
    }

    override fun updateFooterAt(pos: Int, data: Any) {
        if (pos !in footers.indices) return
        footers[pos] = data
        submitSnapshot()
    }

    override fun isStickItem(position: Int): Boolean {
        val clazz = item(position).javaClass
        return stickyClazz == clazz
    }
}
