/*
 * JustReadMe - modifications to Episteme Reader.
 * Copyright (C) 2026 Mulka
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.aryan.reader.webimport

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.aryan.reader.R
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.io.IOException
import java.net.URL
import kotlin.coroutines.cancellation.CancellationException

/** A website the user saved in "From web browser" so it can be opened again later. */
internal class WebSource(val name: String, val url: String)

internal object WebSourcesStore {
    private const val PREFS = "web_sources_prefs"
    private const val KEY = "sources"

    fun load(context: Context): List<WebSource> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val url = item.optString("url")
                if (url.isBlank()) null else WebSource(item.optString("name").ifBlank { url }, url)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, sources: List<WebSource>) {
        val array = JSONArray()
        sources.forEach { array.put(JSONObject().put("name", it.name).put("url", it.url)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }

    private const val CLIP_COUNTS = "web_clip_counts_prefs"

    private fun clipKey(sourceName: String) = sourceName.trim().lowercase()

    /** The number the next clip of this saved link gets (the stored value is "last number used"). */
    fun nextClipNumber(context: Context, sourceName: String): Int {
        val done = context.getSharedPreferences(CLIP_COUNTS, Context.MODE_PRIVATE).getInt(clipKey(sourceName), 0)
        return done + 1
    }

    /** Lets the user decide which number the next clip gets, e.g. after deleting chapters. */
    fun setNextClipNumber(context: Context, sourceName: String, number: Int) {
        val last = (number - 1).coerceAtLeast(-1)
        context.getSharedPreferences(CLIP_COUNTS, Context.MODE_PRIVATE).edit().putInt(clipKey(sourceName), last).apply()
    }

    /** The name the next clip of this saved link gets, e.g. "Overgeared 3". Does not count yet. */
    fun nextClipTitle(context: Context, sourceName: String): String =
        "${sourceName.trim()} ${nextClipNumber(context, sourceName)}"

    /** Call after a clip worked, so a failed clip does not use up a number. */
    fun markClipDone(context: Context, sourceName: String) {
        val prefs = context.getSharedPreferences(CLIP_COUNTS, Context.MODE_PRIVATE)
        prefs.edit().putInt(clipKey(sourceName), prefs.getInt(clipKey(sourceName), 0) + 1).apply()
    }
}

private fun defaultSourceName(url: String): String {
    val parsed = try {
        URL(url)
    } catch (e: Exception) {
        return url
    }
    val lastSegment = parsed.path.trim('/').substringAfterLast('/')
    return lastSegment.ifBlank { parsed.host.removePrefix("www.") }
}

/** "Next name": shows which number the next clip of [source] gets and lets the user change it. */
@Composable
private fun NextClipNumberDialog(
    source: WebSource,
    initialNumber: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initialNumber.toString()) }
    val number = text.toIntOrNull()?.takeIf { it >= 0 }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.web_sources_next_name)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.web_sources_next_name_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(6) },
                    label = { Text(stringResource(R.string.web_sources_next_number)) },
                    singleLine = true,
                    isError = number == null,
                    supportingText = {
                        Text(
                            if (number != null) stringResource(R.string.web_sources_next_preview, "${source.name.trim()} $number")
                            else stringResource(R.string.web_sources_next_invalid),
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { number?.let(onSave) }),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = number != null, onClick = { number?.let(onSave) }) {
                Text(stringResource(R.string.web_sources_next_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.web_sources_cancel)) } },
    )
}

