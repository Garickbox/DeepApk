package com.garickbox.deepapk

import android.content.Context

data class AppSettings(
    val provider: String = "custom",
    val apiKey: String = "",
    val geminiApiKey: String = "",
    val customApiKey: String = "",
    val model: String = "deepseek-flash",
    val geminiModel: String = "gemini-4-hydrogen",
    val customBaseUrl: String = "https://api.proxyapi.ru/v1/chat/completions",
    val customModel: String = "deepseek/deepseek-v4.1-flash-1017",
    val kiloApiKey: String = "",
    val kiloModel: String = "kilo-auto/free",
    val thinkingEnabled: Boolean = true,
    val webSearchEnabled: Boolean = false,
    val temperature: Float = 0.2f,
    val maxTokens: Int = 32768,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val themeMode: String = "system",
    val fontSizeSp: Int = 15,
    val palette: String = "ocean",
    /** Стиль ленты чата: "compact" — компактный (вариант А, текс поменьше), "terminal" — терминал (вариант С, моноширина). */
    val chatStyle: String = "compact",
    val writeConfirm: Boolean = false,
    val githubRepo: String = "Garickbox/DeepApk",
    val githubToken: String = ""
) {
    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "Ты — полезный ассистент. Отвечай развёрнуто, с примерами кода где уместно."
        val ALL_PROVIDERS = listOf("custom", "deepseek", "gemini", "kilo")
        val ALL_CHAT_STYLES = listOf("compact" to "Компактный", "terminal" to "Терминал")
    }
    fun hasKey(p: String = provider) = when (p) {
        "gemini" -> geminiApiKey.isNotBlank()
        "custom" -> customApiKey.isNotBlank() && customBaseUrl.isNotBlank()
        "kilo" -> true // пустой ключ = анонимный режим бесплатных :free моделей
        else -> apiKey.isNotBlank()
    }
    fun activeKey() = when (provider) {
        "gemini" -> geminiApiKey
        "custom" -> customApiKey
        "kilo" -> kiloApiKey
        else -> apiKey
    }
    fun withActiveKey(k: String) = when (provider) {
        "gemini" -> copy(geminiApiKey = k.trim())
        "custom" -> copy(customApiKey = k.trim())
        "kilo" -> copy(kiloApiKey = k.trim())
        else -> copy(apiKey = k.trim())
    }
    fun activeModelLabel() = when (provider) {
        "gemini" -> geminiModel
        "custom" -> customModel
        "kilo" -> kiloModel
        else -> model
    }
    fun withActiveModel(m: String) = when (provider) {
        "gemini" -> copy(geminiModel = m.trim())
        "custom" -> copy(customModel = m.trim())
        "kilo" -> copy(kiloModel = m.trim())
        else -> copy(model = m.trim())
    }
    fun providerLabel(p: String = provider) = ModelCatalog.findProvider(p).title
    fun providerKeyUrl(p: String = provider) = ModelCatalog.findProvider(p).keyUrl
    fun providerShort(p: String = provider) = when (p) { "gemini" -> "✦ Gem"; "custom" -> "🔗 Proxy"; "kilo" -> "⚡K"; else -> "DS" }
    fun chatStyleLabel(s: String = chatStyle) = ALL_CHAT_STYLES.firstOrNull { it.first == s }?.second ?: "Компактный"
    fun withChatStyle(s: String) = copy(chatStyle = if (s in ALL_CHAT_STYLES.map { it.first }) s else "compact")
}

object SettingsStore {
    private const val PREF = "deepapk_settings"

