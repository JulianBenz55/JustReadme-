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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aryan.reader.data.RecentFileItem
import kotlinx.coroutines.delay

/*
 * Startseite der Regale: je Regaltyp eine seitlich scrollbare Zeile.
 *
 *   Autoren   runde Kachel (Foto oder 4-Cover-Vorschau)
 *   Reihen    überlappender Coverstapel, der sich beim Erscheinen auffächert
 *   Regale    4-Cover-Vorschau
 *   Ordner    Ordnerkachel mit Covern darin
 *
 * Alles kommt aus den bereits berechneten Regalen (virtuelle Autoren-/Reihenregale, eigene Regale,
 * Geräte-Ordner); es wird nichts zusätzlich gespeichert.
 */

@Composable
internal fun ShelfHomeOverview(
    shelves: List<Shelf>,
    smartListRoots: List<Shelf>,
    ownShelves: List<Shelf>,
    deviceFolders: List<Shelf>,
    onShelfSelected: (Shelf) -> Unit,
    onBookClick: (RecentFileItem) -> Unit,
    modifier: Modifier = Modifier,
    /** Opens the notebook (all highlights and notes). Null hides the entry. */
    onOpenNotebook: (() -> Unit)? = null,
    /** Highlights to books with highlights. */
    notebookCounts: Pair<Int, Int> = 0 to 0,
) {
    val byId = remember(shelves) { shelves.associateBy { it.id } }
    val authorsRoot = smartListRoots.firstOrNull { it.id == SMART_AUTHORS_ID }
    val seriesRoot = smartListRoots.firstOrNull { it.id == SMART_SERIES_ID }
    val authors = remember(authorsRoot, byId) { authorsRoot?.childShelfIds?.mapNotNull { byId[it] }.orEmpty() }
    val series = remember(seriesRoot, byId) { seriesRoot?.childShelfIds?.mapNotNull { byId[it] }.orEmpty() }
    val played = remember { EntranceTracker() }

    if (authors.isEmpty() && series.isEmpty() && ownShelves.isEmpty() && deviceFolders.isEmpty() && notebookCounts.first == 0) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val pop = remember { Animatable(0.6f) }
            LaunchedEffect(Unit) {
                pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
            }
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    Modifier
                        .size(96.dp)
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.LibraryBooks,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.unified_library_no_shelves),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    CompositionLocalProvider(LocalEntranceTracker provides played) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp),
    ) {
        var section = 0
        // One slim entry at the top of the shelves, not a section of its own.
        if (onOpenNotebook != null) {
            com.aryan.reader.notebook.NotebookShelfCard(
                highlights = notebookCounts.first,
                books = notebookCounts.second,
                onClick = onOpenNotebook,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            )
        }
        if (authors.isNotEmpty()) {
            SectionHeader(
                title = stringResource(R.string.sv_authors),
                onAll = authorsRoot?.let { { onShelfSelected(it) } },
                count = authors.size,
                modifier = Modifier.entrance(section, played, "h_authors"),
            )
            ShelfRow(authors, played, "a") { shelf, modifier -> AuthorTile(shelf, { onShelfSelected(shelf) }, modifier) }
            section++
        }
        if (series.isNotEmpty()) {
            SectionHeader(
                title = stringResource(R.string.sv_series),
                onAll = seriesRoot?.let { { onShelfSelected(it) } },
                count = series.size,
                modifier = Modifier.entrance(section, played, "h_series"),
            )
            ShelfRow(series, played, "s") { shelf, modifier -> SeriesTile(shelf, { onShelfSelected(shelf) }, modifier) }
            section++
        }
        if (ownShelves.isNotEmpty()) {
            SectionHeader(stringResource(R.string.shelf_section_own), null, Modifier.entrance(section, played, "h_own"))
            ShelfRow(ownShelves, played, "o") { shelf, modifier -> CollageTile(shelf, { onShelfSelected(shelf) }, modifier) }
            section++
        }
        if (deviceFolders.isNotEmpty()) {
            SectionHeader(stringResource(R.string.shelf_section_device_folders), null, Modifier.entrance(section, played, "h_folders"))
            ShelfRow(deviceFolders, played, "f") { shelf, modifier -> FolderTile(shelf, { onShelfSelected(shelf) }, modifier) }
        }
    }
    }
}

// ----------------------------------------------------------------------------------------- building blocks

@Composable
private fun SectionHeader(title: String, onAll: (() -> Unit)?, modifier: Modifier = Modifier, count: Int? = null) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSecondaryContainer,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .background(scheme.secondaryContainer, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        if (onAll != null) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .pressableTile(onClick = onAll, shape = CircleShape, pressedScale = 0.9f)
                    .background(scheme.primaryContainer)
                    .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.sv_all),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onPrimaryContainer,
                )
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun ShelfRow(
    items: List<Shelf>,
    played: EntranceTracker,
    keyPrefix: String,
    tile: @Composable (Shelf, Modifier) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items, key = { _, shelf -> shelf.id }) { position, shelf ->
            tile(shelf, Modifier.entrance(position, played, "$keyPrefix:${shelf.id}"))
        }
    }
}

@Composable
private fun TileLabels(title: String, subtitle: String, center: Boolean, modifier: Modifier = Modifier) {
    val align = if (center) TextAlign.Center else TextAlign.Start
    Column(modifier, horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = align,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = align,
        )
    }
}

// ------------------------------------------------------------------------------------------------ tiles

private val TileShape = RoundedCornerShape(20.dp)

/** Tonal card behind a shelf tile; apply after [pressableTile] so the ripple stays on the card. */
@Composable
private fun Modifier.tileCard(): Modifier = background(MaterialTheme.colorScheme.surfaceContainerLow, TileShape)

