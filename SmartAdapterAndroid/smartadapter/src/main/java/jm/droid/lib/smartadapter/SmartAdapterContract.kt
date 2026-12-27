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

package jm.droid.lib.smartadapter

import androidx.recyclerview.widget.RecyclerView

interface SmartAdapterHost {
    val adapter: RecyclerView.Adapter<*>

    val data: List<Any>

    fun dataPositionOf(adapterPosition: Int): Int?

    fun adapterPositionOf(dataPosition: Int): Int? {
        if (dataPosition !in data.indices) return null
        return (0 until adapter.itemCount).firstOrNull {
            dataPositionOf(it) == dataPosition
        }
    }

    fun isStickItem(position: Int): Boolean
}

interface SmartAdapterItemMutations {
    fun canMoveData(item: Any, dataPosition: Int): Boolean = true

    fun canRemoveData(item: Any, dataPosition: Int): Boolean = true

    fun removeDataAt(pos: Int): Any?

    fun removeData(data: Any): Any?

    fun moveData(fromPosition: Int, toPosition: Int): Boolean
}

interface SmartAdapterSections {
    fun setHeaders(data: List<Any>)

    fun appendHeader(data: List<Any>, offset: Int)

    fun removeHeaderAt(pos: Int): Any?

    fun removeHeader(data: Any): Any?

    fun updateHeaderAt(pos: Int, data: Any)

    fun appendHeader(data: Any) = appendHeader(listOf(data), -1)

    fun appendHeader(data: List<Any>) = appendHeader(data, -1)

    fun setFooters(data: List<Any>)

    fun appendFooter(data: List<Any>, offset: Int)

    fun removeFooterAt(pos: Int): Any?

    fun removeFooter(data: Any): Any?

    fun updateFooterAt(pos: Int, data: Any)

    fun appendFooter(data: Any) = appendFooter(listOf(data), -1)

    fun appendFooter(data: List<Any>) = appendFooter(data, -1)
}

interface SmartAdapterMutableData : SmartAdapterItemMutations {
    fun setData(data: List<Any>)

    fun submitData(data: List<Any>, commitCallback: (() -> Unit)? = null)

    fun appendData(data: List<Any>, offset: Int)

    override fun removeDataAt(pos: Int): Any?

    override fun removeData(data: Any): Any?

    fun updateDataAt(pos: Int, data: Any)

    override fun moveData(fromPosition: Int, toPosition: Int): Boolean

    fun appendData(data: Any) = appendData(listOf(data), -1)

    fun appendData(data: List<Any>) = appendData(data, -1)
}