    fun load(ctx: Context): AppSettings {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val prov = (p.getString("provider", "custom") ?: "custom").let { if (it in AppSettings.ALL_PROVIDERS) it else "custom" }
        val url = (p.getString("custom_base_url", "https://api.proxyapi.ru/v1/chat/completions") ?: "https://api.proxyapi.ru/v1/chat/completions").let { if (it.isBlank() || it.trimEnd('/') == "https://api.proxyapi.ru/openai/v1") "https://api.proxyapi.ru/v1/chat/completions" else it }
        var cm = p.getString("custom_model", "deepseek/deepseek-v4.1-flash-1017") ?: "deepseek/deepseek-v4.1-flash-1017"; var ws = p.getBoolean("web_search_enabled", false); var mt = p.getInt("max_tokens", 32768)
        if (!p.getBoolean("mig_v41", false)) { if (cm == "deepseek-chat") cm = "deepseek/deepseek-v4.1-flash-1017"; if (mt == 16384) mt = 32768; ws = false; p.edit().putBoolean("mig_v41", true).putString("provider", prov).putString("custom_base_url", url).putString("custom_model", cm).putInt("max_tokens", mt).putBoolean("web_search_enabled", false).apply() }
        var gm = p.getString("gemini_model", "gemini-4-hydrogen") ?: "gemini-4-hydrogen"
        if (!p.getBoolean("mig_g4", false)) { if (gm.startsWith("gemini-2.") || gm.startsWith("gemini-3-") || gm == "gemini-3.8-flash") gm = "gemini-4-hydrogen"; p.edit().putBoolean("mig_g4", true).putString("gemini_model", gm).apply() }
        return AppSettings(
            provider = prov,
            apiKey = p.getString("api_key", "") ?: "",
            geminiApiKey = p.getString("gemini_api_key", "") ?: "",
            customApiKey = p.getString("custom_api_key", "") ?: "",
            model = p.getString("model", "deepseek-flash") ?: "deepseek-flash",
            geminiModel = gm,
            customBaseUrl = url,
            customModel = cm,
            kiloApiKey = p.getString("kilo_api_key", "") ?: "",
            kiloModel = (p.getString("kilo_model", "kilo-auto/free") ?: "kilo-auto/free").ifBlank { "kilo-auto/free" },
            thinkingEnabled = p.getBoolean("thinking_enabled", true),
            webSearchEnabled = ws,
            temperature = p.getFloat("temperature", 0.2f),
            maxTokens = mt,
            systemPrompt = p.getString("system_prompt", AppSettings.DEFAULT_SYSTEM_PROMPT) ?: AppSettings.DEFAULT_SYSTEM_PROMPT,
            themeMode = p.getString("theme_mode", "system") ?: "system",
            fontSizeSp = p.getInt("font_size_sp", 15).coerceIn(12, 21),
            palette = (p.getString("palette", "ocean") ?: "ocean").ifBlank { "ocean" },
            chatStyle = (p.getString("chat_style", "compact") ?: "compact").let { if (it in AppSettings.ALL_CHAT_STYLES.map { it.first }) it else "compact" },
            writeConfirm = p.getBoolean("write_confirm", false),
            githubRepo = (p.getString("github_repo", "Garickbox/DeepApk") ?: "Garickbox/DeepApk").ifBlank { "Garickbox/DeepApk" },
            githubToken = p.getString("github_token", "") ?: ""
        )
    }

    fun save(ctx: Context, s: AppSettings) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("provider", s.provider)
            .putString("api_key", s.apiKey.trim())
            .putString("gemini_api_key", s.geminiApiKey.trim())
            .putString("custom_api_key", s.customApiKey.trim())
            .putString("model", s.model)
            .putString("gemini_model", s.geminiModel.trim())
            .putString("custom_base_url", s.customBaseUrl.trim())
            .putString("custom_model", s.customModel.trim())
            .putString("kilo_api_key", s.kiloApiKey.trim())
            .putString("kilo_model", s.kiloModel.trim().ifBlank { "kilo-auto/free" })
            .putBoolean("thinking_enabled", s.thinkingEnabled)
            .putBoolean("web_search_enabled", s.webSearchEnabled)
            .remove("webSearchEnabled")
            .putFloat("temperature", s.temperature)
            .putInt("max_tokens", s.maxTokens)
            .putString("system_prompt", s.systemPrompt)
            .putString("theme_mode", s.themeMode)
            .putInt("font_size_sp", s.fontSizeSp)
            .putString("palette", s.palette)
            .putString("chat_style", s.chatStyle)
            .putBoolean("write_confirm", s.writeConfirm)
            .putString("github_repo", s.githubRepo.trim())
            .putString("github_token", s.githubToken.trim())
            .apply()
    }

    /** Онбординг первого запуска уже завершён или пропущен (стадия 1). */
    fun onboardingDone(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean("onboarding_done", false)

    fun markOnboardingDone(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean("onboarding_done", true).apply()
    }
}
