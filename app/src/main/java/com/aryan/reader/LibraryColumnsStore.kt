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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.aryan.reader.shared.ui.LibraryColumnsDefault
import com.aryan.reader.shared.ui.LibraryColumnsMax
import com.aryan.reader.shared.ui.LibraryColumnsMin

/** Persists how many books the library shows per row (1-4) and exposes it as Compose state. */
object LibraryColumnsStore {
    private const val PREFS = "library_layout_prefs"
    private const val KEY_COLUMNS = "books_per_row"

    var columns by mutableIntStateOf(LibraryColumnsDefault)
        private set

    fun load(context: Context) {
        columns = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_COLUMNS, LibraryColumnsDefault)
            .coerceIn(LibraryColumnsMin, LibraryColumnsMax)
    }

    fun set(context: Context, value: Int) {
        columns = value.coerceIn(LibraryColumnsMin, LibraryColumnsMax)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_COLUMNS, columns).apply()
    }
}
