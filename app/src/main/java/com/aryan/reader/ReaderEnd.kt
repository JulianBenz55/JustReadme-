package com.aryan.reader

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aryan.reader.data.RecentFileItem
import kotlin.math.abs

/*
 * "Band beendet": appears when the reader sits on the last page and the user tries to go one
 * page further (swipe, tap on the page edge, volume key). It offers the next volume of the
 * series or leaving the book. The next book is parsed in the background as soon as the last two
 * pages are reached, so "continue" opens it without waiting.
 *
 * The readers only report where they are ([ReaderEnd.atEnd] / [ReaderEnd.nearEnd]) and when the
 * user pushes past the end ([ReaderEnd.pushPastEnd]); everything else lives here.
 */
/**
 * Books whose "volume finished" card was shown. Every position write for these books is stored as
 * 100 %, no matter which code path (reader close, TTS, late callbacks) performs it.
 */
object FinishedBooksRegistry {
    private val ids = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    fun add(bookId: String) { ids.add(bookId) }
    fun remove(bookId: String) { ids.remove(bookId) }
    operator fun contains(bookId: String): Boolean = bookId in ids
    /**
     * Keeps a finished book at 100 % against late saves close to the end. A position far from the end
     * means the reader went back on purpose, so it is stored and the book is no longer held at 100 %.
     */
    fun effective(bookId: String, progress: Float): Float {
        if (bookId !in ids) return progress
        if (progress >= KEEP_FINISHED_FROM) return 100f
        ids.remove(bookId)
        return progress
    }

    private const val KEEP_FINISHED_FROM = 50f
}

object ReaderEnd {
    /** The reader shows the last page (or the bottom of the last page in a scrolling reader). */
    var atEnd by mutableStateOf(false)

    /** The reader is on the last two pages: time to preload the next volume. */
    var nearEnd by mutableStateOf(false)

    var overlayVisible by mutableStateOf(false)
        private set

    /**
     * Book ids of the series view the current book was opened from, in volume order. The next
     * volume is then the entry after the current one; without it the series metadata decides.
     */
    var openedFromSeries: List<String>? = null

    fun reset() {
        atEnd = false
        nearEnd = false
        overlayVisible = false
    }

    fun pushPastEnd() {
        // "None" in the settings: the last page simply stays the last page.
        if (atEnd && ReaderEndPreferences.style != ReaderEndStyle.NONE) overlayVisible = true
    }

    fun dismiss() {
        overlayVisible = false
    }
}

/** The volume that follows [current]: from the series view it was opened from, else from the metadata. */
internal fun findNextVolume(
    current: RecentFileItem?,
    library: List<RecentFileItem>,
    openedFromSeries: List<String>?,
): RecentFileItem? {
    if (current == null) return null
    val candidates = library.filter {
        !it.isDeleted && it.bookId != current.bookId && it.type != FileType.AUDIOBOOK
    }

    val order = openedFromSeries
    val position = order?.indexOf(current.bookId) ?: -1
    if (order != null && position >= 0) {
        for (id in order.drop(position + 1)) {
            candidates.firstOrNull { it.bookId == id }?.let { return it }
        }
        return null
    }

    val seriesName = current.seriesName?.trim().orEmpty()
    val index = current.seriesIndex
    if (seriesName.isEmpty() || index == null) return null
    val key = seriesKey(seriesName)
    val author = splitAuthors(current.author).firstOrNull()?.let(::authorKey).orEmpty()
    return candidates
        .filter { book ->
            val otherIndex = book.seriesIndex
            val otherSeries = book.seriesName?.trim().orEmpty()
            if (otherIndex == null || otherIndex <= index || otherSeries.isEmpty()) return@filter false
            if (seriesKey(otherSeries) != key) return@filter false
            val otherAuthor = splitAuthors(book.author).firstOrNull()?.let(::authorKey).orEmpty()
            author.isEmpty() || otherAuthor.isEmpty() || author == otherAuthor
        }
        .minWithOrNull(compareBy<RecentFileItem>({ it.seriesIndex ?: Double.MAX_VALUE }, { (it.title ?: it.displayName).lowercase() }))
}

