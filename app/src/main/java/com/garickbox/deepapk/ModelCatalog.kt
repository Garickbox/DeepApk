package com.garickbox.deepapk

data class ProviderMeta(val id: String, val title: String, val badge: String, val desc: String, val keyUrl: String, val keyHint: String)
data class ModelCapabilities(
    val isFree: Boolean = false,
    val supportsThinking: Boolean = false,
    val supportsVision: Boolean = false,
    val supportsTools: Boolean = true,
    val contextLength: Long = 0,
    val supportedParams: Set<String> = emptySet()
)

data class ModelMeta(val id: String, val tag: String, val fitsFor: String, val limits: String, val recTemp: String, val caps: ModelCapabilities? = null)

object ModelCatalog {
    val providers = listOf(
        ProviderMeta("custom", "ProxyAPI / Свой", "МИР / СБП", "ProxyAPI (deepseek-v4.1-flash-1017) в рублях без VPN или свой URL.", "https://proxyapi.ru", "sk-..."),
        ProviderMeta("deepseek", "DeepSeek API", "Напрямую", "Официальный API с 50x дисковым кэшем и балансом в $.", "https://platform.deepseek.com/api_keys", "sk-..."),
        ProviderMeta("gemini","Google Gemini","1M·Think","Gemini 4 (AI Studio, VPN).","https://aistudio.google.com/apikey","AIza..."),
        ProviderMeta("kilo","Kilo","Free · 1M","Kilo AI Gateway: бесплатные :free модели анонимно, свой ключ с app.kilo.ai снимает общий IP-лимит.","https://app.kilo.ai","ключ с app.kilo.ai (или пусто для :free)")
    )
    private val capsLock = Any()
    private val capsById = mutableMapOf<String, ModelCapabilities>()

    fun registerCaps(m: ModelMeta) {
        val c = m.caps ?: return
        synchronized(capsLock) { capsById[m.id] = c }
    }

    fun formatContext(len: Long): String = when {
        len >= 1_000_000L -> "${len / 1_000_000L}M"
        len >= 1000L -> "${len / 1000L}K"
        len > 0L -> len.toString()
        else -> ""
    }

    fun builtinCaps(provider: String, id: String): ModelCapabilities {
        val low = id.lowercase()
        val free = low.endsWith(":free") || low.endsWith("/free")
        val vision = low.contains("-vl") || low.contains("vision") || (provider == "gemini" && low.startsWith("gemini-"))
        val thinking = (provider == "gemini" && low.startsWith("gemini-")) ||
            low.contains("deepseek-reasoner") || low.contains("deepseek-v4") || low == "deepseek-flash" ||
            low.contains("glm") || low.contains("beam") || low.contains("qwq") || low.contains("ultra")
        val ctx = when (low) {
            "recursive/flint-v1.1:free" -> 262_144L
            "openrouter/free" -> 200_000L
            "kilo-auto/free" -> 200_000L
            else -> if (low.contains("gemini-") || low.contains("deepseek") || low.contains("glm") || low.contains("nemotron") || low.contains("beam") || low.contains("muse-ember")) 1_000_000L else 0L
        }
        return ModelCapabilities(free, thinking, vision, true, ctx, emptySet())
    }

    fun resolveCaps(provider: String, modelId: String, known: ModelCapabilities? = null): ModelCapabilities {
        if (known != null) return known
        synchronized(capsLock) { capsById[modelId]?.let { return it } }
        return builtinCaps(provider, modelId)
    }

    fun badgeText(c: ModelCapabilities): String {
        val p = mutableListOf<String>()
        if (c.isFree) p.add("FREE")
        if (c.supportsThinking) p.add("🧠")
        if (c.supportsVision) p.add("🖼")
        val cl = formatContext(c.contextLength)
        if (cl.isNotBlank()) p.add(cl)
        return p.joinToString(" ")
    }

