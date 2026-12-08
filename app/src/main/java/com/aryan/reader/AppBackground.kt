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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aryan.reader.shared.EInkMode

/** How the library screens paint their background. */
enum class AppBackgroundStyle(val id: String) {
    /** The theme colour as a soft gradient into the normal background (the original look). */
    GRADIENT("gradient"),

    /** A single appearance-aware base colour. Keep the persisted id for compatibility. */
    SOLID("black"),

    /** The theme colour at the top, fading into the active appearance base colour. */
    COLOR_TO_BLACK("color_to_black");

    companion object {
        fun fromId(id: String?): AppBackgroundStyle = entries.firstOrNull { it.id == id } ?: SOLID
    }
}

/** Remembers the chosen background style and exposes it as Compose state. */
object AppBackgroundStore {
    private const val PREFS = "app_background_prefs"
    private const val KEY_STYLE = "style"

    var style by mutableStateOf(AppBackgroundStyle.SOLID)
        private set

    fun load(context: Context) {
        style = AppBackgroundStyle.fromId(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_STYLE, null),
        )
    }

    fun set(context: Context, value: AppBackgroundStyle) {
        style = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_STYLE, value.id).apply()
    }
}

internal fun ColorScheme.isDarkScheme(): Boolean = background.luminance() < 0.5f

/** Resolve the neutral end colour from the selected Appearance mode. */
private fun appBackgroundBaseColor(mode: AppThemeMode, scheme: ColorScheme): Color = when (mode) {
    AppThemeMode.DARK -> Color.Black
    AppThemeMode.LIGHT -> Color.White
    // In System mode, use the actual system-derived Material colour scheme (including dynamic colour).
    // Im hellen Modus immer das hellste Weiß, damit der Hintergrund so hell ist wie die übrigen Flächen.
    AppThemeMode.SYSTEM -> if (scheme.isDarkScheme()) scheme.background else Color.White
}

/**
 * The library background and its previews share this renderer so their appearance never diverges.
 * Gradient and colour-to-base keep the chosen theme accent while adapting their neutral end colour.
 */
internal fun appBackgroundBrush(
    style: AppBackgroundStyle,
    scheme: ColorScheme,
    appearanceMode: AppThemeMode,
): Brush {
    val base = appBackgroundBaseColor(appearanceMode, scheme)
    // E-Ink: gradients turn into dithered noise on the panel, so always paint one flat colour.
    if (EInkMode.enabled) return SolidColor(if (scheme.isDarkScheme()) Color.Black else Color.White)
    return when (style) {
        AppBackgroundStyle.GRADIENT -> Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to lerp(base, scheme.primary, 0.16f),
                0.42f to lerp(base, scheme.tertiary, 0.07f),
                1.0f to base,
            ),
        )
        AppBackgroundStyle.SOLID -> SolidColor(base)
        AppBackgroundStyle.COLOR_TO_BLACK -> Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to lerp(base, scheme.primary, 0.50f),
                0.55f to lerp(base, scheme.primary, 0.12f),
                1.0f to base,
            ),
        )
    }
}

/** Background picker shown in the app theme sheet: three live previews. */
@Composable
internal fun AppBackgroundStyleControls(appearanceMode: AppThemeMode) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.app_background_title),
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppBackgroundStyle.entries.forEach { option ->
                val selected = AppBackgroundStore.style == option
                val label = when (option) {
                    AppBackgroundStyle.GRADIENT -> R.string.app_background_gradient
                    AppBackgroundStyle.SOLID -> R.string.app_background_black
                    AppBackgroundStyle.COLOR_TO_BLACK -> when (appearanceMode) {
                        AppThemeMode.DARK -> R.string.app_background_color_to_black
                        AppThemeMode.LIGHT -> R.string.app_background_color_to_white
                        AppThemeMode.SYSTEM -> R.string.app_background_color_to_system
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(88.dp)
                            .clip(RoundedCornerShape(14.dp))
                            // The preview uses the same appearance-aware colours as the real library background.
                            .background(appBackgroundBrush(option, scheme, appearanceMode))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) scheme.primary else scheme.outlineVariant,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { AppBackgroundStore.set(context, option) },
                    )
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
