package at.stefl.tally.explain

/**
 * The fields of a GS1 code: a number says what follows, such as 17 for the expiry date. A field of
 * free length ends with a separator, which scanners report as the control character 29.
 */
object Gs1 {
    const val SEPARATOR = '\u001D'
    private val printed = Regex("""\(([0-9]{2,4})\)([^()]+)""")

    /** Null unless the whole text consists of known fields. */
    fun read(payload: String): Map<String, String>? {
        // Some scanners put the kind of code in front, such as "]d2".
        val text = if (payload.startsWith("]")) payload.drop(3) else payload
        if (text.startsWith("(")) return readPrinted(text)
        val fields = mutableMapOf<String, String>()
        var at = 0
        while (at < text.length) {
            if (text[at] == SEPARATOR) {
                at++
                continue
            }
            val name = nameAt(text, at) ?: return null
            at += name.length
            val length = Tables.gs1Lengths[name.take(2)]
            val rest = text.drop(at)
            val value = if (length != null) rest.take(length) else rest.substringBefore(SEPARATOR)
            val fits =
                if (length != null) value.length == length && SEPARATOR !in value
                else value.length in 1..90
            // The same field twice is no GS1 code, unless it says the same.
            if (!fits || fields.getOrPut(name) { value } != value) return null
            at += value.length
        }
        return fields.takeIf { it.isNotEmpty() }
    }

    /** In a web address: "https://example.com/01/04012345678901/10/K7204?17=270331". */
    fun readUrl(url: String): Map<String, String> {
        val address = url.substringBefore('#')
        val parts = address.substringBefore('?').split('/').drop(3).filter { it.isNotEmpty() }
        val start = parts.indexOf("01")
        if (start < 0 || start + 1 >= parts.size) return emptyMap()
        val inPath = parts.drop(start).chunked(2).filter { it.size == 2 }.map { it[0] to it[1] }
        val inQuery =
            address
                .substringAfter('?', "")
                .split('&')
                .filter { it.matches(Regex("[0-9]{2,4}=.*")) }
                .map { it.substringBefore('=') to it.substringAfter('=') }
        return (inPath + inQuery).associate { (name, value) ->
            name to (value.percentDecoded() ?: value)
        }
    }

    /** As people print it: "(01)04012345678901(17)270331". */
    private fun readPrinted(text: String): Map<String, String>? {
        val pairs = printed.findAll(text).toList()
        if (pairs.sumOf { it.value.length } != text.length) return null
        return pairs.asReversed().associate { it.groupValues[1] to it.groupValues[2] }
    }

    /** The first two digits say how long the name of a field is. */
    private fun nameAt(text: String, at: Int): String? {
        val start = text.drop(at).take(2)
        if (start.length < 2 || !start.isDigits()) return null
        val size =
            when (start.toInt()) {
                in 0..4,
                in 10..22,
                30,
                37,
                in 90..99 -> 2
                in 23..25,
                in 40..42,
                71 -> 3
                in 31..36,
                39,
                43,
                70,
                72,
                in 80..82 -> 4
                else -> return null
            }
        return text.drop(at).take(size).takeIf { it.length == size && it.isDigits() }
    }
}
