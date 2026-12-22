package at.stefl.tally

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** The switches in Settings. None of them holds anything from a code. */
class Preferences(private val store: SharedPreferences) {
    var vibrates by mutableStateOf(store.getBoolean("vibrates", true))
        private set

    var cleansLinks by mutableStateOf(store.getBoolean("cleansLinks", true))
        private set

    var keepsRecent by mutableStateOf(store.getBoolean("keepsRecent", true))
        private set

    var keepDays by mutableStateOf(store.getInt("keepDays", 30))
        private set

    /**
     * The person said no to the camera. After that, only the settings of Android can turn it on.
     */
    var isDenied = store.getBoolean("isDenied", false)
        private set

    fun deny(value: Boolean) {
        isDenied = value
        store.edit { putBoolean("isDenied", value) }
    }

    fun vibrate(value: Boolean) {
        vibrates = value
        store.edit { putBoolean("vibrates", value) }
    }

    fun cleanLinks(value: Boolean) {
        cleansLinks = value
        store.edit { putBoolean("cleansLinks", value) }
    }

    fun keepRecent(value: Boolean) {
        keepsRecent = value
        store.edit { putBoolean("keepsRecent", value) }
    }

    fun keepFor(days: Int) {
        keepDays = days
        store.edit { putInt("keepDays", days) }
    }

    companion object {
        val days = listOf(1, 7, 30)
    }
}
