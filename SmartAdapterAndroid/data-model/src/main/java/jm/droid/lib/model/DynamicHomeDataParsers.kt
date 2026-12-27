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

private val dynamicHomeMoshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

@SmartAdapterParser(ScenarioDataType.HOME_HERO)
object HomeHeroParser : DataParser<HomeHero> {
    private val adapter = dynamicHomeMoshi.adapter(HomeHero::class.java)

    override fun parse(data: Any): HomeHero = requireNotNull(adapter.fromJsonValue(data))
}

@SmartAdapterParser(ScenarioDataType.HOME_NOTICE)
object HomeNoticeParser : DataParser<HomeNotice> {
    private val adapter = dynamicHomeMoshi.adapter(HomeNotice::class.java)

    override fun parse(data: Any): HomeNotice = requireNotNull(adapter.fromJsonValue(data))
}

@SmartAdapterParser(ScenarioDataType.HOME_ARTICLE)
object HomeArticleParser : DataParser<HomeArticle> {
    private val adapter = dynamicHomeMoshi.adapter(HomeArticle::class.java)

    override fun parse(data: Any): HomeArticle = requireNotNull(adapter.fromJsonValue(data))
}
