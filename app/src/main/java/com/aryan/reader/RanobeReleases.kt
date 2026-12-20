package com.aryan.reader

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import coil.compose.AsyncImage
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.designsystem.*
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal val ranobeLanguages = listOf("en" to "Englisch", "de" to "Deutsch", "ja" to "Japanisch", "fr" to "Französisch", "es" to "Spanisch")

private const val HOUR = 60 * 60 * 1000L

// ---------------------------------------------------------------- data

private class VolumeInfo(
    val number: Int,
    val remoteId: Int,
    val title: String,
    val ownedCover: String?,
    val remoteCover: String?,
    val owned: Boolean,
    val date: Int,
)

private class SeriesInfo(
    val name: String,
    val title: String,
    val authors: List<String>,
    val artists: List<String>,
    val genres: List<String>,
    val volumes: List<VolumeInfo>,
    val cover: String?,
    val lang: String,
) {
    val owned get() = volumes.count { it.owned }
    val next get() = volumes.filter { it.date > today() }.minOfOrNull { it.date }
}

private class Volume(val id: Int, val series: String, val title: String, val date: Int, val cover: String?)

private class Hub(
    val series: List<SeriesInfo> = emptyList(),
    val upcoming: List<Volume> = emptyList(),
    val fresh: List<Volume> = emptyList(),
)

private fun today() = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE).toInt()

private fun linkedSeries(prefs: SharedPreferences) = prefs.all.filterKeys { it.startsWith("series:") }
    .mapNotNull { (key, id) -> (id as? Int)?.let { key.removePrefix("series:") to it } }
    .sortedBy { it.first.lowercase() }

/** The app saves which volumes you own, so the background worker can work without the library. */
internal object RanobeSnapshot {
    fun save(context: Context, library: List<RecentFileItem>) {
        val prefs = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE)
        val linked = linkedSeries(prefs)
        if (linked.isEmpty()) return
        val edit = prefs.edit()
        linked.forEach { (name, _) ->
            val local = library.filter { it.seriesName?.trim() == name }.sortedBy { it.seriesIndex ?: Double.MAX_VALUE }
            val array = JSONArray()
            local.forEachIndexed { i, book ->
                array.put(JSONObject().put("n", book.seriesIndex?.toInt() ?: (i + 1)).put("c", book.coverImagePath.orEmpty()))
            }
            edit.putString("owned:$name", array.toString())
        }
        edit.apply()
    }
}

private suspend fun cached(cache: JSONObject, key: String, force: Boolean, maxAge: Long, load: suspend () -> JSONObject): JSONObject {
    val old = cache.optJSONObject(key)
    if (old != null && !force && System.currentTimeMillis() - old.getLong("at") < maxAge) return old
    return load().put("at", System.currentTimeMillis()).also { cache.put(key, it) }
}

private fun names(array: JSONArray?, role: String): List<String> = (0 until (array?.length() ?: 0)).map { array!!.getJSONObject(it) }
    .filter { it.optString("role_type") == role }
    .map { it.optString("romaji").ifBlank { it.optString("name") } }
    .distinct()

