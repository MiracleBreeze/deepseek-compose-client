package com.yg.dsnative.ui.anim

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yg.dsnative.ui.LocalDs
import kotlin.math.PI
import kotlin.math.sin

/**
 * 思考环。参数取自官方 App 逆向出来的 think-ring-final：
 * 呼吸周期 433ms、线性自转 1100ms、环口留 78° 缺口、圆头笔帽。
 */
@Composable
fun ThinkRing(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    color: Color = LocalDs.current.accent,
) {
    val t = rememberInfiniteTransition(label = "think")
    val spin by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "spin",
    )
    val breath by t.animateFloat(
        initialValue = 0.84f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(433, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "breath",
    )

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                rotationZ = spin
                scaleX = breath
                scaleY = breath
            }
    ) {
        val w = this.size.width
        val stroke = w * 0.16f
        val inset = stroke / 2f
        val arcSize = Size(w - stroke, w - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(
            brush = Brush.sweepGradient(
                0f to Color.Transparent,
                0.55f to color.copy(alpha = 0.35f),
                1f to color,
            ),
            startAngle = 0f,
            sweepAngle = 282f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/** 三点脉冲。相位各错 0.16，形状用 sin 钟形而不是线性，才有"呼吸"而不是"闪烁"。 */
@Composable
fun PulsatingDots(
    modifier: Modifier = Modifier,
    color: Color = LocalDs.current.accent,
    dotSize: Dp = 5.dp,
    gap: Dp = 4.dp,
) {
    val t = rememberInfiniteTransition(label = "dots")
    val clock by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing)),
        label = "clock",
    )
    Canvas(modifier = modifier.size(width = dotSize * 3 + gap * 2, height = dotSize)) {
        val d = dotSize.toPx()
        val g = gap.toPx()
        for (i in 0 until 3) {
            val phase = (clock + i * 0.16f) % 1f
            val pulse = ((sin(phase * 2f * PI - PI / 2).toFloat() + 1f) / 2f)
            val scale = 0.62f + 0.38f * pulse
            val alpha = 0.3f + 0.7f * pulse
            val cx = i * (d + g) + d / 2f
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = d / 2f * scale,
                center = Offset(cx, this.size.height / 2f),
            )
        }
    }
}

/** 用 SrcIn 混合把渐变蒙在文字上做微光扫过，不依赖任何实验 API。 */
@Composable
fun ShimmerLabel(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    base: Color = LocalDs.current.textTertiary,
    highlight: Color = LocalDs.current.accent,
) {
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "x",
    )
    Text(
        text = text,
        style = style.copy(color = base),
        modifier = modifier.drawWithContent {
            drawContent()
            val w = size.width
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, highlight, Color.Transparent),
                    start = Offset(w * (x - 0.35f), 0f),
                    end = Offset(w * (x + 0.35f), size.height),
                ),
                blendMode = BlendMode.SrcIn,
            )
        },
    )
}

/**
 * 流式文字。新增的那一段字符从 0.35 透明度淡入到 1，
 * 只给尾巴上样式，长回答也不会掉帧。
 */
@Composable
fun StreamingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = LocalDs.current.text,
    tail: Int = 14,
): AnnotatedString {
    var lastLen by remember { mutableIntStateOf(text.length) }
    var flash by remember { mutableFloatStateOf(1f) }
    var flashFrom by remember { mutableIntStateOf(0) }

    LaunchedEffect(text.length) {
        if (text.length > lastLen) {
            flashFrom = lastLen
            flash = 0f
            val start = System.nanoTime()
            while (true) {
                val p = ((System.nanoTime() - start) / 1_000_000f) / 220f
                if (p >= 1f) {
                    flash = 1f
                    break
                }
                flash = p
                kotlinx.coroutines.delay(16)
            }
            lastLen = text.length
        } else if (text.length < lastLen) {
            lastLen = text.length
            flash = 1f
        }
    }

    return remember(text, flash, color) {
        if (flash >= 0.999f) {
            buildAnnotatedString { append(text); addStyle(SpanStyle(color = color), 0, text.length) }
        } else {
            buildAnnotatedString {
                append(text)
                addStyle(SpanStyle(color = color), 0, text.length)
                val from = flashFrom.coerceIn(0, text.length)
                val to = text.length
                val span = to - from
                if (span > 0) {
                    val bands = 5
                    for (b in 0 until bands) {
                        val s = from + span * b / bands
                        val e = from + span * (b + 1) / bands
                        val local = (b + 1f) / bands
                        val a = (0.30f + 0.70f * (flash * 0.6f + local * 0.4f)).coerceIn(0f, 1f)
                        addStyle(SpanStyle(color = color.copy(alpha = a)), s, e)
                    }
                }
            }
        }
    }
}

