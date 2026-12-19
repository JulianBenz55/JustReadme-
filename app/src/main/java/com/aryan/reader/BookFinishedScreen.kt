package com.aryan.reader

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.offset
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.notebook.StarOutline
import com.aryan.reader.shared.EInkMode
import com.aryan.reader.shared.ui.luneGlassEdge
import com.aryan.reader.shared.ui.luneGlassFill
import com.aryan.reader.stats.ReadingStatsStore
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * "Fertig gelesen": the full-screen end-of-book page. Rating, reading time, pages, highlights,
 * position in the series and a sticky primary button for the next volume.
 *
 * Motion (feather fly-in of the cover, 1.2 s confetti, star bounce) is skipped on E-Ink and when
 * the system has animations switched off.
 */

/** Series facts for the page: "volume 3 of 7". Null when the book is not part of a series. */
internal class SeriesPosition(val number: String, val total: Int, val name: String, val fraction: Float)

internal fun seriesPositionOf(current: RecentFileItem?, library: List<RecentFileItem>): SeriesPosition? {
    if (current == null) return null
    val name = current.seriesName?.trim().orEmpty()
    val index = current.seriesIndex
    if (name.isEmpty() || index == null) return null
    val key = seriesKey(name)
    val author = splitAuthors(current.author).firstOrNull()?.let(::authorKey).orEmpty()
    val volumes = (library.filter { it.bookId != current.bookId } + current)
        .filter { book ->
            if (book.isDeleted || book.type == FileType.AUDIOBOOK) return@filter false
            val otherSeries = book.seriesName?.trim().orEmpty()
            if (otherSeries.isEmpty() || book.seriesIndex == null || seriesKey(otherSeries) != key) return@filter false
            val otherAuthor = splitAuthors(book.author).firstOrNull()?.let(::authorKey).orEmpty()
            author.isEmpty() || otherAuthor.isEmpty() || author == otherAuthor
        }
        .distinctBy { it.bookId }
    if (volumes.isEmpty()) return null
    val total = volumes.size
    val position = volumes.count { (it.seriesIndex ?: Double.MAX_VALUE) <= index }.coerceIn(1, total)
    return SeriesPosition(formatVolumeNumber(index), total, name, position / total.toFloat())
}

private fun animationsDisabled(context: android.content.Context): Boolean =
    EInkMode.enabled || runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)

@Composable
internal fun BookFinishedScreen(
    visible: Boolean,
    current: RecentFileItem?,
    next: RecentFileItem?,
    library: List<RecentFileItem>,
    highlights: Int,
    onContinue: (RecentFileItem) -> Unit,
    onLeave: () -> Unit,
    onStay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The last content stays while the page fades out.
    var shownCurrent by remember { mutableStateOf(current) }
    var shownNext by remember { mutableStateOf(next) }
    if (visible) {
        shownCurrent = current
        shownNext = next
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(320)),
        exit = fadeOut(tween(200)),
        modifier = modifier.fillMaxSize(),
    ) {
        val book = shownCurrent
        if (book != null) {
            FinishedContent(book, shownNext, library, highlights, onContinue, onLeave, onStay)
        }
    }
}

