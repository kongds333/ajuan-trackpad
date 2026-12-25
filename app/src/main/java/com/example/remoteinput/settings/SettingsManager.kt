package com.example.remoteinput.settings

import android.content.Context
import android.content.SharedPreferences

class SettingsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("ghostboard_settings", Context.MODE_PRIVATE)

    var themeName: String
        get() = prefs.getString(KEY_THEME, "Midnight") ?: "Midnight"
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    // Default true: Trackpad on LEFT, Mac Keyboard on RIGHT
    var trackpadOnLeft: Boolean
        get() = prefs.getBoolean(KEY_TRACKPAD_LEFT, true)
        set(value) = prefs.edit().putBoolean(KEY_TRACKPAD_LEFT, value).apply()

    // Default true: Automatically enter Landscape mode on startup
    var defaultLandscape: Boolean
        get() = prefs.getBoolean(KEY_DEFAULT_LANDSCAPE, true)
        set(value) = prefs.edit().putBoolean(KEY_DEFAULT_LANDSCAPE, value).apply()

    // UU Remote mode: true = ⌘ sends Right Ctrl (0x10) so HarmonyOS won't intercept it
    var uuRemoteCmdMode: Boolean
        get() = prefs.getBoolean(KEY_UU_REMOTE_CMD, true)
        set(value) = prefs.edit().putBoolean(KEY_UU_REMOTE_CMD, value).apply()

    var pointerSensitivity: Float
        get() = prefs.getFloat(KEY_SENSITIVITY, 1.4f)
        set(value) = prefs.edit().putFloat(KEY_SENSITIVITY, value).apply()

    var scrollSpeed: Float
        get() = prefs.getFloat(KEY_SCROLL_SPEED, 1.2f)
        set(value) = prefs.edit().putFloat(KEY_SCROLL_SPEED, value).apply()

    var naturalScroll: Boolean
        get() = prefs.getBoolean(KEY_NATURAL_SCROLL, false)
        set(value) = prefs.edit().putBoolean(KEY_NATURAL_SCROLL, value).apply()

    // Dedicated scroll wheel strip on the left side of the trackpad
    var showScrollWheel: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SCROLL_WHEEL, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_SCROLL_WHEEL, value).apply()

    // Optional fallback: send Up/Down arrow keys if remote desktop client ignores BT HID wheel
    var scrollArrowFallback: Boolean
        get() = prefs.getBoolean(KEY_SCROLL_ARROW_FALLBACK, false)
        set(value) = prefs.edit().putBoolean(KEY_SCROLL_ARROW_FALLBACK, value).apply()

    // Double-tap & hold single finger to lock left-click drag
    var doubleTapDrag: Boolean
        get() = prefs.getBoolean(KEY_DOUBLE_TAP_DRAG, true)
        set(value) = prefs.edit().putBoolean(KEY_DOUBLE_TAP_DRAG, value).apply()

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
        private const val KEY_DEFAULT_LANDSCAPE = "default_landscape"
        private const val KEY_UU_REMOTE_CMD = "uu_remote_cmd_mode"
        private const val KEY_SENSITIVITY = "pointer_sensitivity"
        private const val KEY_SCROLL_SPEED = "scroll_speed"
        private const val KEY_NATURAL_SCROLL = "natural_scroll"
        private const val KEY_SHOW_SCROLL_WHEEL = "show_scroll_wheel"
        private const val KEY_SCROLL_ARROW_FALLBACK = "scroll_arrow_fallback"
        private const val KEY_DOUBLE_TAP_DRAG = "double_tap_drag"
        private const val KEY_HAPTIC = "haptic_enabled"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_BUILTIN_KB = "use_builtin_keyboard"
    }
}