@Composable
fun TypingCursor(color: Color = LocalDs.current.accent) {
    val t = rememberInfiniteTransition(label = "cursor")
    val a by t.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "a",
    )
    Box(modifier = Modifier.size(7.dp, 16.dp)) {
        Canvas(modifier = Modifier.size(7.dp, 16.dp)) {
            drawRoundRect(
                color = color.copy(alpha = a),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f),
            )
        }
    }
}

/** 智能搜索的地球图标：圆 + 赤道 + 经线椭圆 */
@Composable
fun GlobeIcon(size: Dp = 15.dp, tint: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val r = minOf(w, h) / 2f - 1f
        val c = Offset(w / 2f, h / 2f)
        val sw = 1.4f
        drawCircle(tint, radius = r, center = c, style = Stroke(sw))
        drawLine(tint, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = sw)
        drawOval(
            color = tint,
            topLeft = Offset(c.x - r * 0.46f, c.y - r),
            size = Size(r * 0.92f, r * 2f),
            style = Stroke(sw),
        )
    }
}

/** 深度思考关闭时的静态环（不转） */
@Composable
fun RingGlyph(size: Dp = 13.dp, tint: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val stroke = w * 0.16f
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 282f,
            useCenter = false,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(w - stroke, w - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

/** 复制图标：两个错位圆角矩形 */
@Composable
fun CopyGlyph(size: Dp = 16.dp, tint: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val sw = w * 0.09f
        val box = w * 0.52f
        val r = w * 0.14f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.30f, w * 0.14f),
            size = Size(box, box),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
            style = Stroke(sw),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.14f, w * 0.30f),
            size = Size(box, box),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
            style = Stroke(sw),
        )
    }
}

/** 语音按钮：三根高低竖条 */
@Composable
fun VoiceGlyph(size: Dp = 16.dp, tint: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val bw = w * 0.13f
        val heights = listOf(0.42f, 0.78f, 0.55f)
        heights.forEachIndexed { i, frac ->
            val cx = w * (0.28f + i * 0.22f)
            val bh = h * frac
            drawRoundRect(
                color = tint,
                topLeft = Offset(cx - bw / 2f, (h - bh) / 2f),
                size = Size(bw, bh),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(bw / 2f, bw / 2f),
            )
        }
    }
}

/** 免打扰铃铛：铃体 + 斜杠 */
@Composable
fun BellOffGlyph(size: Dp = 19.dp, tint: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        // 铃体（圆角梯形近似）
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.30f, h * 0.62f)
            lineTo(w * 0.30f, h * 0.44f)
            cubicTo(w * 0.30f, h * 0.26f, w * 0.42f, h * 0.18f, w * 0.50f, h * 0.18f)
            cubicTo(w * 0.58f, h * 0.18f, w * 0.70f, h * 0.26f, w * 0.70f, h * 0.44f)
            lineTo(w * 0.70f, h * 0.62f)
            lineTo(w * 0.78f, h * 0.70f)
            lineTo(w * 0.22f, h * 0.70f)
            close()
        }
        drawPath(path, tint, style = Stroke(sw))
        drawLine(
            color = tint,
            start = Offset(w * 0.22f, h * 0.82f),
            end = Offset(w * 0.78f, h * 0.82f),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.24f, h * 0.20f),
            end = Offset(w * 0.76f, h * 0.80f),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun CenteredDots(color: Color = LocalDs.current.accent) {
    Box(contentAlignment = Alignment.Center) {
        PulsatingDots(color = color)
    }
}
