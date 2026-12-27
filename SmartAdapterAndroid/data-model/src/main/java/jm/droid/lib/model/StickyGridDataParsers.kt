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

private val stickyGridMoshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

@SmartAdapterParser(StickyGridDataType.HEADER)
object GridPageHeaderParser : DataParser<GridPageHeader> {
    private val adapter = stickyGridMoshi.adapter(GridPageHeader::class.java)

    override fun parse(data: Any): GridPageHeader = requireNotNull(adapter.fromJsonValue(data))
}

@SmartAdapterParser(StickyGridDataType.SECTION)
object GridSectionParser : DataParser<GridSection> {
    private val adapter = stickyGridMoshi.adapter(GridSection::class.java)

    override fun parse(data: Any): GridSection = requireNotNull(adapter.fromJsonValue(data))
}

@SmartAdapterParser(StickyGridDataType.PRODUCT)
object GridProductParser : DataParser<GridProduct> {
    private val adapter = stickyGridMoshi.adapter(GridProduct::class.java)

    override fun parse(data: Any): GridProduct = requireNotNull(adapter.fromJsonValue(data))
}

@SmartAdapterParser(StickyGridDataType.FOOTER)
object GridPageFooterParser : DataParser<GridPageFooter> {
    private val adapter = stickyGridMoshi.adapter(GridPageFooter::class.java)

    override fun parse(data: Any): GridPageFooter = requireNotNull(adapter.fromJsonValue(data))
}
