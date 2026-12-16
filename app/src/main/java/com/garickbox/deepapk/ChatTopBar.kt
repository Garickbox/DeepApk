package com.garickbox.deepapk

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    /** Быстрая правка настроек чата из выпадающего меню в правом верхнем углу */
    onSettingsChange: (AppSettings) -> Unit = {},
    onPaletteChange: (String) -> Unit = {}
) {
    val barIconColor = MaterialTheme.colorScheme.onBackground

    GlassSurface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = 4f,
        blur = 8f,
        content = {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
        Box(
            modifier = Modifier
                .size(36.dp)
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
                    end = Offset(size.width * 0.58f, size.height * 0.72f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }

        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = activeTitle,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.padding(top = 2.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (topPreset.id != "default") DeepSeekBlue.copy(alpha = if (isDark) 0.35f else 0.2f)
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                        )
                        .border(
                            if (topPreset.id != "default") 1.dp else 0.5.dp,
                            if (topPreset.id != "default") DeepSeekBlue else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            RoundedCornerShape(12.dp)
                        )
                        .shadow(if (topPreset.id != "default") 2.dp else 0.dp, RoundedCornerShape(12.dp))
                        .clickable { if (!streaming) onOpenPresets() }
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${topPreset.emoji} ${topPreset.name} ▾",
                        fontSize = 11.5.sp,
                        fontWeight = if (topPreset.id != "default") FontWeight.SemiBold else FontWeight.Medium,
                        color = if (topPreset.id != "default") DeepSeekBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (safOn) DeepSeekBlue.copy(alpha = if (isDark) 0.22f else 0.11f)
                            else MaterialTheme.colorScheme.surface
                        )
                        .clickable { if (!streaming) onSafClick() }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (safConnected) "📂 ${projectLabel.take(14)}" + (if (safOn) " · ВКЛ" else " · ВЫКЛ") else "📂 Папка",
                        fontSize = 11.5.sp,
                        fontWeight = if (safOn) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (safOn) DeepSeekBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onFleetClick() }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (fleetActive > 0) "🤖 $fleetActive/${fleetTotal.coerceAtLeast(fleetActive)}" else "🤖",
                        fontSize = 11.5.sp,
                        fontWeight = if (fleetActive > 0) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (fleetActive > 0) DeepSeekBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (thinkingOn) DeepSeekBlue.copy(alpha = if (isDark) 0.22f else 0.11f) else MaterialTheme.colorScheme.surface)
                        .clickable { if (!streaming) onToggleThinking() }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (thinkingOn) "🧠 Think" else "🧠 Think выкл",
                        fontSize = 11.5.sp,
                        fontWeight = if (thinkingOn) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (thinkingOn) DeepSeekBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        var showProvMenu by remember { mutableStateOf(false) }
        var showSettingsMenu by remember { mutableStateOf(false) }
        val ctxTop = LocalContext.current
        val scopeTop = rememberCoroutineScope()
        var topModels by remember(settings.provider) { mutableStateOf(ModelCatalog.sortModels(settings.provider, ModelsApi.loadCached(ctxTop, settings.provider).ifEmpty { ModelCatalog.modelsFor(settings.provider) })) }
        var topLoading by remember { mutableStateOf(false) }
        fun refreshTopModels() { if (!topLoading) { topLoading = true; scopeTop.launch { val fetched = withContext(Dispatchers.IO) { ModelsApi.fetchAndCache(ctxTop, settings) }; if (!fetched.isNullOrEmpty()) topModels = fetched; topLoading = false } } }
        LaunchedEffect(showProvMenu) { if (showProvMenu) refreshTopModels() }
        Box(Modifier.padding(end = 6.dp)) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { if (!streaming) showProvMenu = true }
            ) {
                Text(
                    settings.providerShort(),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DeepSeekBlue,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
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
                DropdownMenuItem(text = { Text(if (topLoading) "⏳ Модели…" else "🔄 Обновить список моделей", fontSize = 12.sp, color = DeepSeekBlue) }, onClick = { refreshTopModels() })
                val curModel = effectiveModelLabel ?: settings.activeModelLabel()
                topModels.take(12).forEach { m ->
                    val caps = ModelCatalog.resolveCaps(settings.provider, m.id, m.caps)
                    val badge = ModelCatalog.badgeText(caps)
                    val selMark = if (m.id == curModel) "✓ " else ""
                    DropdownMenuItem(text = { Text("$selMark${m.id}" + if (badge.isNotBlank()) " · $badge" else "", fontSize = 12.sp, color = if (caps.isFree) Color(0xFF159947) else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { showProvMenu = false; onSelectModel(m.id) })
                }
                DropdownMenuItem(
                    text = { Text("⚙ Настройки и ключи", fontSize = 13.sp, color = DeepSeekBlue) },
                    onClick = { showProvMenu = false; onOpenSettings() }
                )
            }
        }

        // Быстрые настройки чата — в правом верхнем углу, как в Aether
        Box(Modifier.padding(end = 6.dp)) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { if (!streaming) showSettingsMenu = true }
            ) {
                Text("⚙", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = DeepSeekBlue, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
            }
            DropdownMenu(expanded = showSettingsMenu, onDismissRequest = { showSettingsMenu = false }) {
                DropdownMenuItem(
                    text = { Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Температура", fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("${"%.1f".format(settings.temperature)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } },
                    onClick = {
                        showSettingsMenu = false
                        val d = settings.temperature + 0.2f
                        val nd = if (d > 2.0f) 0.0f else d
                        onSettingsChange(settings.copy(temperature = nd))
                    }
                )
                DropdownMenuItem(
                    text = { Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Макс. токены", fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("${settings.maxTokens / 1024}K", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } },
                    onClick = {
                        showSettingsMenu = false
                        val step = 4096
                        val nd = when {
                            settings.maxTokens >= 32768 -> 2048
                            else -> settings.maxTokens + step
                        }
                        onSettingsChange(settings.copy(maxTokens = nd))
                    }
                )
                DropdownMenuItem(
                    text = { Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Стиль чата", fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(settings.chatStyleLabel(), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } },
                    onClick = {
                        showSettingsMenu = false
                        val nd = if (settings.chatStyle == "compact") "terminal" else "compact"
                        onSettingsChange(settings.withChatStyle(nd))
                    }
                )
                DropdownMenuItem(
                    text = { Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Тема оформления", fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(ThemePalettes.find(settings.palette).title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } },
                    onClick = {
                        showSettingsMenu = false
                        val ids = ThemePalettes.ALL.map { it.id }
                        val cur = ids.indexOf(settings.palette)
                        val nd = ids[(cur + 1) % ids.size]
                        onSettingsChange(settings.copy(palette = nd))
                        onPaletteChange(nd)
                    }
                )
                DropdownMenuItem(
                    text = { Text("📋 Все настройки", fontSize = 13.sp, color = DeepSeekBlue) },
                    onClick = { showSettingsMenu = false; onOpenSettings() }
                )
            }
        }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, barIconColor.copy(alpha = 0.75f), CircleShape)
                        .clickable { onNewChat() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", fontSize = 18.sp, fontWeight = FontWeight.Medium, color = barIconColor)
                }
            }
        }
    )
}


@Composable
internal fun ChatStatusBanners(
    safStatus: String,
    error: String,
    onClearError: () -> Unit
) {
    if (safStatus.isNotBlank()) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            shape = RoundedCornerShape(12.dp),
            background = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
            elevation = 2f,
            blur = 4f,
            content = {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = GlassAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("📂 $safStatus", fontSize = 12.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        )
    }
    if (error.isNotBlank()) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).heightIn(max = 150.dp),
            shape = RoundedCornerShape(12.dp),
            background = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.90f),
            elevation = 2f,
            blur = 4f,
            content = {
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
        )
    }
}
