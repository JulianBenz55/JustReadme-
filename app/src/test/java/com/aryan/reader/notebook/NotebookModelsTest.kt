package com.aryan.reader.notebook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotebookModelsTest {
    private fun entry(
        id: String,
        book: String,
        title: String,
        text: String,
        rgb: Int = 0xFBC02D,
        note: String? = null,
        chapter: Int = 0,
        opened: Long = 0L,
        sortKey: Long = 0L,
    ) = NotebookEntry(
        bookId = book, bookTitle = title, author = "Author $book", highlightId = id, text = text, note = note,
        rgb = rgb, namedColorId = if (rgb == 0xFBC02D) "yellow" else null, chapterIndex = chapter,
        pageInChapter = null, cfi = null, blockIndex = null, charOffset = null,
        bookLastOpened = opened, sortKey = sortKey,
    )

    private val entries = listOf(
        entry("1", "b", "Dune", "Fear is the mind-killer", note = "key idea", sortKey = 20),
        entry("2", "b", "Dune", "The spice must flow", rgb = 0x388E3C, sortKey = 10),
        entry("3", "a", "Emma", "Vanity working on a weak head", opened = 99),
    )

    @Test
    fun `by book orders titles then position`() {
        val result = filterNotebook(entries, NotebookFilter(), NotebookSort.BY_BOOK)
        assertEquals(listOf("Dune", "Dune", "Emma"), result.map { it.bookTitle })
        assertEquals(listOf("2", "1"), result.filter { it.bookId == "b" }.map { it.highlightId })
    }

    @Test
    fun `recently read puts the newest book first`() {
        val result = filterNotebook(entries, NotebookFilter(), NotebookSort.RECENTLY_READ)
        assertEquals("Emma", result.first().bookTitle)
    }

    @Test
    fun `filters combine`() {
        val byBook = filterNotebook(entries, NotebookFilter(bookIds = setOf("b")), NotebookSort.BY_BOOK)
        assertEquals(2, byBook.size)
        val byColor = filterNotebook(entries, NotebookFilter(colors = setOf(0x388E3C)), NotebookSort.BY_BOOK)
        assertEquals(listOf("2"), byColor.map { it.highlightId })
        val withNote = filterNotebook(entries, NotebookFilter(onlyWithNote = true), NotebookSort.BY_BOOK)
        assertEquals(listOf("1"), withNote.map { it.highlightId })
        val search = filterNotebook(entries, NotebookFilter(query = "KEY IDEA"), NotebookSort.BY_BOOK)
        assertEquals(listOf("1"), search.map { it.highlightId })
    }

    @Test
    fun `options count what exists`() {
        assertEquals(listOf("b" to 2, "a" to 1), notebookBookOptions(entries).map { it.bookId to it.count })
        assertEquals(2, notebookColorOptions(entries).size)
    }

    @Test
    fun `markdown groups by book and escapes markup`() {
        val labels = NotebookMarkdownLabels(
            title = "My notebook",
            summary = { h, b -> "$h highlights from $b books" },
            chapter = { "Chapter $it" },
            page = { "Page $it" },
            note = "Note",
            colorName = { it.namedColorId },
        )
        val markdown = renderNotebookMarkdown(
            filterNotebook(entries, NotebookFilter(), NotebookSort.BY_BOOK),
            labels,
        )
        assertTrue(markdown.startsWith("# My notebook"))
        assertTrue("3 highlights from 2 books" in markdown)
        assertEquals(2, Regex("(?m)^## ").findAll(markdown).count())
        assertTrue("> Fear is the mind-killer" in markdown)
        assertTrue("**Note:** key idea" in markdown)
        assertEquals("", renderNotebookMarkdown(emptyList(), labels))
    }
}
