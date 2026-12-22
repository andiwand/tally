package at.stefl.tally.explain

/**
 * The number under a product barcode (EAN-8, UPC-A, EAN-13, GTIN-14). Its last digit checks the
 * others. The same rule is in ios/Tally/Gtin.swift.
 */
object Gtin {
    private val lengths = setOf(8, 12, 13, 14)

    fun isValid(code: String): Boolean = code.length in lengths && checks(code)

    /** The same check digit ends other GS1 numbers, such as the 18 digits of a parcel. */
    fun checks(code: String): Boolean {
        if (code.length < 2 || !code.isDigits()) return false
        // From the right, the check digit counts once, the next three times, and so on.
        val sum =
            code.reversed().withIndex().sumOf { (i, digit) ->
                (digit - '0') * if (i % 2 == 0) 1 else 3
            }
        return sum % 10 == 0
    }
}
