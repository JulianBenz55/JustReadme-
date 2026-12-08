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

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aryan.reader.shared.EInkMode
import kotlinx.coroutines.delay

/** Persists the E-Ink settings and mirrors them into the Compose-observable [EInkMode]. */
object EInkStore {
    private const val PREFS = "eink_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_REFRESH_INTERVAL = "refresh_interval"

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        EInkMode.enabled = prefs.getBoolean(KEY_ENABLED, false)
        EInkMode.refreshInterval =
            prefs.getInt(KEY_REFRESH_INTERVAL, EInkMode.DEFAULT_REFRESH_INTERVAL)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        EInkMode.enabled = enabled
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun setRefreshInterval(context: Context, interval: Int) {
        EInkMode.refreshInterval = interval
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_REFRESH_INTERVAL, interval).apply()
    }
}

/**
 * High-contrast grayscale filter for page bitmaps (PDF tiles, covers).
 * Removes colour and stretches the mid-tones so that thin strokes stay black on the panel.
 */
internal val EInkPageColorFilter: ColorFilter by lazy {
    val contrast = 1.35f
    val offset = 255f * (1f - contrast) / 2f
    val gray = ColorMatrix().apply { setToSaturation(0f) }
    val stretch = ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, offset,
            0f, contrast, 0f, 0f, offset,
            0f, 0f, contrast, 0f, offset,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    gray.timesAssign(stretch)
    ColorFilter.colorMatrix(gray)
}

private const val FLASH_MS = 140L

/**
 * Full-screen black/white flash that clears ghost images on E-Ink panels.
 * Placed once above the whole app; plays whenever [EInkMode.requestRefresh] is called.
 */
@Composable
fun EInkRefreshOverlay() {
    val request = EInkMode.refreshRequest
    var phase by remember { mutableIntStateOf(PHASE_OFF) }
    LaunchedEffect(request) {
        if (request == 0 || !EInkMode.enabled) return@LaunchedEffect
        phase = PHASE_BLACK
        delay(FLASH_MS)
        phase = PHASE_WHITE
        delay(FLASH_MS)
        phase = PHASE_OFF
    }
    if (EInkMode.enabled && phase != PHASE_OFF) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (phase == PHASE_BLACK) Color.Black else Color.White)
                // Swallow touches while flashing so a tap cannot hit something underneath.
                .pointerInput(Unit) { detectTapGestures { } },
        )
    }
}

private const val PHASE_OFF = 0
private const val PHASE_BLACK = 1
private const val PHASE_WHITE = 2

/** Switch + options shown in the app theme sheet. */
@Composable
internal fun EInkModeControls() {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val enabled = EInkMode.enabled

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.eink_mode_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                Text(
                    stringResource(R.string.eink_mode_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { EInkStore.setEnabled(context, it) },
            )
        }

        if (enabled) {
            Text(
                stringResource(R.string.eink_refresh_title),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EInkMode.REFRESH_INTERVAL_CHOICES.forEach { interval ->
                    val selected = EInkMode.refreshInterval == interval
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (selected) scheme.primary else Color.Transparent, shape)
                            .border(2.dp, scheme.primary, shape)
                            .clickable { EInkStore.setRefreshInterval(context, interval) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (interval == 0) {
                                stringResource(R.string.eink_refresh_off)
                            } else {
                                stringResource(R.string.eink_refresh_every_pages, interval)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) scheme.onPrimary else scheme.primary,
                        )
                    }
                }
            }
            val buttonShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(2.dp, scheme.primary, buttonShape)
                    .clickable { EInkMode.requestRefresh() }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.eink_refresh_now),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                )
            }
        }
    }
}
