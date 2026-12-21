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

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aryan.reader.data.RecentFileItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Reihen-Ansicht, angelehnt an Liseurs SeriesScreen und an JustReadme angepasst:
 *
 *   Hero      unscharfes Cover als Hintergrund, Fortschritt der ganzen Reihe, ein Knopf "Weiterlesen"
 *   Leiste    jeder Band als nummerierter Chip (gelesen / angefangen / ungelesen / fehlt), antippbar
 *   Liste     alle Bände in Reihenfolge, Lücken in der Nummerierung werden an der Stelle gezeigt
 *
 * Alles wird aus den vorhandenen RecentFileItem-Daten abgeleitet (seriesIndex, progressPercentage),
 * es gibt keine neue Datenbank-Abhängigkeit. Die Ansicht hat bewusst keine eigene TopBar: Titel und
 * Zurück-Pfeil kommen aus UnifiedLibraryTopBar.
 */

private const val FINISHED_PERCENT = 99.5f

internal enum class VolumeState { FINISHED, READING, UNREAD }

internal fun RecentFileItem.percentRead(): Float = (progressPercentage ?: 0f).coerceIn(0f, 100f)

internal fun RecentFileItem.volumeState(): VolumeState = when {
    percentRead() >= FINISHED_PERCENT -> VolumeState.FINISHED
    percentRead() > 0f -> VolumeState.READING
    else -> VolumeState.UNREAD
}

internal fun RecentFileItem.shownTitle(): String =
    customName?.takeIf { it.isNotBlank() } ?: title?.takeIf { it.isNotBlank() } ?: displayName

private fun formatVolume(index: Double?): String? = index?.let {
    if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
}

/** Was als Nächstes gelesen wird: der zuletzt angefangene Band, sonst der erste ungelesene nach dem letzten gelesenen. */
internal fun nextUpOf(volumes: List<RecentFileItem>): RecentFileItem? {
    volumes.filter { it.volumeState() == VolumeState.READING }.maxByOrNull { it.timestamp }?.let { return it }
    val lastFinished = volumes.indexOfLast { it.volumeState() == VolumeState.FINISHED }
    return volumes.drop(lastFinished + 1).firstOrNull { it.volumeState() == VolumeState.UNREAD }
        ?: volumes.firstOrNull { it.volumeState() == VolumeState.UNREAD }
}

private sealed interface SeriesRow {
    data class Volume(val book: RecentFileItem) : SeriesRow
    data class Missing(val number: Int) : SeriesRow
}

/** Fügt dort Platzhalter ein, wo die Nummerierung eine Lücke hat (Band 1, 2, 4 -> "Band 3 fehlt"). */
private fun buildRows(volumes: List<RecentFileItem>): List<SeriesRow> {
    val rows = ArrayList<SeriesRow>(volumes.size + 4)
    var previous: Double? = null
    for (volume in volumes) {
        val index = volume.seriesIndex
        if (previous != null && index != null) {
            val gap = index - previous
            if (gap > 1.0 && gap <= 25.0 && previous % 1.0 == 0.0 && index % 1.0 == 0.0) {
                for (n in (previous.toInt() + 1) until index.toInt()) rows += SeriesRow.Missing(n)
            }
        }
        rows += SeriesRow.Volume(volume)
        if (index != null) previous = index
    }
    return rows
}

// ------------------------------------------------------------------------------------ animation helpers

/**
 * Merkt sich je Ansicht, welche Kacheln schon eingeblendet wurden und wann die ersten erschienen sind.
 *
 * Nur die erste Bildschirmfüllung wird gestaffelt eingeblendet. Kacheln, die erst später beim Scrollen
 * erscheinen, dürfen nicht auf eine Staffelung warten, die für die ersten Kacheln gedacht war.
 * Das Zeitfenster beginnt mit der ersten Kachel (nicht mit dem Aufbau der Ansicht), damit die Staffelung
 * auch dann spielt, wenn die Daten erst etwas später eintreffen.
 */
internal class EntranceTracker {
    private val played = HashSet<Any>()
    private var firstTileAt = -1L

