package com.aryan.reader.shared

import com.aryan.reader.shared.opds.OpdsAcquisition
import com.aryan.reader.shared.opds.OpdsEntry
import com.aryan.reader.shared.opds.OpdsFollowCodec
import com.aryan.reader.shared.opds.OpdsFollows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpdsFollowsTest {
    private fun chapter(id: String, title: String = "Chapter $id") = OpdsEntry(
        id = id,
        title = title,
        summary = null,
        coverUrl = "https://x/$id.jpg",
        acquisitions = listOf(OpdsAcquisition("https://x/$id.cbz", "application/vnd.comicbook+zip")),
        navigationUrl = null,
    )

    private fun folder(id: String) = OpdsEntry(
        id = id, title = id, summary = null, coverUrl = null, navigationUrl = "https://x/$id",
    )

    @Test
    fun existingChaptersAreNotNewWhenFollowing() {
        val follow = OpdsFollows.start("c", "Series", "https://x/s", null, listOf(chapter("1"), chapter("2")), now = 10)
        assertEquals(setOf("1", "2"), follow.knownEntryIds)
        assertEquals(0, follow.newCount)
        assertEquals("https://x/1.jpg", follow.coverUrl)
    }

    @Test
    fun onlyChaptersThatAppearLaterAreNew() {
        val start = OpdsFollows.start("c", "Series", "https://x/s", null, listOf(chapter("1"), chapter("2")), now = 10)
        val checked = OpdsFollows.applyCheck(start, listOf(chapter("1"), chapter("2"), chapter("3")), now = 20)
        assertEquals(listOf("3"), checked.updates.map { it.entryId })
        assertEquals("https://x/3.cbz", checked.updates.single().acquisitionUrl)
        // A second look at the same feed must not report it again.
        val again = OpdsFollows.applyCheck(checked, listOf(chapter("1"), chapter("2"), chapter("3")), now = 30)
        assertEquals(1, again.newCount)
    }

    @Test
    fun emptyAnswerNeverTurnsEverythingIntoNew() {
        val start = OpdsFollows.start("c", "Series", "https://x/s", null, listOf(chapter("1")), now = 10)
        val empty = OpdsFollows.applyCheck(start, emptyList(), now = 20)
        val back = OpdsFollows.applyCheck(empty, listOf(chapter("1")), now = 30)
        assertEquals(0, back.newCount)
    }

    @Test
    fun navigationEntriesNeverCount() {
        val start = OpdsFollows.start("c", "Series", "https://x/s", null, listOf(chapter("1")), now = 10)
        val checked = OpdsFollows.applyCheck(start, listOf(chapter("1"), folder("sub")), now = 20)
        assertEquals(0, checked.newCount)
    }

    @Test
    fun dismissAndDownloadedMarksWork() {
        val start = OpdsFollows.start("c", "S", "https://x/s", null, listOf(chapter("1")), now = 10)
        val checked = OpdsFollows.applyCheck(start, listOf(chapter("1"), chapter("2"), chapter("3")), now = 20)
        assertEquals(2, checked.pendingDownloads.size)
        val marked = OpdsFollows.markDownloaded(checked, "2")
        assertEquals(listOf("3"), marked.pendingDownloads.map { it.entryId })
        assertEquals(listOf("2"), OpdsFollows.dismiss(marked, "3").updates.map { it.entryId })
        assertEquals(0, OpdsFollows.dismissAll(marked).newCount)
    }

    @Test
    fun updatesAreCapped() {
        val start = OpdsFollows.start("c", "S", "https://x/s", null, listOf(chapter("0")), now = 10)
        val many = (1..80).map { chapter("n$it") }
        val checked = OpdsFollows.applyCheck(start, many, now = 20)
        assertEquals(OpdsFollows.MAX_UPDATES_PER_FOLLOW, checked.newCount)
    }

    @Test
    fun onlyBookFeedsCanBeFollowed() {
        assertFalse(OpdsFollows.canFollow(null))
        assertTrue(
            OpdsFollows.canFollow(
                com.aryan.reader.shared.opds.OpdsFeed("t", listOf(chapter("1")), nextUrl = null),
            ),
        )
        assertFalse(
            OpdsFollows.canFollow(
                com.aryan.reader.shared.opds.OpdsFeed("t", listOf(folder("a")), nextUrl = null),
            ),
        )
    }

    @Test
    fun codecRoundTripsAndSurvivesGarbage() {
        val start = OpdsFollows.start("c", "S", "https://x/s", null, listOf(chapter("1")), now = 10)
            .copy(autoDownload = true, showOnHome = false)
        val checked = OpdsFollows.applyCheck(start, listOf(chapter("1"), chapter("2")), now = 20)
        val decoded = OpdsFollowCodec.decode(OpdsFollowCodec.encode(listOf(checked)))
        assertEquals(listOf(checked), decoded)
        assertEquals(emptyList(), OpdsFollowCodec.decode("not json"))
        assertEquals(emptyList(), OpdsFollowCodec.decode(null))
    }

    @Test
    fun homeShowsOnlyOptedInSeriesNewestFirst() {
        val a = OpdsFollows.applyCheck(
            OpdsFollows.start("c", "A", "https://x/a", null, listOf(chapter("a0")), now = 1),
            listOf(chapter("a0"), chapter("a1")), now = 100,
        )
        val b = OpdsFollows.applyCheck(
            OpdsFollows.start("c", "B", "https://x/b", null, listOf(chapter("b0")), now = 1),
            listOf(chapter("b0"), chapter("b1")), now = 200,
        )
        val hidden = b.copy(id = "hidden", showOnHome = false)
        val home = OpdsFollows.homeUpdates(listOf(a, b, hidden))
        assertEquals(listOf("b1", "a1"), home.map { it.second.entryId })
    }
}
