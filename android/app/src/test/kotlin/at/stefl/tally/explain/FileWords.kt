package at.stefl.tally.explain

import at.stefl.tally.R
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** The texts straight from the files, because unit tests have no Android to ask. */
class FileWords(folder: String, override val locale: Locale) : Words {
    val texts = mutableMapOf<String, String>()
    private val names =
        (R.string::class.java.fields + R.plurals::class.java.fields).associate {
            it.getInt(null) to it.name
        }

    init {
        val root =
            DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(File("src/main/res/$folder/strings.xml"))
        val strings = root.getElementsByTagName("string")
        for (i in 0 until strings.length) {
            val node = strings.item(i)
            texts[node.attributes.getNamedItem("name").nodeValue] = node.textContent
        }
        val items = root.getElementsByTagName("item")
        for (i in 0 until items.length) {
            val node = items.item(i)
            val name = node.parentNode.attributes.getNamedItem("name").nodeValue
            texts[name + "/" + node.attributes.getNamedItem("quantity").nodeValue] =
                node.textContent
        }
    }

    override fun text(id: Int, vararg values: Any): String =
        texts.getValue(names.getValue(id)).format(locale, *values)

    override fun count(id: Int, count: Int): String =
        texts
            .getValue(names.getValue(id) + if (count == 1) "/one" else "/other")
            .format(locale, count)

    override fun distance(days: Int) = "$days days"

    override fun date(day: LocalDate, skeleton: String): String =
        DateTimeFormatter.ofPattern("d MMM y", locale).format(day)

    companion object {
        val english = FileWords("values", Locale.UK)
        val german = FileWords("values-de", Locale.GERMANY)
    }
}
