package com.garickbox.deepapk

/**
 * Лёгкая read-only диагностика (P7) — чистая сборка результата без Android API и сети.
 * Адаптировано по идее Aether (MIT, Copyright (c) 2026 Sanuu7): `/doctor` — самопроверка
 * всех семейств инструментов; здесь только проверки, безопасные внутри приложения.
 * Значение API-ключа сюда никогда не попадает — только факт «выбран/пуст».
 */
internal enum class DoctorStatus { OK, WARN, ERROR }

internal data class DoctorCheck(val name: String, val status: DoctorStatus, val detail: String)

internal object DoctorChecks {

    fun build(
        safReady: Boolean?,
        termuxPermission: Boolean?,
        modelLabel: String,
        contextKnown: Boolean,
        keyPresent: Boolean,
        checkpoints: Int?,
        cachePct: Int?
    ): List<DoctorCheck> {
        val saf = when (safReady) {
            true -> DoctorCheck("Папка проекта (SAF)", DoctorStatus.OK, "подключена")
            false -> DoctorCheck("Папка проекта (SAF)", DoctorStatus.ERROR, "не подключена")
            null -> DoctorCheck("Папка проекта (SAF)", DoctorStatus.WARN, "не проверено")
        }
        val termux = when (termuxPermission) {
            true -> DoctorCheck("Termux (RUN_COMMAND)", DoctorStatus.OK, "разрешение выдано, запуск не проверялся")
            false -> DoctorCheck("Termux (RUN_COMMAND)", DoctorStatus.WARN, "нет разрешения — выдай в настройках")
            null -> DoctorCheck("Termux (RUN_COMMAND)", DoctorStatus.WARN, "не проверен")
        }
        val model = when {
            modelLabel.isBlank() -> DoctorCheck("Модель", DoctorStatus.ERROR, "не выбрана")
            contextKnown -> DoctorCheck("Модель", DoctorStatus.OK, "$modelLabel, лимит контекста известен")
            else -> DoctorCheck("Модель", DoctorStatus.WARN, "$modelLabel, лимит контекста неизвестен")
        }
        val key = if (keyPresent) {
            DoctorCheck("Ключ провайдера", DoctorStatus.OK, "выбран")
        } else {
            DoctorCheck("Ключ провайдера", DoctorStatus.ERROR, "пустой — задай в настройках")
        }
        val backups = when (checkpoints) {
            null -> DoctorCheck("Чекпоинты SAF", DoctorStatus.WARN, "не проверены")
            else -> DoctorCheck("Чекпоинты SAF", DoctorStatus.OK, "найдено: $checkpoints")
        }
        val cache = when {
            cachePct == null -> DoctorCheck("Кэш префикса", DoctorStatus.WARN, "usage ещё не получен")
            cachePct >= 10 -> DoctorCheck("Кэш префикса", DoctorStatus.OK, "⚡$cachePct%")
            else -> DoctorCheck("Кэш префикса", DoctorStatus.WARN, "⚡$cachePct% — префикс может меняться")
        }
        return listOf(saf, termux, model, key, backups, cache)
    }
}
