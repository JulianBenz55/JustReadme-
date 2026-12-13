package com.aryan.reader.paginatedreader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection

/**
 * Geometry of justified (Blocksatz) text.
 *
 * Android draws a justified line by widening every ordinary space by the same amount, but the
 * geometry it reports back (`getBoundingBox`, `getHorizontalPosition`, `getPathForRange`,
 * `getOffsetForPosition`) still describes the *unjustified* line. A touch on a glyph therefore maps to
 * a character a few positions off, a highlight is painted short of the words it covers (ending in the
 * middle of a letter, leaving the last word of a line bare), and the text stored for a highlight is
 * taken from the wrong characters. The error grows with the number of spaces in front of the point.
 *
 * Every function here returns what the original returns, except on a line that is really stretched, where
 * the stretch is added back. The stretch is measured from the layout itself (width of the box minus the
 * natural right edge of the last visible character), so on a platform whose layout already reports
 * justified geometry the measured stretch is zero and nothing is changed.
 */

private const val MIN_VISIBLE_STRETCH_PX = 0.5f

/** How a justified line is stretched: [extraPerSpace] pixels are added after every U+0020 in it. */
class JustifiedLineSpacing(
    val lineStart: Int,
    val visibleEnd: Int,
    val extraPerSpace: Float,
    val justifiedRight: Float,
)

/** The stretch of [line], or null when the line is drawn at its natural width. */
fun TextLayoutResult.justifiedLineSpacing(line: Int): JustifiedLineSpacing? {
    if (line < 0 || line >= lineCount) return null
    if (layoutInput.layoutDirection != LayoutDirection.Ltr) return null

    val annotated = layoutInput.text
    val raw = annotated.text
    val lineStart = getLineStart(line)
    val lineEnd = getLineEnd(line)
    if (lineEnd <= lineStart || lineEnd > raw.length) return null

    // Alignment and paragraph end come from the paragraph the line sits in: Android never justifies the
    // last line of a paragraph, nor a line that ends in a hard break.
    var align = layoutInput.style.textAlign
    var paragraphEnd = raw.length
    for (range in annotated.paragraphStyles) {
        if (lineStart >= range.start && lineStart < range.end) {
            if (range.item.textAlign != TextAlign.Unspecified) align = range.item.textAlign
            paragraphEnd = minOf(paragraphEnd, range.end)
        } else if (range.start > lineStart) {
            paragraphEnd = minOf(paragraphEnd, range.start)
        }
    }
    if (align != TextAlign.Justify) return null
    if (lineEnd >= paragraphEnd) return null
    if (raw[lineEnd - 1] == '\n') return null

    val visibleEnd = getLineEnd(line, visibleEnd = true)
    if (visibleEnd <= lineStart || visibleEnd > raw.length) return null

    var spaces = 0
    for (i in lineStart until visibleEnd) {
        if (raw[i] == ' ') spaces++
    }
    if (spaces == 0) return null

    val naturalRight = getBoundingBox(visibleEnd - 1).right
    val constraints = layoutInput.constraints
    val justifiedRight =
        if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else size.width.toFloat()
    val extra = justifiedRight - naturalRight
    if (!extra.isFinite() || extra < MIN_VISIBLE_STRETCH_PX) return null

    return JustifiedLineSpacing(
        lineStart = lineStart,
        visibleEnd = visibleEnd,
        extraPerSpace = extra / spaces,
        justifiedRight = justifiedRight,
    )
}

private fun TextLayoutResult.spacesBefore(spacing: JustifiedLineSpacing, offset: Int): Int {
    val raw = layoutInput.text.text
    val end = minOf(offset, spacing.visibleEnd, raw.length)
    var count = 0
    for (i in spacing.lineStart until end) {
        if (raw[i] == ' ') count++
    }
    return count
}

/** Right edge of [line] as drawn: the box width on a justified line, the natural right edge otherwise. */
fun TextLayoutResult.justifiedLineRight(line: Int): Float {
    return justifiedLineSpacing(line)?.justifiedRight ?: getLineRight(line)
}

/** [TextLayoutResult.getBoundingBox] of the character at [offset], where it is actually drawn. */
fun TextLayoutResult.justifiedBoundingBox(offset: Int): Rect {
    val box = getBoundingBox(offset)
    val spacing = justifiedLineSpacing(getLineForOffset(offset)) ?: return box
    val shift = spacing.extraPerSpace * spacesBefore(spacing, offset)
    val ownStretch =
        if (offset < spacing.visibleEnd && layoutInput.text.text[offset] == ' ') spacing.extraPerSpace else 0f
    return Rect(box.left + shift, box.top, box.right + shift + ownStretch, box.bottom)
}

/** [TextLayoutResult.getHorizontalPosition] of the insertion point at [offset], where it is drawn. */
fun TextLayoutResult.justifiedHorizontalPosition(offset: Int): Float {
    val x = getHorizontalPosition(offset, usePrimaryDirection = true)
    val safe = offset.coerceIn(0, layoutInput.text.length)
    if (safe >= layoutInput.text.length) return x
    val spacing = justifiedLineSpacing(getLineForOffset(safe)) ?: return x
    return x + spacing.extraPerSpace * spacesBefore(spacing, safe)
}

/** [TextLayoutResult.getOffsetForPosition] for a point on the text as drawn. */
fun TextLayoutResult.justifiedOffsetForPosition(position: Offset): Int {
    val line = getLineForVerticalPosition(position.y)
    val spacing = justifiedLineSpacing(line) ?: return getOffsetForPosition(position)
    // Same bound the platform uses for a wrapped line: the last reachable offset is before the last
    // character of the line.
    val max = (getLineEnd(line) - 1).coerceAtLeast(spacing.lineStart)
    for (offset in spacing.lineStart until max) {
        val box = justifiedBoundingBox(offset)
        if (position.x < (box.left + box.right) / 2f) return offset
    }
    return max
}

/** [TextLayoutResult.getPathForRange], following the drawn glyphs of justified lines. */
fun TextLayoutResult.justifiedPathForRange(start: Int, end: Int): Path {
    val length = layoutInput.text.length
    val safeStart = start.coerceIn(0, length)
    val safeEnd = end.coerceIn(safeStart, length)
    if (safeStart >= safeEnd) return getPathForRange(safeStart, safeEnd)

    val startLine = getLineForOffset(safeStart)
    val endLine = getLineForOffset((safeEnd - 1).coerceAtLeast(safeStart))
    var anyJustified = false
    for (line in startLine..endLine) {
        if (justifiedLineSpacing(line) != null) {
            anyJustified = true
            break
        }
    }
    if (!anyJustified) return getPathForRange(safeStart, safeEnd)

    val path = Path()
    for (line in startLine..endLine) {
        val segmentStart = maxOf(safeStart, getLineStart(line))
        val segmentEnd = minOf(safeEnd, getLineEnd(line))
        if (segmentEnd <= segmentStart) continue
        val spacing = justifiedLineSpacing(line)
        if (spacing == null) {
            path.addPath(getPathForRange(segmentStart, segmentEnd))
            continue
        }
        val visibleSegmentEnd = minOf(segmentEnd, spacing.visibleEnd)
        if (visibleSegmentEnd <= segmentStart) continue
        val left = justifiedBoundingBox(segmentStart).left
        val right = justifiedBoundingBox(visibleSegmentEnd - 1).right
        if (right > left) {
            path.addRect(Rect(left, getLineTop(line), right, getLineBottom(line)))
        }
    }
    return path
}
