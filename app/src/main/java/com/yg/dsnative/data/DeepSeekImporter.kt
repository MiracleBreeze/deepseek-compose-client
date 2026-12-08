package com.yg.dsnative.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.yg.dsnative.vm.Session
import com.yg.dsnative.vm.UiMessage
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream

/**
 * DeepSeek 官方「导出数据」解析器。
 *
 * 支持的格式（用户从 DeepSeek 网页/App 导出的 zip，结构与 ds_output.zip 一致）：
 *   ds_output/
 *     user.json                 账号信息（导入时忽略）
 *     chat_session_index.json   会话索引：[{id,title,pinned,message_count,inserted_at,updated_at}]
 *     <session-id>.json         单个会话：{id,title,pinned,updated_at,messages:[{role,fragments:[{type,content}]}]}
 *
 * 也兼容：直接选中单个会话 JSON、或选中的是整个 zip。
 * fragment 类型：REQUEST/RESPONSE 作为正文，THINKING 作为思考过程，其余类型尽量并入正文，避免丢内容。
 */
data class ParsedExport(
    val sessions: List<Session>,
    val error: String? = null,
)

object DeepSeekImporter {

    fun parse(ctx: Context, uri: Uri): ParsedExport {
        val name = displayName(ctx, uri)
        val bytes = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return ParsedExport(emptyList(), "读不到所选文件")

        return runCatching { parseBytes(name, bytes) }
            .getOrElse { ParsedExport(emptyList(), "解析失败：${it.message ?: it.javaClass.simpleName}") }
    }

    fun parseBytes(name: String, bytes: ByteArray): ParsedExport {
        if (bytes.isEmpty()) return ParsedExport(emptyList(), "文件是空的")

        val files: Map<String, ByteArray> =
            if (isZip(bytes)) unzipJson(bytes) else mapOf(name to bytes)
        if (files.isEmpty()) return ParsedExport(emptyList(), "压缩包里没有找到 JSON 文件")

        // 1) 会话索引：id -> 元数据（标题/置顶/更新时间可能只在索引里）
        val indexMeta = HashMap<String, JSONObject>()
        files.entries.firstOrNull { it.key.substringAfterLast('/') == "chat_session_index.json" }?.let { e ->
            runCatching {
                val arr = JSONArray(String(e.value, Charsets.UTF_8))
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    if (id.isNotBlank()) indexMeta[id] = o
                }
            }
        }

        // 2) 逐个会话文件解析
        val out = ArrayList<Session>()
        var cursor = 0L
        files.forEach { (path, data) ->
            val base = path.substringAfterLast('/')
            if (!base.endsWith(".json", ignoreCase = true)) return@forEach
            if (base == "user.json" || base == "chat_session_index.json") return@forEach
            val obj = runCatching { JSONObject(String(data, Charsets.UTF_8)) }.getOrNull() ?: return@forEach
            if (!obj.has("messages")) return@forEach
            val session = runCatching { toSession(obj, indexMeta, cursor) }.getOrNull() ?: return@forEach
            cursor += session.messages.size + 1
            out.add(session)
        }

        if (out.isEmpty()) {
            return ParsedExport(
                emptyList(),
                "没找到对话数据。请选择 DeepSeek 官方导出的 zip（内含 chat_session_index.json 与会话 JSON）",
            )
        }
        // 新导入的排前面
        return ParsedExport(out.sortedByDescending { it.updatedAt })
    }

    // ------------------------------------------------------------------ 解析单会话

    private fun toSession(o: JSONObject, indexMeta: Map<String, JSONObject>, cursor: Long): Session {
        val rawId = o.optString("id").ifBlank {
            o.optString("conversation_id").ifBlank { o.optString("session_id") }
        }
        val meta = indexMeta[rawId]

        val title = o.optString("title").ifBlank { meta?.optString("title").orEmpty() }.ifBlank { "导入的对话" }
        val pinned = if (o.has("pinned")) o.optBoolean("pinned", false)
        else meta?.optBoolean("pinned", false) ?: false

        val updatedRaw = o.optString("updated_at").ifBlank {
            o.optString("updatedAt").ifBlank { meta?.optString("updated_at").orEmpty() }
        }
        val updatedAt = parseIso(updatedRaw) ?: System.currentTimeMillis()

        val messages = ArrayList<UiMessage>()
        var mid = System.nanoTime() + cursor
        val arr = o.optJSONArray("messages") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            val role = if (m.optString("role").equals("USER", ignoreCase = true)) "user" else "assistant"

            val text = StringBuilder()
            val reasoning = StringBuilder()
            val frags = m.optJSONArray("fragments")
            if (frags != null) {
                for (j in 0 until frags.length()) {
                    val f = frags.optJSONObject(j) ?: continue
                    val type = f.optString("type").uppercase(Locale.US)
                    val content = f.optString("content")
                    when (type) {
                        "REQUEST", "RESPONSE" -> text.append(content)
                        "THINKING" -> reasoning.append(content)
                        "SEARCH", "SEARCH_RESULT", "TOOL_CALL", "TOOL_RESULT", "FILE" -> Unit
                        else -> if (content.isNotBlank()) text.append(content)
                    }
                }
            }
            val t = text.toString()
            val th = reasoning.toString()
            if (t.isBlank() && th.isBlank()) continue
            messages.add(UiMessage(id = mid++, role = role, text = t, reasoning = th))
        }

        val id = rawId.ifBlank { "imported-" + System.nanoTime() }
        return Session(id = id, title = title, updatedAt = updatedAt, pinned = pinned, messages = messages)
    }

    // ------------------------------------------------------------------ 工具

    private fun isZip(b: ByteArray): Boolean =
        b.size >= 2 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()

    /** 只读取出 .json 条目，非 json 直接跳过，控制内存占用。 */
    private fun unzipJson(bytes: ByteArray): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                var guard = 0
                while (entry != null && guard < 100_000) {
                    if (!entry.isDirectory && entry.name.endsWith(".json", ignoreCase = true)) {
                        out[entry.name] = zis.readBytes()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                    guard++
                }
            }
        }
        return out
    }

    private fun parseIso(s: String): Long? {
        if (s.isBlank()) return null
        val patterns = arrayOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
        )
        for (p in patterns) {
            val r = runCatching {
                SimpleDateFormat(p, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(s)?.time
            }.getOrNull()
            if (r != null) return r
        }
        return null
    }

    private fun displayName(ctx: Context, uri: Uri): String {
        var name = "import.json"
        runCatching {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (ni >= 0) c.getString(ni)?.let { name = it }
                }
            }
        }
        return name
    }
}
