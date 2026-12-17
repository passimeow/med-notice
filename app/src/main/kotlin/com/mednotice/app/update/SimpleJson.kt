package com.mednotice.app.update

/**
 * Minimal, dependency-free RFC 8259 JSON parser used for GitHub Releases API responses
 * so release parsing works identically on Android and local JVM unit tests.
 */
internal object SimpleJson {

  fun parseObject(json: String): Map<String, Any?>? {
    val value = parse(json)
    @Suppress("UNCHECKED_CAST")
    return value as? Map<String, Any?>
  }

  fun parse(json: String): Any? {
    val parser = Parser(json)
    val result = parser.parseValue()
    parser.skipWhitespace()
    if (!parser.isAtEnd()) {
      throw IllegalArgumentException("Unexpected trailing JSON content at index ${parser.index}")
    }
    return result
  }

  private class Parser(private val text: String) {
    var index: Int = 0

    fun isAtEnd(): Boolean = index >= text.length

    fun skipWhitespace() {
      while (!isAtEnd() && text[index].isJsonWhitespace()) {
        index++
      }
    }

    fun parseValue(): Any? {
      skipWhitespace()
      if (isAtEnd()) throw IllegalArgumentException("Unexpected end of JSON")
      return when (val ch = text[index]) {
        '{' -> parseObject()
        '[' -> parseArray()
        '"' -> parseString()
        't' -> parseLiteral("true", true)
        'f' -> parseLiteral("false", false)
        'n' -> parseLiteral("null", null)
        '-', in '0'..'9' -> parseNumber()
        else -> throw IllegalArgumentException("Unexpected character '$ch' at index $index")
      }
    }

    private fun parseObject(): Map<String, Any?> {
      expect('{')
      val map = LinkedHashMap<String, Any?>()
      skipWhitespace()
      if (peek() == '}') {
        index++
        return map
      }
      while (true) {
        skipWhitespace()
        val key = parseString()
        skipWhitespace()
        expect(':')
        val value = parseValue()
        map[key] = value
        skipWhitespace()
        when (peek()) {
          ',' -> index++
          '}' -> {
            index++
            return map
          }
          else -> throw IllegalArgumentException("Expected ',' or '}' at index $index")
        }
      }
    }

    private fun parseArray(): List<Any?> {
      expect('[')
      val list = ArrayList<Any?>()
      skipWhitespace()
      if (peek() == ']') {
        index++
        return list
      }
      while (true) {
        list.add(parseValue())
        skipWhitespace()
        when (peek()) {
          ',' -> index++
          ']' -> {
            index++
            return list
          }
          else -> throw IllegalArgumentException("Expected ',' or ']' at index $index")
        }
      }
    }

    private fun parseString(): String {
      expect('"')
      val sb = StringBuilder()
      while (!isAtEnd()) {
        val ch = text[index++]
        when (ch) {
          '"' -> return sb.toString()
          '\\' -> {
            if (isAtEnd()) throw IllegalArgumentException("Unterminated escape sequence")
            when (val esc = text[index++]) {
              '"' -> sb.append('"')
              '\\' -> sb.append('\\')
              '/' -> sb.append('/')
              'b' -> sb.append('\b')
              'f' -> sb.append('\u000C')
              'n' -> sb.append('\n')
              'r' -> sb.append('\r')
              't' -> sb.append('\t')
              'u' -> {
                if (index + 4 > text.length) {
                  throw IllegalArgumentException("Incomplete unicode escape at index $index")
                }
                val hex = text.substring(index, index + 4)
                val codePoint = hex.toIntOrNull(16)
                  ?: throw IllegalArgumentException("Invalid unicode escape \\u$hex")
                sb.append(codePoint.toChar())
                index += 4
              }
              else -> throw IllegalArgumentException("Invalid escape '\\$esc' at index ${index - 1}")
            }
          }
          else -> sb.append(ch)
        }
      }
      throw IllegalArgumentException("Unterminated JSON string")
    }

    private fun parseNumber(): Number {
      val start = index
      if (peek() == '-') index++
      if (isAtEnd() || text[index] !in '0'..'9') {
        throw IllegalArgumentException("Invalid number at index $start")
      }
      if (text[index] == '0') {
        index++
      } else {
        while (!isAtEnd() && text[index] in '0'..'9') index++
      }
      var isDecimal = false
      if (peek() == '.') {
        isDecimal = true
        index++
        if (isAtEnd() || text[index] !in '0'..'9') {
          throw IllegalArgumentException("Invalid fraction in number at index $start")
        }
        while (!isAtEnd() && text[index] in '0'..'9') index++
      }
      if (peek() == 'e' || peek() == 'E') {
        isDecimal = true
        index++
        if (peek() == '+' || peek() == '-') index++
        if (isAtEnd() || text[index] !in '0'..'9') {
          throw IllegalArgumentException("Invalid exponent in number at index $start")
        }
        while (!isAtEnd() && text[index] in '0'..'9') index++
      }
      val raw = text.substring(start, index)
      return if (isDecimal) {
        raw.toDouble()
      } else {
        raw.toLongOrNull() ?: raw.toDouble()
      }
    }

    private fun <T> parseLiteral(expected: String, result: T): T {
      if (!text.startsWith(expected, startIndex = index)) {
        throw IllegalArgumentException("Expected '$expected' at index $index")
      }
      index += expected.length
      return result
    }

    private fun expect(expected: Char) {
      if (isAtEnd() || text[index] != expected) {
        throw IllegalArgumentException("Expected '$expected' at index $index")
      }
      index++
    }

    private fun peek(): Char? = if (isAtEnd()) null else text[index]

    private fun Char.isJsonWhitespace(): Boolean =
      this == ' ' || this == '\n' || this == '\r' || this == '\t'
  }
}
