package at.stefl.tally.explain

/**
 * The number under the bars of a product (GTIN). Only the codes made for products count: the same
 * digits in a QR code are text.
 */
data class ProductNumber(
    /** The digits as printed. */
    val digits: String,
    /** In the groups in which they are printed. */
    val grouped: String,
    /** With 14 digits, the same for every code that holds this number. */
    val gtin: String,
    val symbologyName: String,
    val isValid: Boolean,
    val range: Range,
    /** The region whose GS1 organisation gave the number. */
    val issuer: String?,
) {
    enum class Range {
        /** Given by a national GS1 organisation, or unknown. */
        PRODUCT,
        /** Given by the shop itself, for scales and own goods. */
        STORE,
        BOOK,
        MAGAZINE,
        COUPON,
    }

    companion object {
        fun of(code: Code): ProductNumber? {
            val text = code.payload
            if (!text.isDigits()) return null
            var digits = text
            var name = code.symbology.label
            val grouped: String
            // The number in its 13-digit form; its first three digits are the prefix.
            val full: String
            when (code.symbology to text.length) {
                Symbology.EAN_13 to 13 -> {
                    full = text
                    if (text.startsWith("0")) {
                        digits = text.drop(1)
                        name = "UPC-A"
                        grouped = group(digits, 1, 5, 5, 1)
                    } else {
                        grouped = group(text, 1, 6, 6)
                    }
                }
                Symbology.EAN_8 to 8 -> {
                    full = text
                    grouped = group(text, 4, 4)
                }
                Symbology.UPC_E to 8 -> {
                    full = "0" + expand(text)
                    grouped = group(text, 1, 6, 1)
                }
                Symbology.ITF_14 to 14 -> {
                    full = text.drop(1)
                    grouped = text
                }
                else -> return null
            }
            val isBox = code.symbology == Symbology.ITF_14
            val prefix = full.take(3).toInt()
            val range = rangeOf(prefix, isShort = code.symbology == Symbology.EAN_8)
            return ProductNumber(
                digits = digits,
                grouped = grouped,
                gtin = if (isBox) text else full.padStart(14, '0'),
                symbologyName = name,
                isValid = Gtin.isValid(if (isBox) text else full),
                range = range,
                issuer =
                    if (range != Range.PRODUCT) null
                    else Tables.issuers.firstOrNull { prefix in it.range }?.region,
            )
        }

        private fun rangeOf(prefix: Int, isShort: Boolean): Range =
            when {
                isShort && prefix < 100 -> Range.STORE
                prefix in 20..29 || prefix in 40..49 || prefix in 200..299 -> Range.STORE
                prefix in 50..59 || prefix in 980..999 -> Range.COUPON
                prefix == 977 -> Range.MAGAZINE
                prefix == 978 || prefix == 979 -> Range.BOOK
                else -> Range.PRODUCT
            }

        private fun group(text: String, vararg sizes: Int): String {
            var start = 0
            return sizes.joinToString(" ") { size ->
                text.substring(start, start + size).also { start += size }
            }
        }

        /** UPC-E leaves out zeros; its check digit belongs to the long form (UPC-A). */
        fun expand(short: String): String {
            val d = short.substring(1, 7)
            val middle =
                when (val last = d[5]) {
                    in '0'..'2' -> d.take(2) + last + "0000" + d.substring(2, 5)
                    '3' -> d.take(3) + "00000" + d.substring(3, 5)
                    '4' -> d.take(4) + "00000" + d[4]
                    else -> d.take(5) + "0000" + last
                }
            return short.first() + middle + short.last()
        }
    }
}
