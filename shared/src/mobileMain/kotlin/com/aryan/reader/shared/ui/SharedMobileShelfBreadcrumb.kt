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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * File-manager style shelf breadcrumb: Home (root) > folder 1 > folder 2.
 * Tapping any ancestor jumps directly there; the current shelf is emphasized
 * and not clickable. The row scrolls horizontally and auto-scrolls to the
 * current (end) crumb so deep paths stay reachable.
 *
 * Android benchmark for shelf navigation; shared so iOS (Compose) matches.
 */
@Composable
fun SharedMobileShelfBreadcrumb(
    entries: List<SharedShelfBreadcrumbEntry>,
    onNavigate: (SharedShelfBreadcrumbEntry) -> Unit,
    homeContentDescription: String,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    val scrollState = rememberScrollState()
    // maxValue steht erst nach dem Layout fest und wächst, während ein neuer Eintrag aufklappt:
    // deshalb dem Wert folgen, statt ihn einmal zu lesen.
    LaunchedEffect(entries.map { it.id }) {
        snapshotFlow { scrollState.maxValue }
            .filter { it != Int.MAX_VALUE }
            .collectLatest {
                scrollState.animateScrollTo(it, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow))
            }
    }
    val scheme = MaterialTheme.colorScheme
    // Rounded pill that floats on the background; crumbs are soft chips that fade and grow in.
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerHigh.copy(alpha = 0.85f),
        modifier = modifier.fillMaxWidth().testTag("ShelfBreadcrumb"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            entries.forEachIndexed { index, entry ->
                key(entry.id ?: "home") {
                    val isLast = index == entries.lastIndex
                    val appear = remember { MutableTransitionState(false).apply { targetState = true } }
                    AnimatedVisibility(
                        visibleState = appear,
                        enter = fadeIn(tween(240)) + expandHorizontally(tween(260)),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (index > 0) {
                                Icon(
                                    Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            val container by animateColorAsState(
                                if (isLast) scheme.primaryContainer else scheme.surfaceContainerHigh.copy(alpha = 0f),
                                tween(260),
                                label = "crumbContainer",
                            )
                            val content by animateColorAsState(
                                if (isLast) scheme.onPrimaryContainer else scheme.primary,
                                tween(260),
                                label = "crumbContent",
                            )
                            val shape = if (entry.id == null) CircleShape else RoundedCornerShape(20.dp)
                            Box(
                                modifier = Modifier
                                    .clip(shape)
                                    .background(container, shape)
                                    .then(if (isLast) Modifier else Modifier.clickable { onNavigate(entry) })
                                    .padding(
                                        horizontal = if (entry.id == null) 8.dp else 14.dp,
                                        vertical = 8.dp,
                                    )
                                    .testTag(if (entry.id == null) "ShelfBreadcrumbHome" else "ShelfBreadcrumbItem_${entry.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (entry.id == null) {
                                    Icon(
                                        Icons.Default.Home,
                                        contentDescription = homeContentDescription,
                                        tint = content,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Text(
                                        text = entry.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Medium,
                                        color = content,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = if (isLast) 280.dp else 150.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
