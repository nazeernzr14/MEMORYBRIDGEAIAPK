package com.example.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.compositionLocalOf
import java.util.Locale

/**
 * Provides the real Activity Context even when LocalContext is wrapped with a localized
 * ConfigurationContext for instant runtime language switching (English / Kannada / Hindi).
 * Required for CredentialManager, ActivityResultLaunchers, and startActivity calls.
 */
val LocalActivityContext = compositionLocalOf<Context> {
    error("LocalActivityContext not provided")
}

/**
 * Safely starts an Activity intent from either an Activity Context or a wrapped/localized
 * ConfigurationContext, adding FLAG_ACTIVITY_NEW_TASK when needed and catching ActivityNotFoundException.
 */
fun Context.launchActivitySafely(intent: Intent): Boolean {
    return runCatching {
        val safeIntent = Intent(intent)
        if (this !is Activity) {
            safeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(safeIntent)
        true
    }.getOrDefault(false)
}

object LocaleHelper {
    private const val PREFS_NAME = "memorybridge_locale_prefs"
    private const val KEY_LANGUAGE = "preferred_language"
    val SUPPORTED_CODES = setOf("en", "kn", "hi")

    fun normalizeCode(raw: String?): String {
        val code = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return if (code in SUPPORTED_CODES) code else "en"
    }

    fun persistLanguage(context: Context, languageCode: String) {
        val safe = normalizeCode(languageCode)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, safe)
            .apply()
        Locale.setDefault(Locale.forLanguageTag(safe))
    }

    fun loadPersistedLanguage(context: Context): String {
        val stored = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, "en")
        return normalizeCode(stored)
    }

    fun createLocalizedContext(baseContext: Context, languageCode: String): Context {
        val safe = normalizeCode(languageCode)
        val locale = Locale.forLanguageTag(safe)
        Locale.setDefault(locale)
        val config = Configuration(baseContext.resources.configuration)
        config.setLocale(locale)
        return baseContext.createConfigurationContext(config)
    }
}
