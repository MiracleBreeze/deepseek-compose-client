package com.yg.dsnative.net

import com.yg.dsnative.data.Effort
import com.yg.dsnative.data.Provider
import com.yg.dsnative.data.ProviderKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

sealed interface ChatEvent {
    data class Reasoning(val delta: String) : ChatEvent
    data class Text(val delta: String) : ChatEvent
    /** 流式工具调用的碎片，按 index 归并 */
    data class Tool(val index: Int, val id: String?, val name: String?, val args: String?) : ChatEvent
    data object Done : ChatEvent
    data class Failure(val message: String) : ChatEvent
}

data class ToolCall(val id: String, val name: String, val args: String)

data class ChatTurn(
    val role: String, // user / assistant / tool
    val text: String,
    /** data:image/jpeg;base64,… 形式的图片，按协议翻译成各自的多模态块 */
    val images: List<String> = emptyList(),
    val toolCalls: List<ToolCall> = emptyList(),
    val toolCallId: String? = null,
)

data class ChatRequest(
    val provider: Provider,
    val apiKey: String,
    val model: String,
    val effort: Effort,
    val system: String,
    val temperature: Float,
    val maxTokens: Int,
    val turns: List<ChatTurn>,
    val webSearch: Boolean,
)

object Api {

    private const val CONNECT_TIMEOUT = 20_000
    private const val READ_TIMEOUT = 300_000

