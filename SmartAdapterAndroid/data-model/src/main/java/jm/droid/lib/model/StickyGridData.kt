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

object StickyGridDataType {
    const val HEADER = 301
    const val SECTION = 302
    const val PRODUCT = 303
    const val FOOTER = 304
}

data class GridPageHeader(
    val id: Int,
    val title: String,
    val subtitle: String,
)

data class GridSection(
    val id: Int,
    val title: String,
)

data class GridProduct(
    val id: Int,
    val title: String,
    val price: String,
)

data class GridPageFooter(
    val id: Int,
    val text: String,
)
