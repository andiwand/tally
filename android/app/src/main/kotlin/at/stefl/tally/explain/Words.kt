package at.stefl.tally.explain

import android.content.res.Resources
import android.icu.text.DisplayContext
import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.AbsoluteUnit
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.RelativeUnit
import android.text.format.DateFormat
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

/** The texts of the app in the language of the phone. The tests read them from the files. */
interface Words {
    val locale: Locale

    fun text(@StringRes id: Int, vararg values: Any): String

    fun count(@PluralsRes id: Int, count: Int): String

    /** "in 14 weeks", "tomorrow", "3 days ago". */
    fun distance(days: Int): String

    /** A date with only the parts of [skeleton], such as "MMMy". */
    fun date(day: LocalDate, skeleton: String): String

    fun long(day: LocalDate): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale).format(day)

    fun medium(day: LocalDate): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(day)

    fun long(time: Instant): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
            .withLocale(locale)
            .format(time.atZone(ZoneId.systemDefault()))

    fun time(time: Instant): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .withLocale(locale)
            .format(time.atZone(ZoneId.systemDefault()))

    fun money(amount: BigDecimal, currency: String): String =
        try {
            NumberFormat.getCurrencyInstance(locale)
                .also {
                    it.currency = Currency.getInstance(currency)
                    it.minimumFractionDigits = 2
                }
                .format(amount)
        } catch (_: IllegalArgumentException) {
            amount.toPlainString() + " " + currency
        }

    fun number(value: BigDecimal): String =
        NumberFormat.getNumberInstance(locale).also { it.maximumFractionDigits = 3 }.format(value)

    fun region(code: String): String =
        Locale.Builder().setRegion(code).build().getDisplayCountry(locale).ifEmpty { code }
}

class ResourceWords(private val resources: Resources) : Words {
    override val locale: Locale
        get() = resources.configuration.locales[0]

    override fun text(id: Int, vararg values: Any) = resources.getString(id, *values)

    override fun count(id: Int, count: Int) = resources.getQuantityString(id, count, count)

    override fun distance(days: Int): String {
        val formatter =
            RelativeDateTimeFormatter.getInstance(
                android.icu.util.ULocale.forLocale(locale),
                null,
                RelativeDateTimeFormatter.Style.LONG,
                DisplayContext.CAPITALIZATION_FOR_MIDDLE_OF_SENTENCE,
            )
        when (days) {
            0 -> return formatter.format(Direction.THIS, AbsoluteUnit.DAY)
            1 -> return formatter.format(Direction.NEXT, AbsoluteUnit.DAY)
            -1 -> return formatter.format(Direction.LAST, AbsoluteUnit.DAY)
        }
        val (value, unit) =
            when (val left = abs(days)) {
                in 0..13 -> left to RelativeUnit.DAYS
                in 14..119 -> left / 7 to RelativeUnit.WEEKS
                in 120..729 -> left / 30 to RelativeUnit.MONTHS
                else -> left / 365 to RelativeUnit.YEARS
            }
        return formatter.format(
            value.toDouble(),
            if (days < 0) Direction.LAST else Direction.NEXT,
            unit,
        )
    }

    override fun date(day: LocalDate, skeleton: String): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
            .format(day)
}
