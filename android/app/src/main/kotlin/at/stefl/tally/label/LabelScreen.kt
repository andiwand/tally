package at.stefl.tally.label

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import at.stefl.tally.Glass
import at.stefl.tally.Icons
import at.stefl.tally.LocalApp
import at.stefl.tally.LocalExplainer
import at.stefl.tally.R
import at.stefl.tally.RoundIcon
import at.stefl.tally.scan.TagTracker
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** How far a label is up: 0 while its code is still in the picture, 1 when it has landed. */
class Flight {
    val progress = Animatable(0f)

    suspend fun open() = progress.animateTo(1f, tween(450, easing = landing))

    suspend fun close() = progress.animateTo(0f, tween(250))

    private companion object {
        val landing = CubicBezierEasing(0.3f, 1.1f, 0.35f, 1f)
    }
}

/**
 * The open label over the frozen picture. The code lifts off the picture and lands on the label.
 * [onHeight] gets the part of the screen that the label covers.
 */
@Composable
fun LabelScreen(
    tags: List<TagTracker.Tag>,
    selected: TagTracker.Tag,
    flight: Flight,
    height: Dp,
    onHeight: (Dp) -> Unit,
    close: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var drag by remember { mutableFloatStateOf(0f) }
    var target by remember { mutableStateOf<Rect?>(null) }
    val code = selected.code.code
    val isUp = flight.progress.value >= 1f
    val title = stringResource(R.string.reads_code)
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LaunchedEffect(Unit) { flight.open() }
    Box(Modifier.fillMaxSize().semantics { paneTitle = title }) {
        RoundIcon(
            Icons.close,
            stringResource(R.string.back),
            Glass,
            Color.White,
            Modifier.safeDrawingPadding()
                .padding(start = 22.dp, top = 8.dp)
                .graphicsLayer { alpha = flight.progress.value }
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = close)
                .testTag("back"),
        )
        Surface(
            Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(10.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .heightIn(max = height * 0.8f)
                .onSizeChanged {
                    onHeight(with(density) { it.height.toDp() } + 10.dp + bottom)
                }
                .offset { IntOffset(0, drag.roundToInt()) }
                .graphicsLayer { alpha = flight.progress.value }
                .draggable(
                    rememberDraggableState { drag = maxOf(0f, drag + it) },
                    Orientation.Vertical,
                    onDragStopped = { speed ->
                        val isFar = drag > with(density) { 90.dp.toPx() }
                        if (isFar || speed > 1500f && drag > 0) close()
                        else scope.launch { Animatable(drag).animateTo(0f) { drag = value } }
                    },
                ),
            shape = RoundedCornerShape(34.dp),
            shadowElevation = 12.dp,
        ) {
            LabelCard(
                code,
                Modifier.verticalScroll(rememberScrollState()),
                pictureModifier =
                    Modifier.onGloballyPositioned { target = it.boundsInRoot() }
                        .graphicsLayer { alpha = if (isUp) 1f else 0f },
                header = if (tags.size > 1) ({ Picker(tags, selected) }) else null,
            )
        }
        val to = target
        if (!isUp && to != null && to.width > 0) {
            // The code on its way.
            val from =
                with(selected.code.box) { center * density.density to width * density.density }
            CodePicture(
                code,
                86.dp,
                Modifier.offset { IntOffset(to.left.roundToInt(), to.top.roundToInt()) }
                    .graphicsLayer {
                        val progress = flight.progress.value
                        translationX = lerp(from.first.x - to.center.x, 0f, progress)
                        translationY = lerp(from.first.y - to.center.y, 0f, progress)
                        val scale = lerp(maxOf(from.second, 20f) / to.width, 1f, progress)
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }
    }
}

/** The other codes of the picture, without going back. */
@Composable
private fun Picker(tags: List<TagTracker.Tag>, selected: TagTracker.Tag) {
    val app = LocalApp.current
    val explainer = LocalExplainer.current
    val state = rememberLazyListState(tags.indexOf(selected).coerceAtLeast(0))
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        items(tags, { it.id }) { tag ->
            val isOn = tag.id == selected.id
            val reading = app.reading(tag.code.code, explainer)
            val colors = MaterialTheme.colorScheme
            Box(
                Modifier.heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(if (isOn) colors.onSurface else colors.surfaceVariant)
                    .clickable(role = Role.Tab) { app.scan.selected = tag.id }
                    .padding(horizontal = 16.dp)
                    .semantics {
                        this.selected = isOn
                        contentDescription = reading.kind + ", " + reading.tag
                    },
                Alignment.Center,
            ) {
                Text(
                    reading.tag,
                    color = if (isOn) colors.surface else colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
