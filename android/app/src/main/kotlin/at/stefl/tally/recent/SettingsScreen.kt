package at.stefl.tally.recent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.stefl.tally.AppModel
import at.stefl.tally.DeleteDialog
import at.stefl.tally.ListScreen
import at.stefl.tally.LocalApp
import at.stefl.tally.Preferences
import at.stefl.tally.R
import at.stefl.tally.Section
import at.stefl.tally.SectionNote
import at.stefl.tally.SectionTitle
import at.stefl.tally.label.Actions

@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    val context = LocalContext.current
    val preferences = app.preferences
    val names = app.names.names.size
    var asksToDelete by remember { mutableStateOf(false) }
    var asksToDeleteNames by remember { mutableStateOf(false) }
    val berry = MaterialTheme.colorScheme.primary

    ListScreen(stringResource(R.string.settings), { app.screen = AppModel.Screen.RECENT }) { padding
        ->
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = 12.dp)
                .padding(bottom = 24.dp)
        ) {
            SectionTitle(stringResource(R.string.scanning))
            Section {
                Toggle(R.string.vibrate, preferences.vibrates, preferences::vibrate)
                Toggle(R.string.clean_links, preferences.cleansLinks, preferences::cleanLinks)
            }
            SectionTitle(stringResource(R.string.recent))
            Section {
                Toggle(R.string.keep_scans, preferences.keepsRecent, preferences::keepRecent)
                DaysRow()
                Line(
                    stringResource(R.string.delete_everything_now),
                    color = berry,
                    isOn = app.recent.entries.isNotEmpty(),
                ) {
                    asksToDelete = true
                }
            }
            SectionNote(stringResource(R.string.delete_everything_note))
            if (names > 0) {
                SectionTitle(stringResource(R.string.names_title))
                Section {
                    Line(stringResource(R.string.delete_names), color = berry) {
                        asksToDeleteNames = true
                    }
                }
                SectionNote(pluralStringResource(R.plurals.names, names, names))
            }
            SectionTitle(stringResource(R.string.about))
            Section {
                Line(stringResource(R.string.source_code), "GitHub") {
                    Actions(context).open("https://github.com/andiwand/tally")
                }
                Line(stringResource(R.string.privacy), stringResource(R.string.privacy_text)) {
                    Actions(context).open("https://andiwand.github.io/tally/privacy/")
                }
            }
        }
    }
    if (asksToDelete) {
        DeleteDialog(
            stringResource(R.string.delete_everything_title),
            stringResource(R.string.delete_everything),
            { asksToDelete = false },
            app.recent::deleteAll,
        )
    }
    if (asksToDeleteNames) {
        DeleteDialog(
            stringResource(R.string.delete_names_title),
            stringResource(R.string.delete_names),
            { asksToDeleteNames = false },
            app.names::deleteAll,
        )
    }
}

@Composable
private fun DaysRow() {
    val app = LocalApp.current
    var isOpen by remember { mutableStateOf(false) }
    val days = app.preferences.keepDays
    Line(stringResource(R.string.delete_after), pluralStringResource(R.plurals.days, days, days)) {
        isOpen = true
    }
    DropdownMenu(isOpen, { isOpen = false }) {
        for (item in Preferences.days) {
            DropdownMenuItem(
                { Text(pluralStringResource(R.plurals.days, item, item)) },
                {
                    isOpen = false
                    app.preferences.keepFor(item)
                    app.recent.deleteOld(item)
                },
            )
        }
    }
}

@Composable
private fun Toggle(name: Int, isOn: Boolean, change: (Boolean) -> Unit) =
    Row(
        Modifier.fillMaxWidth()
            .toggleable(isOn, role = Role.Switch, onValueChange = change)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Text(stringResource(name), Modifier.weight(1f), fontSize = 16.sp)
        Switch(isOn, null)
    }

@Composable
private fun Line(
    name: String,
    value: String = "",
    color: Color = Color.Unspecified,
    isOn: Boolean = true,
    onClick: () -> Unit,
) =
    Row(
        Modifier.fillMaxWidth()
            .clickable(isOn, role = Role.Button, onClick = onClick)
            .testTag(name)
            .alpha(if (isOn) 1f else 0.4f)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1f), color, fontSize = 16.sp)
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
    }
