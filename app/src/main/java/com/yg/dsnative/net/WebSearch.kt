package com.yg.dsnative.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Exa 检索。仅当用户填了 Exa key 且开启联网搜索时使用。 */
object WebSearch {

    suspend fun exa(query: String, key: String, count: Int = 4): String = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("query", query)
            put("numResults", count)
            put(
                "contents",
                JSONObject().put("text", JSONObject().put("maxCharacters", 900)),
            )
        }
        val conn = (URL("https://api.exa.ai/search").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 40_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-api-key", key)
        }
        try {
            conn.outputStream.use { it.write(payload.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) return@withContext "搜索失败：HTTP $code ${text.take(200)}"
            format(text, count)
        } catch (t: Throwable) {
            "搜索失败：${t.message}"
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun format(json: String, count: Int): String {
        val root = runCatching { JSONObject(json) }.getOrNull()
            ?: return "搜索无结果"
        val arr = root.optJSONArray("results") ?: return "搜索无结果"
        val sb = StringBuilder()
        sb.append("以下是联网搜索结果，请据此回答，并在句末标注来源编号：\n\n")
        var n = 0
        for (i in 0 until arr.length()) {
            if (n >= count) break
            val r = arr.optJSONObject(i) ?: continue
            val title = r.optString("title").ifBlank { r.optString("url") }
            val url = r.optString("url")
            val bodyText = r.optString("text").replace("\n", " ").take(700)
            if (url.isBlank()) continue
            n++
            sb.append("[$n] $title\n$url\n$bodyText\n\n")
        }
        if (n == 0) return "搜索无结果"
        return sb.toString().trim()
    }

    /** 供 UI 展示的检索条目 */
    data class Hit(val title: String, val url: String)

    fun hits(json: String): List<Hit> {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("results") ?: return emptyList()
        val out = ArrayList<Hit>()
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            out.add(Hit(r.optString("title").ifBlank { r.optString("url") }, r.optString("url")))
        }
        return out
    }
}
