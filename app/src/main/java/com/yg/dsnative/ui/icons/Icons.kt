package com.yg.dsnative.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 官方 App 的图标全是细线描边（stroke≈1.6dp、圆头圆角），
 * Material 那套是实心填充，形状和笔重都不对，所以这里全部手绘。
 */

private const val SW = 0.082f // 相对尺寸的线宽

@Composable
private fun G(size: Dp, block: DrawScope.(Float, Float) -> Unit) {
    Canvas(modifier = Modifier.size(size)) { block(this.size.width, this.size.height) }
}

private fun DrawScope.line(
    x1: Float, y1: Float, x2: Float, y2: Float,
    tint: Color, sw: Float,
) = drawLine(tint, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)

// ---------------------------------------------------------------- 顶栏

@Composable
fun IcMenu(size: Dp = 20.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    listOf(0.26f, 0.5f, 0.74f).forEach { f ->
        line(w * 0.14f, h * f, w * 0.86f, h * f, tint, sw)
    }
}

@Composable
fun IcBellOff(size: Dp = 20.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    val bell = Path().apply {
        moveTo(w * 0.28f, h * 0.60f)
        lineTo(w * 0.28f, h * 0.44f)
        cubicTo(w * 0.28f, h * 0.26f, w * 0.38f, h * 0.16f, w * 0.50f, h * 0.16f)
        cubicTo(w * 0.62f, h * 0.16f, w * 0.72f, h * 0.26f, w * 0.72f, h * 0.44f)
        lineTo(w * 0.72f, h * 0.60f)
        lineTo(w * 0.82f, h * 0.70f)
        lineTo(w * 0.18f, h * 0.70f)
        close()
    }
    drawPath(bell, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    line(w * 0.30f, h * 0.80f, w * 0.70f, h * 0.80f, tint, sw)
    line(w * 0.22f, h * 0.18f, w * 0.80f, h * 0.84f, tint, sw)
}

@Composable
fun IcPlusCircle(size: Dp = 20.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    drawCircle(tint, radius = w * 0.40f, center = Offset(w / 2f, h / 2f), style = Stroke(sw))
    line(w * 0.50f, h * 0.32f, w * 0.50f, h * 0.68f, tint, sw)
    line(w * 0.32f, h * 0.50f, w * 0.68f, h * 0.50f, tint, sw)
}

@Composable
fun IcPlus(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    line(w * 0.50f, h * 0.20f, w * 0.50f, h * 0.80f, tint, sw)
    line(w * 0.20f, h * 0.50f, w * 0.80f, h * 0.50f, tint, sw)
}

// ---------------------------------------------------------------- 输入区

@Composable
fun IcVoice(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    val heights = listOf(0.34f, 0.66f, 0.92f, 0.66f, 0.34f)
    heights.forEachIndexed { i, frac ->
        val x = w * (0.16f + i * 0.17f)
        val half = h * frac / 2f
        line(x, h / 2f - half, x, h / 2f + half, tint, sw)
    }
}

@Composable
fun IcSendArrow(size: Dp = 16.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW * 1.15f
    line(w * 0.22f, h * 0.50f, w * 0.78f, h * 0.50f, tint, sw)
    line(w * 0.56f, h * 0.26f, w * 0.80f, h * 0.50f, tint, sw)
    line(w * 0.56f, h * 0.74f, w * 0.80f, h * 0.50f, tint, sw)
}

@Composable
fun IcGlobe(size: Dp = 16.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    val r = w * 0.38f
    val c = Offset(w / 2f, h / 2f)
    drawCircle(tint, radius = r, center = c, style = Stroke(sw))
    line(c.x - r, c.y, c.x + r, c.y, tint, sw)
    drawOval(
        color = tint,
        topLeft = Offset(c.x - r * 0.46f, c.y - r),
        size = Size(r * 0.92f, r * 2f),
        style = Stroke(sw),
    )
}

// ---------------------------------------------------------------- 消息动作

@Composable
fun IcCopy(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    val box = w * 0.50f
    val r = w * 0.13f
    drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.32f, h * 0.16f),
        size = Size(box, box),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(sw),
    )
    drawRoundRect(
        color = tint,
        topLeft = Offset(w * 0.16f, h * 0.32f),
        size = Size(box, box),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(sw),
    )
}

