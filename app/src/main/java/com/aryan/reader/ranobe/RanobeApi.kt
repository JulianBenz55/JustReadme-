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

/** Talks to the RanobeDB API and matches your volumes with the site's volumes. */
private const val BASE = "https://ranobedb.org/api/v0"

internal class RanobeHttpException(val code: Int, path: String) : RuntimeException("Fehler $code bei $path")

internal class RemoteVolume(val id: Int, val title: String, val number: Int, val special: Boolean)

internal val specialTitle = Regex("(?i)\\b(SP|side stor(y|ies)|spin-?off|short stor(y|ies)|anthology|gaiden|fan ?book|guide ?book|special)\\b")
internal val specialName = Regex("(?i)\\b(SP|side|spin|special|extra|gaiden)\\b")
internal val volumeNumber = Regex("(?i)(?:volume|vol\\.?|band|#)\\s*(\\d+)")

/** RanobeDB mixes spin-offs ("SP") into the main series, so normal and special volumes are numbered separately. */
internal fun parseVolumes(books: JSONArray): List<RemoteVolume> {
    val raw = (0 until books.length()).map { books.getJSONObject(it).let { o -> o.getInt("id") to o.optString("title") } }
    val special = raw.map { specialTitle.containsMatchIn(it.second) }
    fun group(flag: Boolean): List<RemoteVolume> {
        var position = 0
        return raw.indices.filter { special[it] == flag }.map {
            position++
            RemoteVolume(raw[it].first, raw[it].second, volumeNumber.find(raw[it].second)?.groupValues?.get(1)?.toIntOrNull() ?: position, flag)
        }
    }
    return group(false) + group(true)
}

internal fun isSpecialName(name: String) = specialName.containsMatchIn(name)

internal fun matchVolume(volumes: List<RemoteVolume>, localName: String, number: Int, offset: Int): RemoteVolume? =
    volumes.filter { it.special == isSpecialName(localName) }.ifEmpty { volumes }.firstOrNull { it.number == number + offset }

internal class Remote(val id: Int, val title: String)

internal suspend fun call(token: String, path: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
    delay(1100) // stays below the 60 requests per minute the site asks for
    val connection = URL(BASE + path).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            connection.requestMethod = "PUT"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val code = connection.responseCode
        if (code !in 200..299) throw RanobeHttpException(code, path)
        JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    } finally {
        connection.disconnect()
    }
}

internal fun JSONArray.remotes() = (0 until length()).map {
    getJSONObject(it).let { o -> Remote(o.getInt("id"), o.optString("title")) }
}

internal fun entry(status: String, stars: Double?) = JSONObject()
    .put("readingStatus", status)
    .put("selectedCustLabels", JSONArray())
    .apply { if (stars != null) put("score", (stars * 2).coerceIn(1.0, 10.0).let { (it * 10).roundToInt() / 10.0 }) }

internal fun RecentFileItem.isRead() = (progressPercentage ?: 0f) >= 99f

