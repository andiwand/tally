package at.stefl.tally.label

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import at.stefl.tally.Icons
import at.stefl.tally.LocalApp
import at.stefl.tally.LocalExplainer
import at.stefl.tally.MainButton
import at.stefl.tally.R
import at.stefl.tally.RoundIcon
import at.stefl.tally.count.ProductNames
import at.stefl.tally.explain.Code
import at.stefl.tally.explain.Reading
import at.stefl.tally.explain.Reading.Action
import at.stefl.tally.explain.Wifi
import at.stefl.tally.scan.CodeImage

/**
 * The label of a code: its kind, the one line that matters, one sentence, the details, one action.
 * [notes] is off when it is read again from Recent, which must not move it to the top.
 */
@Composable
fun LabelCard(
    code: Code,
    modifier: Modifier = Modifier,
    notes: Boolean = true,
    pictureModifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    val app = LocalApp.current
    val reading = app.reading(code, LocalExplainer.current)
    var showsSecrets by remember(code) { mutableStateOf(false) }
    var message by remember(code) { mutableStateOf<Int?>(null) }
    LaunchedEffect(code) {
        if (notes) app.recent.note(code, reading.isPrivate, app.preferences.keepsRecent)
    }
    // Android takes a picture of the app when it leaves the screen.
    LifecycleResumeEffect(code) { onPauseOrDispose { showsSecrets = false } }

    Column(modifier.padding(20.dp)) {
        header?.let { Box(Modifier.padding(bottom = 14.dp)) { it() } }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    val berry = MaterialTheme.colorScheme.primary
                    Icon(Icons.of(reading.icon), null, Modifier.size(18.dp), berry)
                    Text(
                        reading.kind,
                        color = berry,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.W600,
                    )
                }
                Text(
                    // A site keeps together: "pay-ticket" does not break at its hyphen.
                    reading.title.replace('-', '\u2011'),
                    Modifier.testTag("title").semantics {
                        heading()
                        contentDescription = reading.title
                    },
                    fontSize = if (reading.title.length > 16) 22.sp else 27.sp,
                    lineHeight = if (reading.title.length > 16) 28.sp else 34.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            CodePicture(code, 86.dp, pictureModifier)
        }
        Note(reading, Modifier.padding(top = 10.dp))
        Rows(reading, showsSecrets, Modifier.padding(top = 13.dp)) { showsSecrets = !showsSecrets }
        TearLine(Modifier.padding(top = 6.dp, bottom = 14.dp))
        Buttons(code, reading) { message = it }
        Text(
            message?.let { stringResource(it) } ?: keepLine(code, reading),
            Modifier.fillMaxWidth().padding(top = 12.dp).semantics {
                liveRegion = LiveRegionMode.Polite
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** A code, always black on white, so that others can scan it in dark mode too. */
@Composable
fun CodePicture(code: Code, side: Dp, modifier: Modifier = Modifier) {
    val image = remember(code) { CodeImage.of(code)?.asImageBitmap() } ?: return
    val isLinear = code.symbology.isLinear
    val shape = if (isLinear) Modifier.size(side * 1.35f, side * 0.6f) else Modifier.size(side)
    Image(
        image,
        null,
        modifier.then(shape).background(Color.White),
        // Bars have no height of their own: they fill the frame.
        contentScale = if (isLinear) ContentScale.FillBounds else ContentScale.Fit,
        filterQuality = FilterQuality.None,
    )
}

@Composable
private fun Note(reading: Reading, modifier: Modifier) {
    if (!reading.isUnusual) return Text(reading.note, modifier, fontSize = 15.sp)
    val berry = MaterialTheme.colorScheme.primary
    Row(
        modifier
            .fillMaxWidth()
            .background(berry.copy(alpha = 0.13f), RoundedCornerShape(14.dp))
            .padding(12.dp, 11.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Icon(Icons.eye, stringResource(R.string.unusual), Modifier.size(20.dp), berry)
        Text(reading.note, fontSize = 15.sp)
    }
}

@Composable
private fun Rows(
    reading: Reading,
    showsSecrets: Boolean,
    modifier: Modifier,
    toggle: () -> Unit,
) {
    val isLarge = LocalDensity.current.fontScale > 1.5f
    Column(modifier) {
        for (row in reading.rows) {
            HorizontalDivider()
            val name: @Composable (Modifier) -> Unit = {
                Text(
                    row.name,
                    it,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                )
            }
            val value: @Composable (Modifier) -> Unit = {
                Value(
                    row,
                    showsSecrets,
                    if (isLarge) TextAlign.Start else TextAlign.End,
                    it,
                    toggle,
                )
            }
            if (isLarge) {
                Column(Modifier.padding(vertical = 11.dp)) {
                    name(Modifier)
                    value(Modifier)
                }
            } else {
                Row(
                    Modifier.padding(vertical = 11.dp),
                    Arrangement.spacedBy(16.dp),
                    Alignment.CenterVertically,
                ) {
                    name(Modifier.widthIn(max = 150.dp))
                    value(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Value(
    row: Reading.Row,
    showsSecrets: Boolean,
    align: TextAlign,
    modifier: Modifier,
    toggle: () -> Unit,
) {
    if (!row.isSecret) {
        SelectionContainer(modifier) {
            Text(
                row.value,
                Modifier.fillMaxWidth(),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = align,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val hidden = stringResource(R.string.hidden)
        Text(
            if (showsSecrets) row.value else "••••••••",
            Modifier.weight(1f).semantics { if (!showsSecrets) contentDescription = hidden },
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = align,
        )
        val name = if (showsSecrets) R.string.hide_secret else R.string.show_secret
        IconButton(toggle, Modifier.testTag("secret")) {
            Icon(
                if (showsSecrets) Icons.eyeOff else Icons.eye,
                stringResource(name, row.name),
                Modifier.size(22.dp),
                MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Where the label would be torn off. */
@Composable
private fun TearLine(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(2.dp)) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
        val y = size.height / 2
        drawLine(color, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), pathEffect = dash)
    }
}

@Composable
private fun keepLine(code: Code, reading: Reading): String {
    val app = LocalApp.current
    val days = app.preferences.keepDays
    return when {
        app.recent.entry(code)?.isPinned == true -> stringResource(R.string.keep_pinned)
        reading.isPrivate -> stringResource(R.string.keep_private)
        !app.preferences.keepsRecent -> stringResource(R.string.keep_off)
        else -> stringResource(R.string.keep_days, pluralStringResource(R.plurals.days, days, days))
    }
}

@Composable
private fun Buttons(code: Code, reading: Reading, say: (Int) -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    val actions = remember(context) { Actions(context) }
    val image = remember(code) { CodeImage.of(code) }
    var isLarge by rememberSaveable(code.payload) { mutableStateOf(false) }
    var asksForEntry by remember { mutableStateOf(false) }
    var asksForName by rememberSaveable { mutableStateOf(false) }
    val isPinned = app.recent.entry(code)?.isPinned == true

    fun copy(text: String) {
        actions.copy(text, reading.isPrivate)
        say(if (reading.isPrivate) R.string.copied_private else R.string.copied)
    }
    fun joinByHand(wifi: Wifi) {
        actions.copy(wifi.password ?: wifi.name, isPrivate = true)
        say(R.string.wifi_failed)
        actions.openWifiSettings()
    }
    val join =
        rememberLauncherForActivityResult(StartActivityForResult()) {
            if (it.resultCode == Activity.RESULT_OK) say(R.string.wifi_saved)
        }
    fun check(isOpened: Boolean) {
        if (!isOpened) say(R.string.no_app)
    }
    fun act() {
        when (val action = reading.action) {
            is Action.Open -> check(actions.open(action.url))
            is Action.Copy -> copy(action.text)
            is Action.Add -> check(actions.add(action.card))
            is Action.Search -> check(actions.search(action.words))
            is Action.ShowCode -> if (image == null) copy(reading.copyText) else isLarge = true
            is Action.AddToCalendar ->
                if (action.entries.size > 1) asksForEntry = true
                else check(actions.addToCalendar(action.entries.first()))
            is Action.Join -> {
                val intent = actions.joinIntent(action.wifi)
                try {
                    if (intent == null) joinByHand(action.wifi) else join.launch(intent)
                } catch (_: android.content.ActivityNotFoundException) {
                    joinByHand(action.wifi)
                }
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        val cannotShow = reading.action == Action.ShowCode && image == null
        val name = if (cannotShow) stringResource(R.string.copy_text) else reading.actionName
        MainButton(name, Modifier.weight(1f).testTag("action"), ::act)
        val named = reading.itemKey?.let { it in app.names.names } == true
        MoreButton(
            listOfNotNull(
                Triple(R.string.copy, Icons.copy) { copy(reading.copyText) },
                Triple(R.string.share, Icons.share) { check(actions.share(reading.copyText)) },
                if (reading.itemKey == null) null
                else
                    Triple(if (named) R.string.change_name else R.string.give_name, Icons.edit) {
                        asksForName = true
                    },
                if (image == null) null
                else Triple(R.string.show_large, Icons.large) { isLarge = true },
            )
        )
        val pinState = stringResource(if (isPinned) R.string.pinned else R.string.pin)
        RoundIcon(
            if (isPinned) Icons.pinned else Icons.pin,
            stringResource(R.string.pin_in_recent),
            if (isPinned) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant,
            if (isPinned) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface,
            Modifier.clip(CircleShape)
                .clickable(role = Role.Button) {
                    if (isPinned) {
                        app.recent.unpin(code, reading.isPrivate, app.preferences.keepsRecent)
                    } else {
                        app.recent.pin(code)
                    }
                }
                .testTag("pin")
                .semantics { stateDescription = pinState },
        )
    }

    if (isLarge) LargeCode(code, reading.title) { isLarge = false }
    if (asksForEntry) {
        val entries = (reading.action as? Action.AddToCalendar)?.entries ?: emptyList()
        AlertDialog(
            { asksForEntry = false },
            confirmButton = {
                TextButton({ asksForEntry = false }) { Text(stringResource(R.string.cancel)) }
            },
            title = { Text(stringResource(R.string.which_one)) },
            text = {
                Column {
                    for (entry in entries) {
                        TextButton(
                            {
                                asksForEntry = false
                                check(actions.addToCalendar(entry))
                            },
                            Modifier.fillMaxWidth(),
                        ) {
                            Text(entry.label, Modifier.fillMaxWidth(), fontSize = 17.sp)
                        }
                    }
                }
            },
        )
    }
    val key = reading.itemKey
    if (asksForName && key != null) NameDialog(key) { asksForName = false }
}

@Composable
private fun MoreButton(items: List<Triple<Int, ImageVector, () -> Unit>>) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        RoundIcon(
            Icons.share,
            stringResource(R.string.more),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurface,
            Modifier.clip(CircleShape)
                .clickable(role = Role.Button) { isOpen = true }
                .testTag("more"),
        )
        DropdownMenu(isOpen, { isOpen = false }) {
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
private fun NameDialog(key: String, close: () -> Unit) {
    val names = LocalApp.current.names
    var name by rememberSaveable { mutableStateOf(names.names[key] ?: "") }
    AlertDialog(
        close,
        confirmButton = {
            TextButton({
                names.set(name, key)
                close()
            }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
        title = { Text(stringResource(R.string.name_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.name_note))
                OutlinedTextField(
                    name,
                    { name = it.take(ProductNames.LONGEST) },
                    Modifier.fillMaxWidth().testTag("name"),
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                )
            }
        },
    )
}
