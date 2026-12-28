# Δetox — контекст для ИИ-агентов и разработчиков

> Этот файл — точка входа для любой ИИ-модели или разработчика, которая
> продолжает работу над проектом. Прочитай его целиком перед изменениями.

## Что это

**Δetox** — локальное Android-приложение (Kotlin + Jetpack Compose + Material 3),
которое создаёт осознанный барьер перед короткими видео и соцсетями
(TikTok, Instagram, YouTube — пользователь выбирает сам).

Флоу: открытие контролируемого приложения → математическая задача
(дискриминант квадратного уравнения) → выбор сессии 1/3/5/10 мин →
по истечении настраиваемый cooldown (10 минут по умолчанию). Всё локально, без аккаунтов и сети.

**Полная спецификация:** `Detox_AI_Development_Prompt.md` — источник истины
по изначальным требованиям. По текущему решению владельца таймеры теперь
настраиваемые; значения из оригинальной спецификации остаются дефолтами.
Актуальные диапазоны см. в `domain/session/TimerSettings.kt`.

## Окружение сборки (эта машина)

```bash
export JAVA_HOME=~/jdk-17.0.21.1+2   # системный JDK 27 слишком новый для Gradle 8.14
export ANDROID_HOME=~/android-sdk    # cmdline-tools/latest, platforms;android-36
export PATH="$ANDROID_HOME/platform-tools:$PATH"   # adb живёт тут, не в PATH
cd ~/Projects/aetox_app
```

```bash
./gradlew assembleDebug     # APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew test              # JVM unit-тесты
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

**Сетевые особенности:** `dl.google.com` и `repo1.maven.org` рвут TLS у
JVM-клиента Gradle → в `settings.gradle.kts` прописаны зеркала
`maven.aliyun.com` (google/central/gradle-plugin). Не убирай их.
KSP резолвится через `resolutionStrategy.eachPlugin` →
`symbol-processing-gradle-plugin` (маркер не везде синхронизирован).

**Версии (gradle/libs.versions.toml):** AGP 8.13.2, Kotlin 2.2.21,
KSP 2.2.21-2.0.5, Hilt 2.57.2, Compose BOM 2026.06.01, compileSdk 36.
Более свежие androidx требуют SDK 37 / AGP 9.x — при обновлении
зависимостей проверяй `checkDebugAarMetadata`.

## Архитектура

Clean Architecture + MVVM, один модуль `:app`, пакет `com.detox.app`:

```
DetoxApp.kt                  Application: Hilt, запускает/останавливает
                             SessionForegroundService по snapshot.state
domain/math/                 ЧИСТЫЙ KOTLIN, без Android — unit-тестируется:
  QuadraticEquation          a,b,c; discriminant() (Long); toString() для UI
  DifficultyLevel            Easy..Challenge по числу сессий за локальные
                             сутки ДО текущей (1-я=Easy ... 5+=Challenge)
  EquationGenerator          Random-инъекция, диапазоны коэффициентов по
                             уровню, защита от повторов (история 30), |D|<=1e6
domain/session/
  SessionModels              AppState enum, SessionSnapshot, ActiveSessionInfo
  SessionCoordinator         ГЛАВНАЯ МАШИНА СОСТОЯНИЙ. Mutex + StateFlow.
                             Инварианты: 1 сессия, max и cooldown из TimerSettings,
                             уровень от числа сессий за день (НЕ от ошибок),
                             монотонные часы для таймера + wall-clock дедлайны
data/local/                  Room (DetoxDatabase v1, схемы в app/schemas/),
                             DataStore (тема, onboarding, счётчик пропусков)
data/repository/             SessionRepository(:SessionStore), ControlledAppsRepository
platform/
  DetoxAccessibilityService  @AndroidEntryPoint; ТОЛЬКО TYPE_WINDOW_STATE_CHANGED,
                             canRetrieveWindowContent=false — не читает экран.
                             Ловит выход контролируемого пакета на передний план.
  SessionForegroundService   Таймер-уведомление всю сессию (LOW канал),
                             настраиваемый heads-up алерт (HIGH канал), по концу
                             выводит MainActivity на передний план (FGS может).
  UsageStatsProvider         UsageStatsManager: время сегодня по пакетам;
                             без разрешения — пусто, UI показывает «нет данных»
  InstalledAppsProvider      Список launcher-приложений через PackageManager