/**
 * Reports a push past the last page. Readers that can scroll pass what they cannot consume up to
 * this connection; a deliberate drag of about 56 dp beyond the end opens the overlay.
 */
@Composable
internal fun Modifier.readerEndNestedScroll(): Modifier {
    val thresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    val connection = remember(thresholdPx) {
        object : NestedScrollConnection {
            var accumulated = 0f
            var lastEventAt = 0L

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!ReaderEnd.atEnd) {
                    accumulated = 0f
                    return Offset.Zero
                }
                val leftover = abs(available.x) + abs(available.y)
                if (leftover <= 0f) return Offset.Zero
                val now = SystemClock.uptimeMillis()
                if (now - lastEventAt > 450L) accumulated = 0f
                lastEventAt = now
                accumulated += leftover
                if (accumulated >= thresholdPx) {
                    accumulated = 0f
                    ReaderEnd.pushPastEnd()
                }
                return Offset.Zero
            }
        }
    }
    return this.nestedScroll(connection)
}

/** Overlay plus background preloading of the next volume; place it on top of the reader. */
@Composable
internal fun ReaderEndHost(
    viewModel: MainViewModel,
    uiState: ReaderScreenState,
    modifier: Modifier = Modifier,
) {
    val openUri = (uiState.selectedEpubUri ?: uiState.selectedPdfUri)?.toString()
    val current = remember(uiState.selectedBookId, openUri, uiState.rawLibraryFiles) {
        uiState.rawLibraryFiles.firstOrNull { it.bookId == uiState.selectedBookId }
            ?: openUri?.let { uri -> uiState.rawLibraryFiles.firstOrNull { it.uriString == uri } }
    }
    val bookId = uiState.selectedBookId ?: current?.bookId
    val next = remember(current, uiState.rawLibraryFiles) {
        findNextVolume(current, uiState.rawLibraryFiles, ReaderEnd.openedFromSeries)
    }

    LaunchedEffect(ReaderEnd.nearEnd, next?.bookId) {
        if (ReaderEnd.nearEnd && next != null) viewModel.preloadNextVolume(next)
    }

    // The end screen means the book is finished: store 100 % right away, whichever button is pressed.
    LaunchedEffect(ReaderEnd.overlayVisible, bookId) {
        if (ReaderEnd.overlayVisible && bookId != null) viewModel.markBookFinished(bookId)
    }

    val onContinue: (RecentFileItem) -> Unit = { target ->
        // Store 100 % synchronously before the reader is torn down / the next volume opens.
        bookId?.let(viewModel::markBookFinished)
        ReaderEnd.dismiss()
        viewModel.openNextVolume(target)
    }
    val onLeave: () -> Unit = {
        bookId?.let(viewModel::markBookFinished)
        ReaderEnd.dismiss()
        viewModel.clearSelectedFile()
    }
    val onStay: () -> Unit = {
        bookId?.let(viewModel::unmarkBookFinished)
        ReaderEnd.dismiss()
    }

    if (ReaderEndPreferences.style == ReaderEndStyle.CELEBRATION) {
        val highlightCount by remember(current?.bookId) {
            viewModel.notebookData.map { data ->
                com.aryan.reader.notebook.notebookCounts(
                    data.copy(books = data.books.filter { it.bookId == current?.bookId }),
                ).first
            }
        }.collectAsStateWithLifecycle(initialValue = 0)
        BookFinishedScreen(
            highlights = highlightCount,
            visible = ReaderEnd.overlayVisible,
            current = current,
            next = next,
            library = uiState.rawLibraryFiles,
            onContinue = onContinue,
            onLeave = onLeave,
            onStay = onStay,
            modifier = modifier,
        )
    } else {
        ReaderEndOverlay(
            visible = ReaderEnd.overlayVisible,
            current = current,
            next = next,
            onContinue = onContinue,
            onLeave = onLeave,
            onStay = onStay,
            modifier = modifier,
        )
    }
}

