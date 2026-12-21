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

// Saved data, comparison with the site and the background refresh.

internal val ranobeLanguages = listOf("en" to "Englisch", "de" to "Deutsch", "ja" to "Japanisch", "fr" to "Französisch", "es" to "Spanisch")

internal const val HOUR = 60 * 60 * 1000L

// ---------------------------------------------------------------- data

internal class VolumeInfo(
    val number: Int,
    val remoteId: Int,
    val title: String,
    val ownedCover: String?,
    val remoteCover: String?,
    val owned: Boolean,
    val date: Int,
)

internal class SeriesInfo(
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

internal class Volume(val id: Int, val series: String, val title: String, val date: Int, val cover: String?)

internal class Hub(
    val series: List<SeriesInfo> = emptyList(),
    val upcoming: List<Volume> = emptyList(),
    val fresh: List<Volume> = emptyList(),
)

internal fun today() = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE).toInt()

internal fun linkedSeries(prefs: SharedPreferences) = prefs.all.filterKeys { it.startsWith("series:") }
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

/** Returns the saved answer while it is young enough; asks the site otherwise and falls back to the saved one when offline. */
internal suspend fun cached(cache: JSONObject, key: String, maxAge: Long, network: Boolean, load: suspend () -> JSONObject): JSONObject? {
    val old = cache.optJSONObject(key)
    if (old != null && (!network || System.currentTimeMillis() - old.getLong("at") < maxAge)) return old
    if (!network) return null
    return try {
        load().put("at", System.currentTimeMillis()).also { cache.put(key, it) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        old ?: throw e
    }
}

internal fun names(array: JSONArray?, role: String): List<String> = (0 until (array?.length() ?: 0)).map { array!!.getJSONObject(it) }
    .filter { it.optString("role_type") == role }
    .map { it.optString("romaji").ifBlank { it.optString("name") } }
    .distinct()

/**
 * Compares the saved data with the site and only loads what is out of date: series older than [maxAge],
 * volumes without a known date, and upcoming dates. Volumes already released are never asked again.
 * With [network] = false it only reads the saved data, so the screen can show it at once.
 * [initial] stays on screen until a series has been replaced, nothing disappears while loading.
 */
internal suspend fun hubLoader(
    context: Context,
    initial: Hub,
    maxAge: Long,
    network: Boolean,
    onOffline: () -> Unit,
    update: (Hub) -> Unit,
) {
    val prefs = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE)
    val file = File(context.filesDir, "ranobedb_cache.json")
    val cache = withContext(Dispatchers.IO) { runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject()) }
    val token = prefs.getString("token", "").orEmpty()
    val infos = LinkedHashMap<String, SeriesInfo>().also { map -> initial.series.forEach { map[it.name] = it } }
    var offline = false
    fun publish() {
        val list = infos.values.sortedBy { it.title.lowercase() }
        fun pick(test: (VolumeInfo) -> Boolean) = list.flatMap { s ->
            s.volumes.filter(test).map { Volume(it.remoteId, s.title, it.title, it.date, it.remoteCover) }
        }
        update(Hub(list, pick { it.date > today() }, pick { it.date in 1..today() }))
    }
    try {
        linkedSeries(prefs).forEach { (name, seriesId) ->
            val lang = prefs.getString("lang:$name", "en") ?: "en"
            val offset = prefs.getInt("offset:$name", 0)
            val ownedJson = runCatching { JSONArray(prefs.getString("owned:$name", "[]")) }.getOrDefault(JSONArray())
            val ownedCovers = (0 until ownedJson.length()).associate { ownedJson.getJSONObject(it).let { o -> o.getInt("n") to o.optString("c") } }
            val series = try {
                cached(cache, "s2:$seriesId", maxAge, network) {
                    val remote = call(token, "/series/$seriesId").getJSONObject("series")
                    JSONObject().put("title", remote.optString("title"))
                        .put("books", remote.getJSONArray("books"))
                        .put("authors", JSONArray(names(remote.optJSONArray("staff"), "author")))
                        .put("artists", JSONArray(names(remote.optJSONArray("staff"), "artist")))
                        .put("genres", JSONArray((0 until (remote.optJSONArray("tags")?.length() ?: 0)).map { remote.getJSONArray("tags").getJSONObject(it) }
                            .filter { it.optString("ttype") == "genre" }.map { it.optString("name") }))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                offline = true
                null
            } ?: return@forEach
            val all = parseVolumes(series.getJSONArray("books"))
            val group = all.filter { it.special == isSpecialName(name) }.ifEmpty { all }
            val volumes = mutableListOf<VolumeInfo>()
            for ((position, v) in group.withIndex()) {
                val owned = ownedCovers.containsKey(v.number - offset)
                var date = 0
                var cover: String? = null
                if (!owned) {
                    val old = cache.optJSONObject("b${v.id}")
                    val released = old?.optJSONObject("dates")?.optInt(lang, 0)?.let { it in 1..today() } == true
                    val book = if (released) old else try {
                        cached(cache, "b${v.id}", maxAge, network) {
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
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        offline = true
                        null
                    }
                    if (book != null) {
                        date = book.getJSONObject("dates").optInt(lang, 0)
                        cover = book.optString("cover").ifEmpty { null }?.let { "https://images.ranobedb.org/$it" }
                    }
                }
                volumes += VolumeInfo(v.number, v.id, v.title, ownedCovers[v.number - offset]?.ifEmpty { null }, cover, owned, date)
                if (network && position % 6 == 5) publish()
            }
            infos[name] = SeriesInfo(
                name, series.getString("title"),
                series.getJSONArray("authors").let { a -> (0 until a.length()).map { a.getString(it) } },
                series.getJSONArray("artists").let { a -> (0 until a.length()).map { a.getString(it) } },
                series.getJSONArray("genres").let { a -> (0 until a.length()).map { a.getString(it) } },
                volumes.toList(), ownedCovers.values.firstOrNull { it.isNotEmpty() }, lang,
            )
            publish()
        }
        if (network && !offline) prefs.edit().putLong("hub_updated", System.currentTimeMillis()).apply()
        if (offline) onOffline()
    } finally {
        if (network) runCatching { file.writeText(cache.toString()) }
    }
}

/** Refreshes the cache twice a day in the background, so the area is current when you open it. */
class RanobeRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        hubLoader(applicationContext, Hub(), 12 * HOUR, true, {}) {}
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.retry()
    }
}

internal fun schedule(context: Context) {
    val request = PeriodicWorkRequestBuilder<RanobeRefreshWorker>(12, TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("ranobedb_refresh", ExistingPeriodicWorkPolicy.KEEP, request)
}

// ---------------------------------------------------------------- drawer + screen

