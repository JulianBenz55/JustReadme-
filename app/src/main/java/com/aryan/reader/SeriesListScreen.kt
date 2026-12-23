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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aryan.reader.data.RecentFileItem
import kotlinx.coroutines.delay
import kotlin.math.ceil

/*
 * Reihen-Übersicht (Regale -> Reihen -> Alle), angelehnt an Liseurs SeriesOverview:
 *
 *   Karte   großes Cover des aktuellen Bands (oder Band 1, wenn noch nicht begonnen), daneben Name, Autor,
 *           Bandanzahl, "Weiterlesen: Band 3", eine Leiste kleiner Bandcover und der Fortschrittsbalken.
 *   Balken  ein Balken je Band. Bei sehr vielen Bänden werden mehrere Bände zu einem Balken zusammengefasst
 *           (höchstens MAX_BARS), damit die Leiste nie überläuft.
 *
 * Was angezeigt wird, steuert [SeriesViewPrefs]; das Zahnrad oben öffnet [SeriesViewSettingsSheet].
 */

/** Bis zu dieser Bandzahl bekommt jeder Band seinen eigenen Balken; darüber gibt es einen durchgehenden Ladebalken. */
internal const val MAX_BARS = 25

@Composable
internal fun SeriesListScreen(
    series: List<Shelf>,
    onSeriesSelected: (Shelf) -> Unit,
    onBookClick: (RecentFileItem) -> Unit,
    modifier: Modifier = Modifier,
    /** Bücher ohne Reihe (z. B. in einem Stichwort oder bei einem Autor), unter den Reihen gezeigt. */
    footerBooks: List<RecentFileItem> = emptyList(),
    /** Kopfbereich (Breadcrumb, Autorenbild, Menü) des geöffneten Regals. */
    header: @Composable () -> Unit = {},
    /** Reihen-Status: Namen der Stichwörter, in denen Bände der Reihe vorkommen, je Reihen-ID. */
    statusByShelf: Map<String, List<String>> = emptyMap(),
) {
    val played = remember { EntranceTracker() }
    var showSettings by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var statusFilter by remember { mutableStateOf<String?>(null) }
    val statusOptions = remember(series, statusByShelf) {
        series.flatMap { statusByShelf[it.id].orEmpty() }.groupingBy { it }.eachCount().entries.toList()
    }
    // Ein Filter, der nach einer Änderung nicht mehr existiert, wird verworfen.
    val activeFilter = statusFilter?.takeIf { f -> statusOptions.any { it.key == f } }
    val shown = remember(series, activeFilter, statusByShelf) {
        if (activeFilter == null) series else series.filter { activeFilter in statusByShelf[it.id].orEmpty() }
    }

    // Gleiche Bücherzahl pro Zeile wie auf der Startseite der Bibliothek.
    val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val libraryColumns = com.aryan.reader.shared.ui.LocalLibraryColumns.current
        .coerceIn(com.aryan.reader.shared.ui.LibraryColumnsMin, com.aryan.reader.shared.ui.LibraryColumnsMax)
    val footerPerRow = when {
        widthDp < 600 -> libraryColumns
        widthDp < 840 -> libraryColumns + 2
        else -> libraryColumns + 3
    }
    val footerRows = remember(footerBooks, footerPerRow) { footerBooks.chunked(footerPerRow) }

    CompositionLocalProvider(LocalEntranceTracker provides played) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "shelf_header") { header() }
        if (SeriesViewPrefs.listShowStatus && statusOptions.isNotEmpty()) {
            item(key = "status_filter") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.animateItem()) {
                    items(statusOptions, key = { it.key }) { (name, count) ->
                        androidx.compose.material3.FilterChip(
                            selected = activeFilter == name,
                            onClick = { statusFilter = if (activeFilter == name) null else name },
                            label = { Text("$name  $count") },
                        )
                    }
                }
            }
        }
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    text = pluralStringResource(R.plurals.sv_series_count, shown.size, shown.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.sv_settings))
                }
            }
        }
        itemsIndexed(shown, key = { _, shelf -> shelf.id }) { position, shelf ->
            SeriesBanner(
                shelf = shelf,
                status = statusByShelf[shelf.id].orEmpty(),
                onClick = { onSeriesSelected(shelf) },
                onCoverClick = onBookClick,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .animateItem()
                    .entrance(position, played, shelf.id),
            )
        }
        if (footerBooks.isNotEmpty()) {
            item(key = "footer_title") {
                Text(
                    text = stringResource(R.string.section_single_books),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.animateItem().padding(start = 20.dp, top = 8.dp),
                )
            }
            // Eine Zeile je Item: nur die sichtbaren Cover werden aufgebaut und geladen. Früher lag die ganze
            // Büchergruppe in einem einzigen Item, so dass beim Erscheinen alle Cover auf einmal geladen wurden.
            items(footerRows, key = { row -> "footer_" + row.first().bookId }) { row ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).animateItem(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    row.forEach { book ->
                        val shape = RoundedCornerShape(12.dp)
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(2f / 3f)
                                .shadow(4.dp, shape)
                                .clip(shape)
                                .pressableTile(onClick = { onBookClick(book) }, shape = shape, pressedScale = 0.95f),
                        ) {
                            ThemedBookCover(item = book, contentDescription = null, modifier = Modifier.fillMaxSize())
                        }
                    }
                    repeat(footerPerRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    }
    if (showSettings) SeriesViewSettingsSheet(showList = true, showDetail = false, onDismiss = { showSettings = false })
}

