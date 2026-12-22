package at.stefl.tally.label

import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import at.stefl.tally.MainButton
import at.stefl.tally.R
import at.stefl.tally.TallyTheme
import at.stefl.tally.explain.Code
import at.stefl.tally.scan.CodeImage

/** The code as large as the screen, for another phone to scan. Always light. */
@Composable
fun LargeCode(code: Code, title: String, close: () -> Unit) {
    val image = remember(code) { CodeImage.of(code) } ?: return
    val context = LocalContext.current
    Dialog(
        close,
        DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        // Only this window is bright, so nothing has to be put back.
        SideEffect {
            window?.attributes =
                window.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
                }
        }
        TallyTheme(isDark = false) {
            Column(
                Modifier.fillMaxSize()
                    .background(Color.White)
                    .safeDrawingPadding()
                    .padding(horizontal = 34.dp),
                Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                Alignment.CenterHorizontally,
            ) {
                // Bars have no height of their own: they fill the frame.
                val isBars = image.height == 1
                val shape =
                    if (isBars) Modifier.height(140.dp)
                    else Modifier.aspectRatio(image.width.toFloat() / image.height)
                Image(
                    image.asImageBitmap(),
                    null,
                    Modifier.weight(1f, fill = false)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .then(shape),
                    contentScale = if (isBars) ContentScale.FillBounds else ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                )
                Text(
                    title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.large_note),
                    Modifier.padding(bottom = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                )
                MainButton(stringResource(R.string.share), Modifier.widthIn(max = 420.dp)) {
                    CodeImage.large(code)?.let { Actions(context).share(it) }
                }
                TextButton(close, Modifier.heightIn(min = 48.dp)) {
                    Text(
                        stringResource(R.string.close),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
