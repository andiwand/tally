package at.stefl.tally.scan

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag as testTagOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.stefl.tally.AppModel
import at.stefl.tally.Glass
import at.stefl.tally.Icons
import at.stefl.tally.LocalApp
import at.stefl.tally.LocalExplainer
import at.stefl.tally.MainButton
import at.stefl.tally.Outline
import at.stefl.tally.R
import at.stefl.tally.RoundIcon
import at.stefl.tally.explain.Reading
import at.stefl.tally.label.Flight
import at.stefl.tally.label.LabelScreen
import kotlinx.coroutines.launch

/** The ways to a picture that is not from the camera. */
class PictureSource(val choosePhoto: () -> Unit, val chooseFile: () -> Unit)

private val tagStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
private val detailStyle = TextStyle(fontSize = 13.sp)

/** The picture with a tag on every code, live or from a photo, and the label of one of them. */
@Composable
fun ScannerScreen(source: PictureSource) {
    val app = LocalApp.current
    val scan = app.scan
    val scope = rememberCoroutineScope()
    val flight = remember(scan.selected == null) { Flight() }
    var labelHeight by remember { mutableStateOf(0.dp) }
    Vibration()

    fun close() {
        scope.launch {
            flight.close()
            scan.close()
        }
    }
    BackHandler(scan.photo != null || scan.isFrozen) {
        if (scan.selected != null) close() else scan.back()
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val size = Size(maxWidth.value, maxHeight.value)
        val height = maxHeight
        val all = scan.tags(size)
        val near =
            TagLayout.nearest(
                    all.map { TagLayout.Item(it.id, it.code.box, Size.Zero) },
                    size.center(),
                )
                .map { it.id }
        val tags = all.filter { it.id in near || it.id == scan.selected }
        val selected = tags.firstOrNull { it.id == scan.selected }
        val insets = WindowInsets.safeDrawing.asPaddingValues()

        Box(
            Modifier.fillMaxSize().graphicsLayer {
                // Up, but only as far as the label would cover the code, and never so far that the
                // code leaves at the top.
                val box = selected?.code?.box ?: return@graphicsLayer
                val free = size.height - labelHeight.value - 24
                val top = insets.calculateTopPadding().value + 16 - box.top
                val shift = minOf(0f, maxOf(free - box.bottom, top))
                translationY = shift * density * flight.progress.value
            }
        ) {
            Picture(scan)
            if (selected == null) Shades()
            val hasNoCode = scan.photo?.codes?.isEmpty() == true
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        val progress = if (selected == null) 0f else flight.progress.value
                        alpha = if (hasNoCode) 0.36f else 0.36f * progress
                        scaleY = 2f
                    }
                    .background(Color.Black)
            )
            val marked = if (selected == null) tags else listOf(selected)
            if (scan.isInPlace(size)) for (tag in marked) CornerMarks(tag.code)
            if (selected == null) {
                val hasCamera = scan.photo == null || scan.isDemo
                val top = insets.calculateTopPadding().value + 64
                val bottom = insets.calculateBottomPadding().value + if (hasCamera) 158f else 16f
                val bounds = Rect(8f, top, size.width - 8, maxOf(top + 48, size.height - bottom))
                Tags(tags, bounds)
            }
        }
        if (selected == null) {
            Controls(source, tags)
            if (scan.photo?.codes?.isEmpty() == true) {
                NoCode(source, Modifier.align(Alignment.BottomCenter))
            }
        } else {
            LabelScreen(tags, selected, flight, height, { labelHeight = it }, ::close)
        }
        if (app.isReading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), Color.White)
        }
    }
}

private fun Size.center() = Offset(width / 2, height / 2)

