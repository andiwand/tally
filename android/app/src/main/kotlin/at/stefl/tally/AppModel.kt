package at.stefl.tally

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.stefl.tally.count.CountStore
import at.stefl.tally.count.ProductNames
import at.stefl.tally.explain.Code
import at.stefl.tally.explain.Explainer
import at.stefl.tally.explain.Reading
import at.stefl.tally.recent.RecentStore
import at.stefl.tally.scan.PhotoReader
import at.stefl.tally.scan.ScanModel
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Everything that outlives a turn of the phone. */
class AppModel(application: Application) : AndroidViewModel(application) {
    enum class Screen {
        CAMERA,
        RECENT,
        SETTINGS,
        COUNT,
    }

    private val folder = application.noBackupFilesDir
    val preferences =
        Preferences(application.getSharedPreferences("settings", Context.MODE_PRIVATE))
    val recent = RecentStore(PrivateFile(File(folder, "recent")))
    val counts = CountStore(PrivateFile(File(folder, "count")))
    val names = ProductNames(PrivateFile(File(folder, "names")))
    val scan = ScanModel(counts)

    var screen by mutableStateOf(Screen.CAMERA)

    /** While a photo is read. */
    var isReading by mutableStateOf(false)
        private set

    private data class Question(
        val code: Code,
        val cleansLinks: Boolean,
        val names: Map<String, String>,
        val day: LocalDate,
        val explainer: Explainer,
    )

    private val readings = mutableMapOf<Question, Reading>()

    /** The words for a code. Every frame asks for them, so they are kept. */
    fun reading(code: Code, explainer: Explainer): Reading {
        val question =
            Question(code, preferences.cleansLinks, names.names, LocalDate.now(), explainer)
        if (readings.size > 200) readings.clear()
        return readings.getOrPut(question) {
            explainer.read(code, preferences.cleansLinks, names.names)
        }
    }

    fun show(uri: Uri) {
        screen = Screen.CAMERA
        isReading = true
        viewModelScope.launch {
            try {
                scan.show(PhotoReader.read(getApplication(), uri))
            } finally {
                isReading = false
            }
        }
    }

    /** The app came to the front. */
    fun refresh() {
        recent.load()
        counts.load()
        names.load()
        recent.deleteOld(preferences.keepDays)
        // What was shared an hour ago is with the other app by now.
        val old = System.currentTimeMillis() - 3_600_000
        File(getApplication<Application>().cacheDir, "shared")
            .listFiles { it.lastModified() < old }
            ?.forEach { it.delete() }
    }
}

val LocalApp = staticCompositionLocalOf<AppModel> { error("No app") }
val LocalExplainer = staticCompositionLocalOf<Explainer> { error("No words") }
