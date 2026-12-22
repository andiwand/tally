package at.stefl.tally.explain

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** An entry for a calendar (iCalendar, VEVENT). */
data class Event(
    val title: String,
    val start: Moment,
    /** The end, or the start of the last day. Null when the code has none. */
    val end: Instant?,
    val place: String,
    val notes: String,
    val repeats: Boolean,
) {
    /** A day, or a time in a zone. A time without a zone means the time on this phone. */
    data class Moment(val day: LocalDate, val time: LocalTime?, val zone: ZoneId?) {
        val instant: Instant
            get() =
                day.atTime(time ?: LocalTime.MIDNIGHT)
                    .atZone(zone ?: ZoneId.systemDefault())
                    .toInstant()

        companion object {
            private val shape = Regex("([0-9]{8})(?:T([0-9]{2})([0-9]{2})(?:[0-9]{2})?(Z)?)?")

            /** "20270612", "20270612T180000" or "20270612T160000Z". */
            fun of(text: String, zone: String?): Moment? {
                val parts = shape.matchEntire(text)?.groupValues ?: return null
                val day = dayOf(parts[1]) ?: return null
                if (parts[2].isEmpty()) return Moment(day, null, null)
                return try {
                    val time = LocalTime.of(parts[2].toInt(), parts[3].toInt())
                    Moment(day, time, if (parts[4].isEmpty()) zoneOf(zone) else ZoneId.of("UTC"))
                } catch (_: DateTimeException) {
                    null
                }
            }

            private fun zoneOf(name: String?): ZoneId? =
                try {
                    name?.let(ZoneId::of)
                } catch (_: DateTimeException) {
                    null
                }
        }
    }

    companion object {
        private val length =
            Regex(
                "P(?:([0-9]{1,4})W)?(?:([0-9]{1,4})D)?" +
                    "(?:T(?:([0-9]{1,4})H)?(?:([0-9]{1,4})M)?(?:[0-9]{1,4}S)?)?"
            )

        fun of(payload: String): Event? {
            val lines = ContentLine.read(payload)
            if (lines.firstOrNull()?.name != "BEGIN") return null
            val begin = lines.indexOfFirst {
                it.name == "BEGIN" && it.raw.trim().equals("VEVENT", ignoreCase = true)
            }
            if (begin < 0) return null
            // An alarm inside the event has fields of its own.
            val fields = lines.drop(begin + 1).takeWhile { it.name != "BEGIN" && it.name != "END" }
            fun line(name: String) = fields.firstOrNull { it.name == name }
            fun moment(name: String) =
                line(name)?.let { Moment.of(it.raw.trim(), it.parameter("TZID")) }
            val start = moment("DTSTART") ?: return null
            val last = moment("DTEND")
            val length = line("DURATION")?.let { duration(it.raw.trim()) }
            val end =
                when {
                    // An event of whole days ends on the day before.
                    last != null && start.time == null ->
                        last.copy(day = last.day.minusDays(1), time = null, zone = null).instant
                    last != null -> last.instant
                    length != null && start.time == null ->
                        start.copy(day = start.day.plusDays(length.toDays() - 1)).instant
                    length != null -> start.instant + length
                    else -> null
                }
            return Event(
                title = line("SUMMARY")?.text ?: "",
                start = start,
                end = end?.coerceAtLeast(start.instant),
                place = line("LOCATION")?.text ?: "",
                notes = line("DESCRIPTION")?.text ?: "",
                repeats = line("RRULE") != null,
            )
        }

        /** "P1D", "PT1H30M". */
        private fun duration(text: String): Duration? {
            val parts = length.matchEntire(text)?.groupValues ?: return null
            fun value(index: Int) = parts[index].toLongOrNull() ?: 0
            return Duration.ofDays(value(1) * 7 + value(2))
                .plusHours(value(3))
                .plusMinutes(value(4))
        }
    }
}

/**
 * What a label puts in the form for a new calendar entry. The person changes and saves it there.
 */
data class CalendarEntry(
    val title: String,
    val start: Instant,
    val end: Instant,
    val isAllDay: Boolean = false,
    val zone: ZoneId? = null,
    val place: String = "",
    val notes: String = "",
    val repeatsDaily: Boolean = false,
    /** Names it among several. */
    val label: String = title,
) {
    companion object {
        /**
         * The reminder of an expiry date, at nine o'clock: two weeks before, else the day before,
         * else on the day. The form of Android takes no alarm, so the entry itself is at that time.
         */
        fun expiry(day: LocalDate, title: String, today: LocalDate): CalendarEntry {
            val left = today.until(day, java.time.temporal.ChronoUnit.DAYS)
            val date = day.minusDays(if (left > 14) 14 else if (left > 1) 1 else 0)
            val start = date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant()
            return CalendarEntry(title, start, start + Duration.ofMinutes(15))
        }
    }
}
