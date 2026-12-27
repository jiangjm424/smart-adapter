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

package jm.droid.lib.servermock

import com.google.gson.Gson
import jm.droid.lib.mock.server.core.IMockResponse
import jm.droid.lib.mock.server.core.MockResponseWrapper
import jm.droid.lib.mock.server.core.toBuffer
import jm.droid.lib.mock.server.corpus.ICorpus
import jm.droid.lib.model.DemoDataType
import okio.Buffer
import java.util.concurrent.atomic.AtomicBoolean

private val failFirstPagingAppend = AtomicBoolean(true)

class DemoCore : DemoResponse(corePayloads())

class DemoDiff : DemoResponse(simpleItems(1..5, "Stable item"))

class DemoPaging : IMockResponse {
    override fun generateResponse(params: Buffer, iCorpus: ICorpus): MockResponseWrapper {
        val request = Gson().fromJson(params.readUtf8(), PagingRequestMock::class.java)
        if (request.offset > 0 && failFirstPagingAppend.compareAndSet(true, false)) {
            return MockResponseWrapper(httpCode = 503, buffer = "Mocked append failure".toBuffer())
        }
        val payloads = pagingPayloads()
        val start = request.offset.coerceIn(0, payloads.size)
        val end = (start + request.limit.coerceAtLeast(1)).coerceAtMost(payloads.size)
        return MockResponseWrapper(
            buffer = DemoResponseMock(payloads.subList(start, end)).toBuffer(),
        )
    }
}

class DemoHeaderFooter : DemoResponse(headerFooterPayloads())

class DemoStates : DemoResponse(
    listOf(header(0, "Header remains visible")) +
        simpleItems(1..5, "Content item") +
        footer(0, "Footer remains visible"),
)

class DemoStatesFailure : IMockResponse {
    override fun generateResponse(params: Buffer, iCorpus: ICorpus): MockResponseWrapper {
        return MockResponseWrapper(httpCode = 503, buffer = "Mocked request failure".toBuffer())
    }
}

class DemoInteraction : DemoResponse(
    listOf(header(0, "Header: gestures disabled")) +
        (1..12).map { id ->
            val suffix = if (id % 4 == 0) " · locked" else " · drag or swipe"
            simpleItem(id, "Item #$id$suffix")
        } +
        footer(0, "Footer: gestures disabled"),
)

class DemoTree : DemoResponse(treePayloads())

class DemoShowcases : DemoResponse(
    (1..18).map { id ->
        val text = "Server item #$id${" · detail".repeat(id % 3)}"
        payload(DemoDataType.SIMPLE_ITEM, mapOf("id" to id, "text" to text))
    },
)

open class DemoResponse(private val payloads: List<DemoPayloadMock>) : IMockResponse {
    override fun generateResponse(params: Buffer, iCorpus: ICorpus): MockResponseWrapper {
        return MockResponseWrapper(buffer = DemoResponseMock(payloads).toBuffer())
    }
}

private fun corePayloads(): List<DemoPayloadMock> {
    return listOf(
        section(1, "KSP registered delegates"),
        feature(1, "Multiple types", "Each model class selects its own delegate."),
        feature(2, "Stable IDs", "IDs stay unique across every registered type."),
        section(2, "Grid span lookup"),
        simpleItem(1, "Tap: Simple item A"),
        simpleItem(2, "Tap: Simple item B"),
        feature(3, "Half width", "Regular cards consume one of two spans."),
        feature(4, "Full width section", "Section delegates consume every span."),
        section(3, "Sticky data type"),
        simpleItem(3, "Scroll the section to the top"),
        simpleItem(4, "Only DemoSection is sticky"),
        feature(5, "Typed events", "Simple items emit DemoCardEvent.ItemClicked."),
        feature(6, "ViewBinding", "Delegates own strongly typed item bindings."),
    )
}

private fun pagingPayloads(): List<DemoPayloadMock> {
    return buildList {
        repeat(5) { sectionIndex ->
            add(section(sectionIndex, "Paged section ${sectionIndex + 1}"))
            repeat(10) { row ->
                val id = sectionIndex * 10 + row
                add(simpleItem(id, "Paged item ${id + 1}"))
            }
        }
    }
}

private fun headerFooterPayloads(): List<DemoPayloadMock> {
    return buildList {
        add(header(1, "Header #1"))
        repeat(3) { section ->
            add(section(section, "Sticky section ${section + 1}"))
            repeat(4) { row ->
                val id = section * 10 + row
                add(simpleItem(id, "Body item ${section + 1}.${row + 1}"))
            }
        }
        add(footer(1, "Footer #1"))
    }
}

private fun treePayloads(): List<DemoPayloadMock> {
    return listOf(
        treeNode(
            key = 100,
            text = "Tap to toggle: SmartAdapter",
            children = listOf(
                treeNodeData(101, "  Core adapter"),
                treeNodeData(102, "  Interaction extension"),
                treeNodeData(
                    key = 103,
                    text = "  Tap to toggle: Data extensions",
                    children = listOf(
                        treeNodeData(104, "    Tree controller"),
                        treeNodeData(105, "    Server templates"),
                        treeNodeData(
                            key = 106,
                            text = "    Tap to toggle: Code generation",
                            children = listOf(treeNodeData(107, "      KSP registry")),
                        ),
                    ),
                ),
            ),
        ),
        treeNode(
            key = 200,
            text = "Tap to toggle: Host application",
            children = listOf(
                treeNodeData(201, "  Activity / Fragment"),
                treeNodeData(202, "  RecyclerView"),
            ),
        ),
    )
}

private fun simpleItems(range: IntRange, label: String): List<DemoPayloadMock> {
    return range.map { id -> simpleItem(id, "$label #$id") }
}

private fun simpleItem(id: Int, text: String): DemoPayloadMock {
    return payload(DemoDataType.SIMPLE_ITEM, mapOf("id" to id, "text" to text))
}

private fun feature(id: Int, title: String, description: String): DemoPayloadMock {
    return payload(
        DemoDataType.FEATURE,
        mapOf("id" to id, "title" to title, "description" to description),
    )
}

private fun section(id: Int, title: String): DemoPayloadMock {
    return payload(DemoDataType.SECTION, mapOf("id" to id, "title" to title))
}

private fun header(id: Int, title: String): DemoPayloadMock {
    return payload(DemoDataType.HEADER, mapOf("id" to id, "title" to title))
}

private fun footer(id: Int, title: String): DemoPayloadMock {
    return payload(DemoDataType.FOOTER, mapOf("id" to id, "title" to title))
}

private fun treeNode(
    key: Int,
    text: String,
    children: List<Map<String, Any>> = emptyList(),
): DemoPayloadMock {
    return payload(DemoDataType.TREE_NODE, treeNodeData(key, text, children))
}

private fun treeNodeData(
    key: Int,
    text: String,
    children: List<Map<String, Any>> = emptyList(),
): Map<String, Any> {
    return mapOf(
        "key" to key,
        "text" to text,
        "children" to children,
    )
}

private fun payload(type: Int, data: Any): DemoPayloadMock = DemoPayloadMock(type, data)

private data class DemoResponseMock(
    val templates: List<DemoPayloadMock>,
)

private data class PagingRequestMock(
    val offset: Int,
    val limit: Int,
)

data class DemoPayloadMock(
    val type: Int,
    val data: Any,
)
