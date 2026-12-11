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
package com.aryan.reader.opds

import android.content.Context
import androidx.core.content.edit
import com.aryan.reader.shared.opds.OpdsFollow
import com.aryan.reader.shared.opds.OpdsFollowCodec
import com.aryan.reader.shared.opds.OpdsFollows
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The series the user follows in online catalogs, kept in preferences (a few KB of JSON).
 *
 * One instance per process: the catalog screen, the start page and the background worker all see
 * the same list. Every change goes through [update], which re-reads the current list, so a slow
 * background check can never overwrite a toggle the user flipped in the meantime.
 */
class OpdsFollowStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(OpdsFollowCodec.decode(prefs.getString(KEY_FOLLOWS, null)))

    val follows: StateFlow<List<OpdsFollow>> = state.asStateFlow()

    @Synchronized
    fun update(transform: (List<OpdsFollow>) -> List<OpdsFollow>) {
        val next = transform(state.value)
        if (next == state.value) return
        prefs.edit { putString(KEY_FOLLOWS, OpdsFollowCodec.encode(next)) }
        state.value = next
    }

    fun get(id: String): OpdsFollow? = state.value.firstOrNull { it.id == id }

    fun isFollowing(catalogId: String, feedUrl: String): Boolean =
        state.value.any { it.id == OpdsFollows.idFor(catalogId, feedUrl) }

    /** Adds [follow] unless the same feed is already followed. */
    fun add(follow: OpdsFollow) = update { list -> if (list.any { it.id == follow.id }) list else list + follow }

    fun remove(id: String) = update { list -> list.filterNot { it.id == id } }

    fun removeCatalog(catalogId: String) = update { list -> list.filterNot { it.catalogId == catalogId } }

    fun change(id: String, transform: (OpdsFollow) -> OpdsFollow) =
        update { list -> list.map { if (it.id == id) transform(it) else it } }

    companion object {
        private const val PREFS_NAME = "reader_opds_follows"
        private const val KEY_FOLLOWS = "follows_json"

        @Volatile
        private var instance: OpdsFollowStore? = null

        fun get(context: Context): OpdsFollowStore =
            instance ?: synchronized(this) {
                instance ?: OpdsFollowStore(context).also { instance = it }
            }
    }
}
