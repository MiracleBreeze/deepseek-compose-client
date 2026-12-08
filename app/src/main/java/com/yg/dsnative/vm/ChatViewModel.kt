package com.yg.dsnative.vm

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yg.dsnative.data.Attachment
import com.yg.dsnative.data.AttachmentLoader
import com.yg.dsnative.data.ProviderKind
import com.yg.dsnative.data.SettingsStore
import com.yg.dsnative.net.Api
import com.yg.dsnative.net.ChatEvent
import com.yg.dsnative.net.ChatRequest
import com.yg.dsnative.net.ChatTurn
import com.yg.dsnative.net.ToolCall
import com.yg.dsnative.net.WebSearch
import com.yg.dsnative.data.DeepSeekImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

data class Source(val title: String, val url: String)

data class UiMessage(
    val id: Long,
    val role: String,
    val text: String = "",
    val attachments: List<Attachment> = emptyList(),
    val reasoning: String = "",
    val reasoningMs: Long = 0,
    val reasoningOpen: Boolean = false,
    val streaming: Boolean = false,
    val error: String? = null,
    val searching: String? = null,
    val sources: List<Source> = emptyList(),
)

private class ToolAcc {
    class Entry(var id: String = "", var name: String = "") {
        val args = StringBuilder()
    }

    private val map = LinkedHashMap<Int, Entry>()

    fun feed(index: Int, id: String?, name: String?, args: String?) {
        val e = map.getOrPut(index) { Entry() }
        if (!id.isNullOrEmpty()) e.id = id
        if (!name.isNullOrEmpty()) e.name = name
        if (!args.isNullOrEmpty()) e.args.append(args)
    }

