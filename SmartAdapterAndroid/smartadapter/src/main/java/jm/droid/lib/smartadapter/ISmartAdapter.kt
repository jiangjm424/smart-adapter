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

package jm.droid.lib.smartadapter

import android.content.Context
import androidx.annotation.RestrictTo
import jm.droid.lib.smartadapter.core.ItemViewDelegate
import jm.droid.lib.smartadapter.core.SmartAdapterImpl
import jm.droid.lib.smartadapter.model.EmptyDataModel

interface ISmartAdapter : SmartAdapterHost, SmartAdapterSections, SmartAdapterMutableData {
    class Builder private constructor(private val context: Context) :
        SmartAdapterBuilder<Builder>(SmartAdapterBuilderConfig()) {

        companion object {
            @JvmStatic
            fun with(context: Context): Builder = Builder(context)
        }

        fun emptyDelegate(delegate: ItemViewDelegate<EmptyDataModel, *>) = apply {
            emptyDelegate(EmptyDataModel::class.java, delegate)
        }

        fun emptyDelegate(
            clazz: Class<EmptyDataModel>,
            delegate: ItemViewDelegate<EmptyDataModel, *>,
        ) = apply {
            config.emptyDelegateEnable = true
            register(clazz, delegate)
        }

        fun stableIds(enabled: Boolean = true) = apply {
            config.stableIds = enabled
        }

        @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
        fun extensionConfig(): SmartAdapterBuilderConfig = config.copy()

        fun build(): ISmartAdapter {
            config.applyCardEvent()
            return SmartAdapterImpl(
                config.types,
                config.stickyCardDelegate,
                config.emptyDelegateEnable,
                config.stableIds,
            )
        }
    }
}