/** One short tick when a label opens, and for each code that is counted. */
@Composable
private fun Vibration() {
    val app = LocalApp.current
    val view = LocalView.current
    val total = app.counts.total
    val selected = app.scan.selected
    var last by remember { mutableIntStateOf(total) }
    var wasOpen by remember { mutableStateOf(selected != null) }
    LaunchedEffect(total, selected != null) {
        val isMore = total > last || (selected != null && !wasOpen)
        last = total
        wasOpen = selected != null
        if (!isMore || !app.preferences.vibrates) return@LaunchedEffect
        val kind =
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.VIRTUAL_KEY
        view.performHapticFeedback(kind)
    }
}

@Composable
private fun Picture(scan: ScanModel) {
    val photo = scan.photo
    if (photo != null) {
        val image = photo.image ?: return
        Image(
            remember(image) { image.asImageBitmap() },
            null,
            Modifier.fillMaxSize(),
            contentScale = if (scan.isDemo) ContentScale.Crop else ContentScale.Fit,
        )
        return
    }
    CameraView(
        isFrozen = scan.isFrozen,
        isLightOn = scan.isLightOn,
        onSeen = scan::see,
        onFrozen = { if (scan.isFrozen) scan.frozenPicture = it },
        onLightFound = { scan.hasLight = it },
    )
    val frozen = scan.frozenPicture ?: return
    Image(
        remember(frozen) { frozen.asImageBitmap() },
        null,
        Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
    )
}

/** The four corners of a code, open along its sides, a little outside of it. */
@Composable
private fun CornerMarks(code: SeenCode) =
    Canvas(Modifier.fillMaxSize()) {
        if (code.corners.size != 4) return@Canvas
        val outer =
            code.corners.map {
                val x = it.x + if (it.x > code.center.x) 6 else -6
                val y = it.y + if (it.y > code.center.y) 6 else -6
                Offset(x, y) * density
            }
        val path = Path()
        for ((index, corner) in outer.withIndex()) {
            val before = corner + (outer[(index + 3) % 4] - corner) * 0.25f
            val after = corner + (outer[(index + 1) % 4] - corner) * 0.25f
            path.moveTo(before.x, before.y)
            path.lineTo(corner.x, corner.y)
            path.lineTo(after.x, after.y)
        }
        val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(path, Outline, style = stroke)
    }

@Composable
private fun Tags(tags: List<TagTracker.Tag>, bounds: Rect) {
    val app = LocalApp.current
    val explainer = LocalExplainer.current
    val layout = remember { TagLayout() }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val isCounting = app.scan.mode == ScanModel.Mode.COUNT

    fun count(reading: Reading) = if (isCounting) reading.countKey?.let(app.counts::count) else null
    fun tap(tag: TagTracker.Tag, reading: Reading) {
        // While counting, a tap adds one more. What can't be counted opens as always.
        if (isCounting && reading.countKey != null) app.counts.add(tag.code.code)
        else app.scan.open(tag.id)
    }
    fun size(reading: Reading): Size {
        fun width(text: String, style: TextStyle) = measurer.measure(text, style).size.width
        val count = count(reading)
        val second =
            when {
                count != null -> width("× $count", tagStyle)
                reading.tagDetail != null -> width(reading.tagDetail, detailStyle)
                else -> null
            }
        val text = width(reading.tag, tagStyle) + (second ?: 0)
        val height = measurer.measure("X", tagStyle).size.height / density.density + 20
        val space = 22 + 20 + 8 + (if (second == null) 0 else 8) + 3
        return Size(minOf(text / density.density + space, bounds.width), maxOf(48f, height))
    }

    val readings = tags.associate { it.id to app.reading(it.code.code, explainer) }
    val items = tags.map { TagLayout.Item(it.id, it.code.box, size(readings.getValue(it.id))) }
    val frames = layout.place(items, bounds)
    for (tag in tags) {
        val reading = readings.getValue(tag.id)
        val frame = frames.getValue(tag.id)
        val box = tag.code.box
        val (width, height) = maxOf(box.width + 16, 48f) to maxOf(box.height + 16, 48f)
        // The code itself can be tapped as well.
        Box(
            Modifier.offset((box.center.x - width / 2).dp, (box.center.y - height / 2).dp)
                .size(width.dp, height.dp)
                .pointerInput(tag.id, reading, isCounting) {
                    detectTapGestures { tap(tag, reading) }
                }
        )
        TagButton(reading, count(reading), frame) { tap(tag, reading) }
    }
}

