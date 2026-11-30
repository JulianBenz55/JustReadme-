package com.aryan.reader.stats

import java.time.LocalDate

/**
 * Receives every page the reader has really shown long enough, per book, so it can be stored at once
 * (see RecentFilesRepository). Implemented by the library repository; the stats package only knows
 * this interface.
 */
interface BookPageSink {
    /** How long a page must stay on screen to count as read (a setting). */
    fun minDwellMs(): Long

    /**
     * [pageKeys] are the pages (`p:<number>`, 0-based) that just counted as read in the book [bookKey].
     * [totalUnits] is the number of pages the numbering is based on: the real page count for PDF
     * and measured paginator page count for reflowable EPUBs when available. EPUB virtual units
     * remain a temporary fallback during paginator/locator startup. Called on the reader's thread:
     * must not block.
     */
    fun onPagesRead(bookKey: String, totalUnits: Int, pageKeys: List<String>)
}

object BookPageReadBridge {
    @Volatile
    var sink: BookPageSink? = null

    fun pageKey(page: Int): String = "p:$page"
}

/** Adapts a [PageReadTracker] to the [BookPageSink]; the date is irrelevant here (a page counts once per book). */
internal class BookPageLedger : PageReadLedger {
    override fun markRead(bookKey: String, totalPages: Int, first: Int, last: Int, date: LocalDate): Int {
        val sink = BookPageReadBridge.sink ?: return 0
        if (last < first) return 0
        val keys = (first..last).map(BookPageReadBridge::pageKey)
        sink.onPagesRead(bookKey, totalPages, keys)
        return keys.size
    }
}
