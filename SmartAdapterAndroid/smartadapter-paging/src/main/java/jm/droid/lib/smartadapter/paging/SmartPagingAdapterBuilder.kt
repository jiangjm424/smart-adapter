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

package jm.droid.lib.smartadapter.paging

import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.SmartAdapterBuilder
import jm.droid.lib.smartadapter.SmartAdapterBuilderConfig
import jm.droid.lib.smartadapter.core.ItemViewDelegate
import jm.droid.lib.smartadapter.paging.internal.SmartPagingAdapterImpl

class SmartPagingAdapterBuilder internal constructor(
    config: SmartAdapterBuilderConfig,
) : SmartAdapterBuilder<SmartPagingAdapterBuilder>(config) {
    private var mutationHandler: SmartPagingMutationHandler? = null

    fun mutationHandler(handler: SmartPagingMutationHandler) = apply {
        mutationHandler = handler
    }

    fun placeholder(
        delegate: ItemViewDelegate<PagingPlaceholder, *>,
    ): SmartPagingAdapterBuilder {
        return register(PagingPlaceholder::class.java, delegate)
    }

    fun build(): ISmartPagingAdapter {
        require(!config.areStableIdsEnabled()) {
            "Stable IDs are not supported when paging is enabled."
        }
        require(!config.isEmptyDelegateEnabled()) {
            "emptyDelegate is not supported when paging is enabled. " +
                "Use loadStateFlow for empty state."
        }
        config.applyCardEvent()
        return SmartPagingAdapterImpl(
            config.delegateResolver(),
            config.stickyDelegateClass(),
            mutationHandler,
        )
    }
}

fun ISmartAdapter.Builder.pagingEnable(): SmartPagingAdapterBuilder {
    return SmartPagingAdapterBuilder(extensionConfig())
}
