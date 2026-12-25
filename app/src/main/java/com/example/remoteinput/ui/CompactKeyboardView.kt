package com.example.remoteinput.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.example.remoteinput.R
import com.example.remoteinput.settings.AppTheme

class CompactKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class LayoutMode {
        MAC_FULL,
        PHONE_26,
        NUMPAD;

        companion object {
            fun fromName(name: String): LayoutMode {
                return entries.firstOrNull { it.name == name } ?: MAC_FULL
            }
        }
    }

    private enum class PhoneSubPage {
        LETTERS,
        SYMBOLS_1,
        SYMBOLS_2
    }

    // USB HID key codes (all within 0x00..0x65 of HID_REPORT_DESCRIPTOR)
    object HidKeyCodes {
        const val KEY_A = 0x04
        const val KEY_B = 0x05
        const val KEY_C = 0x06
        const val KEY_D = 0x07
        const val KEY_E = 0x08
        const val KEY_F = 0x09
        const val KEY_G = 0x0A
        const val KEY_H = 0x0B
        const val KEY_I = 0x0C
        const val KEY_J = 0x0D
        const val KEY_K = 0x0E
        const val KEY_L = 0x0F
        const val KEY_M = 0x10
        const val KEY_N = 0x11
        const val KEY_O = 0x12
        const val KEY_P = 0x13
        const val KEY_Q = 0x14
        const val KEY_R = 0x15
        const val KEY_S = 0x16
        const val KEY_T = 0x17
        const val KEY_U = 0x18
        const val KEY_V = 0x19
        const val KEY_W = 0x1A
        const val KEY_X = 0x1B
        const val KEY_Y = 0x1C
        const val KEY_Z = 0x1D
        const val KEY_1 = 0x1E
        const val KEY_2 = 0x1F
        const val KEY_3 = 0x20
        const val KEY_4 = 0x21
        const val KEY_5 = 0x22
        const val KEY_6 = 0x23
        const val KEY_7 = 0x24
        const val KEY_8 = 0x25
        const val KEY_9 = 0x26
        const val KEY_0 = 0x27
        const val KEY_ENTER = 0x28      // Mac return
        const val KEY_ESCAPE = 0x29     // Mac esc
        const val KEY_BACKSPACE = 0x2A  // Mac delete (⌫)
        const val KEY_TAB = 0x2B        // Mac tab (⇥)
        const val KEY_SPACE = 0x2C
        const val KEY_MINUS = 0x2D
        const val KEY_EQUAL = 0x2E
        const val KEY_LEFT_BRACKET = 0x2F
        const val KEY_RIGHT_BRACKET = 0x30
        const val KEY_BACKSLASH = 0x31
        const val KEY_SEMICOLON = 0x33
        const val KEY_APOSTROPHE = 0x34
        const val KEY_GRAVE = 0x35
        const val KEY_COMMA = 0x36
        const val KEY_PERIOD = 0x37
        const val KEY_SLASH = 0x38
        const val KEY_CAPS_LOCK = 0x39
        const val KEY_F1 = 0x3A
        const val KEY_F2 = 0x3B
        const val KEY_F3 = 0x3C
        const val KEY_F4 = 0x3D
        const val KEY_F5 = 0x3E
        const val KEY_F6 = 0x3F
        const val KEY_F7 = 0x40
        const val KEY_F8 = 0x41
        const val KEY_F9 = 0x42
        const val KEY_F10 = 0x43
        const val KEY_F11 = 0x44
        const val KEY_F12 = 0x45
        const val KEY_HOME = 0x4A
        const val KEY_PAGE_UP = 0x4B
        const val KEY_DELETE = 0x4C     // Mac forward delete (⌦)
        const val KEY_END = 0x4D
        const val KEY_PAGE_DOWN = 0x4E
        const val KEY_RIGHT = 0x4F
        const val KEY_LEFT = 0x50
        const val KEY_DOWN = 0x51
        const val KEY_UP = 0x52

        // HID Modifiers (bit flags)
        const val MOD_LCTRL = 0x01      // Mac ⌃ control
        const val MOD_LSHIFT = 0x02     // Mac left ⇧ shift
        const val MOD_LALT = 0x04       // Mac left ⌥ option
        const val MOD_LGUI = 0x08       // Mac left ⌘ command (Direct Mac mode)
        const val MOD_RCTRL = 0x10      // Right Ctrl (UU Remote ⌘ substitute mode)
        const val MOD_RSHIFT = 0x20     // Mac right ⇧ shift
        const val MOD_RALT = 0x40       // Mac right ⌥ option
        const val MOD_RGUI = 0x80       // Mac right ⌘ command (Direct Mac mode)
    }

    enum class KeyRole {
        NORMAL,
        LETTER,
        DUAL_SYMBOL,
        FN,
        CAPS,
        LSHIFT,
        RSHIFT,
        PHONE_SHIFT,
        LCTRL,
        LOPT,
        ROPT,
        LCMD,
        RCMD,
        PHONE_TO_SYM1,
        PHONE_TO_SYM2,
        PHONE_TO_ABC,
        SPACER
    }

    data class Key(
        val label: String,
        val subLabel: String = "",
        val shiftLabel: String = label,
        val fnLabel: String = "",
        val keyCode: Int = 0,
        val fnKeyCode: Int = 0,
        val fixedModifier: Int = 0,
        val widthMultiplier: Float = 1f,
        val role: KeyRole = KeyRole.NORMAL,
        val repeatable: Boolean = false,
        val isAccentHighlight: Boolean = false,
        val isFunctionalTint: Boolean = false
    ) {
        val isPageSwitch: Boolean
            get() = role == KeyRole.PHONE_TO_SYM1 ||
                    role == KeyRole.PHONE_TO_SYM2 ||
                    role == KeyRole.PHONE_TO_ABC

        val isModifierOrToggle: Boolean
            get() = role == KeyRole.FN ||
                    role == KeyRole.CAPS ||
                    role == KeyRole.LSHIFT ||
                    role == KeyRole.RSHIFT ||
                    role == KeyRole.PHONE_SHIFT ||
                    role == KeyRole.LCTRL ||
                    role == KeyRole.LOPT ||
                    role == KeyRole.ROPT ||
                    role == KeyRole.LCMD ||
                    role == KeyRole.RCMD
    }

    private data class KeyRow(
        val heightWeight: Float,
        val keys: List<Key>
    )

    interface KeyboardListener {
        fun onKeyPress(modifier: Int, keyCode: Int)
        fun onKeyDown(modifier: Int, keyCode: Int)
        fun onKeyUp()
    }

    var listener: KeyboardListener? = null
    var onLayoutModeChanged: ((LayoutMode) -> Unit)? = null

    var uuRemoteCmdMode: Boolean = true
    var hapticEnabled: Boolean = true

    private var phoneSubPage: PhoneSubPage = PhoneSubPage.LETTERS
    private var lastPhoneShiftTapTime: Long = 0L

    var layoutMode: LayoutMode = LayoutMode.MAC_FULL
        set(value) {
            if (field != value) {
                field = value
                phoneSubPage = PhoneSubPage.LETTERS
                stopRepeat()
                activePointers.clear()
                clearTransientModifiers()
                layoutKeys()
                invalidate()
                onLayoutModeChanged?.invoke(value)
            }
        }

    // Active modifier states
    private var fnActive = false
    private var capsActive = false
    private var lShiftActive = false
    private var rShiftActive = false
    private var ctrlActive = false
    private var lOptActive = false
    private var rOptActive = false
    private var lCmdActive = false
    private var rCmdActive = false

    private val isShiftOn: Boolean
        get() = lShiftActive || rShiftActive

    // Multi-touch pointer tracking & key repeat
    private val activePointers = HashMap<Int, Key>()
    private var modifierUsedWhileHeld = false
    private val repeatHandler = Handler(Looper.getMainLooper())
    private var repeatKey: Key? = null
    private val repeatRunnable = object : Runnable {
        override fun run() {
            val k = repeatKey ?: return
            fireNormalKey(k, autoReleaseModifiers = false)
            repeatHandler.postDelayed(this, 65L)
        }
    }

    // ==================== 1. MAC 6-ROW FULL KEYBOARD ====================
    private val fullKeyRows: List<KeyRow> = listOf(
        // Row 0: Slim Mac Function Row (esc, F1..F12, ⌦)
        KeyRow(
            heightWeight = 0.74f,
            keys = listOf(
                Key("esc", keyCode = HidKeyCodes.KEY_ESCAPE, widthMultiplier = 1.25f),
                Key("F1", keyCode = HidKeyCodes.KEY_F1),
                Key("F2", keyCode = HidKeyCodes.KEY_F2),
                Key("F3", keyCode = HidKeyCodes.KEY_F3),
                Key("F4", keyCode = HidKeyCodes.KEY_F4),
                Key("F5", keyCode = HidKeyCodes.KEY_F5),
                Key("F6", keyCode = HidKeyCodes.KEY_F6),
                Key("F7", keyCode = HidKeyCodes.KEY_F7),
                Key("F8", keyCode = HidKeyCodes.KEY_F8),
                Key("F9", keyCode = HidKeyCodes.KEY_F9),
                Key("F10", keyCode = HidKeyCodes.KEY_F10),
                Key("F11", keyCode = HidKeyCodes.KEY_F11),
                Key("F12", keyCode = HidKeyCodes.KEY_F12),
                Key("⌦", subLabel = "del", keyCode = HidKeyCodes.KEY_DELETE, widthMultiplier = 1.25f, repeatable = true)
            )
        ),
        // Row 1: Mac Number Row (` ~ 1..0 - = delete ⌫)
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("`", shiftLabel = "~", keyCode = HidKeyCodes.KEY_GRAVE, role = KeyRole.DUAL_SYMBOL),
                Key("1", shiftLabel = "!", keyCode = HidKeyCodes.KEY_1, role = KeyRole.DUAL_SYMBOL),
                Key("2", shiftLabel = "@", keyCode = HidKeyCodes.KEY_2, role = KeyRole.DUAL_SYMBOL),
                Key("3", shiftLabel = "#", keyCode = HidKeyCodes.KEY_3, role = KeyRole.DUAL_SYMBOL),
                Key("4", shiftLabel = "$", keyCode = HidKeyCodes.KEY_4, role = KeyRole.DUAL_SYMBOL),
                Key("5", shiftLabel = "%", keyCode = HidKeyCodes.KEY_5, role = KeyRole.DUAL_SYMBOL),
                Key("6", shiftLabel = "^", keyCode = HidKeyCodes.KEY_6, role = KeyRole.DUAL_SYMBOL),
                Key("7", shiftLabel = "&", keyCode = HidKeyCodes.KEY_7, role = KeyRole.DUAL_SYMBOL),
                Key("8", shiftLabel = "*", keyCode = HidKeyCodes.KEY_8, role = KeyRole.DUAL_SYMBOL),
                Key("9", shiftLabel = "(", keyCode = HidKeyCodes.KEY_9, role = KeyRole.DUAL_SYMBOL),
                Key("0", shiftLabel = ")", keyCode = HidKeyCodes.KEY_0, role = KeyRole.DUAL_SYMBOL),
                Key("-", shiftLabel = "_", keyCode = HidKeyCodes.KEY_MINUS, role = KeyRole.DUAL_SYMBOL),
                Key("=", shiftLabel = "+", keyCode = HidKeyCodes.KEY_EQUAL, role = KeyRole.DUAL_SYMBOL),
                Key("⌫", subLabel = "delete", fnLabel = "⌦", keyCode = HidKeyCodes.KEY_BACKSPACE, fnKeyCode = HidKeyCodes.KEY_DELETE, widthMultiplier = 1.55f, repeatable = true)
            )
        ),
        // Row 2: Mac Tab + QWERTY + brackets + backslash
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("⇥", subLabel = "tab", keyCode = HidKeyCodes.KEY_TAB, widthMultiplier = 1.5f),
                Key("q", shiftLabel = "Q", keyCode = HidKeyCodes.KEY_Q, role = KeyRole.LETTER),
                Key("w", shiftLabel = "W", keyCode = HidKeyCodes.KEY_W, role = KeyRole.LETTER),
                Key("e", shiftLabel = "E", keyCode = HidKeyCodes.KEY_E, role = KeyRole.LETTER),
                Key("r", shiftLabel = "R", keyCode = HidKeyCodes.KEY_R, role = KeyRole.LETTER),
                Key("t", shiftLabel = "T", keyCode = HidKeyCodes.KEY_T, role = KeyRole.LETTER),
                Key("y", shiftLabel = "Y", keyCode = HidKeyCodes.KEY_Y, role = KeyRole.LETTER),
                Key("u", shiftLabel = "U", keyCode = HidKeyCodes.KEY_U, role = KeyRole.LETTER),
                Key("i", shiftLabel = "I", keyCode = HidKeyCodes.KEY_I, role = KeyRole.LETTER),
                Key("o", shiftLabel = "O", keyCode = HidKeyCodes.KEY_O, role = KeyRole.LETTER),
                Key("p", shiftLabel = "P", keyCode = HidKeyCodes.KEY_P, role = KeyRole.LETTER),
                Key("[", shiftLabel = "{", keyCode = HidKeyCodes.KEY_LEFT_BRACKET, role = KeyRole.DUAL_SYMBOL),
                Key("]", shiftLabel = "}", keyCode = HidKeyCodes.KEY_RIGHT_BRACKET, role = KeyRole.DUAL_SYMBOL),
                Key("\\", shiftLabel = "|", keyCode = HidKeyCodes.KEY_BACKSLASH, widthMultiplier = 1.05f, role = KeyRole.DUAL_SYMBOL)
            )
        ),
        // Row 3: Mac Caps Lock + ASDF + ; ' + Return
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("⇪", subLabel = "caps", widthMultiplier = 1.7f, role = KeyRole.CAPS),
                Key("a", shiftLabel = "A", keyCode = HidKeyCodes.KEY_A, role = KeyRole.LETTER),
                Key("s", shiftLabel = "S", keyCode = HidKeyCodes.KEY_S, role = KeyRole.LETTER),
                Key("d", shiftLabel = "D", keyCode = HidKeyCodes.KEY_D, role = KeyRole.LETTER),
                Key("f", shiftLabel = "F", keyCode = HidKeyCodes.KEY_F, role = KeyRole.LETTER),
                Key("g", shiftLabel = "G", keyCode = HidKeyCodes.KEY_G, role = KeyRole.LETTER),
                Key("h", shiftLabel = "H", keyCode = HidKeyCodes.KEY_H, role = KeyRole.LETTER),
                Key("j", shiftLabel = "J", keyCode = HidKeyCodes.KEY_J, role = KeyRole.LETTER),
                Key("k", shiftLabel = "K", keyCode = HidKeyCodes.KEY_K, role = KeyRole.LETTER),
                Key("l", shiftLabel = "L", keyCode = HidKeyCodes.KEY_L, role = KeyRole.LETTER),
                Key(";", shiftLabel = ":", keyCode = HidKeyCodes.KEY_SEMICOLON, role = KeyRole.DUAL_SYMBOL),
                Key("'", shiftLabel = "\"", keyCode = HidKeyCodes.KEY_APOSTROPHE, role = KeyRole.DUAL_SYMBOL),
                Key("⏎", subLabel = "return", keyCode = HidKeyCodes.KEY_ENTER, widthMultiplier = 1.85f)
            )
        ),
        // Row 4: Mac Left Shift + ZXCV + , . / + Right Shift
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("⇧", subLabel = "shift", widthMultiplier = 2.2f, role = KeyRole.LSHIFT),
                Key("z", shiftLabel = "Z", keyCode = HidKeyCodes.KEY_Z, role = KeyRole.LETTER),
                Key("x", shiftLabel = "X", keyCode = HidKeyCodes.KEY_X, role = KeyRole.LETTER),
                Key("c", shiftLabel = "C", keyCode = HidKeyCodes.KEY_C, role = KeyRole.LETTER),
                Key("v", shiftLabel = "V", keyCode = HidKeyCodes.KEY_V, role = KeyRole.LETTER),
                Key("b", shiftLabel = "B", keyCode = HidKeyCodes.KEY_B, role = KeyRole.LETTER),
                Key("n", shiftLabel = "N", keyCode = HidKeyCodes.KEY_N, role = KeyRole.LETTER),
                Key("m", shiftLabel = "M", keyCode = HidKeyCodes.KEY_M, role = KeyRole.LETTER),
                Key(",", shiftLabel = "<", keyCode = HidKeyCodes.KEY_COMMA, role = KeyRole.DUAL_SYMBOL),
                Key(".", shiftLabel = ">", keyCode = HidKeyCodes.KEY_PERIOD, role = KeyRole.DUAL_SYMBOL),
                Key("/", shiftLabel = "?", keyCode = HidKeyCodes.KEY_SLASH, role = KeyRole.DUAL_SYMBOL),
                Key("⇧", subLabel = "shift", widthMultiplier = 2.35f, role = KeyRole.RSHIFT)
            )
        ),
        // Row 5: Authentic Mac Bottom Modifier Bar (fn, ⌃, ⌥, ⌘, space, ⌘, ⌥, ←, ↓, ↑, →)
        KeyRow(
            heightWeight = 1.06f,
            keys = listOf(
                Key("fn", widthMultiplier = 1.0f, role = KeyRole.FN),
                Key("⌃", subLabel = "control", widthMultiplier = 1.15f, role = KeyRole.LCTRL),
                Key("⌥", subLabel = "option", widthMultiplier = 1.15f, role = KeyRole.LOPT),
                Key("⌘", subLabel = "command", widthMultiplier = 1.4f, role = KeyRole.LCMD),
                Key("space", keyCode = HidKeyCodes.KEY_SPACE, widthMultiplier = 3.35f, repeatable = true),
                Key("⌘", subLabel = "command", widthMultiplier = 1.4f, role = KeyRole.RCMD),
                Key("⌥", subLabel = "option", widthMultiplier = 1.1f, role = KeyRole.ROPT),
                Key("◀", fnLabel = "Home", keyCode = HidKeyCodes.KEY_LEFT, fnKeyCode = HidKeyCodes.KEY_HOME, widthMultiplier = 1.0f, repeatable = true),
                Key("▼", fnLabel = "PgDn", keyCode = HidKeyCodes.KEY_DOWN, fnKeyCode = HidKeyCodes.KEY_PAGE_DOWN, widthMultiplier = 1.0f, repeatable = true),
                Key("▲", fnLabel = "PgUp", keyCode = HidKeyCodes.KEY_UP, fnKeyCode = HidKeyCodes.KEY_PAGE_UP, widthMultiplier = 1.0f, repeatable = true),
                Key("▶", fnLabel = "End", keyCode = HidKeyCodes.KEY_RIGHT, fnKeyCode = HidKeyCodes.KEY_END, widthMultiplier = 1.0f, repeatable = true)
            )
        )
    )

    // ==================== 2. PHONE 4-ROW 26-KEY KEYBOARD (iOS / Android IME layout) ====================
    // Notice: only 4 tall rows, large keys, centered A..L row, and Backspace (⌫) right next to M!
    private val phoneLetterRows: List<KeyRow> = listOf(
        // Row 0: Q W E R T Y U I O P (10 keys)
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("q", shiftLabel = "Q", keyCode = HidKeyCodes.KEY_Q, role = KeyRole.LETTER),
                Key("w", shiftLabel = "W", keyCode = HidKeyCodes.KEY_W, role = KeyRole.LETTER),
                Key("e", shiftLabel = "E", keyCode = HidKeyCodes.KEY_E, role = KeyRole.LETTER),
                Key("r", shiftLabel = "R", keyCode = HidKeyCodes.KEY_R, role = KeyRole.LETTER),
                Key("t", shiftLabel = "T", keyCode = HidKeyCodes.KEY_T, role = KeyRole.LETTER),
                Key("y", shiftLabel = "Y", keyCode = HidKeyCodes.KEY_Y, role = KeyRole.LETTER),
                Key("u", shiftLabel = "U", keyCode = HidKeyCodes.KEY_U, role = KeyRole.LETTER),
                Key("i", shiftLabel = "I", keyCode = HidKeyCodes.KEY_I, role = KeyRole.LETTER),
                Key("o", shiftLabel = "O", keyCode = HidKeyCodes.KEY_O, role = KeyRole.LETTER),
                Key("p", shiftLabel = "P", keyCode = HidKeyCodes.KEY_P, role = KeyRole.LETTER)
            )
        ),
        // Row 1: [0.5u] A S D F G H J K L [0.5u] (9 centered keys, zero dead-zone edge mapping)
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("", keyCode = HidKeyCodes.KEY_A, widthMultiplier = 0.5f, role = KeyRole.SPACER),
                Key("a", shiftLabel = "A", keyCode = HidKeyCodes.KEY_A, role = KeyRole.LETTER),
                Key("s", shiftLabel = "S", keyCode = HidKeyCodes.KEY_S, role = KeyRole.LETTER),
                Key("d", shiftLabel = "D", keyCode = HidKeyCodes.KEY_D, role = KeyRole.LETTER),
                Key("f", shiftLabel = "F", keyCode = HidKeyCodes.KEY_F, role = KeyRole.LETTER),
                Key("g", shiftLabel = "G", keyCode = HidKeyCodes.KEY_G, role = KeyRole.LETTER),
                Key("h", shiftLabel = "H", keyCode = HidKeyCodes.KEY_H, role = KeyRole.LETTER),
                Key("j", shiftLabel = "J", keyCode = HidKeyCodes.KEY_J, role = KeyRole.LETTER),
                Key("k", shiftLabel = "K", keyCode = HidKeyCodes.KEY_K, role = KeyRole.LETTER),
                Key("l", shiftLabel = "L", keyCode = HidKeyCodes.KEY_L, role = KeyRole.LETTER),
                Key("", keyCode = HidKeyCodes.KEY_L, widthMultiplier = 0.5f, role = KeyRole.SPACER)
            )
        ),
        // Row 2: [ ⇧ ] Z X C V B N M [ ⌫ ] (Phone-style Backspace right next to M!)
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("⇧", widthMultiplier = 1.5f, role = KeyRole.PHONE_SHIFT, isFunctionalTint = true),
                Key("z", shiftLabel = "Z", keyCode = HidKeyCodes.KEY_Z, role = KeyRole.LETTER),
                Key("x", shiftLabel = "X", keyCode = HidKeyCodes.KEY_X, role = KeyRole.LETTER),
                Key("c", shiftLabel = "C", keyCode = HidKeyCodes.KEY_C, role = KeyRole.LETTER),
                Key("v", shiftLabel = "V", keyCode = HidKeyCodes.KEY_V, role = KeyRole.LETTER),
                Key("b", shiftLabel = "B", keyCode = HidKeyCodes.KEY_B, role = KeyRole.LETTER),
                Key("n", shiftLabel = "N", keyCode = HidKeyCodes.KEY_N, role = KeyRole.LETTER),
                Key("m", shiftLabel = "M", keyCode = HidKeyCodes.KEY_M, role = KeyRole.LETTER),
                Key("⌫", keyCode = HidKeyCodes.KEY_BACKSPACE, widthMultiplier = 1.5f, repeatable = true, isFunctionalTint = true)
            )
        ),
        // Row 3: [ 123 ] [ ⌘ ] [ , ] [ 空格 ] [ . ] [ ⏎ 回车 ]
        KeyRow(
            heightWeight = 1.02f,
            keys = listOf(
                Key("123", widthMultiplier = 1.45f, role = KeyRole.PHONE_TO_SYM1, isFunctionalTint = true),
                Key("⌘", widthMultiplier = 1.15f, role = KeyRole.LCMD, isFunctionalTint = true),
                Key(",", keyCode = HidKeyCodes.KEY_COMMA, widthMultiplier = 1.0f, isFunctionalTint = true),
                Key("空格", keyCode = HidKeyCodes.KEY_SPACE, widthMultiplier = 3.85f, repeatable = true),
                Key(".", keyCode = HidKeyCodes.KEY_PERIOD, widthMultiplier = 1.0f, isFunctionalTint = true),
                Key("⏎", subLabel = "回车", keyCode = HidKeyCodes.KEY_ENTER, widthMultiplier = 1.55f, isAccentHighlight = true, isFunctionalTint = true)
            )
        )
    )

    // Phone Symbol Page 1 (1..0 and common punctuation)
    private val phoneSymbol1Rows: List<KeyRow> = listOf(
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("1", keyCode = HidKeyCodes.KEY_1),
                Key("2", keyCode = HidKeyCodes.KEY_2),
                Key("3", keyCode = HidKeyCodes.KEY_3),
                Key("4", keyCode = HidKeyCodes.KEY_4),
                Key("5", keyCode = HidKeyCodes.KEY_5),
                Key("6", keyCode = HidKeyCodes.KEY_6),
                Key("7", keyCode = HidKeyCodes.KEY_7),
                Key("8", keyCode = HidKeyCodes.KEY_8),
                Key("9", keyCode = HidKeyCodes.KEY_9),
                Key("0", keyCode = HidKeyCodes.KEY_0)
            )
        ),
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("-", keyCode = HidKeyCodes.KEY_MINUS),
                Key("/", keyCode = HidKeyCodes.KEY_SLASH),
                Key(":", keyCode = HidKeyCodes.KEY_SEMICOLON, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key(";", keyCode = HidKeyCodes.KEY_SEMICOLON),
                Key("(", keyCode = HidKeyCodes.KEY_9, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key(")", keyCode = HidKeyCodes.KEY_0, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("$", keyCode = HidKeyCodes.KEY_4, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("&", keyCode = HidKeyCodes.KEY_7, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("@", keyCode = HidKeyCodes.KEY_2, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("\"", keyCode = HidKeyCodes.KEY_APOSTROPHE, fixedModifier = HidKeyCodes.MOD_LSHIFT)
            )
        ),
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("#+=", widthMultiplier = 1.5f, role = KeyRole.PHONE_TO_SYM2, isFunctionalTint = true),
                Key(".", keyCode = HidKeyCodes.KEY_PERIOD, widthMultiplier = 1.4f),
                Key(",", keyCode = HidKeyCodes.KEY_COMMA, widthMultiplier = 1.4f),
                Key("?", keyCode = HidKeyCodes.KEY_SLASH, fixedModifier = HidKeyCodes.MOD_LSHIFT, widthMultiplier = 1.4f),
                Key("!", keyCode = HidKeyCodes.KEY_1, fixedModifier = HidKeyCodes.MOD_LSHIFT, widthMultiplier = 1.4f),
                Key("'", keyCode = HidKeyCodes.KEY_APOSTROPHE, widthMultiplier = 1.4f),
                Key("⌫", keyCode = HidKeyCodes.KEY_BACKSPACE, widthMultiplier = 1.5f, repeatable = true, isFunctionalTint = true)
            )
        ),
        KeyRow(
            heightWeight = 1.02f,
            keys = listOf(
                Key("ABC", widthMultiplier = 1.45f, role = KeyRole.PHONE_TO_ABC, isAccentHighlight = true, isFunctionalTint = true),
                Key("⌘", widthMultiplier = 1.15f, role = KeyRole.LCMD, isFunctionalTint = true),
                Key("_", keyCode = HidKeyCodes.KEY_MINUS, fixedModifier = HidKeyCodes.MOD_LSHIFT, widthMultiplier = 1.0f, isFunctionalTint = true),
                Key("空格", keyCode = HidKeyCodes.KEY_SPACE, widthMultiplier = 3.85f, repeatable = true),
                Key("=", keyCode = HidKeyCodes.KEY_EQUAL, widthMultiplier = 1.0f, isFunctionalTint = true),
                Key("⏎", subLabel = "回车", keyCode = HidKeyCodes.KEY_ENTER, widthMultiplier = 1.55f, isAccentHighlight = true, isFunctionalTint = true)
            )
        )
    )

    // Phone Symbol Page 2 (brackets, math, coding symbols, Esc, Tab)
    private val phoneSymbol2Rows: List<KeyRow> = listOf(
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("[", keyCode = HidKeyCodes.KEY_LEFT_BRACKET),
                Key("]", keyCode = HidKeyCodes.KEY_RIGHT_BRACKET),
                Key("{", keyCode = HidKeyCodes.KEY_LEFT_BRACKET, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("}", keyCode = HidKeyCodes.KEY_RIGHT_BRACKET, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("#", keyCode = HidKeyCodes.KEY_3, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("%", keyCode = HidKeyCodes.KEY_5, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("^", keyCode = HidKeyCodes.KEY_6, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("*", keyCode = HidKeyCodes.KEY_8, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("+", keyCode = HidKeyCodes.KEY_EQUAL, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("=", keyCode = HidKeyCodes.KEY_EQUAL)
            )
        ),
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("_", keyCode = HidKeyCodes.KEY_MINUS, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("\\", keyCode = HidKeyCodes.KEY_BACKSLASH),
                Key("|", keyCode = HidKeyCodes.KEY_BACKSLASH, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("~", keyCode = HidKeyCodes.KEY_GRAVE, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("<", keyCode = HidKeyCodes.KEY_COMMA, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key(">", keyCode = HidKeyCodes.KEY_PERIOD, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("`", keyCode = HidKeyCodes.KEY_GRAVE),
                Key("◀", keyCode = HidKeyCodes.KEY_LEFT, repeatable = true),
                Key("▶", keyCode = HidKeyCodes.KEY_RIGHT, repeatable = true),
                Key("⌦", keyCode = HidKeyCodes.KEY_DELETE, repeatable = true)
            )
        ),
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("123", widthMultiplier = 1.5f, role = KeyRole.PHONE_TO_SYM1, isFunctionalTint = true),
                Key(".", keyCode = HidKeyCodes.KEY_PERIOD, widthMultiplier = 1.4f),
                Key(",", keyCode = HidKeyCodes.KEY_COMMA, widthMultiplier = 1.4f),
                Key("?", keyCode = HidKeyCodes.KEY_SLASH, fixedModifier = HidKeyCodes.MOD_LSHIFT, widthMultiplier = 1.4f),
                Key("!", keyCode = HidKeyCodes.KEY_1, fixedModifier = HidKeyCodes.MOD_LSHIFT, widthMultiplier = 1.4f),
                Key("'", keyCode = HidKeyCodes.KEY_APOSTROPHE, widthMultiplier = 1.4f),
                Key("⌫", keyCode = HidKeyCodes.KEY_BACKSPACE, widthMultiplier = 1.5f, repeatable = true, isFunctionalTint = true)
            )
        ),
        KeyRow(
            heightWeight = 1.02f,
            keys = listOf(
                Key("ABC", widthMultiplier = 1.45f, role = KeyRole.PHONE_TO_ABC, isAccentHighlight = true, isFunctionalTint = true),
                Key("⌘", widthMultiplier = 1.15f, role = KeyRole.LCMD, isFunctionalTint = true),
                Key("esc", keyCode = HidKeyCodes.KEY_ESCAPE, widthMultiplier = 1.0f, isFunctionalTint = true),
                Key("空格", keyCode = HidKeyCodes.KEY_SPACE, widthMultiplier = 3.85f, repeatable = true),
                Key("⇥", keyCode = HidKeyCodes.KEY_TAB, widthMultiplier = 1.0f, isFunctionalTint = true),
                Key("⏎", subLabel = "回车", keyCode = HidKeyCodes.KEY_ENTER, widthMultiplier = 1.55f, isAccentHighlight = true, isFunctionalTint = true)
            )
        )
    )

    // ==================== 3. LARGE 4x5 NUMERIC KEYPAD ====================
    private val numpadKeyRows: List<KeyRow> = listOf(
        // Row 0: esc | / | * | ⌫ 退格
        KeyRow(
            heightWeight = 0.92f,
            keys = listOf(
                Key("esc", keyCode = HidKeyCodes.KEY_ESCAPE),
                Key("/", keyCode = HidKeyCodes.KEY_SLASH),
                Key("*", keyCode = HidKeyCodes.KEY_8, fixedModifier = HidKeyCodes.MOD_LSHIFT),
                Key("⌫", subLabel = "退格", keyCode = HidKeyCodes.KEY_BACKSPACE, repeatable = true)
            )
        ),
        // Row 1: 7 | 8 | 9 | -
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("7", keyCode = HidKeyCodes.KEY_7),
                Key("8", keyCode = HidKeyCodes.KEY_8),
                Key("9", keyCode = HidKeyCodes.KEY_9),
                Key("-", keyCode = HidKeyCodes.KEY_MINUS, repeatable = true)
            )
        ),
        // Row 2: 4 | 5 | 6 | +
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("4", keyCode = HidKeyCodes.KEY_4),
                Key("5", keyCode = HidKeyCodes.KEY_5),
                Key("6", keyCode = HidKeyCodes.KEY_6),
                Key("+", keyCode = HidKeyCodes.KEY_EQUAL, fixedModifier = HidKeyCodes.MOD_LSHIFT, repeatable = true)
            )
        ),
        // Row 3: 1 | 2 | 3 | ⇥ Tab
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("1", keyCode = HidKeyCodes.KEY_1),
                Key("2", keyCode = HidKeyCodes.KEY_2),
                Key("3", keyCode = HidKeyCodes.KEY_3),
                Key("⇥", subLabel = "Tab", keyCode = HidKeyCodes.KEY_TAB)
            )
        ),
        // Row 4: = | 0 | . | ⏎ 回车
        KeyRow(
            heightWeight = 1.0f,
            keys = listOf(
                Key("=", keyCode = HidKeyCodes.KEY_EQUAL),
                Key("0", keyCode = HidKeyCodes.KEY_0),
                Key(".", keyCode = HidKeyCodes.KEY_PERIOD),
                Key("⏎", subLabel = "回车", keyCode = HidKeyCodes.KEY_ENTER, isAccentHighlight = true)
            )
        )
    )

    private data class KeyRect(val key: Key, val rect: RectF, val hitRect: RectF, val rowHeight: Float)
    private val keyRects = mutableListOf<KeyRect>()

    private val density = resources.displayMetrics.density
    private val fullKeyPadding = 1.8f * density
    private val phoneKeyPaddingX = 2.4f * density
    private val phoneKeyPaddingY = 3.4f * density
    private val numpadKeyPadding = 3.2f * density

    private val fullKeyRadius = 5f * density
    private val phoneKeyRadius = 7f * density
    private val numpadKeyRadius = 8f * density

    private val keyBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.key_bg)
        style = Paint.Style.FILL
    }

    private val keyFuncBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.surface_dark)
        style = Paint.Style.FILL
    }

    private val keyPressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.key_pressed)
        style = Paint.Style.FILL
    }

    private val keyActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.accent)
        style = Paint.Style.FILL
    }

    private val keyBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.trackpad_border)
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
    }

    private val keyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.key_text)
        textAlign = Paint.Align.CENTER
    }

    private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        textAlign = Paint.Align.CENTER
    }

    private val capsDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#34C759") // Apple Caps Lock green indicator LED
        style = Paint.Style.FILL
    }

    private fun blendDarker(c1: Int, c2: Int): Int {
        val r = (Color.red(c1) * 55 + Color.red(c2) * 45) / 100
        val g = (Color.green(c1) * 55 + Color.green(c2) * 45) / 100
        val b = (Color.blue(c1) * 55 + Color.blue(c2) * 45) / 100
        return Color.rgb(r, g, b)
    }

    fun applyTheme(theme: AppTheme) {
        keyBgPaint.color = theme.keyBg
        keyFuncBgPaint.color = blendDarker(theme.surface, theme.keyBg)
        keyPressedPaint.color = theme.keyPressed
        keyActivePaint.color = theme.accent
        keyBorderPaint.color = theme.accent
        keyTextPaint.color = theme.keyText
        subTextPaint.color = theme.textSecondary
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys()
    }

    private fun currentRows(): List<KeyRow> {
        return when (layoutMode) {
            LayoutMode.MAC_FULL -> fullKeyRows
            LayoutMode.NUMPAD -> numpadKeyRows
            LayoutMode.PHONE_26 -> when (phoneSubPage) {
                PhoneSubPage.LETTERS -> phoneLetterRows
                PhoneSubPage.SYMBOLS_1 -> phoneSymbol1Rows
                PhoneSubPage.SYMBOLS_2 -> phoneSymbol2Rows
            }
        }
    }

    private fun layoutKeys() {
        keyRects.clear()
        if (width <= 0 || height <= 0) return

        val activeRows = currentRows()
        val padX = when (layoutMode) {
            LayoutMode.MAC_FULL -> fullKeyPadding
            LayoutMode.PHONE_26 -> phoneKeyPaddingX
            LayoutMode.NUMPAD -> numpadKeyPadding
        }
        val padY = when (layoutMode) {
            LayoutMode.MAC_FULL -> fullKeyPadding
            LayoutMode.PHONE_26 -> phoneKeyPaddingY
            LayoutMode.NUMPAD -> numpadKeyPadding
        }

        val totalHeightWeight = activeRows.sumOf { it.heightWeight.toDouble() }.toFloat()
        val unitHeight = height.toFloat() / totalHeightWeight
        var currentY = 0f

        for (row in activeRows) {
            val rowH = unitHeight * row.heightWeight
            val totalWidthWeight = row.keys.sumOf { it.widthMultiplier.toDouble() }.toFloat()
            val unitWidth = width.toFloat() / totalWidthWeight
            var currentX = 0f

            for (key in row.keys) {
                val keyW = unitWidth * key.widthMultiplier
                val hitRect = RectF(currentX, currentY, currentX + keyW, currentY + rowH)
                val drawRect = RectF(
                    currentX + padX,
                    currentY + padY,
                    currentX + keyW - padX,
                    currentY + rowH - padY
                )
                keyRects.add(KeyRect(key, drawRect, hitRect, rowH))
                currentX += keyW
            }
            currentY += rowH
        }
    }

    private fun drawFittedText(
        canvas: Canvas,
        text: String,
        cx: Float,
        baselineY: Float,
        maxWidth: Float,
        targetSize: Float,
        paint: Paint
    ) {
        if (text.isEmpty() || maxWidth <= 0f) return
        paint.textSize = targetSize
        val measured = paint.measureText(text)
        if (measured > maxWidth && measured > 0f) {
            paint.textSize = targetSize * (maxWidth / measured)
        }
        canvas.drawText(text, cx, baselineY, paint)
    }

    override fun onDraw(canvas: Canvas) {
        val pressedSet = activePointers.values.toSet()
        val upperLetters = isShiftOn xor capsActive
        val radius = when (layoutMode) {
            LayoutMode.MAC_FULL -> fullKeyRadius
            LayoutMode.PHONE_26 -> phoneKeyRadius
            LayoutMode.NUMPAD -> numpadKeyRadius
        }

        for ((key, rect, _, rowH) in keyRects) {
            // Invisible half-key edge spacers on Phone Row 2 (A..L)
            if (key.role == KeyRole.SPACER) continue

            val isPressed = key in pressedSet
            val isActive = isRoleActive(key.role)

            val bg = when {
                isPressed -> keyPressedPaint
                isActive && key.role != KeyRole.CAPS -> keyActivePaint
                layoutMode == LayoutMode.PHONE_26 && key.isFunctionalTint -> keyFuncBgPaint
                else -> keyBgPaint
            }
            canvas.drawRoundRect(rect, radius, radius, bg)

            if ((layoutMode == LayoutMode.NUMPAD || layoutMode == LayoutMode.PHONE_26) &&
                key.isAccentHighlight && !isPressed
            ) {
                canvas.drawRoundRect(rect, radius, radius, keyBorderPaint)
            }

            // Green Caps Lock indicator dot (on Mac ⇪ caps OR Phone ⇧ when double-tapped to Caps Lock!)
            if ((key.role == KeyRole.CAPS || key.role == KeyRole.PHONE_SHIFT) && capsActive) {
                val dotR = 2.8f * density
                canvas.drawCircle(rect.left + 6f * density, rect.top + 6f * density, dotR, capsDotPaint)
            }

            val maxTextW = rect.width() - 4f * density

            // 1. Mac fn labels
            if (layoutMode == LayoutMode.MAC_FULL && fnActive && key.fnLabel.isNotEmpty()) {
                val size = rowH * 0.30f
                drawFittedText(canvas, key.fnLabel, rect.centerX(), rect.centerY() + size * 0.35f, maxTextW, size, keyTextPaint)
                continue
            }

            // 2. Dual-legend Mac number/symbol keys
            if (key.role == KeyRole.DUAL_SYMBOL) {
                val topText = if (isShiftOn) key.label else key.shiftLabel
                val mainText = if (isShiftOn) key.shiftLabel else key.label

                val topSize = rowH * 0.22f
                val mainSize = rowH * 0.33f
                drawFittedText(canvas, topText, rect.centerX(), rect.top + rowH * 0.32f, maxTextW, topSize, subTextPaint)
                drawFittedText(canvas, mainText, rect.centerX(), rect.bottom - rowH * 0.18f, maxTextW, mainSize, keyTextPaint)
                continue
            }

            // 3. Stacked symbol + subtitle keys
            if (key.subLabel.isNotEmpty()) {
                val isLargeMode = layoutMode != LayoutMode.MAC_FULL
                val symSize = if (isLargeMode) rowH * 0.33f else rowH * 0.31f
                val subSize = if (isLargeMode) rowH * 0.19f else rowH * 0.19f
                val subPaint = if (isActive && key.role != KeyRole.CAPS) keyTextPaint else subTextPaint
                val topOffset = if (isLargeMode) 0.46f else 0.48f
                val botOffset = if (isLargeMode) 0.16f else 0.14f
                drawFittedText(canvas, key.label, rect.centerX(), rect.top + rowH * topOffset, maxTextW, symSize, keyTextPaint)
                drawFittedText(canvas, key.subLabel, rect.centerX(), rect.bottom - rowH * botOffset, maxTextW, subSize, subPaint)
                continue
            }

            // 4. Letters, Phone keys, Numpad digits, single-label keys
            val displayLabel = when {
                key.role == KeyRole.LETTER -> if (upperLetters) key.shiftLabel else key.label
                key.role == KeyRole.PHONE_SHIFT && capsActive -> "⇪"
                else -> key.label
            }
            val baseSize = when (layoutMode) {
                LayoutMode.NUMPAD -> if (displayLabel.length == 1) rowH * 0.42f else rowH * 0.32f
                LayoutMode.PHONE_26 -> when {
                    displayLabel.length == 1 -> rowH * 0.39f
                    displayLabel.length == 2 -> rowH * 0.28f
                    else -> rowH * 0.26f
                }
                LayoutMode.MAC_FULL -> if (displayLabel.length >= 3) rowH * 0.28f else rowH * 0.35f
            }
            drawFittedText(canvas, displayLabel, rect.centerX(), rect.centerY() + baseSize * 0.35f, maxTextW, baseSize, keyTextPaint)
        }
    }

    private fun isRoleActive(role: KeyRole): Boolean {
        return when (role) {
            KeyRole.FN -> fnActive
            KeyRole.CAPS -> capsActive
            KeyRole.LSHIFT -> lShiftActive
            KeyRole.RSHIFT -> rShiftActive
            KeyRole.PHONE_SHIFT -> lShiftActive || capsActive
            KeyRole.LCTRL -> ctrlActive
            KeyRole.LOPT -> lOptActive
            KeyRole.ROPT -> rOptActive
            KeyRole.LCMD -> lCmdActive
            KeyRole.RCMD -> rCmdActive
            else -> false
        }
    }

    private fun toggleRole(role: KeyRole, newState: Boolean) {
        when (role) {
            KeyRole.FN -> fnActive = newState
            KeyRole.CAPS -> capsActive = newState
            KeyRole.LSHIFT -> lShiftActive = newState
            KeyRole.RSHIFT -> rShiftActive = newState
            KeyRole.LCTRL -> ctrlActive = newState
            KeyRole.LOPT -> lOptActive = newState
            KeyRole.ROPT -> rOptActive = newState
            KeyRole.LCMD -> lCmdActive = newState
            KeyRole.RCMD -> rCmdActive = newState
            else -> {}
        }
    }

    private fun handlePhoneShiftTap() {
        val now = System.currentTimeMillis()
        if (capsActive) {
            // Single tap when Caps Lock is on -> turn off both Caps Lock and Shift
            capsActive = false
            lShiftActive = false
            lastPhoneShiftTapTime = 0L
        } else if (lShiftActive && now - lastPhoneShiftTapTime < 360L) {
            // Double-tap on Phone Shift -> lock Caps Lock ON (just like iOS/Android phone keyboards!)
            lShiftActive = false
            capsActive = true
            lastPhoneShiftTapTime = 0L
        } else {
            // Toggle one-shot uppercase Shift
            lShiftActive = !lShiftActive
            lastPhoneShiftTapTime = if (lShiftActive) now else 0L
        }
    }

    private fun clearTransientModifiers() {
        fnActive = false
        lShiftActive = false
        rShiftActive = false
        ctrlActive = false
        lOptActive = false
        rOptActive = false
        lCmdActive = false
        rCmdActive = false
    }

    private fun computeModifiersForKey(key: Key): Int {
        if (layoutMode == LayoutMode.NUMPAD) {
            return key.fixedModifier
        }
        var mod = key.fixedModifier
        if (lShiftActive) mod = mod or HidKeyCodes.MOD_LSHIFT
        if (rShiftActive) mod = mod or HidKeyCodes.MOD_RSHIFT
        // Apply Caps Lock to letters (or edge spacer mapped to A / L)
        if (capsActive && (key.role == KeyRole.LETTER || key.role == KeyRole.SPACER)) {
            mod = if (isShiftOn) {
                mod and (HidKeyCodes.MOD_LSHIFT or HidKeyCodes.MOD_RSHIFT).inv()
            } else {
                mod or HidKeyCodes.MOD_LSHIFT
            }
        }
        if (ctrlActive) mod = mod or HidKeyCodes.MOD_LCTRL
        if (lOptActive) mod = mod or HidKeyCodes.MOD_LALT
        if (rOptActive) mod = mod or HidKeyCodes.MOD_RALT

        if (lCmdActive) {
            mod = mod or if (uuRemoteCmdMode) HidKeyCodes.MOD_RCTRL else HidKeyCodes.MOD_LGUI
        }
        if (rCmdActive) {
            mod = mod or if (uuRemoteCmdMode) HidKeyCodes.MOD_RCTRL else HidKeyCodes.MOD_RGUI
        }
        return mod
    }

    private fun isRoleHeldByPointer(role: KeyRole): Boolean {
        return activePointers.values.any { it.role == role }
    }

    private fun releaseOneShotModifiersNotHeld() {
        if (fnActive && !isRoleHeldByPointer(KeyRole.FN)) fnActive = false
        if (lShiftActive && !isRoleHeldByPointer(KeyRole.LSHIFT) && !isRoleHeldByPointer(KeyRole.PHONE_SHIFT)) {
            lShiftActive = false
        }
        if (rShiftActive && !isRoleHeldByPointer(KeyRole.RSHIFT)) rShiftActive = false
        if (ctrlActive && !isRoleHeldByPointer(KeyRole.LCTRL)) ctrlActive = false
        if (lOptActive && !isRoleHeldByPointer(KeyRole.LOPT)) lOptActive = false
        if (rOptActive && !isRoleHeldByPointer(KeyRole.ROPT)) rOptActive = false
        if (lCmdActive && !isRoleHeldByPointer(KeyRole.LCMD)) lCmdActive = false
        if (rCmdActive && !isRoleHeldByPointer(KeyRole.RCMD)) rCmdActive = false
    }

    private fun fireNormalKey(key: Key, autoReleaseModifiers: Boolean) {
        val code = if (layoutMode == LayoutMode.MAC_FULL && fnActive && key.fnKeyCode != 0) key.fnKeyCode else key.keyCode
        if (code == 0) return
        val mod = computeModifiersForKey(key)
        listener?.onKeyPress(mod, code)
        modifierUsedWhileHeld = true
        if (autoReleaseModifiers && layoutMode != LayoutMode.NUMPAD) {
            releaseOneShotModifiersNotHeld()
        }
    }

    private fun stopRepeat() {
        repeatHandler.removeCallbacks(repeatRunnable)
        repeatKey = null
    }

    private fun triggerHaptic() {
        if (hapticEnabled) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    private fun findKeyAt(x: Float, y: Float): Key? {
        for ((key, _, hitRect, _) in keyRects) {
            if (hitRect.contains(x, y)) {
                // If user taps the 0.5u outer margin next to 'a' or 'l' on Phone Keyboard, resolve directly to the neighbor key!
                if (key.role == KeyRole.SPACER) {
                    val targetCode = key.keyCode
                    return keyRects.firstOrNull { it.key.role == KeyRole.LETTER && it.key.keyCode == targetCode }?.key
                }
                return key
            }
        }
        return null
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                val key = findKeyAt(event.getX(idx), event.getY(idx)) ?: return true
                triggerHaptic()

                if (key.isPageSwitch) {
                    stopRepeat()
                    activePointers.clear()
                    phoneSubPage = when (key.role) {
                        KeyRole.PHONE_TO_SYM1 -> PhoneSubPage.SYMBOLS_1
                        KeyRole.PHONE_TO_SYM2 -> PhoneSubPage.SYMBOLS_2
                        else -> PhoneSubPage.LETTERS
                    }
                    layoutKeys()
                    invalidate()
                    return true
                }

                activePointers[pid] = key

                if (key.role == KeyRole.PHONE_SHIFT) {
                    handlePhoneShiftTap()
                    modifierUsedWhileHeld = false
                } else if (key.isModifierOrToggle) {
                    val currentlyActive = isRoleActive(key.role)
                    toggleRole(key.role, !currentlyActive)
                    if (!currentlyActive) {
                        modifierUsedWhileHeld = false
                    }
                } else {
                    fireNormalKey(key, autoReleaseModifiers = true)
                    if (key.repeatable) {
                        stopRepeat()
                        repeatKey = key
                        repeatHandler.postDelayed(repeatRunnable, 400L)
                    }
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                val released = activePointers.remove(pid)
                if (released != null) {
                    if (released == repeatKey) {
                        stopRepeat()
                    }
                    if (released.isModifierOrToggle &&
                        released.role != KeyRole.CAPS &&
                        released.role != KeyRole.PHONE_SHIFT &&
                        modifierUsedWhileHeld
                    ) {
                        toggleRole(released.role, false)
                    } else if (released.role == KeyRole.PHONE_SHIFT && !capsActive && modifierUsedWhileHeld) {
                        lShiftActive = false
                    }
                }
                if (activePointers.isEmpty()) {
                    stopRepeat()
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                activePointers.clear()
                stopRepeat()
                invalidate()
                return true
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopRepeat()
    }
}
