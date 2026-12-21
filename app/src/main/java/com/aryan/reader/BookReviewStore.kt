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
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * One personal review of a book: [rating] in half stars (1..10, so 7 is three and a half stars,
 * and the same number is the score RanobeDB takes) and free text. Stored on the device only.
 */
class BookReview(
    val id: String,
    val rating: Int,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/**
 * Local store for the user's own book reviews. It lives in a settings file, so it is part of
 * the full backup.
 */
object BookReviewStore {
    private const val PREFS = "book_reviews_prefs"
    private const val KEY = "reviews"
    private const val SCALE_KEY = "scale"
    /** Ratings were 1..5 before half stars; stores without this marker are doubled once on load. */
    private const val HALF_STAR_SCALE = 10

    var reviews by mutableStateOf<Map<String, List<BookReview>>>(emptyMap())
        private set

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null)
        val legacy = prefs.getInt(SCALE_KEY, 5) < HALF_STAR_SCALE
        reviews = if (raw == null) emptyMap() else try {
            val json = JSONObject(raw)
            json.keys().asSequence().associateWith { bookId ->
                val array = json.getJSONArray(bookId)
                (0 until array.length()).map { index ->
                    val item = array.getJSONObject(index)
                    BookReview(
                        id = item.getString("id"),
                        rating = item.optInt("rating", 0).let { if (legacy) it * 2 else it }.coerceIn(0, 10),
                        text = item.optString("text"),
                        createdAt = item.optLong("createdAt"),
                        updatedAt = item.optLong("updatedAt"),
                    )
                }
            }
        } catch (e: Exception) {
            emptyMap()
        }
        if (legacy && raw != null && reviews.isNotEmpty()) commit(context, reviews) // writes the new scale
        else if (legacy) prefs.edit().putInt(SCALE_KEY, HALF_STAR_SCALE).apply()
    }

    /** Adds a review, or replaces the one with the same [reviewId]. */
    fun save(context: Context, bookId: String, reviewId: String?, rating: Int, text: String) {
        val now = System.currentTimeMillis()
        val existing = reviews[bookId].orEmpty()
        val previous = existing.firstOrNull { it.id == reviewId }
        val review = BookReview(
            id = previous?.id ?: UUID.randomUUID().toString(),
            rating = rating.coerceIn(0, 10),
            text = text.trim(),
            createdAt = previous?.createdAt ?: now,
            updatedAt = now,
        )
        val updated = if (previous != null) existing.map { if (it.id == previous.id) review else it } else listOf(review) + existing
        commit(context, reviews + (bookId to updated))
    }

    fun delete(context: Context, bookId: String, reviewId: String) {
        val remaining = reviews[bookId].orEmpty().filterNot { it.id == reviewId }
        commit(context, if (remaining.isEmpty()) reviews - bookId else reviews + (bookId to remaining))
    }

    private fun commit(context: Context, updated: Map<String, List<BookReview>>) {
        reviews = updated
        val json = JSONObject()
        updated.forEach { (bookId, list) ->
            val array = JSONArray()
            list.forEach { review ->
                array.put(
                    JSONObject()
                        .put("id", review.id)
                        .put("rating", review.rating)
                        .put("text", review.text)
                        .put("createdAt", review.createdAt)
                        .put("updatedAt", review.updatedAt),
                )
            }
            json.put(bookId, array)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json.toString()).putInt(SCALE_KEY, HALF_STAR_SCALE).apply()
    }
}
