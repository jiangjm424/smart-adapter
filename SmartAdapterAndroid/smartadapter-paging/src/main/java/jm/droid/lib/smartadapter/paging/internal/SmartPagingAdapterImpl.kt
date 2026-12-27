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

package jm.droid.lib.smartadapter.paging.internal

import android.view.ViewGroup
import androidx.annotation.IntRange
import androidx.lifecycle.Lifecycle
import androidx.paging.AsyncPagingDataDiffer
import androidx.paging.CombinedLoadStates
import androidx.paging.PagingData
import androidx.recyclerview.widget.AsyncDifferConfig
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListUpdateCallback
import androidx.recyclerview.widget.RecyclerView
import jm.droid.lib.smartadapter.SmartAdapterDelegateResolver
import jm.droid.lib.smartadapter.core.ItemViewDelegate
import jm.droid.lib.smartadapter.paging.ISmartPagingAdapter
import jm.droid.lib.smartadapter.paging.PagingPlaceholder
import jm.droid.lib.smartadapter.paging.SmartPagingMutationHandler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

internal class SmartPagingAdapterImpl(
    private val types: SmartAdapterDelegateResolver,
    private val stickyClazz: Class<*>?,
    private val mutationHandler: SmartPagingMutationHandler?,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>(), ISmartPagingAdapter {
    private val headers: MutableList<Any> = mutableListOf()
    private val headSize: Int
        get() = headers.size

    private val footers: MutableList<Any> = mutableListOf()
    private val footSize: Int
        get() = footers.size

    private val itemDiffCallback = types.diffCallback()
    private val bodyDiffer = AsyncListDiffer<PresentedItem>(
        object : ListUpdateCallback {
            override fun onInserted(position: Int, count: Int) {
                notifyItemRangeInserted(headSize + position, count)
            }

            override fun onRemoved(position: Int, count: Int) {
                notifyItemRangeRemoved(headSize + position, count)
            }

            override fun onMoved(fromPosition: Int, toPosition: Int) {
                notifyItemMoved(headSize + fromPosition, headSize + toPosition)
            }

            override fun onChanged(position: Int, count: Int, payload: Any?) {
                notifyItemRangeChanged(headSize + position, count, payload)
            }
        },
        AsyncDifferConfig.Builder(
            object : DiffUtil.ItemCallback<PresentedItem>() {
                override fun areItemsTheSame(
                    oldItem: PresentedItem,
                    newItem: PresentedItem,
                ): Boolean {
                    val oldData = oldItem.item
                    val newData = newItem.item
                    return if (oldData == null || newData == null) {
                        oldItem.sourceIndex == newItem.sourceIndex
                    } else {
                        itemDiffCallback.areItemsTheSame(oldData, newData)
                    }
                }

                override fun areContentsTheSame(
                    oldItem: PresentedItem,
                    newItem: PresentedItem,
                ): Boolean {
                    val oldData = oldItem.item
                    val newData = newItem.item
                    return when {
                        oldData == null || newData == null -> oldData == null && newData == null
                        else -> itemDiffCallback.areContentsTheSame(oldData, newData)
                    }
                }

                override fun getChangePayload(
                    oldItem: PresentedItem,
                    newItem: PresentedItem,
                ): Any? {
                    val oldData = oldItem.item ?: return null
                    val newData = newItem.item ?: return null
                    return itemDiffCallback.getChangePayload(oldData, newData)
                }
            },
        ).build(),
    )
    private val pagingDiffer = AsyncPagingDataDiffer(
        diffCallback = types.diffCallback(),
        updateCallback = object : ListUpdateCallback {
            override fun onInserted(position: Int, count: Int) = Unit

            override fun onRemoved(position: Int, count: Int) = Unit

            override fun onMoved(fromPosition: Int, toPosition: Int) = Unit

            override fun onChanged(position: Int, count: Int, payload: Any?) = Unit
        },
    )
    private val presentedPagesUpdatedFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 64)

    override val adapter: RecyclerView.Adapter<*>
        get() = this

    override val data: List<Any>
        get() = bodyDiffer.currentList.map(PresentedItem::adapterItem)

    override val loadStateFlow: Flow<CombinedLoadStates>
        get() = pagingDiffer.loadStateFlow

    override val onPagesUpdatedFlow: Flow<Unit>
        get() = presentedPagesUpdatedFlow

    init {
        stateRestorationPolicy = StateRestorationPolicy.PREVENT
        pagingDiffer.addOnPagesUpdatedListener {
            submitPagingSnapshot {
                if (stateRestorationPolicy == StateRestorationPolicy.PREVENT) {
                    stateRestorationPolicy = StateRestorationPolicy.ALLOW
                }
                presentedPagesUpdatedFlow.tryEmit(Unit)
            }
        }
    }

    override fun getItemCount(): Int = headSize + bodyDiffer.currentList.size + footSize

    override fun getItemViewType(position: Int): Int {
        return types.firstIndexOf(requiredItem(position, load = false).javaClass)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        indexViewType: Int,
    ): RecyclerView.ViewHolder {
        return types.delegateAt(indexViewType).onCreateViewHolder(parent.context, parent)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = requiredItem(position, load = true)
        delegate(holder).onBindViewHolder(holder, position, item)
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
        val item = requiredItem(position, load = true)
        delegate(holder).onBindViewHolder(holder, position, item, payloads)
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        delegate(holder).onViewRecycled(holder)
    }

    override fun onFailedToRecycleView(holder: RecyclerView.ViewHolder): Boolean {
        return delegate(holder).onFailedToRecycleView(holder)
    }

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        delegate(holder).onViewAttachedToWindow(holder)
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        delegate(holder).onViewDetachedFromWindow(holder)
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

    override suspend fun submitData(data: PagingData<out Any>) {
        pagingDiffer.submitData(data.asAnyPagingData())
    }

    override fun submitData(lifecycle: Lifecycle, data: PagingData<out Any>) {
        pagingDiffer.submitData(lifecycle, data.asAnyPagingData())
    }

    override fun refresh() {
        pagingDiffer.refresh()
    }

    override fun retry() {
        pagingDiffer.retry()
    }

    override fun peek(dataPosition: Int): Any? {
        return bodyDiffer.currentList.getOrNull(dataPosition)?.item
    }

    override fun dataPositionOf(adapterPosition: Int): Int? {
        val dataPosition = adapterPosition - headSize
        return dataPosition.takeIf {
            bodyDiffer.currentList.getOrNull(dataPosition)?.item != null
        }
    }

    override fun adapterPositionOf(dataPosition: Int): Int? {
        return (headSize + dataPosition).takeIf {
            bodyDiffer.currentList.getOrNull(dataPosition)?.item != null
        }
    }

    override fun canMoveData(item: Any, dataPosition: Int): Boolean {
        if (bodyDiffer.currentList.getOrNull(dataPosition)?.item == null) return false
        return mutationHandler?.canMove(item, dataPosition) == true
    }

    override fun canRemoveData(item: Any, dataPosition: Int): Boolean {
        if (bodyDiffer.currentList.getOrNull(dataPosition)?.item == null) return false
        return mutationHandler?.canRemove(item, dataPosition) == true
    }

    override fun moveData(fromPosition: Int, toPosition: Int): Boolean {
        val handler = mutationHandler ?: return false
        val current = bodyDiffer.currentList
        if (fromPosition !in current.indices || toPosition !in current.indices) {
            return false
        }
        if (fromPosition == toPosition) return true
        val item = current[fromPosition].item ?: return false
        val target = current[toPosition].item ?: return false
        if (!handler.canMove(item, fromPosition) || !handler.canMove(target, toPosition)) {
            return false
        }
        if (!handler.move(item, target, fromPosition, toPosition)) return false
        val moved = current.toMutableList()
        moved.add(toPosition, moved.removeAt(fromPosition))
        bodyDiffer.submitList(moved)
        return true
    }

    override fun removeDataAt(pos: Int): Any? {
        val handler = mutationHandler ?: return null
        val current = bodyDiffer.currentList
        if (pos !in current.indices) return null
        val item = current[pos].item ?: return null
        if (!handler.canRemove(item, pos) || !handler.remove(item, pos)) return null
        bodyDiffer.submitList(current.toMutableList().apply { removeAt(pos) })
        return item
    }

    override fun removeData(data: Any): Any? {
        val position = this.data.indexOf(data)
        return if (position == -1) null else removeDataAt(position)
    }

    override fun isStickItem(position: Int): Boolean {
        return item(position, load = false)?.javaClass == stickyClazz
    }

    override fun setHeaders(data: List<Any>) {
        if (headers.isNotEmpty()) {
            val oldSize = headers.size
            headers.clear()
            notifyItemRangeRemoved(0, oldSize)
        }
        if (data.isNotEmpty()) {
            headers.addAll(data)
            notifyItemRangeInserted(0, data.size)
        }
    }

    override fun appendHeader(data: List<Any>, @IntRange(from = -1) offset: Int) {
        require(offset >= -1) { "offset must be -1 or greater" }
        if (data.isEmpty()) return
        val index = if (offset == -1 || offset > headSize) headSize else offset
        headers.addAll(index, data)
        notifyItemRangeInserted(index, data.size)
    }

    override fun removeHeaderAt(@IntRange(from = 0) pos: Int): Any? {
        if (pos !in headers.indices) return null
        val old = headers.removeAt(pos)
        notifyItemRemoved(pos)
        return old
    }

    override fun removeHeader(data: Any): Any? {
        val index = headers.indexOf(data)
        if (index == -1) return null
        headers.removeAt(index)
        notifyItemRemoved(index)
        return data
    }

    override fun updateHeaderAt(@IntRange(from = 0) pos: Int, data: Any) {
        if (pos !in headers.indices) return
        headers[pos] = data
        notifyItemChanged(pos)
    }

    override fun setFooters(data: List<Any>) {
        val start = headSize + bodyDiffer.currentList.size
        if (footers.isNotEmpty()) {
            val oldSize = footers.size
            footers.clear()
            notifyItemRangeRemoved(start, oldSize)
        }
        if (data.isNotEmpty()) {
            footers.addAll(data)
            notifyItemRangeInserted(start, data.size)
        }
    }

    override fun appendFooter(data: List<Any>, @IntRange(from = -1) offset: Int) {
        require(offset >= -1) { "offset must be -1 or greater" }
        if (data.isEmpty()) return
        val index = if (offset == -1 || offset > footSize) footSize else offset
        footers.addAll(index, data)
        notifyItemRangeInserted(headSize + bodyDiffer.currentList.size + index, data.size)
    }

    override fun removeFooterAt(@IntRange(from = 0) pos: Int): Any? {
        if (pos !in footers.indices) return null
        val old = footers.removeAt(pos)
        notifyItemRemoved(headSize + bodyDiffer.currentList.size + pos)
        return old
    }

    override fun removeFooter(data: Any): Any? {
        val index = footers.indexOf(data)
        if (index == -1) return null
        footers.removeAt(index)
        notifyItemRemoved(headSize + bodyDiffer.currentList.size + index)
        return data
    }

    override fun updateFooterAt(@IntRange(from = 0) pos: Int, data: Any) {
        if (pos !in footers.indices) return
        footers[pos] = data
        notifyItemChanged(headSize + bodyDiffer.currentList.size + pos)
    }

    private fun requiredItem(position: Int, load: Boolean): Any {
        return requireNotNull(item(position, load)) {
            "No item found at adapter position $position."
        }
    }

    private fun item(position: Int, load: Boolean): Any? {
        if (position in headers.indices) return headers[position]
        val dataPosition = position - headSize
        val presented = bodyDiffer.currentList.getOrNull(dataPosition)
        if (presented != null) {
            if (load && presented.sourceIndex in 0 until pagingDiffer.itemCount) {
                pagingDiffer.getItem(presented.sourceIndex)
            }
            return presented.adapterItem
        }
        return footers.getOrNull(dataPosition - bodyDiffer.currentList.size)
    }

    private fun submitPagingSnapshot(commitCallback: (() -> Unit)? = null) {
        val snapshot = pagingDiffer.snapshot()
        val presented = List(snapshot.size) { index ->
            PresentedItem(snapshot[index], index)
        }
        bodyDiffer.submitList(presented, commitCallback)
    }

    @Suppress("UNCHECKED_CAST")
    private fun delegate(
        holder: RecyclerView.ViewHolder,
    ): ItemViewDelegate<Any, RecyclerView.ViewHolder> {
        return types.delegateAt(holder.itemViewType)
    }

    @Suppress("UNCHECKED_CAST")
    private fun PagingData<out Any>.asAnyPagingData(): PagingData<Any> {
        return this as PagingData<Any>
    }

    private data class PresentedItem(
        val item: Any?,
        val sourceIndex: Int,
    ) {
        val adapterItem: Any
            get() = item ?: PagingPlaceholder
    }
}
