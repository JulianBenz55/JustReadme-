package com.aryan.reader.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File

@Composable
fun VellumSectionHeader(title: String, modifier: Modifier = Modifier, count: Int? = null, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(vertical = VellumSpacing.S), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = VellumTypography.CardTitle)
        if (count != null) Text(" ($count)", style = VellumTypography.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun VellumEmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.6f, VellumMotion.bouncy(), label = "empty")
    Column(
        modifier.fillMaxWidth().padding(VellumSpacing.Xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VellumSpacing.S),
    ) {
        Box(
            Modifier.size(72.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            Alignment.Center,
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
        Text(title, style = VellumTypography.CardTitle, textAlign = TextAlign.Center)
        Text(message, style = VellumTypography.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Rounded progress bar that animates to its value. [progress] is 0..1. */
@Composable
fun VellumProgressIndicator(progress: Float, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 6.dp) {
    val value by animateFloatAsState(progress.coerceIn(0f, 1f), VellumMotion.progress(), label = "progress")
    LinearProgressIndicator(
        progress = { value },
        modifier = modifier.fillMaxWidth().height(height).clip(CircleShape),
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

/** Cover on the left, text on the right; springs in when it first appears. [cover] is a file path, URL or null. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun VellumBookCard(
    cover: Any?,
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.9f, VellumMotion.bouncy(), label = "appear")
    val body: @Composable () -> Unit = {
        Row(Modifier.padding(VellumSpacing.M), horizontalArrangement = Arrangement.spacedBy(VellumSpacing.M + 2.dp)) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = VellumShapes.Cover) {
                AsyncImage(
                    (cover as? String)?.takeIf { it.startsWith("/") }?.let { File(it) } ?: cover, null,
                    Modifier.size((84 * scale).dp, (124 * scale).dp).clip(VellumShapes.Cover),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = VellumTypography.CardTitle, maxLines = 3, overflow = TextOverflow.Ellipsis)
                content()
            }
        }
    }
    if (onLongClick != null) ElevatedCard(
        shape = VellumShapes.ExtraLarge,
        modifier = modifier.fillMaxWidth().clip(VellumShapes.ExtraLarge)
            .combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick),
    ) { body() }
    else if (onClick == null) ElevatedCard(shape = VellumShapes.ExtraLarge, modifier = modifier.fillMaxWidth()) { body() }
    else ElevatedCard(onClick, shape = VellumShapes.ExtraLarge, modifier = modifier.fillMaxWidth()) { body() }
}

/** A series as a small fan of covers with name, volume count and optional extras such as stars. */
@Composable
fun VellumSeriesCard(
    name: String,
    covers: List<String>,
    countText: String,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    onClick: () -> Unit = {},
    extras: @Composable ColumnScope.() -> Unit = {},
) {
    var fanned by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { fanned = true }
    val spread by animateFloatAsState(if (fanned) 1f else 0f, VellumMotion.bouncy(), label = "fan")
    ElevatedCard(onClick, shape = VellumShapes.ExtraLarge, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(VellumSpacing.M), horizontalArrangement = Arrangement.spacedBy(VellumSpacing.L)) {
            Box(Modifier.width(100.dp).height(120.dp)) {
                covers.take(3).ifEmpty { listOf("") }.let { shown ->
                    shown.indices.reversed().forEach { i ->
                        Surface(
                            shape = VellumShapes.Medium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(70.dp, 106.dp).graphicsLayer {
                                translationX = 15.dp.toPx() * i * spread
                                rotationZ = 4f * i * spread
                            },
                        ) {
                            if (shown[i].isNotEmpty()) AsyncImage(File(shown[i]), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(name, style = VellumTypography.CardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(countText, style = VellumTypography.Caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                extras()
                if (progress != null) VellumProgressIndicator(progress)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VellumBottomSheet(onDismiss: () -> Unit, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, shape = VellumShapes.ExtraLarge.copy(bottomStart = androidx.compose.foundation.shape.CornerSize(0.dp), bottomEnd = androidx.compose.foundation.shape.CornerSize(0.dp))) {
        Column(Modifier.padding(horizontal = VellumSpacing.Xl).padding(bottom = VellumSpacing.Xl).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(VellumSpacing.S)) {
            if (title != null) Text(title, style = VellumTypography.SectionTitle)
            content()
        }
    }
}
