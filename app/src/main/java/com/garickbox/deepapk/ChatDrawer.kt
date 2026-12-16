package com.garickbox.deepapk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ChatDrawerSheet(
    drawerSearch: String,
    onDrawerSearchChange: (String) -> Unit,
    filteredSessions: List<ChatSession>,
    activeSessionId: String?,
    onSwitchSession: (ChatSession) -> Unit,
    onDeleteSession: (String) -> Unit,
    onExportSession: (ChatSession) -> Unit = {},
    onCloseDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOcrBase: () -> Unit,
    settings: AppSettings,
    balanceText: String
) {
    ModalDrawerSheet(
                    modifier = Modifier.width(300.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.background
                ) {
                    Column(Modifier.fillMaxHeight().padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🔍", fontSize = 14.sp)
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = drawerSearch,
                                onValueChange = onDrawerSearchChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onBackground
                                ),
                                cursorBrush = SolidColor(DeepSeekBlue),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    Box {
                                        if (drawerSearch.isEmpty()) {
                                            Text(
                                                "Поиск в содержимом чата…",
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        inner()
                                    }
                                }
                            )
                            if (drawerSearch.isNotEmpty()) {
                                Text(
                                    "✕",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.clickable { onDrawerSearchChange("") }.padding(2.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        LazyColumn(Modifier.fillMaxWidth()) {
                            items(filteredSessions.size, key = { filteredSessions[it].id }) { i ->
                                val s = filteredSessions[i]
                                val selected = s.id == activeSessionId
                                GlassSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clickable {
                                            onSwitchSession(s)
                                            onCloseDrawer()
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    background = if (selected) DeepSeekBlue.copy(alpha = 0.18f) else GlassBackground,
                                    elevation = 2f,
                                    blur = 6f,
                                    content = {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Аватарка-буква (первая буква названия сессии)
                                            val firstChar = s.title.firstOrNull()?.uppercase() ?: "?"
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(if (selected) DeepSeekBlue else MaterialTheme.colorScheme.surfaceVariant)
                                                    .padding(2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = firstChar,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Text(
                                                    text = s.title,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    color = if (selected) Color.Black else MaterialTheme.colorScheme.onBackground
                                                )
                                                val preview = s.messages.lastOrNull()?.content?.take(40) ?: ""
                                                if (preview.isNotEmpty()) {
                                                    Text(
                                                        text = preview,
                                                        fontSize = 11.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        color = if (selected) Color.Black.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .padding(start = 8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                GlassChip(
                                                    active = false,
                                                    sizeDp = 28f,
                                                    onClick = { onExportSession(s) }
                                                ) {
                                                    Text("⬇", fontSize = 13.sp)
                                                }
                                                GlassChip(
                                                    active = false,
                                                    sizeDp = 28f,
                                                    onClick = { onDeleteSession(s.id) }
                                                ) {
                                                    Text("🗑", fontSize = 13.sp)
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onCloseDrawer()
                                    onOpenOcrBase()
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("📚", fontSize = 16.sp, modifier = Modifier.width(34.dp))
                            Column(Modifier.fillMaxWidth()) {
                                Text("База OCR", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    "офлайн-кеш распознанных страниц",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("›", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onCloseDrawer()
                                    onOpenSettings()
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DeepWhaleLogo(sizeDp = 34)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.fillMaxWidth()) {
                                Text("DeepApk · ${BuildConfig.VERSION_NAME}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    if (settings.provider == "deepseek" && balanceText.isNotBlank()) "Баланс: $balanceText"
                                    else settings.activeModelLabel(),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("⋯", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
}
