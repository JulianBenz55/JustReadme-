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

/** Pure rules (no database, no Android) so they can be unit tested on the JVM. */

// ---------------------------------------------------------------- series progress

data class VolumeState(val finished: Boolean, val started: Boolean = finished)

enum class SeriesStatus { NOT_STARTED, PARTIALLY_READ, ALL_PUBLISHED_READ, COMPLETED }

data class SeriesProgress(
    val percent: Float,
    val finishedVolumes: Int,
    val totalVolumes: Int,
    val status: SeriesStatus
)

object SeriesProgressCalculator {
    /**
     * Progress is finished volumes / known volumes. The known count is the larger of the volumes in
     * the library and [knownVolumeCount] (published but not owned). Unpublished volumes never count.
     * "Completed" needs [storyComplete]; reading every published volume is only ALL_PUBLISHED_READ.
     */
    fun calculate(volumes: List<VolumeState>, knownVolumeCount: Int?, storyComplete: Boolean): SeriesProgress {
        val total = maxOf(volumes.size, knownVolumeCount ?: 0)
        val finished = volumes.count { it.finished }
        val percent = if (total == 0) 0f else finished * 100f / total
        val status = when {
            total == 0 -> SeriesStatus.NOT_STARTED
            finished >= total ->
                if (storyComplete) SeriesStatus.COMPLETED else SeriesStatus.ALL_PUBLISHED_READ
            finished > 0 || volumes.any { it.started } -> SeriesStatus.PARTIALLY_READ
            else -> SeriesStatus.NOT_STARTED
        }
        return SeriesProgress(percent, finished, total, status)
    }
}

// ---------------------------------------------------------------- tag inheritance

data class InheritanceAssignment(val seriesKey: String, val tagId: String, val inheritMode: String)

data class InheritedRef(val bookId: String, val tagId: String, val seriesKey: String)

data class InheritancePlan(val toAdd: Set<InheritedRef>, val toRemove: Set<InheritedRef>)

object TagInheritancePlanner {
    /**
     * Compares the inherited rows that should exist with those that do. Only EXISTING_AND_FUTURE
     * adds rows for volumes after the assignment; EXISTING is a snapshot taken at assign time and
     * is only cleaned up (volume left the series), never extended. Direct tags are not involved.
     * A volume listed in [excluded] never gets the tag back (it was taken off on purpose).
     */
    fun plan(
        volumesBySeries: Map<String, Set<String>>,
        assignments: List<InheritanceAssignment>,
        existing: Set<InheritedRef>,
        excluded: Set<InheritedRef> = emptySet()
    ): InheritancePlan {
        val inheriting = assignments.filter { it.inheritMode != INHERIT_SERIES_ONLY }
            .associateBy { it.seriesKey to it.tagId }
        val toRemove = existing.filter { ref ->
            val a = inheriting[ref.seriesKey to ref.tagId]
            a == null || ref.bookId !in volumesBySeries[ref.seriesKey].orEmpty() || ref in excluded
        }.toSet()
        val toAdd = HashSet<InheritedRef>()
        inheriting.values.filter { it.inheritMode == INHERIT_EXISTING_AND_FUTURE }.forEach { a ->
            volumesBySeries[a.seriesKey].orEmpty().forEach { bookId ->
                val ref = InheritedRef(bookId, a.tagId, a.seriesKey)
                if (ref !in existing && ref !in excluded) toAdd += ref
            }
        }
        return InheritancePlan(toAdd, toRemove)
    }
}

// ---------------------------------------------------------------- series playlists in tag views

/** One volume as the tag view needs it: its place in the series and whether it is read. */
data class PlaylistVolume(val bookId: String, val finished: Boolean, val started: Boolean, val index: Double? = null)

/** Header numbers of a series playlist inside one tag's view. */
data class SeriesPlaylistStats(
    /** Volumes of the series that are in this tag (the playlist's content). */
    val inTag: Int,
    /** Finished volumes of the whole series (in the library). */
    val finished: Int,
    /** Known size of the series: the larger of the volumes owned and the entered volume count; null = unknown. */
    val total: Int?,
    val status: SeriesStatus
)

