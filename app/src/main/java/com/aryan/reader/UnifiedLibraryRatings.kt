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
import com.aryan.reader.designsystem.*
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import com.aryan.reader.R
import androidx.compose.material.icons.automirrored.filled.ArrowBack

private const val SERIES_PREFIX = "series:"

private class RankedEntry(
    val key: String,
    val title: String,
    val rating: Double,
    val detail: String,
    /** Rated volumes and all volumes of a series; shown as text instead of [detail]. */
    val volumeCounts: Pair<Int, Int>? = null,
    val manual: Boolean = false,
    val covers: List<String> = emptyList(),
)

private fun currentReview(key: String) =
    BookReviewStore.reviews[key].orEmpty().filter { it.rating > 0 }.maxByOrNull { it.updatedAt }

private fun rankedBooks(books: List<RecentFileItem>) = books.mapNotNull { book ->
    val review = currentReview(book.bookId) ?: return@mapNotNull null
    RankedEntry(book.bookId, book.title ?: book.displayName, review.rating / 2.0, book.seriesName.orEmpty(), covers = listOfNotNull(book.coverImagePath))
}

/** Average of the rated volumes only; an own series rating overrides it. */
private fun rankedSeries(books: List<RecentFileItem>) = books
    .filter { !it.seriesName.isNullOrBlank() }
    .groupBy { it.seriesName!!.trim() }
    .mapNotNull { (name, volumes) ->
        val ratings = volumes.mapNotNull { currentReview(it.bookId)?.rating?.div(2.0) }
        val own = currentReview(SERIES_PREFIX + name)?.rating?.div(2.0)
        val value = own ?: ratings.takeIf { it.isNotEmpty() }?.average() ?: return@mapNotNull null
        RankedEntry(SERIES_PREFIX + name, name, value, "", ratings.size to volumes.size, own != null,
            volumes.sortedBy { it.seriesIndex ?: Double.MAX_VALUE }.mapNotNull { it.coverImagePath }.take(3))
    }




@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RatingsEntry(books: List<RecentFileItem>) {
    var open by rememberSaveable { mutableStateOf(false) }
    val rated = rankedBooks(books)
    VellumTagCard(StarOutlineIcon, starAccent(), stringResource(R.string.ratings_title), onClick = { open = true }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val average = if (rated.isEmpty()) "–" else "%.1f".format(Locale.getDefault(), rated.map { it.rating }.average())
            VellumPill(stringResource(R.string.ratings_average_pill, average))
            VellumPill(stringResource(R.string.ratings_books_pill, rated.size))
            VellumPill(stringResource(R.string.ratings_series_pill, rankedSeries(books).size))
        }
    }
    if (open) RatingsDialog(books) { open = false }
}


@Composable
private fun RankCard(rank: Int, entry: RankedEntry, modifier: Modifier) {
    val context = LocalContext.current
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            VellumCoverFan(entry.covers)
            Column(Modifier.weight(1f)) {
                Text("#$rank", color = if (rank <= 3) starAccent() else MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.labelLarge)
                Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val detail = entry.volumeCounts?.let { stringResource(R.string.ratings_volumes_rated, it.first, it.second) } ?: entry.detail
                Text(
                    "%.1f ★".format(Locale.getDefault(), entry.rating) + (if (detail.isBlank()) "" else " · $detail"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                VellumStarRow(halfStarsOf(entry.rating.toFloat())) { n ->
                    val old = currentReview(entry.key)
                    BookReviewStore.save(context, entry.key, old?.id, n, old?.text.orEmpty())
                }
                if (entry.manual) AssistChip(
                    onClick = {
                        BookReviewStore.reviews[entry.key].orEmpty().forEach { BookReviewStore.delete(context, entry.key, it.id) }
                    },
                    label = { Text(stringResource(R.string.ratings_back_to_average)) },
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
    val sorted = all.filter { stars == 0 || halfStarsOf(it.rating.toFloat()) == stars }
        .sortedWith(compareBy<RankedEntry> { if (bestFirst) -it.rating else it.rating }.thenBy { it.title.lowercase() })

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The way back is top left, like everywhere else in the app.
                    FilledTonalIconButton(onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.ranobe_back)) }
                    Text(stringResource(R.string.ratings_ranking), Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.headlineMedium)
                    TextButton({ bestFirst = !bestFirst }) { Text(stringResource(if (bestFirst) R.string.ratings_best_first else R.string.ratings_worst_first)) }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(stringResource(R.string.ratings_books), stringResource(R.string.ratings_series)).forEachIndexed { i, label ->
                        SegmentedButton(series == (i == 1), { series = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1).forEach { n ->
                        val count = all.count { n == 0 || halfStarsOf(it.rating.toFloat()) == n }
                        FilterChip(stars == n, { stars = n }, { Text((if (n == 0) stringResource(R.string.ratings_all) else "${formatStars(n)} ★") + "  $count") })
                    }
                }
                if (sorted.isEmpty()) Text(stringResource(R.string.ratings_none_for_filter), Modifier.padding(top = 16.dp))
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
    val ratings = volumes.mapNotNull { currentReview(it.bookId)?.rating?.div(2.0) }
    val value = currentReview(SERIES_PREFIX + key)?.rating?.div(2.0)
        ?: ratings.takeIf { it.isNotEmpty() }?.average() ?: return
    VellumPartialStars(value.toFloat(), modifier)
}

/** A book's rating in stars (0.5 steps). The RanobeDB score is this times two. */
internal fun bookStars(bookId: String): Double? = currentReview(bookId)?.rating?.div(2.0)

/** A book's rating in half stars, 1..10. */
internal fun bookHalfStars(bookId: String): Int? = currentReview(bookId)?.rating

/** Small "★ 4" badge for covers; bottom left, because the finished check sits bottom right. */
@Composable
internal fun StarBadge(bookId: String, modifier: Modifier = Modifier) {
    bookHalfStars(bookId)?.let { VellumStarBadge(it, modifier) }
}

/** Series rating as shown in the app: own rating first, else the average of the rated volumes. */
internal fun seriesStarValue(name: String, volumes: List<RecentFileItem>): Double? {
    val key = volumes.firstNotNullOfOrNull { it.seriesName?.trim()?.takeIf(String::isNotEmpty) } ?: name
    return currentReview(SERIES_PREFIX + key)?.rating?.div(2.0)
        ?: volumes.mapNotNull { currentReview(it.bookId)?.rating?.div(2.0) }.takeIf { it.isNotEmpty() }?.average()
}
