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
package com.aryan.reader.shared.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A titled group of top-level shelves (e.g. smart lists, own shelves, device folders). */
class UnifiedShelfSection<S>(val title: String?, val shelves: List<S>)

@Composable
fun <S, B> SharedAndroidUnifiedShelves(
    visibleShelves: List<S>,
    selectedShelf: S?,
    selectedBooks: List<B>,
    noShelvesLabel: String,
    shelfKey: (S) -> String,
    shelfName: (S) -> String,
    shelfBookCountLabel: @Composable (S) -> String,
    bookKey: (B) -> String,
    onShelfSelected: (S) -> Unit,
    bookCard: @Composable (B) -> Unit,
    widthClass: SharedAndroidHomeWidthClass = SharedAndroidHomeWidthClass.COMPACT,
    modifier: Modifier = Modifier,
    /** Nested shelves inside the selected shelf (file-system navigation). */
    childShelves: List<S> = emptyList(),
    /** Lets the host render its own contextual actions for the shelf being viewed. */
    selectedShelfActions: @Composable (S) -> Unit = {},
    childKey: (S) -> String = shelfKey,
    childName: (S) -> String = shelfName,
    childBookCountLabel: @Composable (S) -> String = shelfBookCountLabel,
    onChildShelfSelected: (S) -> Unit = onShelfSelected,
    /** Optional section headers shown when a selected shelf mixes folders and books. */
    foldersSectionLabel: String? = null,
    filesSectionLabel: String? = null,
    emptyShelfLabel: String = noShelvesLabel,
    /** File-manager breadcrumb rendered above the selected shelf content. */
    breadcrumbContent: @Composable () -> Unit = {},
    /**
     * Optional folder preview (e.g. a 2x2 collage of the first book covers). When set, it
     * replaces the plain folder icon: rows get it as a leading thumbnail and nested folders
     * are drawn as cover-sized tiles in the grid, like books.
     */
    shelfPreview: (@Composable (S) -> Unit)? = null,
    /**
     * Optional grouping of the top level. When set (and not all empty) the root list is drawn as
     * titled sections instead of one flat list; [visibleShelves] is then only used as fallback.
     */
    topLevelSections: List<UnifiedShelfSection<S>>? = null,
) {
    val hasSections = topLevelSections != null && topLevelSections.any { it.shelves.isNotEmpty() }
    if (selectedShelf == null) {
        if (visibleShelves.isEmpty() && !hasSections) {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(noShelvesLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (hasSections) {
                    topLevelSections!!.forEach { section ->
                        if (section.shelves.isEmpty()) return@forEach
                        if (section.title != null) {
                            item(key = "section::${section.title}") { UnifiedShelfSectionLabel(section.title) }
                        }
                        items(section.shelves, key = shelfKey) { shelf ->
                            UnifiedShelfCard(
                                name = shelfName(shelf),
                                countLabel = shelfBookCountLabel(shelf),
                                onClick = { onShelfSelected(shelf) },
                                leading = shelfPreview?.let { preview -> { preview(shelf) } },
                            )
                        }
                    }
                } else {
                    items(visibleShelves, key = shelfKey) { shelf ->
                        UnifiedShelfCard(
                            name = shelfName(shelf),
                            countLabel = shelfBookCountLabel(shelf),
                            onClick = { onShelfSelected(shelf) },
                            leading = shelfPreview?.let { preview -> { preview(shelf) } },
                        )
                    }
                }
            }
        }
    } else {
        Column(modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { breadcrumbContent() }
                selectedShelfActions(selectedShelf)
            }
            if (childShelves.isEmpty() && selectedBooks.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(emptyShelfLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                ProvideCardAppearMemory {
                LazyVerticalGrid(
                    columns = widthClass.libraryGridCells(),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (childShelves.isNotEmpty()) {
                        if (foldersSectionLabel != null && selectedBooks.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                UnifiedShelfSectionLabel(foldersSectionLabel)
                            }
                        }
                        if (shelfPreview != null) {
                            items(childShelves, key = childKey) { child ->
                                UnifiedShelfTile(
                                    name = childName(child),
                                    countLabel = childBookCountLabel(child),
                                    onClick = { onChildShelfSelected(child) },
                                    preview = { shelfPreview(child) },
                                )
                            }
                        } else {
                            items(childShelves, key = childKey, span = { GridItemSpan(maxLineSpan) }) { child ->
                                UnifiedShelfCard(
                                    name = childName(child),
                                    countLabel = childBookCountLabel(child),
                                    onClick = { onChildShelfSelected(child) },
                                )
                            }
                        }
                    }
                    if (selectedBooks.isNotEmpty() && childShelves.isNotEmpty() && filesSectionLabel != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            UnifiedShelfSectionLabel(filesSectionLabel)
                        }
                    }
                    items(selectedBooks, key = bookKey, contentType = { "book" }) { bookCard(it) }
                }
                }
            }
        }
    }
}

@Composable
private fun UnifiedShelfCard(
    name: String,
    countLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                Box(Modifier.size(64.dp)) { leading() }
            } else {
                Icon(Icons.Default.Folder, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(countLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
        }
    }
}

@Composable
private fun UnifiedShelfSectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Cover-sized folder tile for the book grid: preview on top, name and count below. */
@Composable
private fun UnifiedShelfTile(
    name: String,
    countLabel: String,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().clickable { onClick() }) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f)) { preview() }
        Spacer(Modifier.size(8.dp))
        Text(
            name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            countLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
