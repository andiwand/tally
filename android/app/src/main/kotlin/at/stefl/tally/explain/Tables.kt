package at.stefl.tally.explain

import org.json.JSONArray
import org.json.JSONObject

/** The lists behind the rules, shared with the iOS app: spec/tables.json. */
object Tables {
    class Lookalikes(val script: String, val letters: Map<String, String>)

    class Issuer(val range: IntRange, val region: String)

    private val json = JSONObject(resource("tables.json"))

    val trackerNames = strings("trackerNames").toSet()
    val trackerPrefixes = strings("trackerPrefixes")
    val everydayPrefixes = strings("everydayPrefixes").toSet()
    val shortLinks = strings("shortLinks").toSet()
    val privateSchemes = strings("privateSchemes").toSet()
    val privateFirstLines = strings("privateFirstLines").toSet()
    val privateStarts = strings("privateStarts")
    val lookalikes =
        json.getJSONArray("lookalikes").objects().map { table ->
            val letters = table.getJSONObject("letters")
            Lookalikes(
                table.getString("script"),
                letters.keys().asSequence().associateWith { letters.getString(it) },
            )
        }
    /** How long a GS1 field is, by the first two digits of its name. Others end at a separator. */
    val gs1Lengths =
        json.getJSONObject("gs1Lengths").let { lengths ->
            lengths.keys().asSequence().associateWith { lengths.getInt(it) }
        }
    val issuers =
        json.getJSONArray("issuers").objects().map {
            Issuer(it.getInt("from")..it.getInt("to"), it.getString("region"))
        }

    /** A file of spec/, which the build puts next to the code. */
    fun resource(name: String): String =
        checkNotNull(Tables::class.java.getResourceAsStream("/$name")) { name }
            .bufferedReader()
            .use { it.readText() }

    private fun strings(name: String): List<String> =
        json.getJSONArray(name).let { list -> List(list.length()) { list.getString(it) } }
}

internal fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
