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
package com.aryan.reader

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.aryan.reader.data.AppDatabase
import com.aryan.reader.data.INHERIT_EXISTING
import com.aryan.reader.data.INHERIT_EXISTING_AND_FUTURE
import com.aryan.reader.data.INHERIT_SERIES_ONLY
import com.aryan.reader.data.PlaylistVolume
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.data.SYSTEM_TAG_FINISHED
import com.aryan.reader.data.SYSTEM_TAG_READING
import com.aryan.reader.data.SeriesEntity
import com.aryan.reader.data.SeriesPlaylistRules
import com.aryan.reader.data.SeriesPlaylistStats
import com.aryan.reader.data.SeriesRepository
import com.aryan.reader.data.SeriesStatus
import com.aryan.reader.data.SeriesTagAssignmentEntity
import com.aryan.reader.data.TagEntity
import com.aryan.reader.data.TagRepository
import com.aryan.reader.data.seriesKeyOf
import kotlinx.coroutines.launch

/*
 * Series as playlists inside a tag's view.
 *
 * A tag view lists the books that have the tag (directly, or through their series). Volumes of one
 * series are grouped into one entry, a "playlist", that opens to its volumes. Nothing is stored for
 * this: the groups are derived from the books' series names, so they follow every change at once:
 *
 *   To Read    Monogatari  ->  volumes still unread; a volume leaves as soon as it is started.
 *   Finished   Monogatari 2/?  ->  the finished volumes, with the number of volumes the series has.
 */

internal const val TAG_SERIES_PREFIX = "tagseries::"

internal fun isTagSeriesShelfId(id: String): Boolean = id.startsWith(TAG_SERIES_PREFIX)

internal fun tagSeriesShelfId(tagId: String, seriesKey: String): String = "$TAG_SERIES_PREFIX$tagId::$seriesKey"

/** The count line of a playlist card, by shelf id (the shared shelf grid only knows the shelf). */
internal val LocalTagSeriesLabels = compositionLocalOf<Map<String, String>> { emptyMap() }

internal class TagSeriesView(
    /** The tag's own shelf: single books directly, one child shelf per series. */
    val root: Shelf,
    /** [root] plus every series shelf, for lookups by id. */
    val all: List<Shelf>,
    val stats: Map<String, SeriesPlaylistStats>,
    val names: Map<String, String>,
)

private fun List<RecentFileItem>.byVolume(): List<RecentFileItem> = sortedWith(
    compareBy<RecentFileItem>({ it.seriesIndex ?: Double.MAX_VALUE }, { (it.title ?: it.displayName).lowercase() }),
)

/**
 * Groups the books of [tag] by series. [libraryBooks] is the whole library: the progress of a series
 * ("2 of 7") always refers to all its volumes, not only to the ones that are in this tag.
 */
