package com.aryan.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aryan.reader.data.RecentFileItem
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import java.util.Locale
import kotlin.math.roundToInt

private const val SERIES_PREFIX = "series:"

private class RankedEntry(
    val key: String,
    val title: String,
    val rating: Double,
    val detail: String,
    val manual: Boolean = false,
    val covers: List<String> = emptyList(),
)

private fun currentReview(key: String) =
    BookReviewStore.reviews[key].orEmpty().filter { it.rating > 0 }.maxByOrNull { it.updatedAt }

private fun rankedBooks(books: List<RecentFileItem>) = books.mapNotNull { book ->
    val review = currentReview(book.bookId) ?: return@mapNotNull null
    RankedEntry(book.bookId, book.title ?: book.displayName, review.rating.toDouble(), book.seriesName.orEmpty(), covers = listOfNotNull(book.coverImagePath))
}

/** Average of the rated volumes only; an own series rating overrides it. */
private fun rankedSeries(books: List<RecentFileItem>) = books
    .filter { !it.seriesName.isNullOrBlank() }
    .groupBy { it.seriesName!!.trim() }
    .mapNotNull { (name, volumes) ->
        val ratings = volumes.mapNotNull { currentReview(it.bookId)?.rating }
        val own = currentReview(SERIES_PREFIX + name)?.rating
        val value = own?.toDouble() ?: ratings.takeIf { it.isNotEmpty() }?.average() ?: return@mapNotNull null
        RankedEntry(SERIES_PREFIX + name, name, value, "${ratings.size}/${volumes.size} Bänden bewertet", own != null,
            volumes.sortedBy { it.seriesIndex ?: Double.MAX_VALUE }.mapNotNull { it.coverImagePath }.take(3))
    }

private val Gold = com.aryan.reader.designsystem.VellumColors.Rating

@Composable
internal fun TagCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = { Icon(Icons.Default.ChevronRight, null) },
    details: @Composable ColumnScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, com.aryan.reader.designsystem.VellumMotion.bouncy(), label = "press")
    Surface(
        onClick = onClick,
        interactionSource = source,
        shape = com.aryan.reader.designsystem.VellumShapes.Large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).background(tint.copy(alpha = 0.16f), CircleShape), Alignment.Center) {
                Icon(icon, null, tint = tint)
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                details()
            }
            trailing()
        }
    }
}

@Composable
private fun Pill(text: String) {
    Surface(shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), color = Color.Transparent) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RatingsEntry(books: List<RecentFileItem>) {
    var open by rememberSaveable { mutableStateOf(false) }
    val rated = rankedBooks(books)
    TagCard(Icons.Default.Star, Gold, "Bewertungen", onClick = { open = true }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val average = if (rated.isEmpty()) "–" else "%.1f".format(Locale.GERMANY, rated.map { it.rating }.average())
            Pill("★ $average Schnitt")
            Pill("${rated.size} Bücher")
            Pill("${rankedSeries(books).size} Reihen")
        }
    }
    if (open) RatingsDialog(books) { open = false }
}

