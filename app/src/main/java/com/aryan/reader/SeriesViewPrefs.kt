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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Einstellungen für Reihen-Übersicht und Reihen-Detailansicht.
 *
 * Alles ist einzeln schaltbar; die Werte liegen in SharedPreferences und sind Compose-State,
 * die Ansichten ändern sich also sofort beim Umschalten. Einmal in MainActivity [load] aufrufen.
 */
object SeriesViewPrefs {
    private const val PREFS = "series_view_prefs"
    private var appContext: Context? = null

    // Übersicht (Regale -> Reihen -> Alle)
    var listShowCoverStrip by mutableStateOf(true); private set
    var listShowBars by mutableStateOf(true); private set
    var listShowNextUp by mutableStateOf(true); private set
    var listShowAuthor by mutableStateOf(true); private set
    var listShowStatus by mutableStateOf(true); private set

    /** "Reihen" als eigener Punkt in der Seitenleiste. */
    var showInDrawer by mutableStateOf(false); private set

    // Detailansicht einer Reihe
    var detailShowChips by mutableStateOf(true); private set
    var detailShowMissing by mutableStateOf(true); private set

    /** Bände pro Zeile in der Detailansicht: 1 = Liste, 2 und 3 = Raster. */
    var detailColumns by mutableStateOf(1); private set

    fun load(context: Context) {
        appContext = context.applicationContext
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        listShowCoverStrip = p.getBoolean("listShowCoverStrip", true)
        listShowBars = p.getBoolean("listShowBars", true)
        listShowNextUp = p.getBoolean("listShowNextUp", true)
        listShowAuthor = p.getBoolean("listShowAuthor", true)
        listShowStatus = p.getBoolean("listShowStatus", true)
        showInDrawer = p.getBoolean("showInDrawer", false)
        detailShowChips = p.getBoolean("detailShowChips", true)
        detailShowMissing = p.getBoolean("detailShowMissing", true)
        detailColumns = p.getInt("detailColumns", 1).coerceIn(1, 3)
    }

    private fun save(block: android.content.SharedPreferences.Editor.() -> Unit) {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.apply(block)?.apply()
    }

    fun updateListShowCoverStrip(v: Boolean) { listShowCoverStrip = v; save { putBoolean("listShowCoverStrip", v) } }
    fun updateListShowBars(v: Boolean) { listShowBars = v; save { putBoolean("listShowBars", v) } }
    fun updateListShowNextUp(v: Boolean) { listShowNextUp = v; save { putBoolean("listShowNextUp", v) } }
    fun updateListShowStatus(v: Boolean) { listShowStatus = v; save { putBoolean("listShowStatus", v) } }
    fun updateListShowAuthor(v: Boolean) { listShowAuthor = v; save { putBoolean("listShowAuthor", v) } }
    fun updateShowInDrawer(v: Boolean) { showInDrawer = v; save { putBoolean("showInDrawer", v) } }
    fun updateDetailShowChips(v: Boolean) { detailShowChips = v; save { putBoolean("detailShowChips", v) } }
    fun updateDetailShowMissing(v: Boolean) { detailShowMissing = v; save { putBoolean("detailShowMissing", v) } }
    fun updateDetailColumns(v: Int) { detailColumns = v.coerceIn(1, 3); save { putInt("detailColumns", detailColumns) } }
}