internal fun buildTagSeriesView(
    tag: TagEntity,
    tagBooks: List<RecentFileItem>,
    libraryBooks: List<RecentFileItem>,
    seriesInfo: Map<String, SeriesEntity>,
    assignments: List<SeriesTagAssignmentEntity>,
): TagSeriesView {
    val rootId = "tag_${tag.id}"
    val bySeries = libraryBooks
        .filter { !it.isDeleted && !it.seriesName.isNullOrBlank() }
        .groupBy { seriesKeyOf(it.seriesName.orEmpty()) }

    val grouped = LinkedHashMap<String, MutableList<RecentFileItem>>()
    val loose = ArrayList<RecentFileItem>()
    for (book in tagBooks) {
        val name = book.seriesName
        if (name.isNullOrBlank()) {
            loose += book
        } else {
            grouped.getOrPut(seriesKeyOf(name)) { ArrayList() } += book
        }
    }
    // A series assigned "series only" carries the tag as a whole: all its volumes belong to the entry.
    assignments
        .filter { it.tagId == tag.id && it.inheritMode == INHERIT_SERIES_ONLY && !it.isAutomatic }
        .forEach { assignment ->
            val volumes = bySeries[assignment.seriesKey] ?: return@forEach
            val list = grouped.getOrPut(assignment.seriesKey) { ArrayList() }
            volumes.forEach { volume -> if (list.none { it.bookId == volume.bookId }) list += volume }
        }

    val shelves = ArrayList<Shelf>()
    val stats = HashMap<String, SeriesPlaylistStats>()
    val names = HashMap<String, String>()
    for ((key, list) in grouped) {
        val id = tagSeriesShelfId(tag.id, key)
        val sorted = list.byVolume()
        val displayName = sorted
            .groupingBy { it.seriesName.orEmpty().trim() }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?: key
        val volumes = (bySeries[key] ?: sorted).map { book ->
            val finished = book.tags.any { it.id == SYSTEM_TAG_FINISHED }
            PlaylistVolume(book.bookId, finished, finished || (book.progressPercentage ?: 0f) > 0f, book.seriesIndex)
        }
        val info = seriesInfo[key]
        stats[id] = SeriesPlaylistRules.stats(
            libraryVolumes = volumes,
            inTagBookIds = sorted.map { it.bookId }.toSet(),
            knownVolumeCount = info?.knownVolumeCount,
            storyComplete = info?.isStoryComplete ?: false,
        )
        names[id] = displayName
        shelves += Shelf(
            id = id,
            name = displayName,
            type = ShelfType.SERIES,
            books = sorted,
            parentShelfId = rootId,
            depth = 1,
        )
    }
    shelves.sortBy { it.name.lowercase() }

    val allBooks = (loose + grouped.values.flatten()).distinctBy { it.bookId }
    val root = Shelf(
        id = rootId,
        name = tag.name,
        type = ShelfType.TAG,
        books = allBooks,
        directBooks = loose,
        childShelfIds = shelves.map { it.id },
    )
    return TagSeriesView(root, listOf(root) + shelves, stats, names)
}

/** "2/?" in the Finished view, "6 of 7 volumes" / "3 volumes" in every other tag. */
internal fun tagSeriesCountLabel(context: Context, stats: SeriesPlaylistStats, finishedView: Boolean): String {
    val (number, total) = SeriesPlaylistRules.headerNumbers(stats, finishedView)
    return when {
        finishedView -> context.getString(R.string.tag_series_progress, number, total)
        stats.total != null && stats.total > number -> context.getString(R.string.tag_series_x_of_y, number, total)
        else -> context.resources.getQuantityString(R.plurals.volume_count, number, number)
    }
}

@Composable
private fun seriesStatusText(status: SeriesStatus): String = stringResource(
    when (status) {
        SeriesStatus.NOT_STARTED -> R.string.series_status_not_started
        SeriesStatus.PARTIALLY_READ -> R.string.series_status_partial
        SeriesStatus.ALL_PUBLISHED_READ -> R.string.series_status_all_published
        SeriesStatus.COMPLETED -> R.string.series_status_completed
    },
)

// ------------------------------------------------------------------------------ repositories

internal class VellumRepos(val tags: TagRepository, val series: SeriesRepository)

@Composable
internal fun rememberVellumRepos(): VellumRepos {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val database = AppDatabase.getDatabase(context)
        VellumRepos(TagRepository(database), SeriesRepository(database))
    }
}

// ------------------------------------------------------------------------------ header

/** Top of an opened playlist: the series, how far it is read, and a button for its details. */
@Composable
internal fun TagSeriesHeader(
    name: String,
    stats: SeriesPlaylistStats?,
    onManage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                if (stats != null) {
                    val total = stats.total?.toString() ?: "?"
                    Text(
                        stringResource(R.string.series_progress_line, stats.finished, total) +
                            " · " + seriesStatusText(stats.status),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(onClick = onManage) { Text(stringResource(R.string.series_manage)) }
        }
        val total = stats?.total
        if (stats != null && total != null && total > 0) {
            LinearProgressIndicator(
                progress = { (stats.finished.toFloat() / total).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Three-dot menu of a series shelf (smart list "Series" and playlists alike). */
@Composable
internal fun SeriesShelfActionsMenu(onManage: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.content_desc_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.series_manage)) },
                onClick = {
                    expanded = false
                    onManage()
                },
            )
        }
    }
}

// ------------------------------------------------------------------------------ manage dialog

/**
 * Details of one series: how many volumes it has, whether the story is finished, and which tags the
 * whole series carries (and whether its volumes inherit them: now, and for volumes added later).
 */
