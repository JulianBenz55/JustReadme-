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
package com.aryan.reader.webimport

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import com.aryan.reader.R

/**
 * Every way a book gets into the library. One list feeds the FAB menu and the fallback sheet, so
 * the icon always belongs to the action it triggers.
 */
internal enum class AddBookOption(
    val icon: ImageVector,
    @param:StringRes val label: Int,
    @param:StringRes val hint: Int,
) {
    /** Online catalogs (OPDS): browse, follow series, download. */
    ONLINE_LIBRARY(Icons.Default.CloudDownload, R.string.add_online_library, R.string.add_online_library_hint),

    /** RSS / Atom feed turned into a book. */
    FEED(Icons.Default.RssFeed, R.string.add_from_feed, R.string.add_from_feed_hint),

    /** All chapters of a web novel collected into one EPUB. */
    NOVEL(Icons.Default.MenuBook, R.string.add_from_novel, R.string.add_from_novel_hint),

    /** Built-in browser: log in and clip pages as books. */
    BROWSER(Icons.Default.Language, R.string.add_from_browser, R.string.add_from_browser_hint),

    /** A whole folder that is kept in sync. */
    DIRECTORY(Icons.Default.Folder, R.string.add_from_directory, R.string.add_from_directory_hint),

    /** A single file from the device. Last = closest to the thumb. */
    LOCAL_FILE(Icons.Outlined.FileOpen, R.string.add_from_file, R.string.add_from_file_hint),
}

/**
 * The "+" button of the start page as a Material 3 expressive FAB menu
 * (`FloatingActionButtonMenu`, material3 1.5.0): the button morphs into a close button and the
 * actions fan out above it. The scrim behind it is drawn by the scaffold (see
 * `SharedAndroidUnifiedScaffold.fabMenuExpanded`), because this slot cannot cover the screen.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryAddFabMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onOption: (AddBookOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = expanded) { onExpandedChange(false) }
    val toggleLabel = stringResource(R.string.fab_menu_toggle)
    val expandedLabel = stringResource(R.string.fab_menu_expanded)
    val collapsedLabel = stringResource(R.string.fab_menu_collapsed)
    val closeLabel = stringResource(R.string.fab_menu_close)
    val options = AddBookOption.entries

    FloatingActionButtonMenu(
        modifier = modifier,
        expanded = expanded,
        button = {
            ToggleFloatingActionButton(
                modifier = Modifier
                    .testTag("UnifiedLibraryImport")
                    .semantics {
                        traversalIndex = -1f
                        stateDescription = if (expanded) expandedLabel else collapsedLabel
                        contentDescription = toggleLabel
                    },
                checked = expanded,
                onCheckedChange = onExpandedChange,
            ) {
                val imageVector by remember {
                    derivedStateOf { if (checkedProgress > 0.5f) Icons.Default.Close else Icons.Default.Add }
                }
                Icon(
                    painter = rememberVectorPainter(imageVector),
                    contentDescription = null,
                    modifier = Modifier.animateIcon({ checkedProgress }),
                )
            }
        },
    ) {
        options.forEachIndexed { index, option ->
            FloatingActionButtonMenuItem(
                modifier = Modifier
                    .testTag("AddBookOption_${option.name}")
                    .semantics {
                        isTraversalGroup = true
                        // Screen-reader users reach "close" from the last item, as in the M3 sample.
                        if (index == options.lastIndex) {
                            customActions = listOf(
                                CustomAccessibilityAction(label = closeLabel) {
                                    onExpandedChange(false)
                                    true
                                },
                            )
                        }
                    },
                onClick = {
                    onExpandedChange(false)
                    onOption(option)
                },
                icon = { Icon(painter = rememberVectorPainter(option.icon), contentDescription = null) },
                text = { Text(stringResource(option.label)) },
            )
        }
    }
}
