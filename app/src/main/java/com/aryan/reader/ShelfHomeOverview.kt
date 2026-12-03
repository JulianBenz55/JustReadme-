package com.aryan.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.aryan.reader.data.RecentFileItem
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/*
 * Startseite der Regale: oben "Weiterlesen", darunter je Regaltyp eine seitlich scrollbare Zeile.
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
) {
    val byId = remember(shelves) { shelves.associateBy { it.id } }
    val authorsRoot = smartListRoots.firstOrNull { it.id == SMART_AUTHORS_ID }
    val seriesRoot = smartListRoots.firstOrNull { it.id == SMART_SERIES_ID }
    val authors = remember(authorsRoot, byId) { authorsRoot?.childShelfIds?.mapNotNull { byId[it] }.orEmpty() }
    val series = remember(seriesRoot, byId) { seriesRoot?.childShelfIds?.mapNotNull { byId[it] }.orEmpty() }
    val continueBook = remember(shelves) {
        shelves.asSequence()
            .flatMap { it.books.asSequence() }
            .filter { !it.isDeleted && it.volumeState() == VolumeState.READING }
            .maxByOrNull { it.timestamp }
    }
    val played = remember { mutableSetOf<Any>() }

    if (continueBook == null && authors.isEmpty() && series.isEmpty() && ownShelves.isEmpty() && deviceFolders.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.unified_library_no_shelves),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp),
    ) {
        var section = 0
        if (continueBook != null) {
            SectionHeader(stringResource(R.string.unified_library_continue_reading), null, Modifier.entrance(section, played, "h_continue"))
            ContinueCard(
                book = continueBook,
                onClick = { onBookClick(continueBook) },
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .entrance(section, played, "continue"),
            )
            section++
        }
        if (authors.isNotEmpty()) {
            SectionHeader(
                title = stringResource(R.string.sv_authors),
                onAll = authorsRoot?.let { { onShelfSelected(it) } },
                modifier = Modifier.entrance(section, played, "h_authors"),
            )
            ShelfRow(authors, played, "a") { shelf, modifier -> AuthorTile(shelf, { onShelfSelected(shelf) }, modifier) }
            section++
        }
        if (series.isNotEmpty()) {
            SectionHeader(
                title = stringResource(R.string.sv_series),
                onAll = seriesRoot?.let { { onShelfSelected(it) } },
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

// ----------------------------------------------------------------------------------------- building blocks

@Composable
private fun SectionHeader(title: String, onAll: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (onAll != null) {
            Text(
                text = stringResource(R.string.sv_all),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAll)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ShelfRow(
    items: List<Shelf>,
    played: MutableSet<Any>,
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
private fun ContinueCard(book: RecentFileItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val progress = remember { Animatable(0f) }
    LaunchedEffect(book.bookId, book.percentRead()) {
        progress.animateTo(book.percentRead() / 100f, tween(900, easing = FastOutSlowInEasing))
    }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressableTile(onClick = onClick, shape = shape, pressedScale = 0.98f)
            .background(scheme.surfaceContainerHigh, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemedBookCover(
            item = book,
            contentDescription = null,
            modifier = Modifier
                .width(64.dp)
                .aspectRatio(2f / 3f)
                .shadow(4.dp, RoundedCornerShape(6.dp))
                .clip(RoundedCornerShape(6.dp)),
        )
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(
                text = book.shownTitle(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = book.seriesName?.takeIf { it.isNotBlank() } ?: book.author?.takeIf { it.isNotBlank() }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                trackColor = scheme.surfaceContainerHighest,
            )
            Text(
                text = "${book.percentRead().toInt()} %",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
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

@Composable
internal fun AuthorTile(shelf: Shelf, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(96.dp)
            .pressableTile(onClick = onClick, shape = RoundedCornerShape(16.dp))
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(84.dp).clip(CircleShape)) { AuthorShelfPreview(shelf) }
        TileLabels(
            title = shelf.name,
            subtitle = pluralStringResource(R.plurals.book_count, shelf.bookCount, shelf.bookCount),
            center = true,
        )
    }
}

/** Überlappender Coverstapel; die Cover fächern sich beim Erscheinen mit einer Feder auf. */
@Composable
internal fun SeriesTile(shelf: Shelf, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val covers = remember(shelf.id, shelf.books) { shelf.books.take(3) }
    val spread = remember(shelf.id) { Animatable(0f) }
    LaunchedEffect(shelf.id) {
        delay(300)
        spread.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    val finished = shelf.books.count { it.volumeState() == VolumeState.FINISHED }
    Column(
        modifier = modifier
            .width(108.dp)
            .pressableTile(onClick = onClick, shape = RoundedCornerShape(16.dp))
            .padding(6.dp),
    ) {
        Box(Modifier.width(96.dp).height(100.dp)) {
            covers.asReversed().forEachIndexed { k, item ->
                ThemedBookCover(
                    item = item,
                    contentDescription = null,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (14.dp.toPx() * k * spread.value).roundToInt(),
                                y = ((covers.size - 1 - k) * 2.dp.toPx() * spread.value).roundToInt(),
                            )
                        }
                        .width(58.dp)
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
internal fun CollageTile(shelf: Shelf, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(100.dp)
            .pressableTile(onClick = onClick, shape = RoundedCornerShape(16.dp))
            .padding(6.dp),
    ) {
        Box(Modifier.size(88.dp)) { FolderCoverCollage(shelf) }
        TileLabels(title = shelf.name, subtitle = unifiedShelfCountLabel(shelf), center = false)
    }
}

/** Ordnerform mit Reiter; die ersten zwei Cover schauen aus dem Ordner. */
@Composable
internal fun FolderTile(shelf: Shelf, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val covers = remember(shelf.id, shelf.books) { shelf.books.take(2) }
    Column(
        modifier = modifier
            .width(108.dp)
            .pressableTile(onClick = onClick, shape = RoundedCornerShape(16.dp))
            .padding(6.dp),
    ) {
        Box(Modifier.width(96.dp).height(80.dp)) {
            Box(
                Modifier
                    .width(40.dp)
                    .height(14.dp)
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
                        .padding(start = (10 + (covers.size - 1 - k) * 20).dp, top = (18 + (covers.size - 1 - k) * 4).dp)
                        .width(34.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }
        TileLabels(title = shelf.name, subtitle = unifiedShelfCountLabel(shelf), center = false)
    }
}
