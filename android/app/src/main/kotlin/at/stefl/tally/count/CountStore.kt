package at.stefl.tally.count

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import at.stefl.tally.PrivateFile
import at.stefl.tally.explain.Code
import at.stefl.tally.explain.Content
import at.stefl.tally.explain.objects
import at.stefl.tally.recent.codeOf
import at.stefl.tally.recent.toJson
import java.io.IOException
import java.security.GeneralSecurityException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The list of a count: how many of each thing. It stays until a new count begins. */
class CountStore(private val file: PrivateFile) {
    /** [key] is the product, whatever code it was in; [code] is the first one counted for it. */
    data class Line(val key: String, val code: Code, val count: Int)

    /** In the order in which they were first counted. */
    var lines by mutableStateOf(emptyList<Line>())
        private set

    /** Packs with a serial number, which count only once. */
    private var serials = emptySet<String>()
    private var isLoaded = false

    val total: Int
        get() = lines.sumOf { it.count }

    init {
        load()
    }

    fun load() {
        if (isLoaded) return
        try {
            val text = file.read()
            if (lines.isEmpty() && text != null) decode(text)
            isLoaded = true
        } catch (_: IOException) {} catch (_: GeneralSecurityException) {}
    }

    fun count(key: String): Int = lines.firstOrNull { it.key == key }?.count ?: 0

    /** Adds one. False when it can't be counted, or when this very pack was counted before. */
    fun add(code: Code): Boolean {
        val content = Content.of(code)
        val key = content.itemKey(code) ?: return false
        val serial = (content as? Content.Pack)?.pack?.let { it.serial ?: it.shipment }
        if (serial != null) {
            if ("$key $serial" in serials) return false
            serials = serials + "$key $serial"
        }
        lines =
            if (lines.any { it.key == key }) {
                lines.map { if (it.key == key) it.copy(count = it.count + 1) else it }
            } else {
                lines + Line(key, code, 1)
            }
        save()
        return true
    }

    /** Corrects a line by hand. At 0 it goes, and its packs can be counted again. */
    fun set(key: String, count: Int) {
        if (count > 0) {
            lines = lines.map { if (it.key == key) it.copy(count = count) else it }
        } else {
            lines = lines.filter { it.key != key }
            serials = serials.filterNot { it.startsWith("$key ") }.toSet()
        }
        save()
    }

    fun clear() {
        lines = emptyList()
        serials = emptySet()
        isLoaded = true
        save()
    }

    private fun save() {
        if (!isLoaded) return
        if (lines.isEmpty()) return file.delete()
        val list = JSONArray()
        for (line in lines) {
            list.put(line.code.toJson().put("key", line.key).put("count", line.count))
        }
        val json = JSONObject().put("lines", list).put("serials", JSONArray(serials))
        file.write(json.toString())
    }

    private fun decode(text: String) {
        try {
            val json = JSONObject(text)
            val list = json.getJSONArray("serials")
            lines =
                json.getJSONArray("lines").objects().mapNotNull { line ->
                    codeOf(line)?.let { Line(line.getString("key"), it, line.getInt("count")) }
                }
            serials = List(list.length()) { list.getString(it) }.toSet()
        } catch (_: JSONException) {
            // Nothing that this app wrote.
        }
    }
}