@Composable
private fun TagButton(reading: Reading, count: Int?, frame: Rect, tap: () -> Unit) {
    val hint = stringResource(if (count == null) R.string.reads_code else R.string.adds_one)
    val detail = count?.toString() ?: reading.tagDetail
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.offset(frame.left.dp, frame.top.dp)
            .size(frame.width.dp, frame.height.dp)
            .shadow(6.dp, RoundedCornerShape(13.dp))
            .background(colors.surface)
            .clickable(onClick = tap)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(reading.kind, reading.tag, detail).joinToString()
                role = Role.Button
                testTagOf = "tag"
                onClick(hint) {
                    tap()
                    true
                }
            }
            .padding(horizontal = 11.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Icon(Icons.of(reading.icon), null, Modifier.size(20.dp), colors.onSurface)
        Text(reading.tag, style = tagStyle, color = colors.onSurface, maxLines = 1)
        if (count != null) {
            Text("× $count", style = tagStyle, color = colors.primary, maxLines = 1)
        } else if (reading.tagDetail != null) {
            Text(
                reading.tagDetail,
                style = detailStyle,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Shades() =
    Box(Modifier.fillMaxSize()) {
        val top = listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent)
        val bottom = listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
        Box(Modifier.fillMaxWidth().height(130.dp).background(Brush.verticalGradient(top)))
        Box(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(220.dp)
                .background(Brush.verticalGradient(bottom))
        )
    }

@Composable
private fun Controls(source: PictureSource, tags: List<TagTracker.Tag>) {
    val app = LocalApp.current
    val scan = app.scan
    val hasCamera = scan.photo == null || scan.isDemo
    val isLive = hasCamera && !scan.isFrozen
    val isCounting = scan.mode == ScanModel.Mode.COUNT
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 8.dp, bottom = 16.dp)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            if (!isLive) {
                GlassButton(Icons.close, stringResource(R.string.back_to_camera)) { scan.back() }
            } else if (scan.hasLight || scan.isDemo) {
                GlassButton(Icons.torch, stringResource(R.string.light), scan.isLightOn) {
                    scan.isLightOn = !scan.isLightOn
                }
            }
            Hint(tags, hasCamera, isCounting, Modifier.align(Alignment.Center))
        }
        if (!hasCamera) return
        Column(
            Modifier.align(Alignment.BottomCenter).widthIn(max = 480.dp),
            Arrangement.spacedBy(10.dp),
            Alignment.CenterHorizontally,
        ) {
            ModeSwitch(scan.mode, scan::change)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 34.dp),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically,
            ) {
                PictureMenu(source)
                if (isCounting) {
                    RoundButton(stringResource(R.string.show_list), Icons.list, "list") {
                        app.screen = AppModel.Screen.COUNT
                    }
                } else {
                    val isOn = tags.isNotEmpty() && !scan.isFrozen
                    RoundButton(stringResource(R.string.freeze), null, "freeze", isOn) {
                        if (tags.size == 1) scan.open(tags.first().id) else scan.freeze()
                    }
                }
                GlassButton(Icons.clock, stringResource(R.string.recent), tag = "recent") {
                    app.screen = AppModel.Screen.RECENT
                }
            }
        }
    }
}

