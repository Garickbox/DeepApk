package com.garickbox.deepapk

/**
 * Per-chat модель и thinking (стадия 1): выбор модели из топбара закрепляется
 * за сессией (ChatSession.modelOverride/thinkingOverride), а не протекает в
 * глобальные настройки и другие чаты. Чистая политика без Android API.
 */
internal object SessionModelPolicy {

    /** Эффективная модель: оверрайд сессии, иначе глобальная модель провайдера. */
    fun effectiveModel(settings: AppSettings, sessionModelOverride: String?): String {
        val override = sessionModelOverride?.trim().orEmpty()
        return if (override.isNotEmpty()) override else settings.activeModelLabel()
    }

    /** Эффективный thinking: оверрайд сессии, иначе глобальный переключатель. */
    fun effectiveThinking(settings: AppSettings, sessionThinkingOverride: Boolean?): Boolean =
        sessionThinkingOverride ?: settings.thinkingEnabled

    /** Настройки для стрима: глобальная база + оверрайды активной сессии. */
    fun effectiveSettings(
        settings: AppSettings,
        sessionModelOverride: String?,
        sessionThinkingOverride: Boolean?
    ): AppSettings {
        var next = settings
        val model = sessionModelOverride?.trim().orEmpty()
        if (model.isNotEmpty()) next = next.withActiveModel(model)
        val thinking = sessionThinkingOverride
        if (thinking != null) next = next.copy(thinkingEnabled = thinking)
        return next
    }
}
