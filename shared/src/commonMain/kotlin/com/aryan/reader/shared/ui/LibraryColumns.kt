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

import androidx.compose.runtime.compositionLocalOf

/** Fewest / most books per row the user can pick for the library grid. */
const val LibraryColumnsMin: Int = 1
const val LibraryColumnsMax: Int = 4
const val LibraryColumnsDefault: Int = 2

/**
 * Books per row on phones, chosen by the user (1 = wide list cards with lots of title text,
 * 2-4 = cover grid). Larger screens add columns on top of this number.
 */
val LocalLibraryColumns = compositionLocalOf { LibraryColumnsDefault }
