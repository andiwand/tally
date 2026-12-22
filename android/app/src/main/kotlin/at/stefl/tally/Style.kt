package at.stefl.tally

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Only ever outlines a code. */
val Outline = Color(0xFFFFD60A)
/** Under the buttons on the picture. */
val Glass = Color(0x8C1C1C1E)

/** The colours of design/2026-12-22-full-design.html. Berry is primary, ink is onSurface. */
private val light =
    lightColorScheme(
        primary = Color(0xFFB3263E),
        onPrimary = Color.White,
        secondaryContainer = Color(0xFFEFEFF1),
        onSecondaryContainer = Color(0xFF111111),
        background = Color(0xFFF2F2F7),
        onBackground = Color(0xFF111111),
        surface = Color.White,
        onSurface = Color(0xFF111111),
        surfaceVariant = Color(0xFFEFEFF1),
        onSurfaceVariant = Color(0xFF66666C),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color(0xFFEFEFF1),
        outline = Color(0xFF8A8A90),
        outlineVariant = Color(0xFFCFCFD4),
        error = Color(0xFFB3263E),
    )
private val dark =
    darkColorScheme(
        primary = Color(0xFFFF7D92),
        onPrimary = Color(0xFF111111),
        secondaryContainer = Color(0xFF323236),
        onSecondaryContainer = Color(0xFFF5F5F7),
        background = Color.Black,
        onBackground = Color(0xFFF5F5F7),
        surface = Color(0xFF1C1C1E),
        onSurface = Color(0xFFF5F5F7),
        surfaceVariant = Color(0xFF323236),
        onSurfaceVariant = Color(0xFFA1A1A8),
        surfaceContainerLowest = Color(0xFF1C1C1E),
        surfaceContainerLow = Color(0xFF1C1C1E),
        surfaceContainer = Color(0xFF1C1C1E),
        surfaceContainerHigh = Color(0xFF1C1C1E),
        surfaceContainerHighest = Color(0xFF323236),
        outline = Color(0xFF7C7C82),
        outlineVariant = Color(0xFF3E3E42),
        error = Color(0xFFFF7D92),
    )

@Composable
fun TallyTheme(isDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) =
    MaterialTheme(if (isDark) dark else light, content = content)

/** The one black button of a screen. */
@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Button(
        onClick,
        modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(26.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.surface,
            ),
    ) {
        Text(
            text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }

/** What a round button looks like, on the picture or on a label. */
@Composable
fun RoundIcon(
    icon: ImageVector,
    description: String?,
    background: Color,
    color: Color,
    modifier: Modifier = Modifier,
) =
    Box(modifier.size(52.dp).clip(CircleShape).background(background), Alignment.Center) {
        Icon(icon, description, Modifier.size(23.dp), color)
    }
