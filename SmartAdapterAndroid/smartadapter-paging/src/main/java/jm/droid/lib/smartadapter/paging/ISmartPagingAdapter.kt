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

import androidx.lifecycle.Lifecycle
import androidx.paging.CombinedLoadStates
import androidx.paging.PagingData
import jm.droid.lib.smartadapter.SmartAdapterHost
import jm.droid.lib.smartadapter.SmartAdapterItemMutations
import jm.droid.lib.smartadapter.SmartAdapterSections
import kotlinx.coroutines.flow.Flow

interface ISmartPagingAdapter : SmartAdapterHost, SmartAdapterItemMutations, SmartAdapterSections {
    val loadStateFlow: Flow<CombinedLoadStates>

    val onPagesUpdatedFlow: Flow<Unit>

    suspend fun submitData(data: PagingData<out Any>)

    fun submitData(lifecycle: Lifecycle, data: PagingData<out Any>)

    fun refresh()

    fun retry()

    fun peek(dataPosition: Int): Any?
}
