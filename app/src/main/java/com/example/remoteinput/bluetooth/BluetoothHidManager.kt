package com.example.remoteinput.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@SuppressLint("MissingPermission")
class BluetoothHidManager private constructor(private val context: Context) {

    companion object {
        private const val TAG = "BluetoothHID"
        const val REQUEST_DISCOVERABLE = 200
        private const val MOUSE_REPORT_INTERVAL_MS = 8L // ~125Hz max report rate

        @Volatile
        private var instance: BluetoothHidManager? = null

        fun getInstance(context: Context): BluetoothHidManager {
            return instance ?: synchronized(this) {
                instance ?: BluetoothHidManager(context.applicationContext).also { instance = it }
            }
        }

        private val HID_REPORT_DESCRIPTOR = byteArrayOf(
            // --- Keyboard ---
            0x05.toByte(), 0x01,
            0x09.toByte(), 0x06,
            0xA1.toByte(), 0x01,
            0x85.toByte(), 0x01,
            0x05.toByte(), 0x07,
            0x19.toByte(), 0xE0.toByte(),
            0x29.toByte(), 0xE7.toByte(),
            0x15.toByte(), 0x00,
            0x25.toByte(), 0x01,
            0x75.toByte(), 0x01,
            0x95.toByte(), 0x08,
            0x81.toByte(), 0x02,
            0x75.toByte(), 0x08,
            0x95.toByte(), 0x01,
            0x81.toByte(), 0x01,
            0x75.toByte(), 0x08,
            0x95.toByte(), 0x06,
            0x15.toByte(), 0x00,
            0x25.toByte(), 0x65,
            0x05.toByte(), 0x07,
            0x19.toByte(), 0x00,
            0x29.toByte(), 0x65,
            0x81.toByte(), 0x00,
            0xC0.toByte(),

            // --- Mouse ---
            0x05.toByte(), 0x01,
            0x09.toByte(), 0x02,
            0xA1.toByte(), 0x01,
            0x85.toByte(), 0x02,
            0x09.toByte(), 0x01,
            0xA1.toByte(), 0x00,
            0x05.toByte(), 0x09,
            0x19.toByte(), 0x01,
            0x29.toByte(), 0x03,
            0x15.toByte(), 0x00,
            0x25.toByte(), 0x01,
            0x75.toByte(), 0x01,
            0x95.toByte(), 0x03,
            0x81.toByte(), 0x02,
            0x75.toByte(), 0x05,
            0x95.toByte(), 0x01,
            0x81.toByte(), 0x01,
            0x05.toByte(), 0x01,
            0x09.toByte(), 0x30,
            0x09.toByte(), 0x31,
            0x15.toByte(), 0x81.toByte(),
            0x25.toByte(), 0x7F,
            0x75.toByte(), 0x08,
            0x95.toByte(), 0x02,
            0x81.toByte(), 0x06,
            0x09.toByte(), 0x38,
            0x15.toByte(), 0x81.toByte(),
            0x25.toByte(), 0x7F,
            0x75.toByte(), 0x08,
            0x95.toByte(), 0x01,
            0x81.toByte(), 0x06,
            0xC0.toByte(),
            0xC0.toByte(),

            // --- Consumer Control (Report ID 3: Universal System Back & Home for Android & HarmonyOS) ---
            0x05.toByte(), 0x0C,                 // Usage Page (Consumer)
            0x09.toByte(), 0x01,                 // Usage (Consumer Control)
            0xA1.toByte(), 0x01,                 // Collection (Application)
            0x85.toByte(), 0x03,                 //   Report ID (3)
            0x19.toByte(), 0x00,                 //   Usage Minimum (0x0000)
            0x2A.toByte(), 0xFF.toByte(), 0x03,  //   Usage Maximum (0x03FF)
            0x15.toByte(), 0x00,                 //   Logical Minimum (0)
            0x26.toByte(), 0xFF.toByte(), 0x03,  //   Logical Maximum (1023)
            0x75.toByte(), 0x10,                 //   Report Size (16)
            0x95.toByte(), 0x01,                 //   Report Count (1)
            0x81.toByte(), 0x00,                 //   Input (Data, Array, Absolute)
            0xC0.toByte()                        // End Collection
        )

        const val CONSUMER_HOME = 0x0223 // AC Home -> Android/HarmonyOS KEYCODE_HOME
        const val CONSUMER_BACK = 0x0224 // AC Back -> Android/HarmonyOS KEYCODE_BACK
    }

