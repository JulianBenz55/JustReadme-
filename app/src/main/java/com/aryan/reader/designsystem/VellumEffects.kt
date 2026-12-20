package com.aryan.reader.designsystem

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File

// Animated pieces of the finished-book screen and the star ratings.

/** Five stars you can tap; filled ones are gold and pop with a spring when the value changes. */
@Composable
fun VellumStarRow(rating: Int, modifier: Modifier = Modifier, onRate: (Int) -> Unit) {
    Row(modifier) {
        (1..5).forEach { n ->
            val filled = n <= rating
            val pop by animateFloatAsState(if (filled) 1f else 0.8f, spring(dampingRatio = 0.35f), label = "star")
            val color by animateColorAsState(if (filled) VellumColors.Rating else MaterialTheme.colorScheme.outlineVariant, label = "color")
            Icon(
                Icons.Default.Star, "$n Sterne", tint = color,
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onRate(n) }.padding(3.dp)
                    .graphicsLayer { scaleX = pop; scaleY = pop },
            )
        }
    }
}

/** Five read-only stars with partial fill, so 3.5 really shows three and a half. The fill animates. */
@Composable
fun VellumPartialStars(value: Float, modifier: Modifier = Modifier, starSize: androidx.compose.ui.unit.Dp = 18.dp) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        (0..4).forEach { i ->
            Box(Modifier.size(starSize)) {
                Icon(Icons.Default.Star, null, Modifier.fillMaxSize(), MaterialTheme.colorScheme.outlineVariant)
                Icon(
                    Icons.Default.Star, null,
                    Modifier.fillMaxSize().drawWithContent {
                        clipRect(right = size.width * (value - i).coerceIn(0f, 1f)) { this@drawWithContent.drawContent() }
                    },
                    VellumColors.Rating,
                )
            }
        }
    }
}

/** Small "★ 4" pill that sits on a cover corner. */
@Composable
fun VellumStarBadge(stars: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(3.dp).background(VellumColors.CoverBadge, CircleShape).padding(horizontal = 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Star, "$stars Sterne", Modifier.size(11.dp), VellumColors.Rating)
        Text("$stars", Modifier.padding(start = 2.dp), Color.White, style = MaterialTheme.typography.labelSmall)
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
