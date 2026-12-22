package at.stefl.tally.explain

import java.io.File
import java.time.Instant
import java.time.ZoneId
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every example in spec/examples.json. The iOS app is tested against the same file. */
class ContentTest {
    @Test
    fun examples() {
        val examples = JSONArray(File("../../spec/examples.json").readText()).objects()
        assertTrue(examples.size > 20)
        for (example in examples) {
            val name = example.getString("name")
            val symbology = checkNotNull(Symbology.of(example.getString("symbology"))) { name }
            val content = Content.of(Code(example.getString("payload"), symbology))
            val (kind, facts) = describe(content)
            assertEquals(name, example.getString("kind"), kind)
            assertEquals(name, example.optBoolean("private"), content.isPrivate)
            val expected = example.optJSONObject("facts") ?: continue
            for (fact in expected.keys()) {
                var value = expected.getString(fact)
                // Android separates the text of a message as the standard says, iOS with "&".
                if (kind == "message" && fact == "opens") value = value.replace("&", "?")
                assertEquals("$name: $fact", value, facts[fact] ?: "")
            }
        }
    }

    private fun yes(value: Boolean) = if (value) "yes" else "no"

    private fun describe(content: Content): Pair<String, Map<String, String?>> =
        when (content) {
            is Content.Link -> {
                val link = content.link
                val oddity = link.oddity
                "link" to
                    mapOf(
                        "site" to link.site,
                        "prefix" to link.prefix,
                        "trackers" to link.trackers.toString(),
                        "opens" to link.cleanUrl,
                        "encrypted" to yes(link.isEncrypted),
                        "short" to yes(link.isShort),
                        "unusual" to
                            when (oddity) {
                                is WebLink.Oddity.Lookalike -> "lookalike"
                                is WebLink.Oddity.SignIn -> "sign-in"
                                is WebLink.Oddity.Number -> "number"
                                null -> ""
                            },
                        "letter" to (oddity as? WebLink.Oddity.Lookalike)?.letter,
                    )
            }
            is Content.Transfer -> {
                val payment = content.payment
                "payment" to
                    mapOf(
                        "name" to payment.name,
                        "iban" to payment.iban,
                        "ibanValid" to yes(payment.isIbanValid),
                        "amount" to payment.amount?.stripTrailingZeros()?.toPlainString(),
                        "reference" to payment.reference,
                        "currency" to payment.currency,
                    )
            }
            is Content.Network ->
                "wifi" to
                    mapOf(
                        "name" to content.wifi.name,
                        "password" to content.wifi.password,
                        "security" to content.wifi.security,
                        "hidden" to yes(content.wifi.isHidden),
                    )
            is Content.Contact ->
                "contact" to
                    mapOf(
                        "name" to content.card.title,
                        "organization" to content.card.organization,
                        "phone" to content.card.phones.firstOrNull(),
                        "mail" to content.card.mails.firstOrNull(),
                    )
            is Content.Product ->
                "product" to
                    mapOf(
                        "number" to content.product.grouped,
                        "valid" to yes(content.product.isValid),
                        "issuer" to content.product.issuer,
                        "range" to content.product.range.name.lowercase(),
                    )
            is Content.Pack -> {
                val pack = content.pack
                "pack" to
                    mapOf(
                        "number" to pack.number,
                        "pzn" to pack.pzn,
                        "shipment" to pack.shipment,
                        "expiry" to pack.expiry?.toString(),
                        "bestBefore" to yes(pack.isBestBefore),
                        "batch" to pack.batch,
                        "serial" to pack.serial,
                        "made" to pack.made?.toString(),
                        "weight" to pack.weight?.stripTrailingZeros()?.toPlainString(),
                    )
            }
            is Content.Plan -> {
                val plan = content.plan
                "plan" to
                    mapOf(
                        "person" to plan.person,
                        "issuer" to plan.issuer,
                        "printed" to plan.printed?.toString(),
                        "medicines" to
                            plan.medicines.joinToString("\n") { medicine ->
                                val doses =
                                    MedicationPlan.Time.entries.joinToString("-") {
                                        medicine.doses[it] ?: "0"
                                    }
                                listOf(
                                        medicine.name,
                                        medicine.pzn ?: "",
                                        medicine.strength,
                                        doses,
                                        medicine.freeDose,
                                    )
                                    .joinToString("|")
                            },
                        "page" to "${plan.page}/${plan.pages}",
                    )
            }
            is Content.Recipe ->
                "prescription" to mapOf("count" to content.prescription.count.toString())
            is Content.Pass ->
                "pass" to
                    mapOf(
                        "passenger" to content.pass.passenger,
                        "flights" to
                            content.pass.flights.joinToString("\n") {
                                listOf(
                                        it.number,
                                        it.from + "-" + it.to,
                                        it.dayOfYear,
                                        it.seat,
                                        it.booking,
                                    )
                                    .joinToString(" ")
                            },
                    )
            is Content.Date -> {
                val event = content.event
                val start = event.start
                // A time without a zone depends on the phone.
                fun fixed(time: Instant?) = time?.takeIf { start.zone != null }?.toString()
                "event" to
                    mapOf(
                        "title" to event.title,
                        "place" to event.place,
                        "day" to start.day.toString(),
                        "start" to fixed(start.instant),
                        "end" to fixed(event.end),
                        "lastDay" to
                            event.end
                                ?.takeIf { start.time == null }
                                ?.atZone(ZoneId.systemDefault())
                                ?.toLocalDate()
                                ?.toString(),
                        "hour" to start.time?.hour?.toString(),
                        "repeats" to yes(event.repeats),
                    )
            }
            is Content.Bill -> {
                val receipt = content.receipt
                "receipt" to
                    mapOf(
                        "total" to receipt.total.stripTrailingZeros().toPlainString(),
                        "number" to receipt.number,
                        "register" to receipt.register,
                        "region" to receipt.region,
                        "time" to receipt.time?.toString(),
                    )
            }
            is Content.Person ->
                when (val reach = content.reach) {
                    is Reach.Call ->
                        "phone" to mapOf("number" to reach.number, "opens" to reach.url)
                    is Reach.Message ->
                        "message" to
                            mapOf(
                                "number" to reach.number,
                                "text" to reach.text,
                                "opens" to reach.url,
                            )
                    is Reach.Mail ->
                        "mail" to
                            mapOf(
                                "address" to reach.address,
                                "subject" to reach.subject,
                                "text" to reach.text,
                                "opens" to reach.url,
                            )
                    is Reach.Place ->
                        "place" to mapOf("position" to reach.position, "name" to reach.name)
                }
            is Content.Key ->
                "oneTimeKey" to
                    mapOf(
                        "issuer" to content.key.issuer,
                        "account" to content.key.account,
                        "secret" to content.key.secret,
                    )
            is Content.Sim ->
                "sim" to
                    mapOf("address" to content.sim.address, "activation" to content.sim.activation)
            is Content.Setup ->
                "setup" to
                    mapOf("standard" to content.setup.standard, "number" to content.setup.number)
            is Content.Text ->
                "text" to
                    mapOf(
                        "scheme" to content.text.scheme,
                        "parcelRegion" to content.text.parcelRegion,
                    )
        }

