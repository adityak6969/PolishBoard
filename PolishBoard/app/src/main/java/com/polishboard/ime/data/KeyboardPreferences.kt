package com.polishboard.ime.data

import android.content.Context
import android.content.SharedPreferences

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class PolishStyle(val label: String) {
    BASIC("Basic"),
    NATURAL("Natural"),
    PROFESSIONAL("Professional")
}

class KeyboardPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("polishboard_prefs", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = ThemeMode.entries.getOrElse(prefs.getInt("theme_mode", 0)) { ThemeMode.SYSTEM }
        set(value) = prefs.edit().putInt("theme_mode", value.ordinal).apply()

    var keyHeightDp: Int
        get() = prefs.getInt("key_height_dp", 48)
        set(value) = prefs.edit().putInt("key_height_dp", value.coerceIn(40, 60)).apply()

    var vibrateOnKey: Boolean
        get() = prefs.getBoolean("vibrate_on_key", true)
        set(value) = prefs.edit().putBoolean("vibrate_on_key", value).apply()

    var autocorrectEnabled: Boolean
        get() = prefs.getBoolean("autocorrect_enabled", true)
        set(value) = prefs.edit().putBoolean("autocorrect_enabled", value).apply()

    var autoCapsEnabled: Boolean
        get() = prefs.getBoolean("auto_caps_enabled", true)
        set(value) = prefs.edit().putBoolean("auto_caps_enabled", value).apply()

    var clipboardHistoryEnabled: Boolean
        get() = prefs.getBoolean("clipboard_enabled", true)
        set(value) = prefs.edit().putBoolean("clipboard_enabled", value).apply()

    var defaultPolishStyle: PolishStyle
        get() = PolishStyle.entries.getOrElse(prefs.getInt("default_polish_style", 1)) { PolishStyle.NATURAL }
        set(value) = prefs.edit().putInt("default_polish_style", value.ordinal).apply()

    var activeModelId: String
        get() = prefs.getString("active_model_id", "qwen2.5-1.5b-q4") ?: "qwen2.5-1.5b-q4"
        set(value) = prefs.edit().putString("active_model_id", value).apply()

    var recentEmojis: List<String>
        get() {
            val raw = prefs.getString("recent_emojis", "") ?: ""
            return if (raw.isBlank()) emptyList() else raw.split("|").filter { it.isNotBlank() }
        }
        set(value) = prefs.edit().putString("recent_emojis", value.take(24).joinToString("|")).apply()

    fun addRecentEmoji(emoji: String) {
        val updated = listOf(emoji) + recentEmojis.filter { it != emoji }
        recentEmojis = updated.take(24)
    }
}
