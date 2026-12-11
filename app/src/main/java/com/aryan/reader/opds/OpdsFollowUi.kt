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
package com.aryan.reader.opds

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import com.aryan.reader.R
import com.aryan.reader.shared.opds.OpdsFollow
import com.aryan.reader.shared.opds.OpdsFollowUpdate
import com.aryan.reader.shared.opds.OpdsFollows
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Credentials

/** "Open this series in its catalog", sent from the start page to the catalog screen. */
data class OpdsFollowOpenRequest(val catalogId: String, val feedUrl: String)

object OpdsFollowOpenRequests {
    private val mutableRequest = MutableStateFlow<OpdsFollowOpenRequest?>(null)
    val request: StateFlow<OpdsFollowOpenRequest?> = mutableRequest.asStateFlow()

    fun open(follow: OpdsFollow) {
        mutableRequest.value = OpdsFollowOpenRequest(follow.catalogId, follow.feedUrl)
    }

    fun consume() {
        mutableRequest.value = null
    }
}

/** What the catalog screen needs to offer following. */
class OpdsFollowing(
    /** null = this feed cannot be followed (no books in it). */
    val isFeedFollowed: Boolean?,
    val onToggleFeedFollow: () -> Unit,
    val summary: String?,
    val content: @Composable (onBack: () -> Unit) -> Unit,
)

@Composable
fun rememberOpdsFollowing(
    uiState: OpdsScreenState,
    onOpenFollow: (OpdsFollow) -> Unit,
): OpdsFollowing {
    val context = LocalContext.current
    val store = remember { OpdsFollowStore.get(context) }
    val follows by store.follows.collectAsStateWithLifecycle()
    val catalog = uiState.currentCatalog
    val feedUrl = uiState.currentFeedUrl
    val followable = catalog != null && feedUrl != null && OpdsFollows.canFollow(uiState.currentFeed)
    val isFollowed = followable && follows.any { it.id == OpdsFollows.idFor(catalog!!.id, feedUrl!!) }
    val summary = if (follows.isEmpty()) null else {
        val fresh = follows.sumOf { it.newCount }
        if (fresh == 0) context.getString(R.string.opds_followed_summary_none, follows.size)
        else context.getString(R.string.opds_followed_summary, follows.size, fresh)
    }
    return OpdsFollowing(
        isFeedFollowed = if (followable) isFollowed else null,
        onToggleFeedFollow = toggle@{
            val currentCatalog = catalog ?: return@toggle
            val url = feedUrl ?: return@toggle
            val id = OpdsFollows.idFor(currentCatalog.id, url)
            if (store.isFollowing(currentCatalog.id, url)) {
                store.remove(id)
            } else {
                store.add(
                    OpdsFollows.pending(
                        catalogId = currentCatalog.id,
                        title = uiState.currentFeed?.title.orEmpty().ifBlank { currentCatalog.title },
                        feedUrl = url,
                        coverUrl = uiState.currentFeed?.entries?.firstNotNullOfOrNull { it.coverUrl },
                    ),
                )
                // Schedules the periodic check and runs one now, which records what the series already has.
                OpdsFollowWorker.schedule(context)
                OpdsFollowWorker.checkNow(context)
            }
        },
        summary = summary,
        content = { onBack -> OpdsFollowedPage(store, onBack, onOpenFollow) },
    )
}

/** Cover loader for followed series: adds the login of the catalog a cover URL belongs to. */
@Composable
private fun rememberFollowCoverLoader(): ImageLoader {
    val context = LocalContext.current.applicationContext
    val loader = remember(context) {
        val catalogs = OpdsRepository(context).loadCatalogs()
        ImageLoader.Builder(context)
            .okHttpClient {
                OpdsRepository.sharedHttpClient.newBuilder()
                    .addInterceptor { chain ->
                        val request = chain.request()
                        val catalog = catalogs.firstOrNull {
                            !it.username.isNullOrBlank() && runCatching {
                                android.net.Uri.parse(it.url).host == request.url.host
                            }.getOrDefault(false)
                        }
                        chain.proceed(
                            if (catalog == null) request
                            else request.newBuilder()
                                .header("Authorization", Credentials.basic(catalog.username.orEmpty(), catalog.password.orEmpty()))
                                .build(),
                        )
                    }
                    .build()
            }
            .components { add(SvgDecoder.Factory()) }
            .build()
    }
    DisposableEffect(loader) { onDispose { loader.shutdown() } }
    return loader
}

