/*
 * Copyright 2023 The Jmdroid Project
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

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import jm.droid.lib.smartadapter.core.ViewBindingDelegate
import jm.droid.lib.smartadapter.databinding.EmptyCardLayoutBinding
import jm.droid.lib.smartadapter.model.EmptyDataModel

class EmptyCard : ViewBindingDelegate<EmptyDataModel, EmptyCardLayoutBinding>() {
    override fun onCreateViewBinding(context: Context, parent: ViewGroup): EmptyCardLayoutBinding {
        return EmptyCardLayoutBinding.inflate(LayoutInflater.from(context), parent, false)
    }

    /**
     * 创建的时候对view进行一些初始化操作，比如点击事件，recycle view的初始化等操作
     */
    override fun onConfigViewHolder(holder: Holder<EmptyCardLayoutBinding>) {
//        holder.itemView.setOnClickListener {
//            val item = holder.data as? EmptyDataModel
//        }
    }

    override fun onBindItem(view: EmptyCardLayoutBinding, pos: Int, item: EmptyDataModel) {
    }
}
