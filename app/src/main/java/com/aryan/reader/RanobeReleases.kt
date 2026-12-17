package com.aryan.reader

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException

internal val ranobeLanguages = listOf("en" to "Englisch", "de" to "Deutsch", "ja" to "Japanisch", "fr" to "Französisch", "es" to "Spanisch")

private data class Upcoming(val id: Int, val series: String, val title: String, val date: Int, val cover: String?)

private fun linkedSeries(prefs: SharedPreferences) = prefs.all.filterKeys { it.startsWith("series:") }
    .mapNotNull { (key, id) -> (id as? Int)?.let { key.removePrefix("series:") to it } }

/** Only digital releases in the chosen language that are still ahead. Walks from the last volume back. */
private suspend fun loadSeries(token: String, id: Int, lang: String, found: (Upcoming) -> Unit) {
    val today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE).toInt()
    val series = call(token, "/series/$id").getJSONObject("series")
    val books = series.getJSONArray("books")
    for (i in books.length() - 1 downTo 0) {
        val book = call(token, "/book/${books.getJSONObject(i).getInt("id")}").getJSONObject("book")
        val releases = book.getJSONArray("releases")
        val dates = (0 until releases.length()).map { releases.getJSONObject(it) }
            .filter { it.optString("lang") == lang && it.optString("format") == "digital" }
            .map { it.optInt("release_date") }
        val next = dates.filter { it >= today }.minOrNull()
        if (next != null && dates.none { it < today }) {
            val file = book.optJSONObject("image")?.optString("filename")
            found(Upcoming(book.getInt("id"), series.optString("title"), book.optString("title"), next, file))
        } else if (dates.any { it < today }) break // this and every earlier volume is already out
    }
}

private fun dateText(value: Int): String = runCatching {
    val date = LocalDate.parse(value.toString(), DateTimeFormatter.BASIC_ISO_DATE)
    val days = ChronoUnit.DAYS.between(LocalDate.now(), date)
    date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) + if (days == 0L) " · heute" else " · in $days Tagen"
}.getOrDefault("Termin noch offen (${value / 10000})")

@Composable
internal fun RanobeDrawerEntry() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE) }
    var linked by remember { mutableStateOf(linkedSeries(prefs).isNotEmpty()) }
    var open by remember { mutableStateOf(false) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, _ -> linked = linkedSeries(p).isNotEmpty() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        linked = linkedSeries(prefs).isNotEmpty()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    if (!linked) return
    NavigationDrawerItem(
        icon = { Icon(Icons.Default.DateRange, null) },
        label = { Text("RanobeDB") },
        selected = open,
        onClick = { open = true },
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
    )
    if (open) ReleasesScreen(prefs) { open = false }
}

@Composable
private fun ReleasesScreen(prefs: SharedPreferences, onClose: () -> Unit) {
    val entries = remember { mutableStateListOf<Upcoming>() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val token = prefs.getString("token", "").orEmpty()
        linkedSeries(prefs).forEach { (name, id) ->
            try {
                loadSeries(token, id, prefs.getString("lang:$name", "en") ?: "en") { entries.add(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "$name: ${e.message}"
            }
        }
        loading = false
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("RanobeDB", style = MaterialTheme.typography.headlineMedium)
                        Text("Kommende digitale Bände", style = MaterialTheme.typography.bodyMedium)
                    }
                    FilledTonalIconButton(onClose) { Icon(Icons.Default.Close, "Schließen") }
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                if (!loading && entries.isEmpty()) Text("Keine angekündigten Bände gefunden.", Modifier.padding(top = 24.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                    items(entries.sortedBy { it.date }, key = { it.id }) { ReleaseCard(it, Modifier.animateItem()) }
                }
            }
        }
    }
}

@Composable
private fun ReleaseCard(entry: Upcoming, modifier: Modifier) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 200f)) }
    ElevatedCard(
        shape = RoundedCornerShape(28.dp),
        modifier = modifier.fillMaxWidth().animateContentSize()
            .padding(top = (24 * (1f - appear.value)).coerceAtLeast(0f).dp),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp)) {
                AsyncImage(
                    entry.cover?.let { "https://images.ranobedb.org/$it" }, null,
                    Modifier.size(84.dp, 124.dp).clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(entry.series, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(dateText(entry.date), Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
