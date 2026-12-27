package jm.droid.lib.smartadapter.compose.parser

fun interface SmartComposeDataParser<T : Any> {
    fun parse(data: Any): T
}

data class SmartComposeDataPayload(
    val type: Int,
    val data: Any,
)

class SmartComposeDataParseException(
    val type: Int,
    val payloadIndex: Int?,
    message: String,
    cause: Throwable? = null,
) : IllegalArgumentException(message, cause)

class SmartComposeDataParserRegistry private constructor(
    private val parsers: Map<Int, SmartComposeDataParser<*>>,
) {
    fun parse(type: Int, data: Any): Any = parse(type, data, payloadIndex = null)

    fun parse(payloads: List<SmartComposeDataPayload>): List<Any> {
        return payloads.mapIndexed { index, payload ->
            parse(payload.type, payload.data, payloadIndex = index)
        }
    }

    private fun parse(type: Int, data: Any, payloadIndex: Int?): Any {
        val parser = parsers[type] ?: throw SmartComposeDataParseException(
            type = type,
            payloadIndex = payloadIndex,
            message = diagnosticMessage(type, payloadIndex, "No data parser is registered"),
        )
        return try {
            parser.parse(data)
        } catch (error: Exception) {
            if (error is SmartComposeDataParseException) throw error
            throw SmartComposeDataParseException(
                type = type,
                payloadIndex = payloadIndex,
                message = diagnosticMessage(type, payloadIndex, "Unable to parse data"),
                cause = error,
            )
        }
    }

    private fun diagnosticMessage(type: Int, payloadIndex: Int?, message: String): String {
        val index = payloadIndex?.let { ", index:$it" }.orEmpty()
        return "$message for type:$type$index"
    }

    class Builder {
        private val parsers = mutableMapOf<Int, SmartComposeDataParser<*>>()

        fun register(type: Int, parser: SmartComposeDataParser<*>): Builder = apply {
            require(type > 0) { "Data parser type must be greater than 0: $type" }
            require(type !in parsers) { "A data parser is already registered for type:$type" }
            parsers[type] = parser
        }

        fun build(): SmartComposeDataParserRegistry {
            return SmartComposeDataParserRegistry(parsers.toMap())
        }
    }
}

fun smartComposeDataParserRegistry(
    block: SmartComposeDataParserRegistry.Builder.() -> Unit,
): SmartComposeDataParserRegistry {
    return SmartComposeDataParserRegistry.Builder().apply(block).build()
}
