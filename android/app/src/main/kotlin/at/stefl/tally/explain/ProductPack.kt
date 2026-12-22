package at.stefl.tally.explain

import java.math.BigDecimal
import java.time.LocalDate

/**
 * One pack of a product, with what is printed next to its code: medicine, food, and boxes on their
 * way to a shop. Read from GS1 codes, the German PPN code and the PZN bars.
 */
data class ProductPack(
    /** With 14 digits (GTIN). */
    val number: String? = null,
    /** The German number of a medicine, with 8 digits. */
    val pzn: String? = null,
    /** The number of a parcel or a pallet, with 18 digits (SSCC). */
    val shipment: String? = null,
    val expiry: LocalDate? = null,
    /** "Best before", as on food that keeps, as opposed to "use by". */
    val isBestBefore: Boolean = false,
    val made: LocalDate? = null,
    val batch: String? = null,
    val serial: String? = null,
    /** In kilograms. */
    val weight: BigDecimal? = null,
) {
    companion object {
        private const val PPN_START = "[)>\u001E06\u001D"

        fun of(code: Code): ProductPack? {
            val text = code.payload
            return when (code.symbology) {
                // The bars on a German medicine: "-" and the PZN.
                Symbology.CODE_39 ->
                    text
                        .takeIf { it.startsWith("-") }
                        ?.let { validPzn(it.drop(1)) }
                        ?.let { ProductPack(pzn = it) }
                Symbology.GS1_DATA_BAR ->
                    if (text.length == 14) of(mapOf("01" to text)) else Gs1.read(text)?.let(::of)
                Symbology.DATA_MATRIX ->
                    if (text.startsWith(PPN_START)) ofPpn(text) else Gs1.read(text)?.let(::of)
                Symbology.CODE_128,
                Symbology.GS1_DATA_BAR_EXPANDED -> Gs1.read(text)?.let(::of)
                // In a QR code, sixteen digits may be anything.
                Symbology.QR -> Gs1.read(text)?.takeIf { it.size > 1 }?.let(::of)
                else -> null
            }
        }

        fun of(fields: Map<String, String>): ProductPack? {
            var number: String? = null
            var pzn: String? = null
            var shipment: String? = null
            val product = fields["01"] ?: fields["02"]
            if (product != null) {
                val full = product.padStart(14, '0')
                if (full.length != 14 || !Gtin.isValid(full)) return null
                number = full
                // Inside this range of numbers, GS1 Germany carries the PZN.
                if (full.startsWith("04150")) pzn = validPzn(full.substring(5, 13))
            } else {
                shipment = fields["00"]?.takeIf(Gtin::checks) ?: return null
            }
            val expiry = (fields["17"] ?: fields["15"])?.let { dayOf(it) ?: return null }
            return ProductPack(
                number = number,
                pzn = fields["710"]?.let(::validPzn) ?: pzn,
                shipment = shipment,
                expiry = expiry,
                isBestBefore = "17" !in fields && "15" in fields,
                made = (fields["11"] ?: fields["13"])?.let(::dayOf),
                batch = fields["10"],
                serial = fields["21"],
                weight =
                    (0..5).firstNotNullOfOrNull { places ->
                        fields["310$places"]
                            ?.takeIf { it.isDigits() }
                            ?.let { BigDecimal(it).movePointLeft(places) }
                    },
            )
        }

        /** Fields between control characters: 9N the PPN, 8P the GTIN, D the expiry date. */
        private fun ofPpn(text: String): ProductPack? {
            var pack = ProductPack()
            val parts = text.split('\u001D', '\u001E', '\u0004').filter { it.isNotEmpty() }
            for (part in parts.drop(2)) {
                val value = part.drop(2)
                if (part.startsWith("9N")) {
                    if (!isValidPpn(value)) return null
                    if (value.startsWith("11")) {
                        pack = pack.copy(pzn = validPzn(value.drop(2).dropLast(2)))
                    }
                } else if (part.startsWith("8P") && Gtin.isValid(value)) {
                    pack = pack.copy(number = value.padStart(14, '0'))
                } else if (part.startsWith("16D") || part.startsWith("D")) {
                    pack = pack.copy(expiry = dayOf(part.substringAfter('D')))
                } else if (part.startsWith("1T")) {
                    pack = pack.copy(batch = value)
                } else if (part.startsWith("S")) {
                    pack = pack.copy(serial = part.drop(1))
                }
            }
            return pack.takeIf { it.pzn != null || it.number != null }
        }

        /** The last digit is the rest after dividing the weighted sum by 11. */
        fun validPzn(digits: String): String? {
            if (digits.length != 8 || !digits.isDigits()) return null
            val sum = digits.dropLast(1).withIndex().sumOf { (i, digit) -> (i + 1) * (digit - '0') }
            return digits.takeIf { sum % 11 == digits.last() - '0' }
        }

        private fun isValidPpn(ppn: String): Boolean {
            val check = ppn.takeLast(2).takeIf { it.isDigits() }?.toInt()
            if (ppn.length <= 4 || check == null || ppn.any { it.code > 127 }) return false
            val sum = ppn.dropLast(2).withIndex().sumOf { (i, char) -> (i + 2) * char.code }
            return sum % 97 == check
        }
    }
}
