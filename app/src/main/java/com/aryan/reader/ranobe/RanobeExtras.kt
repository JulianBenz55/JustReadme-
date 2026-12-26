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
package com.aryan.reader.ranobe

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.aryan.reader.R
import com.aryan.reader.data.RecentFileItem
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

// Konto, Reihen-Vorschläge, Banddetails und Meldungen.

internal fun ranobeStatusLabel(status: String): Int? = when (status) {
    "ongoing" -> R.string.ranobe_status_ongoing
    "completed" -> R.string.ranobe_status_completed
    "hiatus" -> R.string.ranobe_status_hiatus
    "stalled" -> R.string.ranobe_status_stalled
    "cancelled" -> R.string.ranobe_status_cancelled
    else -> null
}

/** Das eigene Buch zu einem Band, mit derselben Zählung wie RanobeSnapshot. */
internal fun ownedBook(prefs: SharedPreferences, library: List<RecentFileItem>, series: String, number: Int): RecentFileItem? {
    val offset = prefs.getInt("offset:$series", 0)
    return library.filter { it.seriesName?.trim() == series }
        .sortedBy { it.seriesIndex ?: Double.MAX_VALUE }
        .withIndex()
        .firstOrNull { (i, book) -> (book.seriesIndex?.toInt() ?: (i + 1)) == number - offset }
        ?.value
}

private class Suggestion(val local: String, val id: Int, val title: String)

private fun normalized(text: String) = text.lowercase().filter { it.isLetterOrDigit() }