    fun sortModels(provider: String, list: List<ModelMeta>): List<ModelMeta> = list.sortedWith(
        compareByDescending<ModelMeta> { resolveCaps(provider, it.id, it.caps).isFree }
            .thenByDescending { it.id == "kilo-auto/free" }
            .thenByDescending { val c = resolveCaps(provider, it.id, it.caps); (if (c.supportsThinking) 1 else 0) + (if (c.supportsVision) 1 else 0) }
            .thenByDescending { resolveCaps(provider, it.id, it.caps).contextLength }
            .thenBy { it.id.lowercase() }
    )

    fun modelsFor(p: String): List<ModelMeta> = when (p) {
        "custom" -> listOf(
            ModelMeta("deepseek/deepseek-v4.1-flash-1017", "Осн. · Код + 1M", "Основная под .kt, патчи DeepApk и большие чаты.", "ProxyAPI · 1M", "0.2"),
            ModelMeta("deepseek/deepseek-chat", "Стандарт", "Быстрые ответы без длинного thinking.", "ProxyAPI", "0.2–0.7"),
            ModelMeta("deepseek/deepseek-reasoner", "Глубокий R1", "Сложная архитектура и отладка.", "ProxyAPI", "0.2"),
            ModelMeta("google/gemini-4-hydrogen","Gemini 4·Код+1M","Gemini 4 в ₽ без VPN.","ProxyAPI·1M","1.0"),
            ModelMeta("google/gemini-4-neon","Gemini 4 Neon","Сложный код (ProxyAPI).","ProxyAPI·1M","1.0")
        )
        "gemini" -> listOf(
            ModelMeta("gemini-4-hydrogen","Осн.·Код+1M","Код, агенты, 1M.","AI Studio·1M","1.0"),
            ModelMeta("gemini-4-neon","Баланс·Код","Сложный код и логика.","AI Studio·1M","1.0"),
            ModelMeta("gemini-4-argon","Макс·Архит.","Глубокий анализ.","AI Studio·1M","1.0"),
            ModelMeta("gemini-3.1-flash-lite","Запас·500/д","Лёгкие задачи.","AI Studio Free","0.2–1.0")
        )
        "kilo" -> listOf(
            ModelMeta("kilo-auto/free", "Авто · Free", "Авто-роутер бесплатных моделей Kilo.", "Kilo · Free", "0.2"),
            ModelMeta("z-ai/glm-5.3:free", "Код + Reasoning · 1M", "Код и reasoning на Kilo бесплатно.", "Kilo · 1M", "0.2"),
            ModelMeta("nvidia/nemotron-3-ultra-550b-a55b:free", "550B MoE · 1M", "Архитектура и сложная логика.", "Kilo · 1M", "0.2"),
            ModelMeta("nvidia/nemotron-3.5-super-vl:free", "Мультимодалка · 1M", "Мультимодалка, анализ скринов и картинок.", "Kilo · 1M", "0.2"),
            ModelMeta("reflection/beam-contributor", "Reasoning · Код · 1M", "Reasoning для кода.", "Kilo · 1M", "0.2"),
            ModelMeta("meta/muse-ember-1.1:free", "Быстрая · Free · 1M", "Быстрая рабочая модель на каждый день.", "Kilo · 1M", "0.2"),
            ModelMeta("recursive/flint-v1.1:free", "Агент · Free · 262K", "Агентский кодинг и работа с файлами.", "Kilo · 262K", "0.2"),
            ModelMeta("openrouter/free", "Роутер · Free · 200K", "Запасной роутер бесплатных моделей.", "Kilo · 200K", "0.2")
        )
        else -> listOf(
            ModelMeta("deepseek-flash", "V4.1 Flash · Реком.", "Код, файлы, дешёвый дисковый кэш.", "Pay-as-you-go", "0.2"),
            ModelMeta("deepseek-chat", "Стандарт", "Классический режим без раздумий.", "Pay-as-you-go", "0.2–0.7"),
            ModelMeta("deepseek-reasoner", "Глубокий R1", "Пошаговое мышление.", "Pay-as-you-go", "0.2")
        )
    }
    fun findProvider(id: String) = providers.firstOrNull { it.id == id } ?: providers.first()
    fun findModel(p: String, m: String) = modelsFor(p).firstOrNull { it.id == m }
}
