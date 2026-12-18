package com.aryan.reader

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.aryan.reader.data.RecentFileItem
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal val ranobeLanguages = listOf("en" to "Englisch", "de" to "Deutsch", "ja" to "Japanisch", "fr" to "Französisch", "es" to "Spanisch")

private const val MAX_AGE = 24 * 60 * 60 * 1000L

private data class Volume(val id: Int, val series: String, val title: String, val date: Int, val cover: String?)
private data class Overview(val name: String, val owned: Int, val total: Int, val cover: String?, val next: Int?)
private data class Hub(val series: List<Overview> = emptyList(), val upcoming: List<Volume> = emptyList(), val fresh: List<Volume> = emptyList())

private fun linkedSeries(prefs: SharedPreferences) = prefs.all.filterKeys { it.startsWith("series:") }
    .mapNotNull { (key, id) -> (id as? Int)?.let { key.removePrefix("series:") to it } }
    .sortedBy { it.first.lowercase() }

private fun today() = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE).toInt()

/** Returns the cached answer while it is young enough, otherwise asks the site and stores it. */
private suspend fun cached(cache: JSONObject, key: String, force: Boolean, load: suspend () -> JSONObject): JSONObject {
    val old = cache.optJSONObject(key)
    if (old != null && !force && System.currentTimeMillis() - old.getLong("at") < MAX_AGE) return old
    return load().put("at", System.currentTimeMillis()).also { cache.put(key, it) }
}

private suspend fun loadHub(
    context: Context,
    prefs: SharedPreferences,
    library: List<RecentFileItem>,
    force: Boolean,
    update: (Hub) -> Unit,
) {
    val file = File(context.filesDir, "ranobedb_cache.json")
    val cache = withContext(Dispatchers.IO) { runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject()) }
    val token = prefs.getString("token", "").orEmpty()
    var hub = Hub()
    try {
        linkedSeries(prefs).forEach { (name, seriesId) ->
            val lang = prefs.getString("lang:$name", "en") ?: "en"
            val offset = prefs.getInt("offset:$name", 0)
            val local = library.filter { it.seriesName?.trim() == name }.sortedBy { it.seriesIndex ?: Double.MAX_VALUE }
            val owned = local.mapIndexed { i, b -> (b.seriesIndex?.toInt() ?: (i + 1)) - 1 + offset }.toSet()
            val series = cached(cache, "s$seriesId", force) {
                val remote = call(token, "/series/$seriesId").getJSONObject("series")
                val ids = JSONArray()
                val books = remote.getJSONArray("books")
                (0 until books.length()).forEach { ids.put(books.getJSONObject(it).getInt("id")) }
                JSONObject().put("title", remote.optString("title")).put("books", ids)
            }
            val ids = series.getJSONArray("books")
            var next: Int? = null
            for (i in 0 until ids.length()) {
                if (i in owned) continue
                val id = ids.getInt(i)
                val old = cache.optJSONObject("b$id")
                // A volume that is already out in this language never changes again.
                val done = old?.optJSONObject("dates")?.optInt(lang, 0)?.let { it in 1..today() } == true
                val book = if (done && !force) old!! else cached(cache, "b$id", force) {
                    val remote = call(token, "/book/$id").getJSONObject("book")
                    val releases = remote.getJSONArray("releases")
                    val dates = JSONObject()
                    (0 until releases.length()).map { releases.getJSONObject(it) }
                        .filter { it.optString("format") == "digital" }
                        .forEach {
                            val code = it.optString("lang")
                            val date = it.optInt("release_date")
                            if (date > 0 && (!dates.has(code) || date < dates.getInt(code))) dates.put(code, date)
                        }
                    JSONObject().put("title", remote.optString("title")).put("dates", dates)
                        .put("cover", remote.optJSONObject("image")?.optString("filename").orEmpty())
                }
                val date = book.getJSONObject("dates").optInt(lang, 0)
                if (date == 0) continue
                val volume = Volume(id, series.getString("title"), book.getString("title"), date, book.optString("cover").ifEmpty { null })
                if (date > today()) {
                    next = minOf(next ?: date, date)
                    hub = hub.copy(upcoming = (hub.upcoming + volume).sortedBy { it.date })
                } else {
                    hub = hub.copy(fresh = (hub.fresh + volume).sortedByDescending { it.date })
                }
                update(hub)
            }
            val cover = local.firstNotNullOfOrNull { it.coverImagePath }
            hub = hub.copy(series = hub.series + Overview(series.getString("title"), local.size, ids.length(), cover, next))
            update(hub)
        }
    } finally {
        // Also keeps what was loaded when the screen is closed half way.
        runCatching { file.writeText(cache.toString()) }
    }
}