@Composable
internal fun AuthorTile(shelf: Shelf, onClick: () -> Unit, modifier: Modifier = Modifier, cellWidth: androidx.compose.ui.unit.Dp? = null) {
    val w = cellWidth ?: 108.dp
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .width(w)
            .pressableTile(onClick = onClick, shape = TileShape)
            .tileCard()
            .border(1.5.dp, scheme.primary.copy(alpha = 0.45f), TileShape)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Picture with its own ring: coloured line, small gap, then the photo or covers.
        Box(
            Modifier
                .size(w - 16.dp)
                .border(2.dp, scheme.primary, CircleShape)
                .padding(4.dp)
                .clip(CircleShape),
        ) { AuthorShelfPreview(shelf) }
        TileLabels(
            title = shelf.name,
            subtitle = pluralStringResource(R.plurals.book_count, shelf.bookCount, shelf.bookCount),
            center = true,
        )
    }
}

/** Überlappender Coverstapel; die Cover fächern sich beim Erscheinen mit einer Feder auf. */
@Composable
internal fun SeriesTile(shelf: Shelf, onClick: () -> Unit, modifier: Modifier = Modifier, cellWidth: androidx.compose.ui.unit.Dp? = null) {
    val f = (cellWidth ?: 108.dp) / 108.dp
    val covers = remember(shelf.id, shelf.books) { shelf.books.take(3) }
    // Der Stapel fächert sich nur beim ersten Erscheinen in dieser Ansicht auf. Beim Zurückscrollen steht er
    // sofort offen da; früher klappte er bei jedem Wiedereintritt erst zu und nach 300 ms wieder auf.
    val tracker = LocalEntranceTracker.current
    val fanKey = "fan:${shelf.id}"
    val fanPlan = remember(shelf.id) {
        when {
            tracker?.hasPlayed(fanKey) == true -> -1L
            // Erste Bildschirmfüllung: nach dem Einblenden der Kachel. Später hereinscrollend: fast sofort.
            tracker == null || tracker.inInitialWindow() -> 260L
            else -> 60L
        }
    }
    val spread = remember(shelf.id) { Animatable(if (fanPlan < 0L) 1f else 0f) }
    LaunchedEffect(shelf.id) {
        tracker?.markPlayed(fanKey)
        if (fanPlan >= 0L) {
            delay(fanPlan)
            spread.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
    }
    val finished = shelf.books.count { it.volumeState() == VolumeState.FINISHED }
    Column(
        modifier = modifier
            .width(108.dp * f)
            .pressableTile(onClick = onClick, shape = TileShape)
            .tileCard()
            .padding(6.dp),
    ) {
        Box(Modifier.width(96.dp * f).height(100.dp * f)) {
            covers.asReversed().forEachIndexed { k, item ->
                ThemedBookCover(
                    item = item,
                    contentDescription = null,
                    modifier = Modifier
                        // Verschiebung im Zeichnen statt im Layout: kein Neu-Platzieren pro Animations-Frame.
                        .graphicsLayer {
                            translationX = 14.dp.toPx() * f * k * spread.value
                            translationY = (covers.size - 1 - k) * 2.dp.toPx() * f * spread.value
                        }
                        .width(58.dp * f)
                        .aspectRatio(2f / 3f)
                        .shadow(3.dp, RoundedCornerShape(5.dp))
                        .clip(RoundedCornerShape(5.dp)),
                )
            }
        }
        TileLabels(
            title = shelf.name,
            subtitle = stringResource(R.string.sv_progress, finished, shelf.bookCount),
            center = false,
        )
    }
}

@Composable
internal fun CollageTile(shelf: Shelf, onClick: () -> Unit, modifier: Modifier = Modifier, cellWidth: androidx.compose.ui.unit.Dp? = null) {
    val w = cellWidth ?: 100.dp
    Column(
        modifier = modifier
            .width(w)
            .pressableTile(onClick = onClick, shape = TileShape)
            .tileCard()
            .padding(6.dp),
    ) {
        Box(Modifier.size(w - 12.dp)) { FolderCoverCollage(shelf) }
        TileLabels(title = shelf.name, subtitle = unifiedShelfCountLabel(shelf), center = false)
    }
}

/** Ordnerform mit Reiter; die ersten zwei Cover schauen aus dem Ordner. */
@Composable
internal fun FolderTile(shelf: Shelf, onClick: () -> Unit, modifier: Modifier = Modifier, cellWidth: androidx.compose.ui.unit.Dp? = null) {
    val f = (cellWidth ?: 108.dp) / 108.dp
    val scheme = MaterialTheme.colorScheme
    val covers = remember(shelf.id, shelf.books) { shelf.books.take(2) }
    Column(
        modifier = modifier
            .width(108.dp * f)
            .pressableTile(onClick = onClick, shape = TileShape)
            .tileCard()
            .padding(6.dp),
    ) {
        Box(Modifier.width(96.dp * f).height(80.dp * f)) {
            Box(
                Modifier
                    .width(40.dp * f)
                    .height(14.dp * f)
                    .background(scheme.surfaceContainerHighest, RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp)),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = 10.dp)
                    .background(scheme.surfaceContainerHigh, RoundedCornerShape(topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 12.dp)),
            )
            covers.asReversed().forEachIndexed { k, item ->
                ThemedBookCover(
                    item = item,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(start = ((10 + (covers.size - 1 - k) * 20) * f).dp, top = ((18 + (covers.size - 1 - k) * 4) * f).dp)
                        .width(34.dp * f)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }
        TileLabels(title = shelf.name, subtitle = unifiedShelfCountLabel(shelf), center = false)
    }
}
