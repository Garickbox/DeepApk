package com.garickbox.deepapk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * Текстовое превью правок для режима подтверждения (T4) — чистая функция.
 * Показываем путь, число замен и обрезанные old/new: полное применение всё равно
 * валидирует ProjectFs.applyDirect (якоря должны совпасть ровно один раз).
 */
internal fun buildWritePreview(ops: List<FsWriteOp>): String = buildString {
    ops.forEachIndexed { idx, op ->
        if (idx > 0) append("\n\n")
        when (op) {
            is FsWriteOp.Patch -> {
                append("📄 ${op.path} — patch (${op.replacements.size} замен.)\n")
                op.replacements.forEach { (oldText, newText) ->
                    append("− ${oldText.take(220)}\n")
                    append("+ ${newText.take(320)}\n")
                }
            }
            is FsWriteOp.Write -> {
                append("📄 ${op.path} — write (${op.content.length} симв.)\n")
                append(op.content.take(600))
                if (op.content.length > 600) append("\n… [обрезано]")
            }
        }
    }
}.trim()

/**
 * T4: подтверждение правок в стиле Aether (plan/act). Показывается, только если
 * в настройках включён writeConfirm; по умолчанию правки применяются автоматически.
 */
@Composable
internal fun WriteConfirmDialog(
    ops: List<FsWriteOp>,
    isDark: Boolean,
    onApply: () -> Unit,
    onReject: () -> Unit
) {
    Dialog(onDismissRequest = onReject) {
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
                Text("✏️ Подтвердить правки", fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Агент предлагает ${ops.size} опер. Перед применением создастся чекпоинт — откат в один тап кнопкой на карточке применения или из пульта Fleet.",
                    fontSize = 12.sp, color = Color(0xFF8A8F98)
                )
                Spacer(Modifier.height(10.dp))
                Text(buildWritePreview(ops), fontSize = 11.5.sp, lineHeight = 16.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onReject) { Text("Отклонить", fontSize = 13.sp, color = Color(0xFFE53935)) }
                    Spacer(Modifier.height(0.dp))
                    Button(onClick = onApply) { Text("✅ Применить", fontSize = 13.sp) }
                }
            }
        }
    }
}
