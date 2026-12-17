package com.garickbox.deepapk

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    isDark: Boolean,
    onThemeChange: (String) -> Unit,
    onPaletteChange: (String) -> Unit,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var draft by remember { mutableStateOf(SettingsStore.load(ctx)) }
    var termuxPermGranted by remember { mutableStateOf(TermuxBridge.hasRunPermission(ctx)) }
    var balance by remember { mutableStateOf("…") }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var downloadPct by remember { mutableStateOf(0) }
    var statusMsg by remember { mutableStateOf("") }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }

    var showProviderDialog by remember { mutableStateOf(false) }
    var showDeepSeekKeyDialog by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showPaletteDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showChatStyleDialog by remember { mutableStateOf(false) }
    var showParamsDialog by remember { mutableStateOf(false) }
    var showTermuxTest by remember { mutableStateOf(false) }
    var testBusy by remember { mutableStateOf(false) }
    var testLog by remember { mutableStateOf("") }
    var testExit by remember { mutableStateOf<Int?>(null) }
    var testDur by remember { mutableStateOf(0) }
    var showPromptDialog by remember { mutableStateOf(false) }
    var showProxyDialog by remember { mutableStateOf(false) }
    var keyLinkMeta by remember { mutableStateOf<ProviderMeta?>(null) }
    var settingsQuery by remember { mutableStateOf("") }
    var showGithubRepoDialog by remember { mutableStateOf(false) }
    var showGithubTokenDialog by remember { mutableStateOf(false) }
    var githubChecking by remember { mutableStateOf(false) }
    var githubStatus by remember { mutableStateOf("") }
    var scheduledTasks by remember { mutableStateOf(ScheduledTasksStore.load(ctx)) }
    var showAutomationDialog by remember { mutableStateOf(false) }
    var memoryFacts by remember { mutableStateOf(UserMemoryStore.load(ctx)) }
    var memoryQuery by remember { mutableStateOf("") }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        termuxPermGranted = granted || TermuxBridge.hasRunPermission(ctx)
        statusMsg = if (termuxPermGranted) "Разрешение Termux выдано" else "Разрешение не выдано"
    }

    LaunchedEffect(draft.apiKey) {
        balance = if (draft.apiKey.isBlank()) "Нет ключа"
        else withContext(Dispatchers.IO) { DeepSeekApi.fetchBalance(draft.apiKey)?.text ?: "Ошибка" }
    }

    val pageBg = if (isDark) Color(0xFF111215) else Color(0xFFF5F6F8)
    val cardBg = if (isDark) Color(0xFF1A1C22) else Color.White
    val dividerCol = if (isDark) Color(0xFF282C35) else Color(0xFFF0F1F4)

    fun saveNow(updated: AppSettings) {
        draft = updated
        SettingsStore.save(ctx, updated)
    }

    fun refreshBalance() {
        if (draft.apiKey.isBlank()) return
        balance = "Обновление…"
        scope.launch { balance = withContext(Dispatchers.IO) { DeepSeekApi.fetchBalance(draft.apiKey)?.text ?: "Ошибка" } }
    }

    fun checkForUpdates() {
        if (checking) return
        checking = true
        statusMsg = ""
        update = null
        scope.launch {
            val info = withContext(Dispatchers.IO) { UpdateChecker.check() }
            checking = false
            if (info == null) {
                statusMsg = "Не удалось проверить обновления"
            } else if (info.latestBuild <= BuildConfig.VERSION_CODE) {
                statusMsg = "Установлена актуальная версия (${BuildConfig.VERSION_CODE})"
            } else {
                update = info
            }
        }
    }

    fun refreshGithubStatus() {
        val slug = GithubStatusPolicy.parseRepoSlug(draft.githubRepo)
        if (slug == null) {
            githubStatus = "Неверный формат репозитория: нужен owner/repo"
            return
        }
        if (githubChecking) return
        githubChecking = true
        scope.launch {
            val st = withContext(Dispatchers.IO) { GithubApi.fetchLatestStatus(slug, draft.githubToken) }
            githubChecking = false
            githubStatus = if (st == null) {
                "Не удалось получить статус (сеть/токен/репозиторий)"
            } else if (st.runLine != null) {
                "${st.commitLine}\n${st.runLine}"
            } else {
                st.commitLine
            }
        }
    }

    fun pushDeepGo() {
        if (!termuxPermGranted) {
            permLauncher.launch(TermuxBridge.PERM_RUN_COMMAND)
            return
        }
        githubStatus = "⏳ deep_go.sh выполняется в Termux…"
        scope.launch {
            TermuxBridge.runAndWatch(
                ctx = ctx,
                cmd = "cd ~/DeepApk && bash deep_go.sh",
                onTick = { _, tail -> githubStatus = "⏳ $tail" },
                onDone = { code, body, _ ->
                    githubStatus = if (code == 0) "✅ deep_go.sh завершён" else "⚠️ deep_go.sh exit=$code\n${body.take(300)}"
                }
            )
        }
    }

    fun saveAutomations(tasks: List<ScheduledTask>) {
        scheduledTasks = tasks
        ScheduledTasksStore.save(ctx, tasks)
        AutomationScheduler.scheduleAll(ctx)
    }

    fun openSettingsEntry(id: String) {
        when (id) {
            "provider" -> showProviderDialog = true
            "model" -> showModelDialog = true
            "key" -> showDeepSeekKeyDialog = true
            "balance" -> refreshBalance()
            "baseUrl" -> showProxyDialog = true
            "keyLink" -> keyLinkMeta = ModelCatalog.findProvider(draft.provider)
            "theme" -> showThemeDialog = true
            "palette" -> showPaletteDialog = true
            "font" -> showFontDialog = true
            "params" -> showParamsDialog = true
            "personalization" -> showPromptDialog = true
            "writeConfirm" -> saveNow(draft.copy(writeConfirm = !draft.writeConfirm))
            "termuxPerm" -> permLauncher.launch(TermuxBridge.PERM_RUN_COMMAND)
            "termuxTest" -> if (termuxPermGranted) {
                testLog = ""; testExit = null; testBusy = false; testDur = 0
                showTermuxTest = true
            } else permLauncher.launch(TermuxBridge.PERM_RUN_COMMAND)
            "automations" -> showAutomationDialog = true
            "memory" -> Unit
            "githubRepo" -> showGithubRepoDialog = true
            "githubToken" -> showGithubTokenDialog = true
            "githubStatus" -> refreshGithubStatus()
            "githubPush" -> pushDeepGo()
            "updateCheck" -> checkForUpdates()
        }
    }

    val themeLabel = when (draft.themeMode) {
        "dark" -> "Тёмная"
        "light" -> "Светлая"
        else -> "Система"
    }
    val fontLabel = when {
        draft.fontSizeSp <= 13 -> "Мелкий (${draft.fontSizeSp})"
        draft.fontSizeSp >= 17 -> "Крупный (${draft.fontSizeSp})"
        else -> "Обычный (${draft.fontSizeSp})"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(cardBg)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Text("<", fontSize = 18.sp, fontWeight = FontWeight.Medium)
            }
            Text(
                "Настройки",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(end = 36.dp),
                textAlign = TextAlign.Center
            )
        }

        OutlinedTextField(
            value = settingsQuery,
            onValueChange = { settingsQuery = it },
            placeholder = { Text("🔍 Поиск по настройкам") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            if (settingsQuery.isNotBlank()) {
                val searchResults = SettingsSearch.filter(settingsQuery, draft.provider)
                if (searchResults.isEmpty()) {
                    Text(
                        "Ничего не нашлось по «${settingsQuery.trim()}»",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                    )
                } else {
                    SectionLabel("Поиск")
                    SettingsCard(cardBg) {
                        searchResults.forEachIndexed { idx, entry ->
                            if (idx > 0) HorizontalDivider(color = dividerCol)
                            SettingsRow(entry.icon, entry.title, entry.section) {
                                settingsQuery = ""
                                openSettingsEntry(entry.id)
                            }
                        }
                    }
                }
            } else {
            val pMeta = ModelCatalog.findProvider(draft.provider)
            val mMeta = ModelCatalog.findModel(draft.provider, draft.activeModelLabel())
            val activeK = draft.activeKey()
            SectionLabel("Выбор ИИ")
            SettingsCard(cardBg) {
                SettingsRow("⚡", "Активный ИИ", draft.providerLabel()) { showProviderDialog = true }
                HorizontalDivider(color = dividerCol)
                SettingsRow("💎", "Модель (нажми)", draft.activeModelLabel()) { showModelDialog = true }
                if (mMeta != null) Text("${mMeta.tag} · ${mMeta.fitsFor}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 44.dp, end = 14.dp, bottom = 10.dp))
            }
            Spacer(Modifier.height(14.dp))
            SectionLabel("Ключ: ${pMeta.title}")
            SettingsCard(cardBg) {
                if (draft.provider == "deepseek") {
                    SettingsRow("💰", "Баланс DeepSeek", balance) { refreshBalance() }
                    HorizontalDivider(color = dividerCol)
                }
                if (draft.provider == "custom") {
                    SettingsRow("🔗", "Base URL", draft.customBaseUrl.removePrefix("https://")) { showProxyDialog = true }
                    HorizontalDivider(color = dividerCol)
                }
                SettingsRow("🔑", if (draft.provider == "kilo") "API-ключ Kilo" else "API-ключ", if (activeK.isBlank()) { if (draft.provider == "kilo") "Пусто = анонимно (:free)" else "Не задан" } else "${activeK.take(4)}•••${activeK.takeLast(4)}") { showDeepSeekKeyDialog = true }
                if (draft.provider == "kilo") Text("Пустой ключ — анонимный режим бесплатных :free моделей. Свой ключ с app.kilo.ai убирает общий IP-лимит.", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 44.dp, end = 14.dp, bottom = 10.dp))
                HorizontalDivider(color = dividerCol)
                SettingsRow("🌐", "Получить ключ", pMeta.keyUrl.removePrefix("https://")) { keyLinkMeta = pMeta }
            }
            Spacer(Modifier.height(14.dp))
            SectionLabel("Приложение")
            SettingsCard(cardBg) {
                SettingsRow(
                    icon = "☀",
                    title = "Внешний вид",
                    value = themeLabel,
                    onClick = { showThemeDialog = true }
                )
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "🎨",
                    title = "Цветовая палитра",
                    value = ThemePalettes.find(draft.palette).title,
                    onClick = { showPaletteDialog = true }
                )
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "AA",
                    title = "Размер шрифта",
                    value = fontLabel,
                    onClick = { showFontDialog = true }
                )
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "💬",
                    title = "Стиль чата",
                    value = draft.chatStyleLabel(),
                    onClick = { showChatStyleDialog = true }
                )
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "🎛",
                    title = "Параметры (код / текст)",
                    value = (if (draft.thinkingEnabled) "Think" else "T=${"%.1f".format(draft.temperature)}") + " · ${draft.maxTokens / 1024}K",
                    onClick = { showParamsDialog = true }
                )
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "✎",
                    title = "Персонализация",
                    value = if (draft.systemPrompt.trim() == AppSettings.DEFAULT_SYSTEM_PROMPT.trim()) "По умолчанию" else draft.systemPrompt.take(18) + "…",
                    onClick = { showPromptDialog = true }
                )
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "✏️",
                    title = "Подтверждать правки",
                    value = if (draft.writeConfirm) "Диалог перед каждой правкой" else "Автоматически",
                    onClick = { saveNow(draft.copy(writeConfirm = !draft.writeConfirm)) }
                )
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("Termux")
            SettingsCard(cardBg) {
                SettingsRow(
                    icon = "▶",
                    title = "Прямой запуск команд",
                    value = if (termuxPermGranted) "Разрешено" else "Запросить",
                    onClick = { permLauncher.launch(TermuxBridge.PERM_RUN_COMMAND) }
                )
                SettingsRow(
                    icon = "🧪",
                    title = "Тест Termux (runAndWatch)",
                    value = if (termuxPermGranted) "▶ Проверить" else "Нужно разрешение",
                    onClick = {
                        if (termuxPermGranted) {
                            testLog = ""; testExit = null; testBusy = false; testDur = 0
                            showTermuxTest = true
                        } else permLauncher.launch(TermuxBridge.PERM_RUN_COMMAND)
                    }
                )
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("GitHub")
            SettingsCard(cardBg) {
                SettingsRow(
                    icon = "🌐",
                    title = "Репозиторий GitHub",
                    value = draft.githubRepo,
                    onClick = { showGithubRepoDialog = true }
                )
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "🔑",
                    title = "GitHub токен",
                    value = if (draft.githubToken.isBlank()) "Не задан (публичные чтения)" else "Задан",
                    onClick = { showGithubTokenDialog = true }
                )
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "📦",
                    title = if (githubChecking) "Запрашиваю статус…" else "Статус последнего коммита",
                    value = "Проверить",
                    onClick = { refreshGithubStatus() }
                )
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "🚀",
                    title = "Запушить (deep_go.sh)",
                    value = if (termuxPermGranted) "Выполнить в Termux" else "Нужно разрешение Termux",
                    onClick = { pushDeepGo() }
                )
            }
            if (githubStatus.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    githubStatus,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("Автоматизации")
            SettingsCard(cardBg) {
                if (scheduledTasks.isEmpty()) {
                    Text(
                        "Нет автоматизаций. Задача по таймеру поставит сообщение в активный чат и придёт уведомлением.",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                } else {
                    scheduledTasks.forEachIndexed { idx, task ->
                        if (idx > 0) HorizontalDivider(color = dividerCol)
                        SettingsRow(
                            icon = "⏰",
                            title = task.title,
                            value = if (task.enabled) "каждые ${task.intervalMinutes} мин" else "выключена",
                            onClick = { saveAutomations(scheduledTasks.map { if (it.id == task.id) it.copy(enabled = !it.enabled) else it }) }
                        )
                        Row(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { saveAutomations(scheduledTasks.filter { it.id != task.id }) }) {
                                Text("✕ Удалить", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
                HorizontalDivider(color = dividerCol)
                SettingsRow(
                    icon = "＋",
                    title = "Добавить автоматизацию",
                    value = "По таймеру",
                    onClick = { showAutomationDialog = true }
                )
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("Память")
            SettingsCard(cardBg) {
                Column(Modifier.padding(12.dp)) {
                    OutlinedTextField(
                        value = memoryQuery,
                        onValueChange = { memoryQuery = it },
                        placeholder = { Text("🔍 Поиск по памяти") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    val visibleFacts = UserMemoryPolicy.searchFacts(memoryFacts, memoryQuery)
                    if (visibleFacts.isEmpty()) {
                        Text(
                            if (memoryFacts.isEmpty()) "Фактов пока нет — напишите в чате «запомни …»." else "Ничего не нашлось по поиску.",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        visibleFacts.forEachIndexed { idx, fact ->
                            if (idx > 0) HorizontalDivider(color = dividerCol)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(fact.text, fontSize = 13.sp)
                                    val dateStr = try {
                                        java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault()).format(java.util.Date(fact.createdAtMs))
                                    } catch (_: Exception) {
                                        ""
                                    }
                                    if (dateStr.isNotBlank()) {
                                        Text(dateStr, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                TextButton(onClick = {
                                    memoryFacts = memoryFacts.filter { it.id != fact.id }
                                    UserMemoryStore.save(ctx, memoryFacts)
                                }) { Text("✕", fontSize = 13.sp) }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("О программе")
            SettingsCard(cardBg) {
                SettingsRow(
                    icon = "ⓘ",
                    title = if (checking) "Проверяю обновления…" else "Проверить обновления",
                    value = "${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})",
                    onClick = { checkForUpdates() }
                )
            }

            if (statusMsg.isNotBlank()) {
                Text(
                    statusMsg,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                )
            }

            update?.let { u ->
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "Доступна версия ${u.latestVersion} (${u.latestBuild})",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (u.notes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(u.notes, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (downloading) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { downloadPct / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Скачивание: $downloadPct%", fontSize = 11.5.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = !downloading,
                                onClick = {
                                    downloading = true
                                    downloadPct = 0
                                    scope.launch {
                                        val file = withContext(Dispatchers.IO) {
                                            UpdateChecker.downloadApk(ctx, u) { pct ->
                                                downloadPct = pct
                                            }
                                        }
                                        downloading = false
                                        if (file != null) {
                                            Toast.makeText(
                                                ctx,
                                                "Сохранено в Download/${u.fileName}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            UpdateChecker.installApk(ctx, file)
                                        } else {
                                            Toast.makeText(ctx, "Ошибка скачивания APK", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            ) { Text(if (downloading) "Загрузка…" else "Установить") }
                            OutlinedButton(onClick = {
                                TermuxBridge.copyToClipboard(ctx, u.apkUrl)
                                Toast.makeText(ctx, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
                            }) { Text("Копировать ссылку") }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showProviderDialog) {
        ProviderGuideDialog(draft.provider, { saveNow(draft.copy(provider = it)); showProviderDialog = false }, { keyLinkMeta = it }, { showProviderDialog = false })
    }
    if (showDeepSeekKeyDialog) {
        val pm = ModelCatalog.findProvider(draft.provider)
        KeyInputDialog("Ключ: ${pm.title}", draft.activeKey(), pm.keyHint, { saveNow(draft.withActiveKey(it)); showDeepSeekKeyDialog = false }, { showDeepSeekKeyDialog = false })
    }
    if (showModelDialog) {
        RichModelDialog(draft.provider, draft.activeModelLabel(), { saveNow(draft.withActiveModel(it)); showModelDialog = false }, { keyLinkMeta = ModelCatalog.findProvider(draft.provider) }, { showModelDialog = false })
    }
    if (showProxyDialog) {
        CustomProxyDialog(draft.customBaseUrl, { saveNow(draft.copy(customBaseUrl = it)); showProxyDialog = false }, { showProxyDialog = false })
    }
    keyLinkMeta?.let { KeyLinkDialog(it) { keyLinkMeta = null } }
    if (showParamsDialog) {
        ParamsCodeDialog(draft.temperature, draft.maxTokens, { tp, mt -> saveNow(draft.copy(temperature = tp, maxTokens = mt)); showParamsDialog = false }, { showParamsDialog = false })
    }
    if (showTermuxTest) {
        AlertDialog(
            onDismissRequest = { if (!testBusy) showTermuxTest = false },
            title = { Text("🧪 Тест Termux", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Text("bash: date; pwd; uname -a; echo TERMUX_OK", fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    if (testBusy) {
                        Text("⏳ $testLog", fontSize = 12.sp)
                    } else if (testExit != null) {
                        Text("exit=$testExit · ${testDur}s", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.height(180.dp).fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp))
                            .padding(6.dp)) {
                            Text(testLog, fontSize = 11.sp, modifier = Modifier.verticalScroll(rememberScrollState()))
                        }
                    } else {
                        Text("Нажми ▶ Выполнить", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                if (testBusy) TextButton(onClick = {}, enabled = false) { Text("⏳") }
                else Button(onClick = {
                    testBusy = true; testLog = ""; testExit = null; testDur = 0
                    scope.launch {
                        TermuxBridge.runAndWatch(
                            ctx = ctx,
                            cmd = "echo \"=== test ===\" ; date ; pwd ; uname -a ; echo TERMUX_OK",
                            onTick = { elapsed, tail -> testLog = "⏳ ${elapsed}с · $tail" },
                            onDone = { code, body, dur ->
                                testBusy = false; testExit = code; testDur = dur; testLog = body
                            }
                        )
                    }
                }) { Text("▶ Выполнить") }
            },
            dismissButton = {
                TextButton(onClick = { if (!testBusy) showTermuxTest = false }) { Text("✕") }
            }
        )
    }

    if (showGithubRepoDialog) {
        var ghRepo by remember { mutableStateOf(draft.githubRepo) }
        AlertDialog(
            onDismissRequest = { showGithubRepoDialog = false },
            title = { Text("Репозиторий GitHub", fontSize = 17.sp) },
            text = {
                OutlinedTextField(
                    value = ghRepo,
                    onValueChange = { ghRepo = it },
                    placeholder = { Text("Garickbox/DeepApk") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val slug = GithubStatusPolicy.parseRepoSlug(ghRepo)
                    if (slug != null) {
                        saveNow(draft.copy(githubRepo = slug))
                        showGithubRepoDialog = false
                    } else {
                        githubStatus = "Неверный формат репозитория: нужен owner/repo"
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { showGithubRepoDialog = false }) { Text("Отмена") } }
        )
    }

    if (showGithubTokenDialog) {
        var ghToken by remember { mutableStateOf(draft.githubToken) }
        AlertDialog(
            onDismissRequest = { showGithubTokenDialog = false },
            title = { Text("GitHub токен", fontSize = 17.sp) },
            text = {
                Column {
                    OutlinedTextField(
                        value = ghToken,
                        onValueChange = { ghToken = it },
                        placeholder = { Text("ghp_… / github_pat_… (нужен для приватных репозиториев)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Пустой токен: публичные репозитории читаются без него. Токен хранится только на устройстве.", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    saveNow(draft.copy(githubToken = ghToken.trim()))
                    showGithubTokenDialog = false
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { showGithubTokenDialog = false }) { Text("Отмена") } }
        )
    }

    if (showAutomationDialog) {
        var autoTitle by remember { mutableStateOf("") }
        var autoPrompt by remember { mutableStateOf("") }
        var autoMinutes by remember { mutableStateOf("60") }
        AlertDialog(
            onDismissRequest = { showAutomationDialog = false },
            title = { Text("Новая автоматизация", fontSize = 17.sp) },
            text = {
                Column {
                    OutlinedTextField(value = autoTitle, onValueChange = { autoTitle = it }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = autoPrompt, onValueChange = { autoPrompt = it }, label = { Text("Задача агенту") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = autoMinutes, onValueChange = { autoMinutes = it }, label = { Text("Каждые N минут") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val mins = AutomationPolicy.parseIntervalMinutes(autoMinutes)
                    if (autoTitle.isNotBlank() && autoPrompt.isNotBlank() && mins != null) {
                        val now = System.currentTimeMillis()
                        saveAutomations(
                            scheduledTasks + ScheduledTask(
                                id = now.toString(),
                                title = autoTitle.trim(),
                                prompt = autoPrompt.trim(),
                                intervalMinutes = mins,
                                createdAtMs = now
                            )
                        )
                        showAutomationDialog = false
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { showAutomationDialog = false }) { Text("Отмена") } }
        )
    }

    if (showPromptDialog) {
        var prompt by remember { mutableStateOf(draft.systemPrompt) }
        AlertDialog(
            onDismissRequest = { showPromptDialog = false },
            title = { Text("Персонализация (System Prompt)", fontSize = 17.sp) },
            text = {
                Column {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        minLines = 5,
                        maxLines = 9,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { prompt = AppSettings.DEFAULT_SYSTEM_PROMPT }) {
                        Text("Сбросить на Termux-промпт")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    saveNow(draft.copy(systemPrompt = prompt))
                    showPromptDialog = false
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showPromptDialog = false }) { Text("Отмена") }
            }
        )
    }
    if (showPaletteDialog) {
        ChoiceDialog(
            title = "Цветовая палитра",
            items = ThemePalettes.ALL.map { it.id to it.title },
            selected = draft.palette,
            onSelect = { pid ->
                saveNow(draft.copy(palette = pid))
                onPaletteChange(pid)
                showPaletteDialog = false
            },
            onDismiss = { showPaletteDialog = false }
        )
    }
    if (showThemeDialog) {
        ChoiceDialog(
            title = "Внешний вид",
            items = listOf(
                "system" to "Система",
                "dark" to "Тёмная",
                "light" to "Светлая"
            ),
            selected = draft.themeMode,
            onSelect = { mode ->
                saveNow(draft.copy(themeMode = mode))
                onThemeChange(mode)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }
    if (showFontDialog) {
        ChoiceDialog(
            title = "Размер шрифта",
            items = listOf(
                "12" to "Очень мелкий (12)",
                "13" to "Мелкий (13)",
                "15" to "Обычный (15)",
                "17" to "Крупный (17)",
                "19" to "Очень крупный (19)",
                "21" to "Гигантский (21)"
            ),
            selected = draft.fontSizeSp.toString(),
            onSelect = { szStr ->
                val sz = szStr.toIntOrNull()
                if (sz != null) {
                    saveNow(draft.copy(fontSizeSp = sz))
                    showFontDialog = false
                }
            },
            onDismiss = { showFontDialog = false }
        )
    }
    if (showChatStyleDialog) {
        ChoiceDialog(
            title = "Стиль чата",
            items = AppSettings.ALL_CHAT_STYLES,
            selected = draft.chatStyle,
            onSelect = { pid ->
                saveNow(draft.withChatStyle(pid))
                showChatStyleDialog = false
            },
            onDismiss = { showChatStyleDialog = false }
        )
    }
}

@Composable
private fun KeyInputDialog(
    title: String,
    initial: String,
    placeholder: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var keyVal by remember { mutableStateOf(initial) }
    var visible by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 17.sp) },
        text = {
            OutlinedTextField(
                value = keyVal,
                onValueChange = { keyVal = it },
                singleLine = true,
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Text(
                        if (visible) "🙈" else "👁",
                        modifier = Modifier.clickable { visible = !visible }.padding(8.dp)
                    )
                },
                placeholder = { Text(placeholder) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(keyVal.trim()) }) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun ChoiceDialog(
    title: String,
    items: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 17.sp) },
        text = {
            Column {
                items.forEach { (id, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(id) }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(selected = selected == id, onClick = { onSelect(id) })
                        Text(label, fontSize = 13.5.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.5.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsCard(bg: Color, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@Composable
private fun SettingsRow(
    icon: String,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 16.sp, modifier = Modifier.width(30.dp))
        Text(
            title,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (value.isNotBlank()) {
            Text(
                value,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp).padding(end = 6.dp)
            )
        }
        Text("›", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
