package com.garickbox.deepapk

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.Charsets

@Composable
internal fun ChatEmptyWelcome(
    providerLabel: String,
    modelLabel: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DeepWhaleLogo(sizeDp = 56, cornerDp = 16)
        Spacer(Modifier.height(16.dp))
        Text(
            "Привет! Я $providerLabel",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        ) {
            Text(
                text = modelLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Чем помочь сегодня?",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun UserBubbleCard(
    msg: Message,
    fontSizeSp: Int,
    fontFamily: FontFamily = FontFamily.Default,
    onInspectAttachment: (String, String) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRollback: (() -> Unit)? = null,
    rollbackDone: Boolean = false,
    rollbackBusy: Boolean = false,
    onReapply: (() -> Unit)? = null
) {
    val primary = MaterialTheme.colorScheme.primary
    val (attFiles, cleanUserText) = remember(msg.id, msg.content) {
        splitUserAttachments(msg.content)
    }
    var userExpanded by remember(msg.id) { mutableStateOf(false) }
    val isLongUser = cleanUserText.length > 700 || cleanUserText.count { it == '\n' } > 12
    val shownUserText = remember(cleanUserText, isLongUser, userExpanded) {
        if (!isLongUser || userExpanded) cleanUserText
        else cleanUserText.lineSequence().take(10).joinToString("\n").take(600) + "…"
    }
    val bubbleShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 4.dp, bottomStart = 18.dp)

    Column(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalAlignment = Alignment.End
    ) {
        if (attFiles.isNotEmpty()) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(bottom = if (shownUserText.isNotBlank()) 6.dp else 0.dp)
            ) {
                attFiles.forEach { (fName, fBody) ->
                    val kb = (fBody.length / 1024).let { if (it > 0) "${it} КБ" else "${fBody.length} симв." }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .widthIn(max = 290.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = { onInspectAttachment(fName, fBody) },
                                onLongClick = onLongClick
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("📎", fontSize = 13.sp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = fName,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = kb,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        if (shownUserText.isNotBlank()) {
            Surface(
                shape = bubbleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .widthIn(max = 312.dp)
                    .clip(bubbleShape)
                    .combinedClickable(onClick = {}, onLongClick = onLongClick)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = shownUserText,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 6).sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontFamily = fontFamily
                    )
                    if (isLongUser) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (userExpanded) "▲ Свернуть" else "▼ Показать весь текст (${cleanUserText.length} симв.)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = primary,
                            modifier = Modifier.clickable { userExpanded = !userExpanded }
                        )
                    }
                }
            }
        }
        if (onRollback != null || rollbackDone || onReapply != null) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onReapply != null) {
                    OutlinedButton(
                        onClick = onReapply,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("✅ Применить всё равно", fontSize = 12.sp) }
                }
                if (rollbackDone) {
                    Text("↩ Откачено ✓", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
                } else if (onRollback != null) {
                    OutlinedButton(
                        onClick = onRollback,
                        enabled = !rollbackBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text(if (rollbackBusy) "⏳ Откатываю…" else "↩ Откатить правки", fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
internal fun AssistantReasoningCard(
    msg: Message,
    expanded: Boolean,
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thoughtBarColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val thoughtBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.48f else 0.6f)
    val border = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)),
        shape = RoundedCornerShape(12.dp),
        color = thoughtBg,
        border = BorderStroke(0.75.dp, border)
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
            Text(
                text = (if (expanded) "▼ " else "▶ ") + "Рассуждение (${msg.reasoning.length} симв.)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().clickable { onToggle() }
            )
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawLine(thoughtBarColor, Offset(0f, 0f), Offset(0f, size.height), 2.dp.toPx())
                        }
                        .padding(start = 10.dp)
                ) {
                    Text(
                        text = msg.reasoning,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ServiceTranscriptCard(
    msg: Message,
    info: ServiceMessageInfo,
    expanded: Boolean,
    isDark: Boolean,
    onToggle: () -> Unit,
    onLongClick: () -> Unit
) {
    val bg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.48f else 0.62f)
    val bar = MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onToggle, onLongClick = onLongClick),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(0.75.dp, bar.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (expanded) "▼ " else "▶ ",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = info.title,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (info.subtitle.isNotBlank()) {
                        Text(
                            text = info.subtitle,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${msg.content.length} симв.",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!expanded && info.preview.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = info.preview,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawLine(bar, Offset(0f, 0f), Offset(0f, size.height), 2.dp.toPx())
                        }
                        .padding(start = 10.dp)
                ) {
                    Text(
                        text = msg.content,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
internal fun AssistantFooterCard(
    msg: Message,
    isLast: Boolean,
    streaming: Boolean,
    hasSafRetry: Boolean,
    onCopy: () -> Unit,
    onRetry: () -> Unit,
    onContinue: () -> Unit,
    onRetrySaf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val primary = MaterialTheme.colorScheme.primary
    val docRep = remember(msg.content) { extractDocReport(msg.content) }
    val htmlWork = remember(msg.content, docRep) {
        if (docRep == null) DocxEngine.extractStandaloneHtmlPage(msg.content) else null
    }
    val artifacts = remember(msg.content) { DocxEngine.extractArtifacts(msg.content) }
    var buildingDocx by remember(msg.id) { mutableStateOf(false) }

    if (docRep != null && docRep.isComplete) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(0.75.dp, primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("📄 ${docRep.title}.docx", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "ГОСТ А4 · Таблиц: ${docRep.tablesCount} · Рисунков: ${docRep.svgCount}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { DocxEngine.openHtmlInBrowser(ctx, docRep.title, DocxEngine.buildPreviewHtml(docRep)) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("🌐 Посмотреть", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Button(
                        enabled = !buildingDocx,
                        onClick = {
                            buildingDocx = true
                            scope.launch {
                                val bytes = withContext(Dispatchers.Default) { DocxEngine.buildDocxBytes(ctx, docRep) }
                                val mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                val uri = DocxEngine.saveExportAndNotify(ctx, "${docRep.title}.docx", mime, bytes)
                                buildingDocx = false
                                if (uri != null) DocxEngine.openUri(ctx, uri, mime)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(if (buildingDocx) "⏳ Сборка…" else "📥 Скачать .docx", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    } else if (docRep != null && !docRep.isComplete && !streaming) {
        val dr = docRep!!
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(0.75.dp, primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("📄 ${dr.title}.docx", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Text("⚠️ Документ не завершён (ответ оборвался до </doc_report>) — можно сохранить уже готовую часть как черновик.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { DocxEngine.openHtmlInBrowser(ctx, dr.title, DocxEngine.buildPreviewHtml(dr)) }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp), modifier = Modifier.weight(1f)) { Text("🌐 Черновик HTML", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Button(enabled = !buildingDocx, onClick = { buildingDocx = true; scope.launch { val bytes = withContext(Dispatchers.Default) { DocxEngine.buildDocxBytes(ctx, dr) }; val mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"; val uri = DocxEngine.saveExportAndNotify(ctx, "${dr.title}_черновик.docx", mime, bytes); buildingDocx = false; if (uri != null) DocxEngine.openUri(ctx, uri, mime) } }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp), modifier = Modifier.weight(1f)) { Text(if (buildingDocx) "⏳ Сборка…" else "📥 Собрать .docx (черновик)", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    } else if (htmlWork != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(0.75.dp, primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("🌐 Готовая работа: ${htmlWork.first}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("HTML-файл сохранён — откройте в браузере", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { DocxEngine.openHtmlInBrowser(ctx, htmlWork.first, htmlWork.second) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("🌐 Посмотреть работу", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    DocxEngine.saveExportAndNotify(ctx, "${htmlWork.first}.html", "text/html", htmlWork.second.toByteArray(Charsets.UTF_8))
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text("📥 HTML", fontSize = 12.sp) }
                    }
                }
            }
        }
        // Artifact previews (HTML fences from assistant)
        if (artifacts.isNotEmpty()) {
            for (artifact in artifacts) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(0.75.dp, primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("🧩 Артефакт: ${artifact.title}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("HTML-предпросмотр — откройте в браузере или сохраните", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { DocxEngine.openArtifactPreview(ctx, artifact) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) { Text("🌐 Посмотреть", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        DocxEngine.saveArtifactAndNotify(ctx, artifact)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text("📥 HTML", fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
        GlassActionRow(
        modifier = modifier.padding(bottom = 4.dp),
        active = isLast && !streaming && msg.truncated,
        onCopy = onCopy,
        onRetry = { if (isLast && !streaming) onRetry() },
        onContinue = { if (isLast && !streaming) onContinue() }
    ) {
        Text(
            "🔊",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { VoiceSpeaker.speak(ctx, msg.content) }
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
        if (hasSafRetry) {
            Text(
                "🔁 Повторить SAF",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onRetrySaf() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        if (msg.usage.isNotBlank()) {
            Text(
                msg.usage,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}
