# ♾ Вечное улучшение DeepApk — бэклог

> Режимы работы с этим файлом: (1) пресет **«Вечное улучшение»** внутри приложения (один запуск = один пункт), (2) агент в Aether по расписанию. Правила обоих — в `app/src/main/assets/skills/self_improve.md` и в `deepapk_dev.md`.
> Жёсткие условия: Termux-слой (`TermuxBridge`/`ChatTermuxRunner`) не ломать; локальный Gradle не запускать (проверка — CI и чистые тесты); `ChatScreen.kt` не раздувать.

## Стадия 0 — стабильное ядро (интеграция Aether → DeepApk)
- [x] P2. Умный бюджет контекста по токенам реальной модели, один расчёт на ход — `ChatHistory.resolveHistoryBudgetChars`, тесты HistoryBudgetTest.
- [x] P1. Статичный префикс + динамический хвост отдельным сообщением + `prompt_cache_key` для OpenAI/OpenRouter — `PromptCachePolicy`, сплит в `ChatScreen.startStream`, `FleetContextSnapshot.dynamicChars`.
- [x] P3. `ContextHygiene` + авто-компакция со summary (порог 90%, transcript ≤24k, хвост ~55%) — тесты ContextHygieneTest.
- [x] P4. Fleet/SubagentRunner: attempts после инкремента, честные статусы TIMEOUT/CANCELLED/ERROR, semaphore 3 — тесты AgentFleetStateTest/SubagentRunnerTest.
- [x] P5. Loop-guard блокирует исполнение тегов повтора и не входит в AUTO-цикл — ветка в `finally` стрима.
- [x] P6. `/btw` side-question: отдельный одноходовой запрос, ответы во Fleet-панели, кнопка «➕ В контекст».
- [x] P7. `/doctor` read-only в пульте Fleet (вкладка «Контекст») — `DoctorChecks`, тесты DoctorChecksTest.
- [x] P10. Кнопка «🧠 Навыки» в чате + «📄 DOCX» с диалогом тонкой настройки (`DocxSetupDialog`, тесты DocxSetupTest).

## Транш 2 — всё как в Aether (прямое требование пользователя)
- [x] T1. Размоноличивание (часть 1): протоколы тегов вынесены из ProjectFs.kt в TagProtocol.kt/TermuxProtocol.kt/SubagentProtocol.kt (909→785 строк), построение ленты чата — ChatFeed.kt. stream-prep вынесен в StreamPrep.kt (P1: extraGlobal/хвост запроса/writeConfirm-приписка, P3: план авто-компакции, baseHistory, stale-проверка; сетевой вызов summary остался в ChatScreen), тесты StreamPrepTest.
- [x] T2. Палитры тем в настройках: SettingsStore.palette + ThemePalettes (5 палитр, «ocean» = прежняя тема дословно) + пикер в экране настроек.
- [x] T3. Субагенты как в Aether: запуск фоном вне streamJob (кнопка «Стоп» их не убивает), отчёт сам пишется в контекст и запускает ход; кнопка «⏹ Остановить всех фоновых» в пульте Fleet.
- [x] T4. Режим подтверждения правок: настройка «Подтверждать правки» (writeConfirm) — диалог WriteConfirmDialog с превью ops, применить/отклонить, результат возвращается моделью следующим сообщением.
- [x] T5. Steering-очередь видимая: уточчения копятся в очередь, чип с текстом и отменой над полем ввода.

## Стадия 1 — вид и удобство уровня Aether
- [x] Визуальное обновление (часть 2): мягкий motion карточек при стриме, полупрозрачные поверхности в духе Aether (палитры уже готовы — ThemePalettes). Сделано: `Modifier.animateItem()` на всех пунктах ленты ChatScreen (user/reasoning/block/pending/footer), `animateContentSize(spring)` на раскрывающихся AssistantReasoningCard/ServiceTranscriptCard, `ThemePalettes.glassy()` — surface α=0.94 и surfaceVariant α=0.92 для всех палитр + полупрозрачные user-пузырь/сектор/карточки рассуждений; зависимость animation. Проверка: CI compile+tests.
- [x] Поиск по экрану настроек (плоский реестр заголовков → переход/якорь), как в Aether. Сделано: `SettingsSearch.kt` — плоский реестр всех 15 строк настроек + чистый фильтр (токены через пробел, гейты по провайдеру для Base URL/баланса), поле поиска в SettingsScreen; тап по результату выполняет то же действие, что строка (диалог/тоггл/разрешение/проверка обновлений — общий `openSettingsEntry`), тесты SettingsSearchTest.
- [x] Расширенные карточки ответов: таблицы с сортировкой, копирование кода в 1 тап, превью diff до/после уже есть — добавить «применить/откатить» из карточки. Сделано: успешное применение пишет карточку `[SAF WRITE OK] … [backup:bak_…]` в ленту (auto-путь и диалог подтверждения), на карточке кнопки «↩ Откатить правки» (rollbackBackup по маркеру, состояние откачено/busy) и для отклонённых правок «✅ Применить всё равно» (ops в памяти ChatScreen, после применения — новая OK-карточка с backup); чистая логика маркеров — `StreamWriteCards`, тесты StreamWriteCardsTest.
- [x] Онбординг первого запуска: выбор провайдера/модели/ключа пошагово вместо голого поля ключа. Сделано: `OnboardingDialog` (3 шага: провайдер из ModelCatalog → ключ с подсказкой/ссылкой получения, kilo без ключа → модель провайдера), показ в ChatScreen при `!hasKey()` и без флага `onboarding_done` (SettingsStore), пропуск/завершение ставят флаг; чистая политика — `OnboardingPolicy` (needs/canFinish/applyTo), тесты OnboardingPolicyTest.
- [x] Per-chat модель и thinking: выбор модели закрепляется за сессией, не «протекает» в другие чаты. Сделано: `ChatSession.modelOverride/thinkingOverride` в индексе ChatStore (миграция старых записей — пустой оверрайд), чистая `SessionModelPolicy` (effectiveModel/effectiveThinking/effectiveSettings), стрим и бюджет контекста идут через effective-настройки активной сессии, выбор модели в топбаре пишет оверрайд сессии (глобальные настройки не трогает), чип «🧠 Think» в топбаре переключает thinking сессии; глобальный дефолт по-прежнему задаётся в настройках, тесты SessionModelPolicyTest.