    interface ConnectionListener {
        fun onConnected(device: BluetoothDevice)
        fun onDisconnected()
        fun onAppRegistered()
        fun onError(message: String)
        fun onStatusUpdate(message: String)
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter
    private var hidDevice: BluetoothHidDevice? = null
    private var connectedDevice: BluetoothDevice? = null
    private var listener: ConnectionListener? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile
    var appRegistered = false
        private set
    private var pendingDevice: BluetoothDevice? = null
    private var profileProxyConnected = false
    private var pendingErrorRunnable: Runnable? = null
    private val connectFailedDevices = mutableSetOf<String>()

    // Remember last connected device for auto-reconnect
    private val prefs: SharedPreferences =
        context.getSharedPreferences("remote_input_prefs", Context.MODE_PRIVATE)
    private val PREF_LAST_DEVICE = "last_device_address"

    // Dedicated thread for sending HID reports
    private val sendThread = HandlerThread("HID-Send").also { it.start() }
    private val sendHandler = Handler(sendThread.looper)

    // Tracked button state so mouse moves preserve held buttons
    @Volatile
    var currentButtons: Int = 0
        private set

    // Mouse move accumulator for throttling
    private val accumDx = AtomicInteger(0)
    private val accumDy = AtomicInteger(0)
    @Volatile
    private var mouseSendScheduled = false

    // Idle wake-up: track last send time to detect BT sniff mode
    @Volatile
    private var lastSendTimeMs = 0L
    private val idleThresholdMs = 2000L // BT enters sniff after ~2s

    val isConnected: Boolean get() = connectedDevice != null
    val pairedDevices: Set<BluetoothDevice> get() = bluetoothAdapter?.bondedDevices ?: emptySet()

    fun setListener(listener: ConnectionListener) {
        this.listener = listener
        // Notify current state immediately so UI is correct on resume
        if (appRegistered && connectedDevice != null) {
            listener.onConnected(connectedDevice!!)
        } else if (appRegistered) {
            listener.onAppRegistered()
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            Log.d(TAG, "App status changed: registered=$registered")
            appRegistered = registered
            if (registered) {
                mainHandler.post {
                    listener?.onAppRegistered()
                    if (pendingDevice != null) {
                        val device = pendingDevice
                        pendingDevice = null
                        connectToDevice(device!!)
                    } else if (connectedDevice == null) {
                        // Auto-reconnect to last known device
                        autoReconnectLastDevice()
                    }
                }
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            Log.d(TAG, "Connection state: $state for ${device.name}")
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    currentButtons = 0
                    lastSendTimeMs = System.currentTimeMillis()
                    connectFailedDevices.clear()
                    pendingErrorRunnable?.let { mainHandler.removeCallbacks(it) }
                    pendingErrorRunnable = null
                    // Remember this device for auto-reconnect
                    prefs.edit().putString(PREF_LAST_DEVICE, device.address).apply()
                    mainHandler.post { listener?.onConnected(device) }
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    mainHandler.post { listener?.onStatusUpdate("正在连接 ${device.name ?: device.address}...") }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    connectedDevice = null
                    currentButtons = 0
                    appSwitchAltHeld = false
                    mainHandler.post { listener?.onDisconnected() }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
            when (id.toInt()) {
                1 -> hidDevice?.replyReport(device, type, id, byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0))
                2 -> hidDevice?.replyReport(device, type, id, byteArrayOf(0, 0, 0, 0))
                3 -> hidDevice?.replyReport(device, type, id, byteArrayOf(0, 0))
                else -> hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
            }
        }

        override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
            hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
        }

        override fun onInterruptData(device: BluetoothDevice?, reportId: Byte, data: ByteArray?) {}
    }

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            Log.d(TAG, "HID profile proxy connected")
            hidDevice = proxy as BluetoothHidDevice
            profileProxyConnected = true