private fun parse(value: Int): LocalDate? = runCatching { LocalDate.parse(value.toString(), DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull()

private fun dateText(value: Int): String {
    val date = parse(value) ?: return "Termin offen (${value / 10000})"
    val days = ChronoUnit.DAYS.between(LocalDate.now(), date)
    val text = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    return if (days > 0) "$text · in $days Tagen" else if (days == 0L) "$text · heute" else text
}

@Composable
internal fun RanobeDrawerEntry(library: List<RecentFileItem>) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE) }
    var linked by remember { mutableStateOf(linkedSeries(prefs).isNotEmpty()) }
    var open by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, _ -> linked = linkedSeries(p).isNotEmpty() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        linked = linkedSeries(prefs).isNotEmpty()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    if (!linked) return
    NavigationDrawerItem(
        icon = { Icon(RanobeLogo, null, tint = androidx.compose.ui.graphics.Color.Unspecified) },
        label = { Text("RanobeDB") },
        selected = open,
        onClick = { open = true },
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
    )
    if (open) HubScreen(prefs, library) { open = false }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun HubScreen(prefs: SharedPreferences, library: List<RecentFileItem>, onClose: () -> Unit) {
    val context = LocalContext.current
    var hub by remember { mutableStateOf(Hub()) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var round by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(round) {
        loading = true
        error = ""
        try {
            loadHub(context, prefs, library, round > 0) { hub = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Laden fehlgeschlagen"
        }
        loading = false
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("RanobeDB", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                    TextButton({ round++ }, enabled = !loading) { Text("Aktualisieren") }
                    FilledTonalIconButton(onClose) { Icon(Icons.Default.Close, "Schließen") }
                }
                PrimaryTabRow(selectedTabIndex = tab) {
                    listOf("Übersicht", "Kalender", "Neu").forEachIndexed { i, label ->
                        Tab(tab == i, { tab = i }, text = { Text(label) })
                    }
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error.isNotEmpty()) Text(error, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
                AnimatedContent(tab, label = "tab", modifier = Modifier.weight(1f)) { page ->
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (page) {
                            0 -> items(hub.series.distinctBy { it.name }, key = { it.name }) { s ->
                                val progress by animateFloatAsState(s.owned / s.total.coerceAtLeast(1).toFloat(), tween(900), label = "progress")
                                HubCard(s.cover?.let { File(it) }, s.name, Modifier.animateItem()) {
                                    Text("${s.owned} von ${s.total} Bänden in deiner Bibliothek", style = MaterialTheme.typography.bodySmall)
                                    LinearProgressIndicator({ progress.coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                                    s.next?.let { Chip(dateText(it)) }
                                }
                            }
                            1 -> hub.upcoming.groupBy { it.date / 100 }.forEach { (month, volumes) ->
                                stickyHeader(key = "m$month") {
                                    val name = parse(month * 100 + 1)?.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMANY))
                                    Surface(Modifier.fillMaxWidth()) {
                                        Text(name ?: "Termin offen", Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
                                    }
                                }
                                items(volumes.distinctBy { it.id }, key = { it.id }) { VolumeCard(it, Modifier.animateItem()) }
                            }
                            else -> items(hub.fresh.distinctBy { it.id }, key = { it.id }) { VolumeCard(it, Modifier.animateItem()) }
                        }
                        val empty = listOf(hub.series.isEmpty(), hub.upcoming.isEmpty(), hub.fresh.isEmpty())[page]
                        if (empty && !loading) item { Text("Hier gibt es noch nichts.") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun VolumeCard(volume: Volume, modifier: Modifier) {
    HubCard(volume.cover?.let { "https://images.ranobedb.org/$it" }, volume.title, modifier) {
        Text(volume.series, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Chip(dateText(volume.date))
    }
}

@Composable
private fun HubCard(image: Any?, title: String, modifier: Modifier, details: @Composable ColumnScope.() -> Unit) {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.9f, spring(dampingRatio = 0.6f), label = "appear")
    ElevatedCard(shape = RoundedCornerShape(28.dp), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp)) {
                AsyncImage(
                    image, null,
                    Modifier.size((84 * scale).dp, (124 * scale).dp).clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                details()
            }
        }
    }
}
