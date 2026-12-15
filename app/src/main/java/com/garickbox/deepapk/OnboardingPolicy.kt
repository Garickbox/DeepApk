package com.garickbox.deepapk

/**
 * Онбординг первого запуска (стадия 1): нужна ли пошаговая настройка и как
 * выбранное применяется к AppSettings. Чистая логика без Android API;
 * показ диалога дополнительно гейтится флагом onboarding_done в SettingsStore.
 */
internal object OnboardingPolicy {

    /** Онбординг нужен, если для активного провайдера нет ключа (kilo: пустой ключ легален). */
    fun needsOnboarding(settings: AppSettings): Boolean = !settings.hasKey()

    /** Шаг ключа обязателен, только когда провайдер не допускает работу без ключа. */
    fun keyRequired(provider: String): Boolean = provider != "kilo"

    /** Можно ли завершить настройку с текущим текстом ключа. */
    fun canFinish(provider: String, keyText: String): Boolean =
        !keyRequired(provider) || keyText.isNotBlank()

    /** Применить выборы: провайдер, ключ — в активное поле провайдера, модель — если выбрана. */
    fun applyTo(settings: AppSettings, provider: String, modelId: String?, keyText: String): AppSettings {
        var next = settings.copy(provider = provider)
        if (keyText.isNotBlank()) next = next.withActiveKey(keyText)
        val model = modelId?.trim().orEmpty()
        if (model.isNotBlank()) next = next.withActiveModel(model)
        return next
    }
}
