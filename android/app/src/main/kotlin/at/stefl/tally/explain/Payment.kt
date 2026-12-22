package at.stefl.tally.explain

import java.math.BigDecimal

/**
 * A transfer to a bank account: the European code (EPC, "Girocode"), the Swiss QR-bill and the
 * Czech and Slovak SPD code.
 */
data class Payment(
    val name: String,
    val iban: String,
    /** Null when the code leaves it open. */
    val amount: BigDecimal?,
    val currency: String,
    /** The text of an amount that is there but cannot be read. */
    val unreadableAmount: String?,
    val reference: String,
) {
    /** ISO 7064: the whole number, read with letters as 10 to 35, leaves 1 when divided by 97. */
    val isIbanValid: Boolean
        get() {
            if (!iban.matches(Regex("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}"))) return false
            val remainder =
                (iban.drop(4) + iban.take(4)).fold(0) { rest, char ->
                    val value = char.digitToInt(36)
                    (rest * (if (value > 9) 100 else 10) + value) % 97
                }
            return remainder == 1
        }

    val groupedIban: String
        get() = iban.chunked(4).joinToString(" ")

    companion object {
        fun of(payload: String): Payment? {
            if (payload.startsWith("SPD*")) return czech(payload)
            val lines = payload.lines().map { it.trim() }
            return if (lines.first() == "SPC") swiss(lines) else european(lines)
        }

        /** Every field has a fixed line. */
        private fun european(lines: List<String>): Payment? {
            if (lines.size < 7 || lines[0] != "BCD" || lines[3] != "SCT") return null
            if (lines[5].isEmpty() || lines[6].isEmpty()) return null
            fun line(index: Int) = lines.getOrElse(index) { "" }
            val text = line(7)
            val amount = if (text.startsWith("EUR")) number(text.drop(3)) else null
            return Payment(
                name = lines[5],
                iban = account(lines[6]),
                amount = amount,
                currency = "EUR",
                unreadableAmount = text.takeIf { it.isNotEmpty() && amount == null },
                reference = line(9).ifEmpty { line(10) },
            )
        }

        /**
         * The account in line 4, the recipient from line 5, the amount in 19, the currency in 20,
         * the reference in 29 and the message in 30.
         */
        private fun swiss(lines: List<String>): Payment? {
            if (lines.size < 28 || lines[3].isEmpty() || lines[5].isEmpty()) return null
            fun line(index: Int) = lines.getOrElse(index) { "" }
            val amount = number(lines[18])
            return Payment(
                name = lines[5],
                iban = account(lines[3]),
                amount = amount,
                currency = lines[19].takeIf(::isCurrency) ?: "CHF",
                unreadableAmount = lines[18].takeIf { it.isNotEmpty() && amount == null },
                reference =
                    listOf(line(28), line(29)).filter { it.isNotEmpty() }.joinToString("\n"),
            )
        }

        /** "SPD*1.0*ACC:CZ…*AM:450.00*CC:CZK*MSG:…*" */
        private fun czech(text: String): Payment? {
            val fields =
                text
                    .split('*')
                    .drop(2)
                    .filter { ':' in it }
                    .associate {
                        val value = it.substringAfter(':')
                        it.substringBefore(':') to (value.percentDecoded() ?: value)
                    }
            val iban = fields["ACC"]?.substringBefore('+')
            if (iban.isNullOrEmpty()) return null
            val amount = fields["AM"]?.let(::number)
            return Payment(
                name = fields["RN"] ?: "",
                iban = account(iban),
                amount = amount,
                currency = fields["CC"]?.takeIf(::isCurrency) ?: "CZK",
                unreadableAmount = fields["AM"]?.takeIf { amount == null },
                reference = listOfNotNull(fields["MSG"], fields["X-VS"]).joinToString("\n"),
            )
        }

        private fun isCurrency(text: String) = text.length == 3 && text.all { it in 'A'..'Z' }

        private fun account(text: String) = text.filterNot { it.isWhitespace() }.uppercase()

        private fun number(text: String): BigDecimal? =
            if (text.matches(Regex("[0-9]{1,9}(\\.[0-9]{1,2})?"))) BigDecimal(text) else null
    }
}