@Composable
private fun FinishedContent(
    book: RecentFileItem,
    next: RecentFileItem?,
    library: List<RecentFileItem>,
    highlights: Int,
    onContinue: (RecentFileItem) -> Unit,
    onLeave: () -> Unit,
    onStay: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val eInk = EInkMode.enabled
    val calm = remember { animationsDisabled(context) }
    val haptics = LocalHapticFeedback.current

    // ---- facts ----------------------------------------------------------------------------------
    val seconds = remember(book.bookId) { ReadingStatsStore.secondsRead(book.bookId) }
    val pages = remember(book.bookId) { ReadingStatsStore.pageTotals(book.bookId).second }
    val series = remember(book, library) { seriesPositionOf(book, library) }

    // ---- rating and note (stored right away, like on the book page) -----------------------------
    val existing = remember(book.bookId) { BookReviewStore.reviews[book.bookId].orEmpty().firstOrNull() }
    var rating by remember { mutableIntStateOf(existing?.rating ?: 0) }
    LaunchedEffect(rating) {
        kotlinx.coroutines.delay(1500) // waits for the last tap on the stars
        RanobeAutoSync.volumeFinished(context, book)
    }
    var note by remember { mutableStateOf(existing?.text.orEmpty()) }
    var noteOpen by remember { mutableStateOf(!existing?.text.isNullOrBlank()) }
    var reviewId by remember { mutableStateOf(existing?.id) }
    fun persist() {
        if (rating == 0 && note.isBlank()) return
        BookReviewStore.save(context, book.bookId, reviewId, rating, note)
        reviewId = BookReviewStore.reviews[book.bookId].orEmpty().firstOrNull { it.id == reviewId }?.id
            ?: BookReviewStore.reviews[book.bookId].orEmpty().firstOrNull()?.id
    }
    LaunchedEffect(note) {
        // Typing is saved after a short pause, not on every key.
        if (note != existing?.text.orEmpty()) {
            kotlinx.coroutines.delay(600)
            persist()
        }
    }

    // ---- entrance -------------------------------------------------------------------------------
    val fly = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!calm) fly.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
    }
    val confetti = remember { Animatable(if (calm) 1f else 0f) }
    var coverCenter by remember { mutableStateOf(Offset.Unspecified) }
    LaunchedEffect(Unit) {
        if (!calm) {
            kotlinx.coroutines.delay(550)
            confetti.animateTo(1f, tween(1200, easing = LinearEasing))
        }
    }

    Box(Modifier.fillMaxSize().background(scheme.surface)) {
        // Blurred cover as ground; on E-Ink there is just the paper.
        if (!eInk) {
            ThemedBookCover(
                item = book,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = 1.6f; scaleY = 1.6f }
                    .blur(56.dp)
                    .alpha(0.55f),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(scheme.surface.copy(alpha = 0.55f), scheme.surface.copy(alpha = 0.92f), scheme.surface),
                    ),
                ),
            )
        }

        if (!calm && !eInk && coverCenter != Offset.Unspecified) GlowLayer(confetti.value, coverCenter)

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 168.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onStay) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.end_back_to_book))
                }
            }
            Spacer(Modifier.height(4.dp))
            FeatherCover(
                book, fly.value,
                Modifier.onGloballyPositioned { coverCenter = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) },
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = stringResource(R.string.end_done_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Serif),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = book.title?.takeIf { it.isNotBlank() } ?: book.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(22.dp))

            StarRating(rating = rating, calm = calm) { value ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                rating = value
                persist()
            }
            Text(
                text = stringResource(R.string.end_rate_hint),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )

            // The note field unfolds in place.
            Column(
                Modifier.fillMaxWidth().widthIn(max = 420.dp).animateContentSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!noteOpen) {
                    TextButton(onClick = { noteOpen = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.end_add_note))
                    }
                } else {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text(stringResource(R.string.end_note_hint)) },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            StatsCard(seconds = seconds, pages = pages, highlights = highlights, eInk = eInk)

            if (series != null) {
                Spacer(Modifier.height(16.dp))
                SeriesCard(series, eInk)
            }
        }

        // Sticky bottom bar: the primary action is always reachable.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, scheme.surface.copy(alpha = 0.96f), scheme.surface)))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 28.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val number = next?.let { formatVolumeNumberOrNull(it.seriesIndex) }
            Button(
                onClick = { if (next != null) onContinue(next) else onLeave() },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).height(56.dp),
            ) {
                Text(
                    text = when {
                        next != null && number != null -> stringResource(R.string.end_read_volume, number)
                        next != null -> stringResource(R.string.reader_end_continue)
                        else -> stringResource(R.string.reader_end_leave)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (next != null) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            if (next != null) {
                TextButton(onClick = onLeave) { Text(stringResource(R.string.end_later)) }
            }
        }

    }
}

