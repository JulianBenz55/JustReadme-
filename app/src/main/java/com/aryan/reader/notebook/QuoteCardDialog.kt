package com.aryan.reader.notebook

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aryan.reader.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Preview of the shareable quote card with the three templates (light, dark, parchment) and a share
 * button. The card is drawn off-screen by [QuoteCardRenderer] and shared as a PNG.
 */
@Composable
internal fun QuoteCardDialog(
    entry: NotebookEntry,
    coverPath: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var template by remember { mutableStateOf(QuoteCardTemplate.PARCHMENT) }
    var cover by remember { mutableStateOf<Bitmap?>(null) }
    var card by remember { mutableStateOf<Bitmap?>(null) }
    var blur by remember { mutableStateOf(1f) }

    LaunchedEffect(coverPath) {
        cover = withContext(Dispatchers.IO) { QuoteCardRenderer.loadCover(coverPath) }
    }
    LaunchedEffect(entry.key, template, cover, blur) {
        card = withContext(Dispatchers.Default) {
            QuoteCardRenderer.render(
                quote = entry.text.ifBlank { entry.note.orEmpty() },
                author = entry.author,
                bookTitle = entry.bookTitle,
                cover = cover,
                template = template,
                blur = blur,
            )
        }
    }

    val chooserTitle = stringResource(R.string.notebook_card_chooser)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notebook_card_title)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(QuoteCardRenderer.WIDTH.toFloat() / QuoteCardRenderer.HEIGHT)
                        .clip(RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val bitmap = card
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = entry.text,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        CircularProgressIndicator(Modifier.size(32.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TemplateChip(template == QuoteCardTemplate.LIGHT, R.string.notebook_template_light) {
                        template = QuoteCardTemplate.LIGHT
                    }
                    TemplateChip(template == QuoteCardTemplate.DARK, R.string.notebook_template_dark) {
                        template = QuoteCardTemplate.DARK
                    }
                    TemplateChip(template == QuoteCardTemplate.PARCHMENT, R.string.notebook_template_parchment) {
                        template = QuoteCardTemplate.PARCHMENT
                    }
                }
                if (cover != null) {
                    Text(stringResource(R.string.quote_card_blur), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                    Slider(value = blur, onValueChange = { blur = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = card != null,
                onClick = {
                    card?.let { QuoteCardRenderer.share(context, it, chooserTitle) }
                    onDismiss()
                },
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.notebook_card_share))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun TemplateChip(selected: Boolean, label: Int, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(label)) },
        modifier = Modifier.padding(0.dp),
    )
}
