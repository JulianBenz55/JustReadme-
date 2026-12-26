/*
 * JustReadMe - modifications to Episteme Reader.
 * Copyright (C) 2026 Mulka
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.aryan.reader.webimport

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aryan.reader.R
import com.aryan.reader.designsystem.VellumEntrance
import com.aryan.reader.designsystem.VellumFloatingOrb
import com.aryan.reader.designsystem.VellumFullscreenPage
import com.aryan.reader.designsystem.VellumPressCard
import com.aryan.reader.designsystem.VellumShapes
import kotlinx.coroutines.launch
import java.io.File
import java.net.URL

/** "From web browser": enter an address or pick one of the saved sites. */
@Composable
internal fun WebSourcesDialog(
    onDismiss: () -> Unit,
    onImported: (File) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val sources = remember { mutableStateListOf<WebSource>().apply { addAll(WebSourcesStore.load(context)) } }
    var urlInput by rememberSaveable { mutableStateOf("") }
    var nameInput by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }
    var browsingUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var browsingName by rememberSaveable { mutableStateOf<String?>(null) }
    var numberSourceUrl by remember { mutableStateOf<String?>(null) }
    var editSourceUrl by remember { mutableStateOf<String?>(null) }
    var hintExpanded by rememberSaveable { mutableStateOf(false) }

    fun persist() = WebSourcesStore.save(context, sources.toList())

    fun change(url: String, transform: (WebSource) -> WebSource) {
        val index = sources.indexOfFirst { it.url == url }
        if (index >= 0) {
            sources[index] = transform(sources[index])
            persist()
        }
    }

    /** Opens the browser; clips are numbered after the saved name ("Overgeared 1, 2, ...") if there is one. */
    fun startBrowsing(url: String, name: String?) {
        browsingName = name?.trim()?.takeIf { it.isNotEmpty() } ?: sources.firstOrNull { it.url == url }?.name
        browsingUrl = url
        change(url) { it.copy(lastOpened = System.currentTimeMillis()) }
    }

    fun normalized(): String? = try {
        WebImporters.normalizeUrl(urlInput)
    } catch (e: IllegalArgumentException) {
        inputError = e.message
        null
    }

    val openUrl = browsingUrl
    if (openUrl != null) {
        WebBrowserScreen(
            startUrl = openUrl,
            sourceName = browsingName,
            onClose = { browsingUrl = null; browsingName = null },
            onImported = onImported,
        )
        return
    }

    sources.firstOrNull { it.url == numberSourceUrl }?.let { source ->
        NextClipNumberDialog(
            source = source,
            initialNumber = WebSourcesStore.nextClipNumber(context, source.name),
            onDismiss = { numberSourceUrl = null },
            onSave = { number ->
                WebSourcesStore.setNextClipNumber(context, source.name, number)
                numberSourceUrl = null
            },
        )
    }
    sources.firstOrNull { it.url == editSourceUrl }?.let { source ->
        RenameSourceDialog(
            source = source,
            onDismiss = { editSourceUrl = null },
            onSave = { name ->
                // The running clip number belongs to the name, so it moves along with a rename.
                val next = WebSourcesStore.nextClipNumber(context, source.name)
                WebSourcesStore.setNextClipNumber(context, name, next)
                change(source.url) { it.copy(name = name) }
                editSourceUrl = null
            },
        )
    }

    // Pinned sites first; otherwise the order in which they were added.
    val visible = sources
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true) }
        .sortedByDescending { it.pinned }
    val deletedTemplate = stringResource(R.string.web_sources_deleted)
    val undo = stringResource(R.string.web_sources_undo)

    fun delete(source: WebSource) {
        val index = sources.indexOfFirst { it.url == source.url }
        if (index < 0) return
        sources.removeAt(index)
        persist()
        scope.launch {
            val result = snackbar.showSnackbar(
                message = deletedTemplate.format(source.name),
                actionLabel = undo,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed && sources.none { it.url == source.url }) {
                sources.add(index.coerceAtMost(sources.size), source)
                persist()
            }
        }
    }

    VellumFullscreenPage(
        title = stringResource(R.string.add_from_browser),
        onDismiss = onDismiss,
        actions = {
            IconButton(onClick = { hintExpanded = !hintExpanded }) {
                Icon(Icons.Default.Info, contentDescription = stringResource(R.string.web_sources_toggle_hint))
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) {
        item(key = "address") {
            VellumEntrance(0) {
                Surface(
                    shape = VellumShapes.ExtraLarge,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier.animateContentSize(spring()).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        VellumFloatingOrb(Icons.Default.Language)
                        AnimatedVisibility(visible = hintExpanded) {
                            Text(
                                stringResource(R.string.web_sources_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                        }
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it; inputError = null },
                            label = { Text(stringResource(R.string.web_sources_address)) },
                            placeholder = { Text("https://example.com") },
                            singleLine = true,
                            shape = VellumShapes.Large,
                            isError = inputError != null,
                            supportingText = if (inputError != null) ({ Text(inputError.orEmpty()) }) else null,
                            trailingIcon = {
                                if (urlInput.isEmpty()) {
                                    IconButton(onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                        if (!text.isNullOrBlank()) urlInput = text.trim()
                                    }) {
                                        Icon(Icons.Default.ContentPaste, stringResource(R.string.web_sources_paste))
                                    }
                                } else {
                                    IconButton(onClick = { urlInput = ""; inputError = null }) {
                                        Icon(Icons.Default.Close, stringResource(R.string.web_import_close))
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { normalized()?.let { startBrowsing(it, nameInput) } }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AnimatedVisibility(
                            visible = urlInput.isNotBlank(),
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it },
                                    label = { Text(stringResource(R.string.web_sources_name_hint)) },
                                    singleLine = true,
                                    shape = VellumShapes.Large,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = { normalized()?.let { startBrowsing(it, nameInput) } },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text(stringResource(R.string.web_sources_browse), maxLines = 1) }
                                FilledTonalButton(
                                    onClick = {
                                        normalized()?.let { url ->
                                            if (sources.none { it.url == url }) {
                                                sources.add(WebSource(nameInput.trim().ifBlank { defaultSourceName(url) }, url))
                                                persist()
                                            }
                                            urlInput = ""
                                            nameInput = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text(stringResource(R.string.web_sources_add), maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
        if (sources.isNotEmpty()) {
            item(key = "title") {
                Text(
                    stringResource(R.string.web_sources_saved, sources.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 8.dp, top = 8.dp),
                )
            }
        }
        if (sources.size > 4 || query.isNotEmpty()) {
            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.web_sources_search)) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (sources.isEmpty()) {
            item(key = "empty") {
                VellumEntrance(1) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.web_sources_empty), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.web_sources_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        } else if (visible.isEmpty()) {
            item(key = "nomatch") {
                Text(stringResource(R.string.web_sources_no_match), modifier = Modifier.padding(16.dp))
            }
        }
        items(visible, key = { "site:" + it.url }) { source ->
            Box(Modifier.animateItem()) {
                VellumEntrance(visible.indexOf(source) + 1) {
                    SourceCard(
                        source = source,
                        nextNumber = WebSourcesStore.nextClipNumber(context, source.name),
                        onOpen = { startBrowsing(source.url, source.name) },
                        onTogglePin = { change(source.url) { it.copy(pinned = !it.pinned) } },
                        onEdit = { editSourceUrl = source.url },
                        onNumber = { numberSourceUrl = source.url },
                        onDelete = { delete(source) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceCard(
    source: WebSource,
    nextNumber: Int,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onNumber: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val host = remember(source.url) { runCatching { URL(source.url).host.removePrefix("www.") }.getOrDefault(source.url) }
    // Each name keeps its own colour, so sites are recognised at a glance.
    val (tile, onTile) = when (source.name.hashCode().mod(3)) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
    VellumPressCard(
        onClick = onOpen,
        color = if (source.pinned) scheme.surfaceContainerHighest else scheme.surfaceContainer,
        contentColor = scheme.onSurface,
        shape = VellumShapes.Large,
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = VellumShapes.Medium, color = tile, contentColor = onTile, modifier = Modifier.size(52.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        source.name.trim().take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        source.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (source.pinned) {
                        Icon(Icons.Default.PushPin, null, Modifier.padding(start = 6.dp).size(16.dp), tint = scheme.primary)
                    }
                }
                Text(host, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val opened = if (source.lastOpened > 0L) {
                    DateUtils.getRelativeTimeSpanString(source.lastOpened).toString()
                } else {
                    stringResource(R.string.web_sources_never_opened)
                }
                Text(
                    "$opened · ${stringResource(R.string.web_sources_next_chip, nextNumber)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.web_sources_more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    fun pick(action: () -> Unit) {
                        menu = false
                        action()
                    }
                    MenuEntry(Icons.AutoMirrored.Filled.ArrowForward, R.string.web_sources_browse) { pick(onOpen) }
                    MenuEntry(Icons.Default.PushPin, if (source.pinned) R.string.web_sources_unpin else R.string.web_sources_pin) {
                        pick(onTogglePin)
                    }
                    MenuEntry(Icons.Default.Edit, R.string.web_sources_edit) { pick(onEdit) }
                    MenuEntry(Icons.Default.Tag, R.string.web_sources_next_name) { pick(onNumber) }
                    MenuEntry(Icons.Default.ContentCopy, R.string.web_sources_copy_link) {
                        pick {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText(source.name, source.url))
                        }
                    }
                    MenuEntry(Icons.Default.Share, R.string.web_sources_share) {
                        pick {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, source.url)
                            context.startActivity(Intent.createChooser(send, null))
                        }
                    }
                    MenuEntry(Icons.Default.Delete, R.string.web_sources_delete) { pick(onDelete) }
                }
            }
        }
    }
}

@Composable
private fun MenuEntry(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, leadingIcon = { Icon(icon, null) }, onClick = onClick)
}

@Composable
private fun RenameSourceDialog(source: WebSource, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable(source.url) { mutableStateOf(source.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.web_sources_edit)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.web_sources_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim()) }) {
                Text(stringResource(R.string.web_sources_next_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.web_sources_cancel)) } },
    )
}
