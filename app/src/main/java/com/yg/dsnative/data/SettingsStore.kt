package com.yg.dsnative.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * 全部设置。字段用 mutableStateOf 暴露，Compose 直接读即自动重组；
 * 每次写入都立刻落盘，进程被杀也不丢。
 *
 * 注意：属性名 `xxx` 会自动生成 `setXxx`，所以写入方法一律用 `saveXxx`，
 * 否则 JVM 签名冲突。
 */
class SettingsStore(ctx: Context) {

    private val sp = ctx.applicationContext.getSharedPreferences("ds_native", Context.MODE_PRIVATE)

    var providers by mutableStateOf(loadProviders())
        private set

    var presets by mutableStateOf(loadPresets())
        private set

    var activeProviderId by mutableStateOf(sp.getString("activeProvider", "builtin-deepseek") ?: "builtin-deepseek")
        private set

    var model by mutableStateOf(sp.getString("model", "deepseek-chat") ?: "")
        private set

    var effort by mutableStateOf(Effort.of(sp.getString("effort", "default")))
        private set

    var systemPrompt by mutableStateOf(sp.getString("systemPrompt", "") ?: "")
        private set

    var temperature by mutableStateOf(sp.getFloat("temperature", 0.7f))
        private set

    var maxTokens by mutableStateOf(sp.getInt("maxTokens", 4096))
        private set

    var webSearch by mutableStateOf(sp.getBoolean("webSearch", false))
        private set

    var exaKey by mutableStateOf(sp.getString("exaKey", "") ?: "")
        private set

    var darkMode by mutableStateOf(sp.getInt("darkMode", 0)) // 0 跟随系统 1 浅 2 深
        private set

    /** 高级设置总开关。关着时下面那些参数一律不生效，回落到默认值。 */
    var advancedEnabled by mutableStateOf(sp.getBoolean("advancedEnabled", false))
        private set

    /** 附件里的图片是否只取文字（OCR 由模型做），开启后图片按文件读。 */
    var fileTextOnly by mutableStateOf(sp.getBoolean("fileTextOnly", false))
        private set

    /** 本会话选中的提示词预设 id，空串表示用全局系统提示词。 */
    var sessionPresetId by mutableStateOf(sp.getString("sessionPresetId", "") ?: "")
        private set

    private var keys: MutableMap<String, String> = loadKeys()

    // ---------- 派生 ----------

    val activeProvider: Provider
        get() = providers.firstOrNull { it.id == activeProviderId } ?: providers.first()

    fun apiKeyOf(id: String = activeProviderId): String = keys[id].orEmpty()

    fun modelsOf(id: String = activeProviderId): List<String> =
        providers.firstOrNull { it.id == id }?.models.orEmpty()

    val sessionPreset: PromptPreset?
        get() = presets.firstOrNull { it.id == sessionPresetId }

    /** 真正发给模型的 system */
    val effectiveSystem: String
        get() = when {
            !advancedEnabled -> ""
            sessionPreset != null -> sessionPreset!!.body
            else -> systemPrompt
        }

    val effectiveTemperature: Float
        get() = if (advancedEnabled) temperature else 0.7f

    val effectiveMaxTokens: Int
        get() = if (advancedEnabled) maxTokens else 4096

    // ---------- 写入 ----------

    fun setActiveProvider(id: String) {
        activeProviderId = id
        sp.edit().putString("activeProvider", id).apply()
        val p = providers.firstOrNull { it.id == id }
        if (p != null && model !in p.models) saveModel(p.models.firstOrNull().orEmpty())
    }

    fun saveModel(m: String) {
        model = m
        sp.edit().putString("model", m).apply()
    }

    fun saveEffort(e: Effort) {
        effort = e
        sp.edit().putString("effort", e.id).apply()
    }

    fun saveSystemPrompt(s: String) {
        systemPrompt = s
        sp.edit().putString("systemPrompt", s).apply()
    }

    fun saveTemperature(v: Float) {
        temperature = v
        sp.edit().putFloat("temperature", v).apply()
    }

    fun saveMaxTokens(v: Int) {
        maxTokens = v
        sp.edit().putInt("maxTokens", v).apply()
    }

    fun saveWebSearch(v: Boolean) {
        webSearch = v
        sp.edit().putBoolean("webSearch", v).apply()
    }

