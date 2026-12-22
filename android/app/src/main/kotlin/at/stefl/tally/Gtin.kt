package at.stefl.tally

/**
 * The number under a product barcode (EAN-8, UPC-A, EAN-13, GTIN-14). Its last digit checks the
 * others. The same rule is in ios/Tally/Gtin.swift.
 */
object Gtin {
    private val lengths = setOf(8, 12, 13, 14)

    fun isValid(code: String): Boolean {
        if (code.length !in lengths || code.any { it !in '0'..'9' }) return false
        // From the right, the check digit counts once, the next three times, and so on.
        val sum =
            code.reversed().withIndex().sumOf { (i, digit) ->
                (digit - '0') * if (i % 2 == 0) 1 else 3
            }
        return sum % 10 == 0
    }
}
