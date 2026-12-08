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
package com.aryan.reader.data

import androidx.room.Room
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class VellumDaoTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun samePositionIsNeverCountedTwice() = runTest {
        val dao = db.readPositionDao()
        // Foreign keys need the book; use the DAO-level insert result as the dedupe contract.
        insertBook("b1")
        assertTrue(dao.insertPosition(ReadPositionEntity("b1", "p:1", 1L)) != -1L)
        assertEquals(-1L, dao.insertPosition(ReadPositionEntity("b1", "p:1", 2L)))
        assertEquals(1, dao.countPositions("b1"))
    }

    @Test
    fun newCustomTagIsHiddenByDefault() {
        assertEquals(false, TagEntity(id = "t", name = "x", createdAt = 0L).visibleInNavigation)
    }

    private suspend fun insertBook(id: String) {
        db.recentFileDao().insertOrUpdateFile(
            RecentFileEntity(
                bookId = id, uriString = null, type = com.aryan.reader.FileType.PDF, displayName = id,
                timestamp = 0L, coverImagePath = null, title = id, author = null, lastChapterIndex = null,
                lastPage = null, lastPositionCfi = null, progressPercentage = null, isRecent = true,
                isAvailable = true, lastModifiedTimestamp = 0L, isDeleted = false, locatorBlockIndex = null,
                locatorCharOffset = null, bookmarks = null, sourceFolderUri = null, isReflowPreferred = false,
                customName = null, highlights = null, fileSize = 0L, seriesName = null, seriesIndex = null,
                description = null, folderTextMetadataParsed = false
            )
        )
    }
}
