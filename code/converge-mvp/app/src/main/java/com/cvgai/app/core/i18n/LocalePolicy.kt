package com.cvgai.app.core.i18n

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * 语言策略：null=跟随系统；zh-CN / en 为应用内可选。
 * 纯逻辑集中在此，便于 JVM 单测。
 */
object LocalePolicy {
    const val TAG_ZH: String = "zh-CN"
    const val TAG_EN: String = "en"

    val supportedTags: List<String?> = listOf(null, TAG_ZH, TAG_EN)

    fun normalize(tag: String?): String? {
        val value = tag?.trim().orEmpty()
        if (value.isEmpty()) return null
        return when {
            value.startsWith("zh", ignoreCase = true) -> TAG_ZH
            value.startsWith("en", ignoreCase = true) -> TAG_EN
            else -> null
        }
    }
}

object AppPrefs {
    private const val FILE = "cvgai_settings"
    private const val KEY_LANG = "language_tag"
    private const val KEY_DARK = "dark_theme"
    private const val KEY_FONT = "font_scale"
    private const val KEY_ONBOARDED = "onboarded"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun languageTag(context: Context): String? =
        LocalePolicy.normalize(prefs(context).getString(KEY_LANG, null))

    fun setLanguageTag(context: Context, tag: String?) {
        prefs(context).edit().putString(KEY_LANG, LocalePolicy.normalize(tag)).apply()
    }

    /** null=跟随系统 */
    fun darkTheme(context: Context): Boolean? {
        val p = prefs(context)
        if (!p.contains(KEY_DARK)) return null
        return p.getBoolean(KEY_DARK, false)
    }

    fun setDarkTheme(context: Context, dark: Boolean?) {
        val editor = prefs(context).edit()
        if (dark == null) editor.remove(KEY_DARK) else editor.putBoolean(KEY_DARK, dark)
        editor.apply()
    }

    /** null=跟随系统 */
    fun fontScale(context: Context): Float? {
        val p = prefs(context)
        if (!p.contains(KEY_FONT)) return null
        return p.getFloat(KEY_FONT, 1.0f)
    }

    fun setFontScale(context: Context, scale: Float?) {
        val editor = prefs(context).edit()
        if (scale == null) editor.remove(KEY_FONT) else editor.putFloat(KEY_FONT, scale)
        editor.apply()
    }

    fun onboarded(context: Context): Boolean = prefs(context).getBoolean(KEY_ONBOARDED, false)

    fun setOnboarded(context: Context, done: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONBOARDED, done).apply()
    }
}

fun Context.withAppLocale(tag: String?): Context {
    val normalized = LocalePolicy.normalize(tag) ?: return this
    val locale = Locale.forLanguageTag(normalized)
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(locale)
    configuration.setLayoutDirection(locale)
    return createConfigurationContext(configuration)
}