@Composable
internal fun SeriesManageDialog(
    seriesName: String,
    tags: List<TagEntity>,
    onDismiss: () -> Unit,
) {
    val repos = rememberVellumRepos()
    val scope = rememberCoroutineScope()
    val key = remember(seriesName) { seriesKeyOf(seriesName) }
    val assignments by remember(repos) { repos.tags.observeSeriesAssignments() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val seriesList by remember(repos) { repos.series.observeSeries() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val info = seriesList.firstOrNull { it.seriesKey == key }

    var countText by remember(key, info?.knownVolumeCount) { mutableStateOf(info?.knownVolumeCount?.toString().orEmpty()) }
    var complete by remember(key, info?.isStoryComplete) { mutableStateOf(info?.isStoryComplete ?: false) }
    val mine = assignments.filter { it.seriesKey == key && !it.isAutomatic }.associateBy { it.tagId }
    // Reading and Finished are kept by the tracker; everything else can be set by hand.
    val selectable = tags.filter { it.isEnabled && it.id != SYSTEM_TAG_READING && it.id != SYSTEM_TAG_FINISHED }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(seriesName) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.series_details_section), style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = countText,
                    onValueChange = { text -> countText = text.filter { it.isDigit() }.take(4) },
                    label = { Text(stringResource(R.string.series_known_volumes)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.series_story_complete), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.series_story_complete_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = complete, onCheckedChange = { complete = it })
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                Text(stringResource(R.string.series_tags_section), style = MaterialTheme.typography.titleSmall)
                selectable.forEach { tag ->
                    val assignment = mine[tag.id]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    if (assignment != null) {
                                        repos.tags.removeFromSeries(seriesName, tag.id)
                                    } else {
                                        repos.tags.assignToSeries(seriesName, tag.id, tag.seriesInheritMode)
                                    }
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(checked = assignment != null, onCheckedChange = null)
                        Icon(
                            tag.displayIcon(),
                            contentDescription = null,
                            tint = tag.color?.let { Color(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(tag.name, style = MaterialTheme.typography.bodyLarge)
                    }
                    if (assignment != null) {
                        listOf(
                            INHERIT_SERIES_ONLY to R.string.series_mode_only,
                            INHERIT_EXISTING to R.string.series_mode_existing,
                            INHERIT_EXISTING_AND_FUTURE to R.string.series_mode_existing_future,
                        ).forEach { (mode, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch { repos.tags.assignToSeries(seriesName, tag.id, mode) }
                                    }
                                    .padding(start = 40.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RadioButton(selected = assignment.inheritMode == mode, onClick = null)
                                Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    scope.launch { repos.series.setSeriesInfo(seriesName, countText.trim().toIntOrNull(), complete) }
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ------------------------------------------------------------------------------ add a series to a tag

/** Lists the series of the library that this tag does not carry yet; tapping one adds the whole series. */
@Composable
internal fun AddSeriesToTagDialog(
    tag: TagEntity,
    libraryBooks: List<RecentFileItem>,
    onDismiss: () -> Unit,
) {
    val repos = rememberVellumRepos()
    val scope = rememberCoroutineScope()
    val assignments by remember(repos) { repos.tags.observeSeriesAssignments() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val taken = assignments.filter { it.tagId == tag.id && !it.isAutomatic }.map { it.seriesKey }.toSet()
    val candidates = remember(libraryBooks, taken) {
        libraryBooks
            .filter { !it.isDeleted && !it.seriesName.isNullOrBlank() }
            .groupBy { seriesKeyOf(it.seriesName.orEmpty()) }
            .filterKeys { it !in taken }
            .map { (_, list) -> list.first().seriesName.orEmpty().trim() to list.size }
            .sortedBy { it.first.lowercase() }
    }
    var query by remember { mutableStateOf("") }
    val shown = candidates.filter { query.isBlank() || it.first.contains(query.trim(), ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tag_series_add_title, tag.name)) },
        text = {
            Column {
                if (candidates.isEmpty()) {
                    Text(stringResource(R.string.tag_series_add_none))
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.action_search)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Column(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        shown.forEach { (name, count) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch { repos.tags.assignToSeries(name, tag.id, tag.seriesInheritMode) }
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text(
                                    androidx.compose.ui.res.pluralStringResource(R.plurals.volume_count, count, count),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