@Composable
private fun OpdsFollowedPage(
    store: OpdsFollowStore,
    onBack: () -> Unit,
    onOpen: (OpdsFollow) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val follows by store.follows.collectAsStateWithLifecycle()
    val loader = rememberFollowCoverLoader()
    val checker = remember { OpdsFollowChecker(context) }
    var refreshing by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Text(
                stringResource(R.string.opds_followed_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            if (refreshing) {
                CircularProgressIndicator(Modifier.size(24.dp).padding(2.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(16.dp))
            } else {
                IconButton(onClick = {
                    refreshing = true
                    scope.launch {
                        try { checker.checkAll() } finally { refreshing = false }
                    }
                }) {
                    Icon(Icons.Default.Sync, contentDescription = stringResource(R.string.opds_followed_check_now))
                }
            }
        }
        if (follows.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.opds_followed_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(follows, key = { it.id }) { follow ->
                FollowCard(
                    follow = follow,
                    loader = loader,
                    onOpen = { onOpen(follow) },
                    onShowOnHome = { v -> store.change(follow.id) { it.copy(showOnHome = v) } },
                    onAutoDownload = { v ->
                        store.change(follow.id) { it.copy(autoDownload = v) }
                        // Chapters already waiting are fetched on the next check; do it now.
                        if (v) OpdsFollowWorker.checkNow(context)
                    },
                    onUnfollow = { store.remove(follow.id) },
                    onDismissAll = { store.change(follow.id, OpdsFollows::dismissAll) },
                    onDismiss = { entry -> store.change(follow.id) { OpdsFollows.dismiss(it, entry.entryId) } },
                    onDownload = { entry -> scope.launch { checker.downloadOne(follow.id, entry.entryId) } },
                )
            }
        }
    }
}

@Composable
private fun FollowCard(
    follow: OpdsFollow,
    loader: ImageLoader,
    onOpen: () -> Unit,
    onShowOnHome: (Boolean) -> Unit,
    onAutoDownload: (Boolean) -> Unit,
    onUnfollow: () -> Unit,
    onDismissAll: () -> Unit,
    onDismiss: (OpdsFollowUpdate) -> Unit,
    onDownload: (OpdsFollowUpdate) -> Unit,
) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
                Cover(follow.coverUrl, loader, Modifier.width(52.dp).height(76.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        follow.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val status = when {
                        follow.lastError != null -> stringResource(R.string.opds_followed_error)
                        follow.needsBaseline -> stringResource(R.string.opds_followed_setting_up)
                        follow.newCount == 0 -> stringResource(R.string.opds_followed_up_to_date)
                        else -> stringResource(R.string.opds_followed_new_count, follow.newCount)
                    }
                    Text(
                        status,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (follow.lastError != null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onUnfollow) {
                    Icon(
                        Icons.Default.Favorite,
                        contentDescription = stringResource(R.string.opds_unfollow),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            follow.updates.take(5).forEach { update ->
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        update.title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (update.downloaded) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = stringResource(R.string.opds_followed_downloaded),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp).size(20.dp),
                        )
                    } else if (update.isDownloadable) {
                        IconButton(onClick = { onDownload(update) }) {
                            Icon(Icons.Default.Download, contentDescription = stringResource(R.string.action_download))
                        }
                    }
                    IconButton(onClick = { onDismiss(update) }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.opds_followed_mark_seen))
                    }
                }
            }
            if (follow.updates.size > 5) {
                Text(
                    stringResource(R.string.opds_followed_more, follow.updates.size - 5),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (follow.updates.isNotEmpty()) {
                TextButton(onClick = onDismissAll) { Text(stringResource(R.string.opds_followed_mark_all_seen)) }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SwitchRow(stringResource(R.string.opds_followed_show_on_home), follow.showOnHome, onShowOnHome)
            SwitchRow(stringResource(R.string.opds_followed_auto_download), follow.autoDownload, onAutoDownload)
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Cover(url: String?, loader: ImageLoader, modifier: Modifier) {
    AsyncImage(
        model = url,
        contentDescription = null,
        imageLoader = loader,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp)),
    )
}

/**
 * "New chapters" row on the start page: chapters of followed series that appeared since the user
 * last looked. Renders nothing when there are none. A tap opens the series and marks that chapter seen.
 */
@Composable
fun OpdsHomeUpdatesStrip(onOpenSeries: (OpdsFollow) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { OpdsFollowStore.get(context) }
    val follows by store.follows.collectAsStateWithLifecycle()
    val updates = remember(follows) { OpdsFollows.homeUpdates(follows) }
    if (updates.isEmpty()) return
    val loader = rememberFollowCoverLoader()
    Column(modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.opds_home_new_chapters),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = {
                store.update { list -> list.map { if (it.showOnHome) OpdsFollows.dismissAll(it) else it } }
            }) { Text(stringResource(R.string.opds_followed_mark_all_seen)) }
        }
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(updates, key = { (follow, update) -> follow.id + "#" + update.entryId }) { (follow, update) ->
                Column(
                    Modifier.width(104.dp).clickable {
                        store.change(follow.id) { OpdsFollows.dismiss(it, update.entryId) }
                        onOpenSeries(follow)
                    },
                ) {
                    Cover(update.coverUrl ?: follow.coverUrl, loader, Modifier.fillMaxWidth().height(148.dp))
                    Text(
                        update.title,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        follow.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
