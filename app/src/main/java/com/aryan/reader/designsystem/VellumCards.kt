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

// Cards and small building blocks, moved here unchanged from the screens that first used them.

@Composable
fun VellumTagCard(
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
fun VellumPill(text: String) {
    Surface(shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), color = Color.Transparent) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun VellumChip(text: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun VellumCoverFan(paths: List<String>) {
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
