package com.aryan.reader.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Colours that Material 3 has no role for. Everything else comes from MaterialTheme.colorScheme. */
object VellumColors {
    /** Stars and ratings, the same gold in light and dark mode. */
    val Rating = Color(0xFFE0A100)
    val OnRating = Color(0xFF1D1B20)
    /** Scrim behind small badges on covers. */
    val CoverBadge = Color.Black.copy(alpha = 0.72f)
}

object VellumShapes {
    val Small = RoundedCornerShape(12.dp)
    val Medium = RoundedCornerShape(16.dp)
    val Large = RoundedCornerShape(24.dp)
    val ExtraLarge = RoundedCornerShape(28.dp)
    val Cover = RoundedCornerShape(16.dp)
    val Pill = CircleShape
}

object VellumSpacing {
    val Xs = 4.dp
    val S = 8.dp
    val M = 12.dp
    val L = 16.dp
    val Xl = 24.dp
    val Xxl = 32.dp
}

/** Text roles built on the app's Material typography, so a theme change reaches them too. */
object VellumTypography {
    val typography: Typography @Composable get() = MaterialTheme.typography
    val CardTitle: TextStyle @Composable get() = typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    val Overline: TextStyle @Composable get() = typography.labelLarge
    val Caption: TextStyle @Composable get() = typography.bodySmall
    val SectionTitle: TextStyle @Composable get() = typography.titleLarge
    val Hero: TextStyle @Composable get() = typography.headlineMedium
}

/** One set of motion values: springs for movement and size, short tweens for fades. */
object VellumMotion {
    const val Fast = 150
    const val Medium = 300
    const val Slow = 600
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.55f, stiffness = 300f)
    fun <T> gentle(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)
    fun <T> fade(): FiniteAnimationSpec<T> = tween(Medium, easing = Emphasized)
    fun <T> progress(): FiniteAnimationSpec<T> = tween(900, easing = Emphasized)
}
