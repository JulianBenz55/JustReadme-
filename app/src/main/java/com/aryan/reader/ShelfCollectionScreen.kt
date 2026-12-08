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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.aryan.reader.data.RecentFileItem

/*
 * Einheitliche Ansicht für Ordner, Autoren und alle anderen Regale mit Unterregalen:
 * dieselben Kacheln wie auf der Regale-Startseite (runde Autoren, Ordner mit Reiter, Cover-Stapel für Reihen,
 * Collagen für eigene Regale) statt der eckigen Standardkarten.
 */
@Composable
internal fun ShelfCollectionScreen(
    children: List<Shelf>,
    books: List<RecentFileItem>,
    header: @Composable () -> Unit,
    foldersLabel: String,
    filesLabel: String,
    onShelfSelected: (Shelf) -> Unit,
    bookCard: @Composable (RecentFileItem) -> Unit,
    modifier: Modifier = Modifier,
    widthClass: com.aryan.reader.shared.ui.SharedAndroidHomeWidthClass = com.aryan.reader.shared.ui.SharedAndroidHomeWidthClass.COMPACT,
) {
    val played = remember { EntranceTracker() }
    // Same number of items per row as the library start page ("books per row").
    val userColumns = com.aryan.reader.shared.ui.LocalLibraryColumns.current
        .coerceIn(com.aryan.reader.shared.ui.LibraryColumnsMin, com.aryan.reader.shared.ui.LibraryColumnsMax)
    val columns = when (widthClass) {
        com.aryan.reader.shared.ui.SharedAndroidHomeWidthClass.COMPACT -> userColumns
        com.aryan.reader.shared.ui.SharedAndroidHomeWidthClass.MEDIUM -> userColumns + 2
        com.aryan.reader.shared.ui.SharedAndroidHomeWidthClass.EXPANDED -> userColumns + 3
    }
    CompositionLocalProvider(LocalEntranceTracker provides played) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
    val spacing = 16.dp
    val sidePadding = 20.dp
    val cellWidth = (maxWidth - sidePadding * 2 - spacing * (columns - 1)) / columns
    com.aryan.reader.shared.ui.ProvideCardAppearMemory {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = sidePadding, end = sidePadding, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "shelf_header", span = { GridItemSpan(maxLineSpan) }) {
            // The header draws its own side padding, so it is widened over the grid's content padding.
            Box(
                Modifier.layout { measurable, constraints ->
                    val extra = sidePadding.roundToPx() * 2
                    val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra))
                    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
                },
            ) { header() }
        }
        if (children.isNotEmpty() && books.isNotEmpty()) {
            item(key = "label_folders", span = { GridItemSpan(maxLineSpan) }) { SectionLabel(foldersLabel) }
        }
        itemsIndexed(children, key = { _, shelf -> shelf.id }) { index, shelf ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .entrance(index, played, shelf.id),
                contentAlignment = Alignment.TopCenter,
            ) {
                val open = { onShelfSelected(shelf) }
                when {
                    isAuthorShelfId(shelf.id) -> AuthorTile(shelf, open, cellWidth = cellWidth)
                    isVirtualSeriesShelfId(shelf.id) -> SeriesTile(shelf, open, cellWidth = cellWidth)
                    shelf.type == ShelfType.FOLDER -> FolderTile(shelf, open, cellWidth = cellWidth)
                    else -> CollageTile(shelf, open, cellWidth = cellWidth)
                }
            }
        }
        if (books.isNotEmpty()) {
            if (children.isNotEmpty()) {
                item(key = "label_files", span = { GridItemSpan(maxLineSpan) }) { SectionLabel(filesLabel) }
            }
            items(books, key = { it.bookId }, contentType = { "book" }) { book -> bookCard(book) }
        }
    }
    }
    }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp),
    )
}
