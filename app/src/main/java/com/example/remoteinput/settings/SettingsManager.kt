package com.example.remoteinput.settings

import android.content.Context
import android.content.SharedPreferences

class SettingsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("ghostboard_settings", Context.MODE_PRIVATE)

    var themeName: String
        get() = prefs.getString(KEY_THEME, "StreamStone") ?: "StreamStone"
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    // Upward #66A9C9 ambient gradient intensity (default 0.78f for bold #0A0A0A × #66A9C9 contrast)
    var underGlowIntensity: Float
        get() = prefs.getFloat(KEY_UNDERGLOW_INTENSITY, 0.78f)
        set(value) = prefs.edit().putFloat(KEY_UNDERGLOW_INTENSITY, value).apply()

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

    // Mac Natural Scrolling: true = swipe two fingers UP pushes page UP (scrolls down)
    var naturalScroll: Boolean
        get() = prefs.getBoolean(KEY_NATURAL_SCROLL, true)
        set(value) = prefs.edit().putBoolean(KEY_NATURAL_SCROLL, value).apply()

    // Two-finger left/right swipe mode: true = switch apps (Alt+Tab), false = desktop/page Left/Right arrows (←/→)
    var twoFingerSwitchApps: Boolean
        get() = prefs.getBoolean(KEY_TWO_FINGER_SWITCH_APPS, true)
        set(value) = prefs.edit().putBoolean(KEY_TWO_FINGER_SWITCH_APPS, value).apply()

    // Multi-finger tablet gestures: 3-finger Back & 4-finger Home
    var multiFingerNavEnabled: Boolean
        get() = prefs.getBoolean(KEY_MULTI_FINGER_NAV, true)
        set(value) = prefs.edit().putBoolean(KEY_MULTI_FINGER_NAV, value).apply()

    var pointerSensitivity: Float
        get() = prefs.getFloat(KEY_SENSITIVITY, 1.4f)
        set(value) = prefs.edit().putFloat(KEY_SENSITIVITY, value).apply()

    // Repeat interval in ms when holding bottom [▲] / [▼] buttons (default 65ms)
    var arrowRepeatIntervalMs: Long
        get() = prefs.getLong(KEY_ARROW_REPEAT_MS, 65L)
        set(value) = prefs.edit().putLong(KEY_ARROW_REPEAT_MS, value).apply()

    var hapticEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC, value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()

    var keyboardLayoutMode: String
        get() = prefs.getString(KEY_KB_LAYOUT_MODE, "MAC_FULL") ?: "MAC_FULL"
        set(value) = prefs.edit().putString(KEY_KB_LAYOUT_MODE, value).apply()

    var useBuiltInKeyboard: Boolean
        get() = prefs.getBoolean(KEY_BUILTIN_KB, false)
        set(value) = prefs.edit().putBoolean(KEY_BUILTIN_KB, value).apply()

    val currentTheme: AppTheme
        get() = AppTheme.fromName(themeName)

    companion object {
        private const val KEY_THEME = "theme_v10"
        private const val KEY_UNDERGLOW_INTENSITY = "underglow_intensity_v10"
        private const val KEY_TRACKPAD_LEFT = "trackpad_on_left_v2"
        private const val KEY_DEFAULT_LANDSCAPE = "default_landscape"
        private const val KEY_UU_REMOTE_CMD = "uu_remote_cmd_mode"
        private const val KEY_NATURAL_SCROLL = "mac_natural_scroll_v6"
        private const val KEY_TWO_FINGER_SWITCH_APPS = "two_finger_switch_apps_v10"
        private const val KEY_MULTI_FINGER_NAV = "multi_finger_nav_v10"
        private const val KEY_SENSITIVITY = "pointer_sensitivity"
        private const val KEY_ARROW_REPEAT_MS = "arrow_repeat_ms"
        private const val KEY_HAPTIC = "haptic_enabled"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_KB_LAYOUT_MODE = "kb_layout_mode_v8"
        private const val KEY_BUILTIN_KB = "use_builtin_keyboard"
    }
}
