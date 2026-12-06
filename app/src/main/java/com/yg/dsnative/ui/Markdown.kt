package com.yg.dsnative.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

sealed interface MdBlock {
    data class Heading(val level: Int, val text: AnnotatedString) : MdBlock
    data class Para(val text: AnnotatedString) : MdBlock
    data class Code(val lang: String, val code: String) : MdBlock
    data class Bullets(val items: List<AnnotatedString>, val ordered: Boolean, val start: Int) : MdBlock
    data class Quote(val text: AnnotatedString) : MdBlock
    data object Rule : MdBlock
}

private class InlineCtx(
    val accent: Color,
    val codeFg: Color,
    val inlineBg: Color,
)

/** 逐行状态机。未闭合的代码围栏按"仍在流式输出"处理，不会把内容吞掉。 */
fun parseMarkdown(
    src: String,
    accent: Color,
    codeFg: Color,
    inlineBg: Color,
): List<MdBlock> {
    val ctx = InlineCtx(accent, codeFg, inlineBg)
    val blocks = ArrayList<MdBlock>()
    val lines = src.split('\n')
    var i = 0
    val para = StringBuilder()

    fun flushPara() {
        if (para.isNotBlank()) {
            blocks.add(MdBlock.Para(inline(para.toString().trim(), ctx)))
        }
        para.setLength(0)
    }

    while (i < lines.size) {
        val raw = lines[i]
        val line = raw.trimEnd()
        val trimmed = line.trimStart()

        if (trimmed.startsWith("```")) {
            flushPara()
            val lang = trimmed.removePrefix("```").trim()
            val body = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                body.append(lines[i]).append('\n')
                i++
            }
            i++
            blocks.add(MdBlock.Code(lang, body.toString().trimEnd('\n')))
            continue
        }

        if (trimmed.isEmpty()) {
            flushPara()
            i++
            continue
        }

        val headingMatch = Regex("^(#{1,6})\\s+(.*)$").find(trimmed)
        if (headingMatch != null) {
            flushPara()
            blocks.add(
                MdBlock.Heading(
                    headingMatch.groupValues[1].length,
                    inline(headingMatch.groupValues[2], ctx),
                )
            )
            i++
            continue
        }

        if (Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(trimmed)) {
            flushPara()
            blocks.add(MdBlock.Rule)
            i++
            continue
        }

        if (trimmed.startsWith(">")) {
            flushPara()
            val body = StringBuilder()
            while (i < lines.size && lines[i].trimStart().startsWith(">")) {
                body.append(lines[i].trimStart().removePrefix(">").trim()).append('\n')
                i++
            }
            blocks.add(MdBlock.Quote(inline(body.toString().trim(), ctx)))
            continue
        }

        val bulletMatch = Regex("^([-*+])\\s+(.*)$").find(trimmed)
        val orderedMatch = Regex("^(\\d{1,3})[.)]\\s+(.*)$").find(trimmed)
        if (bulletMatch != null || orderedMatch != null) {
            flushPara()
            val ordered = orderedMatch != null
            val start = orderedMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
            val items = ArrayList<AnnotatedString>()
            while (i < lines.size) {
                val t = lines[i].trimStart()
                val b = Regex("^([-*+])\\s+(.*)$").find(t)
                val o = Regex("^(\\d{1,3})[.)]\\s+(.*)$").find(t)
                if (ordered && o != null) {
                    items.add(inline(o.groupValues[2], ctx))
                    i++
                } else if (!ordered && b != null) {
                    items.add(inline(b.groupValues[2], ctx))
                    i++
                } else if (t.isNotBlank() && (t.startsWith("  ") || t.startsWith("\t"))) {
                    if (items.isNotEmpty()) {
                        val last = items.removeAt(items.size - 1)
                        items.add(inline(last.text + " " + t.trim(), ctx))
                    }
                    i++
                } else {
                    break
                }
            }
            blocks.add(MdBlock.Bullets(items, ordered, start))
            continue
        }

        if (para.isNotEmpty()) para.append('\n')
        para.append(line)
        i++
    }
    flushPara()
    return blocks
}

private fun inline(src: String, ctx: InlineCtx): AnnotatedString =
    buildAnnotatedString { emitInline(src, ctx, 0) }

private fun AnnotatedString.Builder.emitInline(src: String, ctx: InlineCtx, depth: Int) {
    var i = 0
    while (i < src.length) {
        val c = src[i]

        if (c == '`') {
            val end = src.indexOf('`', i + 1)
            if (end > i) {
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        color = ctx.codeFg,
                        background = ctx.inlineBg,
                    )
                )
                append(src.substring(i + 1, end))
                pop()
                i = end + 1
                continue
            }
        }

        if (c == '*' && i + 1 < src.length && src[i + 1] == '*') {
            val end = src.indexOf("**", i + 2)
            if (end > i + 2 && depth < 3) {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                emitInline(src.substring(i + 2, end), ctx, depth + 1)
                pop()
                i = end + 2
                continue
            }
        }

        if (c == '~' && i + 1 < src.length && src[i + 1] == '~') {
            val end = src.indexOf("~~", i + 2)
            if (end > i + 2 && depth < 3) {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                emitInline(src.substring(i + 2, end), ctx, depth + 1)
                pop()
                i = end + 2
                continue
            }
        }

        if (c == '*') {
            val end = src.indexOf('*', i + 1)
            if (end > i + 1 && depth < 3 && src[i + 1] != ' ') {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                emitInline(src.substring(i + 1, end), ctx, depth + 1)
                pop()
                i = end + 1
                continue
            }
        }

        if (c == '[') {
            val close = src.indexOf(']', i + 1)
            if (close > i && close + 1 < src.length && src[close + 1] == '(') {
                val closeParen = src.indexOf(')', close + 2)
                if (closeParen > close) {
                    val label = src.substring(i + 1, close)
                    val url = src.substring(close + 2, closeParen)
                    pushStringAnnotation("URL", url)
                    pushStyle(
                        SpanStyle(
                            color = ctx.accent,
                            textDecoration = TextDecoration.Underline,
                        )
                    )
                    append(label)
                    pop()
                    pop()
                    i = closeParen + 1
                    continue
                }
            }
        }

        append(c)
        i++
    }
}