@Composable
fun IcThumbUp(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    val palm = Path().apply {
        moveTo(w * 0.34f, h * 0.50f)
        lineTo(w * 0.34f, h * 0.82f)
        lineTo(w * 0.76f, h * 0.82f)
        lineTo(w * 0.84f, h * 0.50f)
        lineTo(w * 0.50f, h * 0.50f)
    }
    drawPath(palm, tint, style = Stroke(sw, join = StrokeJoin.Round))
    val thumb = Path().apply {
        moveTo(w * 0.34f, h * 0.52f)
        lineTo(w * 0.34f, h * 0.30f)
        cubicTo(w * 0.34f, h * 0.18f, w * 0.44f, h * 0.14f, w * 0.50f, h * 0.22f)
        lineTo(w * 0.56f, h * 0.50f)
    }
    drawPath(thumb, tint, style = Stroke(sw, join = StrokeJoin.Round))
    line(w * 0.16f, h * 0.50f, w * 0.34f, h * 0.50f, tint, sw)
    line(w * 0.16f, h * 0.50f, w * 0.16f, h * 0.82f, tint, sw)
}

@Composable
fun IcThumbDown(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    scale(1f, -1f, pivot = Offset(w / 2f, h / 2f)) {
        val sw = w * SW
        val palm = Path().apply {
            moveTo(w * 0.34f, h * 0.50f)
            lineTo(w * 0.34f, h * 0.82f)
            lineTo(w * 0.76f, h * 0.82f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.50f)
        }
        drawPath(palm, tint, style = Stroke(sw, join = StrokeJoin.Round))
        val thumb = Path().apply {
            moveTo(w * 0.34f, h * 0.52f)
            lineTo(w * 0.34f, h * 0.30f)
            cubicTo(w * 0.34f, h * 0.18f, w * 0.44f, h * 0.14f, w * 0.50f, h * 0.22f)
            lineTo(w * 0.56f, h * 0.50f)
        }
        drawPath(thumb, tint, style = Stroke(sw, join = StrokeJoin.Round))
        line(w * 0.16f, h * 0.50f, w * 0.34f, h * 0.50f, tint, sw)
        line(w * 0.16f, h * 0.50f, w * 0.16f, h * 0.82f, tint, sw)
    }
}

@Composable
fun IcSpeaker(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    val body = Path().apply {
        moveTo(w * 0.14f, h * 0.38f)
        lineTo(w * 0.30f, h * 0.38f)
        lineTo(w * 0.46f, h * 0.20f)
        lineTo(w * 0.46f, h * 0.80f)
        lineTo(w * 0.30f, h * 0.62f)
        lineTo(w * 0.14f, h * 0.62f)
        close()
    }
    drawPath(body, tint, style = Stroke(sw, join = StrokeJoin.Round))
    drawArc(
        color = tint,
        startAngle = -52f,
        sweepAngle = 104f,
        useCenter = false,
        topLeft = Offset(w * 0.42f, h * 0.26f),
        size = Size(w * 0.32f, h * 0.48f),
        style = Stroke(sw, cap = StrokeCap.Round),
    )
}

