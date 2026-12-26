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
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal class SyncReport(
    var new: Int = 0,
    var changed: Int = 0,
    var unchanged: Int = 0,
    var deleted: Int = 0,
    var failed: Int = 0,
    var offline: Boolean = false,
) {
    val changes get() = new + changed + deleted
    fun copy() = SyncReport(new, changed, unchanged, deleted, failed, offline)
}

/**
 * Incremental sync. The API has no delta or ETag support, so the records are fetched and compared with the saved ones:
 * only new or really changed records are written, unchanged ones only get a new check time. A record is deleted only
 * when the site answers 404 for it, or when a successful series answer no longer lists a volume - never after a failure.
 * Only one run at a time; a second caller gets null.
 */
internal object RanobeSyncEngine {
    private val lock = Mutex()
    val running = MutableStateFlow(false)

    private fun sorted(list: List<String>) = JSONArray(list.distinct().sorted())

    suspend fun sync(context: Context, maxAge: Long, onProgress: (SyncReport) -> Unit): SyncReport? {
        if (!lock.tryLock()) return null
        running.value = true
        val report = SyncReport()
        val prefs = context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE)
        val token = prefs.getString("token", "").orEmpty()
        var touched = 0
        fun count(change: RanobeStore.Change) {
            when (change) {
                RanobeStore.Change.NEW -> report.new++
                RanobeStore.Change.CHANGED -> report.changed++
                RanobeStore.Change.UNCHANGED -> report.unchanged++
            }
            if (++touched % 5 == 0 || change != RanobeStore.Change.UNCHANGED) onProgress(report.copy())
        }
        fun fresh(key: String): Boolean = RanobeStore.get(context, key)?.let { System.currentTimeMillis() - it.optLong("at") < maxAge } == true
        try {
            for ((name, seriesId) in linkedSeries(prefs)) {
                if (report.offline) break
                val lang = prefs.getString("lang:$name", "en") ?: "en"
                val offset = prefs.getInt("offset:$name", 0)
                val ownedJson = runCatching { JSONArray(prefs.getString("owned:$name", "[]")) }.getOrDefault(JSONArray())
                val owned = (0 until ownedJson.length()).map { ownedJson.getJSONObject(it).getInt("n") }.toSet()
                val seriesKey = "s2:$seriesId"
                val previousIds = RanobeStore.get(context, seriesKey)?.optJSONArray("books")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).getInt("id") } }.orEmpty()
                if (!fresh(seriesKey)) {
                    try {
                        val remote = call(token, "/series/$seriesId").getJSONObject("series")
                        val books = JSONArray()
                        val raw = remote.getJSONArray("books")
                        (0 until raw.length()).forEach { books.put(JSONObject().put("id", raw.getJSONObject(it).getInt("id")).put("title", raw.getJSONObject(it).optString("title"))) }
                        val tags = remote.optJSONArray("tags")
                        val record = JSONObject().put("title", remote.optString("title")).put("books", books)
                            .put("status", remote.optString("publication_status"))
                            .put("authors", sorted(names(remote.optJSONArray("staff"), "author")))
                            .put("artists", sorted(names(remote.optJSONArray("staff"), "artist")))
                            .put("genres", sorted((0 until (tags?.length() ?: 0)).map { tags!!.getJSONObject(it) }.filter { it.optString("ttype") == "genre" }.map { it.optString("name") }))
                        count(RanobeStore.put(context, seriesKey, record))
                        // The complete series answer is the confirmation that a volume is gone.
                        val now = (0 until books.length()).map { books.getJSONObject(it).getInt("id") }.toSet()
                        previousIds.filter { it !in now }.forEach { if (RanobeStore.remove(context, "b$it")) report.deleted++ }
                    } catch (e: RanobeHttpException) {
                        if (e.code == 404 && RanobeStore.remove(context, seriesKey)) report.deleted++ else report.failed++
                        continue
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        report.offline = true
                        break
                    } catch (e: Exception) {
                        report.failed++
                        continue
                    }
                }
                val series = RanobeStore.get(context, seriesKey) ?: continue
                val all = parseVolumes(series.getJSONArray("books"))
                val group = all.filter { it.special == isSpecialName(name) }.ifEmpty { all }
                for (v in group) {
                    if (v.number - offset in owned) continue
                    val key = "b${v.id}"
                    val released = RanobeStore.get(context, key)?.optJSONObject("dates")?.optInt(lang, 0)?.let { it in 1..today() } == true
                    if (released || fresh(key)) continue
                    try {
                        val remote = call(token, "/book/${v.id}").getJSONObject("book")
                        val releases = remote.getJSONArray("releases")
                        val dates = JSONObject()
                        (0 until releases.length()).map { releases.getJSONObject(it) }.filter { it.optString("format") == "digital" }.forEach {
                            val code = it.optString("lang")
                            val d = it.optInt("release_date")
                            if (d > 0 && (!dates.has(code) || d < dates.getInt(code))) dates.put(code, d)
                        }
                        count(RanobeStore.put(context, key, JSONObject().put("title", remote.optString("title")).put("dates", dates)
                            .put("cover", remote.optJSONObject("image")?.optString("filename").orEmpty())))
                    } catch (e: RanobeHttpException) {
                        if (e.code == 404 && RanobeStore.remove(context, key)) report.deleted++ else report.failed++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        report.offline = true
                        break
                    } catch (e: Exception) {
                        report.failed++
                    }
                }
            }
            if (!report.offline && report.failed == 0) prefs.edit().putLong("hub_updated", System.currentTimeMillis()).apply()
            return report
        } finally {
            RanobeStore.flush(context)
            onProgress(report.copy())
            running.value = false
            lock.unlock()
        }
    }
}
