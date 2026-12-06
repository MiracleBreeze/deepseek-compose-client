package com.yg.dsnative.data

import org.json.JSONArray
import org.json.JSONObject

enum class ProviderKind(val id: String, val label: String, val hint: String) {
    DEEPSEEK("deepseek", "DeepSeek 原生", "POST {base}/messages（Anthropic 消息协议）"),
    OPENAI("openai", "OpenAI 兼容", "POST {base}/chat/completions"),
    RESPONSES("responses", "Responses", "POST {base}/responses（OpenAI 新版）");

    companion object {
        fun of(id: String?): ProviderKind = entries.firstOrNull { it.id == id } ?: OPENAI
    }
}

enum class Effort(val id: String, val label: String, val short: String) {
    OFF("off", "关闭思考", "思考关"),
    DEFAULT("default", "默认", "默认"),
    LOW("low", "低", "低"),
    MEDIUM("medium", "中", "中"),
    HIGH("high", "高", "高"),
    MAX("max", "最高", "最高");

    val isThinking: Boolean get() = this != OFF

    /** DeepSeek 原生协议的 thinking.budget_tokens */
    val budget: Int
        get() = when (this) {
            OFF -> 0
            DEFAULT -> 2048
            LOW -> 1024
            MEDIUM -> 4096
            HIGH -> 8192
            MAX -> 16384
        }

    /** OpenAI 协议的 reasoning_effort，default/off 不发该字段 */
    val openAiValue: String?
        get() = when (this) {
            OFF, DEFAULT -> null
            LOW -> "low"
            MEDIUM -> "medium"
            HIGH -> "high"
            MAX -> "high"
        }

    companion object {
        fun of(id: String?): Effort = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

data class Provider(
    val id: String,
    val label: String,
    val kind: ProviderKind,
    val baseUrl: String,
    val models: List<String> = emptyList(),
    val builtin: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("kind", kind.id)
        put("baseUrl", baseUrl)
        put("models", JSONArray(models))
        put("builtin", builtin)
    }

    companion object {
        fun fromJson(o: JSONObject): Provider {
            val arr = o.optJSONArray("models")
            val list = ArrayList<String>()
            if (arr != null) for (i in 0 until arr.length()) list.add(arr.optString(i))
            return Provider(
                id = o.optString("id"),
                label = o.optString("label"),
                kind = ProviderKind.of(o.optString("kind")),
                baseUrl = o.optString("baseUrl"),
                models = list,
                builtin = o.optBoolean("builtin", false),
            )
        }
    }
}

object Defaults {
    /** 自建网关示例地址，换成你自己的即可（这是占位，不是任何真实服务器） */
    const val GATEWAY = "http://192.168.1.100:8080/v1"

    fun providers(): List<Provider> = listOf(
        Provider(
            id = "builtin-deepseek",
            label = "DeepSeek 官方",
            kind = ProviderKind.DEEPSEEK,
            baseUrl = "https://api.deepseek.com/anthropic",
            models = listOf("deepseek-chat", "deepseek-reasoner"),
            builtin = true,
        ),
        Provider(
            id = "builtin-gateway",
            label = "自建网关（示例）",
            kind = ProviderKind.OPENAI,
            baseUrl = GATEWAY,
            models = emptyList(),
            builtin = false,
        ),
        Provider(
            id = "builtin-openai",
            label = "OpenAI 兼容",
            kind = ProviderKind.OPENAI,
            baseUrl = "https://api.openai.com/v1",
            models = emptyList(),
            builtin = true,
        ),
    )
}
