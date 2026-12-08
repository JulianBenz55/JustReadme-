/*
 * Episteme Reader - A native Android document reader.
 * Copyright (C) 2026 Episteme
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
 *
 * mail: epistemereader@gmail.com
 */
package com.aryan.reader.ui.theme

import android.content.res.Resources
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.materialkolor.PaletteStyle
import androidx.compose.ui.platform.LocalContext
import com.aryan.reader.shared.EInkMode
import com.aryan.reader.shared.ui.withAppFontFamily
import com.materialkolor.dynamicColorScheme
import timber.log.Timber

private val lightScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    inversePrimary = inversePrimaryLight,
    surfaceDim = surfaceDimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
)

private val darkScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    inversePrimary = inversePrimaryDark,
    surfaceDim = surfaceDimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
)

/**
 * E-Ink palettes: pure black/white plus a few real gray steps. E-Ink panels show about 16 grays,
 * so containers differ by clearly separated steps and every outline is solid and dark.
 */
private val eInkLightScheme = lightColorScheme(
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD0D0D0),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF000000),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0D0D0),
    onSecondaryContainer = Color(0xFF000000),
    tertiary = Color(0xFF000000),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE0E0E0),
    onTertiaryContainer = Color(0xFF000000),
    error = Color(0xFF000000),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFD0D0D0),
    onErrorContainer = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE0E0E0),
    onSurfaceVariant = Color(0xFF111111),
    outline = Color(0xFF000000),
    outlineVariant = Color(0xFF555555),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF000000),
    inverseOnSurface = Color(0xFFFFFFFF),
    inversePrimary = Color(0xFFFFFFFF),
    surfaceTint = Color(0xFF000000),
    surfaceDim = Color(0xFFFFFFFF),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F0F0),
    surfaceContainer = Color(0xFFE6E6E6),
    surfaceContainerHigh = Color(0xFFDADADA),
    surfaceContainerHighest = Color(0xFFD0D0D0),
)

