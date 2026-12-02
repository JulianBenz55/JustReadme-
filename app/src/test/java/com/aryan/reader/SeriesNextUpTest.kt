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
