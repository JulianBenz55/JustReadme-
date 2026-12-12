package com.aryan.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Summary line under "End-of-book screen" in the settings list. */
@Composable
internal fun readerEndStyleSummary(style: ReaderEndStyle): String = stringResource(
    when (style) {
        ReaderEndStyle.CLASSIC -> R.string.end_style_summary_classic
        ReaderEndStyle.CELEBRATION -> R.string.end_style_summary_celebration
        ReaderEndStyle.NONE -> R.string.end_style_summary_none
    },
)

/** Choose what appears at the end of a book: the classic card, the finished-reading page, or nothing. */
@Composable
internal fun ReaderEndStyleDialog(
    current: ReaderEndStyle,
    onSelect: (ReaderEndStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.end_style_title)) },
        text = {
            Column(Modifier.selectableGroup()) {
                Option(ReaderEndStyle.CELEBRATION, current, R.string.end_style_celebration, R.string.end_style_celebration_desc, onSelect)
                Option(ReaderEndStyle.CLASSIC, current, R.string.end_style_classic, R.string.end_style_classic_desc, onSelect)
                Option(ReaderEndStyle.NONE, current, R.string.end_style_none, R.string.end_style_none_desc, onSelect)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) } },
    )
}

@Composable
private fun Option(
    style: ReaderEndStyle,
    current: ReaderEndStyle,
    title: Int,
    description: Int,
    onSelect: (ReaderEndStyle) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = style == current, role = Role.RadioButton, onClick = { onSelect(style) })
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = style == current, onClick = null)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
