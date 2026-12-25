package com.example.remoteinput.settings

import android.content.Context
import android.content.SharedPreferences

class SettingsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("ghostboard_settings", Context.MODE_PRIVATE)

    var themeName: String
        get() = prefs.getString(KEY_THEME, "Midnight") ?: "Midnight"
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    // Reversed from original GhostBoard: default true (Trackpad on LEFT, Mac Keyboard on RIGHT)
    var trackpadOnLeft: Boolean
        get() = prefs.getBoolean(KEY_TRACKPAD_LEFT, true)
        set(value) = prefs.edit().putBoolean(KEY_TRACKPAD_LEFT, value).apply()

    // UU Remote mode: true = ⌘ sends Right Ctrl (0x10) so HarmonyOS won't intercept it
    var uuRemoteCmdMode: Boolean
        get() = prefs.getBoolean(KEY_UU_REMOTE_CMD, true)
        set(value) = prefs.edit().putBoolean(KEY_UU_REMOTE_CMD, value).apply()

    var pointerSensitivity: Float
        get() = prefs.getFloat(KEY_SENSITIVITY, 1.4f)
        set(value) = prefs.edit().putFloat(KEY_SENSITIVITY, value).apply()

    var naturalScroll: Boolean
        get() = prefs.getBoolean(KEY_NATURAL_SCROLL, false)
        set(value) = prefs.edit().putBoolean(KEY_NATURAL_SCROLL, value).apply()

    var hapticEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC, value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()

    var useBuiltInKeyboard: Boolean
        get() = prefs.getBoolean(KEY_BUILTIN_KB, false)
        set(value) = prefs.edit().putBoolean(KEY_BUILTIN_KB, value).apply()

    val currentTheme: AppTheme
        get() = AppTheme.fromName(themeName)

    companion object {
        private const val KEY_THEME = "theme"
        private const val KEY_TRACKPAD_LEFT = "trackpad_on_left_v2"
        private const val KEY_UU_REMOTE_CMD = "uu_remote_cmd_mode"
        private const val KEY_SENSITIVITY = "pointer_sensitivity"
        private const val KEY_NATURAL_SCROLL = "natural_scroll"
        private const val KEY_HAPTIC = "haptic_enabled"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_BUILTIN_KB = "use_builtin_keyboard"
    }
}
