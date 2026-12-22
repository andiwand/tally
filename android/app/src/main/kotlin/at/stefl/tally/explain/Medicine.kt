package at.stefl.tally.explain

import java.io.IOException
import java.io.StringReader
import java.time.LocalDate
import javax.xml.parsers.SAXParserFactory
import org.json.JSONException
import org.json.JSONObject
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

/**
 * The German medication plan on paper (BMP): which medicines a person takes, and when. Its Data
 * Matrix holds XML with short names.
 */
data class MedicationPlan(
    val person: String,
    val issuer: String,
    val printed: LocalDate?,
    val medicines: List<Medicine>,
    /** A long plan has a code on each page. */
    val page: Int,
    val pages: Int,
) {
    /** [hour] is a first guess for the calendar. The plan does not say when. */
    enum class Time(val key: String, val hour: Int) {
        MORNING("m", 8),
        NOON("d", 12),
        EVENING("v", 18),
        NIGHT("h", 22),
    }

    data class Medicine(
        /** The name, else the substance. Many plans hold only the PZN, the medicine's number. */
        val name: String,
        val pzn: String?,
        val strength: String,
        val doses: Map<Time, String>,
        /** Used in place of the doses, such as "every 3 days". */
        val freeDose: String,
        val hint: String,
        val reason: String,
    ) {
        val shownName: String
            get() = name.ifEmpty { pzn?.let { "PZN $it" } ?: "?" }
    }

    companion object {
        fun of(payload: String): MedicationPlan? {
            // A plan has no declarations; they could make a small code grow without end.
            if (!payload.trimStart().startsWith("<MP ") || "<!" in payload) return null
            val reader = Reader()
            try {
                SAXParserFactory.newInstance()
                    .newSAXParser()
                    .parse(InputSource(StringReader(payload.trim())), reader)
            } catch (_: SAXException) {
                return null
            } catch (_: IOException) {
                return null
            }
            return reader.plan.takeIf { it.medicines.isNotEmpty() || it.person.isNotEmpty() }
        }
    }

    private class Reader : DefaultHandler() {
        var plan = MedicationPlan("", "", null, emptyList(), 1, 1)
        private var isInMedicine = false

        override fun startElement(
            uri: String?,
            localName: String?,
            qName: String?,
            attributes: Attributes,
        ) {
            fun text(name: String) = attributes.getValue(name)?.replace("~", ", ")?.trim() ?: ""
            when (qName?.ifEmpty { null } ?: localName) {
                "MP" -> {
                    val page = maxOf(1, text("a").toIntOrNull() ?: 1)
                    plan = plan.copy(page = page, pages = maxOf(page, text("z").toIntOrNull() ?: 1))
                }
                "P" -> {
                    val name = listOf(text("g"), text("f")).filter { it.isNotEmpty() }
                    plan = plan.copy(person = name.joinToString(" "))
                }
                "A" ->
                    plan =
                        plan.copy(
                            issuer = text("n"),
                            printed = dayOf(text("t").take(10).replace("-", "")),
                        )
                "M" -> {
                    isInMedicine = true
                    val doses = Time.entries.associateWith { text(it.key) }
                    val medicine =
                        Medicine(
                            name = text("a"),
                            pzn = text("p").ifEmpty { null }?.padStart(8, '0'),
                            strength = "",
                            doses = doses.filterValues { it.isNotEmpty() && it != "0" },
                            freeDose = text("t"),
                            hint = text("i"),
                            reason = text("r"),
                        )
                    plan = plan.copy(medicines = plan.medicines + medicine)
                }
                "W" ->
                    if (isInMedicine) {
                        val last = plan.medicines.last()
                        val full =
                            last.copy(
                                name = last.name.ifEmpty { text("w") },
                                strength = last.strength.ifEmpty { text("s") },
                            )
                        plan = plan.copy(medicines = plan.medicines.dropLast(1) + full)
                    }
            }
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            if ((qName?.ifEmpty { null } ?: localName) == "M") isInMedicine = false
        }
    }
}

/** A German prescription (E-Rezept). The code holds no medicine, only the key to each one. */
data class Prescription(val count: Int) {
    companion object {
        private val key = Regex("Task/[0-9.]+/[$]accept[?]ac=[0-9a-fA-F]+")

        fun of(payload: String): Prescription? {
            if (!payload.startsWith("{")) return null
            val urls =
                try {
                    val list = JSONObject(payload).getJSONArray("urls")
                    List(list.length()) { list.getString(it) }
                } catch (_: JSONException) {
                    return null
                }
            return if (urls.isNotEmpty() && urls.all(key::matches)) Prescription(urls.size)
            else null
        }
    }
}