@Composable
internal fun ReaderEndOverlay(
    visible: Boolean,
    current: RecentFileItem?,
    next: RecentFileItem?,
    onContinue: (RecentFileItem) -> Unit,
    onLeave: () -> Unit,
    onStay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSeries = !current?.seriesName.isNullOrBlank()
    val scheme = MaterialTheme.colorScheme

    // The last content stays while the overlay fades out.
    var shownCurrent by remember { mutableStateOf(current) }
    var shownNext by remember { mutableStateOf(next) }
    if (visible) {
        shownCurrent = current
        shownNext = next
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240)),
        exit = fadeOut(tween(180)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onStay),
            contentAlignment = Alignment.Center,
        ) {
            // The card springs in on its own; a nested AnimatedVisibility would not animate here.
            val appear = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                appear.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
            }
            Box(
                Modifier.graphicsLayer {
                    val t = appear.value
                    alpha = t.coerceIn(0f, 1f)
                    scaleX = 0.9f + 0.1f * t
                    scaleY = 0.9f + 0.1f * t
                    translationY = (1f - t) * 48.dp.toPx()
                },
            ) {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = scheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .navigationBarsPadding()
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        // Swallows taps so only the dark area around the card dismisses.
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        FinishedBadge()
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = stringResource(if (isSeries) R.string.reader_end_volume_finished else R.string.reader_end_book_finished),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        shownCurrent?.let { book ->
                            Text(
                                text = endTitle(book),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }

                        val target = shownNext
                        if (target != null) {
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = stringResource(R.string.reader_end_next_up),
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.primary,
                                modifier = Modifier.align(Alignment.Start),
                            )
                            Spacer(Modifier.height(10.dp))
                            NextVolumeCard(target)
                            Spacer(Modifier.height(20.dp))
                            val number = formatVolumeNumberOrNull(target.seriesIndex)
                            Button(
                                onClick = { onContinue(target) },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                            ) {
                                Text(
                                    text = if (number != null) {
                                        stringResource(R.string.reader_end_continue_volume, number)
                                    } else {
                                        stringResource(R.string.reader_end_continue)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                        } else if (isSeries) {
                            Text(
                                text = stringResource(R.string.reader_end_last_in_library),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 16.dp),
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(onClick = onStay, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.reader_end_stay), maxLines = 1)
                            }
                            TextButton(onClick = onLeave, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.reader_end_leave), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinishedBadge() {
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
    }
    Box(
        modifier = Modifier
            .size(64.dp)
            .scale(pop.value)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(34.dp),
        )
    }
}

@Composable
private fun NextVolumeCard(book: RecentFileItem) {
    val scheme = MaterialTheme.colorScheme
    val coverShape = RoundedCornerShape(10.dp)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(72.dp)
                    .aspectRatio(2f / 3f)
                    .shadow(6.dp, coverShape)
                    .clip(coverShape),
            ) {
                ThemedBookCover(item = book, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = book.title?.takeIf { it.isNotBlank() } ?: book.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val number = formatVolumeNumberOrNull(book.seriesIndex)
                val subtitle = listOfNotNull(
                    number?.let { stringResource(R.string.reader_end_volume_number, it) },
                    book.author?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun endTitle(book: RecentFileItem): String {
    val title = book.title?.takeIf { it.isNotBlank() } ?: book.displayName
    val series = book.seriesName?.trim().orEmpty()
    val number = formatVolumeNumberOrNull(book.seriesIndex)
    return when {
        series.isNotEmpty() && number != null -> "$series · ${stringResource(R.string.reader_end_volume_number, number)}"
        series.isNotEmpty() -> "$series · $title"
        else -> title
    }
}