/** 标题字号照抄 --dsw-font-markdown-h1..h4 */
private fun headingStyle(level: Int): androidx.compose.ui.text.TextStyle = when (level) {
    1 -> DsType.body.copy(fontSize = 24.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
    2 -> DsType.body.copy(fontSize = 22.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
    3 -> DsType.body.copy(fontSize = 20.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    4 -> DsType.body.copy(fontSize = 16.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
    else -> DsType.body.copy(fontWeight = FontWeight.SemiBold)
}

@Composable
fun MarkdownBody(
    source: String,
    modifier: Modifier = Modifier,
    accent: Color = LocalDs.current.accent,
    textColor: Color = LocalDs.current.text,
    codeBg: Color = LocalDs.current.codeBg,
    inlineBg: Color = LocalDs.current.inlineCode,
) {
    val blocks = remember(source, accent, codeBg, inlineBg, textColor) {
        parseMarkdown(source, accent, textColor, inlineBg)
    }
    Column(modifier = modifier) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is MdBlock.Heading -> {
                    Text(
                        text = block.text,
                        style = headingStyle(block.level),
                        color = textColor,
                        modifier = Modifier.padding(top = if (index == 0) 0.dp else 16.dp, bottom = 8.dp),
                    )
                }

                is MdBlock.Para -> {
                    Text(
                        text = block.text,
                        style = DsType.body,
                        color = textColor,
                        modifier = Modifier.padding(top = if (index == 0) 0.dp else 12.dp),
                    )
                }

                is MdBlock.Code -> {
                    Column(
                        modifier = Modifier
                            .padding(top = if (index == 0) 0.dp else 12.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(codeBg)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (block.lang.isNotBlank()) {
                            Text(
                                text = block.lang,
                                style = DsType.xs,
                                color = LocalDs.current.textCaption,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Text(
                                text = block.code,
                                style = DsType.mono,
                                color = textColor,
                            )
                        }
                    }
                }

                is MdBlock.Bullets -> {
                    Column(modifier = Modifier.padding(top = if (index == 0) 0.dp else 12.dp)) {
                        block.items.forEachIndexed { idx, item ->
                            Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                Text(
                                    text = if (block.ordered) "${block.start + idx}." else "•",
                                    style = DsType.body,
                                    color = LocalDs.current.textTertiary,
                                    modifier = Modifier.widthIn(min = 22.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(text = item, style = DsType.body, color = textColor)
                            }
                        }
                    }
                }

                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .padding(top = if (index == 0) 0.dp else 12.dp)
                            .fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(24.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accent.copy(alpha = 0.35f))
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = block.text,
                            style = DsType.body,
                            color = LocalDs.current.textSecondary,
                        )
                    }
                }

                MdBlock.Rule -> {
                    Spacer(Modifier.height(if (index == 0) 0.dp else 16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(LocalDs.current.border)
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

/** 复制/分享用：把 Markdown 洗成纯文本，官方复制出来的就是不带标记的。 */
fun markdownToPlain(src: String): String {
    val out = StringBuilder()
    var inFence = false
    src.split('\n').forEach { rawLine ->
        val t = rawLine.trimEnd()
        val trimmed = t.trimStart()
        if (trimmed.startsWith("```")) {
            inFence = !inFence
            return@forEach
        }
        if (inFence) {
            out.append(t).append('\n')
            return@forEach
        }
        var line = t
        // 标题
        line = line.replace(Regex("^#{1,6}\\s+"), "")
        // 引用
        line = line.replace(Regex("^>\\s?"), "")
        // 无序列表 → ·
        line = line.replace(Regex("^([-*+])\\s+"), "· ")
        // 分隔线
        if (Regex("^(-{3,}|\\*{3,}|_{3,})$").matches(line.trim())) return@forEach
        // 行内
        line = line.replace(Regex("`([^`]*)`"), "$1")
        line = line.replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
        line = line.replace(Regex("__([^_]+)__"), "$1")
        line = line.replace(Regex("~~([^~]+)~~"), "$1")
        line = line.replace(Regex("\\*([^*\\n]+)\\*"), "$1")
        line = line.replace(Regex("\\[([^\\]]+)\\]\\(([^)]+)\\)"), "$1 ($2)")
        out.append(line).append('\n')
    }
    return out.toString().replace(Regex("\n{3,}"), "\n\n").trim()
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text = text, style = DsType.bodySmall, color = LocalDs.current.textTertiary)
    }
}
