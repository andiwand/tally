package at.stefl.tally.explain

import java.math.BigDecimal
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** The signed code on a receipt: the Austrian one (RKSV) or the German one (DSFinV-K). */
data class Receipt(
    /** In euros. */
    val total: BigDecimal,
    val number: String,
    val register: String,
    val time: Instant?,
    /** The country whose rules it follows, "AT" or "DE". */
    val region: String,
) {
    companion object {
        fun of(payload: String): Receipt? =
            when {
                payload.startsWith("_R1-") -> austrian(payload.split('_'))
                payload.startsWith("V0;") -> german(payload.split(';'))
                else -> null
            }

        /** "_R1-AT1_register_number_time_" and five amounts, one for each tax rate. */
        private fun austrian(parts: List<String>): Receipt? {
            if (parts.size < 13) return null
            val total = sum(parts.subList(5, 10).map { it.replace(',', '.') }) ?: return null
            return Receipt(total, parts[3], parts[2], time(parts[4], "Europe/Vienna"), "AT")
        }

        /** "V0;register;Kassenbeleg-V1;Beleg^amounts for each tax rate^payments;number;…" */
        private fun german(parts: List<String>): Receipt? {
            if (parts.size < 8 || parts[2] != "Kassenbeleg-V1") return null
            val amounts = parts[3].split('^').getOrNull(1) ?: return null
            val total = sum(amounts.split('_').filter { it.isNotEmpty() }) ?: return null
            return Receipt(total, parts[4], parts[1], time(parts[7], "UTC"), "DE")
        }

        private fun sum(amounts: List<String>): BigDecimal? {
            val shape = Regex("-?[0-9]{1,9}(\\.[0-9]{1,2})?")
            if (amounts.isEmpty() || !amounts.all(shape::matches)) return null
            return amounts.fold(BigDecimal.ZERO) { sum, amount -> sum + BigDecimal(amount) }
        }

        /** "2026-12-22T10:04:31", with or without parts of a second and "Z". */
        private fun time(text: String, zone: String): Instant? =
            try {
                LocalDateTime.parse(text.take(19)).atZone(ZoneId.of(zone)).toInstant()
            } catch (_: DateTimeException) {
                null
            }
    }
}
