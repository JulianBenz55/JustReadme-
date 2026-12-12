package com.aryan.reader.notebook

import com.aryan.reader.FileType
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.shared.EpubAnnotationSerializer
import com.aryan.reader.shared.HighlightColor
import com.aryan.reader.shared.UserHighlight
import com.aryan.reader.shared.legacyEpubHighlightColorOrNull

/*
 * Notebook: every highlight and note of every book as one flat list.
 *
 * Everything in this file is plain Kotlin without Android or Compose types, so the filtering,
 * ordering and Markdown export can be unit-tested on the JVM.
 *
 * Sources: EPUB-style highlights (JSON on the library row) and PDF highlights (one sidecar file per
 * book, see PdfHighlightRepository). Highlights carry no creation time, so there is no
 * time filter; the list orders by book (title or last opened) and by position inside the book.
 */

/** One highlight, with the book it belongs to and everything needed to open the book at that spot. */
data class NotebookEntry(
    val bookId: String,
    val bookTitle: String,
    val author: String?,
    val highlightId: String,
    val text: String,
    val note: String?,
    /** Highlight colour as opaque RGB (alpha stripped), the key for colour filtering and stripes. */
    val rgb: Int,
    /** Id of the named palette colour (`yellow`, `green`, ...) or null for a custom colour. */
    val namedColorId: String?,
    val chapterIndex: Int,
    /** 1-based page inside the chapter when the highlight stored one. */
    val pageInChapter: Int?,
    val cfi: String?,
    val blockIndex: Int?,
    val charOffset: Int?,
    /** Last-opened time of the book, used by the "recently read" ordering. */
    val bookLastOpened: Long,
    /** Position inside the book, only used to order entries of the same book. */
    val sortKey: Long,
    /** PDF highlight: [chapterIndex] is then the 0-based page. */
    val isPdf: Boolean = false,
) {
    /** Stable list key. */
    val key: String get() = "$bookId:$highlightId"
    val hasNote: Boolean get() = !note.isNullOrBlank()
}

data class NotebookBookOption(val bookId: String, val title: String, val author: String?, val count: Int)

data class NotebookColorOption(val rgb: Int, val namedColorId: String?, val count: Int)

enum class NotebookSort { BY_BOOK, RECENTLY_READ }

data class NotebookFilter(
    val query: String = "",
    /** Empty = all books. */
    val bookIds: Set<String> = emptySet(),
    /** Empty = all colours; values are [NotebookEntry.rgb]. */
    val colors: Set<Int> = emptySet(),
    val onlyWithNote: Boolean = false,
)

private const val RGB_MASK = 0x00FFFFFF

/** One stored PDF highlight, reduced to what the notebook shows. */
data class PdfNotebookHighlight(
    val id: String,
    val pageIndex: Int,
    val start: Int,
    val text: String,
    val note: String?,
    val argb: Int,
)

/** Everything the notebook is built from. [books] carry their highlight JSON. */
data class NotebookData(
    val books: List<RecentFileItem>,
    val pdfHighlights: Map<String, List<PdfNotebookHighlight>> = emptyMap(),
)

/** Entries of all [books], unsorted. Transient playback bands and empty highlights are skipped. */
fun buildNotebookEntries(
    books: List<RecentFileItem>,
    pdfHighlights: Map<String, List<PdfNotebookHighlight>> = emptyMap(),
): List<NotebookEntry> {
    val result = ArrayList<NotebookEntry>()
    for (book in books) {
        if (book.isDeleted || book.type == FileType.AUDIOBOOK) continue
        val title = book.title?.takeIf { it.isNotBlank() } ?: book.displayName
        pdfHighlights[book.bookId].orEmpty().forEach { highlight ->
            toPdfEntry(book, title, highlight)?.let(result::add)
        }
        val json = book.highlightsJson
        if (json.isNullOrBlank()) continue
        val highlights = EpubAnnotationSerializer.parseHighlightsJson(json)
        highlights.forEach { highlight ->
            toEntry(book, title, highlight)?.let(result::add)
        }
    }
    return result
}

private fun toEntry(book: RecentFileItem, title: String, highlight: UserHighlight): NotebookEntry? {
    if (highlight.isTransientPlaybackBand) return null
    val text = highlight.text.trim()
    val note = highlight.note?.trim()?.takeIf { it.isNotEmpty() }
    if (text.isEmpty() && note == null) return null
    val argb = highlight.effectiveArgb
    val named: HighlightColor? = legacyEpubHighlightColorOrNull(argb)
    val locator = highlight.locator
    val chapter = locator.chapterIndex ?: highlight.chapterIndex
    val block = locator.blockIndex
    val offset = locator.charOffset ?: locator.startOffset
    return NotebookEntry(
        bookId = book.bookId,
        bookTitle = title,
        author = book.author?.takeIf { it.isNotBlank() },
        highlightId = highlight.id,
        text = text,
        note = note,
        rgb = argb and RGB_MASK,
        namedColorId = named?.id,
        chapterIndex = chapter,
        pageInChapter = locator.pageIndex?.plus(1),
        cfi = highlight.cfi.takeIf { it.isNotBlank() },
        blockIndex = block,
        charOffset = offset,
        bookLastOpened = book.timestamp,
        sortKey = chapter.toLong().coerceAtLeast(0L) * 1_000_000_000L +
            (block ?: 0).toLong().coerceIn(0L, 99_999L) * 10_000L +
            (offset ?: 0).toLong().coerceIn(0L, 9_999L),
    )
}

