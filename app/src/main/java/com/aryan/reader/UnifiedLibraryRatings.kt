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
import java.util.Locale
import kotlin.math.roundToInt

private const val SERIES_PREFIX = "series:"

private class RankedEntry(
    val key: String,
    val title: String,
    val rating: Double,
    val detail: String,
    val manual: Boolean = false,
)

private fun currentReview(key: String) =
    BookReviewStore.reviews[key].orEmpty().filter { it.rating > 0 }.maxByOrNull { it.updatedAt }

private fun rankedBooks(books: List<RecentFileItem>) = books.mapNotNull { book ->
    val review = currentReview(book.bookId) ?: return@mapNotNull null
    RankedEntry(book.bookId, book.title ?: book.displayName, review.rating.toDouble(), book.seriesName.orEmpty())
}

/** Average of the rated volumes only; an own series rating overrides it. */
private fun rankedSeries(books: List<RecentFileItem>) = books
    .filter { !it.seriesName.isNullOrBlank() }
    .groupBy { it.seriesName!!.trim() }
    .mapNotNull { (name, volumes) ->
        val ratings = volumes.mapNotNull { currentReview(it.bookId)?.rating }
        val own = currentReview(SERIES_PREFIX + name)?.rating
        val value = own?.toDouble() ?: ratings.takeIf { it.isNotEmpty() }?.average() ?: return@mapNotNull null
        RankedEntry(SERIES_PREFIX + name, name, value, "${ratings.size}/${volumes.size} Bänden bewertet", own != null)
    }

@Composable
internal fun RatingsEntry(books: List<RecentFileItem>) {
    var open by rememberSaveable { mutableStateOf(false) }
    val rated = rankedBooks(books)
    Column(Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text("Bewertungen", style = MaterialTheme.typography.titleMedium)
        Text(
            if (rated.isEmpty()) "Noch nichts bewertet" else
                "★ %.1f im Schnitt · %d Bücher · %d Reihen".format(
                    Locale.GERMANY, rated.map { it.rating }.average(), rated.size, rankedSeries(books).size,
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (open) RatingsDialog(books) { open = false }
}

@Composable
private fun RatingsDialog(books: List<RecentFileItem>, onClose: () -> Unit) {
    val context = LocalContext.current
    var series by rememberSaveable { mutableStateOf(false) }
    var stars by rememberSaveable { mutableStateOf(0) }
    var bestFirst by rememberSaveable { mutableStateOf(true) }
    val all = if (series) rankedSeries(books) else rankedBooks(books)
    val sorted = all.filter { stars == 0 || it.rating.roundToInt() == stars }
        .sortedWith(compareBy<RankedEntry> { if (bestFirst) -it.rating else it.rating }.thenBy { it.title.lowercase() })

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ranking", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Schließen") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!series, { series = false }, { Text("Bücher") })
                    FilterChip(series, { series = true }, { Text("Reihen") })
                    FilterChip(false, { bestFirst = !bestFirst }, { Text(if (bestFirst) "Beste zuerst" else "Schlechteste zuerst") })
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 5, 4, 3, 2, 1).forEach { n ->
                        FilterChip(stars == n, { stars = n }, { Text(if (n == 0) "Alle" else "$n ★") })
                    }
                }
                if (sorted.isEmpty()) Text("Keine Bewertungen für diesen Filter.", Modifier.padding(top = 16.dp))
                LazyColumn {
                    itemsIndexed(sorted, key = { _, e -> e.key }) { index, entry ->
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Text("${index + 1}. ${entry.title}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "%.1f ★".format(Locale.GERMANY, entry.rating) +
                                    (if (entry.detail.isBlank()) "" else " · ${entry.detail}") +
                                    (if (entry.manual) " · selbst festgelegt" else ""),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                (1..5).forEach { n ->
                                    IconButton(onClick = {
                                        val old = currentReview(entry.key)
                                        BookReviewStore.save(context, entry.key, old?.id, n, old?.text.orEmpty())
                                    }) {
                                        Icon(
                                            Icons.Default.Star, "$n Sterne",
                                            tint = if (n <= entry.rating.roundToInt()) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant,
                                        )
                                    }
                                }
                                if (entry.manual) TextButton(onClick = {
                                    BookReviewStore.reviews[entry.key].orEmpty()
                                        .forEach { BookReviewStore.delete(context, entry.key, it.id) }
                                }) { Text("Durchschnitt") }
                            }
                        }
                    }
                }
            }
        }
    }
}
