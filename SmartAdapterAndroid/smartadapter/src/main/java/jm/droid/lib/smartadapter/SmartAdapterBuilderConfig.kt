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

import androidx.annotation.RestrictTo
import jm.droid.lib.smartadapter.core.DelegateManager
import jm.droid.lib.smartadapter.core.ItemViewDelegate

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
class SmartAdapterBuilderConfig internal constructor(
    internal val types: DelegateManager = DelegateManager(),
    internal var onCardEvent: ItemViewDelegate.OnCardEvent? = null,
    internal var stickyCardDelegate: Class<*>? = null,
    internal var emptyDelegateEnable: Boolean = false,
    internal var stableIds: Boolean = false,
) {
    internal fun copy(): SmartAdapterBuilderConfig {
        return SmartAdapterBuilderConfig(
            types = types.copy(),
            onCardEvent = onCardEvent,
            stickyCardDelegate = stickyCardDelegate,
            emptyDelegateEnable = emptyDelegateEnable,
            stableIds = stableIds,
        )
    }

    fun applyCardEvent() {
        onCardEvent?.let { listener ->
            types.iterator().forEach { it.delegate.mOnCardEvent = listener }
        }
    }

    fun delegateResolver(): SmartAdapterDelegateResolver = types

    fun stickyDelegateClass(): Class<*>? = stickyCardDelegate

    fun isEmptyDelegateEnabled(): Boolean = emptyDelegateEnable

    fun areStableIdsEnabled(): Boolean = stableIds
}