    fun hasPlayed(key: Any): Boolean = key in played

    fun markPlayed(key: Any) {
        played += key
    }

    /** True, solange die ersten Kacheln der Ansicht gerade erst erschienen sind (erste Bildschirmfüllung). */
    fun inInitialWindow(): Boolean {
        val now = SystemClock.uptimeMillis()
        if (firstTileAt < 0L) firstTileAt = now
        return now - firstTileAt < INITIAL_WINDOW_MILLIS
    }

    private companion object {
        const val INITIAL_WINDOW_MILLIS = 700L
    }
}

/** Die Ansicht, deren Kacheln gerade ihren Einblend-Zustand teilen (null = jede Kachel spielt für sich). */
internal val LocalEntranceTracker = compositionLocalOf<EntranceTracker?> { null }

private class EntrancePlan(val delayMillis: Long, val durationMillis: Int, val travelDp: Float)

private val NoEntrance = EntrancePlan(delayMillis = 0L, durationMillis = 0, travelDp = 0f)

/**
 * Einblenden von unten.
 *
 * - Erste Bildschirmfüllung: gestaffelt nach [index] (höchstens 8 Stufen), damit die Reihenfolge stimmt.
 * - Später hereinscrollende Kacheln: sofort, nur ein kurzes Einblenden ohne Verschiebung. So warten sie
 *   beim Scrollen nie auf eine Verzögerung und erscheinen nicht außer der Reihe.
 * - Jedes [key] spielt nur einmal, auch nach dem Zurückscrollen oder mitten in der Animation.
 */
@Composable
internal fun Modifier.entrance(index: Int, played: EntranceTracker, key: Any): Modifier {
    // Einmal je Kachel entschieden, nicht bei jeder Neuzusammensetzung.
    val plan = remember(key) {
        when {
            played.hasPlayed(key) -> NoEntrance
            played.inInitialWindow() -> EntrancePlan(
                delayMillis = index.coerceIn(0, 8) * 45L,
                durationMillis = 380,
                travelDp = 28f,
            )
            else -> EntrancePlan(delayMillis = 0L, durationMillis = 160, travelDp = 0f)
        }
    }
    if (plan === NoEntrance) {
        LaunchedEffect(key) { played.markPlayed(key) }
        return this
    }
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        played.markPlayed(key)
        if (plan.delayMillis > 0L) delay(plan.delayMillis)
        progress.animateTo(1f, tween(durationMillis = plan.durationMillis, easing = FastOutSlowInEasing))
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * plan.travelDp.dp.toPx()
    }
}

