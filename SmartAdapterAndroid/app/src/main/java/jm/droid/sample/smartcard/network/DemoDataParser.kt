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

package jm.droid.sample.smartcard.network

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import jm.droid.lib.model.DemoDataType
import jm.droid.lib.smartadapter.generated.registerGeneratedParsers
import jm.droid.lib.smartadapter.parser.DataParser
import jm.droid.lib.smartadapter.parser.DataParserManager
import jm.droid.lib.smartadapter.parser.SmartAdapterParser
import jm.droid.sample.smartcard.cards.DemoFeature
import jm.droid.sample.smartcard.cards.DemoFooter
import jm.droid.sample.smartcard.cards.DemoHeader
import jm.droid.sample.smartcard.cards.DemoSection

private val demoDataParser by lazy {
    DataParserManager.builder().registerGeneratedParsers().build()
}

fun TemplateResponse.parseDemoData(): List<Any> = demoDataParser.parse(templates)

private val demoMoshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

@SmartAdapterParser(DemoDataType.FEATURE)
object DemoFeatureParser : DataParser<DemoFeature> {
    private val adapter = demoMoshi.adapter(DemoFeature::class.java)

    override fun parse(data: Any): DemoFeature = requireNotNull(adapter.fromJsonValue(data))
}

@SmartAdapterParser(DemoDataType.SECTION)
object DemoSectionParser : DataParser<DemoSection> {
    private val adapter = demoMoshi.adapter(DemoSection::class.java)

    override fun parse(data: Any): DemoSection = requireNotNull(adapter.fromJsonValue(data))
}

@SmartAdapterParser(DemoDataType.HEADER)
object DemoHeaderParser : DataParser<DemoHeader> {
    private val adapter = demoMoshi.adapter(DemoHeader::class.java)

    override fun parse(data: Any): DemoHeader = requireNotNull(adapter.fromJsonValue(data))
}

@SmartAdapterParser(DemoDataType.FOOTER)
object DemoFooterParser : DataParser<DemoFooter> {
    private val adapter = demoMoshi.adapter(DemoFooter::class.java)

    override fun parse(data: Any): DemoFooter = requireNotNull(adapter.fromJsonValue(data))
}
