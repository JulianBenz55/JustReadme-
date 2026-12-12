package com.aryan.reader.notebook

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aryan.reader.R
import com.aryan.reader.ThemedBookCover
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.shared.ui.bounceClick
import com.aryan.reader.shared.ui.luneGlassEdge
import com.aryan.reader.shared.ui.luneGlassFill
import com.aryan.reader.shared.ui.luneIsDark

@StringRes
internal fun notebookColorNameRes(id: String?): Int = when (id) {
    "yellow" -> R.string.notebook_color_yellow
    "green" -> R.string.notebook_color_green
    "blue" -> R.string.notebook_color_blue
    "red" -> R.string.notebook_color_red
    "purple" -> R.string.notebook_color_purple
    "orange" -> R.string.notebook_color_orange
    "cyan" -> R.string.notebook_color_cyan
    "magenta" -> R.string.notebook_color_magenta
    "lime" -> R.string.notebook_color_lime
    "pink" -> R.string.notebook_color_pink
    "teal" -> R.string.notebook_color_teal
    "indigo" -> R.string.notebook_color_indigo
    "black" -> R.string.notebook_color_black
    "white" -> R.string.notebook_color_white
    else -> R.string.notebook_color_custom
}

/** Highlight colour as a Compose colour (opaque). */
internal fun notebookColor(rgb: Int): Color = Color(0xFF000000.toInt() or rgb)

/**
 * The edge colour of a card: the highlight colour, pulled slightly towards the theme's primary so a
 * pure yellow or red does not shout against the glass surface.
 */
@Composable
internal fun tonalStripeColor(rgb: Int): Color {
    val scheme = MaterialTheme.colorScheme
    val base = notebookColor(rgb)
    val toned = lerp(base, scheme.primary, 0.14f)
    // On a dark surface very dark highlight colours (black) would disappear: lift them.
    return if (luneIsDark()) lerp(toned, Color.White, 0.12f) else lerp(toned, Color.Black, 0.04f)
}

/**
 * On E-Ink the colour of a highlight is not visible, so the stripe becomes a line pattern:
 * solid, dashed, dotted, dash-dot. [index] is the position of the colour among those in use.
 */
internal fun Modifier.stripePattern(color: Color, eInk: Boolean, index: Int): Modifier =
    drawBehind {
        val width = size.width
        val x = width / 2f
        if (!eInk) {
            drawRect(color)
            return@drawBehind
        }
        val on = 10.dp.toPx()
        val off = 6.dp.toPx()
        val dot = 2.dp.toPx()
        val pattern = when (index % 4) {
            0 -> null
            1 -> PathEffect.dashPathEffect(floatArrayOf(on, off), 0f)
            2 -> PathEffect.dashPathEffect(floatArrayOf(dot, off), 0f)
            else -> PathEffect.dashPathEffect(floatArrayOf(on, off, dot, off), 0f)
        }
        drawLine(
            color = color,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = width,
            cap = StrokeCap.Butt,
            pathEffect = pattern,
        )
    }

/** The small swatch in a colour chip: a dot, or the stripe pattern on E-Ink. */
@Composable
internal fun ColorSwatch(rgb: Int, eInk: Boolean, patternIndex: Int, modifier: Modifier = Modifier) {
    if (eInk) {
        Box(
            modifier
                .width(6.dp)
                .height(16.dp)
                .stripePattern(MaterialTheme.colorScheme.onSurface, true, patternIndex),
        )
    } else {
        Box(
            modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(notebookColor(rgb)),
        )
    }
}

/**
 * Lune-style card: frosted glass fill, a hairline light edge, springy press feedback, and a 4 dp
 * stripe on the left edge in the highlight colour.
 */
@Composable
internal fun LuneCard(
    stripeColor: Color,
    eInk: Boolean,
    patternIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .bounceClick(scaleDown = 0.975f)
            .clip(shape)
            .background(if (eInk) MaterialTheme.colorScheme.surface else luneGlassFill())
            .luneGlassEdge(shape)
            .clickable(onClick = onClick)
            .height(IntrinsicSize.Min),
    ) {
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .stripePattern(stripeColor, eInk, patternIndex),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
        ) { content() }
    }
}

/** The content of one notebook card. */
@Composable
internal fun NotebookEntryContent(entry: NotebookEntry, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    if (entry.text.isNotBlank()) {
        Text(
            text = "“${entry.text}”",
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = FontFamily.Serif,
                lineHeight = 26.sp,
            ),
            color = scheme.onSurface,
            maxLines = 7,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (entry.hasNote) {
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.surfaceContainerHighest.copy(alpha = 0.7f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                Icons.Filled.NoteLines,
                contentDescription = stringResource(R.string.notebook_note_label),
                tint = scheme.tertiary,
                modifier = Modifier.size(16.dp).padding(top = 2.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = entry.note.orEmpty(),
                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                color = scheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    LocationPill(entry, onOpen)
}

/** "Dune · Frank Herbert · Ch. 5 · p. 3": the marked spot that opens the book exactly there. */
@Composable
private fun LocationPill(entry: NotebookEntry, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val chapter = stringResource(R.string.notebook_chapter, entry.chapterIndex + 1)
    val page = entry.pageInChapter?.let { stringResource(R.string.notebook_page, it) }
    val label = listOfNotNull(entry.bookTitle, entry.author, chapter, page).joinToString(" · ")
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(50),
        color = scheme.secondaryContainer.copy(alpha = 0.75f),
        contentColor = scheme.onSecondaryContainer,
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Filled.OpenInNew,
                contentDescription = stringResource(R.string.notebook_open_in_book),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** One row of the book filter sheet. */
@Composable
internal fun BookFilterRow(
    option: NotebookBookOption?,
    book: RecentFileItem?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (book != null) {
            Box(
                Modifier
                    .width(34.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(5.dp)),
            ) {
                ThemedBookCover(item = book, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = option?.title ?: stringResource(R.string.notebook_all_books),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            option?.author?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (option != null) {
            Text(
                text = option.count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** Highlights and books with highlights, counted cheaply from the stored JSON (no full parse). */
fun notebookCounts(books: List<RecentFileItem>): Pair<Int, Int> {
    var highlights = 0
    var withHighlights = 0
    books.distinctBy { it.bookId }.forEach { book ->
        if (book.isDeleted) return@forEach
        val json = book.highlightsJson
        if (json.isNullOrBlank()) return@forEach
        val count = runCatching { org.json.JSONArray(json).length() }.getOrDefault(0)
        if (count > 0) {
            highlights += count
            withHighlights++
        }
    }
    return highlights to withHighlights
}

/** The single entry in the shelves: opens the notebook. */
@Composable
fun NotebookShelfCard(
    highlights: Int,
    books: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val eInk = com.aryan.reader.shared.EInkMode.enabled
    Row(
        modifier = modifier
            .fillMaxWidth()
            .bounceClick(scaleDown = 0.97f)
            .clip(shape)
            .background(if (eInk) scheme.surface else luneGlassFill())
            .luneGlassEdge(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.FormatQuote,
                contentDescription = null,
                tint = scheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.notebook_shelf_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (highlights > 0) {
                    androidx.compose.ui.res.pluralStringResource(R.plurals.notebook_highlight_count, highlights, highlights) +
                        " · " +
                        androidx.compose.ui.res.pluralStringResource(R.plurals.notebook_book_count, books, books)
                } else {
                    stringResource(R.string.notebook_shelf_empty)
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
        )
    }
}
