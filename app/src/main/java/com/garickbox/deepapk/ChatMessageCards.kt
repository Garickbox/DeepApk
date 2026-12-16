package com.garickbox.deepapk

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.ui.draw.shadow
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

@Composable
internal fun ChatEmptyWelcome(
    providerLabel: String,
    modelLabel: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassSurface(
            modifier = Modifier
                .wrapContentSize()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            shape = RoundedCornerShape(20.dp),
            elevation = 6f,
            blur = 10f,
            content = {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DeepWhaleLogo(sizeDp = 56, cornerDp = 16)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Привет! Я $providerLabel",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "$modelLabel · Чем помочь сегодня?",
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
    val (attFiles, cleanUserText) = remember(msg.id, msg.content) {
        splitUserAttachments(msg.content)
    }
    var userExpanded by remember(msg.id) { mutableStateOf(false) }
    val isLongUser = cleanUserText.length > 700 || cleanUserText.count { it == '\n' } > 12
    val shownUserText = remember(cleanUserText, isLongUser, userExpanded) {
        if (!isLongUser || userExpanded) cleanUserText
        else cleanUserText.lineSequence().take(10).joinToString("\n").take(600) + "…"
    }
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
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, DeepSeekBlue.copy(alpha = 0.35f)),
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
            GlassSurface(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .shadow(3.dp, RoundedCornerShape(18.dp))
                    .combinedClickable(onClick = {}, onLongClick = onLongClick),
                shape = RoundedCornerShape(18.dp),
                background = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                elevation = 3f,
                blur = 6f,
                content = {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .border(BorderStroke(1.dp, DeepSeekBlue.copy(alpha = 0.35f)), RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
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
                                color = DeepSeekBlue,
                                modifier = Modifier.clickable { userExpanded = !userExpanded }
                            )
                        }
                    }
                }
            )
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
    val thoughtBarColor = if (isDark) Color(0xFF3E4554) else Color(0xFFD0D5DD)
    val thoughtBg = if (isDark) Color(0xFF181A1F) else Color(0xFFF6F7F9)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
            .shadow(3.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(thoughtBg.copy(alpha = 0.88f))
            .border(BorderStroke(1.dp, DeepSeekBlue.copy(alpha = 0.25f)), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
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
    val bg = if (isDark) Color(0xFF1B1E24) else Color(0xFFF2F4F7)
    val bar = if (isDark) Color(0xFF3E4554) else Color(0xFFD0D5DD)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
            .shadow(2.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(bg.copy(alpha = 0.88f))
            .border(BorderStroke(1.dp, bar.copy(alpha = 0.5f)), RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onToggle, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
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
    val docRep = remember(msg.content) { extractDocReport(msg.content) }
    val htmlWork = remember(msg.content, docRep) {
        if (docRep == null) DocxEngine.extractStandaloneHtmlPage(msg.content) else null
    }
    var buildingDocx by remember(msg.id) { mutableStateOf(false) }

    if (docRep != null && docRep.isComplete) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, DeepSeekBlue.copy(alpha = 0.35f)),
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
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, DeepSeekBlue.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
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
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, DeepSeekBlue.copy(alpha = 0.35f)),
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
    GlassActionRow(
        modifier = modifier.padding(bottom = 6.dp),
        active = isLast && !streaming && msg.truncated,
        onCopy = onCopy,
        onRetry = { if (isLast && !streaming) onRetry() },
        onContinue = { if (isLast && !streaming) onContinue() }
    ) {
        Text(
            "🔊",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable { VoiceSpeaker.speak(ctx, msg.content) }.padding(vertical = 2.dp)
        )
        if (hasSafRetry) {
            Text(
                "🔁 Повторить SAF",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = DeepSeekBlue,
                modifier = Modifier.clickable { onRetrySaf() }.padding(vertical = 2.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        if (msg.usage.isNotBlank()) {
            Text(
                msg.usage,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )
        }
    }
}
