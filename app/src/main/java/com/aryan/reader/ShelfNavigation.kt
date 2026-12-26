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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.shared.SortOrder

/** Material-3-Kurven "emphasized decelerate / accelerate". */
private val EmphasizedIn = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private const val RootKey = "shelf-root"

/** Weg durch die Regale, um vorwärts und zurück zu unterscheiden. */
private class ShelfTrail(start: String) {
    private val path = mutableListOf(start)
    var back = false
        private set

    fun isCurrent(key: String) = path.last() == key

    fun visit(key: String) {
        if (path.last() == key) return
        val index = path.indexOf(key)
        back = index >= 0 || key == RootKey
        if (index >= 0) {
            while (path.lastIndex > index) path.removeAt(path.lastIndex)
        } else {
            if (key == RootKey) path.clear()
            path.add(key)
        }
    }
}

/**
 * Regalbereich mit feststehender Navigationsleiste und "Shared Axis X"-Übergang.
 * Jede Seite behält ihr eigenes Regal (kein Umspringen während der Animation) und ihre Scrollposition.
 */
@Composable
internal fun UnifiedShelvesSection(
    modifier: Modifier,
    shelves: List<Shelf>,
    selectedShelfId: String?,
    selectedBookIds: Set<String>,
    downloadingBookIds: Set<String>,
    usePdfFileNameAsDisplayName: Boolean,
    widthSizeClass: WindowWidthSizeClass,
    onShelfSelected: (Shelf) -> Unit,
    onBreadcrumbNavigate: (String?) -> Unit,
    onRenameShelf: (String) -> Unit,
    onDeleteShelf: (String) -> Unit,
    onAddBooks: (String) -> Unit,
    onBookClick: (RecentFileItem) -> Unit,
    onBookLongClick: (RecentFileItem) -> Unit,
    onBookTitleClick: (RecentFileItem) -> Unit = onBookClick,
    sortOrder: SortOrder = SortOrder.RECENT,
    onReorderShelf: (shelfId: String, orderedBookIds: List<String>) -> Unit = { _, _ -> },
    smartListRoots: List<Shelf> = emptyList(),
    onManageSeries: ((String) -> Unit)? = null,
    onOpenNotebook: (() -> Unit)? = null,
    notebookCounts: Pair<Int, Int> = 0 to 0,
) {
    val key = selectedShelfId ?: RootKey
    val trail = remember { ShelfTrail(key) }
    val touch = remember { arrayOf(TransformOrigin.Center) }
    val origins = remember { HashMap<String, TransformOrigin>() }
    if (!trail.isCurrent(key)) {
        trail.visit(key)
        if (!trail.back) origins[key] = touch[0]
    }
    val saved = rememberSaveableStateHolder()
    val actions = remember { mutableStateMapOf<String, @Composable () -> Unit>() }

    // Die Leiste bleibt beim Seitenwechsel bestehen: nur neue Einträge animieren herein.
    val entries = remember(shelves, selectedShelfId) {
        com.aryan.reader.shared.ui.genericShelfBreadcrumbPath(
            currentShelfId = selectedShelfId,
            lookup = { id -> shelves.find { it.id == id } },
            idOf = { it.id },
            nameOf = { it.name },
            parentIdOf = { it.parentShelfId },
        )
    }
    // Eine einzelne Reihe hat ihren eigenen Kopf und keine Leiste.
    val showBar = selectedShelfId != null && !isVirtualSeriesShelfId(selectedShelfId)

    Column(modifier) {
        AnimatedVisibility(
            visible = showBar,
            enter = expandVertically(tween(300, easing = EmphasizedIn)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(220)) + fadeOut(tween(120)),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    com.aryan.reader.shared.ui.SharedMobileShelfBreadcrumb(
                        entries = entries,
                        onNavigate = { onBreadcrumbNavigate(it.id) },
                        homeContentDescription = stringResource(R.string.tab_shelves),
                        modifier = Modifier.padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 4.dp),
                    )
                }
                actions[key]?.invoke()
            }
        }
        AnimatedContent(
            targetState = key,
            modifier = Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                // Merkt sich, wo getippt wurde: von dort öffnet sich die nächste Seite.
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes
                            .firstOrNull { it.changedToDownIgnoreConsumed() }
                            ?.let {
                                touch[0] = TransformOrigin(it.position.x / size.width, it.position.y / size.height)
                            }
                    }
                }
            },
            transitionSpec = {
                val back = trail.back
                val origin = origins[if (back) initialState else targetState] ?: TransformOrigin.Center
                val grow = spring<Float>(dampingRatio = 0.86f, stiffness = 320f)
                val enter = if (back) {
                    scaleIn(grow, initialScale = 1.08f) + fadeIn(tween(260))
                } else {
                    scaleIn(grow, initialScale = 0.55f, transformOrigin = origin) + fadeIn(tween(160))
                }
                val exit = if (back) {
                    scaleOut(tween(340, easing = EmphasizedIn), targetScale = 0.55f, transformOrigin = origin) +
                        fadeOut(tween(220, delayMillis = 80))
                } else {
                    scaleOut(tween(340, easing = EmphasizedIn), targetScale = 1.08f) + fadeOut(tween(200))
                }
                // Beim Zurückgehen schrumpft die alte Seite oben in ihre Kachel zurück.
                ContentTransform(enter, exit, targetContentZIndex = if (back) -1f else 1f, sizeTransform = SizeTransform(clip = false))
            },
            label = "shelfNavigation",
        ) { shown ->
            val corner by transition.animateDp(label = "corner") { if (it == EnterExitState.Visible) 0.dp else 36.dp }
            val moving = transition.currentState != transition.targetState
            val surface = MaterialTheme.colorScheme.background
            val returning = remember { trail.back }
            saved.SaveableStateProvider(shown) {
                CompositionLocalProvider(com.aryan.reader.shared.ui.LocalSkipCardEntrance provides returning) {
                    UnifiedShelfPage(
                        onActions = { actions[shown] = it },
                        modifier = Modifier.fillMaxSize().then(
                            if (moving) Modifier.clip(RoundedCornerShape(corner)).background(surface) else Modifier,
                        ),
                        shelves = shelves,
                        selectedShelfId = shown.takeIf { it != RootKey },
                        selectedBookIds = selectedBookIds,
                        downloadingBookIds = downloadingBookIds,
                        usePdfFileNameAsDisplayName = usePdfFileNameAsDisplayName,
                        widthSizeClass = widthSizeClass,
                        onShelfSelected = onShelfSelected,
                        onBreadcrumbNavigate = onBreadcrumbNavigate,
                        onRenameShelf = onRenameShelf,
                        onDeleteShelf = onDeleteShelf,
                        onAddBooks = onAddBooks,
                        onBookClick = onBookClick,
                        onBookLongClick = onBookLongClick,
                        onBookTitleClick = onBookTitleClick,
                        sortOrder = sortOrder,
                        onReorderShelf = onReorderShelf,
                        smartListRoots = smartListRoots,
                        onManageSeries = onManageSeries,
                        onOpenNotebook = onOpenNotebook,
                        notebookCounts = notebookCounts,
                    )
                }
            }
        }
    }
}
