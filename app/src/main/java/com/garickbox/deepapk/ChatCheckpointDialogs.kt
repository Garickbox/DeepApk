package com.garickbox.deepapk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private fun formatCheckpointTime(ts: Long): String = try {
    java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ts))
} catch (_: Throwable) {
    ts.toString()
}

@Composable
internal fun CheckpointViewerDialog(
    checkpoints: List<ProjectFs.CheckpointInfo>,
    isDark: Boolean,
    canRollback: Boolean,
    onDismiss: () -> Unit,
    onRollbackTo: (String) -> Unit
) {
    var expandedId by remember(checkpoints) { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isDark) Color(0xFF1F2229) else Color.White,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("🗂 Чекпоинты SAF", fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Точки отката перед записями в SAF. Новые файлы в манифесте помечены как «новый».",
                    fontSize = 12.sp,
                    color = Color(0xFF8A8F98)
                )
                Spacer(Modifier.height(12.dp))
                if (checkpoints.isEmpty()) {
                    Text("Чекпоинтов пока нет — они создаются перед каждой успешной записью в SAF.", fontSize = 13.sp)
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 430.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        checkpoints.forEach { cp ->
                            val expanded = expandedId == cp.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDark) Color(0xFF262A33) else Color(0xFFF2F4F7),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                formatCheckpointTime(cp.timestamp),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "Файлов: ${cp.files.size} · ${cp.id}",
                                                fontSize = 11.sp,
                                                color = Color(0xFF8A8F98),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        TextButton(onClick = { expandedId = if (expanded) null else cp.id }) {
                                            Text(if (expanded) "Скрыть" else "Детали", fontSize = 12.sp)
                                        }
                                    }
                                    val preview = cp.files.take(3).joinToString(", ") { (path, existed) ->
                                        if (existed) path else "$path (новый)"
                                    }
                                    if (preview.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            preview,
                                            fontSize = 11.5.sp,
                                            color = Color(0xFF8A8F98),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (expanded) {
                                        Spacer(Modifier.height(6.dp))
                                        cp.files.forEach { (path, existed) ->
                                            Text(
                                                if (existed) "• $path" else "• $path (новый файл)",
                                                fontSize = 11.5.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { onRollbackTo(cp.id) },
                                        enabled = canRollback,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            if (canRollback) "↩️ Откатить к этой точке" else "Откат недоступен во время работы",
                                            fontSize = 12.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Закрыть", fontSize = 13.sp)
                }
            }
        }
    }
}