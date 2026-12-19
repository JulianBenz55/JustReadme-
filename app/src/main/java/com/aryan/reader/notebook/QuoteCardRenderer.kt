package com.aryan.reader.notebook

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.aryan.reader.shared.AndroidShareArtifactManager

/** The three looks of a quote card. */
enum class QuoteCardTemplate { LIGHT, DARK, PARCHMENT }

/**
 * Draws a shareable quote card: the blurred book cover as backdrop, a frosted-glass panel on top,
 * the quote centred in a serif face and the author at the bottom.
 *
 * The card is drawn with the plain Canvas API on purpose: it has to be rendered off-screen into a
 * fixed-size bitmap, independent of the app theme and screen density.
 */
object QuoteCardRenderer {
    const val WIDTH = 1080
    const val HEIGHT = 1350

    private class Palette(
        val backdropTop: Int,
        val backdropBottom: Int,
        val veil: Int,
        val glassFill: Int,
        val glassEdge: Int,
        val text: Int,
        val secondary: Int,
        val accent: Int,
    )

    private fun palette(template: QuoteCardTemplate): Palette = when (template) {
        QuoteCardTemplate.LIGHT -> Palette(
            backdropTop = Color.parseColor("#EEF1F7"),
            backdropBottom = Color.parseColor("#D8DEEA"),
            veil = Color.argb(150, 255, 255, 255),
            glassFill = Color.argb(150, 255, 255, 255),
            glassEdge = Color.argb(210, 255, 255, 255),
            text = Color.parseColor("#1B1D24"),
            secondary = Color.parseColor("#4B5060"),
            accent = Color.parseColor("#5B6CC9"),
        )
        QuoteCardTemplate.DARK -> Palette(
            backdropTop = Color.parseColor("#1A1C24"),
            backdropBottom = Color.parseColor("#0C0D12"),
            veil = Color.argb(160, 8, 9, 14),
            glassFill = Color.argb(40, 255, 255, 255),
            glassEdge = Color.argb(70, 255, 255, 255),
            text = Color.parseColor("#F3F4F8"),
            secondary = Color.parseColor("#B7BBC9"),
            accent = Color.parseColor("#A9B4FF"),
        )
        QuoteCardTemplate.PARCHMENT -> Palette(
            backdropTop = Color.parseColor("#EBD9B4"),
            backdropBottom = Color.parseColor("#D4BB86"),
            veil = Color.argb(150, 243, 231, 206),
            glassFill = Color.argb(120, 252, 245, 226),
            glassEdge = Color.argb(200, 255, 250, 235),
            text = Color.parseColor("#3A2A14"),
            secondary = Color.parseColor("#6E5632"),
            accent = Color.parseColor("#8E5B1E"),
        )
    }

