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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/**
 * Process-wide "this file was read to the end" announcements.
 *
 * Several repository instances exist (reader, workers), so the signal cannot live on one of them.
 * [ReadingTracker] emits after the pass is committed; the view model listens.
 */
object BookFinishedEvents {
    private val mutableEvents = MutableSharedFlow<String>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<String> = mutableEvents.asSharedFlow()

    fun emit(bookId: String) {
        mutableEvents.tryEmit(bookId)
    }
}

/**
 * Closes the reader tab of a book that was read to the end.
 *
 * The tab is not pulled away while the reader is still looking at the last page: if the finished
 * book is the one on screen, the close waits until the user leaves it (library, other tab). A book
 * that finishes in the background closes at once. Pure decision logic, no Android types.
 */
internal class FinishedTabAutoCloser(
    private val isEnabled: () -> Boolean,
    private val isTabOpen: (bookId: String) -> Boolean,
    private val closeTab: (bookId: String) -> Unit,
) {
    private var selectedBookId: String? = null
    private val waitingForLeave = mutableSetOf<String>()

    fun onBookFinished(bookId: String) {
        if (!isEnabled() || !isTabOpen(bookId)) return
        if (bookId == selectedBookId) waitingForLeave += bookId else closeTab(bookId)
    }

    fun onSelectionChanged(bookId: String?) {
        val previous = selectedBookId
        selectedBookId = bookId
        if (previous == null || previous == bookId) return
        if (waitingForLeave.remove(previous) && isEnabled() && isTabOpen(previous)) closeTab(previous)
    }
}

/** Wires [closer] to the finish events and the reader's selection. Both run on the caller's scope. */
internal fun CoroutineScope.autoCloseFinishedTabs(
    closer: FinishedTabAutoCloser,
    selectedBookId: Flow<String?>,
) {
    launch { selectedBookId.collect(closer::onSelectionChanged) }
    launch { BookFinishedEvents.events.collect(closer::onBookFinished) }
}
