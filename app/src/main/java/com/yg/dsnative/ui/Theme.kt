package com.yg.dsnative.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 取自官方 chat-demo 的 theme.css（--dsw-* 那套 design token），不是凭感觉调的。
 *
 * 关键几处：
 *  · 品牌蓝不是 #4D6BFE，是 blue-500 rgb(57,100,254) = #3964FE；暗色用 blue-450 #5686FE
 *  · 暗色底是 neutral-bluish-950 rgb(21,21,23) = #151517，不是纯黑也不是 #17181A
 *  · 用户气泡 亮色是 blue-50 #EDF3FE，暗色是 neutral-850 #2C2C2E（跟输入框同色）
 *  · 正文 16px/28px（行高 1.75），不是 16/25
 *  · 按钮"对比色"填充：亮色 neutral-700 #61666B，暗色 neutral-50 #F9FAFB —— 所以暗色下发送键是白圆
 */
@Immutable
data class DsPalette(
    val bg: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val userBubble: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textCaption: Color,
    val accent: Color,
    val accentSoft: Color,
    val border: Color,
    val borderThin: Color,
    val borderStrong: Color,
    val codeBg: Color,
    val inlineCode: Color,
    val input: Color,
    val contrastFill: Color,
    val contrastLabel: Color,
    val danger: Color,
    val scrim: Color,
)

val LightPalette = DsPalette(
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF9FAFB),      // neutral-bluish-50
    surfaceHigh = Color(0xFFF1F3F5),  // neutral-bluish-75
    userBubble = Color(0xFFEDF3FE),   // blue-50
    text = Color(0xFF0F1115),         // neutral-bluish-1000
    textSecondary = Color(0xFF61666B), // neutral-bluish-700
    textTertiary = Color(0xFF81858C),  // neutral-bluish-600
    textCaption = Color(0xFFADB2B8),   // neutral-bluish-400
    accent = Color(0xFF3964FE),        // blue-500
    accentSoft = Color(0x1F3964FE),
    border = Color(0x1A000000),        // rgba(0,0,0,.10)
    borderThin = Color(0x0A000000),
    borderStrong = Color(0x24000000),
    codeBg = Color(0xFFF9FAFB),
    inlineCode = Color(0xFFEBEEF2),    // neutral-bluish-100
    input = Color(0xFFFFFFFF),
    contrastFill = Color(0xFF61666B),
    contrastLabel = Color(0xFFFFFFFF),
    danger = Color(0xFFEC1313),
    scrim = Color(0x4D000000),
)

val DarkPalette = DsPalette(
    // 以下取值全部来自真机官方 App（2.10.1）像素采样，不是网页 token
    bg = Color(0xFF0F0F0F),           // 页面底
    surface = Color(0xFF242424),      // 输入框 / 气泡
    surfaceHigh = Color(0xFF2A2B2B),
    userBubble = Color(0xFF242424),
    text = Color(0xFFF8F8F8),
    textSecondary = Color(0xFFB8BCC2),
    textTertiary = Color(0xFF8E9094),  // 分组标签 / 已深度思考
    textCaption = Color(0xFF6B6E72),
    accent = Color(0xFF679EFE),        // 选中项文字 / 智能搜索
    accentSoft = Color(0xFF283142),    // 选中项底色 blue-900
    border = Color(0xFF333333),        // 输入框描边
    borderThin = Color(0xFF2A2B2B),    // 侧栏分割线
    borderStrong = Color(0xFF474849),  // 顶栏分割线 / chip 描边
    codeBg = Color(0xFF1A1A1A),
    inlineCode = Color(0xFF242424),
    input = Color(0xFF242424),
    contrastFill = Color(0xFFF8F8F8),
    contrastLabel = Color(0xFF0F0F0F),
    danger = Color(0xFFF25A5A),
    scrim = Color(0x7A000000),
)

val LocalDs = staticCompositionLocalOf { LightPalette }

/** 字号/行高直接照 --dsw-font-* 抄 */
object DsType {
    val body = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 16.sp,
        lineHeight = 28.sp,
    )
    val bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 14.sp,
        lineHeight = 24.sp,
    )
    val xs = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 13.sp,
        lineHeight = 20.sp,
    )
    val title = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val label = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    )
    val mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 13.sp,
        lineHeight = 22.sp,
    )
}

@Composable
fun DsTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.bg,
            surface = palette.bg,
            onPrimary = Color.White,
            onBackground = palette.text,
            onSurface = palette.text,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.bg,
            surface = palette.bg,
            onPrimary = Color.White,
            onBackground = palette.text,
            onSurface = palette.text,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
        )
    }
    CompositionLocalProvider(LocalDs provides palette) {
        MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
    }
}