@Composable
internal fun RanobeAccountPage(prefs: SharedPreferences, library: List<RecentFileItem>, onLinked: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(prefs.getString("token", "").orEmpty()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notify by remember { mutableStateOf(prefs.getBoolean("notify", false)) }
    var suggestions by remember { mutableStateOf(emptyList<Suggestion>()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notify = granted
        prefs.edit().putBoolean("notify", granted).apply()
    }

    fun task(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { message = e.message ?: context.getString(R.string.ranobe_failed) }
            busy = false
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "account") {
            ElevatedCard(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().animateContentSize()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.ranobe_account_hint), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        token, { token = it.trim(); message = ""; prefs.edit().putString("token", token).apply() },
                        label = { Text(stringResource(R.string.ranobe_token_label)) }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                    )
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !busy && token.isNotBlank(), onClick = {
                            task { message = context.getString(R.string.ranobe_account_signed_in, call(token, "/user/me").optString("username")) }
                        }) { Text(stringResource(R.string.ranobe_account_check)) }
                        if (token.isNotEmpty()) TextButton({ token = ""; message = ""; prefs.edit().remove("token").apply() }) {
                            Text(stringResource(R.string.ranobe_account_remove))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ranobe_notify), Modifier.weight(1f))
                        Switch(notify, { on ->
                            val missing = Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            if (on && missing) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else { notify = on; prefs.edit().putBoolean("notify", on).apply() }
                        })
                    }
                }
            }
        }
        item(key = "suggest") {
            FilledTonalButton(enabled = !busy && token.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
                task {
                    val linked = linkedSeries(prefs).map { it.first }.toSet()
                    val skipped = prefs.getStringSet("skipped", emptySet()).orEmpty()
                    val open = library.mapNotNull { it.seriesName?.trim()?.takeIf(String::isNotEmpty) }.distinct()
                        .filter { it !in linked && it !in skipped }.take(10)
                    suggestions = emptyList()
                    message = ""
                    for (name in open) {
                        val found = call(token, "/series?q=" + URLEncoder.encode(name, "UTF-8")).getJSONArray("series")
                        val all = (0 until found.length()).map { found.getJSONObject(it) }
                        val best = all.firstOrNull { o -> listOf("title", "romaji").any { normalized(o.optString(it)) == normalized(name) } }
                            ?: all.firstOrNull() ?: continue
                        suggestions = suggestions + Suggestion(name, best.getInt("id"), best.optString("title"))
                    }
                    if (suggestions.isEmpty()) message = context.getString(R.string.ranobe_suggest_none)
                }
            }) { Text(stringResource(R.string.ranobe_suggest)) }
        }
        items(suggestions, key = { it.local }) { s ->
            ElevatedCard(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().animateItem()) {
                Column(Modifier.padding(16.dp)) {
                    Text(s.local, style = MaterialTheme.typography.titleMedium)
                    Text("→ ${s.title}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton({
                            prefs.edit().putStringSet("skipped", prefs.getStringSet("skipped", emptySet()).orEmpty() + s.local).apply()
                            suggestions = suggestions - s
                        }) { Text(stringResource(R.string.ranobe_skip)) }
                        Button({
                            // Automatisches Senden bleibt aus: ein Vorschlag soll nichts auf der Seite überschreiben.
                            prefs.edit().putString("title:${s.local}", s.title).putInt("series:${s.local}", s.id).commit()
                            RanobeSnapshot.saveSeries(context, s.local, library.filter { it.seriesName?.trim() == s.local })
                            schedule(context)
                            suggestions = suggestions - s
                            onLinked()
                        }) { Text(stringResource(R.string.ranobe_confirm)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RanobeVolumeSheet(
    series: SeriesInfo,
    volume: VolumeInfo,
    owned: RecentFileItem?,
    onRead: (RecentFileItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var description by remember(volume.remoteId) { mutableStateOf<String?>(null) }
    var date by remember(volume.remoteId) { mutableStateOf(volume.date) }
    // Eigene und ältere Bände haben keine gespeicherte Beschreibung: beim Öffnen nachladen.
    LaunchedEffect(volume.remoteId) {
        val token = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE).getString("token", "").orEmpty()
        description = try {
            val book: JSONObject = call(token, "/book/${volume.remoteId}").getJSONObject("book")
            val releases = book.getJSONArray("releases")
            (0 until releases.length()).map { releases.getJSONObject(it) }
                .filter { it.optString("format") == "digital" && it.optString("lang") == series.lang && it.optInt("release_date") > 0 }
                .minOfOrNull { it.optInt("release_date") }?.let { date = it }
            book.optString("description").replace(Regex("\\[/?[a-z]+[^\\]]*\\]"), "")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.message.orEmpty()
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(volume.title, style = MaterialTheme.typography.headlineSmall)
            val parsed = runCatching { LocalDate.parse(date.toString(), DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull()
            Text(
                parsed?.let { stringResource(R.string.ranobe_release_date, it.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))) }
                    ?: stringResource(R.string.ranobe_date_unknown),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            )
            if (owned != null) Button({ onDismiss(); onRead(owned) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.ranobe_read)) }
            val text = description
            if (text == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else Text(text.ifBlank { stringResource(R.string.ranobe_no_description) }, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

internal fun notifyRanobeNews(context: Context, before: List<SeriesInfo>, after: List<SeriesInfo>) {
    val prefs = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE)
    if (!prefs.getBoolean("notify", false)) return
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (Build.VERSION.SDK_INT >= 26) {
        manager.createNotificationChannel(NotificationChannel("ranobedb_news", "RanobeDB", NotificationManager.IMPORTANCE_DEFAULT))
    }
    after.forEach { series ->
        // Frisch verknüpfte Reihen haben keinen Vergleichsstand und melden nichts.
        val old = before.firstOrNull { it.name == series.name } ?: return@forEach
        val known = old.volumes.map { it.remoteId }.toSet()
        val text = when {
            series.volumes.any { it.remoteId !in known } -> R.string.ranobe_news_volume
            old.status.isNotEmpty() && old.status != series.status -> R.string.ranobe_news_status
            else -> return@forEach
        }
        val notification = NotificationCompat.Builder(context, "ranobedb_news")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(series.title)
            .setContentText(context.getString(text))
            .setAutoCancel(true)
            .build()
        manager.notify(series.name.hashCode(), notification)
    }
}
