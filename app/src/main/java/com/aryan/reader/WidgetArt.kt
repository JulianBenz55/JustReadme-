package com.aryan.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

internal class WidgetBook(val title: String, val author: String, val progress: Int, val cover: Bitmap?)

/** [target] is 0 when no daily goal is set. */
internal class WidgetGoal(val done: Int, val target: Int, val inPages: Boolean, val streak: Int)

private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

private fun textPaint(color: Int, size: Float, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    textSize = size
    typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
}

private fun path(block: Path.() -> Unit) = Path().apply(block)

private fun Path.pages(left: Float, spineTop: Float, top: Float, crest: Float, bottom: Float, spineBottom: Float, crestBottom: Float) {
    val right = 400f - left
    moveTo(left, top)
    quadTo(108f, crest, 200f, spineTop)
    quadTo(292f, crest, right, top)
    lineTo(right, bottom)
    quadTo(292f, crestBottom, 200f, spineBottom)
    quadTo(108f, crestBottom, left, bottom)
    close()
}

/** An open hardcover, 2:1. The ribbon bookmark is as long as the reading progress. */
internal fun drawBookWidget(context: Context, width: Int, book: WidgetBook, goal: WidgetGoal): Bitmap {
    val bitmap = createBitmap(width, width / 2)
    val canvas = Canvas(bitmap)
    canvas.scale(width / 400f, width / 400f)
    val paper = context.getColor(R.color.widget_paper)
    val ink = context.getColor(R.color.widget_ink)
    val soft = context.getColor(R.color.widget_ink_soft)
    val accent = context.getColor(R.color.widget_accent)

    // Cover boards, the stacked pages underneath and the two open pages.
    val board = fill(context.getColor(R.color.widget_cover)).apply { setShadowLayer(8f, 0f, 5f, 0x55000000) }
    canvas.drawPath(path { pages(8f, 32f, 34f, 6f, 176f, 184f, 156f) }, board)
    canvas.drawPath(path { pages(14f, 34f, 33f, 8f, 172f, 179f, 154f) }, fill(paper).apply { alpha = 140 })
    canvas.drawPath(
        path {
            moveTo(18f, 29f); quadTo(108f, 5f, 200f, 30f); lineTo(200f, 174f); quadTo(108f, 150f, 18f, 167f); close()
            moveTo(200f, 30f); quadTo(292f, 5f, 382f, 29f); lineTo(382f, 167f); quadTo(292f, 150f, 200f, 174f); close()
        },
        fill(paper),
    )
    val fold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(170f, 0f, 230f, 0f, intArrayOf(0, 0x38000000, 0), null, Shader.TileMode.CLAMP)
    }
    canvas.drawPath(
        path {
            moveTo(170f, 21f); quadTo(188f, 25f, 200f, 30f); quadTo(212f, 25f, 230f, 21f)
            lineTo(230f, 165f); quadTo(212f, 169f, 200f, 174f); quadTo(188f, 169f, 170f, 165f); close()
        },
        fold,
    )

    // The book cover lies slightly tilted on the left page.
    canvas.withSave {
        translate(106f, 96f)
        rotate(-5f)
        val frame = RectF(-39f, -57f, 39f, 57f)
        drawRoundRect(frame, 7f, 7f, fill(accent).apply { setShadowLayer(6f, 0f, 3f, 0x66000000) })
        val cover = book.cover
        if (cover != null) {
            withSave {
                clipPath(path { addRoundRect(frame, 7f, 7f, Path.Direction.CW) })
                // Centre crop to the frame's ratio.
                val wanted = frame.width() / frame.height()
                val source = if (cover.width / cover.height.toFloat() > wanted) {
                    val w = (cover.height * wanted).roundToInt()
                    Rect((cover.width - w) / 2, 0, (cover.width + w) / 2, cover.height)
                } else {
                    val h = (cover.width / wanted).roundToInt()
                    Rect(0, (cover.height - h) / 2, cover.width, (cover.height + h) / 2)
                }
                drawBitmap(cover, source, frame, Paint(Paint.FILTER_BITMAP_FLAG))
            }
        } else {
            drawLayout(this, book.title, textPaint(paper, 12f, bold = true), -31f, 4f, 62, 3)
        }
    }

    // Right page.
    canvas.drawText(context.getString(R.string.widget_continue), 218f, 49f, textPaint(accent, 9.5f, bold = true))
    val titleBottom = drawLayout(canvas, book.title, textPaint(ink, 16f, bold = true), 218f, 53f, 150, 2)
    if (book.author.isNotBlank()) drawLayout(canvas, book.author, textPaint(soft, 10.5f), 218f, titleBottom + 1f, 150, 1)
    canvas.drawText("${book.progress}%", 217f, 136f, textPaint(accent, 28f, bold = true))
    if (goal.target > 0) {
        val line = if (goal.inPages) R.string.widget_today_line_pages else R.string.widget_today_line_min
        canvas.drawText(context.getString(line, goal.done, goal.target), 218f, 151f, textPaint(soft, 9.5f, bold = true))
    }

    val end = 62f + book.progress.coerceIn(0, 100) / 100f * 132f
    canvas.drawPath(
        path { moveTo(193f, 29f); lineTo(207f, 29f); lineTo(207f, end); lineTo(200f, end - 9f); lineTo(193f, end); close() },
        fill(context.getColor(R.color.widget_ribbon)).apply { setShadowLayer(3f, 2f, 0f, 0x4D000000) },
    )
    return bitmap
}

