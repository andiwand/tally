package at.stefl.tally.count

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.stefl.tally.AppModel
import at.stefl.tally.DeleteDialog
import at.stefl.tally.EmptyList
import at.stefl.tally.Icons
import at.stefl.tally.ListScreen
import at.stefl.tally.LocalApp
import at.stefl.tally.LocalExplainer
import at.stefl.tally.R
import at.stefl.tally.SectionNote
import at.stefl.tally.SectionTitle
import at.stefl.tally.label.Actions
import java.time.LocalDate

/** The list of a count, with tally strokes, to correct and to share. */
@Composable
fun CountScreen() {
    val app = LocalApp.current
    val explainer = LocalExplainer.current
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val lines = app.counts.lines
    val names = app.names.names
    var edited by remember { mutableStateOf<CountStore.Line?>(null) }
    var asksToClear by remember { mutableStateOf(false) }
    val title = stringResource(R.string.count)
    val head =
        listOf(R.string.name, R.string.csv_code, R.string.csv_kind, R.string.number).map {
            stringResource(it)
        }

    fun share() {
        val rows = lines.map {
            listOf(names[it.key] ?: "", it.key, explainer.read(it.code).kind, "" + it.count)
        }
        val text = CountTable.text(listOf(head) + rows, locale)
        Actions(context).shareTable(title + " " + LocalDate.now(), text)
    }

    ListScreen(
        title,
        { app.screen = AppModel.Screen.CAMERA },
        {
            IconButton(::share, enabled = lines.isNotEmpty()) {
                Icon(Icons.share, stringResource(R.string.share_list))
            }
        },
    ) { padding ->
        if (lines.isEmpty()) {
            val text = stringResource(R.string.nothing_counted_text)
            EmptyList(stringResource(R.string.nothing_counted), text, padding)
            return@ListScreen
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding =
                PaddingValues(12.dp, 0.dp, 12.dp, padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item { SectionTitle(stringResource(R.string.counted, app.counts.total)) }
            items(lines, { it.key }) { line ->
                val name = names[line.key] ?: explainer.lineTitle(line.code, line.key)
                LineRow(name, line.count) { edited = line }
            }
            item { SectionNote(stringResource(R.string.count_hint)) }
            item {
                TextButton({ asksToClear = true }) {
                    Text(stringResource(R.string.new_count), fontSize = 16.sp)
                }
            }
        }
    }
    edited?.let { LineDialog(it) { edited = null } }
    if (asksToClear) {
        DeleteDialog(
            stringResource(R.string.clear_title),
            stringResource(R.string.clear),
            { asksToClear = false },
            app.counts::clear,
        )
    }
}

@Composable
private fun LineRow(name: String, count: Int, edit: () -> Unit) =
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = edit)
            .testTag("line")
            .padding(16.dp, 12.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
            Text(
                name,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            TallyMarks(count)
        }
        Text(count.toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }

/** Strokes in groups of five, as many as fit on one line. */
@Composable
private fun TallyMarks(count: Int) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(18.dp)) {
        val step = 6.dp.toPx()
        val group = step * 4 + 10.dp.toPx()
        val fit = maxOf(1, (size.width / group).toInt()) * 5
        fun line(from: Offset, to: Offset) =
            drawLine(color, from, to, 2.5.dp.toPx(), StrokeCap.Round)
        for (index in 0 until minOf(count, fit)) {
            val start = 2.dp.toPx() + (index / 5) * group
            if (index % 5 == 4) {
                val edge = 4.dp.toPx()
                line(
                    Offset(start - step / 2, size.height - edge),
                    Offset(start + step * 3.5f, edge),
                )
            } else {
                val x = start + (index % 5) * step
                line(Offset(x, 1.dp.toPx()), Offset(x, size.height - 1.dp.toPx()))
            }
        }
    }
}

/** The number and the name of one line. */
@Composable
private fun LineDialog(line: CountStore.Line, close: () -> Unit) {
    val app = LocalApp.current
    var name by rememberSaveable { mutableStateOf(app.names.names[line.key] ?: "") }
    var number by rememberSaveable { mutableStateOf(line.count.toString()) }
    val count = number.toIntOrNull() ?: 0

    AlertDialog(
        close,
        confirmButton = {
            TextButton({
                app.names.set(name, line.key)
                app.counts.set(line.key, count)
                close()
            }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
        title = { Text(LocalExplainer.current.lineTitle(line.code, line.key)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    name,
                    { name = it.take(ProductNames.LONGEST) },
                    Modifier.fillMaxWidth().testTag("name"),
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    Arrangement.spacedBy(8.dp),
                    Alignment.CenterVertically,
                ) {
                    IconButton({ number = maxOf(0, count - 1).toString() }) {
                        Icon(Icons.minus, stringResource(R.string.one_less), Modifier.size(24.dp))
                    }
                    OutlinedTextField(
                        number,
                        { text -> number = text.filter { it in '0'..'9' }.take(4) },
                        Modifier.weight(1f).testTag("number"),
                        label = { Text(stringResource(R.string.number)) },
                        textStyle =
                            TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    IconButton({ number = minOf(9999, count + 1).toString() }) {
                        Icon(Icons.plus, stringResource(R.string.one_more), Modifier.size(24.dp))
                    }
                }
                val note = if (count == 0) R.string.at_zero else R.string.name_note
                Text(stringResource(note), fontSize = 13.sp)
            }
        },
    )
}