@Composable
private fun Covers(paths: List<String>) {
    var fanned by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { fanned = true }
    val spread by animateFloatAsState(if (fanned) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 200f), label = "fan")
    Box(Modifier.width(if (paths.size > 1) 104.dp else 72.dp).height(108.dp)) {
        val shown = paths.ifEmpty { listOf("") }
        shown.indices.reversed().forEach { i ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(72.dp, 108.dp).graphicsLayer {
                    translationX = 16.dp.toPx() * i * spread
                    rotationZ = 4f * i * spread
                },
            ) {
                if (shown[i].isEmpty()) Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Star, null) }
                else AsyncImage(File(shown[i]), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
private fun RankCard(rank: Int, entry: RankedEntry, modifier: Modifier) {
    val context = LocalContext.current
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Covers(entry.covers)
            Column(Modifier.weight(1f)) {
                Text("#$rank", color = if (rank <= 3) Gold else MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.labelLarge)
                Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "%.1f ★".format(Locale.GERMANY, entry.rating) + (if (entry.detail.isBlank()) "" else " · ${entry.detail}"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row {
                    (1..5).forEach { n ->
                        val filled = n <= entry.rating.roundToInt()
                        val pop by animateFloatAsState(if (filled) 1f else 0.8f, spring(dampingRatio = 0.35f), label = "star")
                        val color by animateColorAsState(if (filled) Gold else MaterialTheme.colorScheme.outlineVariant, label = "color")
                        Icon(
                            Icons.Default.Star, "$n Sterne", tint = color,
                            modifier = Modifier.size(32.dp).clip(CircleShape).clickable {
                                val old = currentReview(entry.key)
                                BookReviewStore.save(context, entry.key, old?.id, n, old?.text.orEmpty())
                            }.padding(3.dp).graphicsLayer { scaleX = pop; scaleY = pop },
                        )
                    }
                }
                if (entry.manual) AssistChip(
                    onClick = {
                        BookReviewStore.reviews[entry.key].orEmpty().forEach { BookReviewStore.delete(context, entry.key, it.id) }
                    },
                    label = { Text("Zurück zum Durchschnitt") },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RatingsDialog(books: List<RecentFileItem>, onClose: () -> Unit) {
    var series by rememberSaveable { mutableStateOf(false) }
    var stars by rememberSaveable { mutableStateOf(0) }
    var bestFirst by rememberSaveable { mutableStateOf(true) }
    val all = if (series) rankedSeries(books) else rankedBooks(books)
    val sorted = all.filter { stars == 0 || it.rating.roundToInt() == stars }
        .sortedWith(compareBy<RankedEntry> { if (bestFirst) -it.rating else it.rating }.thenBy { it.title.lowercase() })

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ranking", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                    TextButton({ bestFirst = !bestFirst }) { Text(if (bestFirst) "Beste ↓" else "Schlechteste ↑") }
                    FilledTonalIconButton(onClose) { Icon(Icons.Default.Close, "Schließen") }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Bücher", "Reihen").forEachIndexed { i, label ->
                        SegmentedButton(series == (i == 1), { series = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 5, 4, 3, 2, 1).forEach { n ->
                        val count = all.count { n == 0 || it.rating.roundToInt() == n }
                        FilterChip(stars == n, { stars = n }, { Text((if (n == 0) "Alle" else "$n ★") + "  $count") })
                    }
                }
                if (sorted.isEmpty()) Text("Keine Bewertungen für diesen Filter.", Modifier.padding(top = 16.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(sorted, key = { _, e -> e.key }) { index, entry ->
                        RankCard(index + 1, entry, Modifier.animateItem())
                    }
                }
            }
        }
    }
}

/** Stars for a whole series: average of the rated volumes, or the own series rating. Hidden while unrated. */
@Composable
internal fun SeriesStars(name: String, volumes: List<RecentFileItem>, modifier: Modifier = Modifier) {
    val key = volumes.firstNotNullOfOrNull { it.seriesName?.trim()?.takeIf(String::isNotEmpty) } ?: name
    val ratings = volumes.mapNotNull { currentReview(it.bookId)?.rating }
    val value = currentReview(SERIES_PREFIX + key)?.rating?.toDouble()
        ?: ratings.takeIf { it.isNotEmpty() }?.average() ?: return
    val shown by animateFloatAsState(value.toFloat(), spring(stiffness = 120f), label = "seriesStars")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        (0..4).forEach { i ->
            // Partial fill, so that 3.5 really shows three and a half stars.
            Box(Modifier.size(18.dp)) {
                Icon(Icons.Default.Star, null, Modifier.fillMaxSize(), MaterialTheme.colorScheme.outlineVariant)
                Icon(
                    Icons.Default.Star, null,
                    Modifier.fillMaxSize().drawWithContent {
                        clipRect(right = size.width * (shown - i).coerceIn(0f, 1f)) { this@drawWithContent.drawContent() }
                    },
                    Gold,
                )
            }
        }
    }
}

internal fun bookStars(bookId: String): Int? = currentReview(bookId)?.rating

/** Small "★ 4" badge for covers; bottom left, because the finished check sits bottom right. */
@Composable
internal fun StarBadge(bookId: String, modifier: Modifier = Modifier) {
    val stars = bookStars(bookId) ?: return
    Row(
        modifier.padding(3.dp).background(Color.Black.copy(alpha = 0.72f), CircleShape).padding(horizontal = 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Star, "$stars Sterne", Modifier.size(11.dp), Gold)
        Text("$stars", Modifier.padding(start = 2.dp), Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

/** Series rating as shown in the app: own rating first, else the average of the rated volumes. */
internal fun seriesStarValue(name: String, volumes: List<RecentFileItem>): Double? {
    val key = volumes.firstNotNullOfOrNull { it.seriesName?.trim()?.takeIf(String::isNotEmpty) } ?: name
    return currentReview(SERIES_PREFIX + key)?.rating?.toDouble()
        ?: volumes.mapNotNull { currentReview(it.bookId)?.rating }.takeIf { it.isNotEmpty() }?.average()
}
