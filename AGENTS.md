# AGENTS.md — DeepApk

Android-клиент для DeepSeek / Gemini / ProxyAPI с доступом к коду через SAF, единым окном Termux, навыками `.deepapk` и генерацией ГОСТ `.docx`. Актуальный рабочий клон: `DeepApk-work` (синхронизирован с `origin/main`). Папка `~/DeepApk` устарела — правки вносить только сюда.

## Быстрый старт (сборка на телефоне)

Проект собирается Gradle через обёртку `gradlew`. На телефоне без Android SDK сборка выполняется в привилегированном shell (Shizuku / Wireless ADB) с переменными окружения из `/data/local/tmp/aether/com.aether.app/linux`.

### Переменные окружения для сборки

```bash
export HOME=/data/local/tmp/aether-scratch/homeX
export GRADLE_USER_HOME=/data/local/tmp/aether-scratch/gradle-home   # уже содержит кэш Gradle 8.9
export ANDROID_HOME=/data/local/tmp/aether/com.aether.app/linux/home/android-sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=/data/local/tmp/aether-scratch/tmpX"
export GITHUB_RUN_NUMBER=193   # версия APK: 1.0.<число>, должна быть выше установленной
```

`HOME` и `tmpX` — уникальные на сессию (избегают конфликтов между параллельными сборками).

### Команда сборки

```bash
cd DeepApk-work
bash gradlew assembleDebug -Pandroid.aapt2FromMavenOverride=/data/local/tmp/aether/com.aether.app/linux/bin/aapt2 --console=plain --no-daemon
```

- `gradlew` не имеет бита исполнения — запускать через `bash gradlew`.
- Wrapper качает дистрибутив Gradle 8.9 при первом запуске; кэш хранится в `GRADLE_USER_HOME`.
- Выходной APK: `app/build/outputs/apk/debug/app-debug.apk`.
- APK подписан `app/debug.keystore` (alias `androiddebugkey`, пароли `android`) — той же подписью, что и установленная на телефоне версия. Ставить можно поверх без удаления.
- **Нельзя** устанавливать APK с `versionCode` ниже установленного на телефоне (Android заблокирует понижение). Перед сборкой увеличьте `GITHUB_RUN_NUMBER`.

### Установка собранного APK

```bash
pm install -r /путь/к/app-debug.apk
```

ПриConflict подписи — удалите старую версию (`pm uninstall com.garickbox.deepapk`), но тогда **исчезнут чаты и локальные данные**.

## Структура репозитория

```
DeepApk-work/
├── build.gradle.kts          # плагины Android Gradle 8.7.3 + Kotlin 1.9.24
├── settings.gradle.kts       # репозитории, модуль :app
├── gradle.properties         # JVM-аргументы, AndroidX, официальный стиль Kotlin
├── gradlew                   # Gradle wrapper (не исполняемый — через bash)
├── deep_go.sh                # коммит + пуш (кнопка в приложении или вручную)
├── app/
│   ├── build.gradle.kts      # compileSdk=34, minSdk=26, targetSdk=34, arm64-v8a, Compose
│   ├── debug.keystore        # debug-ключ подписи (совпадает с установленным APK)
│   └── src/main/java/com/garickbox/deepapk/
│       ├── MainActivity.kt   # точка входа, MaterialTheme + палитры
│       ├── ChatScreen.kt     # основной экран чата, лента, ввод, стрим ответа
│       ├── ChatTopBar.kt     # шапка: провайдер, модели, SAF, флит, настройки
│       ├── ChatMessageCards.kt   # карточки сообщений (пользователь / ассистент / футер)
│       ├── ChatDrawer.kt     # боковой ящик со списком чатов
│       ├── ChatStore.kt      # хранение сессий (SharedPreferences)
│       ├── ChatTermuxRunner.kt   # запуск скриптов в Termux из чата
│       ├── TermuxBridge.kt   # привязка к com.termux.permission.RUN_COMMAND
│       ├── DeepSeekApi.kt    # провайдеры: deepseek / custom / kilo / gemini (Flow<StreamEvent>)
│       ├── SettingsStore.kt  # модель настроек + палитры тем
│       ├── ThemePalettes.kt  # 5 цветовых палитр (ocean, emerald, sunset, violet, mono)
│       ├── MarkdownRenderer.kt   # рендер markdown-блоков сообщений
│       ├── ProjectFs.kt      # SAF-доступ к проекту (tree/grep/read/patch/write)
│       ├── SubagentRunner.kt / SubagentProtocol.kt   # субагенты Fleet
│       ├── WebTools.kt / WebToolsPolicy.kt   # веб-поиск и чтение страниц агентом
│       ├── DocxEngine.kt     # генерация ГОСТ .docx
│       ├── SkillPackage.kt   # навыки .deepapk
│       ├── VoiceIO.kt / VoicePolicy.kt   # STT / TTS
│       ├── OcrCache.kt       # OCR через ML Kit + Tesseract
│       ├── AutomationScheduler.kt / AutomationPolicy.kt   # задачи по расписанию
│       ├── UserMemoryStore.kt / UserMemoryPolicy.kt   # память фактов
│       ├── GithubApi.kt / GithubStatusPolicy.kt   # статус коммита / CI из GitHub
│       ├── OnboardingDialog.kt / OnboardingPolicy.kt  # мастер первого запуска
│       └── … (см. список файлов в пакете)
│   └── src/test/java/com/garickbox/deepapk/   # юнит-тесты (JUnit 4)
├── .github/workflows/build.yml   # CI: тесты + assembleDebug + релиз на GitHub
├── README.md                   # описание возможностей и установка
├── IMPROVE_BACKLOG.md          # бэклог «вечного улучшения» (стадии 0–4)
├── GGUF_EVALUATION.md          # оценка локального GGUF-инференса (исследование)
└── AGENTS.md                   # этот файл
```

