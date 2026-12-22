package at.stefl.tally.count

import java.text.DecimalFormatSymbols
import java.util.Locale

/** The list of a count as a CSV file, for spreadsheets. */
object CountTable {
    /** Where people write 1,5, spreadsheets expect a semicolon between the columns. */
    fun text(rows: List<List<String>>, locale: Locale): String {
        val isComma = DecimalFormatSymbols.getInstance(locale).decimalSeparator == ','
        val separator = if (isComma) ";" else ","
        // Excel reads the text as UTF-8 only with this mark.
        return "\uFEFF" +
            rows.joinToString("") { it.joinToString(separator, transform = ::cell) + "\r\n" }
    }

    private fun cell(text: String): String {
        // A code could start a formula. The sign ' makes it text.
        val safe = if (text.isNotEmpty() && text[0] in "=+-@\t\r") "'$text" else text
        if (safe.none { it in ",;\"\n\r" }) return safe
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
}