            if (!appRegistered) {
                try {
                    registerHidApp()
                } catch (e: SecurityException) {
                    Log.w(TAG, "Bluetooth permission not yet granted", e)
                    mainHandler.post { listener?.onError("需要授予蓝牙权限") }
                }
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            Log.d(TAG, "HID profile proxy disconnected")
            hidDevice = null
            connectedDevice = null
            appRegistered = false
            profileProxyConnected = false
            mainHandler.post { listener?.onDisconnected() }
        }
    }

    private fun registerHidApp() {
        val hid = hidDevice ?: return

        val sdp = BluetoothHidDeviceAppSdpSettings(
            "阿卷触控板",
            "手机蓝牙触控板与键盘",
            "阿卷",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HID_REPORT_DESCRIPTOR
        )

        val qos = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            800, 9, 0, 11250,
            BluetoothHidDeviceAppQosSettings.MAX
        )

        val result = hid.registerApp(sdp, null, qos, executor, hidCallback)
        Log.d(TAG, "registerApp result: $result")
        if (result != true) {
            mainHandler.post { listener?.onError("注册蓝牙键鼠服务失败（请先关闭后台其他蓝牙键鼠软件）") }
        }
    }

    fun init(): Boolean {
        if (bluetoothAdapter == null) return false
        if (!bluetoothAdapter.isEnabled) {
            listener?.onError("请先开启手机蓝牙")
            return false
        }

        // Already initialized and registered
        if (profileProxyConnected && appRegistered) {
            if (connectedDevice != null) {
                mainHandler.post { listener?.onConnected(connectedDevice!!) }
            } else {
                mainHandler.post { listener?.onAppRegistered() }
                // Try to reconnect to last device
                autoReconnectLastDevice()
            }
            return true
        }

        // Profile proxy lost — re-acquire
        return bluetoothAdapter.getProfileProxy(context, serviceListener, BluetoothProfile.HID_DEVICE)
    }

    fun connectToDevice(device: BluetoothDevice) {
        val hid = hidDevice
        if (hid == null || !appRegistered) {
            listener?.onStatusUpdate("正在等待蓝牙键鼠服务就绪...")
            pendingDevice = device
            if (!profileProxyConnected) {
                init()
            }
            return
        }

        val currentState = hid.getConnectionState(device)
        if (currentState == BluetoothProfile.STATE_CONNECTED) {
            connectedDevice = device
            listener?.onConnected(device)
            return
        }

        // Cancel any previous pending error
        pendingErrorRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingErrorRunnable = null

        val deviceAddr = device.address

        // If connect() previously failed for this device, don't call it again —
        // Android shows a system "Can't connect" toast each time. Just wait
        // for the PC to connect to us.
        if (deviceAddr in connectFailedDevices) {
            listener?.onStatusUpdate("正在等待 ${device.name ?: device.address} 连接...")
            return
        }

        listener?.onStatusUpdate("正在连接 ${device.name ?: device.address}...")
        val result = hid.connect(device)

        if (!result) {
            connectFailedDevices.add(deviceAddr)
            // Don't show an error immediately — the PC often connects on its own.
            // Just show a waiting message.
            listener?.onStatusUpdate("正在等待 ${device.name ?: device.address} 连接...")
            // After 8 seconds, if still not connected, offer help
            val errorRunnable = Runnable {
                if (connectedDevice == null) {
                    listener?.onError(
                        "仍在等待设备连接，请按以下步骤重试：\n" +
                        "1. 打开平板或电脑的系统蓝牙设置\n" +
                        "2. 将本手机取消配对 / 忽略设备\n" +
                        "3. 点击下方「开启蓝牙可被发现」\n" +
                        "4. 在平板或电脑蓝牙列表中重新搜索并点击本手机配对连接"
                    )
                }
                pendingErrorRunnable = null
            }
            pendingErrorRunnable = errorRunnable
            mainHandler.postDelayed(errorRunnable, 8000)
        }
    }

    fun getDiscoverableIntent(durationSeconds: Int = 300): Intent {
        return Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, durationSeconds)
        }
    }

    private fun autoReconnectLastDevice() {
        val lastAddr = prefs.getString(PREF_LAST_DEVICE, null) ?: return
        val device = pairedDevices.firstOrNull { it.address == lastAddr } ?: return
        Log.d(TAG, "Auto-reconnecting to ${device.name} ($lastAddr)")
        connectToDevice(device)
    }

    fun disconnect() {
        val device = connectedDevice ?: return
        hidDevice?.disconnect(device)
    }

    // --- Idle wake-up ---

    /**
     * After idle, BT link enters sniff mode causing the first report to be delayed.
     * Send a no-op report to wake the link before real input.
     */
    private fun wakeIfIdle() {
        val now = System.currentTimeMillis()
        if (now - lastSendTimeMs > idleThresholdMs) {
            val device = connectedDevice ?: return
            // Send empty mouse report to wake BT link
            hidDevice?.sendReport(device, 2, byteArrayOf(currentButtons.toByte(), 0, 0, 0))
        }
        lastSendTimeMs = now
    }

    // --- Mouse input ---

    fun sendMouseMove(dx: Int, dy: Int) {
        if (connectedDevice == null) return
        accumDx.addAndGet(dx)
        accumDy.addAndGet(dy)
        scheduleMouseSend()
    }

    private fun scheduleMouseSend() {
        if (mouseSendScheduled) return
        mouseSendScheduled = true
        sendHandler.postDelayed(mouseFlushRunnable, MOUSE_REPORT_INTERVAL_MS)
    }

    private val mouseFlushRunnable = Runnable {
        mouseSendScheduled = false
        val totalDx = accumDx.get()
        val totalDy = accumDy.get()
        if (totalDx != 0 || totalDy != 0) {
            // Preserve remainder above ±127 across consecutive 8ms frames so fast flicks never lose distance!
            val stepDx = totalDx.coerceIn(-127, 127)
            val stepDy = totalDy.coerceIn(-127, 127)
            accumDx.addAndGet(-stepDx)
            accumDy.addAndGet(-stepDy)
            wakeIfIdle()
            sendMouseReportNow(currentButtons, stepDx, stepDy, 0)
            if (accumDx.get() != 0 || accumDy.get() != 0) {
                scheduleMouseSend()
            }
        }
    }

    private fun sendMouseReportNow(buttons: Int, dx: Int, dy: Int, wheel: Int) {
        val device = connectedDevice ?: return
        val report = byteArrayOf(
            buttons.toByte(),
            clampByte(dx),
            clampByte(dy),
            clampByte(wheel)
        )
        hidDevice?.sendReport(device, 2, report)
        lastSendTimeMs = System.currentTimeMillis()
    }

    fun sendMouseClick(button: Int) {
        val device = connectedDevice ?: return
        sendHandler.post {
            wakeIfIdle()
            val dx = accumDx.getAndSet(0)
            val dy = accumDy.getAndSet(0)
            if (dx != 0 || dy != 0) {
                sendMouseReportNow(currentButtons, dx, dy, 0)
            }
            val btnMask = currentButtons or button
            hidDevice?.sendReport(device, 2, byteArrayOf(btnMask.toByte(), 0, 0, 0))
            try { Thread.sleep(50) } catch (_: InterruptedException) {}
            hidDevice?.sendReport(device, 2, byteArrayOf(currentButtons.toByte(), 0, 0, 0))
            lastSendTimeMs = System.currentTimeMillis()
        }
    }

    fun sendMouseButton(button: Int, pressed: Boolean) {
        currentButtons = if (pressed) {
            currentButtons or button
        } else {
            currentButtons and button.inv()
        }
        sendHandler.post {
            wakeIfIdle()
            val dx = accumDx.getAndSet(0)
            val dy = accumDy.getAndSet(0)
            sendMouseReportNow(currentButtons, dx, dy, 0)
        }
    }

    fun sendScroll(amount: Int) {
        sendHandler.post {
            wakeIfIdle()
            sendMouseReportNow(currentButtons, 0, 0, amount)
        }
    }

    // --- Keyboard input ---

    fun sendKeyPress(modifier: Int, keyCode: Int) {
        val device = connectedDevice ?: return
        sendHandler.post {
            wakeIfIdle()
            hidDevice?.sendReport(device, 1,
                byteArrayOf(modifier.toByte(), 0, keyCode.toByte(), 0, 0, 0, 0, 0))
            try { Thread.sleep(50) } catch (_: InterruptedException) {}
            hidDevice?.sendReport(device, 1, byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0))
            lastSendTimeMs = System.currentTimeMillis()
        }
    }

    fun sendKeyDown(modifier: Int, keyCode: Int) {
        val device = connectedDevice ?: return
        sendHandler.post {
            wakeIfIdle()
            hidDevice?.sendReport(device, 1,
                byteArrayOf(modifier.toByte(), 0, keyCode.toByte(), 0, 0, 0, 0, 0))
            lastSendTimeMs = System.currentTimeMillis()
        }
    }

    fun sendKeyUp() {
        val device = connectedDevice ?: return
        sendHandler.post {
            hidDevice?.sendReport(device, 1, byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0))
            lastSendTimeMs = System.currentTimeMillis()
        }
    }

    // --- Universal Tablet Navigation (Consumer Control + Smooth Alt-Tab App Switcher) ---

    @Volatile
    private var appSwitchAltHeld = false

    fun sendSystemBack() {
        // Primary: HID Consumer AC Back (0x0224) — native Back on Android & HarmonyOS tablets
        // Fallback (if old pairing hasn't refreshed Report ID 3 yet): Escape (0x29)
        sendConsumerKey(CONSUMER_BACK, fallbackMod = 0, fallbackKey = 0x29)
    }

    fun sendSystemHome() {
        // Primary: HID Consumer AC Home (0x0223) — native Home on Android & HarmonyOS tablets (unaffected by UU Remote Mode!)
        // Fallback: Left GUI + D (0x08 + 0x07)
        sendConsumerKey(CONSUMER_HOME, fallbackMod = 0x08, fallbackKey = 0x07)
    }

    fun sendConsumerKey(usage: Int, fallbackMod: Int = 0, fallbackKey: Int = 0) {
        val device = connectedDevice ?: return
        sendHandler.post {
            wakeIfIdle()
            val lo = (usage and 0xFF).toByte()
            val hi = ((usage shr 8) and 0xFF).toByte()
            val sent = hidDevice?.sendReport(device, 3, byteArrayOf(lo, hi)) == true
            if (sent) {
                try { Thread.sleep(45) } catch (_: InterruptedException) {}
                hidDevice?.sendReport(device, 3, byteArrayOf(0, 0))
            } else if (fallbackKey != 0 || fallbackMod != 0) {
                hidDevice?.sendReport(device, 1,
                    byteArrayOf(fallbackMod.toByte(), 0, fallbackKey.toByte(), 0, 0, 0, 0, 0))
                try { Thread.sleep(45) } catch (_: InterruptedException) {}
                hidDevice?.sendReport(device, 1, byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0))
            }
            lastSendTimeMs = System.currentTimeMillis()
        }
    }

    /**
     * Steps through Recent Apps on Android & HarmonyOS tablets during a 2-finger horizontal glide:
     * keeps Left Alt held across the swipe, pulses Tab (or Shift+Tab) per step, and commits on finger lift.
     */
    fun sendAppSwitchStep(reverse: Boolean) {
        val device = connectedDevice ?: return
        sendHandler.post {
            wakeIfIdle()
            // Always open switcher on the immediately previous app on the first step
            val useShift = appSwitchAltHeld && reverse
            appSwitchAltHeld = true
            val pressMod = if (useShift) (0x04 or 0x02) else 0x04 // MOD_LALT (0x04) | MOD_LSHIFT (0x02)
            hidDevice?.sendReport(device, 1,
                byteArrayOf(pressMod.toByte(), 0, 0x2B, 0, 0, 0, 0, 0)) // 0x2B = KEY_TAB
            try { Thread.sleep(36) } catch (_: InterruptedException) {}
            // Release Tab while keeping Alt held
            hidDevice?.sendReport(device, 1,
                byteArrayOf(0x04, 0, 0, 0, 0, 0, 0, 0))
            lastSendTimeMs = System.currentTimeMillis()
        }
    }

    fun finishAppSwitch() {
        if (!appSwitchAltHeld) return
        appSwitchAltHeld = false
        val device = connectedDevice ?: return
        sendHandler.post {
            hidDevice?.sendReport(device, 1, byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0))
            lastSendTimeMs = System.currentTimeMillis()
        }
    }

    @Volatile
    private var flingInProgress = false

    /**
     * Simulates a crisp, natural 88ms high-velocity horizontal finger swipe-and-release fling
     * on Android & HarmonyOS tablet Home Screens (and horizontal pagers/photo albums).
     *
     * @param fingerMovesLeft true = drag page LEFT (reveals RIGHT desktop page);
     *                        false = drag page RIGHT (reveals LEFT desktop page).
     */
    fun sendSwipeFling(fingerMovesLeft: Boolean) {
        val device = connectedDevice ?: return
        if (flingInProgress) return
        flingInProgress = true

        sendHandler.post {
            try {
                wakeIfIdle()
                // Clear any pending mouse delta
                accumDx.set(0)
                accumDy.set(0)

                // Ensure any previous button state is cleanly released first
                if (currentButtons != 0) {
                    currentButtons = 0
                    hidDevice?.sendReport(device, 2, byteArrayOf(0, 0, 0, 0))
                    try { Thread.sleep(10) } catch (_: InterruptedException) {}
                }

                val dirSign = if (fingerMovesLeft) -1 else 1
                val prepPush = (-dirSign * 120).toByte()
                val prepStepBack = (dirSign * 80).toByte()

                // 1. Runway pre-positioning (buttons = 0):
                //    Guarantees >= 920px of unobstructed swipe runway (never hits screen wall)
                //    AND starts >= 160px inside screen border (never triggers 40px system Edge-Back gesture!)
                repeat(9) {
                    hidDevice?.sendReport(device, 2, byteArrayOf(0, prepPush, 0, 0))
                    try { Thread.sleep(3) } catch (_: InterruptedException) {}
                }
                repeat(2) {
                    hidDevice?.sendReport(device, 2, byteArrayOf(0, prepStepBack, 0, 0))
                    try { Thread.sleep(3) } catch (_: InterruptedException) {}
                }
                try { Thread.sleep(10) } catch (_: InterruptedException) {}

                // 2. High-velocity 10-frame accelerated drag (815px in 80ms ≈ 10,180 px/s):
                //    Crosses touchSlop (24px) in the very first 8ms frame (canceling any app icon tap/long-press),
                //    feeds 10 clean samples to Android/HarmonyOS VelocityTracker, and releases at peak speed!
                hidDevice?.sendReport(device, 2, byteArrayOf(1, 0, 0, 0))
                val steps = intArrayOf(45, 70, 85, 92, 95, 95, 92, 88, 80, 73)
                for (s in steps) {
                    try { Thread.sleep(8) } catch (_: InterruptedException) {}
                    val stepByte = (dirSign * s).toByte()
                    hidDevice?.sendReport(device, 2, byteArrayOf(1, stepByte, 0, 0))
                }

                // 3. Immediate release right at peak velocity -> commits ViewPager / Swiper page turn!
                try { Thread.sleep(6) } catch (_: InterruptedException) {}
                hidDevice?.sendReport(device, 2, byteArrayOf(0, 0, 0, 0))

                // 4. Wait briefly for page fling animation to lock in, then gently recenter cursor
                try { Thread.sleep(42) } catch (_: InterruptedException) {}
                val recenterByte = (-dirSign * 55).toByte()
                repeat(2) {
                    hidDevice?.sendReport(device, 2, byteArrayOf(0, recenterByte, 0, 0))
                    try { Thread.sleep(4) } catch (_: InterruptedException) {}
                }

                lastSendTimeMs = System.currentTimeMillis()
            } finally {
                flingInProgress = false
            }
        }
    }

    // Don't destroy on activity lifecycle — only on explicit app kill
    fun destroy() {
        disconnect()
        hidDevice?.unregisterApp()
        appRegistered = false
        bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice)
        profileProxyConnected = false
        hidDevice = null
        sendThread.quitSafely()
        instance = null
    }

    private fun clampByte(value: Int): Byte {
        return value.coerceIn(-127, 127).toByte()
    }
}