object SeriesPlaylistRules {
    /**
     * [libraryVolumes] are all owned volumes of the series, [inTagBookIds] the ones the tag view
     * lists. The total is only known when the user entered a volume count or the story is marked
     * complete; owned volumes alone are a lower bound, so the header then shows "2/?".
     */
    fun stats(
        libraryVolumes: List<PlaylistVolume>,
        inTagBookIds: Set<String>,
        knownVolumeCount: Int?,
        storyComplete: Boolean
    ): SeriesPlaylistStats {
        // Without an entered volume count, the highest volume number in the library is the series size:
        // having volumes 1, 2 and 6 gives "2/6" instead of "2/?".
        val highestIndex = libraryVolumes.mapNotNull { it.index }.maxOrNull()
            ?.let { kotlin.math.ceil(it).toInt() }?.takeIf { it > 0 }
        val knownCount = knownVolumeCount?.takeIf { it > 0 } ?: highestIndex
        val progress = SeriesProgressCalculator.calculate(
            libraryVolumes.map { VolumeState(it.finished, it.started) },
            knownCount,
            storyComplete
        )
        val total = when {
            knownCount != null -> maxOf(knownCount, libraryVolumes.size)
            storyComplete -> libraryVolumes.size
            else -> null
        }
        return SeriesPlaylistStats(
            inTag = libraryVolumes.count { it.bookId in inTagBookIds },
            finished = progress.finishedVolumes,
            total = total,
            status = progress.status
        )
    }

    /** "2/?" for the Finished view, "6 of 7" style numbers for every other tag. */
    fun headerNumbers(stats: SeriesPlaylistStats, finishedView: Boolean): Pair<Int, String> =
        if (finishedView) stats.finished to (stats.total?.toString() ?: "?")
        else stats.inTag to (stats.total?.toString() ?: "?")
}

// ---------------------------------------------------------------- read page gate

/**
 * Decides when a position counts as read: it must have been visible for at least the dwell time.
 * A position is confirmed when the reader leaves it (or stays on it long enough, or on [flush]).
 * Fast flipping through a book therefore confirms nothing. State is memory only and may only lose
 * the single position currently on screen; confirmed positions are stored by the caller at once.
 */
class ReadPageGate(private val minDwellMs: () -> Long) {
    private class State(var key: String, var since: Long, var confirmed: Boolean)

    private val states = HashMap<String, State>()

    @Synchronized
    fun onPosition(bookId: String, key: String, nowMs: Long): List<String> {
        val st = states[bookId]
        if (st == null) {
            states[bookId] = State(key, nowMs, false)
            return emptyList()
        }
        if (st.key == key) {
            if (!st.confirmed && nowMs - st.since >= minDwellMs()) {
                st.confirmed = true
                return listOf(key)
            }
            return emptyList()
        }
        val result = if (!st.confirmed && nowMs - st.since >= minDwellMs()) listOf(st.key) else emptyList()
        st.key = key
        st.since = nowMs
        st.confirmed = false
        return result
    }

    /** Call when the reader pauses or closes: confirms the visible position if it was long enough. */
    @Synchronized
    fun flush(bookId: String, nowMs: Long): List<String> {
        val st = states[bookId] ?: return emptyList()
        if (!st.confirmed && nowMs - st.since >= minDwellMs()) {
            st.confirmed = true
            return listOf(st.key)
        }
        return emptyList()
    }

    @Synchronized
    fun reset(bookId: String) {
        states.remove(bookId)
    }

    companion object {
        const val DEFAULT_MIN_DWELL_MS = 4_000L
        fun pdfKey(page: Int): String = "p:$page"
        fun epubKey(chapterIndex: Int, blockIndex: Int): String = "c$chapterIndex:b$blockIndex"
    }
}

// ---------------------------------------------------------------- page layout change

object PageRemap {
    /**
     * Converts read pages ("p:<n>") from a layout with [oldTotal] pages to one with [newTotal] pages
     * (font size or screen changed). A new page counts as read when its middle lies on an old read page.
     */
    fun remap(oldKeys: Collection<String>, oldTotal: Int, newTotal: Int): Set<String> {
        if (oldTotal <= 0 || newTotal <= 0 || oldTotal == newTotal) return oldKeys.toSet()
        val oldRead = oldKeys.mapNotNull { it.removePrefix("p:").toIntOrNull()?.takeIf { _ -> it.startsWith("p:") } }.toSet()
        return (0 until newTotal).filter { j ->
            val old = (((j + 0.5) / newTotal) * oldTotal).toInt().coerceIn(0, oldTotal - 1)
            old in oldRead
        }.map { "p:$it" }.toSet()
    }
}
