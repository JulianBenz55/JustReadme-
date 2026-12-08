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

import com.aryan.reader.data.RecentFileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeriesNextUpTest {

    private fun book(id: String, index: Double, percent: Float?, timestamp: Long = 0L) = RecentFileItem(
        bookId = id,
        uriString = null,
        type = FileType.EPUB,
        displayName = id,
        timestamp = timestamp,
        seriesName = "Reihe",
        seriesIndex = index,
        progressPercentage = percent,
    )

    @Test
    fun `book in progress is next, newest first`() {
        val volumes = listOf(
            book("1", 1.0, 100f),
            book("2", 2.0, 40f, timestamp = 10),
            book("3", 3.0, 10f, timestamp = 20),
        )
        assertEquals("3", nextUpOf(volumes)?.bookId)
    }

    @Test
    fun `first unread after the last finished volume is next`() {
        val volumes = listOf(
            book("1", 1.0, 100f),
            book("2", 2.0, null),
            book("3", 3.0, 100f),
            book("4", 4.0, null),
        )
        assertEquals("4", nextUpOf(volumes)?.bookId)
    }

    @Test
    fun `nothing is next when every volume is finished`() {
        val volumes = listOf(book("1", 1.0, 100f), book("2", 2.0, 99.5f))
        assertNull(nextUpOf(volumes))
    }

    @Test
    fun `unstarted series begins with its first volume`() {
        val volumes = listOf(book("1", 1.0, null), book("2", 2.0, null))
        assertEquals("1", nextUpOf(volumes)?.bookId)
    }
}
