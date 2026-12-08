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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

data class SharedAndroidUnifiedHomeStrings(
    val noBooks: String,
    val filterBooks: String,
    val gridView: String,
    val listView: String,
    val filterLabels: Map<MobileUnifiedLibraryFilter, String>,
    /** Menu label for "N books per row". */
    val booksPerRow: (Int) -> String = { "$it" },
    val viewOptions: String = "",
)

@Composable
fun <T> SharedAndroidUnifiedLibraryHome(
    books: List<T>,
    continueReading: T?,
    filter: MobileUnifiedLibraryFilter,
    sortLabel: String,
    advancedFilterCount: Int,
    useListView: Boolean,
    strings: SharedAndroidUnifiedHomeStrings,
    itemKey: (T) -> String,
    onFilterChange: (MobileUnifiedLibraryFilter) -> Unit,
    onControls: () -> Unit,
    onAdvancedFilters: () -> Unit,
    onListViewChange: (Boolean) -> Unit,
    columns: Int = LibraryColumnsDefault,
    onColumnsChange: ((Int) -> Unit)? = null,
    continueCard: @Composable (T, Modifier) -> Unit,
    bookCard: @Composable (T) -> Unit,
    bookListItem: @Composable (T) -> Unit,
    widthClass: SharedAndroidHomeWidthClass = SharedAndroidHomeWidthClass.COMPACT,
    modifier: Modifier = Modifier,
) {
    val gridCells = widthClass.libraryGridCells()
    val fullWidth: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

    // One grid for everything: the open-tabs row, the "continue reading" card and the filter chips
    // are its first items, so they scroll away with the books instead of staying pinned on top.
    // The books use the same grid metrics as the shelves, with no container behind them.
    ProvideCardAppearMemory {
    LazyVerticalGrid(
        columns = gridCells,
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        continueReading?.let { current ->
            item(key = "home_continue_reading", span = fullWidth) {
                continueCard(current, Modifier)
            }
        }

        item(key = "home_filters", span = fullWidth) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                items(MobileUnifiedLibraryFilter.entries) { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { onFilterChange(option) },
                        label = {
                            Text(strings.filterLabels.getValue(option))
                        },
                    )
                }

                item {
                    AssistChip(
                        onClick = onControls,
                        label = { Text(sortLabel) },
                    )
                }

                item {
                    BadgedBox(
                        badge = {
                            if (advancedFilterCount > 0) {
                                Badge {
                                    Text(advancedFilterCount.toString())
                                }
                            }
                        },
                    ) {
                        IconButton(onClick = onAdvancedFilters) {
                            Icon(
                                Icons.Default.FilterList,
                                contentDescription = strings.filterBooks,
                            )
                        }
                    }
                }

                item {
                    var viewMenuOpen by remember {
                        mutableStateOf(false)
                    }

                    Box {
                        IconButton(onClick = { viewMenuOpen = true }) {
                            LibraryGridViewIcon(
                                contentDescription = strings.viewOptions.ifEmpty {
                                    strings.gridView
                                },
                            )
                        }

                        DropdownMenu(
                            expanded = viewMenuOpen,
                            onDismissRequest = {
                                viewMenuOpen = false
                            },
                        ) {
                            for (count in LibraryColumnsMin..LibraryColumnsMax) {
                                DropdownMenuItem(
                                    text = {
                                        Text(strings.booksPerRow(count))
                                    },
                                    leadingIcon = {
                                        if (count == columns) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                            )
                                        }
                                    },
                                    onClick = {
                                        viewMenuOpen = false
                                        onColumnsChange?.invoke(count)
                                        onListViewChange(false)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (books.isEmpty()) {
            item(key = "home_empty", span = fullWidth) {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        strings.noBooks,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            // The old list view is replaced by the "1 per row" card of the grid.
            items(books, key = itemKey, contentType = { BookGridContentType }) {
                bookCard(it)
            }
        }
    }
    }
}

/** One content type for every book cell, so the grid recycles book cards with book cards. */
private const val BookGridContentType = "book"

@Composable
fun <T> SharedAndroidUnifiedLibrarySearch(
    books: List<T>,
    query: String,
    searchPlaceholder: String,
    clearDescription: String,
    closeDescription: String,
    resultLabel: String,
    noResultsLabel: String,
    showSearchField: Boolean = true,
    itemKey: (T) -> String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    bookCard: @Composable (T) -> Unit,
    widthClass: SharedAndroidHomeWidthClass = SharedAndroidHomeWidthClass.COMPACT,
    modifier: Modifier = Modifier,
) {
    val focusRequester = androidx.compose.runtime.remember {
        FocusRequester()
    }

    if (showSearchField) {
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        if (showSearchField) {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag("UnifiedLibrarySearch"),
                    placeholder = {
                        Text(searchPlaceholder)
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    Icons.Default.Close,
                                    clearDescription,
                                )
                            }
                        }
                    },
                    singleLine = true,
                )

                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Default.Close,
                        closeDescription,
                    )
                }
            }
        }

        Text(
            resultLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
        )

        if (books.isEmpty() && query.isNotBlank()) {
            Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    noResultsLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            ProvideCardAppearMemory {
            LazyVerticalGrid(
                columns = widthClass.libraryGridCells(),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(books, key = itemKey, contentType = { BookGridContentType }) {
                    bookCard(it)
                }
            }
            }
        }
    }
}

/**
 * Small four-cell grid icon drawn with Compose Canvas.
 * This avoids depending on the optional material-icons-extended artifact
 * just for the GridView vector icon.
 */
@Composable
private fun LibraryGridViewIcon(contentDescription: String) {
    val iconColor = MaterialTheme.colorScheme.onSurface

    Canvas(
        modifier = Modifier
            .size(20.dp)
            .semantics {
                this.contentDescription = contentDescription
            },
    ) {
        val gap = size.width * 0.12f
        val cellSize = (size.width - gap) / 2f
        val corner = CornerRadius(
            size.width * 0.08f,
            size.width * 0.08f,
        )

        drawRoundRect(
            color = iconColor,
            topLeft = Offset.Zero,
            size = Size(cellSize, cellSize),
            cornerRadius = corner,
        )

        drawRoundRect(
            color = iconColor,
            topLeft = Offset(cellSize + gap, 0f),
            size = Size(cellSize, cellSize),
            cornerRadius = corner,
        )

        drawRoundRect(
            color = iconColor,
            topLeft = Offset(0f, cellSize + gap),
            size = Size(cellSize, cellSize),
            cornerRadius = corner,
        )

        drawRoundRect(
            color = iconColor,
            topLeft = Offset(
                cellSize + gap,
                cellSize + gap,
            ),
            size = Size(cellSize, cellSize),
            cornerRadius = corner,
        )
    }
}
