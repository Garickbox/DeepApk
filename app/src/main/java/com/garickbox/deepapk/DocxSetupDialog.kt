package com.garickbox.deepapk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Текст запроса из настроек DOCX (P10) — чистая сборка, покрыта тестом DocxSetupTest. */
internal fun buildDocxPrompt(
    title: String,
    type: String,
    volume: String,
    tables: Boolean,
    svg: Boolean,
    notes: String
): String = buildString {
    append("Сделай ГОСТ-документ (.docx) с этими настройками:\n")
    append("• Название: ${title.trim().ifBlank { "Отчёт" }}\n")
    append("• Тип: $type\n")
    append("• Объём: $volume\n")
    append("• Таблицы: ${if (tables) "да, включи" else "не нужны"}\n")
    append("• Схемы SVG: ${if (svg) "да, включи где уместно" else "не нужны"}\n")
    if (notes.isNotBlank()) append("• Особые требования: ${notes.trim()}\n")
    append("Выведи документ тегом doc_report с title=\"...\" — приложение само соберёт .docx, мне останется скачать файл с карточки результата.")
}

@Composable
private fun DocxChoiceRow(
    options: List<String>,
    selected: String,
    isDark: Boolean,
    onPick: (String) -> Unit
) {
    val idleBg = if (isDark) Color(0xFF262A33) else Color(0xFFF2F4F7)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { opt ->
            val isSel = opt == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isSel) DeepSeekBlue else idleBg)
                    .clickable { onPick(opt) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    opt,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSel) Color.White else Color(0xFF8A8F98)
                )
            }
        }
    }
}

/**
 * P10: «выбрал DOCX — получил файл с тонкой предварительной настройкой».
 * Открывается кнопкой 📄 DOCX в чате; создание ставит пресет docx_report и шлёт обычный ход,
 * готовый документ приложение собирает существующим DocxEngine-конвейером.
 */
@Composable
internal fun DocxSetupDialog(
    isDark: Boolean,
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Отчёт") }
    var volume by remember { mutableStateOf("Средне") }
    var tables by remember { mutableStateOf(true) }
    var svg by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isDark) Color(0xFF1F2229) else Color.White,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text("📄 ГОСТ-документ", fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Тонкая настройка перед генерацией: модель соберёт документ пресетом docx_report, приложение сохранит его как .docx (кнопка на карточке результата).",
                    fontSize = 12.sp, color = Color(0xFF8A8F98)
                )
                Spacer(Modifier.height(12.dp))
                Text("Название", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8A8F98))
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Например: Отчёт по практике", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Тип документа", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8A8F98))
                Spacer(Modifier.height(6.dp))
                DocxChoiceRow(listOf("Отчёт", "Реферат", "Курсовая", "План"), type, isDark) { type = it }
                Spacer(Modifier.height(12.dp))
                Text("Объём", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8A8F98))
                Spacer(Modifier.height(6.dp))
                DocxChoiceRow(listOf("Кратко", "Средне", "Подробно"), volume, isDark) { volume = it }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ModePill(label = "Таблицы", active = tables, isDark = isDark, onClick = { tables = !tables })
                    Spacer(Modifier.width(8.dp))
                    ModePill(label = "Схемы SVG", active = svg, isDark = isDark, onClick = { svg = !svg })
                }
                Spacer(Modifier.height(12.dp))
                Text("Особые требования", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8A8F98))
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("Структура, шрифты, что обязательно включить…", fontSize = 13.sp) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    Text("Сейчас идёт генерация — создание документа доступно после её завершения.", fontSize = 12.sp, color = Color(0xFFFB8C00))
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss) { Text("Отмена", fontSize = 13.sp) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onCreate(buildDocxPrompt(title, type, volume, tables, svg, notes)) },
                        enabled = !busy
                    ) { Text("📄 Создать документ", fontSize = 13.sp) }
                }
            }
        }
    }
}