@Composable
internal fun WebSourcesDialog(
    onDismiss: () -> Unit,
    onImported: (File) -> Unit,
) {
    val context = LocalContext.current
    val sources = remember { mutableStateListOf<WebSource>().apply { addAll(WebSourcesStore.load(context)) } }
    var urlInput by rememberSaveable { mutableStateOf("") }
    var nameInput by rememberSaveable { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }
    var browsingUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var browsingName by rememberSaveable { mutableStateOf<String?>(null) }
    var menuSourceUrl by remember { mutableStateOf<String?>(null) }
    var numberSourceUrl by remember { mutableStateOf<String?>(null) }

    /** Opens the browser; clips are numbered after the saved name ("Overgeared 1, 2, ...") if there is one. */
    fun startBrowsing(url: String, name: String?) {
        browsingName = name?.trim()?.takeIf { it.isNotEmpty() } ?: sources.firstOrNull { it.url == url }?.name
        browsingUrl = url
    }

    fun normalized(): String? {
        return try {
            WebImporters.normalizeUrl(urlInput)
        } catch (e: IllegalArgumentException) {
            inputError = e.message
            null
        }
    }

    val openUrl = browsingUrl
    if (openUrl != null) {
        WebBrowserScreen(
            startUrl = openUrl,
            sourceName = browsingName,
            onClose = { browsingUrl = null; browsingName = null },
            onImported = onImported,
        )
        return
    }
    val errorMessage = inputError

    sources.firstOrNull { it.url == numberSourceUrl }?.let { source ->
        NextClipNumberDialog(
            source = source,
            initialNumber = WebSourcesStore.nextClipNumber(context, source.name),
            onDismiss = { numberSourceUrl = null },
            onSave = { number ->
                WebSourcesStore.setNextClipNumber(context, source.name, number)
                numberSourceUrl = null
            },
        )
    }

    var hintExpanded by rememberSaveable { mutableStateOf(true) }
    val maxDialogHeight = (LocalConfiguration.current.screenHeightDp * 0.9f).dp

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            Modifier.fillMaxWidth().padding(16.dp).heightIn(max = maxDialogHeight),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(20.dp)) {
                // Title and the fold-away explanation stay visible; everything else scrolls.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.add_from_browser),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { hintExpanded = !hintExpanded }) {
                        Icon(
                            if (hintExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = stringResource(R.string.web_sources_toggle_hint),
                        )
                    }
                }
                AnimatedVisibility(visible = hintExpanded) {
                    Text(
                        stringResource(R.string.web_sources_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                    )
                }
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    sources.toList().forEach { source ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { startBrowsing(source.url, source.name) },
                        ) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(source.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        source.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box {
                                    IconButton(onClick = { menuSourceUrl = source.url }) {
                                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.web_sources_more))
                                    }
                                    DropdownMenu(
                                        expanded = menuSourceUrl == source.url,
                                        onDismissRequest = { menuSourceUrl = null },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.web_sources_next_name)) },
                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                            onClick = {
                                                menuSourceUrl = null
                                                numberSourceUrl = source.url
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.web_sources_delete)) },
                                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                            onClick = {
                                                menuSourceUrl = null
                                                sources.remove(source)
                                                WebSourcesStore.save(context, sources.toList())
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it; inputError = null },
                        placeholder = { Text("https://example.com") },
                        singleLine = true,
                        isError = errorMessage != null,
                        supportingText = if (errorMessage != null) ({ Text(errorMessage) }) else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { normalized()?.let { startBrowsing(it, nameInput) } }),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        placeholder = { Text(stringResource(R.string.web_sources_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                // Buttons stay pinned below the scrolling area; "Browse" gets its own full-width row
                // so its label never wraps letter by letter.
                Button(
                    enabled = urlInput.isNotBlank(),
                    onClick = { normalized()?.let { startBrowsing(it, nameInput) } },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                ) { Text(stringResource(R.string.web_sources_browse), maxLines = 1, softWrap = false) }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.web_import_close), maxLines = 1, softWrap = false) }
                    TextButton(
                        enabled = urlInput.isNotBlank(),
                        onClick = {
                            normalized()?.let { url ->
                                if (sources.none { it.url == url }) {
                                    sources.add(WebSource(nameInput.trim().ifBlank { defaultSourceName(url) }, url))
                                    WebSourcesStore.save(context, sources.toList())
                                }
                                urlInput = ""
                                nameInput = ""
                            }
                        },
                    ) { Text(stringResource(R.string.web_sources_add), maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun WebBrowserScreen(
    startUrl: String,
    sourceName: String? = null,
    onClose: () -> Unit,
    onImported: (File) -> Unit,
    /**
     * When set, the browser is a way to get past a login or challenge for an import: the top bar
     * shows [captureLabel], and tapping it hands over the rendered page (HTML, URL, WebView
     * User-Agent) instead of clipping it as a book.
     */
    captureLabel: String? = null,
    onCapture: ((html: String, url: String, userAgent: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Normales Lesen im Browser zählt für die Lesestatistik (nicht beim Login/Challenge-Modus).
    if (captureLabel == null) com.aryan.reader.stats.ReadingSessionEffect()
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageTitle by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf(startUrl) }
    var progress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    fun clipPage() {
        val view = webView ?: return
        if (busy) return
        busy = true
        view.evaluateJavascript("(function(){return document.documentElement.outerHTML;})()") { raw ->
            scope.launch {
                try {
                    val html = JSONTokener(raw).nextValue() as? String ?: throw IOException("The page could not be read")
                    // A saved link name gives every clip a running number: "Overgeared 1", "Overgeared 2", ...
                    val numberedTitle = sourceName?.takeIf { it.isNotBlank() }
                        ?.let { WebSourcesStore.nextClipTitle(context, it) }
                    val file = WebImporters.clipHtml(context.applicationContext, html, view.url ?: currentUrl, numberedTitle)
                    if (sourceName != null && numberedTitle != null) WebSourcesStore.markClipDone(context, sourceName)
                    onImported(file)
                    toast(context.getString(R.string.web_browser_clipped))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast(e.message ?: e.javaClass.simpleName)
                } finally {
                    busy = false
                }
            }
        }
    }

    fun capturePage() {
        val view = webView ?: return
        val handler = onCapture ?: return
        if (busy) return
        busy = true
        view.evaluateJavascript("(function(){return document.documentElement.outerHTML;})()") { raw ->
            try {
                val html = JSONTokener(raw).nextValue() as? String ?: throw IOException("The page could not be read")
                handler(html, view.url ?: currentUrl, view.settings.userAgentString)
            } catch (e: Exception) {
                toast(e.message ?: e.javaClass.simpleName)
            } finally {
                busy = false
            }
        }
    }

    fun downloadAndImport(url: String, userAgent: String?, disposition: String?, mimeType: String?) {
        if (!url.startsWith("http")) {
            toast(context.getString(R.string.web_browser_unsupported_download))
            return
        }
        if (busy) return
        busy = true
        scope.launch {
            try {
                val fileName = URLUtil.guessFileName(url, disposition, mimeType)
                val cookies = CookieManager.getInstance().getCookie(url)
                val file = WebImporters.downloadFile(context.applicationContext, url, fileName, cookies, userAgent)
                onImported(file)
                toast(context.getString(R.string.web_browser_downloaded, file.name))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(e.message ?: e.javaClass.simpleName)
            } finally {
                busy = false
            }
        }
    }

    Dialog(
        onDismissRequest = { if (canGoBack) webView?.goBack() else onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.web_import_close))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            pageTitle.ifBlank { currentUrl },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            currentUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (onCapture != null && captureLabel != null) {
                        TextButton(onClick = { capturePage() }, enabled = !busy) { Text(captureLabel) }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.web_browser_clip)) },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                enabled = !busy,
                                onClick = {
                                    menuOpen = false
                                    clipPage()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.web_browser_reload)) },
                                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    webView?.reload()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.web_browser_open_external)) },
                                leadingIcon = { Icon(Icons.Default.OpenInNew, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webView?.url ?: currentUrl)))
                                    } catch (e: Exception) {
                                        toast(e.message ?: e.javaClass.simpleName)
                                    }
                                },
                            )
                        }
                    }
                }
                if (busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else if (progress in 1..99) {
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                }
                AndroidView(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (url != null) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (url != null) currentUrl = url
                                    pageTitle = view?.title.orEmpty()
                                    canGoBack = view?.canGoBack() == true
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) pageTitle = title
                                }
                            }
                            setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                                downloadAndImport(url, userAgent, contentDisposition, mimeType)
                            }
                            if (captureLabel == null) {
                                setOnScrollChangeListener { v, _, scrollY, _, _ ->
                                    com.aryan.reader.stats.ReadingSessionTracker.onWebScroll(
                                        (v as? WebView)?.url.orEmpty(), scrollY, v.height,
                                    )
                                }
                            }
                            loadUrl(startUrl)
                            webView = this
                        }
                    },
                    onRelease = { view ->
                        view.stopLoading()
                        view.destroy()
                    },
                )
            }
        }
    }
}
