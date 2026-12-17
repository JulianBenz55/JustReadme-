package com.aryan.reader

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aryan.reader.data.RecentFileItem
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

private const val BASE = "https://ranobedb.org/api/v0"

private class Remote(val id: Int, val title: String)

private suspend fun call(token: String, path: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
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
        if (code !in 200..299) error("Fehler $code bei $path")
        JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
    } finally {
        connection.disconnect()
    }
}

private fun JSONArray.remotes() = (0 until length()).map {
    getJSONObject(it).let { o -> Remote(o.getInt("id"), o.optString("title")) }
}

private fun entry(status: String, stars: Double?) = JSONObject()
    .put("readingStatus", status)
    .put("selectedCustLabels", JSONArray())
    .apply { if (stars != null) put("score", (stars * 2).coerceIn(1.0, 10.0).let { (it * 10).roundToInt() / 10.0 }) }

private fun RecentFileItem.isRead() = (progressPercentage ?: 0f) >= 99f

@Composable
internal fun RanobeSyncButton(seriesName: String, volumes: List<RecentFileItem>) {
    var open by remember { mutableStateOf(false) }
    FilledTonalButton(onClick = { open = true }, modifier = Modifier.padding(top = 8.dp)) { Text("RanobeDB-Sync") }
    if (open) SyncDialog(seriesName, volumes.sortedBy { it.seriesIndex ?: Double.MAX_VALUE }) { open = false }
}

@Composable
private fun SyncDialog(seriesName: String, volumes: List<RecentFileItem>, onClose: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ranobedb", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(prefs.getString("token", "").orEmpty()) }
    var seriesId by remember { mutableStateOf(prefs.getInt("series:$seriesName", 0)) }
    var offset by remember { mutableStateOf(prefs.getInt("offset:$seriesName", 0)) }
    var query by remember { mutableStateOf(seriesName) }
    var results by remember { mutableStateOf(emptyList<Remote>()) }
    var books by remember { mutableStateOf(emptyList<Remote>()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun task(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) { message = e.message ?: "Fehlgeschlagen" }
            busy = false
        }
    }
    LaunchedEffect(seriesId) {
        if (seriesId != 0 && token.isNotBlank()) task {
            books = call(token, "/series/$seriesId").getJSONObject("series").getJSONArray("books").remotes()
        }
    }

    // Only finished or rated volumes are sent, so nothing else on the site is touched.
    val matches = volumes.mapIndexedNotNull { i, volume ->
        val number = volume.seriesIndex?.toInt() ?: (i + 1)
        val remote = books.getOrNull(number - 1 + offset) ?: return@mapIndexedNotNull null
        if (volume.isRead() || bookStars(volume.bookId) != null) volume to remote else null
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("RanobeDB") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    token, { token = it.trim(); prefs.edit().putString("token", token).apply() },
                    label = { Text("Token (Webseite → Settings)") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.primary)
                if (seriesId == 0) {
                    OutlinedTextField(query, { query = it }, label = { Text("Reihe suchen") }, singleLine = true)
                    TextButton(enabled = !busy && token.isNotBlank(), onClick = {
                        task {
                            val name = call(token, "/user/me").optString("username")
                            results = call(token, "/series?q=" + URLEncoder.encode(query, "UTF-8")).getJSONArray("series").remotes()
                            message = "Angemeldet als $name · ${results.size} Treffer"
                        }
                    }) { Text("Suchen") }
                    LazyColumn(Modifier.heightIn(max = 220.dp)) {
                        items(results) { r ->
                            Text(r.title, Modifier.fillMaxWidth().clickable {
                                seriesId = r.id; message = ""; prefs.edit().putInt("series:$seriesName", r.id).apply()
                            }.padding(vertical = 10.dp))
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Versatz $offset", Modifier.weight(1f))
                        listOf(-1 to "−", 1 to "+").forEach { (step, label) ->
                            TextButton({ offset += step; prefs.edit().putInt("offset:$seriesName", offset).apply() }) { Text(label) }
                        }
                        TextButton({ seriesId = 0; books = emptyList(); prefs.edit().remove("series:$seriesName").apply() }) { Text("Trennen") }
                    }
                    Text(
                        "Achtung: Vorhandene Einträge auf der Webseite werden ersetzt (Notizen, Daten, eigene Labels).",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    )
                    LazyColumn(Modifier.heightIn(max = 240.dp)) {
                        items(matches) { (volume, remote) ->
                            Text(
                                "${volume.title ?: volume.displayName}\n→ ${remote.title}" +
                                    (if (volume.isRead()) " · gelesen" else "") +
                                    (bookStars(volume.bookId)?.let { " · $it ★" } ?: ""),
                                Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = !busy && seriesId != 0 && matches.isNotEmpty(), onClick = {
                task {
                    matches.forEachIndexed { i, (volume, remote) ->
                        message = "Sende ${i + 1}/${matches.size}"
                        val status = if (volume.isRead()) "Finished" else "Reading"
                        call(token, "/user/book/${remote.id}", entry(status, bookStars(volume.bookId)?.toDouble()))
                    }
                    val read = volumes.count { it.isRead() }
                    val complete = read == volumes.size && volumes.size >= books.size
                    val body = entry(if (complete) "Finished" else "Reading", seriesStarValue(seriesName, volumes))
                        .put("volumes_read", read)
                        .put("langs", JSONArray().put("en"))
                        .put("formats", JSONArray())
                    call(token, "/user/series/$seriesId", body)
                    message = "Fertig: ${matches.size} Bände und die Reihe übertragen"
                }
            }) { Text("Synchronisieren") }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Schließen") } },
    )
}