    private val TOOL_DEF = JSONObject().apply {
        put("type", "function")
        put(
            "function",
            JSONObject()
                .put("name", "web_search")
                .put("description", "搜索互联网获取实时信息。用户问到新闻、价格、天气、最新版本、你不确定的事实时必须调用。")
                .put(
                    "parameters",
                    JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject().put(
                                "query",
                                JSONObject().put("type", "string").put("description", "搜索关键词，尽量精确"),
                            ),
                        )
                        .put("required", JSONArray().put("query")),
                )
        )
    }

    fun endpoint(p: Provider): String {
        val base = p.baseUrl.trimEnd('/')
        return when (p.kind) {
            ProviderKind.DEEPSEEK ->
                if (base.endsWith("/messages")) base else "$base/messages"
            ProviderKind.OPENAI ->
                if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
            ProviderKind.RESPONSES ->
                if (base.endsWith("/responses")) base else "$base/responses"
        }
    }

    fun modelsEndpoint(p: Provider): String = p.baseUrl.trimEnd('/') + "/models"

    // ------------------------------------------------------------------ 请求体

    private fun bodyOpenAi(req: ChatRequest): JSONObject {
        val o = JSONObject()
        o.put("model", req.model)
        o.put("stream", true)
        o.put("temperature", req.temperature.toDouble())
        o.put("max_tokens", req.maxTokens)
        req.effort.openAiValue?.let { o.put("reasoning_effort", it) }

        val msgs = JSONArray()
        if (req.system.isNotBlank()) {
            msgs.put(JSONObject().put("role", "system").put("content", req.system))
        }
        req.turns.forEach { t ->
            when (t.role) {
                "user" -> {
                    if (t.images.isEmpty()) {
                        msgs.put(JSONObject().put("role", "user").put("content", t.text))
                    } else {
                        val content = JSONArray()
                        if (t.text.isNotBlank()) {
                            content.put(JSONObject().put("type", "text").put("text", t.text))
                        }
                        t.images.forEach { url ->
                            content.put(
                                JSONObject().put("type", "image_url")
                                    .put("image_url", JSONObject().put("url", url)),
                            )
                        }
                        msgs.put(JSONObject().put("role", "user").put("content", content))
                    }
                }
                "assistant" -> {
                    val m = JSONObject().put("role", "assistant").put("content", t.text)
                    if (t.toolCalls.isNotEmpty()) {
                        val calls = JSONArray()
                        t.toolCalls.forEach { c ->
                            calls.put(
                                JSONObject()
                                    .put("id", c.id)
                                    .put("type", "function")
                                    .put(
                                        "function",
                                        JSONObject().put("name", c.name).put("arguments", c.args),
                                    ),
                            )
                        }
                        m.put("tool_calls", calls)
                    }
                    msgs.put(m)
                }
                "tool" -> msgs.put(
                    JSONObject()
                        .put("role", "tool")
                        .put("tool_call_id", t.toolCallId.orEmpty())
                        .put("content", t.text),
                )
            }
        }
        o.put("messages", msgs)
        if (req.webSearch) o.put("tools", JSONArray().put(TOOL_DEF))
        return o
    }

    private fun bodyDeepSeek(req: ChatRequest): JSONObject {
        val o = JSONObject()
        o.put("model", req.model)
        o.put("stream", true)
        o.put("max_tokens", req.maxTokens)
        if (req.system.isNotBlank()) o.put("system", req.system)

        when (req.effort) {
            Effort.OFF -> {
                o.put("thinking", JSONObject().put("type", "disabled"))
                o.put("temperature", req.temperature.toDouble())
            }
            Effort.DEFAULT -> o.put("temperature", req.temperature.toDouble())
            else -> {
                o.put("thinking", JSONObject().put("type", "enabled").put("budget_tokens", req.effort.budget))
            }
        }

        val msgs = JSONArray()
        req.turns.forEach { t ->
            if (t.role == "tool") return@forEach
            val block = JSONArray()
            t.images.forEach { url ->
                val media = url.substringAfter("data:", "").substringBefore(";").ifBlank { "image/jpeg" }
                val comma = url.indexOf("base64,")
                val data = if (comma >= 0) url.substring(comma + 7) else url
                block.put(
                    JSONObject().put("type", "image").put(
                        "source",
                        JSONObject().put("type", "base64")
                            .put("media_type", media)
                            .put("data", data),
                    ),
                )
            }
            block.put(JSONObject().put("type", "text").put("text", t.text))
            msgs.put(JSONObject().put("role", t.role).put("content", block))
        }
        o.put("messages", msgs)

        if (req.webSearch) {
            o.put(
                "tools",
                JSONArray().put(
                    JSONObject()
                        .put("type", "web_search_20250305")
                        .put("name", "web_search")
                        .put("max_uses", 3),
                ),
            )
        }
        return o
    }

    private fun bodyResponses(req: ChatRequest): JSONObject {
        val o = JSONObject()
        o.put("model", req.model)
        o.put("stream", true)
        if (req.system.isNotBlank()) o.put("instructions", req.system)
        o.put("temperature", req.temperature.toDouble())
        o.put("max_output_tokens", req.maxTokens)
        req.effort.openAiValue?.let {
            o.put("reasoning", JSONObject().put("effort", it).put("summary", "auto"))
        }

        val input = JSONArray()
        req.turns.forEach { t ->
            when (t.role) {
                "user" -> {
                    val content = JSONArray()
                    if (t.text.isNotBlank()) {
                        content.put(JSONObject().put("type", "input_text").put("text", t.text))
                    }
                    t.images.forEach { url ->
                        content.put(JSONObject().put("type", "input_image").put("image_url", url))
                    }
                    input.put(JSONObject().put("role", "user").put("content", content))
                }
                "assistant" -> input.put(
                    JSONObject().put("role", "assistant").put(
                        "content",
                        JSONArray().put(JSONObject().put("type", "output_text").put("text", t.text)),
                    ),
                )
            }
        }
        o.put("input", input)
        return o
    }

    private fun bodyOf(req: ChatRequest): JSONObject = when (req.provider.kind) {
        ProviderKind.DEEPSEEK -> bodyDeepSeek(req)
        ProviderKind.OPENAI -> bodyOpenAi(req)
        ProviderKind.RESPONSES -> bodyResponses(req)
    }

    // ------------------------------------------------------------------ 流

    fun stream(req: ChatRequest): Flow<ChatEvent> = flow {
        val out: FlowCollector<ChatEvent> = this
        val conn = (URL(endpoint(req.provider)).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT
            readTimeout = READ_TIMEOUT
            doOutput = true
            useCaches = false
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "text/event-stream")
            if (req.apiKey.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${req.apiKey}")
                if (req.provider.kind == ProviderKind.DEEPSEEK) {
                    setRequestProperty("x-api-key", req.apiKey)
                    setRequestProperty("anthropic-version", "2023-06-01")
                }
            }
        }

        try {
            conn.outputStream.use { it.write(bodyOf(req).toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull()
                out.emit(ChatEvent.Failure(describeError(code, err)))
                return@flow
            }
            val reader = conn.inputStream.bufferedReader(Charsets.UTF_8)
            val done = reader.use {
                when (req.provider.kind) {
                    ProviderKind.DEEPSEEK -> out.pumpDeepSeek(it)
                    ProviderKind.OPENAI -> out.pumpOpenAi(it)
                    ProviderKind.RESPONSES -> out.pumpResponses(it)
                }
            }
            if (!done) out.emit(ChatEvent.Done)
        } catch (t: Throwable) {
            out.emit(ChatEvent.Failure(t.message ?: t.javaClass.simpleName))
        } finally {
            runCatching { conn.disconnect() }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun FlowCollector<ChatEvent>.pumpDeepSeek(r: BufferedReader): Boolean {
        var event = ""
        val buf = StringBuilder()
        while (true) {
            val line = r.readLine() ?: return false
            if (line.isBlank()) {
                if (buf.isEmpty()) continue
                val payload = buf.toString()
                buf.setLength(0)
                val raw = JSONObject(payload)
                val type = if (event.isNotEmpty()) event else raw.optString("type")
                event = ""
                when (type) {
                    "content_block_delta" -> {
                        val d = raw.optJSONObject("delta") ?: JSONObject()
                        when (d.optString("type")) {
                            "thinking_delta" -> d.optString("thinking").takeIf { it.isNotEmpty() }
                                ?.let { emit(ChatEvent.Reasoning(it)) }
                            "text_delta" -> d.optString("text").takeIf { it.isNotEmpty() }
                                ?.let { emit(ChatEvent.Text(it)) }
                        }
                    }
                    "content_block_start" -> {
                        val block = raw.optJSONObject("content_block") ?: JSONObject()
                        when (block.optString("type")) {
                            "server_tool_use" -> emit(
                                ChatEvent.Tool(
                                    raw.optInt("index", 0),
                                    block.optString("id"),
                                    block.optString("name"),
                                    block.optJSONObject("input")?.toString(),
                                ),
                            )
                            "web_search_tool_result" -> emit(
                                ChatEvent.Tool(raw.optInt("index", 0), null, "web_search_result", null),
                            )
                        }
                    }
                    "message_stop" -> return true
                    "error" -> {
                        emit(ChatEvent.Failure(raw.optJSONObject("error")?.optString("message") ?: "流式错误"))
                        return true
                    }
                }
                continue
            }
            when {
                line.startsWith("event:") -> event = line.substring(6).trim()
                line.startsWith("data:") -> {
                    if (buf.isNotEmpty()) buf.append('\n')
                    buf.append(line.substring(5).trimStart())
                }
            }
        }
    }

    private suspend fun FlowCollector<ChatEvent>.pumpOpenAi(r: BufferedReader): Boolean {
        while (true) {
            val line = r.readLine() ?: return false
            if (!line.startsWith("data:")) continue
            val payload = line.substring(5).trim()
            if (payload.isEmpty()) continue
            if (payload == "[DONE]") return true
            val o = runCatching { JSONObject(payload) }.getOrNull() ?: continue
            o.optJSONObject("error")?.let {
                emit(ChatEvent.Failure(it.optString("message").ifBlank { "请求失败" }))
                return true
            }
            val choices = o.optJSONArray("choices") ?: continue
            val c0 = choices.optJSONObject(0) ?: continue
            val delta = c0.optJSONObject("delta") ?: JSONObject()
            delta.optString("reasoning_content").takeIf { it.isNotEmpty() }
                ?.let { emit(ChatEvent.Reasoning(it)) }
            delta.optString("reasoning").takeIf { it.isNotEmpty() }?.let { emit(ChatEvent.Reasoning(it)) }
            delta.optString("content").takeIf { it.isNotEmpty() }?.let { emit(ChatEvent.Text(it)) }
            delta.optJSONArray("tool_calls")?.let { tc ->
                for (i in 0 until tc.length()) {
                    val c = tc.optJSONObject(i) ?: continue
                    val fn = c.optJSONObject("function") ?: JSONObject()
                    emit(
                        ChatEvent.Tool(
                            c.optInt("index", i),
                            c.optString("id").takeIf { it.isNotEmpty() },
                            fn.optString("name").takeIf { it.isNotEmpty() },
                            fn.optString("arguments").takeIf { it.isNotEmpty() },
                        ),
                    )
                }
            }
        }
    }

    private suspend fun FlowCollector<ChatEvent>.pumpResponses(r: BufferedReader): Boolean {
        var event = ""
        val buf = StringBuilder()
        while (true) {
            val line = r.readLine() ?: return false
            if (line.isBlank()) {
                if (buf.isEmpty()) continue
                val payload = buf.toString()
                buf.setLength(0)
                val raw = runCatching { JSONObject(payload) }.getOrNull()
                val type = if (event.isNotEmpty()) event else raw?.optString("type").orEmpty()
                event = ""
                when (type) {
                    "response.output_text.delta" -> raw?.optString("delta")?.takeIf { it.isNotEmpty() }
                        ?.let { emit(ChatEvent.Text(it)) }
                    "response.reasoning_summary_text.delta" -> raw?.optString("delta")
                        ?.takeIf { it.isNotEmpty() }?.let { emit(ChatEvent.Reasoning(it)) }
                    "response.reasoning_text.delta" -> raw?.optString("delta")
                        ?.takeIf { it.isNotEmpty() }?.let { emit(ChatEvent.Reasoning(it)) }
                    "response.completed" -> return true
                    "response.failed", "error" -> {
                        val msg = raw?.optJSONObject("response")?.optJSONObject("error")?.optString("message")
                            ?: raw?.optJSONObject("error")?.optString("message")
                            ?: "请求失败"
                        emit(ChatEvent.Failure(msg))
                        return true
                    }
                }
                continue
            }
            when {
                line.startsWith("event:") -> event = line.substring(6).trim()
                line.startsWith("data:") -> {
                    if (buf.isNotEmpty()) buf.append('\n')
                    buf.append(line.substring(5).trimStart())
                }
            }
        }
    }

    // ------------------------------------------------------------------ 模型列表

    suspend fun fetchModels(p: Provider, key: String): List<String> = withContext(Dispatchers.IO) {
        val conn = (URL(modelsEndpoint(p)).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT
            readTimeout = 30_000
            if (key.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer $key")
                if (p.kind == ProviderKind.DEEPSEEK) {
                    setRequestProperty("x-api-key", key)
                    setRequestProperty("anthropic-version", "2023-06-01")
                }
            }
        }
        try {
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException(describeError(code, text))
            parseModelList(text)
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun parseModelList(text: String): List<String> {
        val out = LinkedHashSet<String>()
        val root = runCatching { JSONObject(text) }.getOrNull()
            ?: return emptyList()
        root.optJSONArray("data")?.let { arr ->
            for (i in 0 until arr.length()) {
                val el = arr.opt(i)
                when (el) {
                    is String -> out.add(el)
                    is JSONObject -> {
                        val id = el.optString("id").ifBlank { el.optString("name") }
                        if (id.isNotBlank()) out.add(id)
                    }
                }
            }
        }
        root.optJSONArray("models")?.let { arr ->
            for (i in 0 until arr.length()) {
                val el = arr.opt(i)
                when (el) {
                    is String -> out.add(el)
                    is JSONObject -> {
                        val id = el.optString("name").ifBlank { el.optString("id") }
                        if (id.isNotBlank()) out.add(id)
                    }
                }
            }
        }
        root.optJSONArray("data") ?: root.optJSONArray("models") ?: run {
            val single = root.optString("model")
            if (single.isNotBlank()) out.add(single)
        }
        return out.toList()
    }

    private fun describeError(code: Int, body: String?): String {
        val raw = body.orEmpty().trim()
        if (raw.isEmpty()) return "HTTP $code"
        val msg = runCatching {
            val o = JSONObject(raw)
            o.optJSONObject("error")?.optString("message")?.ifBlank { null }
                ?: o.optString("message").ifBlank { null }
                ?: o.optString("error").ifBlank { null }
        }.getOrNull()
        val shown = (msg ?: raw).let { if (it.length > 300) it.take(300) + "…" else it }
        return "HTTP $code · $shown"
    }
}
