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

/**
 * The local record store: one JSON file with one record per stable id ("s2:<series id>", "b<book id>").
 * Every record carries a hash of its normalised content ("h") and the time it was last checked ("at").
 * Writes are atomic (temp file + rename), so an interrupted sync can never leave a broken file behind.
 */
internal object RanobeStore {
    enum class Change { NEW, CHANGED, UNCHANGED }

    private var data: JSONObject? = null
    private var dirty = false

    private fun file(context: Context) = File(context.applicationContext.filesDir, "ranobedb_cache.json")

    @Synchronized
    private fun load(context: Context): JSONObject = data ?: (runCatching { JSONObject(file(context).readText()) }.getOrDefault(JSONObject())).also { data = it }

    @Synchronized
    fun get(context: Context, key: String): JSONObject? = load(context).optJSONObject(key)

    @Synchronized
    fun keys(context: Context): List<String> = load(context).keys().asSequence().toList()

    /** Canonical form: object keys sorted, so the order of fields in the answer never matters. */
    private fun canonical(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence().sorted().joinToString(",", "{", "}") { "\"$it\":" + canonical(value.opt(it)) }
        is JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { canonical(value.opt(it)) }
        is String -> JSONObject.quote(value)
        else -> value.toString()
    }

    private fun hash(record: JSONObject): String {
        val copy = JSONObject(record.toString()).apply { remove("h"); remove("at") }
        return MessageDigest.getInstance("SHA-256").digest(canonical(copy).toByteArray()).joinToString("") { "%02x".format(it) }
    }

    /** Writes the record only if its content really differs from the saved one; otherwise just notes the check time. */
    @Synchronized
    fun put(context: Context, key: String, record: JSONObject): Change {
        val all = load(context)
        val old = all.optJSONObject(key)
        val newHash = hash(record)
        if (old != null && old.optString("h").ifEmpty { hash(old) } == newHash) {
            old.put("h", newHash).put("at", System.currentTimeMillis())
            dirty = true // only the check time changes
            return Change.UNCHANGED
        }
        all.put(key, record.put("h", newHash).put("at", System.currentTimeMillis()))
        dirty = true
        return if (old == null) Change.NEW else Change.CHANGED
    }

    @Synchronized
    fun remove(context: Context, key: String): Boolean {
        val all = load(context)
        if (!all.has(key)) return false
        all.remove(key)
        dirty = true
        return true
    }

    @Synchronized
    fun flush(context: Context) {
        val all = data ?: return
        if (!dirty) return
        val target = file(context)
        val temp = File(target.parentFile, target.name + ".tmp")
        runCatching {
            temp.writeText(all.toString())
            if (!temp.renameTo(target)) { target.delete(); temp.renameTo(target) }
            dirty = false
        }
    }
}
