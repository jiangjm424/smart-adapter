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

package jm.droid.lib.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import jm.droid.lib.smartadapter.parser.DataParser
import jm.droid.lib.smartadapter.parser.SmartAdapterParser

private val batchManagementMoshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

@SmartAdapterParser(BatchManagementDataType.ITEM)
object ManagedItemParser : DataParser<ManagedItem> {
    private val adapter = batchManagementMoshi.adapter(ManagedItem::class.java)

    override fun parse(data: Any): ManagedItem = requireNotNull(adapter.fromJsonValue(data))
}
