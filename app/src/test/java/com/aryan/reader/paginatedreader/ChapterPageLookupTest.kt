package com.aryan.reader.paginatedreader

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterPageLookupTest {
    @Test
    fun emptyChaptersNeverOwnAPage() {
        val starts = intArrayOf(0, 0, 0, 4, 4, 9)
        assertEquals(2, lastChapterStartingAtOrBefore(starts, 0))
        assertEquals(2, lastChapterStartingAtOrBefore(starts, 3))
        assertEquals(4, lastChapterStartingAtOrBefore(starts, 4))
        assertEquals(5, lastChapterStartingAtOrBefore(starts, 12))
    }
}