private suspend fun hubLoader(context: Context, force: Boolean, maxAge: Long, update: (Hub) -> Unit) {
    val prefs = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE)
    val file = File(context.filesDir, "ranobedb_cache.json")
    val cache = withContext(Dispatchers.IO) { runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject()) }
    val token = prefs.getString("token", "").orEmpty()
    var hub = Hub()
    try {
        linkedSeries(prefs).forEach { (name, seriesId) ->
            val lang = prefs.getString("lang:$name", "en") ?: "en"
            val offset = prefs.getInt("offset:$name", 0)
            val ownedJson = runCatching { JSONArray(prefs.getString("owned:$name", "[]")) }.getOrDefault(JSONArray())
            val ownedCovers = (0 until ownedJson.length()).associate { ownedJson.getJSONObject(it).let { o -> o.getInt("n") to o.optString("c") } }
            val series = cached(cache, "s2:$seriesId", force, maxAge) {
                val remote = call(token, "/series/$seriesId").getJSONObject("series")
                JSONObject().put("title", remote.optString("title"))
                    .put("books", remote.getJSONArray("books"))
                    .put("authors", JSONArray(names(remote.optJSONArray("staff"), "author")))
                    .put("artists", JSONArray(names(remote.optJSONArray("staff"), "artist")))
                    .put("genres", JSONArray((0 until (remote.optJSONArray("tags")?.length() ?: 0)).map { remote.getJSONArray("tags").getJSONObject(it) }
                        .filter { it.optString("ttype") == "genre" }.map { it.optString("name") }))
            }
            val all = parseVolumes(series.getJSONArray("books"))
            val group = all.filter { it.special == isSpecialName(name) }.ifEmpty { all }
            val volumes = mutableListOf<VolumeInfo>()
            for (v in group) {
                val localNumber = v.number - offset
                val owned = ownedCovers.containsKey(localNumber)
                var date = 0
                var cover: String? = null
                if (!owned) {
                    val old = cache.optJSONObject("b${v.id}")
                    val done = old?.optJSONObject("dates")?.optInt(lang, 0)?.let { it in 1..today() } == true
                    val book = if (done && !force) old!! else cached(cache, "b${v.id}", force, maxAge) {
                        val remote = call(token, "/book/${v.id}").getJSONObject("book")
                        val releases = remote.getJSONArray("releases")
                        val dates = JSONObject()
                        (0 until releases.length()).map { releases.getJSONObject(it) }.filter { it.optString("format") == "digital" }.forEach {
                            val code = it.optString("lang")
                            val d = it.optInt("release_date")
                            if (d > 0 && (!dates.has(code) || d < dates.getInt(code))) dates.put(code, d)
                        }
                        JSONObject().put("title", remote.optString("title")).put("dates", dates)
                            .put("cover", remote.optJSONObject("image")?.optString("filename").orEmpty())
                    }
                    date = book.getJSONObject("dates").optInt(lang, 0)
                    cover = book.optString("cover").ifEmpty { null }?.let { "https://images.ranobedb.org/$it" }
                }
                volumes += VolumeInfo(v.number, v.id, v.title, ownedCovers[localNumber]?.ifEmpty { null }, cover, owned, date)
                val info = SeriesInfo(
                    name, series.getString("title"),
                    series.getJSONArray("authors").let { a -> (0 until a.length()).map { a.getString(it) } },
                    series.getJSONArray("artists").let { a -> (0 until a.length()).map { a.getString(it) } },
                    series.getJSONArray("genres").let { a -> (0 until a.length()).map { a.getString(it) } },
                    volumes.toList(), ownedCovers.values.firstOrNull { it.isNotEmpty() }, lang,
                )
                hub = Hub(
                    hub.series.filter { it.name != name } + info,
                    hub.series.filter { it.name != name }.flatMap { s -> s.volumes.filter { it.date > today() }.map { Volume(it.remoteId, s.title, it.title, it.date, it.remoteCover) } } +
                        volumes.filter { it.date > today() }.map { Volume(it.remoteId, info.title, it.title, it.date, it.remoteCover) },
                    hub.series.filter { it.name != name }.flatMap { s -> s.volumes.filter { it.date in 1..today() }.map { Volume(it.remoteId, s.title, it.title, it.date, it.remoteCover) } } +
                        volumes.filter { it.date in 1..today() }.map { Volume(it.remoteId, info.title, it.title, it.date, it.remoteCover) },
                )
                if (!owned) update(hub)
            }
            update(hub)
        }
        prefs.edit().putLong("hub_updated", System.currentTimeMillis()).apply()
    } finally {
        runCatching { file.writeText(cache.toString()) }
    }
}

/** Refreshes the cache twice a day in the background, so the area is current when you open it. */
class RanobeRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        hubLoader(applicationContext, force = false, maxAge = 12 * HOUR) {}
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.retry()
    }
}

private fun schedule(context: Context) {
    val request = PeriodicWorkRequestBuilder<RanobeRefreshWorker>(12, TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("ranobedb_refresh", ExistingPeriodicWorkPolicy.KEEP, request)
}

// ---------------------------------------------------------------- drawer + screen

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
    LaunchedEffect(linked) { if (linked) schedule(context) }
    LaunchedEffect(library, linked) { if (linked) RanobeSnapshot.save(context, library) }
    if (!linked) return
    NavigationDrawerItem(
        icon = { Icon(RanobeLogo, null, tint = androidx.compose.ui.graphics.Color.Unspecified) },
        label = { Text("RanobeDB") },
        selected = open,
        onClick = { open = true },
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
    )
    if (open) HubScreen(prefs) { open = false }
}