## Ключевые модули и ответственность

| Модуль | Что делает |
|--------|------------|
| `ChatScreen.kt` | Экран чата: лента сообщений, секторная подгрузка, стрим ответа через `DeepSeekApi.chatStream`, ввод с вложениями, стринг-интерфейс |
| `DeepSeekApi.kt` | Провайдеры LLM (DeepSeek, ProxyAPI/custom, Kilo, Gemini). Возвращает `Flow<StreamEvent>` (`Reasoning`, `Content`, `SearchInfo`, `Error`, `Done`) |
| `TermuxBridge.kt` / `ChatTermuxRunner.kt` | Запуск bash/python в Termux через `com.termux.RUN_COMMAND`. **Не ломать** — contrato заморожен |
| `ProjectFs.kt` | SAF-доступ к папке проекта: дерево, grep, чтение, патч, запись с бэкапом и откатом |
| `SettingsStore.kt` | Модель `AppSettings` + провайдеры + палитра + стиль чата (`compact`/`terminal`) |
| `ThemePalettes.kt` | 5 цветовых тем; `darkScheme`/`lightScheme` с `glassy()` поверхностями |
| `SubagentRunner.kt` | Fleet субагентов: параллельность (семафор 3), статусы, loop-guard |
| `DocxEngine.kt` | Генерация OOXML .docx по ГОСТ с SVG и HTML-превью |
| `WebTools.kt` | Веб-инструменты агента: `<web_search>`, `<web_read>` |

## Конвенции кодирования

- **Язык**: Kotlin, Jetpack Compose (Material3), Compose Animation.
- **Стиль**: официальный Kotlin (`kotlin.code.style=official` в `gradle.properties`).
- **Потоки**: сетевые и долгие операции — `Dispatchers.IO`; обновление UI — `withContext(Dispatchers.Main)`.
- **Состояние**: `remember { mutableStateOf(...) }` для локального состояния ком포унаблов; настройки через `SettingsStore.load/save` в `SharedPreferences`.
- **Версионирование**: `versionCode` берётся из `GITHUB_RUN_NUMBER` (по умолчанию 1), `versionName = "1.0.<число>"`. Перед релизом увеличивайте число.
- **Подпись**: только `debug.keystore` из репозитория. Не меняйте ключ иначе APK не установится поверх установленной версии.
- **Импорты**: grouping `androidx.*`, затем `kotlinx.*`, затем `java.*`, затем проектные `com.garickbox.deepapk.*`.
- **Тексты на экране**: на русском языке.

## Тестирование

Юнит-тесты (JUnit 4) лежат в `app/src/test/java/com/garickbox/deepapk/`. Запуск:

```bash
bash gradlew testDebugUnitTest --no-daemon
```

Перед коммитом обязательно прогоняйте тесты. Новый функционал должен покрываться тестом (`P1/P3 pure prep` — чистая логика без Android-зависимостей).

## Коммит и пуш

Используйте `deep_go.sh` или вручную:

```bash
git add -A
git commit -m "<тип>: <описание>"
git push origin main
```

Перед пушем проверьте:

```bash
git diff --check      # ошибки пробелов — недопустимы
git diff --stat       # что изменилось
```

Типы коммитов (по бэклогу): `feat`, `fix`, `build`, `chore`, `ci`, `ui`, `refactor`, `test`.

## Важные правила (не нарушать)

1. **Termux-слой не ломать.** `TermuxBridge` / `ChatTermuxRunner` — замороженный контракт. Любые изменения в способе запуска команд в Termux требуют согласования.
2. **Не меняйте `debug.keystore`.** Подпись APK должна совпадать с установленной на телефоне, иначе установка поверх не сработает.
3. **Не понижайте `versionCode`.** Установка APK с меньшим кодом заблокирована Android.
4. **Не удаляйте установленное приложение без нужды.** `pm uninstall` стирает чаты и локальные данные.
5. **Шизuku / Wireless ADB** — привилегированный shell для команд устройства. Обычные файлы проекта правьте через file tools, а не через shell вне рабочей области.

## Где найти помощь

- `README.md` — возможности и установка для пользователя.
- `IMPROVE_BACKLOG.md` — бэклог задач (стадии 0–4, «вечное улучшение»).
- `GGUF_EVALUATION.md` — исследование локального GGUF-инференса (этап 1 — провайдер «local» через Termux llama-cli).
- GitHub-релизы: `Garickbox/DeepApk` — готовые APK с подписями иリリース-нотами.
