package com.detox.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.detoxDataStore by preferencesDataStore(name = "detox_settings")

enum class ThemePreference { System, Light, Dark }

/** Color style presets; Dynamic follows the system palette (Material You). */
enum class ThemeStyle { Dynamic, Material, Basic, LiquidGlass, Ocean, Forest, Ember }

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
            runCatching { ThemeStyle.valueOf(it[Keys.THEME_STYLE] ?: "Dynamic") }
                .getOrDefault(ThemeStyle.Dynamic)
        }

    /** Cooldown length in minutes after a session ends. Default 10. */
    val cooldownMinutes: Flow<Int> =
        context.detoxDataStore.data.map { it[Keys.COOLDOWN_MINUTES] ?: DEFAULT_COOLDOWN_MINUTES }

    /** How many equation skips are allowed per day. Default 3. */
    val skipLimit: Flow<Int> =
        context.detoxDataStore.data.map { it[Keys.SKIP_LIMIT] ?: DEFAULT_SKIP_LIMIT }

    /** Offered session lengths in minutes. Default all of 1/3/5/10. */
    val sessionDurations: Flow<Set<Int>> =
        context.detoxDataStore.data.map {
            val stored = it[Keys.SESSION_DURATIONS]
            if (stored.isNullOrEmpty()) ALL_DURATIONS
            else stored.mapNotNull(String::toIntOrNull)
                .filter { d -> d in 1..MAX_SESSION_DURATION }
                .ifEmpty { ALL_DURATIONS }.toSet()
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
        context.detoxDataStore.edit { it[Keys.THEME_STYLE] = style.name }
    }

    suspend fun setCooldownMinutes(minutes: Int) {
        context.detoxDataStore.edit { it[Keys.COOLDOWN_MINUTES] = minutes.coerceIn(1, 120) }
    }

    suspend fun setSkipLimit(limit: Int) {
        context.detoxDataStore.edit { it[Keys.SKIP_LIMIT] = limit.coerceIn(0, 10) }
    }

    suspend fun setSessionDurations(durations: Set<Int>) {
        val valid = durations.filter { it in 1..MAX_SESSION_DURATION }.toSet()
        if (valid.isEmpty()) return
        context.detoxDataStore.edit {
            it[Keys.SESSION_DURATIONS] = valid.map(Int::toString).toSet()
        }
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

    companion object {
        const val DEFAULT_COOLDOWN_MINUTES = 10
        const val DEFAULT_SKIP_LIMIT = 3
        val ALL_DURATIONS = setOf(1, 3, 5, 10)
        const val MAX_SESSION_DURATION = 10
    }
}
