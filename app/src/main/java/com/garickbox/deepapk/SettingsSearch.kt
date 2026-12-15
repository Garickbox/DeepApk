package com.garickbox.deepapk

/**
 * Поиск по экрану настроек (стадия 1): плоский реестр заголовков настроек.
 * Чистая логика без Android/Compose — тап по результату в SettingsScreen
 * выполняет то же действие, что и соответствующая строка (диалог/тоггл).
 */
internal data class SettingsSearchEntry(
    val id: String,
    val icon: String,
    val title: String,
    val section: String,
    val keywords: String = "",
    val onlyProvider: String? = null
)

internal object SettingsSearch {
    val ALL: List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry("provider", "⚡", "Активный ИИ", "Выбор ИИ", "провайдер provider deepseek kilo openrouter custom"),
        SettingsSearchEntry("model", "💎", "Модель", "Выбор ИИ", "модель model"),
        SettingsSearchEntry("key", "🔑", "API-ключ", "Ключ", "ключ key token api секрет"),
        SettingsSearchEntry("balance", "💰", "Баланс DeepSeek", "Ключ", "баланс balance деньги счёт", onlyProvider = "deepseek"),
        SettingsSearchEntry("baseUrl", "🔗", "Base URL", "Ключ", "url прокси proxy custom endpoint адрес", onlyProvider = "custom"),
        SettingsSearchEntry("keyLink", "🌐", "Получить ключ", "Ключ", "получить ключ ссылка регистрация сайт"),
        SettingsSearchEntry("theme", "☀", "Внешний вид", "Приложение", "тема dark light тёмная светлая оформление"),
        SettingsSearchEntry("palette", "🎨", "Цветовая палитра", "Приложение", "палитра цвет palette ocean emerald sunset violet mono"),
        SettingsSearchEntry("font", "AA", "Размер шрифта", "Приложение", "шрифт шрифта font размер текст"),
        SettingsSearchEntry("params", "🎛", "Параметры (код / текст)", "Приложение", "параметры температура temperature max tokens thinking think токены код текст"),
        SettingsSearchEntry("personalization", "✎", "Персонализация", "Приложение", "персонализация промпт system prompt инструкции"),
        SettingsSearchEntry("writeConfirm", "✏️", "Подтверждать правки", "Приложение", "подтверждать правки диалог writeconfirm подтверждение"),
        SettingsSearchEntry("termuxPerm", "▶", "Прямой запуск команд", "Termux", "termux разрешение run command команды запуск"),
        SettingsSearchEntry("termuxTest", "🧪", "Тест Termux (runAndWatch)", "Termux", "termux тест runandwatch проверка runAndWatch"),
        SettingsSearchEntry("automations", "⏰", "Автоматизации", "Автоматизации", "автоматизации расписание таймер automation задача по времени повтор"),
        SettingsSearchEntry("memory", "🧠", "Память пользователя", "Память", "память факты запомни memory вспомнить"),\n        SettingsSearchEntry("githubRepo", "🌐", "Репозиторий GitHub", "GitHub", "github репозиторий репо repo git slug"),
        SettingsSearchEntry("githubToken", "🔑", "GitHub токен", "GitHub", "github токен token ключ доступ"),
        SettingsSearchEntry("githubStatus", "📦", "Статус последнего коммита", "GitHub", "github статус коммит commit ci последний actions"),
        SettingsSearchEntry("githubPush", "🚀", "Запушить (deep_go.sh)", "GitHub", "github пуш push deep_go.sh отправить коммит"),
        SettingsSearchEntry("updateCheck", "ⓘ", "Проверить обновления", "О программе", "обновления update версия программы проверить")
    )

    /**
     * Фильтр по запросу: пустой запрос — пустой результат (обычный список настроек);
     * каждый токен запроса (через пробел) должен встретиться в заголовке/секции/
     * ключевых словах; записи под чужой провайдер (onlyProvider) скрываются.
     */
    fun filter(query: String, provider: String, entries: List<SettingsSearchEntry> = ALL): List<SettingsSearchEntry> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        return entries.filter { entry ->
            (entry.onlyProvider == null || entry.onlyProvider == provider) &&
                tokens.all { token ->
                    (entry.title + " " + entry.section + " " + entry.keywords).lowercase().contains(token)
                }
        }
    }
}