@Composable
private fun Hint(
    tags: List<TagTracker.Tag>,
    hasCamera: Boolean,
    isCounting: Boolean,
    modifier: Modifier,
) {
    val app = LocalApp.current
    val explainer = LocalExplainer.current
    val total = app.counts.total
    val text =
        when {
            app.scan.photo?.codes?.isEmpty() == true -> return
            isCounting && total > 0 -> stringResource(R.string.counted, total)
            tags.size > 1 && !isCounting -> stringResource(R.string.codes_tap_one, tags.size)
            !hasCamera -> stringResource(R.string.from_photo)
            tags.isEmpty() -> stringResource(R.string.point_at_code)
            else -> null
        }
    // TalkBack also says what the only code is, which its tag shows to everybody else.
    val spoken =
        text ?: app.reading(tags.first().code.code, explainer).let { it.kind + ": " + it.tag }
    Box(
        modifier
            .padding(horizontal = 60.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (text == null) Color.Transparent else Glass)
            .padding(15.dp, 7.dp)
            .clearAndSetSemantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = spoken
            }
    ) {
        Text(text ?: " ", style = tagStyle, color = Color.White, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PictureMenu(source: PictureSource) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        GlassButton(Icons.photo, stringResource(R.string.from_photo), tag = "picture") {
            isOpen = true
        }
        DropdownMenu(isOpen, { isOpen = false }) {
            val items =
                listOf(
                    Triple(R.string.choose_photo, Icons.photo, source.choosePhoto),
                    Triple(R.string.choose_file, Icons.file, source.chooseFile),
                )
            for ((name, icon, action) in items) {
                DropdownMenuItem(
                    { Text(stringResource(name)) },
                    {
                        isOpen = false
                        action()
                    },
                    leadingIcon = { Icon(icon, null, Modifier.size(22.dp)) },
                )
            }
        }
    }
}

@Composable
private fun GlassButton(
    icon: ImageVector,
    name: String,
    isOn: Boolean = false,
    tag: String = "",
    onClick: () -> Unit,
) =
    RoundIcon(
        icon,
        name,
        if (isOn) Color.White else Glass,
        if (isOn) Color.Black else Color.White,
        Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).testTag(tag),
    )

/** The large button of the camera. */
@Composable
private fun RoundButton(
    name: String,
    icon: ImageVector?,
    tag: String,
    isOn: Boolean = true,
    onClick: () -> Unit,
) =
    Box(
        Modifier.size(78.dp)
            .alpha(if (isOn) 1f else 0.5f)
            .clip(CircleShape)
            .border(4.dp, Color.White, CircleShape)
            .clickable(isOn, role = Role.Button, onClick = onClick)
            .testTag(tag)
            .semantics { contentDescription = name }
            .padding(8.dp)
            .background(Color.White, CircleShape),
        Alignment.Center,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(30.dp), Color.Black)
    }

/** Scan one code, or count many. */
@Composable
private fun ModeSwitch(mode: ScanModel.Mode, change: (ScanModel.Mode) -> Unit) =
    Row(Modifier.clip(CircleShape).background(Glass).padding(4.dp).selectableGroup()) {
        for (item in ScanModel.Mode.entries) {
            val isOn = item == mode
            val isScan = item == ScanModel.Mode.SCAN
            Box(
                Modifier.clip(CircleShape)
                    .background(if (isOn) Color.White else Color.Transparent)
                    .selectable(isOn, role = Role.Tab) { change(item) }
                    .testTag(if (isScan) "mode-scan" else "mode-count")
                    .heightIn(min = 40.dp)
                    .widthIn(min = 88.dp)
                    .padding(horizontal = 18.dp),
                Alignment.Center,
            ) {
                Text(
                    stringResource(if (isScan) R.string.scan else R.string.count),
                    style = tagStyle,
                    color = if (isOn) Color.Black else Color.White,
                )
            }
        }
    }

/** Shown instead of a label when a photo has no code. */
@Composable
private fun NoCode(source: PictureSource, modifier: Modifier) =
    Surface(
        modifier.navigationBarsPadding().padding(10.dp).widthIn(max = 480.dp).fillMaxWidth(),
        RoundedCornerShape(34.dp),
    ) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.no_code_title),
                Modifier.semantics { heading() },
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(stringResource(R.string.no_code_text), fontSize = 15.sp)
            MainButton(
                stringResource(R.string.choose_another_photo),
                Modifier.padding(top = 8.dp),
                source.choosePhoto,
            )
        }
    }