/** Draws wrapped, ellipsized text and returns its lower edge. */
private fun drawLayout(canvas: Canvas, text: String, paint: TextPaint, x: Float, y: Float, width: Int, lines: Int): Float {
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setMaxLines(lines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setIncludePad(false)
        .build()
    canvas.withSave {
        translate(x, y)
        layout.draw(this)
    }
    return y + layout.height
}

internal fun bloomDescription(context: Context, goal: WidgetGoal): String = when {
    goal.target > 0 && goal.inPages -> context.getString(R.string.widget_goal_pages, goal.done, goal.target)
    goal.target > 0 -> context.getString(R.string.widget_goal_minutes, goal.done, goal.target)
    else -> "${goal.done} " + context.getString(if (goal.inPages) R.string.widget_today_pages else R.string.widget_today_min)
}

/**
 * Face of the "reading bloom". The turning scalloped rim behind it and the orbiting sparkles in front
 * of it are animated vectors with the same 200 x 200 coordinates.
 */
internal fun drawBloomWidget(context: Context, size: Int, goal: WidgetGoal): Bitmap {
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    canvas.scale(size / 200f, size / 200f)
    val ink = context.getColor(R.color.widget_ink)
    val reached = goal.target > 0 && goal.done >= goal.target

    canvas.drawCircle(100f, 100f, 77f, fill(context.getColor(R.color.widget_paper)))
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = context.getColor(R.color.widget_track)
        strokeWidth = 5f
    }
    canvas.drawCircle(100f, 100f, 66f, stroke)

    // Wavy progress ring.
    val fraction = if (goal.target > 0) (goal.done / goal.target.toFloat()).coerceIn(0f, 1f) else 0f
    if (fraction > 0f) {
        val steps = max(2, (240 * fraction).roundToInt())
        val ring = Path()
        for (i in 0..steps) {
            val turn = i / steps.toFloat() * fraction
            val angle = turn * 2f * PI.toFloat() - PI.toFloat() / 2f
            val radius = 66f + 2.6f * sin(18f * turn * 2f * PI.toFloat())
            val x = 100f + radius * cos(angle)
            val y = 100f + radius * sin(angle)
            if (i == 0) ring.moveTo(x, y) else ring.lineTo(x, y)
        }
        stroke.color = context.getColor(if (reached) R.color.widget_gold else R.color.widget_accent)
        stroke.strokeWidth = 8f
        canvas.drawPath(ring, stroke)
    }

    // Flame and streak, centred as one group.
    val streakPaint = textPaint(ink, 17f, bold = true)
    val streak = goal.streak.toString()
    val left = 100f - (14f + 5f + streakPaint.measureText(streak)) / 2f
    canvas.withSave {
        translate(left, 54f)
        drawPath(
            path {
                moveTo(7f, 0f); cubicTo(9f, 5f, 14f, 7f, 14f, 13f); cubicTo(14f, 18f, 11f, 21f, 7f, 21f)
                cubicTo(3f, 21f, 0f, 18f, 0f, 13.5f); cubicTo(0f, 10f, 2f, 8f, 3f, 6f)
                cubicTo(4f, 9f, 5f, 10f, 6f, 10f); cubicTo(7f, 7f, 5f, 4f, 7f, 0f); close()
            },
            fill(context.getColor(R.color.widget_ribbon)),
        )
        drawPath(
            path {
                moveTo(7f, 10f); cubicTo(9f, 13f, 11f, 14f, 11f, 16.5f); cubicTo(11f, 19f, 9f, 21f, 7f, 21f)
                cubicTo(5f, 21f, 3.5f, 19f, 3.5f, 17f); cubicTo(3.5f, 14.5f, 6f, 13f, 7f, 10f); close()
            },
            fill(0xFFFFD36B.toInt()),
        )
    }
    canvas.drawText(streak, left + 19f, 71f, streakPaint)

    val center = Paint.Align.CENTER
    canvas.drawText(goal.done.toString(), 100f, 117f, textPaint(ink, 44f, bold = true).apply { textAlign = center })
    val caption = when {
        reached -> context.getString(R.string.widget_goal_done)
        goal.target > 0 -> context.getString(if (goal.inPages) R.string.widget_of_pages else R.string.widget_of_minutes, goal.target)
        else -> context.getString(if (goal.inPages) R.string.widget_today_pages else R.string.widget_today_min)
    }
    canvas.drawText(caption, 100f, 136f, textPaint(context.getColor(R.color.widget_ink_soft), 12f, bold = true).apply { textAlign = center })
    return bitmap
}
