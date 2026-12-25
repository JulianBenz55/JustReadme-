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

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun SharedAndroidUnifiedTopBar(
    title: String?,
    showingShelf: Boolean,
    drawerDescription: String,
    backToShelvesDescription: String,
    onMenu: () -> Unit,
    onBackFromShelf: () -> Unit,
    onAccount: () -> Unit,
    accountAvatar: @Composable () -> Unit,
    searchQuery: String? = null,
    searchPlaceholder: String = "",
    clearSearchDescription: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    /** Actions between the title/search field and the account avatar, such as the tab switcher. */
    trailingActions: @Composable () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var searchFocused by remember { mutableStateOf(false) }
    val canSearch = searchQuery != null && !showingShelf
    // Die Suche ist "offen", solange sie den Fokus hat oder Text enthält.
    val searchOpen = canSearch && (searchFocused || !searchQuery.isNullOrEmpty())
    // Closing the keyboard (back key or gesture) leaves the field focused, so it would stay wide.
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var keyboardWasShown by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible, searchFocused) {
        if (!searchFocused) {
            keyboardWasShown = false
        } else if (imeVisible) {
            keyboardWasShown = true
        } else if (keyboardWasShown) {
            keyboardWasShown = false
            searchFocused = false
            focusManager.clearFocus(force = true)
        }
    }
    val fieldColor by animateColorAsState(
        if (searchOpen) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
        tween(350),
        label = "searchFieldColor",
    )
    Surface(shadowElevation = 1.dp, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchNeighbor(visible = !searchOpen, towardsStart = true) {
                if (showingShelf) {
                    IconButton(onClick = onBackFromShelf) { Icon(Icons.AutoMirrored.Filled.ArrowBack, backToShelvesDescription) }
                } else {
                    IconButton(onClick = onMenu) { Icon(Icons.Default.Menu, drawerDescription) }
                }
            }
            if (searchQuery != null && !showingShelf) {
                // A field that leaves the screen while focused does not reliably report the lost focus.
                // Without this reset the search stays "open" and the cross has nothing left to clear.
                DisposableEffect(Unit) { onDispose { searchFocused = false } }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { searchFocused = it.isFocused }
                        .testTag("UnifiedLibrarySearch"),
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = fieldColor,
                        unfocusedContainerColor = fieldColor,
                    ),
                    placeholder = { Text(searchPlaceholder, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        // Voll qualifiziert, sonst greift die RowScope-Variante der äußeren Zeile.
                        androidx.compose.animation.AnimatedVisibility(
                            visible = searchOpen,
                            enter = scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) + fadeIn(),
                            exit = scaleOut() + fadeOut(),
                        ) {
                            val turn by transition.animateFloat(
                                transitionSpec = { spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow) },
                                label = "closeTurn",
                            ) { if (it == EnterExitState.Visible) 0f else -180f }
                            IconButton(
                                onClick = {
                                    if (searchQuery.isNotEmpty()) onSearchQueryChange("")
                                    // Close even if no focus change is reported (stale focus flag).
                                    searchFocused = false
                                    focusManager.clearFocus(force = true)
                                    keyboard?.hide()
                                },
                                modifier = Modifier.graphicsLayer { rotationZ = turn },
                            ) {
                                Icon(Icons.Default.Close, clearSearchDescription)
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    singleLine = true,
                )
            } else if (title != null) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            SearchNeighbor(visible = !searchOpen, towardsStart = false) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    trailingActions()
                    IconButton(onClick = onAccount, modifier = Modifier.testTag("UnifiedLibraryProfile")) { accountAvatar() }
                }
            }
        }
    }
}

/** Ein Element neben der Suche: wird federnd weggedrückt (schrumpft, dreht sich) und kommt genauso zurück. */
@Composable
private fun RowScope.SearchNeighbor(visible: Boolean, towardsStart: Boolean, content: @Composable () -> Unit) {
    val edge = if (towardsStart) Alignment.End else Alignment.Start
    AnimatedVisibility(
        visible = visible,
        enter = expandHorizontally(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow), expandFrom = edge, clip = false) +
            scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), initialScale = 0.2f) + fadeIn(tween(250)),
        exit = shrinkHorizontally(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), shrinkTowards = edge, clip = false) +
            scaleOut(tween(220), targetScale = 0.2f) + fadeOut(tween(160)),
    ) {
        val turn by transition.animateFloat(
            transitionSpec = { spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow) },
            label = "neighborTurn",
        ) { if (it == EnterExitState.Visible) 0f else if (towardsStart) -90f else 90f }
        Box(Modifier.graphicsLayer { rotationZ = turn }) { content() }
    }
}
