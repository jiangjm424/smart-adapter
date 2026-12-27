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

import jm.droid.lib.mock.server.core.IMockResponse
import jm.droid.lib.mock.server.core.MockResponseWrapper
import jm.droid.lib.mock.server.core.toBuffer
import jm.droid.lib.mock.server.corpus.ICorpus
import okio.Buffer

class Templates : IMockResponse {
    override fun generateResponse(params: Buffer, iCorpus: ICorpus): MockResponseWrapper {
        return MockResponseWrapper(
            buffer = TemplateResponseMock(
                templates = listOf(
                    DataPayloadMock(
                        type = 1,
                        data = mapOf("id" to 301, "text" to "SimpleItem parsed from server data"),
                    ),
                    DataPayloadMock(
                        type = 2,
                        data = mapOf(
                            "id" to 302,
                            "title" to "Second template type",
                            "description" to "The payload selected DemoFeatureParser.",
                        ),
                    ),
                    DataPayloadMock(
                        type = 1,
                        data = mapOf("id" to 303, "text" to "One response can mix model types"),
                    ),
                ),
            ).toBuffer(),
        )
    }
}

class InvalidTemplates : IMockResponse {
    override fun generateResponse(params: Buffer, iCorpus: ICorpus): MockResponseWrapper {
        return MockResponseWrapper(
            buffer = TemplateResponseMock(
                templates = listOf(
                    DataPayloadMock(
                        type = 999,
                        data = mapOf("message" to "No parser is registered for this type"),
                    ),
                ),
            ).toBuffer(),
        )
    }
}

private data class TemplateResponseMock(
    val templates: List<DataPayloadMock>,
)

private data class DataPayloadMock(
    val type: Int,
    val data: Map<String, Any>,
)
