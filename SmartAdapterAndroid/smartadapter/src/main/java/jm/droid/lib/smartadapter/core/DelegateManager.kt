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

import android.util.Log
import androidx.recyclerview.widget.RecyclerView
import jm.droid.lib.smartadapter.SmartAdapterDelegateResolver

internal class DelegateManager(
    private val initialCapacity: Int = 0,
    private val types: MutableList<Type<*>> = ArrayList(initialCapacity),
) : Types, SmartAdapterDelegateResolver {

    internal var onMissingDelegate: ((Int, Any) -> Unit)? = null

    private val missingDelegate = MissingItemDelegate { position, item ->
        val listener = onMissingDelegate
        if (listener != null) {
            listener(position, item)
        } else {
            Log.e(
                "SmartAdapter",
                "No delegate registered for ${item.javaClass.name} at position $position. " +
                    "Registered types: ${registeredClassNames().ifEmpty { "none" }}",
            )
        }
    }

    override val size: Int get() = types.size

    override fun <T : Any> register(type: Type<T>) {
        types.add(type)
    }

    override fun unregister(clazz: Class<*>): Boolean {
        return types.removeAll { it.clazz == clazz }
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T : Any> getType(index: Int): Type<T> = types[index] as Type<T>

    override fun firstIndexOf(clazz: Class<*>): Int {
        val index = types.indexOfFirst { it.clazz == clazz }
        if (index != -1) {
            return index
        }
        return types.indexOfFirst { it.clazz.isAssignableFrom(clazz) }
    }

    override fun iterator(): Iterator<Type<*>> {
        return types.iterator()
    }

    @Suppress("UNCHECKED_CAST")
    override fun delegateAt(index: Int): ItemViewDelegate<Any, RecyclerView.ViewHolder> {
        if (index == -1) return missingDelegate
        return getType<Any>(index).delegate as ItemViewDelegate<Any, RecyclerView.ViewHolder>
    }

    fun copy(): DelegateManager = DelegateManager(types = ArrayList(types)).also {
        it.onMissingDelegate = onMissingDelegate
    }

    override fun registeredClassNames(): String = types.joinToString { it.clazz.name }

    override fun diffCallback() = DelegateItemDiffCallback(this)
}
