package at.stefl.tally

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import at.stefl.tally.count.CountScreen
import at.stefl.tally.explain.Explainer
import at.stefl.tally.explain.ResourceWords
import at.stefl.tally.recent.RecentScreen
import at.stefl.tally.recent.SettingsScreen
import at.stefl.tally.scan.PictureSource
import at.stefl.tally.scan.ScanModel
import at.stefl.tally.scan.ScannerScreen

class MainActivity : ComponentActivity() {
    private val app: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) take(intent)
        setContent {
            // The words change with the language of the phone.
            val configuration = LocalConfiguration.current
            val resources = LocalResources.current
            val explainer = remember(configuration.locales) { Explainer(ResourceWords(resources)) }
            CompositionLocalProvider(LocalApp provides app, LocalExplainer provides explainer) {
                TallyTheme { Root() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent)
    }

    /** A shortcut, or a picture or PDF from another app. */
    private fun take(intent: Intent) {
        when (intent.action) {
            ACTION_SCAN -> start(ScanModel.Mode.SCAN)
            ACTION_COUNT -> start(ScanModel.Mode.COUNT)
            Intent.ACTION_VIEW -> intent.data?.let { show(it, intent) }
            Intent.ACTION_SEND ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let {
                    show(it, intent)
                }
        }
    }

    private fun show(uri: Uri, intent: Intent) {
        // Only what another app hands over, never a file of this app.
        if (uri.scheme != "content" || uri.authority == "$packageName.files") return
        app.scan.isDemo = BuildConfig.DEBUG && intent.getBooleanExtra("demo", false)
        app.show(uri)
    }

    private fun start(mode: ScanModel.Mode) {
        while (app.scan.back()) Unit
        app.scan.change(mode)
        app.screen = AppModel.Screen.CAMERA
    }

    private companion object {
        const val ACTION_SCAN = "at.stefl.tally.SCAN"
        const val ACTION_COUNT = "at.stefl.tally.COUNT"
    }

    private enum class Access {
        NOT_ASKED,
        READY,
        DENIED,
        MISSING,
    }

    private fun access(isDenied: Boolean): Access =
        when {
            !packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) -> Access.MISSING
            checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED ->
                Access.READY
            isDenied -> Access.DENIED
            else -> Access.NOT_ASKED
        }

    @Composable
    private fun Root() {
        val preferences = app.preferences
        var access by remember { mutableStateOf(access(preferences.isDenied)) }
        val photos = rememberLauncherForActivityResult(PickVisualMedia()) { it?.let(app::show) }
        val files = rememberLauncherForActivityResult(OpenDocument()) { it?.let(app::show) }
        val camera =
            rememberLauncherForActivityResult(RequestPermission()) {
                // A yes can be for once only. Then the app asks again next time.
                preferences.deny(!it)
                access = access(!it)
            }
        val source =
            PictureSource(
                { photos.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                { files.launch(arrayOf("image/*", "application/pdf")) },
            )
        LifecycleResumeEffect(Unit) {
            access = access(preferences.isDenied)
            app.refresh()
            onPauseOrDispose { app.scan.isLightOn = false }
        }

        val showsPicture =
            app.screen == AppModel.Screen.CAMERA &&
                (access == Access.READY || app.scan.photo != null || app.isReading)
        val isDark = isSystemInDarkTheme() || showsPicture
        LaunchedEffect(isDark) {
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            bars.isAppearanceLightStatusBars = !isDark
            bars.isAppearanceLightNavigationBars = !isDark
        }
        BackHandler(app.screen != AppModel.Screen.CAMERA) {
            app.screen =
                if (app.screen == AppModel.Screen.SETTINGS) AppModel.Screen.RECENT
                else AppModel.Screen.CAMERA
        }
        when (app.screen) {
            AppModel.Screen.RECENT -> RecentScreen()
            AppModel.Screen.SETTINGS -> SettingsScreen()
            AppModel.Screen.COUNT -> CountScreen()
            AppModel.Screen.CAMERA ->
                if (showsPicture) {
                    ScannerScreen(source)
                } else if (access == Access.NOT_ASKED) {
                    WelcomeScreen(source) { camera.launch(Manifest.permission.CAMERA) }
                } else if (access == Access.MISSING) {
                    MissingScreen(source)
                } else {
                    DeniedScreen(source) {
                        startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                "package:$packageName".toUri(),
                            )
                        )
                    }
                }
        }
    }
}
