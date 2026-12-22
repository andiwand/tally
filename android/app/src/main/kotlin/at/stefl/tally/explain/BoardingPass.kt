package at.stefl.tally.explain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** A boarding pass (IATA BCBP). Every field has a fixed place. */
data class BoardingPass(val passenger: String, val flights: List<Flight>) {
    data class Flight(
        val booking: String,
        val from: String,
        val to: String,
        /** Such as "OS 123". */
        val number: String,
        /** 1 to 366. The code does not say the year. */
        val dayOfYear: Int,
        val seat: String,
    ) {
        /** The day with this number that is nearest to today. */
        fun day(today: LocalDate): LocalDate? =
            (today.year - 1..today.year + 1)
                .map { LocalDate.of(it, 1, 1) }
                .filter { dayOfYear <= it.lengthOfYear() }
                .map { it.withDayOfYear(dayOfYear) }
                .minByOrNull { abs(today.until(it, ChronoUnit.DAYS)) }
    }

    companion object {
        fun of(payload: String): BoardingPass? {
            if (payload.length < 58 || payload[0] != 'M' || payload[1] !in '1'..'9') return null
            fun field(start: Int, length: Int) = payload.drop(start).take(length).trim()
            fun isAirport(name: String) = name.length == 3 && name.all { it in 'A'..'Z' }
            val name = field(2, 20).split('/').filter { it.isNotEmpty() }
            val flights = mutableListOf<Flight>()
            var start = 23
            repeat(payload[1] - '0') {
                val day = field(start + 21, 3).toIntOrNull()
                if (start + 35 > payload.length || day == null || day !in 1..366) return null
                val (from, to) = field(start + 7, 3) to field(start + 10, 3)
                if (!isAirport(from) || !isAirport(to)) return null
                flights +=
                    Flight(
                        booking = field(start, 7),
                        from = from,
                        to = to,
                        number = field(start + 13, 3) + " " + field(start + 16, 5).trimStart('0'),
                        dayOfYear = day,
                        seat = field(start + 25, 4).trimStart('0'),
                    )
                // Fields of the airline follow, as many characters as these two hexadecimal digits.
                start += 37 + (field(start + 35, 2).toIntOrNull(16)?.coerceAtLeast(0) ?: 0)
            }
            return BoardingPass((name.drop(1) + name.take(1)).joinToString(" "), flights)
        }
    }
}
