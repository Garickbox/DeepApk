package com.garickbox.deepapk

/**
 * Карточки применения правок в ленте чата (стадия 1): успешное применение пишет
 * сообщение "[SAF WRITE OK] ... [backup:bak_...]" — id чекпоинта для кнопки
 * «Откатить» прямо на карточке; отклонённые правки помечаются "[SAF WRITE REJECTED]"
 * и получают кнопку «Применить всё равно» (ops хранит ChatScreen в памяти).
 * Чистые строки/парсинг без Android API.
 */
internal object StreamWriteCards {
    private val backupRegex = Regex("""\[backup:([A-Za-z0-9_]+)]""")

    fun okCardText(message: String, backupId: String): String {
        val base = "[SAF WRITE OK] $message"
        return if (backupId.isNotBlank()) "$base [backup:$backupId]" else base
    }

    fun extractBackupId(content: String): String? =
        backupRegex.find(content)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }

    fun isOkCard(content: String): Boolean = content.startsWith("[SAF WRITE OK]")

    fun isRejectedCard(content: String): Boolean = content.startsWith("[SAF WRITE REJECTED]")
}
