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
import androidx.compose.ui.res.stringResource
import com.aryan.reader.R

/** The RanobeDB card inside the series view settings: connect, language, auto sync, info and manual sync. */
@Composable
internal fun RanobeSyncSection(seriesName: String, unsorted: List<RecentFileItem>) {
    val volumes = unsorted.sortedBy { it.seriesIndex ?: Double.MAX_VALUE }
    var connecting by remember { mutableStateOf(false) }
    var showVolumes by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(prefs.getString("token", "").orEmpty()) }
    var seriesId by remember { mutableStateOf(prefs.getInt("series:$seriesName", 0)) }
    var offset by remember { mutableStateOf(prefs.getInt("offset:$seriesName", 0)) }
    var query by remember { mutableStateOf(seriesName) }
    var results by remember { mutableStateOf(emptyList<Remote>()) }
    var books by remember { mutableStateOf(emptyList<RemoteVolume>()) }
    var lang by remember { mutableStateOf(prefs.getString("lang:$seriesName", "en") ?: "en") }
    var title by remember { mutableStateOf(prefs.getString("title:$seriesName", "").orEmpty()) }
    var auto by remember { mutableStateOf(prefs.getBoolean("auto:$seriesName", false)) }
    var info by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf(emptyList<String>()) }
    var related by remember { mutableStateOf(emptyList<String>()) }
    var showInfo by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun task(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { message = e.message ?: context.getString(R.string.ranobe_failed) }
            busy = false
        }
    }
    LaunchedEffect(seriesId) {
        if (seriesId != 0 && token.isNotBlank()) task {
            val series = call(token, "/series/$seriesId").getJSONObject("series")
            title = series.optString("title", title)
            info = series.optString("description").replace(Regex("\\[/?[a-z]+[^\\]]*\\]"), "")
            series.optJSONArray("tags")?.let { arr -> tags = (0 until arr.length()).map { arr.getJSONObject(it).optString("name") }.filter { it.isNotEmpty() } }
            series.optJSONArray("child_series")?.let { arr -> related = (0 until arr.length()).map { arr.getJSONObject(it).optString("title") }.filter { it.isNotEmpty() } }
            books = parseVolumes(series.getJSONArray("books"))
        }
    }

    // Only finished or rated volumes are sent, so nothing else on the site is touched.
    val matches = volumes.mapIndexedNotNull { i, volume ->
        val number = volume.seriesIndex?.toInt() ?: (i + 1)
        val remote = matchVolume(books, seriesName, number, offset) ?: return@mapIndexedNotNull null
        if (volume.isRead() || bookStars(volume.bookId) != null) volume to remote else null
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).animateContentSize(spring(dampingRatio = 0.7f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("RanobeDB", style = MaterialTheme.typography.titleMedium)
            if (seriesId == 0) {
                Text(stringResource(R.string.ranobe_not_linked), style = MaterialTheme.typography.bodyMedium)
                Button({ connecting = true }) { Text(stringResource(R.string.ranobe_link_series)) }
            } else {
                Text(title.ifBlank { seriesName }, style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.ranobe_read_summary, volumes.count { it.isRead() }, volumes.size, matches.size) +
                        (seriesStarValue(seriesName, volumes)?.let { " · %.1f ★".format(it) } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ranobe_auto_send), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(auto, { auto = it; prefs.edit().putBoolean("auto:$seriesName", it).apply() })
                }
                Text(stringResource(R.string.ranobe_i_read_in), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ranobeLanguages.forEach { (code, label) ->
                        FilterChip(lang == code, { lang = code; prefs.edit().putString("lang:$seriesName", code).apply() }, { Text(label) })
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)
                prefs.getString("last:$seriesName", null)?.let { Text(stringResource(R.string.ranobe_last_auto, it), style = MaterialTheme.typography.bodySmall) }
                Button(modifier = Modifier.fillMaxWidth(), enabled = !busy && books.isNotEmpty() && matches.isNotEmpty(), onClick = {
                task {
                    matches.forEachIndexed { i, (volume, remote) ->
                        message = context.getString(R.string.ranobe_sending, i + 1, matches.size)
                        val status = if (volume.isRead()) "Finished" else "Reading"
                        call(token, "/user/book/${remote.id}", entry(status, bookStars(volume.bookId)?.toDouble()))
                    }
                    val read = volumes.count { it.isRead() }
                    val complete = read == volumes.size && volumes.size >= books.count { it.special == isSpecialName(seriesName) }
                    val body = entry(if (complete) "Finished" else "Reading", seriesStarValue(seriesName, volumes))
                        .put("volumes_read", read)
                        .put("langs", JSONArray().put(lang))
                        .put("formats", JSONArray())
                    call(token, "/user/series/$seriesId", body)
                    message = context.getString(R.string.ranobe_transferred, matches.size)
                }
                }) { Text(stringResource(R.string.ranobe_sync_now)) }
                Text(
                    stringResource(R.string.ranobe_overwrites_warning),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                )
                TextButton({ showInfo = !showInfo }) { Text(stringResource(if (showInfo) R.string.ranobe_hide_info else R.string.ranobe_show_info)) }
                if (showInfo) {
                    Text(info.ifBlank { stringResource(R.string.ranobe_no_description) }, style = MaterialTheme.typography.bodySmall, maxLines = 12, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if (tags.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.take(20).forEach { SuggestionChip({}, { Text(it) }) }
                    }
                    if (related.isNotEmpty()) Text(stringResource(R.string.ranobe_related, related.joinToString(", ")), style = MaterialTheme.typography.labelMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ showVolumes = !showVolumes }, Modifier.weight(1f)) {
                        Text(stringResource(if (showVolumes) R.string.ranobe_hide_matching else R.string.ranobe_check_matching))
                    }
                    TextButton(enabled = !busy, onClick = {
                        seriesId = 0; books = emptyList(); message = ""; prefs.edit().remove("series:$seriesName").apply()
                    }) { Text(stringResource(R.string.ranobe_disconnect)) }
                }
                if (showVolumes) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ranobe_offset, offset), Modifier.weight(1f))
                        listOf(-1 to "−", 1 to "+").forEach { (step, label) ->
                            FilledTonalIconButton(enabled = !busy, onClick = {
                                offset += step; prefs.edit().putInt("offset:$seriesName", offset).apply()
                            }) { Text(label) }
                        }
                    }
                    matches.forEach { (volume, remote) ->
                        Text("${volume.title ?: volume.displayName}\n→ ${remote.title}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (connecting && seriesId == 0) AlertDialog(
        onDismissRequest = { connecting = false },
        title = { Text(stringResource(R.string.ranobe_link_series)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    token, { token = it.trim(); prefs.edit().putString("token", token).apply() },
                    label = { Text(stringResource(R.string.ranobe_token_label)) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)
                if (seriesId == 0) {
                    OutlinedTextField(query, { query = it }, label = { Text(stringResource(R.string.ranobe_search_series)) }, singleLine = true)
                    TextButton(enabled = !busy && token.isNotBlank(), onClick = {
                        task {
                            val name = call(token, "/user/me").optString("username")
                            results = call(token, "/series?q=" + URLEncoder.encode(query, "UTF-8")).getJSONArray("series").remotes()
                            message = context.getString(R.string.ranobe_signed_in, name, results.size)
                        }
                    }) { Text(stringResource(R.string.ranobe_search)) }
                    LazyColumn(Modifier.heightIn(max = 220.dp)) {
                        items(results) { r ->
                            Text(r.title, Modifier.fillMaxWidth().clickable {
                                seriesId = r.id; title = r.title; message = ""; connecting = false; auto = true; prefs.edit().putString("title:$seriesName", r.title).putBoolean("auto:$seriesName", true).apply(); prefs.edit().putInt("series:$seriesName", r.id).commit(); RanobeSnapshot.saveSeries(context, seriesName, unsorted)
                            }.padding(vertical = 10.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ connecting = false }) { Text(stringResource(R.string.ranobe_close)) } },
    )
}

