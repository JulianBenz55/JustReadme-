package com.aryan.reader.designsystem

import androidx.compose.foundation.border
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.ui.res.stringResource
import com.aryan.reader.R

// Animated pieces of the finished-book screen and the star ratings.

/** Five tappable stars in half-star steps (0..10). Tap a full star again to break it, once more to heal it. */
@Composable
fun VellumStarRow(halfStars: Int, modifier: Modifier = Modifier, starWidth: androidx.compose.ui.unit.Dp = 32.dp, animate: Boolean = true, onRate: (Int) -> Unit) {
    StarRating(
        rating = halfStars / 2f,
        modifier = modifier,
        onRatingChange = { onRate(halfStarsOf(it)) },
        starWidth = starWidth,
        spacing = 6.dp,
        animate = animate,
    )
}

/** Five read-only stars; [value] is in stars (3.7 shows as three and a half). */
@Composable
fun VellumPartialStars(value: Float, modifier: Modifier = Modifier, starSize: androidx.compose.ui.unit.Dp = 18.dp) {
    StarRating(rating = value, modifier = modifier, starWidth = starSize, spacing = starSize / 6)
}

/** Small star pill that sits on a cover corner; [halfStars] is 1..10. */
@Composable
fun VellumStarBadge(halfStars: Int, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.rating_stars_short, formatStars(halfStars))
    Row(
        modifier
            .padding(2.dp)
            .background(VellumColors.CoverBadge, RoundedCornerShape(10.dp))
            .border(1.dp, VellumColors.Rating.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(horizontal = 5.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StarGlyph(Modifier.semantics { contentDescription = description }, size = 12.dp, half = false)
        Text(
            formatStars(halfStars),
            Modifier.padding(start = 3.dp),
            Color.White,
            maxLines = 1,
            // Narrow covers must not break "2,5" apart.
            softWrap = false,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** A check mark in a circle that pops in and draws itself. [progress] runs 0..1. */
@Composable
fun VellumCheckBadge(progress: Float, modifier: Modifier = Modifier) {
    val ok = MaterialTheme.colorScheme.primary
    val onOk = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier) {
        val draw = progress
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

@Composable
fun VellumGlowHalo(intro: Float, center: Offset) {
    val color = MaterialTheme.colorScheme.primary
    val loop = rememberInfiniteTransition(label = "glow")
    val breath by loop.animateFloat(0.94f, 1.06f, infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    Canvas(Modifier.fillMaxSize()) {
        val radius = size.maxDimension * 0.42f * breath
        val eased = 1f - (1f - intro) * (1f - intro)
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = 0.38f * eased), Color.Transparent), center, radius),
            radius = radius,
            center = center,
        )
    }
}
