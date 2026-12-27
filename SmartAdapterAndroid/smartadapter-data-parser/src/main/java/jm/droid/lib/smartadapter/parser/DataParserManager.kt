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

package jm.droid.lib.smartadapter.parser

class DataParserManager private constructor(
    private val parsers: Map<Int, DataParser<*>>,
) {
    fun parse(type: Int, data: Any): Any {
        return parse(type, data, null)
    }

    fun parse(payloads: List<DataPayload>): List<Any> {
        return payloads.mapIndexed { index, payload ->
            parse(payload.type, payload.data, index)
        }
    }

    private fun parse(type: Int, data: Any, payloadIndex: Int?): Any {
        val parser = parsers[type]
            ?: throw DataParseException(
                type = type,
                payloadIndex = payloadIndex,
                message = diagnosticMessage(type, payloadIndex, "No data parser is registered"),
            )
        return try {
            requireNotNull(parser.parse(data)) {
                "Parser ${parser.javaClass.name} returned null"
            }
        } catch (error: Exception) {
            throw DataParseException(
                type = type,
                payloadIndex = payloadIndex,
                message = diagnosticMessage(type, payloadIndex, "Unable to parse data"),
                cause = error,
            )
        }
    }

    private fun diagnosticMessage(type: Int, payloadIndex: Int?, message: String): String {
        val indexMessage = payloadIndex?.let { ", index:$it" }.orEmpty()
        return "$message for type:$type$indexMessage"
    }

    class Builder internal constructor() {
        private val parsers = mutableMapOf<Int, DataParser<*>>()

        fun register(type: Int, parser: DataParser<*>): Builder = apply {
            require(type > 0) { "Data parser type must be greater than 0: $type" }
            require(type !in parsers) { "A data parser is already registered for type:$type" }
            parsers[type] = parser
        }

        fun build(): DataParserManager = DataParserManager(parsers.toMap())
    }

    companion object {
        @JvmStatic
        fun builder(): Builder = Builder()
    }
}
