package at.stefl.tally

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.stefl.tally.scan.PictureSource

/** The first start, before Android asks for the camera. */
@Composable
fun WelcomeScreen(source: PictureSource, ask: () -> Unit) =
    MessageScreen(
        R.string.welcome_title,
        R.string.welcome_text,
        R.string.use_camera,
        ask,
        listOf(
            R.string.choose_photo_instead to source.choosePhoto,
            R.string.choose_file to source.chooseFile,
        ),
        hasRecent = false,
    )

@Composable
fun DeniedScreen(source: PictureSource, openSettings: () -> Unit) =
    MessageScreen(
        R.string.denied_title,
        R.string.denied_text,
        R.string.open_settings,
        openSettings,
        listOf(
            R.string.choose_photo to source.choosePhoto,
            R.string.choose_file to source.chooseFile,
        ),
        hasRecent = true,
    )

@Composable
fun MissingScreen(source: PictureSource) =
    MessageScreen(
        R.string.missing_title,
        R.string.missing_text,
        R.string.choose_photo,
        source.choosePhoto,
        listOf(R.string.choose_file to source.chooseFile),
        hasRecent = true,
    )

/** A picture, a sentence, one button, and the ways to a photo. */
@Composable
private fun MessageScreen(
    title: Int,
    text: Int,
    button: Int,
    action: () -> Unit,
    others: List<Pair<Int, () -> Unit>>,
    hasRecent: Boolean,
) {
    val app = LocalApp.current
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()) {
        Column(
            Modifier.align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 420.dp)
                .padding(34.dp, 50.dp),
            Arrangement.Center,
            Alignment.CenterHorizontally,
        ) {
            if (hasRecent) Icon(Icons.camera, null, Modifier.size(64.dp), colors.primary)
            else Image(painterResource(R.drawable.logo), null, Modifier.size(124.dp))
            Text(
                stringResource(title),
                Modifier.padding(top = 22.dp, bottom = 10.dp).semantics { heading() },
                color = colors.onBackground,
                fontSize = 27.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(text),
                Modifier.padding(bottom = 26.dp),
                color = colors.onSurfaceVariant,
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
            )
            MainButton(stringResource(button), onClick = action)
            for ((name, other) in others) {
                TextButton(other, Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(name), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (hasRecent) {
            IconButton(
                { app.screen = AppModel.Screen.RECENT },
                Modifier.align(Alignment.TopEnd).padding(8.dp),
            ) {
                Icon(
                    Icons.clock,
                    stringResource(R.string.recent),
                    Modifier.size(26.dp),
                    colors.primary,
                )
            }
        }
    }
}
