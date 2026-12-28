# Δetox — заметки для разработки

> Для ИИ-агентов и новых разработчиков сначала читай **`AI_CONTEXT.md`** —
> там полное описание архитектуры, окружения и ограничений.

Android-приложение (Kotlin + Jetpack Compose + Material 3), локальный барьер
перед короткими видео/соцсетями: математическая задача → выбор сессии
1/3/5/10 мин (по умолчанию) → настраиваемый cooldown. Спецификация: `Detox_AI_Development_Prompt.md`.

## Окружение (эта машина)

- JDK 17: `~/jdk-17.0.21.1+2` — системный JDK 27 слишком новый для Gradle 8.14.
  Сборка: `export JAVA_HOME=~/jdk-17.0.21.1+2 ANDROID_HOME=~/android-sdk`
- Android SDK: `~/android-sdk` (cmdline-tools/latest, platforms;android-36, build-tools)
- Gradle 8.14.3: `~/gradle-8.14.3`, wrapper уже сгенерирован (`./gradlew`)
- `settings.gradle.kts` использует зеркала maven.aliyun.com — dl.google.com
  и repo1.maven.org с этой сети рвут TLS-соединения у JVM-клиентов Gradle.
- compileSdk 36: свежие androidx (compose ui 1.12+, core 1.19+) требуют
  SDK 37 / AGP 9.x — пины версий в `gradle/libs.versions.toml` подбирались
  под AGP 8.13.2. При обновлении зависимостей проверять AAR metadata.

## Команды

```bash
export JAVA_HOME=~/jdk-17.0.21.1+2 ANDROID_HOME=~/android-sdk
./gradlew assembleDebug      # сборка APK -> app/build/outputs/apk/debug/
./gradlew assembleRelease    # подписанный release (нужен local.properties:
                           # detox.storeFile/storePassword/keyAlias/keyPassword,
                           # keystore лежит в ~/detox-release.jks, НЕ в репо)
gh release create vX.Y.Z app/build/outputs/apk/release/app-release.apk --title "..." --notes "..."
./gradlew test               # unit-тесты (JVM): math engine + SessionCoordinator
./gradlew connectedDebugAndroidTest  # инструментальные тесты (нужно устройство)
```

## Структура

- `domain/math` — генератор квадратных уравнений, уровни сложности (pure Kotlin)
- `domain/session` — `SessionCoordinator`: машина состояний, cooldown, сессии
- `data/local` — Room (sessions, equation_attempts, controlled_apps, cooldowns) + DataStore
- `data/repository` — Room-реализации `SessionStore`
- `platform` — `DetoxAccessibilityService` (только TYPE_WINDOW_STATE_CHANGED,
  без чтения контента), `InstalledAppsProvider`
- `presentation` — Compose-экраны + ViewModel + навигация
- `di` — Hilt-модули

## Ключевые инварианты

- Все пользовательские таймеры задаёт `TimerSettings`; прежние лимиты 10 минут
  и пауза 10 минут остаются значениями по умолчанию, а не жёсткими ограничениями.
- Сложность зависит только от числа сессий за локальные сутки, не от ошибок.
- Таймер сессии — `SystemClock.elapsedRealtime()`; persisted-дедлайны — wall clock.
