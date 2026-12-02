package com.cvgai.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore("cvgai_settings_store")

data class AppSettings(
    val languageTag: String? = null,
    val themeMode: String = "SYSTEM",
    val fontScale: Float = 1.0f,
    val onboardingDone: Boolean = false,
    val schemaVersion: Int = 1
)

/** DataStore 设置项；旧 SharedPreferences 值一次性迁移，迁移标记写入后不重复搬。 */
class SettingsStore(context: Context) {

    private val store = context.applicationContext.settingsStore
    private val legacy = context.applicationContext.getSharedPreferences("cvgai_settings", Context.MODE_PRIVATE)

    private val language = stringPreferencesKey("language_tag")
    private val theme = stringPreferencesKey("theme_mode")
    private val font = floatPreferencesKey("font_scale")
    private val onboarded = booleanPreferencesKey("onboarding_done")
    private val schema = intPreferencesKey("settings_schema_version")

    val settings: Flow<AppSettings> = store.data.map { prefs ->
        AppSettings(
            languageTag = prefs[language]?.ifEmpty { null },
            themeMode = prefs[theme] ?: "SYSTEM",
            fontScale = prefs[font] ?: 1.0f,
            onboardingDone = prefs[onboarded] ?: false,
            schemaVersion = prefs[schema] ?: 1
        )
    }

    suspend fun migrateLegacyIfNeeded() {
        if (legacy.getBoolean("migrated_to_datastore", false)) return
        store.edit { prefs ->
            legacy.getString("language_tag", null)?.let { prefs[language] = it }
            if (legacy.contains("dark_theme")) {
                prefs[theme] = if (legacy.getBoolean("dark_theme", false)) "DARK" else "LIGHT"
            }
            if (legacy.contains("font_scale")) prefs[font] = legacy.getFloat("font_scale", 1.0f)
            if (legacy.contains("onboarded")) prefs[onboarded] = legacy.getBoolean("onboarded", false)
            prefs[schema] = 1
        }
        legacy.edit().putBoolean("migrated_to_datastore", true).apply()
    }

    suspend fun setLanguage(tag: String?) = store.edit { prefs ->
        if (tag.isNullOrEmpty()) prefs.remove(language) else prefs[language] = tag
    }

    suspend fun setTheme(mode: String) = store.edit { prefs -> prefs[theme] = mode }

    suspend fun setFontScale(scale: Float) = store.edit { prefs -> prefs[font] = scale }

    suspend fun setOnboardingDone(done: Boolean) = store.edit { prefs -> prefs[onboarded] = done }
}
