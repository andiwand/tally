package at.stefl.tally.recent

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import at.stefl.tally.PrivateFile
import at.stefl.tally.explain.Code
import at.stefl.tally.explain.Symbology
import at.stefl.tally.explain.objects
import java.io.IOException
import java.security.GeneralSecurityException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** What was read, in one encrypted file on this phone. The rules are in spec/recent.md. */
class RecentStore(private val file: PrivateFile) {
    /** [time] is in milliseconds since 1970. */
    data class Entry(val code: Code, val time: Long, val isPinned: Boolean = false)

    /** Newest first. */
    var entries by mutableStateOf(emptyList<Entry>())
        private set

    private var isLoaded = false

    init {
        load()
    }

    /** Tried again when the app comes to the front, because the file can be locked. */
    fun load() {
        if (isLoaded) return
        val old =
            try {
                file.read()?.let(::decode) ?: emptyList()
            } catch (_: IOException) {
                return
            } catch (_: GeneralSecurityException) {
                return
            }
        val known = entries.map { it.code }.toSet()
        entries = (entries + old.filter { it.code !in known }).sortedByDescending { it.time }
        isLoaded = true
    }

    fun entry(code: Code): Entry? = entries.firstOrNull { it.code == code }

    /** A code was read. Reading it again moves it to the top. */
    fun note(
        code: Code,
        isPrivate: Boolean,
        keeps: Boolean,
        time: Long = System.currentTimeMillis(),
    ) {
        val isPinned = entry(code)?.isPinned == true
        if (isPinned || (keeps && !isPrivate)) put(Entry(code, time, isPinned))
    }

    /** Pinning is a choice, so it also keeps what is private, and works while Recent is off. */
    fun pin(code: Code, time: Long = System.currentTimeMillis()) =
        put(Entry(code, entry(code)?.time ?: time, true))

    /** Without its pin, an entry stays only if it would have been kept. */
    fun unpin(code: Code, isPrivate: Boolean, keeps: Boolean) {
        val entry = entry(code) ?: return
        if (isPrivate || !keeps) delete(entry) else put(entry.copy(isPinned = false))
    }

    fun delete(entry: Entry) {
        entries = entries - entry
        save()
    }

    fun deleteAll() {
        entries = emptyList()
        isLoaded = true
        save()
    }

    fun deleteOld(days: Int, now: Long = System.currentTimeMillis()) {
        val kept = entries.filter { it.isPinned || it.time >= now - days * MILLIS_PER_DAY }
        if (kept.size == entries.size) return
        entries = kept
        save()
    }

    private fun put(entry: Entry) {
        entries = (entries.filter { it.code != entry.code } + entry).sortedByDescending { it.time }
        save()
    }

    private fun save() {
        if (!isLoaded) return
        if (entries.isEmpty()) file.delete() else file.write(encode(entries))
    }

    private companion object {
        const val MILLIS_PER_DAY = 86_400_000L

        fun encode(entries: List<Entry>): String {
            val list = JSONArray()
            for (entry in entries) {
                list.put(entry.code.toJson().put("time", entry.time).put("pin", entry.isPinned))
            }
            return list.toString()
        }

        fun decode(text: String): List<Entry> =
            try {
                JSONArray(text).objects().mapNotNull {
                    val code = codeOf(it) ?: return@mapNotNull null
                    Entry(code, it.getLong("time"), it.optBoolean("pin"))
                }
            } catch (_: JSONException) {
                emptyList()
            }
    }
}

internal fun Code.toJson(): JSONObject =
    JSONObject().put("text", payload).put("symbology", symbology.id)

internal fun codeOf(json: JSONObject): Code? =
    Symbology.of(json.optString("symbology"))?.let { Code(json.getString("text"), it) }
