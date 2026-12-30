package id.streakwick.app.data.backup

class JsonParseException(message: String) : IllegalArgumentException(message)

/**
 * Minimal RFC 8259 JSON parser and serializer in pure Kotlin so backup logic and asset
 * seed loading run identically on Android and local JVM unit tests without extra libraries.
 */
object SimpleJson {

    fun parse(input: String): Any? {
        val parser = Parser(input)
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.isAtEnd()) {
            throw JsonParseException("Unexpected trailing character at index ${parser.index}")
        }
        return value
    }

    fun parseObject(input: String): Map<String, Any?> {
        val parsed = parse(input) as? Map<*, *>
            ?: throw JsonParseException("Expected JSON object at root")
        return parsed.entries.associate { (k, v) -> k.toString() to v }
    }

    fun parseStringArray(input: String): List<String> {
        val parsed = parse(input) as? List<*>
            ?: throw JsonParseException("Expected JSON array at root")
        return parsed.map { item ->
            item as? String ?: throw JsonParseException("Expected string element in JSON array")
        }
    }

    fun stringify(value: Any?, prettyIndent: Int = 2): String {
        val sb = StringBuilder()
        writeValue(sb, value, indentStep = prettyIndent, depth = 0)
        return sb.toString()
    }

    private fun writeValue(sb: StringBuilder, value: Any?, indentStep: Int, depth: Int) {
        when (value) {
            null -> sb.append("null")
            is Boolean -> sb.append(if (value) "true" else "false")
            is Number -> sb.append(value.toString())
            is String -> writeString(sb, value)
            is List<*> -> writeArray(sb, value, indentStep, depth)
            is Map<*, *> -> writeObject(sb, value, indentStep, depth)
            else -> throw IllegalArgumentException("Unsupported JSON value type: ${value::class.java.simpleName}")
        }
    }

    private fun writeArray(sb: StringBuilder, list: List<*>, indentStep: Int, depth: Int) {
        if (list.isEmpty()) {
            sb.append("[]")
            return
        }
        sb.append('[')
        list.forEachIndexed { idx, item ->
            if (idx > 0) sb.append(',')
            if (indentStep > 0) {
                sb.append('\n')
                appendSpaces(sb, (depth + 1) * indentStep)
            }
            writeValue(sb, item, indentStep, depth + 1)
        }
        if (indentStep > 0) {
            sb.append('\n')
            appendSpaces(sb, depth * indentStep)
        }
        sb.append(']')
    }

    private fun writeObject(sb: StringBuilder, map: Map<*, *>, indentStep: Int, depth: Int) {
        if (map.isEmpty()) {
            sb.append("{}")
            return
        }
        sb.append('{')
        var first = true
        for ((k, v) in map) {
            if (!first) sb.append(',')
            first = false
            if (indentStep > 0) {
                sb.append('\n')
                appendSpaces(sb, (depth + 1) * indentStep)
            }
            writeString(sb, k.toString())
            sb.append(if (indentStep > 0) ": " else ":")
            writeValue(sb, v, indentStep, depth + 1)
        }
        if (indentStep > 0) {
            sb.append('\n')
            appendSpaces(sb, depth * indentStep)
        }
        sb.append('}')
    }

    private fun writeString(sb: StringBuilder, value: String) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u%04x".format(ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }

    private fun appendSpaces(sb: StringBuilder, count: Int) {
        repeat(count) { sb.append(' ') }
    }

    private class Parser(private val src: String) {
        var index: Int = 0
            private set

        fun isAtEnd(): Boolean = index >= src.length

        fun skipWhitespace() {
            while (!isAtEnd() && src[index].isJsonWhitespace()) {
                index++
            }
        }

        fun parseValue(): Any? {
            skipWhitespace()
            if (isAtEnd()) throw JsonParseException("Unexpected end of JSON")
            return when (val ch = src[index]) {
                '{' -> parseObjectInternal()
                '[' -> parseArrayInternal()
                '"' -> parseStringInternal()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumberInternal()
                else -> throw JsonParseException("Unexpected character '$ch' at index $index")
            }
        }

        private fun parseObjectInternal(): Map<String, Any?> {
            expect('{')
            skipWhitespace()
            val result = LinkedHashMap<String, Any?>()
            if (peek() == '}') {
                index++
                return result
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') {
                    throw JsonParseException("Expected object key string at index $index")
                }
                val key = parseStringInternal()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                result[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    '}' -> {
                        index++
                        return result
                    }
                    else -> throw JsonParseException("Expected ',' or '}' at index $index")
                }
            }
        }

        private fun parseArrayInternal(): List<Any?> {
            expect('[')
            skipWhitespace()
            val result = ArrayList<Any?>()
            if (peek() == ']') {
                index++
                return result
            }
            while (true) {
                result.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    ']' -> {
                        index++
                        return result
                    }
                    else -> throw JsonParseException("Expected ',' or ']' at index $index")
                }
            }
        }

        private fun parseStringInternal(): String {
            expect('"')
            val sb = StringBuilder()
            while (!isAtEnd()) {
                val ch = src[index++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (isAtEnd()) throw JsonParseException("Unterminated escape sequence")
                        when (val esc = src[index++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (index + 4 > src.length) {
                                    throw JsonParseException("Incomplete unicode escape at index $index")
                                }
                                val hex = src.substring(index, index + 4)
                                val codePoint = hex.toIntOrNull(16)
                                    ?: throw JsonParseException("Invalid unicode escape '\\u$hex'")
                                sb.append(codePoint.toChar())
                                index += 4
                            }
                            else -> throw JsonParseException("Invalid escape '\\$esc'")
                        }
                    }
                    else -> {
                        if (ch.code < 0x20) {
                            throw JsonParseException("Unescaped control character in string at index ${index - 1}")
                        }
                        sb.append(ch)
                    }
                }
            }
            throw JsonParseException("Unterminated string literal")
        }

        private fun parseNumberInternal(): Number {
            val start = index
            if (peek() == '-') index++
            if (isAtEnd() || src[index] !in '0'..'9') {
                throw JsonParseException("Invalid number at index $start")
            }
            if (src[index] == '0') {
                index++
            } else {
                while (!isAtEnd() && src[index] in '0'..'9') index++
            }
            var isFloating = false
            if (peek() == '.') {
                isFloating = true
                index++
                if (isAtEnd() || src[index] !in '0'..'9') {
                    throw JsonParseException("Invalid fractional number at index $start")
                }
                while (!isAtEnd() && src[index] in '0'..'9') index++
            }
            if (peek() == 'e' || peek() == 'E') {
                isFloating = true
                index++
                if (peek() == '+' || peek() == '-') index++
                if (isAtEnd() || src[index] !in '0'..'9') {
                    throw JsonParseException("Invalid exponent at index $start")
                }
                while (!isAtEnd() && src[index] in '0'..'9') index++
            }
            val token = src.substring(start, index)
            return if (isFloating) {
                token.toDoubleOrNull() ?: throw JsonParseException("Invalid float '$token'")
            } else {
                token.toLongOrNull() ?: throw JsonParseException("Invalid integer '$token'")
            }
        }

        private fun <T> parseLiteral(literal: String, value: T): T {
            if (!src.startsWith(literal, index)) {
                throw JsonParseException("Expected '$literal' at index $index")
            }
            index += literal.length
            return value
        }

        private fun peek(): Char? = if (isAtEnd()) null else src[index]

        private fun expect(expected: Char) {
            if (isAtEnd() || src[index] != expected) {
                throw JsonParseException("Expected '$expected' at index $index")
            }
            index++
        }

        private fun Char.isJsonWhitespace(): Boolean =
            this == ' ' || this == '\t' || this == '\n' || this == '\r'
    }
}