    fun calls(): List<ToolCall> = map.values
        .filter { it.id.isNotEmpty() && it.name.isNotEmpty() }
        .map { ToolCall(it.id, it.name, it.args.toString().ifBlank { "{}" }) }
}

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    val store = SettingsStore(app)
    private val sessionStore = SessionStore(app)

    // ------------------------------------------------------------------ 会话

    var sessions by mutableStateOf(sessionStore.load())
        private set

    var currentId by mutableStateOf(sessions.firstOrNull()?.id ?: UUID.randomUUID().toString())
        private set

    var messages by mutableStateOf(
        sessions.firstOrNull { it.id == currentId }?.messages.orEmpty()
    )
        private set

    var searchQuery by mutableStateOf("")

    val currentTitle: String
        get() = sessions.firstOrNull { it.id == currentId }?.title ?: "新对话"

    val filteredGroups: List<SessionGroup>
        get() {
            val q = searchQuery.trim()
            val list = if (q.isEmpty()) sessions else sessions.filter {
                it.title.contains(q, true) ||
                    it.messages.any { m -> m.text.contains(q, true) }
            }
            return groupSessions(list)
        }

    fun newChat() {
        commit()
        stop()
        currentId = UUID.randomUUID().toString()
        messages = emptyList()
        pending = emptyList()
    }

    fun openSession(id: String) {
        if (id == currentId) return
        commit()
        stop()
        currentId = id
        messages = sessions.firstOrNull { it.id == id }?.messages.orEmpty()
        pending = emptyList()
    }

    fun deleteSession(id: String) {
        sessions = sessions.filterNot { it.id == id }
        sessionStore.save(sessions)
        if (id == currentId) {
            val next = sessions.firstOrNull()
            currentId = next?.id ?: UUID.randomUUID().toString()
            messages = next?.messages.orEmpty()
        }
    }

    // ------------------------------------------------------------- 导入历史

    /** 正在解析/导入（用于进度弹窗） */
    var importing by mutableStateOf(false)
        private set

    /** 导入结果提示，非空时弹窗展示 */
    var importMessage by mutableStateOf<String?>(null)
        private set

    /** 是否提供「覆盖导入」（存在同 id 会话时才开） */
    var importOfferOverwrite by mutableStateOf(false)
        private set

    private var lastParsed: List<Session> = emptyList()

    /** 从选中的 Uri（DeepSeek 官方导出 zip 或单个会话 JSON）导入历史 */
    fun importFromUri(ctx: Context, uri: Uri) {
        if (importing) return
        importing = true
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching { DeepSeekImporter.parse(ctx, uri) }
                    .getOrElse { com.yg.dsnative.data.ParsedExport(emptyList(), it.message ?: "导入失败") }
            }
            importing = false
            if (parsed.error != null) {
                importOfferOverwrite = false
                importMessage = parsed.error
            } else {
                lastParsed = parsed.sessions
                val (imported, skipped) = mergeSessions(parsed.sessions, overwrite = false)
                importOfferOverwrite = skipped > 0
                importMessage = buildString {
                    append("成功新增 $imported 个会话")
                    if (skipped > 0) append("，跳过 $skipped 个（已存在同名 id）")
                    val total = parsed.sessions.size
                    if (imported == 0 && skipped == 0) append("，文件里没有可导入的对话")
                    else append("。共解析到 $total 个会话。")
                }
            }
        }
    }

    /** 用上次解析结果覆盖同 id 会话 */
    fun overwriteImport() {
        if (lastParsed.isEmpty()) return
        val (imported, _) = mergeSessions(lastParsed, overwrite = true)
        importOfferOverwrite = false
        importMessage = "已覆盖导入 $imported 个会话。"
    }

    fun dismissImport() {
        importMessage = null
        importOfferOverwrite = false
    }

    private fun mergeSessions(parsed: List<Session>, overwrite: Boolean): Pair<Int, Int> {
        var imported = 0
        var skipped = 0
        val list = sessions.toMutableList()
        parsed.forEach { s ->
            val idx = list.indexOfFirst { it.id == s.id }
            when {
                idx < 0 -> {
                    list.add(s)
                    imported++
                }
                overwrite -> {
                    list[idx] = s
                    imported++
                }
                else -> skipped++
            }
        }
        if (imported > 0) {
            sessions = list.sortedByDescending { it.updatedAt }
            sessionStore.save(sessions)
            // 当前是一张空白新对话时，顺手打开刚导入的最新一条，导入后立刻能看到
            if (messages.isEmpty()) {
                sessions.maxByOrNull { it.updatedAt }?.let {
                    currentId = it.id
                    messages = it.messages
                }
            }
        }
        return imported to skipped
    }

    fun renameSession(id: String, title: String) {
        sessions = sessions.map { if (it.id == id) it.copy(title = title) else it }
        sessionStore.save(sessions)
    }

    fun togglePin(id: String) {
        sessions = sessions.map { if (it.id == id) it.copy(pinned = !it.pinned) else it }
        sessionStore.save(sessions)
    }

    /** 把当前 messages 写回会话列表并落盘 */
    fun commit() {
        if (messages.isEmpty()) return
        val now = System.currentTimeMillis()
        val existing = sessions.firstOrNull { it.id == currentId }
        val title = existing?.title?.takeIf { it.isNotBlank() && it != "新对话" }
            ?: deriveTitle()
        val s = Session(
            id = currentId,
            title = title,
            updatedAt = now,
            pinned = existing?.pinned ?: false,
            messages = messages,
        )
        sessions = if (existing == null) sessions + s
        else sessions.map { if (it.id == s.id) s else it }
        sessionStore.save(sessions)
    }

    private fun deriveTitle(): String {
        val first = messages.firstOrNull { it.role == "user" } ?: return "新对话"
        val t = first.text.trim().ifBlank {
            first.attachments.firstOrNull()?.name ?: "新对话"
        }
        return if (t.length > 18) t.take(18) + "…" else t
    }

    // ------------------------------------------------------------------ 附件

    var input by mutableStateOf("")

    var pending by mutableStateOf<List<Attachment>>(emptyList())
        private set

    var attaching by mutableStateOf(false)
        private set

    var busy by mutableStateOf(false)
        private set

    var toast by mutableStateOf<String?>(null)

    private var job: Job? = null
    private var seq = System.currentTimeMillis()

    private fun nextId(): Long = seq++

    fun attach(ctx: Context, uri: Uri) {
        if (attaching) return
        attaching = true
        viewModelScope.launch {
            try {
                val a = AttachmentLoader.load(ctx, uri, store.fileTextOnly)
                if (a == null) toast = "这个文件读不了（只支持图片和文本）"
                else pending = pending + a
            } catch (t: Throwable) {
                toast = "读取失败：${t.message}"
            } finally {
                attaching = false
            }
        }
    }

    fun attachFile(file: java.io.File, andSend: Boolean = false, prompt: String = "") {
        viewModelScope.launch {
            val a = AttachmentLoader.loadFromFile(file, store.fileTextOnly)
            if (a == null) toast = "读不了 ${file.name}" else pending = pending + a
            if (andSend) {
                if (prompt.isNotBlank()) input = prompt
                send()
            }
        }
    }

    fun removePending(id: Long) {
        pending = pending.filterNot { it.id == id }
    }

    // ------------------------------------------------------------------ 动作

    fun stop() {
        job?.cancel()
        job = null
        busy = false
        messages = messages.map { if (it.streaming) it.copy(streaming = false) else it }
        commit()
    }

    fun toggleReasoning(id: Long) {
        messages = messages.map { if (it.id == id) it.copy(reasoningOpen = !it.reasoningOpen) else it }
    }

    fun send() {
        if (busy) return
        val text = input.trim()
        val atts = pending
        if (text.isEmpty() && atts.isEmpty()) return
        input = ""
        pending = emptyList()
        messages = messages + UiMessage(nextId(), "user", text, attachments = atts)
        startReply()
    }

    fun regenerate() {
        if (busy) return
        val idx = messages.indexOfLast { it.role == "assistant" }
        if (idx < 0) return
        messages = messages.subList(0, idx).toList()
        startReply()
    }

    private fun startReply() {
        val reply = UiMessage(nextId(), "assistant", streaming = true)
        messages = messages + reply
        busy = true
        job = viewModelScope.launch { runTurn(reply.id) }
    }

    // ------------------------------------------------------------------ 主循环

    private suspend fun runTurn(replyId: Long) {
        val provider = store.activeProvider
        val key = store.apiKeyOf()
        var turns = conversationTurns()
        var round = 0
        var reasonStart = 0L

        try {
            while (true) {
                val acc = ToolAcc()
                var failure: String? = null

                val req = ChatRequest(
                    provider = provider,
                    apiKey = key,
                    model = store.model.ifBlank { provider.models.firstOrNull().orEmpty() },
                    effort = store.effort,
                    system = store.effectiveSystem,
                    temperature = store.effectiveTemperature,
                    maxTokens = store.effectiveMaxTokens,
                    turns = turns,
                    webSearch = store.webSearch,
                )

                if (req.model.isBlank()) {
                    update(replyId) {
                        it.copy(streaming = false, error = "没有选择模型。点顶部模型名选一个，或到设置里拉取/手动添加。")
                    }
                    break
                }

                Api.stream(req).collect { ev ->
                    when (ev) {
                        is ChatEvent.Reasoning -> {
                            if (reasonStart == 0L) reasonStart = System.currentTimeMillis()
                            update(replyId) {
                                it.copy(reasoning = it.reasoning + ev.delta, reasoningOpen = it.text.isEmpty())
                            }
                        }

                        is ChatEvent.Text -> update(replyId) {
                            val open = it.reasoningOpen && it.text.isEmpty()
                            it.copy(text = it.text + ev.delta, reasoningOpen = open)
                        }

                        is ChatEvent.Tool -> {
                            acc.feed(ev.index, ev.id, ev.name, ev.args)
                            if (ev.name == "web_search" || ev.name == "web_search_result") {
                                update(replyId) { it.copy(searching = "正在联网检索…") }
                            }
                        }

                        ChatEvent.Done -> Unit
                        is ChatEvent.Failure -> failure = ev.message
                    }
                }

                if (failure != null) {
                    update(replyId) { it.copy(streaming = false, error = failure, searching = null) }
                    break
                }

                val calls = acc.calls().filter { it.name == "web_search" }
                val canLoop = provider.kind == ProviderKind.OPENAI &&
                    store.webSearch && calls.isNotEmpty() && round < 3 && store.exaKey.isNotBlank()

                if (!canLoop) {
                    update(replyId) { it.copy(streaming = false, searching = null) }
                    break
                }

                round++
                val assistantText = currentText(replyId)
                turns = turns + ChatTurn("assistant", assistantText, toolCalls = calls)
                for (c in calls) {
                    val query = runCatching {
                        JSONObject(c.args).optString("query")
                    }.getOrNull().orEmpty().ifBlank { assistantText.take(60) }
                    update(replyId) { it.copy(searching = "正在检索：$query") }
                    val raw = WebSearch.exa(query, store.exaKey)
                    val hits = WebSearch.hits(raw)
                    update(replyId) { m ->
                        m.copy(sources = (m.sources + hits.map { Source(it.title, it.url) }).distinctBy { it.url })
                    }
                    turns = turns + ChatTurn("tool", raw, toolCallId = c.id)
                }
                update(replyId) { it.copy(searching = null) }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } finally {
            busy = false
            val spent = if (reasonStart > 0L) System.currentTimeMillis() - reasonStart else 0L
            // 网关经常把整段正文一次性推完，靠"第二个 delta"关思考块会关不掉，收尾时兜底
            update(replyId) {
                it.copy(
                    streaming = false,
                    searching = null,
                    reasoningOpen = false,
                    reasoningMs = if (it.reasoningMs > 0) it.reasoningMs else spent,
                )
            }
            commit()
        }
    }

    private fun currentText(id: Long): String =
        messages.firstOrNull { it.id == id }?.text.orEmpty()

    private fun update(id: Long, block: (UiMessage) -> UiMessage) {
        messages = messages.map { if (it.id == id) block(it) else it }
    }

    private fun conversationTurns(): List<ChatTurn> {
        val out = ArrayList<ChatTurn>()
        for (m in messages) {
            if (m.streaming) continue
            if (m.error != null) continue
            when (m.role) {
                "user" -> {
                    val images = m.attachments.filter { it.isImage && it.dataUrl.isNotBlank() }
                        .map { it.dataUrl }
                    val files = m.attachments.filter { !it.isImage && it.text.isNotBlank() }
                    val body = buildString {
                        append(m.text)
                        files.forEach { f ->
                            if (isNotEmpty()) append("\n\n")
                            append("文件 ").append(f.name).append(":\n```\n")
                            append(f.text).append("\n```")
                        }
                    }
                    if (body.isNotBlank() || images.isNotEmpty()) {
                        out.add(ChatTurn("user", body, images = images))
                    }
                }

                "assistant" -> if (m.text.isNotBlank()) out.add(ChatTurn("assistant", m.text))
            }
        }
        return out
    }

    // ------------------------------------------------------------------ 模型

    var fetchingModels by mutableStateOf(false)
        private set

    fun fetchModels(providerId: String = store.activeProviderId, onDone: (String) -> Unit = {}) {
        if (fetchingModels) return
        val p = store.providers.firstOrNull { it.id == providerId } ?: return
        fetchingModels = true
        viewModelScope.launch {
            try {
                val list = Api.fetchModels(p, store.apiKeyOf(providerId))
                if (list.isEmpty()) onDone("没有拿到模型，检查 baseUrl 与 key")
                else {
                    store.setModels(providerId, list)
                    onDone("已获取 ${list.size} 个模型")
                }
            } catch (t: Throwable) {
                onDone("获取失败：${t.message}")
            } finally {
                fetchingModels = false
            }
        }
    }
}
