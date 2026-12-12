package com.aryan.reader

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** What the reader shows when the user pushes past the last page. */
enum class ReaderEndStyle(val id: String) {
    /** The compact "volume finished" card that has always been there. */
    CLASSIC("classic"),

    /** The full-screen "Fertig gelesen" page: rating, reading stats, series progress, next volume. */
    CELEBRATION("celebration"),

    /** Nothing: the last page simply stays the last page. */
    NONE("none");

    companion object {
        fun fromId(id: String?): ReaderEndStyle = entries.firstOrNull { it.id == id } ?: CELEBRATION
    }
}

/**
 * The chosen end-of-book screen. It is Compose state, so the settings dialog and the reader see the
 * change at once; [load] runs once at app start (see MainActivity).
 */
object ReaderEndPreferences {
    private const val PREFS = "reader_end_prefs"
    private const val KEY_STYLE = "style"

    var style by mutableStateOf(ReaderEndStyle.CELEBRATION)
        private set

    fun load(context: Context) {
        style = ReaderEndStyle.fromId(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_STYLE, null),
        )
    }

    fun save(context: Context, value: ReaderEndStyle) {
        style = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_STYLE, value.id) }
    }
}
