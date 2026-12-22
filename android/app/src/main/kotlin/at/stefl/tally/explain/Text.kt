package at.stefl.tally.explain

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.time.DateTimeException
import java.time.LocalDate

/** Only 0 to 9, not the digits of other scripts. */
internal fun String.isDigits(): Boolean = isNotEmpty() && all { it in '0'..'9' }

/** Undoes "%20". Null when it is broken, or no text. */
internal fun String.percentDecoded(): String? {
    if ('%' !in this) return this
    val bytes = ByteArrayOutputStream()
    var index = 0
    while (index < length) {
        if (this[index] == '%') {
            val value =
                substring(index + 1, minOf(index + 3, length))
                    .takeIf { it.length == 2 && it.all { char -> char.isHex() } }
                    ?.toInt(16) ?: return null
            bytes.write(value)
            index += 3
        } else {
            val end = offsetByCodePoints(index, 1)
            bytes.write(substring(index, end).toByteArray())
            index = end
        }
    }
    return try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
    } catch (_: CharacterCodingException) {
        null
    }
}

/** Writes everything but plain letters, digits and [allowed] as "%20". */
internal fun String.percentEncoded(allowed: String = ""): String = buildString {
    for (byte in this@percentEncoded.toByteArray()) {
        val char = (byte.toInt() and 0xFF).toChar()
        if (char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char in allowed) {
            append(char)
        } else {
            append('%').append(char.code.toString(16).uppercase().padStart(2, '0'))
        }
    }
}

private fun Char.isHex(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

/** The start of a text, with "…" when something is missing. Never half a sign. */
internal fun String.cut(length: Int = Reading.TAG_LENGTH): String =
    if (codePointCount(0, this.length) <= length) this
    else substring(0, offsetByCodePoints(0, length - 1)) + "…"

/**
 * A day as it is printed on a pack: "270331" or "20270331". Null for a day that does not exist. Day
 * 0 stands for the last one of the month, as in GS1.
 */
internal fun dayOf(digits: String): LocalDate? {
    if (!digits.isDigits() || digits.length !in setOf(6, 8)) return null
    val full = if (digits.length == 6) "20$digits" else digits
    val year = full.take(4).toInt()
    if (year !in 1900..2999) return null
    return try {
        val month = LocalDate.of(year, full.substring(4, 6).toInt(), 1)
        when (val day = full.takeLast(2).toInt()) {
            0 -> month.withDayOfMonth(month.lengthOfMonth())
            else -> month.withDayOfMonth(day)
        }
    } catch (_: DateTimeException) {
        null
    }
}
