package com.yg.dsnative.vm

import android.content.Context
import com.yg.dsnative.data.Attachment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Session(
    val id: String,
    val title: String,
    val updatedAt: Long,
    val pinned: Boolean = false,
    val messages: List<UiMessage> = emptyList(),
)

/** 会话持久化。存 files/sessions.json，附件里的 base64 也一起存，图片历史才能重发。 */
class SessionStore(ctx: Context) {

    private val file = File(ctx.filesDir, "sessions.json")

    fun load(): List<Session> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            val out = ArrayList<Session>()
            for (i in 0 until arr.length()) out.add(sessionFromJson(arr.getJSONObject(i)))
            out
        } catch (t: Throwable) {
            emptyList()
        }
    }

    fun save(list: List<Session>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { arr.put(sessionToJson(it)) }
            file.writeText(arr.toString())
        }
    }

    private fun sessionToJson(s: Session): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("title", s.title)
        put("updatedAt", s.updatedAt)
        put("pinned", s.pinned)
        val msgs = JSONArray()
        s.messages.forEach { msgs.put(messageToJson(it)) }
        put("messages", msgs)
    }

    private fun sessionFromJson(o: JSONObject): Session {
        val arr = o.optJSONArray("messages") ?: JSONArray()
        val msgs = ArrayList<UiMessage>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { msgs.add(messageFromJson(it)) }
        }
        return Session(
            id = o.optString("id"),
            title = o.optString("title"),
            updatedAt = o.optLong("updatedAt"),
            pinned = o.optBoolean("pinned", false),
            messages = msgs,
        )
    }

    private fun messageToJson(m: UiMessage): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("role", m.role)
        put("text", m.text)
        put("reasoning", m.reasoning)
        val atts = JSONArray()
        m.attachments.forEach { a ->
            atts.put(
                JSONObject().apply {
                    put("name", a.name)
                    put("mime", a.mime)
                    put("isImage", a.isImage)
                    put("dataUrl", a.dataUrl)
                    put("text", a.text)
                    put("sizeLabel", a.sizeLabel)
                }
            )
        }
        put("attachments", atts)
    }

    private fun messageFromJson(o: JSONObject): UiMessage {
        val arr = o.optJSONArray("attachments") ?: JSONArray()
        val atts = ArrayList<Attachment>()
        for (i in 0 until arr.length()) {
            val a = arr.optJSONObject(i) ?: continue
            atts.add(
                Attachment(
                    id = System.nanoTime() + i,
                    name = a.optString("name"),
                    mime = a.optString("mime"),
                    isImage = a.optBoolean("isImage"),
                    dataUrl = a.optString("dataUrl"),
                    text = a.optString("text"),
                    thumb = null,
                    sizeLabel = a.optString("sizeLabel"),
                )
            )
        }
        return UiMessage(
            id = o.optLong("id"),
            role = o.optString("role"),
            text = o.optString("text"),
            attachments = atts,
            reasoning = o.optString("reasoning"),
        )
    }
}

/** 侧栏分组：今天 / 昨天 / 30 天内 / 更早 */
data class SessionGroup(val label: String, val items: List<Session>)

fun groupSessions(list: List<Session>): List<SessionGroup> {
    if (list.isEmpty()) return emptyList()
    val cal = Calendar.getInstance()
    val todayStart = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val yesterdayStart = todayStart - 86_400_000L
    val monthStart = todayStart - 30L * 86_400_000L

    val pinned = list.filter { it.pinned }.sortedByDescending { it.updatedAt }
    val rest = list.filterNot { it.pinned }.sortedByDescending { it.updatedAt }

    val out = ArrayList<SessionGroup>()
    if (pinned.isNotEmpty()) out.add(SessionGroup("置顶", pinned))

    val buckets = linkedMapOf<String, MutableList<Session>>()
    rest.forEach { s ->
        val label = when {
            s.updatedAt >= todayStart -> "今天"
            s.updatedAt >= yesterdayStart -> "昨天"
            s.updatedAt >= monthStart -> "30 天内"
            else -> "更早"
        }
        buckets.getOrPut(label) { ArrayList() }.add(s)
    }
    buckets.forEach { (k, v) -> out.add(SessionGroup(k, v)) }
    return out
}

fun formatSessionTime(ms: Long): String {
    val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    return fmt.format(Date(ms))
}
