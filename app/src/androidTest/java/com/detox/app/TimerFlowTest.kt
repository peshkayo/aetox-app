package com.detox.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.content.ContentValues
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.graphics.Bitmap
import com.detox.app.data.local.DetoxDatabase
import com.detox.app.data.local.ThemeStyle
import com.detox.app.data.local.ThemePreference
import com.detox.app.domain.session.AppState
import com.detox.app.domain.session.TimerSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs on a clean Android emulator. Inject a synthetic controlled-package launch
 * through the same coordinator entry point as AccessibilityService; no changes
 * to system accessibility permissions or real third-party app data are needed.
 * The actual Compose UI, DataStore, Room and Android session service are used.
 */
@RunWith(AndroidJUnit4::class)
class TimerFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val activity get() = compose.activity
    private val coordinator get() = activity.coordinator
    private val settings get() = activity.settings

    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 20_000) {
            compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForState(state: AppState) {
        compose.waitUntil(timeoutMillis = 20_000) { coordinator.snapshot.value.state == state }
    }

    private fun click(text: String, substring: Boolean = false) {
        waitForText(text, substring)
        compose.onNodeWithText(text, substring = substring).performClick()
    }

    private fun setTimer(tag: String, value: Int, predicate: (TimerSettings) -> Boolean) {
        compose.onNodeWithTag("$tag-input").performScrollTo().performTextReplacement(value.toString())
        compose.onNodeWithTag("$tag-save").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            runBlocking { predicate(settings.timerSettings.first()) }
        }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        // Compose idle confirms semantics, but Android can still be presenting
        // the outgoing navigation frame. Let the real display settle too.
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        SystemClock.sleep(1_000)
        // Gradle uninstalls the app after a connected test, deleting its private
        // files. MediaStore retains the synthetic QA images on the isolated
        // emulator long enough for adb to export them.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val resolver = activity.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AetoxVerification")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }))
        val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
            }
            check(resolver.update(uri, ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }, null, null) == 1)
        } finally { bitmap.recycle() }
    }

    private fun intercept() {
        runBlocking { assertFalse(coordinator.onControlledAppLaunched("com.detox.synthetic")) }
        waitForText("Вычислите дискриминант", substring = true)
    }

    private fun solve() {
        val answer = coordinator.currentEquation()!!.discriminant().toString()
        compose.onNodeWithTag("equation-answer").performTextReplacement(answer)
        click("Проверить")
        waitForText("Выберите длительность")
    }

    private fun waitForStyle(style: ThemeStyle) {
        compose.waitUntil(timeoutMillis = 20_000) {
            compose.onAllNodes(hasTestTag("style-${style.name}") and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(style, runBlocking { settings.themeStyle.first() })
    }

    private fun selectStyle(style: ThemeStyle) {
        compose.onNodeWithTag("style-${style.name}").performScrollTo().performClick()
        waitForStyle(style)
    }

    private fun waitForAppearance(style: ThemeStyle, mode: ThemePreference) {
        val tag = "appearance-${style.name}-${mode.name.lowercase()}"
        compose.waitUntil(timeoutMillis = 20_000) {
            compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun verifyThemes() {
        for ((mode, label) in listOf(ThemePreference.Light to "Светлая", ThemePreference.Dark to "Тёмная")) {
            click(label)
            compose.waitUntil(timeoutMillis = 20_000) { runBlocking { settings.theme.first() == mode } }
            selectStyle(ThemeStyle.Dynamic)
            waitForAppearance(ThemeStyle.Dynamic, mode)
            capture("styles-${mode.name.lowercase()}-picker")
            for (style in ThemeStyle.entries) {
                selectStyle(style)
                compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                waitForText("Сегодня")
                waitForAppearance(style, mode)
                compose.onNodeWithText("Сессий сегодня").assertIsDisplayed()
                capture("style-${mode.name.lowercase()}-${style.name.lowercase()}")
                click("Настройки")
            }
        }

        // Verify actual persistence and the previous Aurora nested-dialog bug.
        selectStyle(ThemeStyle.Aurora)
        compose.activityRule.scenario.recreate()
        waitForText("Настройки")
        waitForStyle(ThemeStyle.Aurora)
        waitForAppearance(ThemeStyle.Aurora, ThemePreference.Dark)
        assertEquals(ThemePreference.Dark, runBlocking { settings.theme.first() })
        compose.onNodeWithText("Сбросить статистику").performScrollTo().performClick()
        click("Отмена")
        selectStyle(ThemeStyle.Focus)
        compose.onNodeWithText("Светлая").performScrollTo().performClick()
        compose.waitUntil(20_000) { runBlocking { settings.theme.first() == ThemePreference.Light } }
    }

    @Test fun settingsSessionsSkipsCooldownAndHistory() {
        compose.waitUntil(timeoutMillis = 20_000) {
            compose.onAllNodesWithText("Продолжить").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Сегодня").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithText("Продолжить").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Продолжить").performScrollTo().performClick()
        }
        waitForText("Сегодня")
        click("Настройки")
        verifyThemes()
        setTimer("max", 60) { it.maxSessionMinutes == 60 }
        setTimer("cooldown", 0) { it.cooldownMinutes == 0 }
        capture("01-timers")
        setTimer("skip-limit", 2) { it.skipLimit == 2 }
        setTimer("skip-duration", 3) { it.skipDurationMinutes == 3 }
        setTimer("warning", 0) { it.endingWarningSeconds == 0 }
        capture("02-warning-and-skip")
        compose.onNodeWithTag("custom-duration-input").performScrollTo().performTextReplacement("45")
        compose.onNodeWithTag("custom-duration-add").performScrollTo().performClick()
        compose.waitUntil(10_000) { runBlocking { 45 in settings.timerSettings.first().sessionDurations } }
        capture("03-custom-presets")

        // Activity recreation exercises persisted settings and navigation.
        compose.activityRule.scenario.recreate()
        waitForText("Таймеры и ограничения")
        val saved = runBlocking { settings.timerSettings.first() }
        assertEquals(60, saved.maxSessionMinutes)
        assertEquals(0, saved.cooldownMinutes)
        assertTrue(45 in saved.sessionDurations)
        assertEquals(3, saved.skipDurationMinutes)
        assertEquals(0, saved.endingWarningSeconds)
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForText("Сегодня")

        // Solve/cancel does not leave a stale pending challenge.
        intercept()
        solve()
        click("Отмена")
        waitForState(AppState.Idle)
        waitForText("Сегодня")

        // Actual 45-minute UI preset and Room row; zero pause returns to dashboard.
        intercept()
        solve()
        waitForText("Максимум: 60 мин")
        capture("04-duration-picker")
        click("45 мин")
        waitForState(AppState.ActiveSession)
        waitForText("Сессия активна")
        assertEquals(45 * 60_000L, coordinator.snapshot.value.activeSession!!.plannedDurationMs)
        waitForAppearance(ThemeStyle.Focus, ThemePreference.Light)
        capture("05-active-session")
        // The same live session must stay active when the appearance changes.
        runBlocking {
            settings.setThemeStyle(ThemeStyle.Aurora)
            settings.setTheme(ThemePreference.Dark)
        }
        waitForAppearance(ThemeStyle.Aurora, ThemePreference.Dark)
        capture("05b-aurora-active-session")
        val db = DetoxDatabase.get(activity.applicationContext)
        assertEquals(45 * 60, runBlocking { db.sessionDao().getActiveSession()!!.plannedDurationSeconds })
        click("Завершить раньше")
        waitForState(AppState.Idle)
        waitForText("Сегодня")

        // Configured independent 3-minute skip and daily counter.
        intercept()
        click("Пропустить на 3 мин", substring = true)
        waitForState(AppState.ActiveSession)
        waitForText("Сессия активна")
        assertEquals(180_000L, coordinator.snapshot.value.activeSession!!.plannedDurationMs)
        assertEquals(1, runBlocking { settings.equationSkipsUsedToday.first() })
        click("Завершить раньше")
        waitForState(AppState.Idle)
        waitForText("Сегодня")

        // Confirmed history cleanup uses the real database and does not reset timers.
        click("Настройки")
        waitForText("Сбросить статистику")
        compose.onNodeWithText("Сбросить статистику").performScrollTo().performClick()
        click("Удалить историю")
        compose.waitUntil(10_000) { coordinator.snapshot.value.sessionsToday == 0 }
        assertEquals(60, runBlocking { settings.timerSettings.first().maxSessionMinutes })
        setTimer("cooldown", 2) { it.cooldownMinutes == 2 }
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForText("Сегодня")

        // Actual Room cooldown survives a recreated activity and keeps its original duration.
        intercept()
        solve()
        click("1 мин")
        waitForState(AppState.ActiveSession)
        waitForText("Сессия активна")
        click("Завершить раньше")
        waitForState(AppState.Cooldown)
        waitForText("Время вышло")
        val pause = runBlocking { db.cooldownDao().getLatest()!! }
        assertEquals(120_000L, pause.endsAt - pause.startedAt)
        compose.activityRule.scenario.recreate()
        waitForText("Время вышло")
        assertEquals(120_000L, coordinator.snapshot.value.cooldownDurationMs)
        capture("06-cooldown")
        assertTrue(coordinator.snapshot.value.cooldownRemainingMs in 1..120_000L)
    }
}
