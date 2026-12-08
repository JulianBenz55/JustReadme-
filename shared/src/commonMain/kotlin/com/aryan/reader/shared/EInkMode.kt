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
package com.aryan.reader.shared

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Global state of the E-Ink mode.
 *
 * It lives in the shared module so that theme, motion policy and the readers can all read it
 * without plumbing a parameter through every screen. Persistence is platform specific (see the
 * Android `EInkStore`); this object only holds the live, Compose-observable values.
 */
object EInkMode {
    /** Master switch: monochrome UI, no animations, no textures, high-contrast pages. */
    var enabled by mutableStateOf(false)

    /**
     * Ghost clearing: after this many page turns the screen flashes black/white once so that
     * remnants of earlier pages disappear. 0 turns the automatic flash off.
     */
    var refreshInterval by mutableIntStateOf(DEFAULT_REFRESH_INTERVAL)

    /** Increments whenever a full refresh flash should be played; observed by the overlay. */
    var refreshRequest by mutableIntStateOf(0)
        private set

    private var turnsSinceRefresh = 0

    /** Called by the readers after every settled page change. */
    fun onPageTurn() {
        if (!enabled || refreshInterval <= 0) return
        turnsSinceRefresh++
        if (turnsSinceRefresh >= refreshInterval) requestRefresh()
    }

    /** Plays one full-screen refresh flash now (also used by the manual button). */
    fun requestRefresh() {
        turnsSinceRefresh = 0
        refreshRequest++
    }

    const val DEFAULT_REFRESH_INTERVAL = 10
    val REFRESH_INTERVAL_CHOICES = listOf(0, 5, 10, 20)
}

/** Theme ids produced by [toEInkTheme]; the PDF renderer boosts contrast for them. */
const val EINK_THEME_LIGHT_ID = "eink_light"
const val EINK_THEME_DARK_ID = "eink_dark"

/**
 * Replaces any reader theme by a pure black-on-white (or white-on-black) page without texture.
 * Coloured paper and textures only turn into dithered gray on E-Ink panels and lower contrast.
 *
 * @param preferDark used for themes whose darkness is only known from the system ("system" and
 *   "no_theme"); every other theme keeps its own light/dark nature.
 */
fun ReaderTheme.toEInkTheme(preferDark: Boolean): ReaderTheme {
    val dark = when (id) {
        "system", "no_theme" -> preferDark
        "reverse" -> true
        else -> isDark
    }
    return ReaderTheme(
        id = if (dark) EINK_THEME_DARK_ID else EINK_THEME_LIGHT_ID,
        name = "E-Ink",
        backgroundColor = if (dark) Color.Black else Color.White,
        textColor = if (dark) Color.White else Color.Black,
        isDark = dark,
        textureId = null,
    )
}
