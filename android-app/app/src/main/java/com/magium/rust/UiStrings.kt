package com.magium.rust

import android.content.Context
import kotlinx.serialization.json.Json

/**
 * Instant offline localized UI strings for all 20 languages (Settings, Quick Reader, Menu & Updater).
 * Loaded once from assets/ui_strings.json and cached in memory (0ms lookup when switching languages).
 */
object UiStrings {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    @Volatile
    private var table: Map<String, Map<String, String>>? = null

    fun ensureLoaded(context: Context) {
        if (table != null) return
        synchronized(this) {
            if (table != null) return
            table = runCatching {
                val raw = context.applicationContext.assets.open("ui_strings.json")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                json.decodeFromString<Map<String, Map<String, String>>>(raw)
            }.getOrDefault(emptyMap())
        }
    }

    fun t(locale: String, key: String, fallback: String): String {
        val t = table ?: return fallback
        return t[locale]?.get(key)?.takeIf { it.isNotBlank() }
            ?: t["en"]?.get(key)?.takeIf { it.isNotBlank() }
            ?: fallback
    }
}
