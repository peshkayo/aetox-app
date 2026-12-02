package com.detox.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.detoxDataStore by preferencesDataStore(name = "detox_settings")

enum class ThemePreference { System, Light, Dark }

/** Small non-relational settings kept in DataStore (per spec: don't duplicate Room state). */
@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME = stringPreferencesKey("theme")
        val SKIP_DATE = stringPreferencesKey("skip_date")
        val SKIP_COUNT = intPreferencesKey("skip_count")
    }

    /** Daily equation-skip uses; the counter resets on a new local date. */
    val equationSkipsUsedToday: Flow<Int> =
        context.detoxDataStore.data.map {
            if (it[Keys.SKIP_DATE] == today()) it[Keys.SKIP_COUNT] ?: 0 else 0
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

    val onboardingCompleted: Flow<Boolean> =
        context.detoxDataStore.data.map { it[Keys.ONBOARDING_COMPLETED] ?: false }

    val theme: Flow<ThemePreference> =
        context.detoxDataStore.data.map {
            runCatching { ThemePreference.valueOf(it[Keys.THEME] ?: "System") }
                .getOrDefault(ThemePreference.System)
        }

    suspend fun setOnboardingCompleted() {
        context.detoxDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = true }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.detoxDataStore.edit { it[Keys.THEME] = theme.name }
    }
}
