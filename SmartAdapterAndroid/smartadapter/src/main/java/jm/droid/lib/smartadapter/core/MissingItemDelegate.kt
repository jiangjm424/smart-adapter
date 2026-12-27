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

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

internal class MissingItemDelegate(
    private val onMissingDelegate: (Int, Any) -> Unit,
) : ItemViewDelegate<Any, RecyclerView.ViewHolder>() {
    override fun onCreateViewHolder(context: Context, parent: ViewGroup): RecyclerView.ViewHolder {
        val view = View(context).apply {
            layoutParams = RecyclerView.LayoutParams(0, 0)
        }
        return object : RecyclerView.ViewHolder(view) {}
    }

    override fun onConfigViewHolder(holder: RecyclerView.ViewHolder) = Unit

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, pos: Int, item: Any) {
        onMissingDelegate(pos, item)
    }
}