@Composable
private fun SeriesBanner(
    shelf: Shelf,
    status: List<String>,
    onClick: () -> Unit,
    onCoverClick: (RecentFileItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val volumes = shelf.directBooks
    val next = remember(volumes) { nextUpOf(volumes) }
    val featured = next ?: volumes.firstOrNull()
    val finished = remember(volumes) { volumes.count { it.volumeState() == VolumeState.FINISHED } }
    val author = remember(volumes) { volumes.firstNotNullOfOrNull { it.author?.takeIf { a -> a.isNotBlank() } } }
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val accent = scheme.primary

    Surface(
        shape = shape,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box {
            Box(
                Modifier
                    .matchParentSize()
                    .background(Brush.linearGradient(listOf(scheme.primaryContainer.copy(alpha = 0.7f), scheme.tertiaryContainer.copy(alpha = 0.15f)))),
            )
            Row(
                modifier = Modifier
                    .pressableTile(onClick = onClick, shape = shape, pressedScale = 0.98f)
                    .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (featured != null) {
                    Box(
                        Modifier
                            .width(116.dp)
                            .aspectRatio(2f / 3f)
                            .shadow(6.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .pressableTile(onClick = { onCoverClick(featured) }, shape = RoundedCornerShape(12.dp)),
                    ) {
                        ThemedBookCover(item = featured, contentDescription = null, modifier = Modifier.fillMaxSize())
                    }
                }
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Box(
                            Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent),
                        )
                        Column(Modifier.padding(start = 10.dp)) {
                            Text(
                                text = shelf.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (SeriesViewPrefs.listShowAuthor && author != null) {
                                Text(
                                    text = author,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                    SeriesStars(shelf.name, volumes, Modifier.padding(top = 4.dp))
                    val tagLabel = LocalTagSeriesLabels.current[shelf.id]
                    Text(
                        androidx.compose.ui.res.pluralStringResource(R.plurals.book_count, volumes.size, volumes.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    if (tagLabel != null) {
                        Text(tagLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    }
                    AnimatedVisibility(
                        visible = SeriesViewPrefs.listShowNextUp,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        val label = when {
                            next != null -> {
                                val name = next.seriesIndex?.let { stringResource(R.string.sv_volume, formatVolumeNumber(it)) }
                                    ?: next.shownTitle()
                                stringResource(
                                    if (next.volumeState() == VolumeState.READING) R.string.sv_continue else R.string.sv_start,
                                    name,
                                )
                            }
                            volumes.isNotEmpty() -> stringResource(R.string.sv_all_read)
                            else -> ""
                        }
                        if (next != null) {
                            Text(
                                label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(scheme.secondaryContainer)
                                    .clickable { onCoverClick(next) }
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        } else if (label.isNotEmpty()) {
                            Text(label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                    }
                    AnimatedVisibility(
                        visible = SeriesViewPrefs.listShowStatus && status.isNotEmpty(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                            status.take(3).forEach { StatusPill(it) }
                            if (status.size > 3) StatusPill("+${status.size - 3}")
                        }
                    }
                    AnimatedVisibility(
                        visible = SeriesViewPrefs.listShowCoverStrip,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            items(volumes, key = { it.bookId }) { volume ->
                                MiniCover(volume, onClick = { onCoverClick(volume) })
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = SeriesViewPrefs.listShowBars,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        SeriesBars(volumes = volumes, nextId = next?.bookId, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/** Kleine Status-Pille (Name eines Stichworts). */
@Composable
internal fun StatusPill(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
private fun MiniCover(book: RecentFileItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .width(52.dp)
            .aspectRatio(2f / 3f)
            .shadow(3.dp, shape)
            .clip(shape)
            .pressableTile(onClick = onClick, shape = shape, pressedScale = 0.92f),
    ) {
        ThemedBookCover(
            item = book,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (book.volumeState() == VolumeState.FINISHED) 0.6f else 1f },
        )
        StarBadge(book.bookId, Modifier.align(Alignment.BottomStart))
        formatVolumeNumberOrNull(book.seriesIndex)?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(bottomEnd = 6.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

// ------------------------------------------------------------------------------------------ bars

internal data class BarBucket(val fraction: Float, val containsNext: Boolean)

/** Ein Balken je Band (bis [maxBars]); darüber ein einziger durchgehender Balken über die ganze Reihe. */
internal fun barBuckets(volumes: List<RecentFileItem>, nextId: String?, maxBars: Int = MAX_BARS): List<BarBucket> {
    if (volumes.isEmpty()) return emptyList()
    if (volumes.size > maxBars) {
        return listOf(
            BarBucket(
                fraction = volumes.sumOf { (it.percentRead() / 100f).toDouble() }.toFloat() / volumes.size,
                containsNext = false,
            ),
        )
    }
    return volumes.map { volume ->
        BarBucket(fraction = volume.percentRead() / 100f, containsNext = volume.bookId == nextId)
    }
}

@Composable
internal fun SeriesBars(volumes: List<RecentFileItem>, nextId: String?, modifier: Modifier = Modifier) {
    val buckets = remember(volumes, nextId) { barBuckets(volumes, nextId) }
    val scheme = MaterialTheme.colorScheme
    val gap = if (buckets.size > 16) 2.dp else 4.dp // bei einem Sammelbalken ohne Wirkung
    // Eine Reihe füllt sich nur beim ersten Erscheinen in dieser Ansicht; beim Zurückscrollen steht sie sofort da.
    val tracker = LocalEntranceTracker.current
    val barsKey = remember(volumes) { "bars:${volumes.firstOrNull()?.bookId}:${volumes.size}" }
    val animateFill = remember(barsKey) { tracker?.hasPlayed(barsKey) != true }
    Row(modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
        buckets.forEachIndexed { index, bucket ->
            val fill = remember { Animatable(if (animateFill) 0f else bucket.fraction) }
            LaunchedEffect(bucket.fraction) {
                if (animateFill) delay((index.coerceAtMost(12)) * 22L)
                fill.animateTo(bucket.fraction, tween(if (animateFill) 550 else 250, easing = FastOutSlowInEasing))
            }
            val height by androidx.compose.animation.core.animateDpAsState(
                if (bucket.containsNext) 8.dp else 5.dp, tween(300), label = "barHeight",
            )
            val fillColor = scheme.primary
            Box(
                Modifier
                    .weight(1f)
                    .height(height)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest)
                    // Der Füllstand wird nur gezeichnet: kein Neuaufbau pro Animations-Frame.
                    .drawBehind {
                        val width = size.width * fill.value
                        if (width > 0f) {
                            drawRoundRect(
                                color = fillColor,
                                size = androidx.compose.ui.geometry.Size(width, size.height),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f),
                            )
                        }
                    },
            )
        }
    }
    LaunchedEffect(barsKey) { tracker?.markPlayed(barsKey) }
}

// --------------------------------------------------------------------------------------- settings

internal fun formatVolumeNumber(index: Double): String =
    if (index % 1.0 == 0.0) index.toLong().toString() else index.toString()

internal fun formatVolumeNumberOrNull(index: Double?): String? = index?.let { formatVolumeNumber(it) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeriesViewSettingsSheet(showList: Boolean, showDetail: Boolean, onDismiss: () -> Unit, extra: @Composable () -> Unit = {}) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.sv_settings), style = MaterialTheme.typography.titleLarge)
            extra()
            if (showList) {
                SettingsHeading(stringResource(R.string.sv_settings_drawer))
                SettingSwitch(stringResource(R.string.sv_opt_in_drawer), SeriesViewPrefs.showInDrawer, SeriesViewPrefs::updateShowInDrawer)
                SettingsHeading(stringResource(R.string.sv_settings_list))
                SettingSwitch(stringResource(R.string.sv_opt_bars), SeriesViewPrefs.listShowBars, SeriesViewPrefs::updateListShowBars)
                SettingSwitch(stringResource(R.string.sv_opt_cover_strip), SeriesViewPrefs.listShowCoverStrip, SeriesViewPrefs::updateListShowCoverStrip)
                SettingSwitch(stringResource(R.string.sv_opt_next_up), SeriesViewPrefs.listShowNextUp, SeriesViewPrefs::updateListShowNextUp)
                SettingSwitch(stringResource(R.string.sv_opt_status), SeriesViewPrefs.listShowStatus, SeriesViewPrefs::updateListShowStatus)
                SettingSwitch(stringResource(R.string.sv_opt_author), SeriesViewPrefs.listShowAuthor, SeriesViewPrefs::updateListShowAuthor)
            }
            if (showList && showDetail) HorizontalDivider(Modifier.padding(top = 12.dp))
            if (showDetail) {
                SettingsHeading(stringResource(R.string.sv_settings_detail))
                SettingSwitch(stringResource(R.string.sv_opt_chips), SeriesViewPrefs.detailShowChips, SeriesViewPrefs::updateDetailShowChips)
                SettingSwitch(stringResource(R.string.sv_opt_missing), SeriesViewPrefs.detailShowMissing, SeriesViewPrefs::updateDetailShowMissing)
                Text(
                    stringResource(R.string.sv_opt_columns),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                )
                val labels = listOf(R.string.sv_columns_1, R.string.sv_columns_2, R.string.sv_columns_3)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    labels.forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = SeriesViewPrefs.detailColumns == i + 1,
                            onClick = { SeriesViewPrefs.updateDetailColumns(i + 1) },
                            shape = SegmentedButtonDefaults.itemShape(i, labels.size),
                        ) { Text(stringResource(label), maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