presentation/                Compose-экраны + Hilt ViewModels + NavHost.
                             Навигация ДВИЖЕТСЯ ОТ snapshot.state (LaunchedEffect).
di/AppModule.kt              Hilt: БД, DAO, SessionStore, EquationGenerator,
                             SessionCoordinator (elapsedClock=SystemClock,
                             wallClock=System.currentTimeMillis)
```

## Ключевые потоки

- **Барьер:** AccessibilityService → `coordinator.onControlledAppLaunched(pkg)`
  → если нет активной сессии и нет cooldown → `EquationChallenge`, сервис
  запускает MainActivity. Решил → `DurationSelection` → `startSession(min)`
  → запуск launcher-intent приложения + ActiveSession.
- **Таймер:** SessionForegroundService тикает 1 сек, зовёт
  `coordinator.expireIfNeeded()`; сессия истекает по elapsedRealtime,
  cooldown — по сохранённому wall-clock `cooldownEndsAtMs`; restore()
  завершает истёкшие сессии и восстанавливает оставшуюся паузу.
- **Пропуск уравнения:** до настраиваемого числа в сутки (3 по умолчанию);
  даёт отдельную настраиваемую длительность (1 минута по умолчанию).
  Не требуется наличие этой длительности в пресетах. Счётчик обновляется
  перед переходом в активную сессию.
- **Cooldown:** настраиваемая пауза после завершения, включая досрочную остановку.
  0 отключает паузу, уже начатая пауза сохраняет исходный дедлайн.

## Данные (Room, detox.db)

- `controlled_apps` — выбранные пользователем пакеты (enabled-флаг).
- `sessions` — id, packageName, startedAt, plannedDurationSeconds,
  endedAt, status (planned|active|completed|expired), difficultyLevel.
- `equation_attempts` — a,b,c, correctDiscriminant, submittedAnswer,
  isCorrect, difficultyLevel, createdAt. sessionId nullable (барьер
  проходится ДО создания сессии).
- `cooldowns` — startedAt, endsAt, sourceSessionId.

DataStore (`detox_settings`): onboarding_completed, theme, skip_date/skip_count
и все параметры TimerSettings. Обновления выполняются в одной транзакции.

## Тесты

- `domain/math/EquationGeneratorTest` — формула D, a≠0, границы,
  знаки D, отсутствие повторов, уровень по номеру сессии.
- `domain/session/SessionCoordinatorTest` — FakeSessionStore в памяти,
  фейковые часы (elapsed/wall инъектируются). Сценарии: блокировка запуска,
  новая задача после ошибки, cap 10 мин, нет параллельных сессий,
  expiry→cooldown, cooldown блокирует, сложность от сессий, restore(),
  пользовательские таймеры, отмена и очистка истории.
- `TimerSettingsTest` — валидация, дефолты, предупреждение и длинные таймеры.

## Известные ограничения (честно говори пользователю)

- Barrier работает через AccessibilityService — пользователь может его
  отключить; 100% защиты от обхода на обычном Android нет.
- Возврат в Δetox по истечении сессии работает через FGS startActivity;
  на агрессивных прошивках (MIUI и т.п.) может не сработать.
- «Сегодня» в countSessionsToday считается по SQLite localtime устройства. График недели складывает фактическую длительность завершённых сессий, ограниченную выбранной длительностью.
- При восстановлении уже истёкшая сессия закрывается по сохранённому дедлайну;
  если пауза ещё продолжается, остаётся только её фактический остаток.
  Завершение сессии и сохранение cooldown выполняются одной Room-транзакцией.
- Статистика использования требует спец-разрешения Usage Access.

## Стиль кода

- UI-строки — в `res/values/strings.xml` (русский), composables используют
  stringResource; не хардкодь.
- Бизнес-логика НЕ в Activity/Service — только через SessionCoordinator.
- Комментарии — только где логика неочевидна; не добавляй TODO в критические
  места. Очистка истории выполняется Room-транзакцией, сохраняя активную сессию и паузу.
- Разрабатывай в отдельной ветке; не перезаписывай локальные изменения и не коммить секреты.
