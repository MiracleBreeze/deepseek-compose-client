package com.yg.dsnative.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 把一条回答渲染成一张分享图。
 * 不截屏、不依赖当前滚动位置，所以再长的回答也能完整出图。
 */
object ShareCard {

    private const val WIDTH_DP = 360f
    private const val PAD_DP = 20f
    private const val RADIUS_DP = 16f

    fun render(
        ctx: Context,
        markdown: String,
        dark: Boolean,
        accent: Int,
        textColor: Int,
        subColor: Int,
    ): File {
        val density = ctx.resources.displayMetrics.density
        val widthPx = (WIDTH_DP * density).toInt()
        val pad = PAD_DP * density
        val contentW = (widthPx - pad * 2).toInt()

        val body = TextPaint().apply {
            isAntiAlias = true
            textSize = 15f * density
            color = textColor
        }
        val plain = markdownToPlain(markdown)
        val layout = StaticLayout.Builder
            .obtain(plain, 0, plain.length, body, contentW)
            .setLineSpacing(6f * density, 1f)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()

        val footerPaint = TextPaint().apply {
            isAntiAlias = true
            textSize = 11f * density
            color = subColor
        }
        val footer = "DeepSeek · " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val footerH = 18f * density

        val heightPx = (layout.height + pad * 2 + footerH * 2).toInt()
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bg = Paint().apply {
            isAntiAlias = true
            color = if (dark) Color.parseColor("#151515") else Color.parseColor("#FFFFFF")
        }
        canvas.drawRoundRect(
            RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()),
            RADIUS_DP * density, RADIUS_DP * density, bg,
        )

        // 顶部品牌条
        val accentPaint = Paint().apply {
            isAntiAlias = true
            color = accent
        }
        canvas.drawRoundRect(
            RectF(pad, pad * 0.55f, pad + 2.5f * density, pad * 0.55f + 12f * density),
            1.5f * density, 1.5f * density, accentPaint,
        )

        canvas.save()
        canvas.translate(pad, pad + 8f * density)
        layout.draw(canvas)
        canvas.restore()

        canvas.drawText(footer, pad, heightPx - pad * 0.7f, footerPaint)

        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "ds-${System.currentTimeMillis()}.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return f
    }
}
