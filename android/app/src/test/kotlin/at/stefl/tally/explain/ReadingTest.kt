package at.stefl.tally.explain

import at.stefl.tally.explain.Reading.Action
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingTest {
    private val explainer = Explainer(FileWords.english)

    private fun read(
        payload: String,
        symbology: Symbology = Symbology.QR,
        clean: Boolean = true,
        today: LocalDate = LocalDate.of(2026, 12, 22),
    ) = explainer.read(Code(payload, symbology), clean, null, today)

    @Test
    fun aLongSiteIsCutAtTheFront() {
        assertEquals("pay-ticket.example", read("https://pay-ticket.example/z3").tag)
        val tag = read("https://a-very-long-name-of-a-site.example").tag
        assertEquals(Reading.TAG_LENGTH, tag.length)
        assertTrue(tag, tag.startsWith("…") && tag.endsWith("site.example"))
    }

    @Test
    fun trackersAreLeftOutOnlyWhenWanted() {
        val link = "https://shop.example/?utm_source=a"
        assertEquals(Action.Open("https://shop.example/"), read(link).action)
        assertEquals(Action.Open(link), read(link, clean = false).action)
    }

    @Test
    fun longTextIsCut() {
        assertEquals("KP204817360AT", read("KP204817360AT", Symbology.CODE_128).tag)
        assertEquals("one two three four fi…", read("one two three four five six").tag)
    }

    @Test
    fun whatIsPrivateIsCovered() {
        val payment = read("BCD\n002\n1\nSCT\n\nHolzer\nAT611904300234573201\nEUR184.50")
        assertEquals("€184.50", payment.title)
        assertEquals("Holzer · AT61 •••• 3201", payment.cover)
        val wifi = read("WIFI:T:WPA;S:Cafe;P:geheimnis;;")
        assertFalse(wifi.cover!!.contains("geheimnis"))
        assertTrue(wifi.rows.first { it.value == "geheimnis" }.isSecret)
        assertNotNull(read("otpauth://totp/a?secret=ABC").cover)
    }

    @Test
    fun theReminderComesBeforeTheExpiryDate() {
        fun day(year: Int, month: Int, day: Int): LocalDate? {
            val today = LocalDate.of(year, month, day)
            val action =
                read("010401234567890117270331", Symbology.DATA_MATRIX, today = today).action
            val start = (action as? Action.AddToCalendar)?.entries?.first()?.start ?: return null
            val time = start.atZone(ZoneId.systemDefault())
            assertEquals(9, time.hour)
            return time.toLocalDate()
        }
        assertEquals(LocalDate.of(2027, 3, 17), day(2026, 12, 22))
        assertEquals(LocalDate.of(2027, 3, 30), day(2027, 3, 25))
        assertEquals(LocalDate.of(2027, 3, 31), day(2027, 3, 31))
        // Too late to be reminded.
        assertEquals(null, day(2027, 4, 1))
    }

    @Test
    fun thePlanBecomesOneEntryForEachTimeOfDay() {
        val plan =
            "<MP v=\"025\"><P f=\"Muster\"/><S><M a=\"Eins\" m=\"1\" v=\"1/2\"/>" +
                "<M a=\"Zwei\" m=\"2\"/></S></MP>"
        val entries = (read(plan, Symbology.DATA_MATRIX).action as Action.AddToCalendar).entries
        assertEquals(listOf("1 × Eins\n2 × Zwei", "1/2 × Eins"), entries.map { it.notes })
        assertTrue(entries.all { it.repeatsDaily })
        val hours = entries.map { it.start.atZone(ZoneId.systemDefault()).hour }
        assertEquals(listOf(8, 18), hours)
    }

    @Test
    fun aFlightIsOnTheNearestSuchDay() {
        val flight = BoardingPass.Flight("", "VIE", "FRA", "OS 1", 5, "")
        val day = LocalDate.of(2027, 1, 5)
        assertEquals(day, flight.day(LocalDate.of(2026, 12, 22)))
        assertEquals(day, flight.day(LocalDate.of(2027, 1, 10)))
    }

    @Test
    fun aLinkOnAPackSaysWhenItExpires() {
        val link = "https://id.muster.example/01/04012345678901/10/K7204?17=270331"
        val values = read(link).rows.map { it.value }
        assertTrue(values.containsAll(listOf("K7204", "04012345678901", "31 March 2027")))
    }

    @Test
    fun numbersThatCostOrChangeSomethingArePointedOut() {
        assertTrue(read("tel:*21*123%23").isUnusual)
        assertTrue(read("SMSTO:82222:ABO").isUnusual)
        assertFalse(read("tel:+4315550142").isUnusual)
    }

    @Test
    fun secretsAreHiddenRows() {
        val payloads =
            mapOf(
                "otpauth://totp/a:b?secret=GEHEIM" to "GEHEIM",
                "LPA:1\$a.example\$GEHEIM" to "GEHEIM",
                "MT:-24J0AFN00KA0648G00" to "3497-011-2332",
            )
        for ((payload, secret) in payloads) {
            val reading = read(payload)
            assertTrue(reading.isPrivate)
            assertEquals(
                listOf(true),
                reading.rows.filter { secret in it.value }.map { it.isSecret },
            )
            assertFalse(secret in reading.cover!!)
            assertFalse(secret in reading.title)
        }
    }

    @Test
    fun aNamedTextKeepsAllOfIt() {
        val long = "Kasten 14 ".repeat(12)
        val reading = explainer.read(Code(long, Symbology.CODE_128), true, mapOf(long to "Winter"))
        assertEquals("Winter", reading.title)
        assertEquals(1, reading.rows.count { it.value == long })
    }

    @Test
    fun everyTextIsGerman() {
        val (english, german) = FileWords.english.texts to FileWords.german.texts
        assertEquals(english.keys - "app_name", german.keys)
        val value = Regex("%([0-9]\\$)?[sd]")
        for ((name, text) in german) {
            fun values(text: String) = value.findAll(text).map { it.value }.sorted().toList()
            assertEquals(name, values(english.getValue(name)), values(text))
            assertFalse(name, "!" in text)
        }
        val reading = Explainer(FileWords.german).read(Code("https://a.example", Symbology.QR))
        assertEquals("Link öffnen", reading.actionName)
    }
}