/** Federnde Verkleinerung beim Drücken, Ripple bleibt auf die Form beschnitten. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.pressableTile(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(12.dp),
    pressedScale: Float = 0.96f,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .combinedClickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            onClick = onClick,
            onLongClick = onLongClick,
        )
}

// ------------------------------------------------------------------------------------------- screen

@Composable
internal fun SeriesShelfScreen(
    shelf: Shelf,
    selectedBookIds: Set<String>,
    onBookClick: (RecentFileItem) -> Unit,
    onBookLongClick: (RecentFileItem) -> Unit,
    modifier: Modifier = Modifier,
    onManageSeries: (() -> Unit)? = null,
    /** Reihen-Status: Namen der Stichwörter, in denen Bände dieser Reihe vorkommen. */
    status: List<String> = emptyList(),
) {
    val volumes = shelf.directBooks
    val rows = remember(volumes) { buildRows(volumes) }
    val next = remember(volumes) { nextUpOf(volumes) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val played = remember(shelf.id) { EntranceTracker() }
    var highlighted by remember { mutableStateOf<Any?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    val showChips = SeriesViewPrefs.detailShowChips
    val columns = SeriesViewPrefs.detailColumns
    // Im Raster gibt es keine Platzhalter; in der Liste nur, wenn die Einstellung es zulässt.
    val shownRows = remember(rows, columns, SeriesViewPrefs.detailShowMissing) {
        if (columns == 1 && SeriesViewPrefs.detailShowMissing) rows else rows.filterIsInstance<SeriesRow.Volume>()
    }
    fun rowKey(row: SeriesRow): Any = when (row) {
        is SeriesRow.Volume -> row.book.bookId
        is SeriesRow.Missing -> "missing_${row.number}"
    }

    fun scrollToKey(key: Any) {
        val position = shownRows.indexOfFirst { rowKey(it) == key }
        if (position < 0) return
        scope.launch {
            val showStatus = SeriesViewPrefs.listShowStatus && status.isNotEmpty()
            val base = 1 + (if (showStatus) 1 else 0) + if (showChips) 1 else 0
            listState.animateScrollToItem(index = base + if (columns == 1) position else position / columns)
            highlighted = key
            delay(1100)
            if (highlighted == key) highlighted = null
        }
    }

    // Rasterzeilen einmal berechnen: im LazyColumn-Block würde jede Neuzusammensetzung (z. B. beim Hervorheben)
    // die ganze Liste neu aufteilen.
    val chunks = remember(shownRows, columns) {
        if (columns == 1) emptyList<List<SeriesRow.Volume>>() else shownRows.filterIsInstance<SeriesRow.Volume>().chunked(columns)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item(key = "hero") {
            SeriesHero(shelf = shelf, volumes = volumes, next = next, onOpen = onBookClick, onManage = onManageSeries, onSettings = { showSettings = true })
        }
        if (SeriesViewPrefs.listShowStatus && status.isNotEmpty()) item(key = "status") {
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 12.dp).animateItem(),
            ) {
                items(status, key = { it }) { StatusPill(it) }
            }
        }
        if (showChips) item(key = "rail") {
            SeriesRail(
                rows = rows,
                nextId = next?.bookId,
                onChipClick = { rowIndex -> scrollToKey(rowKey(rows[rowIndex])) },
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
        }
        if (columns == 1) {
            itemsIndexed(items = shownRows, key = { _, row -> rowKey(row) }) { position, row ->
                when (row) {
                    is SeriesRow.Volume -> VolumeRow(
                        book = row.book,
                        selected = row.book.bookId in selectedBookIds,
                        highlighted = highlighted == row.book.bookId,
                        isNext = row.book.bookId == next?.bookId,
                        onClick = { onBookClick(row.book) },
                        onLongClick = { onBookLongClick(row.book) },
                        modifier = Modifier.animateItem().entrance(position, played, row.book.bookId),
                    )

                    is SeriesRow.Missing -> MissingRow(
                        number = row.number,
                        highlighted = highlighted == "missing_${row.number}",
                        modifier = Modifier.animateItem().entrance(position, played, "missing_${row.number}"),
                    )
                }
            }
        } else {
            itemsIndexed(items = chunks, key = { _, chunk -> "grid_" + chunk.first().book.bookId }) { position, chunk ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .animateItem()
                        .entrance(position, played, "grid_" + chunk.first().book.bookId),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    chunk.forEach { row ->
                        VolumeTile(
                            book = row.book,
                            selected = row.book.bookId in selectedBookIds,
                            highlighted = highlighted == row.book.bookId,
                            isNext = row.book.bookId == next?.bookId,
                            onClick = { onBookClick(row.book) },
                            onLongClick = { onBookLongClick(row.book) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    if (showSettings) SeriesViewSettingsSheet(showList = false, showDetail = true, onDismiss = { showSettings = false }) {
        com.aryan.reader.ranobe.RanobeSyncSection(shelf.name, volumes)
    }
}

// --------------------------------------------------------------------------------------------- hero

@Composable
private fun SeriesHero(
    shelf: Shelf,
    volumes: List<RecentFileItem>,
    next: RecentFileItem?,
    onOpen: (RecentFileItem) -> Unit,
    onManage: (() -> Unit)?,
    onSettings: () -> Unit,
) {
    val cover = next ?: volumes.firstOrNull()
    val total = volumes.size
    val finished = volumes.count { it.volumeState() == VolumeState.FINISHED }
    val surface = MaterialTheme.colorScheme.surface
    val author = volumes.firstNotNullOfOrNull { it.author?.takeIf { a -> a.isNotBlank() } }

    Box(Modifier.fillMaxWidth()) {
        if (cover != null) {
            Crossfade(
                targetState = cover.bookId,
                modifier = Modifier.matchParentSize(),
                animationSpec = tween(500),
                label = "heroBackdrop",
            ) { id ->
                val item = volumes.firstOrNull { it.bookId == id } ?: cover
                ThemedBookCover(
                    item = item,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().blur(28.dp).alpha(0.5f),
                )
            }
        }
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(surface.copy(alpha = 0.75f), surface))),
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
            Row {
                if (cover != null) {
                    Crossfade(
                        targetState = cover.bookId,
                        modifier = Modifier
                            .width(104.dp)
                            .aspectRatio(2f / 3f)
                            .shadow(8.dp, RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp)),
                        animationSpec = tween(500),
                        label = "heroCover",
                    ) { id ->
                        val item = volumes.firstOrNull { it.bookId == id } ?: cover
                        ThemedBookCover(item = item, contentDescription = null, modifier = Modifier.fillMaxSize())
                    }
                }
                Column(Modifier.padding(start = 16.dp).weight(1f)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = shelf.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onSettings, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.sv_settings))
                        }
                        if (onManage != null) SeriesShelfActionsMenu(onManage = onManage)
                    }
                    if (author != null) {
                        Text(
                            text = author,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.sv_progress, finished, total),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    SeriesStars(shelf.name, volumes, Modifier.padding(top = 8.dp))
                    SeriesBars(volumes = volumes, nextId = next?.bookId, modifier = Modifier.padding(top = 8.dp))
                }
            }

            if (next != null) {
                val label = formatVolume(next.seriesIndex)?.let { stringResource(R.string.sv_volume, it) } ?: next.shownTitle()
                Button(
                    onClick = { onOpen(next) },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (next.volumeState() == VolumeState.READING) R.string.sv_continue else R.string.sv_start,
                            label,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else if (total > 0) {
                Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sv_all_read),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

// --------------------------------------------------------------------------------------------- rail

@Composable
private fun SeriesRail(
    rows: List<SeriesRow>,
    nextId: String?,
    onChipClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val railState = rememberLazyListState()
    val nextPosition = rows.indexOfFirst { it is SeriesRow.Volume && it.book.bookId == nextId }
    // Die Leiste fährt beim Öffnen zum aktuellen Band, damit man sofort sieht, wo man ist.
    LaunchedEffect(nextPosition) {
        if (nextPosition > 1) railState.animateScrollToItem((nextPosition - 2).coerceAtLeast(0))
    }
    LazyRow(
        state = railState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(rows) { position, row ->
            when (row) {
                is SeriesRow.Volume -> RailChip(
                    label = formatVolume(row.book.seriesIndex) ?: "\u00b7",
                    state = row.book.volumeState(),
                    isNext = row.book.bookId == nextId,
                    onClick = { onChipClick(position) },
                )

                is SeriesRow.Missing -> RailChip(
                    label = row.number.toString(),
                    state = null,
                    isNext = false,
                    onClick = { onChipClick(position) },
                )
            }
        }
    }
}

@Composable
private fun RailChip(label: String, state: VolumeState?, isNext: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        when (state) {
            VolumeState.FINISHED -> scheme.primary
            VolumeState.READING -> scheme.primaryContainer
            VolumeState.UNREAD -> scheme.surfaceContainerHigh
            null -> Color.Transparent
        },
        animationSpec = tween(400),
        label = "chipBg",
    )
    val foreground by animateColorAsState(
        when (state) {
            VolumeState.FINISHED -> scheme.onPrimary
            VolumeState.READING -> scheme.onPrimaryContainer
            else -> scheme.onSurfaceVariant
        },
        animationSpec = tween(400),
        label = "chipFg",
    )
    // Der aktuelle Band pulsiert leise, damit er in einer langen Reihe auffällt.
    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulseAlpha",
    )
    val borderColor = when {
        isNext -> scheme.primary.copy(alpha = pulseAlpha)
        state == null -> scheme.outlineVariant
        else -> Color.Transparent
    }
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .widthIn(min = 36.dp)
            .pressableTile(onClick = onClick, shape = shape, pressedScale = 0.9f)
            .background(background, shape)
            .border(if (isNext || state == null) 1.5.dp else 0.dp, borderColor, shape)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = foreground,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------------------------------------- rows

@Composable
private fun VolumeRow(
    book: RecentFileItem,
    selected: Boolean,
    highlighted: Boolean,
    isNext: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val state = book.volumeState()
    val background by animateColorAsState(
        when {
            selected -> scheme.secondaryContainer
            highlighted -> scheme.primaryContainer.copy(alpha = 0.55f)
            else -> Color.Transparent
        },
        animationSpec = tween(350),
        label = "rowBg",
    )
    val progress = remember { Animatable(0f) }
    LaunchedEffect(book.percentRead()) {
        progress.animateTo(book.percentRead() / 100f, tween(700, easing = FastOutSlowInEasing))
    }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .pressableTile(onClick = onClick, onLongClick = onLongClick, shape = shape, pressedScale = 0.98f)
            .background(background, shape)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemedBookCover(
            item = book,
            contentDescription = null,
            modifier = Modifier
                .width(52.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(6.dp)),
        )
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            formatVolume(book.seriesIndex)?.let {
                Text(
                    text = stringResource(R.string.sv_volume, it),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                )
            }
            Text(
                text = book.shownTitle(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            com.aryan.reader.StarBadge(book.bookId)
            when (state) {
                VolumeState.FINISHED -> Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Check, null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.sv_read),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }

                VolumeState.READING -> Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { progress.value },
                        modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape),
                        trackColor = scheme.surfaceContainerHighest,
                    )
                    Text(
                        text = "${book.percentRead().toInt()} %",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }

                VolumeState.UNREAD -> Unit
            }
        }
    }
}

