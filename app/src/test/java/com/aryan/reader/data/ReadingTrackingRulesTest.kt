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

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingTrackingRulesTest {
    @Test
    fun openingABookIsNotReading() {
        assertFalse(ReadingTrackingRules.isReadingConfirmed(startProgress = 0.4f, progress = 1.0f))
    }

    @Test
    fun readingFurtherConfirmsReading() {
        assertTrue(ReadingTrackingRules.isReadingConfirmed(startProgress = 0.4f, progress = 4.0f))
    }

    @Test
    fun jumpingToTheLastPageDoesNotFinishImmediately() {
        assertFalse(ReadingTrackingRules.isFinishConfirmed(previousMaxProgress = 20f, progress = 100f, endReachedAt = null, now = 1_000L))
    }

    @Test
    fun staying_at_the_end_long_enough_finishes() {
        val reached = 1_000L
        val later = reached + ReadingTrackingRules.FINISH_DWELL_MS
        assertTrue(ReadingTrackingRules.isFinishConfirmed(previousMaxProgress = 20f, progress = 100f, endReachedAt = reached, now = later))
    }

    @Test
    fun readingThroughTheEndFinishes() {
        assertTrue(ReadingTrackingRules.isFinishConfirmed(previousMaxProgress = 95f, progress = 100f, endReachedAt = null, now = 1_000L))
    }

    @Test
    fun lingeringAtTheEndOfAFinishedPassStartsNoNewPass() {
        assertFalse(ReadingTrackingRules.startsNewPass(latestPassFinished = true, progress = 100f))
        assertTrue(ReadingTrackingRules.startsNewPass(latestPassFinished = true, progress = 2f))
        assertFalse(ReadingTrackingRules.startsNewPass(latestPassFinished = false, progress = 2f))
    }

    @Test
    fun readingNeedsAtLeastOneConfirmedPage() {
        assertFalse(ReadingTrackingRules.isReadingConfirmedByPages(0))
        assertTrue(ReadingTrackingRules.isReadingConfirmedByPages(1))
    }
}
