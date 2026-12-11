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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedAndroidUnifiedScaffold(
    section: MobileUnifiedLibrarySection,
    showingShelf: Boolean,
    importDescription: String,
    addAudiobookDescription: String,
    newShelfLabel: String,
    onImport: () -> Unit,
    onAddAudiobook: () -> Unit,
    onNewShelf: () -> Unit,
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    sectionContent: @Composable (MobileUnifiedLibrarySection, PaddingValues) -> Unit,
    showFloatingActionButton: Boolean = true,
    /** Pull-to-sync is only offered when a sync mechanism can do real work. */
    canPullToSync: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    /** Floats over the content, bottom centre; replaces the FAB while a selection is active. */
    selectionToolbar: (@Composable () -> Unit)? = null,
    /**
     * Replaces the plain "+" FAB of the start page (e.g. with an expanding FAB menu). When the
     * host's menu is open it reports that through [fabMenuExpanded] so the scaffold can dim the
     * content behind it; a tap on the scrim calls [onFabMenuDismiss].
     */
    homeFloatingActionButton: (@Composable () -> Unit)? = null,
    fabMenuExpanded: Boolean = false,
    onFabMenuDismiss: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        // The top bar draws its own status-bar padding, so only the top inset is zeroed.
        // The bottom inset must stay live: Material3 offsets the FAB by it solely when no
        // bottom bar is present, which is what keeps the FAB clear of the system navigation
        // bar while the optional audiobook mini-player is hidden.
        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Bottom),
        bottomBar = bottomBar,
        topBar = topBar,
        floatingActionButton = if (showFloatingActionButton && selectionToolbar == null) {
            {
                when (section) {
                    MobileUnifiedLibrarySection.HOME -> if (homeFloatingActionButton != null) {
                        homeFloatingActionButton()
                    } else {
                        FloatingActionButton(onClick = onImport, modifier = Modifier.testTag("UnifiedLibraryImport")) {
                            Icon(Icons.Default.Add, importDescription)
                        }
                    }
                    MobileUnifiedLibrarySection.AUDIOBOOKS -> FloatingActionButton(onClick = onAddAudiobook, modifier = Modifier.testTag("UnifiedLibraryAddAudiobook")) {
                        Icon(Icons.Default.Add, addAudiobookDescription)
                    }
                    MobileUnifiedLibrarySection.SHELVES -> if (!showingShelf) {
                        ExtendedFloatingActionButton(
                            onClick = onNewShelf,
                            modifier = Modifier.testTag("UnifiedLibraryNewShelf"),
                            icon = { Icon(Icons.Default.Add, null) },
                            text = { Text(newShelfLabel) },
                        )
                    }
                    MobileUnifiedLibrarySection.FOLDERS,
                    MobileUnifiedLibrarySection.TAGS,
                    MobileUnifiedLibrarySection.CATALOGS -> Unit
                }
            }
        } else {
            { }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = section,
            transitionSpec = {
                val direction = if (targetState.persistedValue > initialState.persistedValue) 1 else -1
                (fadeIn() + slideInHorizontally { direction * it / 5 }) togetherWith
                    (fadeOut() + slideOutHorizontally { -direction * it / 5 })
            },
            label = "UnifiedLibrarySharedAxis",
        ) { displayedSection ->
            if (canPullToSync) {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize().testTag("UnifiedLibraryPullToRefresh"),
                ) { sectionContent(displayedSection, padding) }
            } else {
                sectionContent(displayedSection, padding)
            }
        }
        if (fabMenuExpanded && section == MobileUnifiedLibrarySection.HOME) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = onFabMenuDismiss,
                    ),
            )
        }
        selectionToolbar?.let { toolbar ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(padding)
                    .padding(bottom = 16.dp),
            ) { toolbar() }
        }
        }
    }
}
