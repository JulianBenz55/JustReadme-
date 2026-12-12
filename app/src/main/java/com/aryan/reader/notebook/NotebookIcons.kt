@file:Suppress("ObjectPropertyName", "unused")

package com.aryan.reader.notebook

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/*
 * The app ships a trimmed icon set (no icon library dependency), so the few extra glyphs of the
 * notebook and the end-of-book screen are declared here as raw Material path data, like
 * VellumMenuIcons in the shared module.
 */

/** Star outline (unrated star). */
val Icons.Filled.StarOutline: ImageVector
    get() = NotebookIconSet.starOutline

/** Opening quotation block. */
val Icons.Filled.FormatQuote: ImageVector
    get() = NotebookIconSet.formatQuote

/** Lines of text: a note. */
val Icons.Filled.NoteLines: ImageVector
    get() = NotebookIconSet.noteLines

private object NotebookIconSet {
    val starOutline: ImageVector by lazy {
        icon(
            "StarOutline",
            "M22,9.24l-7.19,-0.62L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21 12,17.27 18.18,21l-1.63,-7.03L22,9.24zM12,15.4l-3.76,2.27 1,-4.28 -3.32,-2.88 4.38,-0.38L12,6.1l1.71,4.04 4.38,0.38 -3.32,2.88 1,4.28L12,15.4z",
        )
    }

    val formatQuote: ImageVector by lazy {
        icon("FormatQuote", "M6,17h3l2,-4V7H5v6h3zM14,17h3l2,-4V7h-6v6h3z")
    }

    val noteLines: ImageVector by lazy {
        icon("NoteLines", "M3,18h12v-2H3v2zM3,6v2h18V6H3zM3,13h18v-2H3v2z")
    }

    private fun icon(name: String, path: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24f.dp,
            defaultHeight = 24f.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                fill = SolidColor(Color.Black),
            )
        }.build()
}
