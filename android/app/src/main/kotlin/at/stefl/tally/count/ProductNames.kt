package at.stefl.tally.count

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import at.stefl.tally.PrivateFile
import java.io.IOException
import java.security.GeneralSecurityException
import org.json.JSONException
import org.json.JSONObject

/**
 * What the user calls their products. A name belongs to the product number, so it shows up on every
 * tag, label and list.
 */
class ProductNames(private val file: PrivateFile) {
    var names by mutableStateOf(emptyMap<String, String>())
        private set

    private var isLoaded = false

    init {
        load()
    }

    fun load() {
        if (isLoaded) return
        try {
            names = (file.read()?.let(::decode) ?: emptyMap()) + names
            isLoaded = true
        } catch (_: IOException) {} catch (_: GeneralSecurityException) {}
    }

    /** An empty name takes the name away. */
    fun set(name: String, key: String) {
        val short = name.trim().take(LONGEST)
        names = if (short.isEmpty()) names - key else names + (key to short)
        save()
    }

    fun deleteAll() {
        names = emptyMap()
        isLoaded = true
        save()
    }

    private fun save() {
        if (!isLoaded) return
        if (names.isEmpty()) file.delete() else file.write(JSONObject(names).toString())
    }

    companion object {
        const val LONGEST = 60

        private fun decode(text: String): Map<String, String> =
            try {
                val json = JSONObject(text)
                json.keys().asSequence().associateWith { json.getString(it) }
            } catch (_: JSONException) {
                emptyMap()
            }
    }
}