@Composable
private fun MissingRow(number: Int, highlighted: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        if (highlighted) scheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent,
        animationSpec = tween(350),
        label = "missingBg",
    )
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .background(background, shape)
            .border(1.dp, scheme.outlineVariant, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.sv_missing, number.toString()),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
    }
}

// ------------------------------------------------------------------------------------------- tiles

/** Ein Band im Raster (2 oder 3 pro Zeile): Cover mit Bandnummer, Fortschrittsbalken und Titel. */
@Composable
private fun VolumeTile(
    book: RecentFileItem,
    selected: Boolean,
    highlighted: Boolean,
    isNext: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        when {
            selected -> scheme.secondaryContainer
            highlighted -> scheme.primaryContainer.copy(alpha = 0.55f)
            else -> Color.Transparent
        },
        animationSpec = tween(350),
        label = "tileBg",
    )
    val progress = remember { Animatable(0f) }
    LaunchedEffect(book.percentRead()) {
        progress.animateTo(book.percentRead() / 100f, tween(700, easing = FastOutSlowInEasing))
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .pressableTile(onClick = onClick, onLongClick = onLongClick, shape = shape, pressedScale = 0.97f)
            .background(background, shape)
            .padding(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .shadow(if (isNext) 8.dp else 3.dp, RoundedCornerShape(10.dp))
                .clip(RoundedCornerShape(10.dp)),
        ) {
            ThemedBookCover(item = book, contentDescription = null, modifier = Modifier.fillMaxSize())
            formatVolume(book.seriesIndex)?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(bottomEnd = 8.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            com.aryan.reader.StarBadge(book.bookId, Modifier.align(Alignment.BottomStart).padding(3.dp))
            if (book.volumeState() == VolumeState.FINISHED) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = stringResource(R.string.sv_read),
                    tint = scheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .background(scheme.primary, CircleShape)
                        .padding(3.dp),
                )
            }
        }
        if (book.volumeState() == VolumeState.READING) {
            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(4.dp).clip(CircleShape),
                trackColor = scheme.surfaceContainerHighest,
            )
        }
        Text(
            text = book.shownTitle(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
