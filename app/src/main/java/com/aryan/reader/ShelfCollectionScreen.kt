package com.aryan.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
) {
    val played = remember { mutableSetOf<Any>() }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(116.dp),
        modifier = modifier,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "shelf_header", span = { GridItemSpan(maxLineSpan) }) { header() }
        if (children.isNotEmpty() && books.isNotEmpty()) {
            item(key = "label_folders", span = { GridItemSpan(maxLineSpan) }) { SectionLabel(foldersLabel) }
        }
        items(children, key = { it.id }) { shelf ->
            val index = children.indexOf(shelf)
            Box(
                Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .entrance(index, played, shelf.id),
                contentAlignment = Alignment.TopCenter,
            ) {
                val open = { onShelfSelected(shelf) }
                when {
                    isAuthorShelfId(shelf.id) -> AuthorTile(shelf, open)
                    isVirtualSeriesShelfId(shelf.id) -> SeriesTile(shelf, open)
                    shelf.type == ShelfType.FOLDER -> FolderTile(shelf, open)
                    else -> CollageTile(shelf, open)
                }
            }
        }
        if (books.isNotEmpty()) {
            if (children.isNotEmpty()) {
                item(key = "label_files", span = { GridItemSpan(maxLineSpan) }) { SectionLabel(filesLabel) }
            }
            items(books, key = { it.bookId }) { book -> Box(Modifier.padding(4.dp)) { bookCard(book) } }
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
