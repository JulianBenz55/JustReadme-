package com.aryan.reader.ranobe

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import com.aryan.reader.bookStars
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.designsystem.*
import com.aryan.reader.seriesStarValue
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// The RanobeDB area: drawer entry, navigation and the screens.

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
    if (open) HubScreen(prefs, library) { open = false }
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
private fun HubScreen(prefs: SharedPreferences, library: List<RecentFileItem>, onClose: () -> Unit) {
    val context = LocalContext.current
    var hub by remember { mutableStateOf(Hub()) }
    var page by rememberSaveable { mutableStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    var round by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var report by remember { mutableStateOf<SyncReport?>(null) }
    var busy by remember { mutableStateOf(false) }
    var updated by remember { mutableStateOf(prefs.getLong("hub_updated", 0L)) }
    var tick by remember { mutableStateOf(0) }
    // Owned volumes and covers come from a snapshot of the library. Write it before the first build
    // (a series linked a moment ago has none yet) and again whenever the library changes.
    LaunchedEffect(library) {
        RanobeSnapshot.save(context, library)
        hub = buildHub(context)
    }
    LaunchedEffect(round) {
        // 1. The saved data is shown at once and stays on screen during the whole sync.
        RanobeSnapshot.save(context, library)
        hub = buildHub(context)
        loading = true
        busy = false
        var shown = -1
        val result = RanobeSyncEngine.sync(context, if (round > 0) 30 * 60 * 1000L else 12 * HOUR) { r ->
            report = r
            // 2. Only when something really changed is the screen data rebuilt from the saved records.
            if (r.changes != shown) { shown = r.changes; hub = buildHub(context) }
        }
        if (result == null) busy = true
        updated = prefs.getLong("hub_updated", 0L)
        loading = false
    }
    // A new volume stays in "Neu" for 24 hours after it first showed up, unless you pinned it.
    LaunchedEffect(hub) {
        val edit = prefs.edit()
        hub.fresh.forEach { if (!prefs.contains("seen:${it.id}")) edit.putLong("seen:${it.id}", System.currentTimeMillis()) }
        edit.apply()
        tick++
    }
    val pins = remember(tick) { prefs.getStringSet("pins", emptySet()).orEmpty().toSet() }
    val fresh = remember(hub, tick) {
        val now = System.currentTimeMillis()
        hub.fresh.filter { "${it.id}" in pins || now - prefs.getLong("seen:${it.id}", now) < 24 * HOUR }
            .sortedWith(compareByDescending<Volume> { "${it.id}" in pins }.thenByDescending { it.date })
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
                    listOf("Übersicht" to Icons.Default.Home, "Kalender" to RanobeCalendarIcon, "Neu" to Icons.Default.Star).forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(page == i, { page = i }, { Icon(icon, label) }, label = { Text(label) })
                    }
                }
            },
        ) { padding ->
            Column(Modifier.padding(padding)) {
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                androidx.compose.animation.AnimatedVisibility(report != null || busy) {
                    Surface(
                        Modifier.padding(horizontal = VellumSpacing.L, vertical = VellumSpacing.S).clickable { report = null; busy = false },
                        shape = VellumShapes.Large,
                        color = if (report?.offline == true || busy) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        val r = report
                        Column(Modifier.padding(horizontal = VellumSpacing.L, vertical = VellumSpacing.M)) {
                            Text(
                                when {
                                    busy -> "Eine Synchronisierung läuft bereits"
                                    loading -> "Synchronisierung läuft …"
                                    r?.offline == true -> "Offline – gespeicherte Daten werden angezeigt"
                                    else -> "Synchronisierung abgeschlossen"
                                },
                                style = VellumTypography.CardTitle,
                            )
                            if (r != null) Text(
                                "${r.new} neu · ${r.changed} aktualisiert · ${r.unchanged} unverändert · ${r.deleted} gelöscht" + if (r.failed > 0) " · ${r.failed} fehlgeschlagen" else "",
                                style = VellumTypography.Caption,
                            )
                        }
                    }
                }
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
                            else -> VolumeList(fresh, loading, byMonth = false, pins = pins, hint = "Neue Bände verschwinden nach 24 Stunden. Halte einen Band gedrückt, um ihn zu merken.") { v ->
                                val set = prefs.getStringSet("pins", emptySet()).orEmpty().toMutableSet()
                                if (!set.add("${v.id}")) set.remove("${v.id}")
                                prefs.edit().putStringSet("pins", set).apply()
                                tick++
                            }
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
private fun VolumeList(
    volumes: List<Volume>,
    loading: Boolean,
    byMonth: Boolean,
    pins: Set<String> = emptySet(),
    hint: String? = null,
    onPin: ((Volume) -> Unit)? = null,
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(VellumSpacing.L), verticalArrangement = Arrangement.spacedBy(VellumSpacing.M)) {
        if (hint != null && volumes.isNotEmpty()) item(key = "hint") { Text(hint, style = VellumTypography.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (byMonth) volumes.groupBy { it.date / 100 }.forEach { (month, list) ->
            stickyHeader(key = "m$month") {
                val label = parse(month * 100 + 1)?.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMANY)) ?: "Termin offen"
                Surface(Modifier.fillMaxWidth()) { VellumSectionHeader(label, count = list.size) }
            }
            items(list.distinctBy { it.id }, key = { it.id }) { VolumeCard(it, false, Modifier.animateItem(), null) }
        } else items(volumes.distinctBy { it.id }, key = { it.id }) { v ->
            VolumeCard(v, "${v.id}" in pins, Modifier.animateItem(), onPin?.let { pin -> { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); pin(v) } })
        }
        if (volumes.isEmpty() && !loading) item {
            VellumEmptyState(Icons.Default.Star, "Hier gibt es noch nichts", "Verbundene Reihen erscheinen hier, sobald es Neuigkeiten gibt.")
        }
    }
}

@Composable
private fun VolumeCard(volume: Volume, pinned: Boolean, modifier: Modifier, onLongClick: (() -> Unit)?) {
    VellumBookCard(volume.cover, volume.title, modifier, onLongClick = onLongClick) {
        Text(volume.series, style = VellumTypography.Overline, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        VellumChip(dateText(volume.date))
        if (pinned) VellumChip("★ Gemerkt")
    }
}
