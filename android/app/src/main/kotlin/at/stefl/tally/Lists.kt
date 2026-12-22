package at.stefl.tally

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A screen with a title, the way back, and a list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    title: String,
    back: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val ground = MaterialTheme.colorScheme.background
    Scaffold(
        topBar = {
            TopAppBar(
                { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(back) { Icon(Icons.back, stringResource(R.string.back)) }
                },
                actions = actions,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = ground,
                        scrolledContainerColor = ground,
                    ),
            )
        },
        containerColor = ground,
        content = content,
    )
}

@Composable
fun SectionTitle(text: String) =
    Text(
        text,
        Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
    )

@Composable
fun SectionNote(text: String) =
    Text(
        text,
        Modifier.padding(16.dp, 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )

@Composable
fun Section(content: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(20.dp)) { Column(content = content) }

@Composable
fun EmptyList(title: String, text: String, padding: PaddingValues) =
    Column(
        Modifier.fillMaxSize()
            .padding(padding)
            .wrapContentSize()
            .widthIn(max = 420.dp)
            .padding(34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            Modifier.padding(bottom = 8.dp),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
        )
    }

/** Asks before something is deleted. */
@Composable
fun DeleteDialog(title: String, button: String, close: () -> Unit, delete: () -> Unit) =
    AlertDialog(
        close,
        confirmButton = {
            TextButton({
                close()
                delete()
            }) {
                Text(button)
            }
        },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
        icon = { Icon(Icons.delete, null, Modifier.size(26.dp)) },
        title = { Text(title, textAlign = TextAlign.Center) },
    )
