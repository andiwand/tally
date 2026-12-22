package at.stefl.tally.recent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.stefl.tally.AppModel
import at.stefl.tally.EmptyList
import at.stefl.tally.Icons
import at.stefl.tally.ListScreen
import at.stefl.tally.LocalApp
import at.stefl.tally.LocalExplainer
import at.stefl.tally.R
import at.stefl.tally.SectionNote
import at.stefl.tally.SectionTitle
import at.stefl.tally.explain.Reading
import at.stefl.tally.explain.ResourceWords
import at.stefl.tally.label.CodePicture
import at.stefl.tally.label.LabelCard
import at.stefl.tally.scan.CodeImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

/** What was read, by day. A tap reads a code again, offline. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentScreen() {
    val app = LocalApp.current
    val explainer = LocalExplainer.current
    val days = app.preferences.keepDays
    val span = pluralStringResource(R.plurals.days, days, days)
    var search by rememberSaveable { mutableStateOf("") }
    var opened by remember { mutableStateOf<RecentStore.Entry?>(null) }
    val entries = app.recent.entries

    ListScreen(
        stringResource(R.string.recent),
        { app.screen = AppModel.Screen.CAMERA },
        {
            IconButton({ app.screen = AppModel.Screen.SETTINGS }, Modifier.testTag("settings")) {
                Icon(Icons.settings, stringResource(R.string.settings))
            }
        },
    ) { padding ->
        if (entries.isEmpty()) {
            if (app.preferences.keepsRecent) {
                val text = stringResource(R.string.recent_empty, span)
                EmptyList(stringResource(R.string.nothing_yet), text, padding)
            } else {
                val text = stringResource(R.string.recent_off_text)
                EmptyList(stringResource(R.string.recent_off), text, padding)
            }
            return@ListScreen
        }
        val found = entries.filter { matches(app.reading(it.code, explainer), search) }
        val here = ZoneId.systemDefault()
        val groups = found.groupBy { Instant.ofEpochMilli(it.time).atZone(here).toLocalDate() }
        LazyColumn(
            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding =
                PaddingValues(12.dp, 0.dp, 12.dp, padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "search") { SearchField(search) { search = it } }
            if (found.isEmpty()) {
                item(key = "none") { SectionNote(stringResource(R.string.nothing_found)) }
            }
            for ((day, group) in groups) {
                item(key = day.toString()) { SectionTitle(nameOf(day)) }
                items(group, { it.code.symbology.id + it.code.payload }) { entry ->
                    EntryRow(entry, app.reading(entry.code, explainer)) { opened = entry }
                }
            }
            item(key = "note") { SectionNote(stringResource(R.string.recent_footer, span)) }
        }
    }
    opened?.let { entry ->
        ModalBottomSheet({ opened = null }, containerColor = MaterialTheme.colorScheme.surface) {
            LabelCard(entry.code, Modifier.verticalScroll(rememberScrollState()), notes = false)
        }
    }
}

/** Every word has to be there. What is private is found only by what the list shows of it. */
internal fun matches(reading: Reading, search: String): Boolean {
    val words = search.split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return true
    val open =
        if (reading.isPrivate) emptyList()
        else
            listOf(reading.title, reading.copyText) +
                reading.rows.flatMap { listOf(it.name, it.value) }
    val all = (listOf(reading.kind, reading.cover ?: "") + open).joinToString("\n")
    return words.all { all.contains(it, ignoreCase = true) }
}

@Composable
private fun SearchField(text: String, change: (String) -> Unit) =
    OutlinedTextField(
        text,
        change,
        Modifier.fillMaxWidth().testTag("search"),
        placeholder = { Text(stringResource(R.string.search)) },
        leadingIcon = { Icon(Icons.search, null, Modifier.size(22.dp)) },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        colors =
            OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = Color.Transparent,
            ),
    )

@Composable
private fun nameOf(day: LocalDate): String {
    val resources = LocalResources.current
    val today = LocalDate.now()
    return when (day) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> ResourceWords(resources).date(day, "EEEEdMMMM")
    }
}

/** A swipe to the end pins, a swipe back deletes. */
@Composable
private fun EntryRow(entry: RecentStore.Entry, reading: Reading, open: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val state = rememberSwipeToDismissBoxState()
    val delete = stringResource(R.string.delete)
    val pin = stringResource(if (entry.isPinned) R.string.unpin else R.string.pin)

    fun togglePin() {
        if (entry.isPinned) {
            app.recent.unpin(entry.code, reading.isPrivate, app.preferences.keepsRecent)
        } else {
            app.recent.pin(entry.code)
        }
    }
    val colors = MaterialTheme.colorScheme
    SwipeToDismissBox(
        state,
        backgroundContent = {
            val isPin = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                Modifier.fillMaxSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isPin) colors.onSurfaceVariant else colors.primary)
                    .padding(horizontal = 24.dp),
                if (isPin) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Icon(if (isPin) Icons.pin else Icons.delete, null, tint = colors.surface)
            }
        },
        onDismiss = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                app.recent.delete(entry)
            } else {
                togglePin()
                scope.launch { state.reset() }
            }
        },
    ) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .clickable(onClick = open)
                .testTag("entry")
                .semantics {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(pin) {
                                togglePin()
                                true
                            },
                            CustomAccessibilityAction(delete) {
                                app.recent.delete(entry)
                                true
                            },
                        )
                }
                .padding(10.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            val hasPicture = remember(entry.code) { CodeImage.of(entry.code) != null }
            Box(
                Modifier.size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (hasPicture) Color.White else colors.surfaceVariant),
                Alignment.Center,
            ) {
                if (hasPicture)
                    CodePicture(entry.code, if (entry.code.symbology.isLinear) 36.dp else 46.dp)
                else Icon(Icons.of(reading.icon), null, Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(
                    if (reading.isPrivate) reading.kind else reading.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val time =
                    ResourceWords(LocalResources.current).time(Instant.ofEpochMilli(entry.time))
                Text(
                    reading.cover ?: (reading.kind + " · " + time),
                    color = colors.onSurfaceVariant,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (entry.isPinned) {
                Icon(
                    Icons.pinned,
                    stringResource(R.string.pinned),
                    Modifier.size(20.dp),
                    colors.primary,
                )
            }
        }
    }
}
