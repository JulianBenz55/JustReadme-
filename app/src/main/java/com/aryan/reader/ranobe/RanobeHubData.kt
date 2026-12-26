package com.aryan.reader.ranobe


import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.flow.MutableStateFlow
import java.security.MessageDigest
import java.io.IOException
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

/** Languages offered for reading, named in the app language. */
internal val ranobeLanguages: List<Pair<String, String>>
    get() = listOf("en", "de", "ja", "fr", "es").map { code ->
        code to Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.uppercase() }
    }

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
    val status: String,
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
    /** Writes the owned volumes of every linked series; does nothing for unlinked ones. */
    fun save(context: Context, library: List<RecentFileItem>) {
        val prefs = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE)
        val linked = linkedSeries(prefs)
        if (linked.isEmpty()) return
        linked.forEach { (name, _) -> saveSeries(context, name, library.filter { it.seriesName?.trim() == name }) }
    }

    /**
     * Writes the owned volumes of one series right away. Called when a series gets linked, so the
     * RanobeDB area can match volumes and show covers the first time it is opened (commit, not apply:
     * the screen reads it a moment later).
     */
    fun saveSeries(context: Context, name: String, volumes: List<RecentFileItem>) {
        val prefs = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE)
        val local = volumes.sortedBy { it.seriesIndex ?: Double.MAX_VALUE }
        val array = JSONArray()
        local.forEachIndexed { i, book ->
            array.put(JSONObject().put("n", book.seriesIndex?.toInt() ?: (i + 1)).put("c", book.coverImagePath.orEmpty()))
        }
        val key = "owned:$name"
        val text = array.toString()
        if (prefs.getString(key, null) != text) prefs.edit().putString(key, text).commit()
    }
}

internal fun names(array: JSONArray?, role: String): List<String> = (0 until (array?.length() ?: 0)).map { array!!.getJSONObject(it) }
    .filter { it.optString("role_type") == role }
    .map { it.optString("romaji").ifBlank { it.optString("name") } }
    .distinct()

/** Builds the screen data from the saved records only: no network, so it is instant and works offline. */
internal fun buildHub(context: Context): Hub {
    val prefs = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE)
    val list = linkedSeries(prefs).mapNotNull { (name, seriesId) ->
        val series = RanobeStore.get(context, "s2:$seriesId") ?: return@mapNotNull null
        val lang = prefs.getString("lang:$name", "en") ?: "en"
        val offset = prefs.getInt("offset:$name", 0)
        val ownedJson = runCatching { JSONArray(prefs.getString("owned:$name", "[]")) }.getOrDefault(JSONArray())
        val ownedCovers = (0 until ownedJson.length()).associate { ownedJson.getJSONObject(it).let { o -> o.getInt("n") to o.optString("c") } }
        val all = parseVolumes(series.getJSONArray("books"))
        val volumes = all.filter { it.special == isSpecialName(name) }.ifEmpty { all }.map { v ->
            val owned = ownedCovers.containsKey(v.number - offset)
            val book = if (owned) null else RanobeStore.get(context, "b${v.id}")
            VolumeInfo(
                v.number, v.id, v.title, ownedCovers[v.number - offset]?.ifEmpty { null },
                book?.optString("cover")?.ifEmpty { null }?.let { "https://images.ranobedb.org/$it" },
                owned, book?.optJSONObject("dates")?.optInt(lang, 0) ?: 0,
            )
        }
        fun strings(key: String) = series.getJSONArray(key).let { a -> (0 until a.length()).map { a.getString(it) } }
        SeriesInfo(name, series.getString("title"), strings("authors"), strings("artists"), strings("genres"), volumes, ownedCovers.values.firstOrNull { it.isNotEmpty() }, lang, series.optString("status"))
    }.sortedBy { it.title.lowercase() }
    fun pick(test: (VolumeInfo) -> Boolean) = list.flatMap { s -> s.volumes.filter(test).map { Volume(it.remoteId, s.title, it.title, it.date, it.remoteCover) } }
    return Hub(list, pick { it.date > today() }, pick { it.date in 1..today() })
}

/** Refreshes the cache twice a day in the background, so the area is current when you open it. */
class RanobeRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val before = buildHub(applicationContext).series
        RanobeSyncEngine.sync(applicationContext, 12 * HOUR) {}
        notifyRanobeNews(applicationContext, before, buildHub(applicationContext).series)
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

