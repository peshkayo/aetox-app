package com.detox.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.detox.app.domain.session.TimerSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.detoxDataStore by preferencesDataStore(name = "detox_settings")

enum class ThemePreference { System, Light, Dark }

/** Storage IDs stay stable across the 0.6.0 style redesign. */
enum class ThemeStyle(val storageId: String) {
    Dynamic("Dynamic"),
    Focus("Material"),
    Ink("Basic"),
    Aurora("LiquidGlass"),
    Paper("Ocean"),
    Terminal("Forest"),
    Graphite("Ember");

    companion object {
        fun fromStorage(value: String?): ThemeStyle =
            entries.firstOrNull { it.storageId == value } ?: Dynamic
    }
}

/** Small non-relational settings kept in DataStore (per spec: don't duplicate Room state). */
@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME = stringPreferencesKey("theme")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val COOLDOWN_MINUTES = intPreferencesKey("cooldown_minutes")
        val SKIP_LIMIT = intPreferencesKey("skip_limit")
        val SKIP_DATE = stringPreferencesKey("skip_date")
        val SKIP_COUNT = intPreferencesKey("skip_count")
        val SESSION_DURATIONS = stringSetPreferencesKey("session_durations")
        val MAX_SESSION_MINUTES = intPreferencesKey("max_session_minutes")
        val SKIP_DURATION_MINUTES = intPreferencesKey("skip_duration_minutes")
        val ENDING_WARNING_SECONDS = intPreferencesKey("ending_warning_seconds")
    }

    val onboardingCompleted: Flow<Boolean> =
        context.detoxDataStore.data.map { it[Keys.ONBOARDING_COMPLETED] ?: false }

    val theme: Flow<ThemePreference> =
        context.detoxDataStore.data.map {
            runCatching { ThemePreference.valueOf(it[Keys.THEME] ?: "System") }
                .getOrDefault(ThemePreference.System)
        }

    val themeStyle: Flow<ThemeStyle> =
        context.detoxDataStore.data.map {
            ThemeStyle.fromStorage(it[Keys.THEME_STYLE])
        }

    private fun timersFrom(prefs: Preferences): TimerSettings = TimerSettings(
        maxSessionMinutes = prefs[Keys.MAX_SESSION_MINUTES] ?: 10,
        sessionDurations = prefs[Keys.SESSION_DURATIONS]?.mapNotNull(String::toIntOrNull)?.toSet()
            ?.ifEmpty { TimerSettings.DEFAULT_DURATIONS } ?: TimerSettings.DEFAULT_DURATIONS,
        cooldownMinutes = prefs[Keys.COOLDOWN_MINUTES] ?: 10,
        skipLimit = prefs[Keys.SKIP_LIMIT] ?: 3,
        skipDurationMinutes = prefs[Keys.SKIP_DURATION_MINUTES] ?: 1,
        endingWarningSeconds = prefs[Keys.ENDING_WARNING_SECONDS] ?: 30,
    ).normalized()

    val timerSettings: Flow<TimerSettings> = context.detoxDataStore.data.map(::timersFrom)

    /** Read-modify-write inside DataStore's transaction; rapid UI taps cannot lose presets. */
    suspend fun updateTimers(transform: (TimerSettings) -> TimerSettings) {
        context.detoxDataStore.edit { prefs ->
            val timers = transform(timersFrom(prefs)).normalized()
            prefs[Keys.MAX_SESSION_MINUTES] = timers.maxSessionMinutes
            prefs[Keys.SESSION_DURATIONS] = timers.sessionDurations.map(Int::toString).toSet()
            prefs[Keys.COOLDOWN_MINUTES] = timers.cooldownMinutes
            prefs[Keys.SKIP_LIMIT] = timers.skipLimit
            prefs[Keys.SKIP_DURATION_MINUTES] = timers.skipDurationMinutes
            prefs[Keys.ENDING_WARNING_SECONDS] = timers.endingWarningSeconds
        }
    }

    /** Daily equation-skip uses; the counter resets on a new local date. */
    val equationSkipsUsedToday: Flow<Int> =
        context.detoxDataStore.data.map {
            if (it[Keys.SKIP_DATE] == today()) it[Keys.SKIP_COUNT] ?: 0 else 0
        }

    suspend fun setOnboardingCompleted() {
        context.detoxDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = true }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.detoxDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setThemeStyle(style: ThemeStyle) {
        context.detoxDataStore.edit { it[Keys.THEME_STYLE] = style.storageId }
    }

    suspend fun recordEquationSkip() {
        context.detoxDataStore.edit { prefs ->
            val count = if (prefs[Keys.SKIP_DATE] == today()) {
                (prefs[Keys.SKIP_COUNT] ?: 0) + 1
            } else 1
            prefs[Keys.SKIP_DATE] = today()
            prefs[Keys.SKIP_COUNT] = count
        }
    }

    private fun today(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date())

}