    fun saveExaKey(v: String) {
        exaKey = v
        sp.edit().putString("exaKey", v).apply()
    }

    fun saveDarkMode(v: Int) {
        darkMode = v
        sp.edit().putInt("darkMode", v).apply()
    }

    fun saveFileTextOnly(v: Boolean) {
        fileTextOnly = v
        sp.edit().putBoolean("fileTextOnly", v).apply()
    }

    fun setAdvanced(v: Boolean) {
        advancedEnabled = v
        sp.edit().putBoolean("advancedEnabled", v).apply()
    }

    fun setSessionPreset(id: String) {
        sessionPresetId = if (sessionPresetId == id) "" else id
        sp.edit().putString("sessionPresetId", sessionPresetId).apply()
    }

    fun setApiKey(id: String, key: String) {
        keys[id] = key
        persistKeys()
    }

    fun addProvider(p: Provider) {
        providers = providers + p
        persistProviders()
    }

    fun updateProvider(p: Provider) {
        providers = providers.map { if (it.id == p.id) p else it }
        persistProviders()
    }

    fun removeProvider(id: String) {
        providers = providers.filterNot { it.id == id }
        keys.remove(id)
        persistKeys()
        persistProviders()
        if (activeProviderId == id) setActiveProvider(providers.first().id)
    }

    fun setModels(id: String, models: List<String>) {
        val p = providers.firstOrNull { it.id == id } ?: return
        updateProvider(p.copy(models = models))
        if (id == activeProviderId && model !in models) saveModel(models.firstOrNull().orEmpty())
    }

    /** 手动加一个模型 ID（网关目录里没有、或想要别名时用） */
    fun addModel(id: String) {
        val clean = id.trim()
        if (clean.isEmpty()) return
        val cur = modelsOf()
        if (clean in cur) return
        setModels(activeProviderId, cur + clean)
        saveModel(clean)
    }

    fun removeModel(id: String) {
        val rest = modelsOf().filterNot { it == id }
        setModels(activeProviderId, rest)
        if (model == id) saveModel(rest.firstOrNull().orEmpty())
    }

    // ---------- 预设 ----------

    fun addPreset(p: PromptPreset) {
        presets = presets + p
        persistPresets()
    }

    fun updatePreset(p: PromptPreset) {
        presets = presets.map { if (it.id == p.id) p else it }
        persistPresets()
    }

    fun removePreset(id: String) {
        presets = presets.filterNot { it.id == id }
        persistPresets()
        if (sessionPresetId == id) {
            sessionPresetId = ""
            sp.edit().putString("sessionPresetId", "").apply()
        }
    }

    // ---------- 持久化 ----------

    private fun loadProviders(): List<Provider> {
        val raw = sp.getString("providers", null) ?: return Defaults.providers()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<Provider>()
            for (i in 0 until arr.length()) out.add(Provider.fromJson(arr.getJSONObject(i)))
            out.ifEmpty { Defaults.providers() }
        } catch (t: Throwable) {
            Defaults.providers()
        }
    }

    private fun persistProviders() {
        val arr = JSONArray()
        providers.forEach { arr.put(it.toJson()) }
        sp.edit().putString("providers", arr.toString()).apply()
    }

    private fun loadPresets(): List<PromptPreset> {
        val raw = sp.getString("presets", null) ?: return PromptPreset.builtins()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<PromptPreset>()
            for (i in 0 until arr.length()) out.add(PromptPreset.fromJson(arr.getJSONObject(i)))
            out.ifEmpty { PromptPreset.builtins() }
        } catch (t: Throwable) {
            PromptPreset.builtins()
        }
    }

    private fun persistPresets() {
        val arr = JSONArray()
        presets.forEach { arr.put(it.toJson()) }
        sp.edit().putString("presets", arr.toString()).apply()
    }

    private fun loadKeys(): MutableMap<String, String> {
        val raw = sp.getString("apiKeys", null) ?: return HashMap()
        return try {
            val o = JSONObject(raw)
            val m = HashMap<String, String>()
            o.keys().forEach { m[it] = o.optString(it) }
            m
        } catch (t: Throwable) {
            HashMap()
        }
    }

    private fun persistKeys() {
        val o = JSONObject()
        keys.forEach { (k, v) -> o.put(k, v) }
        sp.edit().putString("apiKeys", o.toString()).apply()
    }
}
