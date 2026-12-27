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

object DemoDataType {
    const val SIMPLE_ITEM = 1
    const val FEATURE = 2
    const val SECTION = 3
    const val HEADER = 5
    const val FOOTER = 6
    const val TREE_NODE = 7
}

data class DemoTreeNode(
    val key: Int,
    val text: String,
    val children: List<DemoTreeNode> = emptyList(),
)
