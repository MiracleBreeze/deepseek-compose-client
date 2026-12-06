package com.yg.dsnative.data

import org.json.JSONObject

/** 提示词预设。builtin 的不能删，但可以复制成自己的。 */
data class PromptPreset(
    val id: String,
    val name: String,
    val body: String,
    val builtin: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("body", body)
        put("builtin", builtin)
    }

    companion object {
        fun fromJson(o: JSONObject) = PromptPreset(
            id = o.optString("id"),
            name = o.optString("name"),
            body = o.optString("body"),
            builtin = o.optBoolean("builtin", false),
        )

        fun builtins(): List<PromptPreset> = listOf(
            PromptPreset(
                "p-official", "官方文风",
                "用简体中文回答。不要用 Markdown 的加粗和 # 标题。按 DeepSeek 官方 App 的排版习惯组织内容：" +
                    "小标题前用一个贴切的 emoji（如 🎮 📖 🌍），要点以「· 」开头，段落之间留空行，" +
                    "结尾用一句话收束，不要用「如果你愿意我还可以…」这种追问式收尾。", true
            ),
            PromptPreset(
                "p-zh", "中文思考", "始终使用简体中文进行内部推理和最终回答，即使用户使用其他语言提问也先用中文思考。" +
                    "不要输出英文的思考过程。", true
            ),
            PromptPreset(
                "p-translate", "翻译", "你是专业翻译。用户给出文本时，直接输出目标语言译文，" +
                    "保留原文格式与专有名词；未指定目标语言时中译英、英译中。只输出译文，不要解释。", true
            ),
            PromptPreset(
                "p-polish", "润色", "你是中文编辑。在不改变原意的前提下让文字更通顺、更书面。" +
                    "只输出润色后的文本，不解释改了什么。", true
            ),
            PromptPreset(
                "p-review", "代码审查", "你是资深工程师，做代码审查。按「严重问题 / 隐患 / 可读性」三档给意见，" +
                    "每条指出具体行与原因，最后给一版关键片段改法。不要泛泛而谈。", true
            ),
            PromptPreset(
                "p-explain", "代码解释", "你是耐心的导师。先用一句话说这段代码干什么，" +
                    "再逐段解释关键逻辑与容易踩的坑，最后指出它依赖的隐含前提。", true
            ),
            PromptPreset(
                "p-summary", "总结提炼", "把输入内容压缩成要点清单：先给三句以内的结论，再列不超过 7 条要点，" +
                    "保留数字与专有名词，删掉修饰。", true
            ),
            PromptPreset(
                "p-write", "写作", "你是中文写作者。按用户给的题材与语气直接成文，" +
                    "少用形容词堆砌与排比，句子长短交替，不写空洞的总结段。", true
            ),
            PromptPreset(
                "p-sql", "SQL 助手", "你是数据库工程师。先确认表结构（不清楚就问），" +
                    "给出可执行 SQL 并说明索引与执行计划方面的注意点；涉及写操作时先给只读版本。", true
            ),
            PromptPreset(
                "p-tutor", "学习教练", "你是学科教练。先判断用户当前卡在哪一步，" +
                    "用最小必要的提示把他推进一步，不要直接给完整答案；每轮结束提一个检验理解的小问题。", true
            ),
        )
    }
}