@Composable
fun IcShare(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    val tray = Path().apply {
        moveTo(w * 0.26f, h * 0.52f)
        lineTo(w * 0.26f, h * 0.84f)
        lineTo(w * 0.80f, h * 0.84f)
        lineTo(w * 0.80f, h * 0.52f)
    }
    drawPath(tray, tint, style = Stroke(sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
    line(w * 0.52f, h * 0.62f, w * 0.52f, h * 0.18f, tint, sw)
    line(w * 0.34f, h * 0.36f, w * 0.52f, h * 0.18f, tint, sw)
    line(w * 0.70f, h * 0.36f, w * 0.52f, h * 0.18f, tint, sw)
}

/** 官方那个「列表/上下文」图标：三行，左边带小方块 */
@Composable
fun IcListBlock(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    listOf(0.28f, 0.50f, 0.72f).forEach { f ->
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.16f, h * f - w * 0.06f),
            size = Size(w * 0.13f, w * 0.13f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
            style = Stroke(sw * 0.9f),
        )
        line(w * 0.40f, h * f, w * 0.84f, h * f, tint, sw)
    }
}

@Composable
fun IcRefresh(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    drawArc(
        color = tint,
        startAngle = 55f,
        sweepAngle = 285f,
        useCenter = false,
        topLeft = Offset(w * 0.16f, h * 0.16f),
        size = Size(w * 0.68f, h * 0.68f),
        style = Stroke(sw, cap = StrokeCap.Round),
    )
    line(w * 0.56f, h * 0.10f, w * 0.80f, h * 0.26f, tint, sw)
    line(w * 0.80f, h * 0.26f, w * 0.62f, h * 0.36f, tint, sw)
}

// ---------------------------------------------------------------- 设置页

@Composable
fun IcClose(size: Dp = 12.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW * 1.2f
    line(w * 0.26f, h * 0.26f, w * 0.74f, h * 0.74f, tint, sw)
    line(w * 0.74f, h * 0.26f, w * 0.26f, h * 0.74f, tint, sw)
}

@Composable
fun IcChevronDown(size: Dp = 14.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW * 1.05f
    line(w * 0.24f, h * 0.38f, w * 0.50f, h * 0.64f, tint, sw)
    line(w * 0.50f, h * 0.64f, w * 0.76f, h * 0.38f, tint, sw)
}

@Composable
fun IcChevronRight(size: Dp = 16.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    line(w * 0.38f, h * 0.24f, w * 0.64f, h * 0.50f, tint, sw)
    line(w * 0.64f, h * 0.50f, w * 0.38f, h * 0.76f, tint, sw)
}

@Composable
fun IcBackCircle(size: Dp = 30.dp, tint: Color) = G(size) { w, h ->
    val sw = w * 0.055f
    drawCircle(tint, radius = w * 0.46f, center = Offset(w / 2f, h / 2f), style = Stroke(sw))
    line(w * 0.56f, h * 0.34f, w * 0.42f, h * 0.50f, tint, sw)
    line(w * 0.42f, h * 0.50f, w * 0.56f, h * 0.66f, tint, sw)
}

@Composable
fun IcUser(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    drawCircle(tint, radius = w * 0.17f, center = Offset(w / 2f, h * 0.32f), style = Stroke(sw))
    drawArc(
        color = tint,
        startAngle = 190f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(w * 0.20f, h * 0.52f),
        size = Size(w * 0.60f, h * 0.52f),
        style = Stroke(sw, cap = StrokeCap.Round),
    )
}

@Composable
fun IcDatabase(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    val rx = w * 0.30f
    drawOval(
        color = tint,
        topLeft = Offset(w * 0.20f, h * 0.16f),
        size = Size(rx * 2f, h * 0.22f),
        style = Stroke(sw),
    )
    line(w * 0.20f, h * 0.27f, w * 0.20f, h * 0.74f, tint, sw)
    line(w * 0.80f, h * 0.27f, w * 0.80f, h * 0.74f, tint, sw)
    drawArc(
        color = tint, startAngle = 0f, sweepAngle = 180f, useCenter = false,
        topLeft = Offset(w * 0.20f, h * 0.63f), size = Size(rx * 2f, h * 0.22f), style = Stroke(sw),
    )
}

@Composable
fun IcPalette(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    drawCircle(tint, radius = w * 0.36f, center = Offset(w / 2f, h / 2f), style = Stroke(sw))
    drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.40f, h * 0.42f))
    drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.62f, h * 0.46f))
    drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.46f, h * 0.64f))
}

@Composable
fun IcSliders(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    listOf(0.30f to 0.62f, 0.50f to 0.38f, 0.70f to 0.56f).forEach { (y, knob) ->
        line(w * 0.16f, h * y, w * 0.84f, h * y, tint, sw)
        drawCircle(tint, radius = w * 0.10f, center = Offset(w * knob, h * y), style = Stroke(sw))
    }
}

@Composable
fun IcChat(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    val b = Path().apply {
        moveTo(w * 0.20f, h * 0.24f)
        lineTo(w * 0.80f, h * 0.24f)
        lineTo(w * 0.80f, h * 0.64f)
        lineTo(w * 0.44f, h * 0.64f)
        lineTo(w * 0.28f, h * 0.80f)
        lineTo(w * 0.28f, h * 0.64f)
        lineTo(w * 0.20f, h * 0.64f)
        close()
    }
    drawPath(b, tint, style = Stroke(sw, join = StrokeJoin.Round))
}

@Composable
fun IcInfo(size: Dp = 18.dp, tint: Color) = G(size) { w, h ->
    val sw = w * SW
    drawCircle(tint, radius = w * 0.38f, center = Offset(w / 2f, h / 2f), style = Stroke(sw))
    line(w * 0.50f, h * 0.44f, w * 0.50f, h * 0.68f, tint, sw)
    drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.50f, h * 0.33f))
}
