# AGENTS.md — DeepApk

Гайд для любого AI-агента по **DeepApk** (`com.garickbox.deepapk`, `Garickbox/DeepApk`).

## 1. Цель проекта
- **Что делаем:** нативный Android AI-агент (Kotlin, Compose, Material 3, `minSdk 26`, `targetSdk 34`, `arm64-v8a`) для DeepSeek, Gemini, Kilo и OpenAI-compatible с SAF-доступом, Termux-мостом, субагентами, навыками `.deepapk` и офлайн ГОСТ `.docx`.
- **Главный ориентир:** обойти **`aether-aiagent/aether` (Studio 3.2+)** по `IMPROVE_BACKLOG.md` (1 фича за цикл: чистый модуль + pure-JVM тесты + зелёный CI). Сторонние проекты сюда не смешивать.

## 2. Где что лежит (Termux на телефоне)
- **Репозиторий:** `~/DeepApk` (`main`, `origin`: `Garickbox/DeepApk`). Старая папка `DeepApk-work` не используется.
- **Шелл:** `zsh` (`~/.zshrc`, `PATH` включает `~/.local/bin`). **Корень `~` держать чистым** — никаких скриптов и временных файлов в `~`.
- **Скрипты (`~/.local/bin/`, в `PATH`):**
  - `deep_go.sh [patch.py] ["msg"]` — применяет патч (если `.py`), проверяет `git status -s` и `git diff --check`, коммитит, пушит в `main` через `~/.gh_token`, ждёт CI (`deep_watch.sh`). Кнопка в Настройках вызывает `cd ~/DeepApk && bash deep_go.sh`.
  - `deep_watch.sh` — статус GitHub Actions по `HEAD`.
  - `deep_err.sh [run_id]` — качает лог упавшей job GitHub Actions (Python `NoRedirect` для `302` на Azure Blob) и выводит ошибки.
  - `deep_adb.sh [port]` — подключает беспроводной `adb` (`5555`).
- **Временные файлы:** строго `~/.cache/deep_tmp/`.
- **Токен и мост:** `~/.gh_token` (`chmod 600`); `~/.termux/termux.properties` (`allow-external-apps = true` для `TermuxBridge`).

## 3. Чем пользуемся (стек в Termux)
- **Код и CLI:** `ripgrep` (`rg`), `fd`, `bat`, `fzf`, `tree`, `jq`, `gawk`, `sed`, `diffutils`, `patch`, `python`, `micro`, `tmux`.
- **Git и сеть:** `git`, `gh`, `wget`, `curl`, `openssh` (для логов Actions использовать `deep_err.sh`, не голый `wget` с `Authorization`).
- **Android / AI / контейнеры:** `android-tools` (`adb`), `termux-api`, `nodejs-lts` (MCP `stdio`), `openjdk-17`, `kotlin`, `llama-cpp` (`llama-cli`/`llama-server`), `proot-distro`, `clang`, `cmake`, `ninja`.

## 4. Карта репозитория (`~/DeepApk`)
- `.github/workflows/build.yml` — CI: `./gradlew testDebugUnitTest --no-daemon` -> `assembleDebug` -> релиз `DeepApk-build-N.apk` (`versionCode = github.run_number`).
- **UI:** `MainActivity.kt`, `ChatScreen.kt`, `ChatTopBar.kt`, `ChatFeed.kt`, `ChatInputBar.kt`, `ChatMessageCards.kt`, `ChatDrawer.kt`, `MarkdownRenderer.kt`, `ThemePalettes.kt`, `SettingsScreen.kt`, `SettingsSearch.kt`, `OnboardingDialog.kt`.
- **Агент/SAF/Termux:** `ProjectFs.kt`, `ChatSafController.kt`, `TagProtocol.kt`, `TermuxProtocol.kt`, `SubagentProtocol.kt`, `SubagentRunner.kt`, `FleetView.kt`, `TaskPlan.kt`, `SteeringQueue.kt`, `WriteConfirmDialog.kt`, `StreamWriteCards.kt`, `RepoMapCache.kt`, `TermuxBridge.kt` *(заморожен)*, `ChatTermuxRunner.kt` *(заморожен)*.
- **LLM и сервисы:** `DeepSeekApi.kt`, `ModelsApi.kt`, `ModelCatalog.kt`, `ChatHistory.kt`, `ContextHygiene.kt`, `StreamPrep.kt`, `PromptCachePolicy.kt`, `SessionModelPolicy.kt`, `ChatStore.kt`, `PresetStore.kt` (`CURRENT_VER = 49`), `UserMemoryStore.kt`, `ScheduledTasksStore.kt`, `AutomationScheduler.kt`, `WebTools.kt`, `VoiceIO.kt`, `DocxEngine.kt`, `SkillPackage.kt`, `GithubApi.kt`, `CompletionNotifier.kt`, `DoctorChecks.kt`, `OcrCache.kt`, `UpdateChecker.kt`.
- **Навыки и тесты:** `app/src/main/assets/skills/*.md`, `app/src/test/java/com/garickbox/deepapk/*Test.kt`, `IMPROVE_BACKLOG.md`, `GGUF_EVALUATION.md`, `README.md`.

## 5. Правила и грабли
1. **Сборка — в GitHub Actions CI:** `./gradlew` в Termux не гонять (падает `aapt2` / виснет). Проверять `git status -s`, `git diff --check`, pure-JVM тестами и `deep_watch.sh` / `deep_err.sh`.
2. **Контракты:** не ломать `TermuxBridge.kt`, `ChatTermuxRunner.kt` и `app/debug.keystore`; не понижать `versionCode`.
3. **Чистый код:** не раздувать `ChatScreen.kt`/`ProjectFs.kt`; новую логику выносить в отдельные модули (<= 300 строк).
4. **Kotlin/Compose/JUnit:** в `app/build.gradle.kts` нет `material-icons-core` (`Icon`/`Icons.Default.*` запрещены); в `app/src/test/` только `junit:4.13.2` (запрещены `org.json.*`, `android.*`, `Uri`, `Log`); regex в `Regex("""...""")`; не писать `return` внутри `= try { ... }`.
5. **Навыки:** при правке `assets/skills/*.md` всегда увеличивать `CURRENT_VER` в `PresetStore.kt` (+1) и обновлять `deepapk_dev.md` + `AGENTS.md`.