private fun toPdfEntry(book: RecentFileItem, title: String, highlight: PdfNotebookHighlight): NotebookEntry? {
    val text = highlight.text.trim()
    val note = highlight.note?.trim()?.takeIf { it.isNotEmpty() }
    if (text.isEmpty() && note == null) return null
    return NotebookEntry(
        bookId = book.bookId,
        bookTitle = title,
        author = book.author?.takeIf { it.isNotBlank() },
        highlightId = highlight.id,
        text = text,
        note = note,
        rgb = highlight.argb and RGB_MASK,
        namedColorId = legacyEpubHighlightColorOrNull(highlight.argb)?.id,
        chapterIndex = highlight.pageIndex,
        pageInChapter = null,
        cfi = null,
        blockIndex = null,
        charOffset = highlight.start,
        bookLastOpened = book.timestamp,
        sortKey = highlight.pageIndex.toLong() * 1_000_000_000L + highlight.start.coerceAtLeast(0),
        isPdf = true,
    )
}

/** Highlights and books with highlights. */
fun notebookCounts(data: NotebookData): Pair<Int, Int> {
    val entries = buildNotebookEntries(data.books, data.pdfHighlights)
    return entries.size to entries.distinctBy { it.bookId }.size
}

/** Applies [filter] and orders the result. */
fun filterNotebook(entries: List<NotebookEntry>, filter: NotebookFilter, sort: NotebookSort): List<NotebookEntry> {
    val query = filter.query.trim()
    val matching = entries.filter { entry ->
        (filter.bookIds.isEmpty() || entry.bookId in filter.bookIds) &&
            (filter.colors.isEmpty() || entry.rgb in filter.colors) &&
            (!filter.onlyWithNote || entry.hasNote) &&
            (query.isEmpty() || entry.matches(query))
    }
    val bookOrder: Comparator<NotebookEntry> = when (sort) {
        NotebookSort.BY_BOOK -> compareBy<NotebookEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.bookTitle }
        NotebookSort.RECENTLY_READ -> compareByDescending<NotebookEntry> { it.bookLastOpened }
    }
    return matching.sortedWith(bookOrder.thenBy { it.bookId }.thenBy { it.sortKey }.thenBy { it.highlightId })
}

private fun NotebookEntry.matches(query: String): Boolean =
    text.contains(query, ignoreCase = true) ||
        note?.contains(query, ignoreCase = true) == true ||
        bookTitle.contains(query, ignoreCase = true) ||
        author?.contains(query, ignoreCase = true) == true

/** Books that have highlights, most highlights first; counts ignore the book filter itself. */
fun notebookBookOptions(entries: List<NotebookEntry>): List<NotebookBookOption> =
    entries.groupBy { it.bookId }
        .map { (id, list) ->
            val first = list.first()
            NotebookBookOption(id, first.bookTitle, first.author, list.size)
        }
        .sortedWith(compareByDescending<NotebookBookOption> { it.count }.thenBy { it.title.lowercase() })

/** Colours that actually occur, ordered by the palette first and then by frequency. */
fun notebookColorOptions(entries: List<NotebookEntry>): List<NotebookColorOption> {
    val paletteOrder = HighlightColor.entries.map { it.id }
    return entries.groupBy { it.rgb }
        .map { (rgb, list) -> NotebookColorOption(rgb, list.first().namedColorId, list.size) }
        .sortedWith(
            compareBy<NotebookColorOption> { option ->
                option.namedColorId?.let(paletteOrder::indexOf)?.takeIf { it >= 0 } ?: Int.MAX_VALUE
            }.thenByDescending { it.count },
        )
}

/** Texts used by [renderNotebookMarkdown]; the screen passes translated strings. */
data class NotebookMarkdownLabels(
    val title: String,
    val summary: (highlights: Int, books: Int) -> String,
    val chapter: (Int) -> String,
    val page: (Int) -> String,
    val note: String,
    val colorName: (NotebookEntry) -> String?,
)

/**
 * Markdown for [entries] in the given order: one heading per book (consecutive entries of a book are
 * grouped), a blockquote per highlight and the note below it.
 */
fun renderNotebookMarkdown(entries: List<NotebookEntry>, labels: NotebookMarkdownLabels): String {
    if (entries.isEmpty()) return ""
    val books = entries.map { it.bookId }.distinct().size
    return buildString {
        appendLine("# ${labels.title.markdownInline()}")
        appendLine()
        appendLine("_${labels.summary(entries.size, books).markdownInline()}_")
        var currentBook: String? = null
        entries.forEach { entry ->
            if (entry.bookId != currentBook) {
                currentBook = entry.bookId
                appendLine()
                appendLine("## ${entry.bookTitle.markdownInline()}")
                entry.author?.let {
                    appendLine()
                    appendLine("*${it.markdownInline()}*")
                }
            }
            appendLine()
            if (entry.text.isNotBlank()) {
                entry.text.lines().forEach { line -> appendLine("> ${line.trimEnd()}") }
                appendLine(">")
            }
            val location = buildList {
                add(if (entry.isPdf) labels.page(entry.chapterIndex + 1) else labels.chapter(entry.chapterIndex + 1))
                entry.pageInChapter?.let { add(labels.page(it)) }
                labels.colorName(entry)?.let(::add)
            }.joinToString(" · ")
            appendLine("> — $location")
            entry.note?.let { note ->
                appendLine()
                appendLine("**${labels.note}:** ${note.lines().joinToString("  \n") { it.trimEnd() }}")
            }
        }
    }.trimEnd() + "\n"
}

private fun String.markdownInline(): String =
    replace("\\", "\\\\").replace("*", "\\*").replace("_", "\\_").replace("`", "\\`").replace("\n", " ")

/** File-system friendly stem for an exported file. */
fun notebookExportFileName(): String = "notebook-quotes.md"