    @Test
    fun brokenCodesDoNotCrash() {
        val payloads =
            listOf(
                "",
                " ",
                "http://",
                "https://.",
                "https://xn--.example",
                "https://a..b/",
                "https://xn--99999999999.example",
                "https://%zz.example/%",
                "https://a:99999999/",
                "WIFI:",
                "WIFI:S:;;",
                "MECARD:;;",
                "BEGIN:VCARD",
                "BEGIN:VCARD\nN:;;;\nTEL",
                "BCD\n\n\nSCT\n\n\n",
                "SPC",
                "SPD*",
                "SPD*1.0*ACC:",
                "(01)",
                "01",
                "17",
                "]d2",
                "[)>\u001E06\u001D9N",
                "<MP ",
                "<MP v=\"025\"/>",
                "<MP a=\"x\"><W w=\"y\"/></MP>",
                "<!DOCTYPE a><MP />",
                "{\"urls\":[]}",
                "{\"urls\":3}",
                "M1",
                "M9" + "A".repeat(70),
                "BEGIN:VEVENT",
                "BEGIN:VEVENT\nDTSTART:99999999",
                "BEGIN:VEVENT\nDTSTART:20270101T99",
                "_R1-AT1_",
                "V0;;Kassenbeleg-V1;^;;;;",
                "tel:",
                "sms:",
                "geo:,",
                "geo:91,0",
                "geo:NaN,NaN",
                "mailto:@",
                "MATMSG:",
                "otpauth://totp/?secret=",
                "LPA:1$",
                "-1",
                "-",
                "https://a.example/01/",
                "https://[::1]/",
                "\\",
                "WIFI:S:a\\",
                "MT:...................",
                "X-HM://ZZZZZZZZZAAAA",
                "\uD83D",
            )
        for (payload in payloads) {
            for (symbology in Symbology.entries) {
                val reading = Explainer(FileWords.english).read(Code(payload, symbology))
                assertFalse(reading.kind.isEmpty())
            }
        }
    }

    @Test
    fun aLinkOpensWhereItSays() {
        fun opens(link: String) = checkNotNull(WebLink.of(link)) { link }
        // Some browsers read "\" as "/": the address that is opened leaves no doubt.
        val backslash = opens("https://evil.example\\@bank.example/")
        assertEquals("https://evil.example%5C@bank.example/", backslash.url)
        assertEquals("bank.example", backslash.site)
        assertEquals("https://xn--kffee-shop-zqi.example", opens("https://kаffee-shop.example").url)
        assertEquals("https://xn--mnchen-3ya.example/", opens("https://münchen.example/").url)
        assertEquals("a.example", opens("https://a。example/").host)
    }
}