private val eInkDarkScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF3A3A3A),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF3A3A3A),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFFFFFFFF),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF2A2A2A),
    onTertiaryContainer = Color(0xFFFFFFFF),
    error = Color(0xFFFFFFFF),
    onError = Color(0xFF000000),
    errorContainer = Color(0xFF3A3A3A),
    onErrorContainer = Color(0xFFFFFFFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = Color(0xFFEEEEEE),
    outline = Color(0xFFFFFFFF),
    outlineVariant = Color(0xFFAAAAAA),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFFFFFFF),
    inverseOnSurface = Color(0xFF000000),
    inversePrimary = Color(0xFF000000),
    surfaceTint = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF111111),
    surfaceContainer = Color(0xFF1C1C1C),
    surfaceContainerHigh = Color(0xFF282828),
    surfaceContainerHighest = Color(0xFF343434),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    seedColor: Color? = null,
    contrastLevel: Double = 0.0,
    textDimFactor: Float = 1.0f,
    appFontFamily: FontFamily? = null,
    eInk: Boolean = EInkMode.enabled,
    content: @Composable () -> Unit
) {
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current

    val baseColorScheme = remember(
        darkTheme, dynamicColor, supportsDynamicColor, seedColor, contrastLevel, eInk
    ) {
        when {
            // E-Ink always wins over dynamic/seed colours: colour only turns into muddy gray.
            eInk -> if (darkTheme) eInkDarkScheme else eInkLightScheme
            seedColor != null -> dynamicColorScheme(
                seedColor = seedColor,
                isDark = darkTheme,
                contrastLevel = contrastLevel,
                style = PaletteStyle.Fidelity
            )
            dynamicColor && supportsDynamicColor -> {
                if (darkTheme) {
                    resolveDynamicScheme(
                        dynamic = { dynamicDarkColorScheme(context) },
                        static = darkScheme,
                    )
                } else {
                    resolveDynamicScheme(
                        dynamic = { dynamicLightColorScheme(context) },
                        static = lightScheme,
                    )
                }
            }
            darkTheme -> darkScheme
            else -> lightScheme
        }
    }

    val finalColorScheme = remember(baseColorScheme, textDimFactor, eInk) {
        // Dimming lowers contrast, which is the one thing E-Ink cannot afford.
        if (eInk || textDimFactor >= 1.0f) {
            baseColorScheme
        } else {
            baseColorScheme.copy(
                primary = baseColorScheme.primary.copy(alpha = textDimFactor),
                secondary = baseColorScheme.secondary.copy(alpha = textDimFactor),
                tertiary = baseColorScheme.tertiary.copy(alpha = textDimFactor),
                error = baseColorScheme.error.copy(alpha = textDimFactor),
                primaryContainer = baseColorScheme.primaryContainer.copy(alpha = textDimFactor),
                secondaryContainer = baseColorScheme.secondaryContainer.copy(alpha = textDimFactor),
                tertiaryContainer = baseColorScheme.tertiaryContainer.copy(alpha = textDimFactor),
                errorContainer = baseColorScheme.errorContainer.copy(alpha = textDimFactor),
                outline = baseColorScheme.outline.copy(alpha = textDimFactor),
                outlineVariant = baseColorScheme.outlineVariant.copy(alpha = textDimFactor),
                inversePrimary = baseColorScheme.inversePrimary.copy(alpha = textDimFactor),
                inverseOnSurface = baseColorScheme.inverseOnSurface.copy(alpha = textDimFactor),
                onPrimary = baseColorScheme.onPrimary.copy(alpha = textDimFactor),
                onSecondary = baseColorScheme.onSecondary.copy(alpha = textDimFactor),
                onTertiary = baseColorScheme.onTertiary.copy(alpha = textDimFactor),
                onBackground = baseColorScheme.onBackground.copy(alpha = textDimFactor),
                onSurface = baseColorScheme.onSurface.copy(alpha = textDimFactor),
                onSurfaceVariant = baseColorScheme.onSurfaceVariant.copy(alpha = textDimFactor),
                onError = baseColorScheme.onError.copy(alpha = textDimFactor),
                onPrimaryContainer = baseColorScheme.onPrimaryContainer.copy(alpha = textDimFactor),
                onSecondaryContainer = baseColorScheme.onSecondaryContainer.copy(alpha = textDimFactor),
                onTertiaryContainer = baseColorScheme.onTertiaryContainer.copy(alpha = textDimFactor),
                onErrorContainer = baseColorScheme.onErrorContainer.copy(alpha = textDimFactor),
            )
        }
    }

    MaterialTheme(
        colorScheme = finalColorScheme,
        typography = appFontFamily?.let { AppTypography.withAppFontFamily(it) } ?: AppTypography,
    ) {
        if (eInk) {
            // No ripple: the expanding wave is an animation that leaves ghosting on E-Ink.
            CompositionLocalProvider(LocalRippleConfiguration provides null, content = content)
        } else {
            content()
        }
    }
}

/**
 * Resolves a framework dynamic color scheme, falling back to the static
 * scheme when the device cannot provide it. The S+ SDK check can pass on
 * broken firmware whose framework still lacks the dynamic-color resources
 * (same class of issue as the `SafeWorkManager` JobScheduler guard), which
 * otherwise crashes every launch in `MainActivity.onCreate`. Only `Exception`
 * is caught — `Error`s (e.g. OOM) still propagate.
 */
internal fun resolveDynamicScheme(
    dynamic: () -> ColorScheme,
    static: ColorScheme,
): ColorScheme {
    return try {
        dynamic()
    } catch (error: Exception) {
        if (error is Resources.NotFoundException) {
            Timber.w(error, "Framework dynamic colors missing; using static scheme.")
        } else {
            Timber.w(error, "Dynamic color resolution failed; using static scheme.")
        }
        static
    }
}
