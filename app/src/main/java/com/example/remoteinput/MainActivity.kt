package com.example.remoteinput

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.remoteinput.bluetooth.BluetoothHidManager
import com.example.remoteinput.settings.AppTheme
import com.example.remoteinput.settings.SettingsDialog
import com.example.remoteinput.settings.SettingsManager
import com.example.remoteinput.ui.CompactKeyboardView
import com.example.remoteinput.ui.HidKeyMapper
import com.example.remoteinput.ui.TrackpadView

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PERMISSION_REQUEST_CODE = 100
    }

    private enum class LandscapeMode {
        SPLIT,
        FULL_TRACKPAD,
        FULL_KEYBOARD
    }

    private lateinit var hidManager: BluetoothHidManager
    private lateinit var settings: SettingsManager
    private lateinit var trackpadView: TrackpadView
    private lateinit var keyboardView: CompactKeyboardView
    private lateinit var statusContainer: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var statusDot: View
    private lateinit var btnSelectAll: Button
    private lateinit var btnCopy: Button
    private lateinit var btnPaste: Button
    private lateinit var btnNumpadToggle: Button
    private lateinit var swapSideButton: Button
    private lateinit var fullscreenTpButton: Button
    private lateinit var fullscreenKbButton: Button
    private lateinit var settingsButton: Button
    private lateinit var exitButton: Button
    private lateinit var leftClickButton: TextView
    private lateinit var leftLockButton: TextView
    private lateinit var upKeyButton: TextView
    private lateinit var downKeyButton: TextView
    private lateinit var rightClickButton: TextView
    private lateinit var trackpadContainer: LinearLayout
    private lateinit var mainContent: LinearLayout
    private lateinit var hiddenInput: EditText
    private lateinit var rootLayout: LinearLayout
    private lateinit var statusBar: FrameLayout

    private var landscapeMode = LandscapeMode.SPLIT
    private var isPortrait = false
    private var softKeyboardShowing = false
    private var isLeftButtonLocked = false
    private var settingsDialog: SettingsDialog? = null

    // Auto-repeat handler for bottom [▲] and [▼] keyboard buttons
    private val arrowRepeatHandler = Handler(Looper.getMainLooper())
    private var activeArrowKeyCode: Int = 0
    private val arrowRepeatRunnable = object : Runnable {
        override fun run() {
            val code = activeArrowKeyCode
            if (code != 0) {
                hidManager.sendKeyPress(0, code)
                arrowRepeatHandler.postDelayed(this, settings.arrowRepeatIntervalMs)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        settings = SettingsManager(this)

        // Apply default startup orientation
        requestedOrientation = if (settings.defaultLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        }

        hideSystemUI()
        setContentView(R.layout.activity_main)

        rootLayout = findViewById(R.id.rootLayout)
        statusBar = findViewById(R.id.statusBar)
        statusContainer = findViewById(R.id.statusContainer)
        statusText = findViewById(R.id.statusText)
        statusDot = findViewById(R.id.statusDot)
        btnSelectAll = findViewById(R.id.btnSelectAll)
        btnCopy = findViewById(R.id.btnCopy)
        btnPaste = findViewById(R.id.btnPaste)
        btnNumpadToggle = findViewById(R.id.btnNumpadToggle)
        swapSideButton = findViewById(R.id.swapSideButton)
        fullscreenTpButton = findViewById(R.id.fullscreenTpButton)
        fullscreenKbButton = findViewById(R.id.fullscreenKbButton)
        settingsButton = findViewById(R.id.settingsButton)
        exitButton = findViewById(R.id.exitButton)
        trackpadView = findViewById(R.id.trackpadView)
        keyboardView = findViewById(R.id.keyboardView)
        leftClickButton = findViewById(R.id.leftClickButton)
        leftLockButton = findViewById(R.id.leftLockButton)
        upKeyButton = findViewById(R.id.upKeyButton)
        downKeyButton = findViewById(R.id.downKeyButton)
        rightClickButton = findViewById(R.id.rightClickButton)
        trackpadContainer = findViewById(R.id.trackpadContainer)
        mainContent = findViewById(R.id.mainContent)
        hiddenInput = findViewById(R.id.hiddenInput)

        hidManager = BluetoothHidManager.getInstance(this)

        trackpadView.sensitivity = settings.pointerSensitivity
        trackpadView.naturalScroll = settings.naturalScroll
        keyboardView.uuRemoteCmdMode = settings.uuRemoteCmdMode
        keyboardView.hapticEnabled = settings.hapticEnabled
        applyKeepScreenOn(settings.keepScreenOn)

        setupTrackpad()
        setupKeyboard()
        setupBottomBarButtons()
        setupQuickShortcuts()
        setupStatusBarClick()
        setupSwapSideButton()
        setupFullscreenModeButtons()
        setupSettingsButton()
        setupExitButton()
        setupHiddenInput()

        isPortrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        applyOrientationLayout()
        applyTheme(settings.currentTheme)

        if (checkPermissions()) {
            initBluetooth()
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemUI()
        if (::hidManager.isInitialized) {
            initBluetooth()
        }
    }

    override fun onPause() {
        super.onPause()
        stopArrowRepeat()
        if (isLeftButtonLocked) {
            setLeftLockState(false)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        stopArrowRepeat()
        settingsDialog?.dismiss()
        settingsDialog = null
        isPortrait = newConfig.orientation == Configuration.ORIENTATION_PORTRAIT
        applyOrientationLayout()
    }

    private fun stopArrowRepeat() {
        activeArrowKeyCode = 0
        arrowRepeatHandler.removeCallbacks(arrowRepeatRunnable)
    }

    private fun setLeftLockState(locked: Boolean) {
        isLeftButtonLocked = locked
        trackpadView.isLeftLocked = locked
        hidManager.sendMouseButton(1, locked)
        styleLockButton(settings.currentTheme)
    }

    private fun styleLockButton(theme: AppTheme) {
        val density = resources.displayMetrics.density
        if (isLeftButtonLocked) {
            leftLockButton.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 7f * density
                setColor(theme.accent)
                setStroke((1.5f * density).toInt().coerceAtLeast(1), Color.WHITE)
            }
            leftLockButton.setTextColor(Color.WHITE)
        } else {
            styleBottomButton(leftLockButton, theme, pressed = false)
        }
    }

    private fun applyKeepScreenOn(keepOn: Boolean) {
        if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun applyOrientationLayout() {
        if (isPortrait) {
            keyboardView.visibility = View.GONE
            trackpadContainer.visibility = View.VISIBLE
            mainContent.orientation = LinearLayout.VERTICAL

            val tpParams = trackpadContainer.layoutParams as LinearLayout.LayoutParams
            tpParams.width = LinearLayout.LayoutParams.MATCH_PARENT
            tpParams.height = 0
            tpParams.weight = 1f
            tpParams.marginEnd = 0
            tpParams.marginStart = 0
            trackpadContainer.layoutParams = tpParams

            landscapeMode = LandscapeMode.SPLIT
            softKeyboardShowing = false

            btnNumpadToggle.visibility = View.GONE
            swapSideButton.visibility = View.GONE
            fullscreenTpButton.visibility = View.GONE
            fullscreenKbButton.visibility = View.VISIBLE
            fullscreenKbButton.text = "键盘"
        } else {
            hideSoftKeyboard()
            btnNumpadToggle.visibility = View.VISIBLE
            mainContent.orientation = LinearLayout.HORIZONTAL
            softKeyboardShowing = false
            applyLandscapeMode()
        }
    }

    private fun applyLandscapeMode() {
        if (isPortrait) return

        when (landscapeMode) {
            LandscapeMode.SPLIT -> {
                trackpadContainer.visibility = View.VISIBLE
                keyboardView.visibility = View.VISIBLE
                applyTrackpadPosition()

                swapSideButton.visibility = View.VISIBLE
                fullscreenTpButton.visibility = View.VISIBLE
                fullscreenKbButton.visibility = View.VISIBLE
                fullscreenTpButton.text = "全屏触控"
                fullscreenKbButton.text = "全屏键盘"
            }

            LandscapeMode.FULL_TRACKPAD -> {
                keyboardView.visibility = View.GONE
                trackpadContainer.visibility = View.VISIBLE

                val tpParams = trackpadContainer.layoutParams as LinearLayout.LayoutParams
                tpParams.width = 0
                tpParams.height = LinearLayout.LayoutParams.MATCH_PARENT
                tpParams.weight = 1f
                tpParams.marginEnd = 0
                tpParams.marginStart = 0
                trackpadContainer.layoutParams = tpParams

                swapSideButton.visibility = View.GONE
                fullscreenTpButton.visibility = View.VISIBLE
                fullscreenKbButton.visibility = View.VISIBLE
                fullscreenTpButton.text = "分屏"
                fullscreenKbButton.text = "全屏键盘"
            }

            LandscapeMode.FULL_KEYBOARD -> {
                trackpadContainer.visibility = View.GONE
                keyboardView.visibility = View.VISIBLE

                val kbParams = keyboardView.layoutParams as LinearLayout.LayoutParams
                kbParams.width = 0
                kbParams.height = LinearLayout.LayoutParams.MATCH_PARENT
                kbParams.weight = 1f
                kbParams.marginEnd = 0
                kbParams.marginStart = 0
                keyboardView.layoutParams = kbParams

                swapSideButton.visibility = View.GONE
                fullscreenTpButton.visibility = View.VISIBLE
                fullscreenKbButton.visibility = View.VISIBLE
                fullscreenTpButton.text = "全屏触控"
                fullscreenKbButton.text = "分屏"
            }
        }
    }

    private fun applyTrackpadPosition() {
        if (isPortrait) return

        val trackpadOnLeft = settings.trackpadOnLeft

        mainContent.removeView(keyboardView)
        mainContent.removeView(trackpadContainer)

        if (trackpadOnLeft) {
            mainContent.addView(trackpadContainer, 0)
            mainContent.addView(keyboardView, 1)
        } else {
            mainContent.addView(keyboardView, 0)
            mainContent.addView(trackpadContainer, 1)
        }

        val kbParams = keyboardView.layoutParams as LinearLayout.LayoutParams
        kbParams.width = 0
        kbParams.height = LinearLayout.LayoutParams.MATCH_PARENT
        kbParams.weight = 1f

        val tpParams = trackpadContainer.layoutParams as LinearLayout.LayoutParams
        tpParams.width = 0
        tpParams.height = LinearLayout.LayoutParams.MATCH_PARENT
        tpParams.weight = 1f

        val gap = (4 * resources.displayMetrics.density).toInt()
        if (trackpadOnLeft) {
            tpParams.marginEnd = gap
            tpParams.marginStart = 0
            kbParams.marginEnd = 0
            kbParams.marginStart = 0
        } else {
            kbParams.marginEnd = gap
            kbParams.marginStart = 0
            tpParams.marginEnd = 0
            tpParams.marginStart = 0
        }

        keyboardView.layoutParams = kbParams
        trackpadContainer.layoutParams = tpParams
    }

    private fun makeBottomKeyDrawable(fillColor: Int, borderColor: Int): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 7f * density
            setColor(fillColor)
            setStroke((1f * density).toInt().coerceAtLeast(1), borderColor)
        }
    }

    private fun styleBottomButton(tv: TextView, theme: AppTheme, pressed: Boolean = false) {
        val fill = if (pressed) theme.keyPressed else theme.keyBg
        tv.background = makeBottomKeyDrawable(fill, theme.trackpadBorder)
        tv.setTextColor(theme.keyText)
    }

    private fun styleShortcutPill(btn: Button, theme: AppTheme) {
        val density = resources.displayMetrics.density
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 6f * density
            setColor(theme.keyBg)
            setStroke((1f * density).toInt().coerceAtLeast(1), theme.trackpadBorder)
        }
        btn.background = bg
        btn.setTextColor(theme.keyText)
    }

    private fun updateNumpadToggleAppearance(theme: AppTheme = settings.currentTheme) {
        val density = resources.displayMetrics.density
        val active = keyboardView.isNumpadMode
        btnNumpadToggle.text = if (active) "全键盘" else "小键盘"
        if (active) {
            btnNumpadToggle.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 6f * density
                setColor(theme.accent)
                setStroke((1f * density).toInt().coerceAtLeast(1), Color.WHITE)
            }
            btnNumpadToggle.setTextColor(Color.WHITE)
        } else {
            styleShortcutPill(btnNumpadToggle, theme)
        }
    }

    private fun applyTheme(theme: AppTheme) {
        rootLayout.setBackgroundColor(theme.background)
        statusBar.setBackgroundColor(theme.surface)
        window.statusBarColor = theme.surface

        statusText.setTextColor(theme.textSecondary)

        styleShortcutPill(btnSelectAll, theme)
        styleShortcutPill(btnCopy, theme)
        styleShortcutPill(btnPaste, theme)
        updateNumpadToggleAppearance(theme)

        swapSideButton.setTextColor(theme.accent)
        fullscreenTpButton.setTextColor(theme.accent)
        fullscreenKbButton.setTextColor(theme.accent)
        settingsButton.setTextColor(theme.accent)
        exitButton.setTextColor(theme.textSecondary)

        styleBottomButton(leftClickButton, theme, false)
        styleLockButton(theme)
        styleBottomButton(upKeyButton, theme, false)
        styleBottomButton(downKeyButton, theme, false)
        styleBottomButton(rightClickButton, theme, false)

        trackpadView.applyTheme(theme)
        keyboardView.applyTheme(theme)

        if (hidManager.isConnected) {
            statusDot.setBackgroundColor(getColor(R.color.status_connected))
        } else {
            statusDot.setBackgroundColor(getColor(R.color.status_disconnected))
        }
    }

    private fun hideSystemUI() {
        if (::settings.isInitialized) {
            window.statusBarColor = settings.currentTheme.surface
        }
        window.decorView.windowInsetsController?.let {
            it.hide(WindowInsets.Type.navigationBars())
            it.systemBarsBehavior =
                android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            it.setSystemBarsAppearance(0,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)
        }
    }

    private fun checkPermissions(): Boolean {
        val permissions = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN)
                != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADVERTISE)
                != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.BLUETOOTH_ADVERTISE)
            }
        }

        return if (permissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissions.toTypedArray(), PERMISSION_REQUEST_CODE)
            false
        } else {
            true
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                initBluetooth()
            } else {
                Toast.makeText(this, "需要授予附近设备（蓝牙）权限才能使用", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun attachListener() {
        hidManager.setListener(object : BluetoothHidManager.ConnectionListener {
            override fun onConnected(device: BluetoothDevice) {
                @SuppressLint("MissingPermission")
                val name = device.name ?: device.address
                statusText.text = getString(R.string.connected_to, name)
                statusDot.setBackgroundColor(getColor(R.color.status_connected))
            }

            override fun onDisconnected() {
                if (isLeftButtonLocked) {
                    isLeftButtonLocked = false
                    trackpadView.isLeftLocked = false
                    styleLockButton(settings.currentTheme)
                }
                statusText.text = getString(R.string.not_connected)
                statusDot.setBackgroundColor(getColor(R.color.status_disconnected))
            }

            override fun onAppRegistered() {
                statusText.text = "蓝牙就绪 — 点此连接"
            }

            override fun onError(message: String) {
                if (message.contains("\n")) {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("蓝牙连接帮助")
                        .setMessage(message)
                        .setPositiveButton("开启蓝牙可被发现") { _, _ -> makeDiscoverable() }
                        .setNegativeButton("知道了", null)
                        .show()
                } else {
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                }
            }

            override fun onStatusUpdate(message: String) {
                statusText.text = message
            }
        })
    }

    private fun initBluetooth() {
        attachListener()

        if (!hidManager.init()) {
            Toast.makeText(this, R.string.bt_hid_not_supported, Toast.LENGTH_LONG).show()
        }
    }

    private fun makeDiscoverable() {
        @Suppress("DEPRECATION")
        startActivityForResult(
            hidManager.getDiscoverableIntent(300),
            BluetoothHidManager.REQUEST_DISCOVERABLE
        )
    }

    private fun sendMacCmdShortcut(keyCode: Int, view: View) {
        if (settings.hapticEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        val cmdMod = if (settings.uuRemoteCmdMode) {
            CompactKeyboardView.HidKeyCodes.MOD_RCTRL
        } else {
            CompactKeyboardView.HidKeyCodes.MOD_LGUI
        }
        hidManager.sendKeyPress(cmdMod, keyCode)
    }

    private fun setupQuickShortcuts() {
        btnSelectAll.setOnClickListener { v ->
            if (isLeftButtonLocked) setLeftLockState(false)
            sendMacCmdShortcut(CompactKeyboardView.HidKeyCodes.KEY_A, v)
        }
        btnCopy.setOnClickListener { v ->
            // Release left-button drag lock right before sending Copy so OS finishes selection cleanly, then copies!
            if (isLeftButtonLocked) {
                setLeftLockState(false)
            }
            v.postDelayed({
                sendMacCmdShortcut(CompactKeyboardView.HidKeyCodes.KEY_C, v)
            }, 35L)
        }
        btnPaste.setOnClickListener { v ->
            if (isLeftButtonLocked) setLeftLockState(false)
            sendMacCmdShortcut(CompactKeyboardView.HidKeyCodes.KEY_V, v)
        }
        btnNumpadToggle.setOnClickListener { v ->
            if (settings.hapticEnabled) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            if (!isPortrait && landscapeMode == LandscapeMode.FULL_TRACKPAD) {
                // If keyboard was hidden in Full Trackpad mode, bring back Split mode directly into Numpad
                landscapeMode = LandscapeMode.SPLIT
                applyLandscapeMode()
                keyboardView.isNumpadMode = true
            } else {
                keyboardView.isNumpadMode = !keyboardView.isNumpadMode
            }
            updateNumpadToggleAppearance()
        }
    }

    private fun setupStatusBarClick() {
        statusContainer.setOnClickListener {
            if (!hidManager.isConnected) {
                showDevicePicker()
            } else {
                settingsButton.performClick()
            }
        }
    }

    private fun setupSwapSideButton() {
        swapSideButton.setOnClickListener {
            if (!isPortrait && landscapeMode == LandscapeMode.SPLIT) {
                settings.trackpadOnLeft = !settings.trackpadOnLeft
                applyTrackpadPosition()
                val tip = if (settings.trackpadOnLeft) "已切换：左触控板 · 右键盘" else "已切换：左键盘 · 右触控板"
                Toast.makeText(this, tip, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupTrackpad() {
        trackpadView.listener = object : TrackpadView.TrackpadListener {
            override fun onMove(dx: Int, dy: Int) {
                hidManager.sendMouseMove(dx, dy)
            }

            override fun onTap() {
                hidManager.sendMouseClick(1)
            }

            override fun onTwoFingerTap() {
                hidManager.sendMouseClick(2)
            }

            override fun onScroll(amount: Int) {
                hidManager.sendScroll(amount)
            }
        }
    }

    private fun setupKeyboard() {
        keyboardView.onNumpadModeChanged = { _ ->
            updateNumpadToggleAppearance()
        }
        keyboardView.listener = object : CompactKeyboardView.KeyboardListener {
            override fun onKeyPress(modifier: Int, keyCode: Int) {
                hidManager.sendKeyPress(modifier, keyCode)
            }

            override fun onKeyDown(modifier: Int, keyCode: Int) {
                hidManager.sendKeyDown(modifier, keyCode)
            }

            override fun onKeyUp() {
                hidManager.sendKeyUp()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindArrowRepeatButton(button: TextView, keyCode: Int) {
        button.setOnTouchListener { v, event ->
            val theme = settings.currentTheme
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (settings.hapticEnabled) {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                    styleBottomButton(button, theme, pressed = true)
                    hidManager.sendKeyPress(0, keyCode)
                    stopArrowRepeat()
                    activeArrowKeyCode = keyCode
                    arrowRepeatHandler.postDelayed(arrowRepeatRunnable, 360L)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (activeArrowKeyCode == keyCode) {
                        stopArrowRepeat()
                    }
                    styleBottomButton(button, theme, pressed = false)
                }
            }
            true
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupBottomBarButtons() {
        leftClickButton.setOnTouchListener { v, event ->
            val theme = settings.currentTheme
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (settings.hapticEnabled) {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                    if (isLeftButtonLocked) {
                        // Pressing normal Left Click cancels lock cleanly
                        setLeftLockState(false)
                    } else {
                        hidManager.sendMouseButton(1, true)
                    }
                    styleBottomButton(leftClickButton, theme, pressed = true)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!isLeftButtonLocked) {
                        hidManager.sendMouseButton(1, false)
                    }
                    styleBottomButton(leftClickButton, theme, pressed = false)
                }
            }
            true
        }

        leftLockButton.setOnClickListener { v ->
            if (settings.hapticEnabled) {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            setLeftLockState(!isLeftButtonLocked)
        }

        bindArrowRepeatButton(upKeyButton, CompactKeyboardView.HidKeyCodes.KEY_UP)
        bindArrowRepeatButton(downKeyButton, CompactKeyboardView.HidKeyCodes.KEY_DOWN)

        rightClickButton.setOnTouchListener { v, event ->
            val theme = settings.currentTheme
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (settings.hapticEnabled) {
                        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                    if (isLeftButtonLocked) {
                        setLeftLockState(false)
                    }
                    hidManager.sendMouseButton(2, true)
                    styleBottomButton(rightClickButton, theme, pressed = true)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    hidManager.sendMouseButton(2, false)
                    styleBottomButton(rightClickButton, theme, pressed = false)
                }
            }
            true
        }
    }

    private fun setupFullscreenModeButtons() {
        fullscreenTpButton.setOnClickListener {
            if (!isPortrait) {
                landscapeMode = if (landscapeMode == LandscapeMode.FULL_TRACKPAD) {
                    LandscapeMode.SPLIT
                } else {
                    LandscapeMode.FULL_TRACKPAD
                }
                applyLandscapeMode()
            }
        }

        fullscreenKbButton.setOnClickListener {
            if (isPortrait) {
                toggleSoftKeyboard()
            } else {
                landscapeMode = if (landscapeMode == LandscapeMode.FULL_KEYBOARD) {
                    LandscapeMode.SPLIT
                } else {
                    LandscapeMode.FULL_KEYBOARD
                }
                applyLandscapeMode()
            }
        }
    }

    private fun setupSettingsButton() {
        settingsButton.setOnClickListener {
            val dialog = SettingsDialog(
                context = this,
                settings = settings,
                isConnected = hidManager.isConnected,
                isPortrait = isPortrait,
                onConnect = {
                    showDevicePicker()
                },
                onDisconnect = {
                    hidManager.disconnect()
                },
                onMakeDiscoverable = {
                    makeDiscoverable()
                    statusText.text = "已开启可被发现 — 请在平板/电脑蓝牙中连接"
                },
                onThemeChanged = { theme ->
                    applyTheme(theme)
                },
                onTrackpadPositionChanged = { _ ->
                    if (!isPortrait && landscapeMode == LandscapeMode.SPLIT) {
                        applyTrackpadPosition()
                    }
                },
                onDefaultLandscapeChanged = { defaultLand ->
                    requestedOrientation = if (defaultLand) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                    }
                },
                onOrientationChanged = { portrait ->
                    settingsDialog?.dismiss()
                    settingsDialog = null
                    requestedOrientation = if (portrait) {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                },
                onUuModeChanged = { enabled ->
                    keyboardView.uuRemoteCmdMode = enabled
                },
                onNaturalScrollChanged = { natural ->
                    trackpadView.naturalScroll = natural
                },
                onSensitivityChanged = { sens ->
                    trackpadView.sensitivity = sens
                },
                onHapticChanged = { enabled ->
                    keyboardView.hapticEnabled = enabled
                },
                onKeepScreenOnChanged = { keepOn ->
                    applyKeepScreenOn(keepOn)
                }
            )
            dialog.setOnDismissListener { settingsDialog = null }
            settingsDialog = dialog
            dialog.show()
        }
    }

    private fun setupExitButton() {
        exitButton.setOnClickListener {
            if (isLeftButtonLocked) {
                setLeftLockState(false)
            }
            finishAffinity()
        }
    }

    private fun toggleSoftKeyboard() {
        if (softKeyboardShowing) {
            hideSoftKeyboard()
        } else {
            showSoftKeyboard()
        }
    }

    private fun showSoftKeyboard() {
        hiddenInput.visibility = View.VISIBLE
        hiddenInput.requestFocus()
        hiddenInput.postDelayed({
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(hiddenInput, InputMethodManager.SHOW_FORCED)
        }, 100)
        softKeyboardShowing = true
        fullscreenKbButton.text = "收起"
    }

    private fun hideSoftKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(hiddenInput.windowToken, 0)
        hiddenInput.clearFocus()
        softKeyboardShowing = false
        if (isPortrait) {
            fullscreenKbButton.text = "键盘"
        }
    }

    private fun setupHiddenInput() {
        hiddenInput.addTextChangedListener(object : TextWatcher {
            private var previousText = ""

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                previousText = s?.toString() ?: ""
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val newText = s?.toString() ?: ""
                if (newText.length > previousText.length) {
                    val added = newText.substring(previousText.length)
                    for (c in added) {
                        val event = HidKeyMapper.mapChar(c)
                        if (event != null) {
                            hidManager.sendKeyPress(event.modifier, event.keyCode)
                        }
                    }
                }
                if (newText.length > 50) {
                    hiddenInput.removeTextChangedListener(this)
                    hiddenInput.setText("")
                    hiddenInput.addTextChangedListener(this)
                }
            }
        })

        hiddenInput.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DEL -> {
                        hidManager.sendKeyPress(0, CompactKeyboardView.HidKeyCodes.KEY_BACKSPACE)
                        true
                    }
                    KeyEvent.KEYCODE_ENTER -> {
                        hidManager.sendKeyPress(0, CompactKeyboardView.HidKeyCodes.KEY_ENTER)
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun showDevicePicker() {
        val devices = hidManager.pairedDevices.toList()

        if (devices.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("暂无已配对设备")
                .setMessage(
                    "未找到已配对的蓝牙设备。\n\n" +
                    "首次配对步骤：\n" +
                    "1. 点击下方「开启蓝牙可被发现」\n" +
                    "2. 打开平板或电脑的系统蓝牙设置\n" +
                    "3. 搜索并点击本手机完成配对\n" +
                    "4. 配对完成后将自动连接"
                )
                .setPositiveButton("开启蓝牙可被发现") { _, _ -> makeDiscoverable() }
                .setNegativeButton("取消", null)
                .show()
            return
        }

        val names = devices.map { it.name ?: it.address }.toTypedArray()
        val options = names + "开启蓝牙可被发现（配对新平板/电脑）"

        AlertDialog.Builder(this)
            .setTitle(R.string.select_device)
            .setItems(options) { _, which ->
                if (which < devices.size) {
                    statusText.text = getString(R.string.connecting)
                    hidManager.connectToDevice(devices[which])
                } else {
                    makeDiscoverable()
                    statusText.text = "已开启可被发现 — 请在平板/电脑蓝牙中连接"
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (isLeftButtonLocked) {
            setLeftLockState(false)
            return
        }
        if (isPortrait && softKeyboardShowing) {
            hideSoftKeyboard()
            return
        }
        if (!isPortrait && landscapeMode != LandscapeMode.SPLIT) {
            landscapeMode = LandscapeMode.SPLIT
            applyLandscapeMode()
            return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }
}