private fun parse(value: Int): LocalDate? = runCatching { LocalDate.parse(value.toString(), DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull()

private fun dateText(value: Int): String {
    val date = parse(value) ?: return "Termin offen (${value / 10000})"
    val days = ChronoUnit.DAYS.between(LocalDate.now(), date)
    val text = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    return if (days > 0) "$text · in $days Tagen" else if (days == 0L) "$text · heute" else text
}

private fun agoText(time: Long): String {
    if (time == 0L) return "noch nie aktualisiert"
    val minutes = (System.currentTimeMillis() - time) / 60000
    return when {
        minutes < 1 -> "gerade eben aktualisiert"
        minutes < 60 -> "vor $minutes Min. aktualisiert"
        minutes < 48 * 60 -> "vor ${minutes / 60} Std. aktualisiert"
        else -> "vor ${minutes / 1440} Tagen aktualisiert"
    }
}

private fun cover(path: String?): Any? = when {
    path.isNullOrEmpty() -> null
    path.startsWith("http") -> path
    else -> File(path)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun HubScreen(prefs: SharedPreferences, onClose: () -> Unit) {
    val context = LocalContext.current
    var hub by remember { mutableStateOf(Hub()) }
    var page by rememberSaveable { mutableStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var round by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var updated by remember { mutableStateOf(prefs.getLong("hub_updated", 0L)) }
    LaunchedEffect(round) {
        loading = true
        error = ""
        try {
            // Shows the saved data straight away; the network is only used where the cache is older than 12 hours.
            hubLoader(context, force = round > 0, maxAge = 12 * HOUR) { hub = it }
            updated = prefs.getLong("hub_updated", 0L)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Laden fehlgeschlagen"
        }
        loading = false
    }
    val back = { if (genre != null) genre = null else if (detail != null) detail = null else onClose() }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                Row(Modifier.statusBarsPadding().padding(horizontal = VellumSpacing.L, vertical = VellumSpacing.S), verticalAlignment = Alignment.CenterVertically) {
                    if (detail != null || genre != null) {
                        FilledTonalIconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
                        Spacer(Modifier.width(VellumSpacing.M))
                    } else {
                        Icon(RanobeLogo, null, Modifier.size(32.dp), tint = androidx.compose.ui.graphics.Color.Unspecified)
                        Spacer(Modifier.width(VellumSpacing.M))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(genre ?: detail?.let { n -> hub.series.firstOrNull { it.name == n }?.title } ?: "RanobeDB", style = VellumTypography.SectionTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (loading) "Aktualisiere …" else agoText(updated), style = VellumTypography.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalIconButton({ round++ }, enabled = !loading) { Icon(Icons.Default.Refresh, "Aktualisieren") }
                    Spacer(Modifier.width(VellumSpacing.S))
                    FilledTonalIconButton(onClose) { Icon(Icons.Default.Close, "Schließen") }
                }
            },
            bottomBar = {
                if (detail == null && genre == null) NavigationBar {
                    listOf("Übersicht" to Icons.Default.Home, "Kalender" to Icons.Default.Notifications, "Neu" to Icons.Default.Star).forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(page == i, { page = i }, { Icon(icon, label) }, label = { Text(label) })
                    }
                }
            },
        ) { padding ->
            Column(Modifier.padding(padding)) {
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error.isNotEmpty()) Text(error, Modifier.padding(VellumSpacing.L), color = MaterialTheme.colorScheme.error)
                PullToRefreshBox(isRefreshing = loading && round > 0, onRefresh = { round++ }, modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = Triple(page, detail, genre),
                        transitionSpec = {
                            val deeper = (targetState.second != null || targetState.third != null) && initialState.second == null && initialState.third == null
                            if (deeper) (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut())
                            else (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
                        },
                        label = "hub",
                    ) { (p, d, g) ->
                        when {
                            g != null -> SeriesList(hub.series.filter { g in it.genres }, loading) { detail = it; genre = null }
                            d != null -> hub.series.firstOrNull { it.name == d }?.let { SeriesDetail(it) { genre = it } }
                            p == 0 -> SeriesList(hub.series, loading) { detail = it }
                            p == 1 -> VolumeList(hub.upcoming.sortedBy { it.date }, loading, byMonth = true)
                            else -> VolumeList(hub.fresh.sortedByDescending { it.date }, loading, byMonth = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesList(series: List<SeriesInfo>, loading: Boolean, onOpen: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(VellumSpacing.L), verticalArrangement = Arrangement.spacedBy(VellumSpacing.M)) {
        items(series, key = { it.name }) { s ->
            VellumSeriesCard(
                name = s.title,
                covers = listOfNotNull(s.cover),
                countText = "${s.owned} von ${s.volumes.size} Bänden",
                progress = s.owned / s.volumes.size.coerceAtLeast(1).toFloat(),
                onClick = { onOpen(s.name) },
                modifier = Modifier.animateItem(),
            ) {
                s.next?.let { VellumChip("Nächster Band: " + dateText(it)) }
            }
        }
        if (series.isEmpty() && !loading) item { VellumEmptyState(Icons.Default.Star, "Nichts gefunden", "Verbinde eine Reihe im Menü „Reihenansicht“.") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesDetail(series: SeriesInfo, onGenre: (String) -> Unit) {
    LazyVerticalGrid(
        GridCells.Fixed(3),
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(VellumSpacing.L),
        horizontalArrangement = Arrangement.spacedBy(VellumSpacing.M),
        verticalArrangement = Arrangement.spacedBy(VellumSpacing.M),
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
            Column(verticalArrangement = Arrangement.spacedBy(VellumSpacing.S)) {
                if (series.authors.isNotEmpty()) Text("Autor: " + series.authors.joinToString(", "), style = VellumTypography.CardTitle)
                if (series.artists.isNotEmpty()) Text("Zeichner: " + series.artists.joinToString(", "), style = VellumTypography.Caption)
                Text("${series.owned} von ${series.volumes.size} Bänden · ${ranobeLanguages.firstOrNull { it.first == series.lang }?.second ?: series.lang}", style = VellumTypography.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                VellumProgressIndicator(series.owned / series.volumes.size.coerceAtLeast(1).toFloat())
                if (series.genres.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(VellumSpacing.S)) {
                    series.genres.forEach { g -> AssistChip({ onGenre(g) }, { Text(g) }, shape = VellumShapes.Pill) }
                }
            }
        }
        gridItems(series.volumes, key = { it.remoteId }) { v ->
            Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(VellumSpacing.Xs)) {
                Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(VellumShapes.Medium).background(MaterialTheme.colorScheme.secondaryContainer)) {
                    AsyncImage(cover(v.ownedCover ?: v.remoteCover), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                        alpha = if (v.owned) 1f else 0.55f)
                    if (v.owned) VellumCheckBadge(1f, Modifier.align(Alignment.BottomEnd).padding(6.dp).size(28.dp))
                }
                Text("Band ${v.number}", style = VellumTypography.Caption, maxLines = 1)
                if (!v.owned && v.date > today()) Text(dateText(v.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VolumeList(volumes: List<Volume>, loading: Boolean, byMonth: Boolean) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(VellumSpacing.L), verticalArrangement = Arrangement.spacedBy(VellumSpacing.M)) {
        if (byMonth) volumes.groupBy { it.date / 100 }.forEach { (month, list) ->
            stickyHeader(key = "m$month") {
                val label = parse(month * 100 + 1)?.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMANY)) ?: "Termin offen"
                Surface(Modifier.fillMaxWidth()) { VellumSectionHeader(label, count = list.size) }
            }
            items(list.distinctBy { it.id }, key = { it.id }) { VolumeCard(it, Modifier.animateItem()) }
        } else items(volumes.distinctBy { it.id }, key = { it.id }) { VolumeCard(it, Modifier.animateItem()) }
        if (volumes.isEmpty() && !loading) item {
            VellumEmptyState(Icons.Default.Star, "Hier gibt es noch nichts", "Verbundene Reihen erscheinen hier, sobald es Neuigkeiten gibt.")
        }
    }
}

@Composable
private fun VolumeCard(volume: Volume, modifier: Modifier) {
    VellumBookCard(volume.cover, volume.title, modifier) {
        Text(volume.series, style = VellumTypography.Overline, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        VellumChip(dateText(volume.date))
    }
}
