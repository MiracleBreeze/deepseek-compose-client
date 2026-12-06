package com.yg.dsnative.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * 一条附件。图片压成 data URL 直接进请求体；
 * 文本文件读成字符串，作为 fenced code 拼在正文后面。
 */
data class Attachment(
    val id: Long,
    val name: String,
    val mime: String,
    val isImage: Boolean,
    val dataUrl: String = "",
    val text: String = "",
    val thumb: ImageBitmap? = null,
    val sizeLabel: String = "",
)

object AttachmentLoader {

    private const val MAX_EDGE = 1568
    private const val TEXT_LIMIT = 120_000

    suspend fun load(ctx: Context, uri: Uri, textOnly: Boolean): Attachment? =
        withContext(Dispatchers.IO) {
            val resolver = ctx.contentResolver
            var name = "file"
            var size = 0L
            runCatching {
                resolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (ni >= 0) c.getString(ni)?.let { name = it }
                        val si = c.getColumnIndex(OpenableColumns.SIZE)
                        if (si >= 0) size = c.getLong(si)
                    }
                }
            }
            val mime = runCatching { resolver.getType(uri) }.getOrNull() ?: "application/octet-stream"
            val raw = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                ?: return@withContext null
            build(name, mime, if (size > 0) size else raw.size.toLong(), raw, textOnly)
        }

    /** 直接读本地文件（调试入口 / 未来做「最近文件」用） */
    suspend fun loadFromFile(file: java.io.File, textOnly: Boolean): Attachment? =
        withContext(Dispatchers.IO) {
            if (!file.isFile || !file.canRead()) return@withContext null
            val raw = runCatching { file.readBytes() }.getOrNull() ?: return@withContext null
            val mime = guessMime(file.name)
            build(file.name, mime, raw.size.toLong(), raw, textOnly)
        }

    private fun guessMime(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "md", "txt", "json", "kt", "java", "py", "js", "ts", "css", "html", "xml", "yml", "yaml", "log" ->
                "text/plain"
            else -> "application/octet-stream"
        }
    }

    private fun build(
        name: String,
        mime: String,
        size: Long,
        raw: ByteArray,
        textOnly: Boolean,
    ): Attachment? {
        val isImage = mime.startsWith("image/") && !textOnly
        if (isImage) {
            val bmp = decodeScaled(raw, MAX_EDGE) ?: return null
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            val jpg = out.toByteArray()
            return Attachment(
                id = System.nanoTime(),
                name = name,
                mime = "image/jpeg",
                isImage = true,
                dataUrl = "data:image/jpeg;base64," + Base64.encodeToString(jpg, Base64.NO_WRAP),
                thumb = bmp.asImageBitmap(),
                sizeLabel = human(jpg.size.toLong()),
            )
        }
        val txt = runCatching { String(raw, Charsets.UTF_8) }.getOrNull() ?: return null
        if (txt.any { it.code == 0 }) return null
        return Attachment(
            id = System.nanoTime(),
            name = name,
            mime = mime,
            isImage = false,
            text = txt.take(TEXT_LIMIT),
            sizeLabel = human(size),
        )
    }

    private fun decodeScaled(bytes: ByteArray, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxEdge * 2 || bounds.outHeight / sample > maxEdge * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val longEdge = maxOf(decoded.width, decoded.height)
        if (longEdge <= maxEdge) return decoded
        val scale = maxEdge.toFloat() / longEdge
        val w = (decoded.width * scale).toInt().coerceAtLeast(1)
        val h = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(decoded, w, h, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun human(bytes: Long): String = when {
        bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / 1024f / 1024f)
        bytes >= 1024 -> "${bytes / 1024} KB"
        else -> "$bytes B"
    }
}
