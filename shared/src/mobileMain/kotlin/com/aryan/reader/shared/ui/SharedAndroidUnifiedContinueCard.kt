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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SharedAndroidUnifiedContinueCard(
    sectionLabel: String,
    title: String,
    author: String,
    progressPercent: Float,
    progressLabel: String,
    sourceLabel: String?,
    coverTone: Color,
    coverAccentTone: Color = coverTone,
    cardLayoutDirection: LayoutDirection,
    onClick: () -> Unit,
    cover: @Composable (Modifier) -> Unit,
    fileTypeBadge: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    val isRtl = cardLayoutDirection == LayoutDirection.Rtl
    val themeColor = MaterialTheme.colorScheme.primary
    val onTheme = MaterialTheme.colorScheme.onPrimary
    // Colours glide when the cover (or the chosen theme) changes.
    val animSpec = tween<Color>(durationMillis = 600)
    val leftColor by animateColorAsState(coverTone, animSpec, label = "continueCoverTone")
    val rightColor by animateColorAsState(themeColor, animSpec, label = "continueThemeTone")
    val textColor by animateColorAsState(onTheme, animSpec, label = "continueTextTone")
    // Entrance: the card fades/slides in and the progress bar fills up.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enter by animateFloatAsState(
        if (entered) 1f else 0f,
        tween(520, easing = FastOutSlowInEasing),
        label = "continueEnter",
    )
    val shownProgress by animateFloatAsState(
        if (entered) progressPercent.coerceIn(0f, 100f) / 100f else 0f,
        tween(900, delayMillis = 150, easing = FastOutSlowInEasing),
        label = "continueProgress",
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(120), label = "continuePress")
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(196.dp)
            .graphicsLayer {
                alpha = enter
                translationY = (1f - enter) * 16.dp.toPx()
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .testTag("UnifiedLibraryContinueReading")
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = {},
            ),
        color = rightColor,
        contentColor = textColor,
        shadowElevation = 6.dp,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides cardLayoutDirection) {
            // Two colours only: the cover tone owns the first third, the
            // theme colour the remaining two thirds, joined by a long soft
            // blend instead of a hard edge.
            val stops = arrayOf(
                0f to leftColor,
                0.30f to leftColor,
                0.36f to lerp(leftColor, rightColor, 0.25f),
                0.50f to lerp(leftColor, rightColor, 0.65f),
                0.64f to rightColor,
                1f to rightColor,
            )
            val backgroundBrush = if (isRtl) {
                Brush.horizontalGradient(
                    *stops.map { (1f - it.first) to it.second }.reversed().toTypedArray()
                )
            } else {
                Brush.horizontalGradient(*stops)
            }
            Box(
                Modifier
                    .background(backgroundBrush)
                    // Soft top light for depth.
                    .background(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.10f),
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.10f),
                        )
                    )
            ) {
                Row(
                    Modifier.fillMaxSize().padding(start = 16.dp, end = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .width(100.dp)
                            .fillMaxHeight()
                            .testTag("UnifiedLibraryContinueReadingCover")
                    ) { cover(Modifier.align(Alignment.CenterStart)) }
                    Column(
                        Modifier
                            .weight(1f)
                            .testTag("UnifiedLibraryContinueReadingContent"),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Text(
                            sectionLabel.uppercase(),
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.6.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = textColor.copy(alpha = 0.68f),
                            textAlign = TextAlign.Start,
                        )
                        Text(
                            title,
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                        )
                        Text(
                            author,
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = textColor.copy(alpha = 0.72f),
                            textAlign = TextAlign.Start,
                        )
                        Row(
                            Modifier.padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            fileTypeBadge()
                            sourceLabel?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor.copy(alpha = 0.66f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        if (progressLabel.isNotEmpty()) {
                            Text(
                                progressLabel,
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.labelMedium,
                                color = textColor.copy(alpha = 0.82f),
                                textAlign = TextAlign.Start,
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            LinearProgressIndicator(
                                progress = { shownProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .testTag("UnifiedLibraryContinueReadingProgress")
                                    .then(
                                        if (isRtl) {
                                            Modifier.graphicsLayer { scaleX = -1f }
                                        } else {
                                            Modifier
                                        }
                                    ),
                                color = textColor,
                                trackColor = textColor.copy(alpha = 0.25f),
                            )
                        }
                    }
                }
            }
        }
    }
}
