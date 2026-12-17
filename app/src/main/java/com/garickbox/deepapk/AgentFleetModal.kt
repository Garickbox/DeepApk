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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private enum class FleetTab { WORKERS, STEPS, CONTEXT }

private fun formatFleetTime(ts: Long): String = try {
    java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.getDefault())
        .format(java.util.Date(ts))
} catch (_: Throwable) {
    ts.toString()
}

@Composable
private fun FleetContextRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.5.sp, color = Color(0xFF8A8F98), modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
internal fun AgentFleetModal(
    workers: List<FleetWorkerState>,
    context: FleetContextSnapshot?,
    checkpoints: List<ProjectFs.CheckpointInfo>,
    canRunManual: Boolean,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onManualRun: (String, String) -> Unit,
    onStopAllWorkers: () -> Unit = {},
    onInsertToContext: (FleetWorkerState) -> Unit,
    sideQuestions: List<SideQuestion> = emptyList(),
    onInsertSideQuestion: (SideQuestion) -> Unit = {},
    doctorChecks: List<DoctorCheck> = emptyList(),
    onRunDoctor: () -> Unit = {},
    fallbackModel: String? = null,
    canCompactNow: Boolean = false,
    onCompactNow: () -> Unit = {},
    onRollbackTo: (String) -> Unit
) {
    var tab by remember { mutableStateOf(FleetTab.WORKERS) }
    var manualRole by remember { mutableStateOf("scout") }
    var manualTask by remember { mutableStateOf("") }
    var expandedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val now = System.currentTimeMillis()
    val active = AgentFleet.activeCount(workers)
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val cardBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.7f)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "🤖 Пульт агента",
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (active > 0) "активно: $active" else "простаивает",
                        fontSize = 11.5.sp,
                        color = if (active > 0) primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FleetTab.values().forEach { t ->
                        val selected = tab == t
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) primary else cardBg)
                                .clickable { tab = t }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                when (t) {
                                    FleetTab.WORKERS -> "Субагенты"
                                    FleetTab.STEPS -> "Шаги и бэкапы"
                                    FleetTab.CONTEXT -> "Контекст"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                when (tab) {
                    FleetTab.WORKERS -> {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 520.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(12.dp), color = cardBg, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("Ручной запуск", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("scout", "reviewer").forEach { r ->
                                            val selected = manualRole == r
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(if (selected) primary else MaterialTheme.colorScheme.surface)
                                                    .clickable { manualRole = r }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(r, fontSize = 12.sp, color = if (selected) onPrimary else MaterialTheme.colorScheme.onSurface)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    BasicTextField(
                                        value = manualTask,
                                        onValueChange = { manualTask = it },
                                        textStyle = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.background)
                                            .padding(10.dp),
                                        decorationBox = { inner ->
                                            Box {
                                                if (manualTask.isEmpty()) {
                                                    Text("Что найти или проверить?", fontSize = 13.sp, color = Color(0xFF8A8F98))
                                                }
                                                inner()
                                            }
                                        }
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = {
                                            val t = manualTask.trim()
                                            if (t.isNotBlank()) {
                                                onManualRun(manualRole, t)
                                                manualTask = ""
                                            }
                                        },
                                        enabled = canRunManual && manualTask.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(if (canRunManual) "▶ Запустить субагента" else "Запуск недоступен во время стрима", fontSize = 12.5.sp)
                                    }
                                }
                            }

                            if (active > 0) {
                                OutlinedButton(
                                    onClick = onStopAllWorkers,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("⏹ Остановить всех фоновых ($active)", fontSize = 12.5.sp)
                                }
                            }

                            if (workers.isEmpty()) {
                                Text("Запусков в этой сессии ещё не было.", fontSize = 13.sp, color = Color(0xFF8A8F98))
                            } else {
                                workers.asReversed().forEach { w ->
                                    val expanded = w.id in expandedIds
                                    val statusColor = when (w.status) {
                                        FleetWorkerStatus.RUNNING -> DeepSeekBlue
                                        FleetWorkerStatus.DONE -> Color(0xFF43A047)
                                        FleetWorkerStatus.TIMEOUT -> Color(0xFFFB8C00)
                                        FleetWorkerStatus.CANCELLED -> Color(0xFF8A8F98)
                                        FleetWorkerStatus.ERROR -> Color(0xFFE53935)
                                    }
                                    Surface(shape = RoundedCornerShape(12.dp), color = cardBg, modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(10.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text("${w.name} · ${w.role}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        "${AgentFleet.statusLabel(w.status)} · ${AgentFleet.formatDuration(AgentFleet.durationMs(w, now))} · SAF-шагов: ${w.safSteps} · попыток: ${w.attempts}" + if (w.model.isNotBlank()) " · ${w.model}" else "",
                                                        fontSize = 11.sp, color = Color(0xFF8A8F98), maxLines = 1, overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Text(AgentFleet.statusLabel(w.status), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = statusColor)
                                            }
                                            if (w.task.isNotBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(w.task, fontSize = 11.5.sp, color = Color(0xFF8A8F98), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (w.currentStep.isNotBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(w.currentStep, fontSize = 11.5.sp, color = DeepSeekBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (!w.error.isNullOrBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(w.error ?: "", fontSize = 11.5.sp, color = Color(0xFFE53935), maxLines = 3, overflow = TextOverflow.Ellipsis)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (w.report.isNotBlank()) {
                                                    TextButton(onClick = { expandedIds = if (expanded) expandedIds - w.id else expandedIds + w.id }) {
                                                        Text(if (expanded) "Скрыть отчёт" else "Отчёт", fontSize = 12.sp)
                                                    }
                                                    if (w.status == FleetWorkerStatus.DONE) {
                                                        TextButton(onClick = { onInsertToContext(w) }) {
                                                            Text("➕ В контекст", fontSize = 12.sp)
                                                        }
                                                    }
                                                }
                                                Spacer(Modifier.weight(1f))
                                                Text(formatFleetTime(w.startedAt), fontSize = 10.5.sp, color = Color(0xFF8A8F98))
                                            }
                                            if (expanded && w.report.isNotBlank()) {
                                                Spacer(Modifier.height(6.dp))
                                                Text(w.report, fontSize = 11.5.sp, lineHeight = 16.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Боковые вопросы (/btw)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (sideQuestions.isEmpty()) {
                                Text("Нет боковых вопросов. Напиши /btw вопрос в чат — ответ придёт сюда и не помешает текущему стриму.", fontSize = 12.sp, color = Color(0xFF8A8F98))
                            } else {
                                sideQuestions.asReversed().forEach { sq ->
                                    Surface(shape = RoundedCornerShape(12.dp), color = cardBg, modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text("❓ ${sq.question}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Spacer(Modifier.height(4.dp))
                                            Text(sq.answer, fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                                            Spacer(Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                                TextButton(onClick = { onInsertSideQuestion(sq) }) {
                                                    Text("➕ В контекст", fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FleetTab.STEPS -> {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 520.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Шаги субагентов в этой сессии", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (workers.isEmpty()) {
                                Text("Шагов пока нет.", fontSize = 12.5.sp, color = Color(0xFF8A8F98))
                            } else {
                                workers.forEach { w ->
                                    val mark = if (w.status == FleetWorkerStatus.DONE) "✓" else "•"
                                    Text(
                                        "$mark ${w.name} (${w.role}) — ${AgentFleet.statusLabel(w.status)} · ${AgentFleet.formatDuration(AgentFleet.durationMs(w, now))}",
                                        fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Чекпоинты SAF", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (checkpoints.isEmpty()) {
                                Text("Чекпоинтов пока нет.", fontSize = 12.5.sp, color = Color(0xFF8A8F98))
                            } else {
                                checkpoints.take(10).forEach { cp ->
                                    Surface(shape = RoundedCornerShape(12.dp), color = cardBg, modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text(formatFleetTime(cp.timestamp), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "Файлов: ${cp.files.size} · ${cp.id}",
                                                fontSize = 11.sp, color = Color(0xFF8A8F98), maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            OutlinedButton(
                                                onClick = { onRollbackTo(cp.id) },
                                                enabled = canRunManual,
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(if (canRunManual) "↩️ Откатить к этой точке" else "Откат недоступен во время стрима", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FleetTab.CONTEXT -> {
                        Column(
                            modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (context == null) {
                                Text(
                                    "Снимок контекста появится после первой отправки в этой сессии.",
                                    fontSize = 13.sp, color = Color(0xFF8A8F98)
                                )
                            } else {
                                FleetContextRow("Системный промпт (статичный, кэшируется)", "${context.systemChars} симв.")
                                FleetContextRow("Динамический хвост (не в истории)", "${context.dynamicChars} симв.")
                                FleetContextRow("История (после сжатия)", "${context.historyChars} симв.")
                                FleetContextRow("Вложения", "${context.attachmentsChars} симв.")
                                FleetContextRow("Всего", "${context.totalChars} симв.")
                                FleetContextRow("Оценка токенов (~символы/4)", "~${context.estimatedTokens}")
                                val cachePct = AgentFleet.cachePercent(context.usage)
                                if (cachePct != null) FleetContextRow("Кэш префикса", "⚡$cachePct%")
                                val fallbackShown = fallbackModel ?: AgentFleet.fallbackModelFromUsage(context.usage)
                                if (fallbackShown != null) FleetContextRow("Резервная модель (fallback)", fallbackShown)
                                val breakdown = AgentFleet.contextBreakdown(context)
                                if (breakdown != null) {
                                    FleetContextRow("Бюджет истории", "${breakdown.budgetChars} симв.")
                                    FleetContextRow(
                                        "Доли бюджета",
                                        "система ${breakdown.systemPercent}% · хвост ${breakdown.dynamicPercent}% · история ${breakdown.historyPercent}% · вложения ${breakdown.attachmentsPercent}% · всего ${breakdown.totalPercent}%"
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = onCompactNow,
                                    enabled = canCompactNow,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("🧹 Сжать контекст сейчас", fontSize = 12.5.sp)
                                }
                                if (context.usage.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Последний usage:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(context.usage, fontSize = 11.5.sp, color = Color(0xFF8A8F98))
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Диагностика", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            OutlinedButton(onClick = onRunDoctor, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                                Text("🩺 Запустить проверку (read-only)", fontSize = 12.5.sp)
                            }
                            if (doctorChecks.isEmpty()) {
                                Text("Проверяет SAF, Termux-разрешение, модель, ключ, чекпоинты и кэш префикса. Во время стрима — только сохранённый снимок.", fontSize = 12.sp, color = Color(0xFF8A8F98))
                            } else {
                                doctorChecks.forEach { chk ->
                                    val mark = when (chk.status) {
                                        DoctorStatus.OK -> "✓"
                                        DoctorStatus.WARN -> "⚠"
                                        DoctorStatus.ERROR -> "✗"
                                    }
                                    val markColor = when (chk.status) {
                                        DoctorStatus.OK -> Color(0xFF43A047)
                                        DoctorStatus.WARN -> Color(0xFFFB8C00)
                                        DoctorStatus.ERROR -> Color(0xFFE53935)
                                    }
                                    Text("$mark ${chk.name}: ${chk.detail}", fontSize = 12.5.sp, color = markColor)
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
