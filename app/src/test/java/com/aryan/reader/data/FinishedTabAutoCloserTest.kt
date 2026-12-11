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

import org.junit.Assert.assertEquals
import org.junit.Test

class FinishedTabAutoCloserTest {
    private val closed = mutableListOf<String>()
    private var enabled = true
    private var open = setOf("a", "b")

    private fun closer() = FinishedTabAutoCloser(
        isEnabled = { enabled },
        isTabOpen = { it in open },
        closeTab = { closed += it },
    )

    @Test
    fun finishedBookInTheBackgroundClosesAtOnce() {
        val c = closer()
        c.onSelectionChanged("b")
        c.onBookFinished("a")
        assertEquals(listOf("a"), closed)
    }

    @Test
    fun finishedBookOnScreenClosesOnlyWhenLeft() {
        val c = closer()
        c.onSelectionChanged("a")
        c.onBookFinished("a")
        assertEquals(emptyList<String>(), closed)
        c.onSelectionChanged(null)
        assertEquals(listOf("a"), closed)
    }

    @Test
    fun switchingToAnotherTabClosesTheFinishedOne() {
        val c = closer()
        c.onSelectionChanged("a")
        c.onBookFinished("a")
        c.onSelectionChanged("b")
        assertEquals(listOf("a"), closed)
    }

    @Test
    fun unfinishedBookIsNeverClosed() {
        val c = closer()
        c.onSelectionChanged("a")
        c.onSelectionChanged("b")
        assertEquals(emptyList<String>(), closed)
    }

    @Test
    fun disabledSettingKeepsTheTab() {
        enabled = false
        val c = closer()
        c.onSelectionChanged("a")
        c.onBookFinished("a")
        c.onSelectionChanged(null)
        assertEquals(emptyList<String>(), closed)
    }

    @Test
    fun finishedBookWithoutATabIsIgnored() {
        val c = closer()
        c.onBookFinished("zzz")
        assertEquals(emptyList<String>(), closed)
    }

    @Test
    fun closesOnlyOncePerFinish() {
        val c = closer()
        c.onSelectionChanged("a")
        c.onBookFinished("a")
        c.onSelectionChanged(null)
        c.onSelectionChanged("a")
        c.onSelectionChanged(null)
        assertEquals(listOf("a"), closed)
    }
}
