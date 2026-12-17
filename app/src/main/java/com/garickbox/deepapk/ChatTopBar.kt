package com.garickbox.deepapk

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun TopContextChip(
    text: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val border = if (active) primary.copy(alpha = 0.45f)
    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val fg = if (active) primary else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(0.75.dp, border),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun ChatTopBar(
    activeTitle: String,
    topPreset: PromptPreset,
    safConnected: Boolean,
    safOn: Boolean,
    projectLabel: String,
    settings: AppSettings,
    streaming: Boolean,
    isDark: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenPresets: () -> Unit,
    onSafClick: () -> Unit,
    onSelectProvider: (String) -> Unit,
    onSelectModel: (String) -> Unit = {},
    onOpenSettings: () -> Unit,
    onNewChat: () -> Unit,
    fleetActive: Int = 0,
    fleetTotal: Int = 0,
    onFleetClick: () -> Unit = {},
    effectiveModelLabel: String? = null,
    thinkingOn: Boolean = false,
    onToggleThinking: () -> Unit = {},
    onSettingsChange: (AppSettings) -> Unit = {},
    onPaletteChange: (String) -> Unit = {}
) {
    val barIconColor = MaterialTheme.colorScheme.onBackground
    val primary = MaterialTheme.colorScheme.primary
    val curModel = effectiveModelLabel ?: settings.activeModelLabel()

    var showProvMenu by remember { mutableStateOf(false) }
    var showSettingsMenu by remember { mutableStateOf(false) }
    val ctxTop = LocalContext.current
    val scopeTop = rememberCoroutineScope()
    var topModels by remember(settings.provider) {
        mutableStateOf(
            ModelCatalog.sortModels(
                settings.provider,
                ModelsApi.loadCached(ctxTop, settings.provider).ifEmpty { ModelCatalog.modelsFor(settings.provider) }
            )
        )
    }
    var topLoading by remember { mutableStateOf(false) }
    fun refreshTopModels() {
        if (!topLoading) {
            topLoading = true
            scopeTop.launch {
                val fetched = withContext(Dispatchers.IO) { ModelsApi.fetchAndCache(ctxTop, settings) }
                if (!fetched.isNullOrEmpty()) topModels = fetched
                topLoading = false
            }
        }
    }
    LaunchedEffect(showProvMenu) { if (showProvMenu) refreshTopModels() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable { if (!streaming) onOpenDrawer() },
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(18.dp)) {
                    val stroke = 2.dp.toPx()
                    drawLine(
                        color = barIconColor,
                        start = Offset(0f, size.height * 0.30f),
                        end = Offset(size.width * 0.95f, size.height * 0.30f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = barIconColor,
                        start = Offset(0f, size.height * 0.72f),
                        end = Offset(size.width * 0.62f, size.height * 0.72f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }

            Spacer(Modifier.width(4.dp))

            // Заголовок и подзаголовок провайдер/модель (открывает выбор модели)
            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { if (!streaming) showProvMenu = true }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = activeTitle,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${settings.providerShort()} · $curModel ▾",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                DropdownMenu(expanded = showProvMenu, onDismissRequest = { showProvMenu = false }) {
                    AppSettings.ALL_PROVIDERS.forEach { pid ->
                        val mark = if (settings.hasKey(pid)) "✓" else "нет ключа"
                        DropdownMenuItem(
                            text = { Text("${settings.providerLabel(pid)} ($mark)", fontSize = 13.sp) },
                            onClick = { showProvMenu = false; onSelectProvider(pid) }
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (topLoading) "⏳ Модели…" else "🔄 Обновить список моделей",
                                fontSize = 12.sp,
                                color = primary
                            )
                        },
                        onClick = { refreshTopModels() }
                    )
                    topModels.take(12).forEach { m ->
                        val caps = ModelCatalog.resolveCaps(settings.provider, m.id, m.caps)
                        val badge = ModelCatalog.badgeText(caps)
                        val selMark = if (m.id == curModel) "✓ " else ""
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "$selMark${m.id}" + if (badge.isNotBlank()) " · $badge" else "",
                                    fontSize = 12.sp,
                                    color = if (caps.isFree) Color(0xFF159947) else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            onClick = { showProvMenu = false; onSelectModel(m.id) }
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    DropdownMenuItem(
                        text = { Text("⚙ Настройки и ключи", fontSize = 13.sp, color = primary) },
                        onClick = { showProvMenu = false; onOpenSettings() }
                    )
                }
            }

            Spacer(Modifier.width(4.dp))

            // Пульт агентов
            Surface(
                shape = CircleShape,
                color = if (fleetActive > 0) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onFleetClick() }
            ) {
                Text(
                    text = if (fleetActive > 0) "🤖 $fleetActive/${fleetTotal.coerceAtLeast(fleetActive)}" else "🤖",
                    fontSize = 13.sp,
                    fontWeight = if (fleetActive > 0) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (fleetActive > 0) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = if (fleetActive > 0) 9.dp else 8.dp, vertical = 6.dp)
                )
            }

            Spacer(Modifier.width(4.dp))

            // Быстрые настройки чата
            Box {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .clickable { if (!streaming) showSettingsMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text("⚙", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = showSettingsMenu, onDismissRequest = { showSettingsMenu = false }) {
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Температура", fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text("${"%.1f".format(settings.temperature)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        onClick = {
                            showSettingsMenu = false
                            val d = settings.temperature + 0.2f
                            val nd = if (d > 2.0f) 0.0f else d
                            onSettingsChange(settings.copy(temperature = nd))
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Макс. токены", fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text("${settings.maxTokens / 1024}K", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        onClick = {
                            showSettingsMenu = false
                            val nd = if (settings.maxTokens >= 32768) 2048 else settings.maxTokens + 4096
                            onSettingsChange(settings.copy(maxTokens = nd))
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Стиль чата", fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text(settings.chatStyleLabel(), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        onClick = {
                            showSettingsMenu = false
                            val nd = if (settings.chatStyle == "compact") "terminal" else "compact"
                            onSettingsChange(settings.withChatStyle(nd))
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Палитра", fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text(ThemePalettes.find(settings.palette).title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        onClick = {
                            showSettingsMenu = false
                            val ids = ThemePalettes.ALL.map { it.id }
                            val cur = ids.indexOf(settings.palette)
                            val nd = ids[(cur + 1) % ids.size]
                            onPaletteChange(nd)
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    DropdownMenuItem(
                        text = { Text("📋 Все настройки", fontSize = 13.sp, color = primary) },
                        onClick = { showSettingsMenu = false; onOpenSettings() }
                    )
                }
            }

            Spacer(Modifier.width(4.dp))

            // Новый чат
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable { onNewChat() },
                contentAlignment = Alignment.Center
            ) {
                Text("+", fontSize = 19.sp, fontWeight = FontWeight.Medium, color = primary)
            }
        }

        // Второй компактный ряд: контекст сессии (Пресет, SAF Папка, Думать)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopContextChip(
                text = "${topPreset.emoji} ${topPreset.name} ▾",
                active = topPreset.id != "default",
                enabled = !streaming,
                onClick = onOpenPresets
            )
            TopContextChip(
                text = if (safConnected) "📂 ${projectLabel.take(14)}" + (if (safOn) " · ВКЛ" else " · ВЫКЛ") else "📂 Папка",
                active = safOn,
                enabled = !streaming,
                onClick = onSafClick
            )
            TopContextChip(
                text = if (thinkingOn) "🧠 Думать" else "🧠 Думать выкл",
                active = thinkingOn,
                enabled = !streaming,
                onClick = onToggleThinking
            )
        }

        HorizontalDivider(
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.6f)
        )
    }
}

@Composable
internal fun ChatStatusBanners(
    safStatus: String,
    error: String,
    onClearError: () -> Unit
) {
    if (safStatus.isNotBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "📂 $safStatus",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
    if (error.isNotBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).heightIn(max = 150.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.errorContainer
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    "❌ $error",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                )
                Text(
                    "✕",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.clickable { onClearError() }.padding(4.dp)
                )
            }
        }
    }
}
