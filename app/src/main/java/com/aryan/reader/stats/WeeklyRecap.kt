package com.aryan.reader.stats

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aryan.reader.notebook.QuoteCardRenderer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Draws the shareable card for the last seven days from the reading statistics. */
object WeeklyRecapRenderer {
    private const val W = 1080
    private const val H = 1350

    fun render(snapshot: ReadingStatsSnapshot, today: LocalDate = LocalDate.now()): Bitmap {
        val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val stats = days.map { snapshot.days[it] ?: ReadingDayStat() }
        val minutes = stats.sumOf { it.seconds } / 60
        val pages = stats.sumOf { it.pages }
        val active = stats.count { it.seconds > 0 || it.pages > 0 }
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), 0xFF2B1B4E.toInt(), 0xFF5E35B1.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
        paint.shader = null

        fun text(value: String, x: Float, y: Float, size: Float, bold: Boolean = false, alpha: Int = 255) {
            paint.color = 0xFFFFFFFF.toInt(); paint.alpha = alpha; paint.textSize = size
            paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            canvas.drawText(value, x, y, paint)
        }
        val formatter = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMANY)
        text("Meine Lesewoche", 80f, 170f, 78f, bold = true)
        text("${days.first().format(formatter)} – ${days.last().format(formatter)}", 80f, 235f, 40f, alpha = 170)

        val hours = minutes / 60
        text(if (hours > 0) "${hours} Std. ${minutes % 60} Min." else "$minutes Min.", 80f, 450f, 120f, bold = true)
        text("Lesezeit", 80f, 505f, 42f, alpha = 170)
        text("$pages", 80f, 680f, 120f, bold = true)
        text("Seiten gelesen", 80f, 735f, 42f, alpha = 170)
        text("$active / 7", 600f, 680f, 120f, bold = true)
        text("aktive Tage", 600f, 735f, 42f, alpha = 170)

        val top = (stats.maxOfOrNull { it.seconds } ?: 0L).coerceAtLeast(1L)
        days.forEachIndexed { i, day ->
            val x = 80f + i * 136f
            val height = 70f + 330f * stats[i].seconds / top
            paint.color = if (stats[i].seconds > 0) 0xFFD1C4E9.toInt() else 0x33FFFFFF
            canvas.drawRoundRect(RectF(x, 1180f - height, x + 100f, 1180f), 28f, 28f, paint)
            text(day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMANY), x + 14f, 1235f, 36f, alpha = 200)
        }
        return bitmap
    }
}

@Composable
fun WeeklyRecapDialog(snapshot: ReadingStatsSnapshot, onDismiss: () -> Unit) {
    val context: Context = LocalContext.current
    val card = remember(snapshot) { WeeklyRecapRenderer.render(snapshot) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wochenrückblick") },
        text = { Image(card.asImageBitmap(), null, Modifier.fillMaxWidth()) },
        confirmButton = {
            Button({ QuoteCardRenderer.share(context, card, "Wochenrückblick teilen") }) {
                Icon(Icons.Filled.Share, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Teilen")
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Schließen") } },
    )
}