## Стадия 2 — движок и надёжность
- [x] Персистентность состояния Fleet после смерти процесса (сериализация воркеров в ChatStore, миграция). Сделано: ChatStore.saveFleetWorkers/loadFleetWorkers (`fleet_workers.json`, все поля FleetWorkerState; миграции старых установок не требуется — нет файла = пустой список), ChatScreen восстанавливает состояние при старте и автосохраняет при каждом изменении fleetWorkers; `AgentFleet.restoreAfterProcessDeath` честно помечает бывших RUNNING как ERROR («Процесс был завершён»), тесты FleetPersistenceTest.
- [x] Уведомление о завершении длинных Termux/агентских прогонов (POST_NOTIFICATIONS уже есть). Сделано: `CompletionNotifyPolicy` (порог 30 с; агент — DONE/ERROR/TIMEOUT, не RUNNING/CANCELLED; Termux — только с exit-кодом) + `CompletionNotifier` (канал deepapk_completion, паттерн DocxEngine, тап открывает приложение; без выданного POST_NOTIFICATIONS молча пропускает, а ChatScreen запрашивает разрешение один раз при старте). Хуки: SubagentRunner на finished-воркере, ChatScreen в onDone Termux-раннера (TermuxBridge/контракт не тронуты), тесты CompletionNotifyPolicyTest.
- [x] Явная очередь сообщений и steering-индикация: видно, что ждёт отправки, можно отменить/отредактировать. Сделано: очередь steering — явный список записей (`SteeringQueue`: split/join по "\n---\n" с совместимостью прежней склейки, enqueue/removeAt/preview), чип над вводом показывает заголовок со счётчиком и каждую запись отдельно (превью, ✎/тап — вернуть текст в поле ввода для редактирования, ✕ — снять одну запись, верхний ✕ — очистить всё), тесты SteeringQueueTest.
- [x] Fallback-цепочки моделей прозрачно в UI: бейдж «fallback: X» уже пишется в usage — вынести в карточку Fleet. Сделано: `AgentFleet.fallbackModelFromUsage`/`lastFallbackModel` (парсинг бейджа «· fallback: X» из usage последнего сообщения), строка «Резервная модель (fallback): X» в вкладке «Контекст» пульта Fleet (параметр fallbackModel из ChatScreen, запасной источник — usage снимка контекста), тесты FallbackUsageTest.
- [x] Авто-компакция: ручная кнопка «Сжать контекст сейчас» в пульте Fleet + показ % бюджета по частям (ContextBreakdown-подобно). Сделано: `StreamPrep.compactionPlan(force=true)` для ручного запуска мимо порога 90%, `runManualCompaction` в ChatScreen (тот же summary-запрос, что авто-компакция; результат заменяет messages и персистится), кнопка «🧹 Сжать контекст сейчас» во вкладке Контекст пульта Fleet (доступна вне стрима), `FleetContextSnapshot.historyBudgetChars` + `AgentFleet.contextBreakdown` — строки «Бюджет истории» и «Доли бюджета» (система/хвост/история/вложения/всего в % от бюджета) в той же вкладке, тесты ContextBreakdownTest + force-кейс StreamPrepTest.

## Стадия 3 — расширения (каждый пункт — отдельный запуск)
- [ ] GitHub-интеграция из приложения: статус/CI последнего коммита, пуш через deep_go.sh кнопкой.
- [ ] Автоматизации по расписанию внутри приложения (повторяющиеся задачи агента).
- [ ] Память фактов пользователя (сохранение «запомни…» между сессиями, поиск по памяти).
- [ ] Голос: ввод с микрофона и озвучка ответов (TTS/STT без native-кода, если возможно на minSdk 26).
- [ ] Локальные модели (GGUF): оценка объёма — только после стадий 1–2, отдельным исследовательским запуском.
- [ ] Браузерные инструменты для агента (web_search уже предметно ограничен провайдерами — расширять аккуратно).

## Дальше — бесконечно
- [ ] После стадии 3: агент сам дописывает сюда новые пункты (релизноты Aether, идеи пользователя из чатов) и продолжает цикл. Пункт считается сделанным только с тестом или ручной проверкой, записанной в (x)-строке.