/** The cover rises with a soft spring, turns slightly in 3D and a check mark draws itself on its corner. */
@Composable
private fun FeatherCover(book: RecentFileItem, t: Float, positioned: Modifier = Modifier) {
    val density = LocalDensity.current
    val shape = RoundedCornerShape(24.dp)
    val ok = MaterialTheme.colorScheme.primary
    val onOk = MaterialTheme.colorScheme.onPrimary
    Box(
        positioned
            .width(158.dp)
            .aspectRatio(2f / 3f)
            .graphicsLayer {
                alpha = (t * 2.5f).coerceIn(0f, 1f)
                val ease = 1f - (1f - t) * (1f - t) * (1f - t)
                translationY = (1f - ease) * with(density) { 48.dp.toPx() }
                scaleX = 0.82f + 0.18f * ease
                scaleY = scaleX
                rotationY = (1f - ease) * -28f
                cameraDistance = 14f * density.density
            },
    ) {
        Box(Modifier.fillMaxSize().shadow(24.dp, shape).clip(shape)) {
            ThemedBookCover(item = book, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
        val draw = ((t - 0.55f) / 0.45f).coerceIn(0f, 1f)
        Canvas(Modifier.align(Alignment.BottomEnd).offset(x = 12.dp, y = 12.dp).size(52.dp)) {
            val pop = 0.6f + 0.4f * draw
            if (draw > 0f) drawCircle(ok, radius = size.minDimension / 2f * pop)
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.28f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.68f)
                lineTo(size.width * 0.74f, size.height * 0.34f)
            }
            val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(p, false) }
            val out = androidx.compose.ui.graphics.Path()
            measure.getSegment(0f, measure.length * draw, out, true)
            drawPath(out, onOk, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

@Composable
private fun StarRating(rating: Int, calm: Boolean, onRate: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (value in 1..5) {
            val filled = value <= rating
            val scale by animateFloatAsState(
                targetValue = if (filled) 1f else 0.88f,
                animationSpec = if (calm) tween(0) else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                label = "star$value",
            )
            IconButton(onClick = { onRate(value) }) {
                Icon(
                    imageVector = if (filled) Icons.Filled.Star else Icons.Filled.StarOutline,
                    contentDescription = stringResource(R.string.end_star_desc, value),
                    tint = if (filled) scheme.tertiary else scheme.outline,
                    modifier = Modifier.size(40.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                )
            }
        }
    }
}

@Composable
private fun GlassPanel(eInk: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .clip(shape)
            .background(if (eInk) MaterialTheme.colorScheme.surface else luneGlassFill())
            .luneGlassEdge(shape)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) { content() }
}

@Composable
private fun StatsCard(seconds: Long, pages: Int, highlights: Int, eInk: Boolean) {
    val items = buildList {
        if (seconds >= 60) {
            val minutes = (seconds / 60).toInt()
            add(
                if (minutes >= 60) {
                    stringResource(R.string.end_duration_hm, minutes / 60, minutes % 60)
                } else {
                    stringResource(R.string.end_duration_m, minutes)
                },
            )
        }
        if (pages > 0) add(stringResource(R.string.end_pages, pages))
        if (highlights > 0) add(pluralStringResource(R.plurals.end_highlights, highlights, highlights))
    }
    if (items.isEmpty()) return
    GlassPanel(eInk) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            items.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SeriesCard(series: SeriesPosition, eInk: Boolean) {
    GlassPanel(eInk) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.end_series_position, series.number, series.total, series.name),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { series.fraction },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
            )
        }
    }
}

private class Particle(
    val angle: Float,
    val speed: Float,
    val size: Float,
    val spin: Float,
    val colorIndex: Int,
    val round: Boolean,
)

/**
 * Light behind the cover: a soft halo, slowly turning rays and three rings. The cover covers the middle,
 * so everything seems to come out from underneath it.
 */
@Composable
private fun GlowLayer(intro: Float, center: Offset) {
    val color = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val loop = rememberInfiniteTransition(label = "glow")
    val turn by loop.animateFloat(0f, 360f, infiniteRepeatable(tween(36000, easing = LinearEasing)), label = "turn")
    val breath by loop.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    Canvas(Modifier.fillMaxSize()) {
        val reach = size.maxDimension * 0.75f
        val eased = 1f - (1f - intro) * (1f - intro)
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = 0.40f * eased), Color.Transparent), center, reach * 0.55f * breath),
            radius = reach * 0.55f * breath,
            center = center,
        )
        val beams = 14
        repeat(beams) { i ->
            val angle = Math.toRadians((turn + i * 360.0 / beams))
            val half = Math.toRadians(5.0)
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(center.x, center.y)
                lineTo(center.x + cos(angle - half).toFloat() * reach, center.y + sin(angle - half).toFloat() * reach)
                lineTo(center.x + cos(angle + half).toFloat() * reach, center.y + sin(angle + half).toFloat() * reach)
                close()
            }
            val tint = if (i % 2 == 0) color else tertiary
            drawPath(path, Brush.radialGradient(listOf(tint.copy(alpha = 0.26f * eased), Color.Transparent), center, reach), alpha = 1f)
        }
        repeat(3) { i ->
            val local = ((intro - i * 0.18f) / 0.64f).coerceIn(0f, 1f)
            if (local > 0f && local < 1f) {
                val spread = 1f - (1f - local) * (1f - local)
                drawCircle(
                    color.copy(alpha = (1f - local) * 0.4f),
                    radius = reach * 0.8f * spread,
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = (9f - i * 2.5f) * density),
                )
            }
        }
    }
}