    /** Loads the cover as a small bitmap; the card only ever shows it blurred. */
    fun loadCover(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 320 && bounds.outHeight / (sample * 2) >= 480) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    fun render(
        quote: String,
        author: String?,
        bookTitle: String,
        cover: Bitmap?,
        template: QuoteCardTemplate,
        blur: Float = 1f,
    ): Bitmap {
        val p = palette(template)
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackdrop(canvas, cover, p, blur)

        // Frosted glass panel.
        val panel = RectF(72f, 96f, WIDTH - 72f, HEIGHT - 96f)
        val radius = 64f
        canvas.drawRoundRect(panel, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.glassFill })
        canvas.drawRoundRect(
            panel,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = p.glassEdge
            },
        )

        val padding = 96f
        val textWidth = (panel.width() - 2 * padding).toInt()

        // Opening quotation mark.
        val markPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.accent
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 190f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("“", WIDTH / 2f, panel.top + 230f, markPaint)

        // Footer first, so the quote can use the space that remains.
        val footerTop = panel.bottom - 250f
        val authorText = author?.takeIf { it.isNotBlank() }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.text
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textSize = 44f
            textAlign = Paint.Align.CENTER
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.secondary
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            textSize = 36f
            textAlign = Paint.Align.CENTER
        }
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.accent; strokeWidth = 4f }
        canvas.drawLine(WIDTH / 2f - 48f, footerTop, WIDTH / 2f + 48f, footerTop, rule)
        var baseline = footerTop + 72f
        if (authorText != null) {
            canvas.drawText(ellipsize(authorText, footerPaint, textWidth.toFloat()), WIDTH / 2f, baseline, footerPaint)
            baseline += 56f
        }
        canvas.drawText(ellipsize(bookTitle, titlePaint, textWidth.toFloat()), WIDTH / 2f, baseline, titlePaint)

        // The quote: the largest size that fits between the mark and the footer.
        val quoteTop = panel.top + 270f
        val quoteBottom = footerTop - 56f
        val available = (quoteBottom - quoteTop).toInt()
        val text = quote.trim().replace(Regex("\\s+"), " ")
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = p.text
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        var size = 62f
        var layout = layoutFor(text, quotePaint, size, textWidth, Int.MAX_VALUE)
        while (layout.height > available && size > 32f) {
            size -= 2f
            layout = layoutFor(text, quotePaint, size, textWidth, Int.MAX_VALUE)
        }
        if (layout.height > available) {
            val lineHeight = (layout.height / layout.lineCount.coerceAtLeast(1)).coerceAtLeast(1)
            val maxLines = (available / lineHeight).coerceAtLeast(1)
            layout = layoutFor(text, quotePaint, size, textWidth, maxLines)
        }
        canvas.save()
        // Centre the block vertically in the free area.
        canvas.translate(panel.left + padding, quoteTop + ((available - layout.height) / 2f).coerceAtLeast(0f))
        layout.draw(canvas)
        canvas.restore()
        return bitmap
    }

    private fun layoutFor(text: String, paint: TextPaint, size: Float, width: Int, maxLines: Int): StaticLayout {
        paint.textSize = size
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.18f)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    private fun ellipsize(text: String, paint: TextPaint, width: Float): String =
        TextUtils.ellipsize(text, paint, width, TextUtils.TruncateAt.END).toString()

    private fun drawBackdrop(canvas: Canvas, cover: Bitmap?, p: Palette, blur: Float) {
        val gradient = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, HEIGHT.toFloat(), p.backdropTop, p.backdropBottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), gradient)
        if (cover != null && cover.width > 0 && cover.height > 0) {
            // Blur by scaling down to a few pixels and drawing back up with bilinear filtering; repeating
            // the step softens it further. This works on every API level without RenderScript or RenderEffect.
            // blur 0 keeps the cover sharp, 1 is the strongest blur; the slider only changes the scaled width.
            val width = (12f + (1f - blur.coerceIn(0f, 1f)) * (minOf(cover.width, 480) - 12f)).toInt().coerceAtLeast(12)
            val small = Bitmap.createScaledBitmap(cover, width, (width.toFloat() * cover.height / cover.width).toInt().coerceAtLeast(8), true)
            val dst = RectF(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat())
            // Centre-crop to the card's aspect ratio.
            val targetRatio = WIDTH.toFloat() / HEIGHT
            val srcRatio = small.width.toFloat() / small.height
            val src = if (srcRatio > targetRatio) {
                val w = small.height * targetRatio
                android.graphics.Rect(((small.width - w) / 2).toInt(), 0, ((small.width + w) / 2).toInt(), small.height)
            } else {
                val h = small.width / targetRatio
                android.graphics.Rect(0, ((small.height - h) / 2).toInt(), small.width, ((small.height + h) / 2).toInt())
            }
            canvas.drawBitmap(small, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.drawRect(dst, Paint().apply { color = p.veil })
        }
    }

    /**
     * Writes [bitmap] as a PNG into the app's bounded share root (the only folder the FileProvider
     * exposes; the manager sweeps old files) and opens the share sheet.
     */
    fun share(context: Context, bitmap: Bitmap, chooserTitle: String) {
        val artifact = AndroidShareArtifactManager.create(
            context = context,
            requestedFileName = "quote-card.png",
            write = { output -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, output) },
        )
        val intent = AndroidShareArtifactManager.buildShareIntent(artifact = artifact, mimeType = "image/png")
        context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
