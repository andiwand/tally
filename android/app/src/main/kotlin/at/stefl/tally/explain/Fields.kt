package at.stefl.tally.explain

/**
 * The notation of Wi-Fi and MECARD codes: "NAME:value;NAME:value;;", where a backslash keeps the
 * next character as it is.
 */
internal object Fields {
    fun read(payload: String, start: String): List<Pair<String, String>>? {
        if (!payload.startsWith(start, ignoreCase = true)) return null
        return split(payload.drop(start.length), ';').mapNotNull { field ->
            val colon = field.indexOf(':')
            if (colon < 0) null
            else field.take(colon).trim().uppercase() to unescape(field.drop(colon + 1))
        }
    }

    /** Splits at a character that has no backslash before it, and leaves the backslashes in. */
    fun split(text: String, separator: Char): List<String> {
        val parts = mutableListOf(StringBuilder())
        var isEscaped = false
        for (char in text) {
            if (char == separator && !isEscaped) parts.add(StringBuilder())
            else parts.last().append(char)
            isEscaped = char == '\\' && !isEscaped
        }
        return parts.map { it.toString() }
    }

    fun unescape(text: String, newlines: Boolean = false): String = buildString {
        var isEscaped = false
        for (char in text) {
            if (isEscaped) {
                append(if (newlines && char in "nN") '\n' else char)
                isEscaped = false
            } else if (char == '\\') {
                isEscaped = true
            } else {
                append(char)
            }
        }
    }
}

/** A line of a vCard or an iCalendar: "NAME;PARAMETER=x:value". */
internal class ContentLine(
    val name: String,
    private val parameters: List<String>,
    val raw: String,
) {
    val text: String
        get() = Fields.unescape(raw, newlines = true).trim()

    fun parameter(name: String): String? =
        parameters
            .firstOrNull { it.startsWith("$name=", ignoreCase = true) }
            ?.drop(name.length + 1)
            ?.trim('"')

    companion object {
        private const val QUOTED = "QUOTED-PRINTABLE"

        fun read(payload: String): List<ContentLine> {
            // A long line goes on in the next one, after a space.
            var text = payload.replace("\r\n", "\n").replace("\n ", "").replace("\n\t", "")
            if (text.contains(QUOTED, ignoreCase = true)) text = text.replace("=\n", "")
            return text.split('\n').mapNotNull(::readLine)
        }

        private fun readLine(line: String): ContentLine? {
            val colon = line.indexOf(':')
            if (colon < 0) return null
            val head = line.take(colon).split(';').filter { it.isNotEmpty() }
            // "item1.TEL" is TEL in a group.
            val name = head.firstOrNull()?.substringAfterLast('.') ?: return null
            var raw = line.drop(colon + 1)
            if (head.any { it.endsWith(QUOTED, ignoreCase = true) }) {
                val percent = raw.replace("%", "%25").replace(Regex("=([0-9A-Fa-f]{2})"), "%$1")
                raw = percent.percentDecoded() ?: raw
            }
            return ContentLine(name.uppercase(), head.drop(1), raw)
        }
    }
}
