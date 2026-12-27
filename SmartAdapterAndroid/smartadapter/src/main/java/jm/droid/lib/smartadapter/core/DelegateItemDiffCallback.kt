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

package jm.droid.lib.smartadapter.core

import androidx.recyclerview.widget.DiffUtil
import jm.droid.lib.smartadapter.SmartAdapterDelegateResolver

internal class DelegateItemDiffCallback(
    private val types: SmartAdapterDelegateResolver,
) : DiffUtil.ItemCallback<Any>() {
    override fun areItemsTheSame(oldItem: Any, newItem: Any): Boolean {
        val oldType = types.firstIndexOf(oldItem.javaClass)
        val newType = types.firstIndexOf(newItem.javaClass)
        if (oldType == -1 || oldType != newType) return false
        return types.delegateAt(oldType).areItemsTheSame(oldItem, newItem)
    }

    override fun areContentsTheSame(oldItem: Any, newItem: Any): Boolean {
        val type = types.firstIndexOf(oldItem.javaClass)
        if (type == -1) return false
        return types.delegateAt(type).areContentsTheSame(oldItem, newItem)
    }

    override fun getChangePayload(oldItem: Any, newItem: Any): Any? {
        val type = types.firstIndexOf(oldItem.javaClass)
        if (type == -1) return null
        return types.delegateAt(type).getChangePayload(oldItem, newItem)
    }
}
