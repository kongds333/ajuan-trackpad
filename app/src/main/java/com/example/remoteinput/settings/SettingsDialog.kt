package com.example.remoteinput.settings

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*
import com.example.remoteinput.ui.FrostedGlassDrawable
import com.example.remoteinput.ui.LiquidGlassKit
import java.util.Locale

class SettingsDialog(
    context: Context,
    private val settings: SettingsManager,
    private val isConnected: Boolean,
    private val isPortrait: Boolean,
    private val onConnect: () -> Unit,
    private val onDisconnect: () -> Unit,
    private val onMakeDiscoverable: () -> Unit,
    private val onThemeChanged: (AppTheme) -> Unit,
    private val onGlowIntensityChanged: (Float) -> Unit,
    private val onTrackpadPositionChanged: (Boolean) -> Unit,
    private val onDefaultLandscapeChanged: (Boolean) -> Unit,
    private val onOrientationChanged: (Boolean) -> Unit,
    private val onUuModeChanged: (Boolean) -> Unit,
    private val onNaturalScrollChanged: (Boolean) -> Unit,
    private val onSensitivityChanged: (Float) -> Unit,
    private val onHapticChanged: (Boolean) -> Unit,
    private val onKeepScreenOnChanged: (Boolean) -> Unit
) : Dialog(context) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val theme = settings.currentTheme
        val density = context.resources.displayMetrics.density

        val outerBg = FrostedGlassDrawable(
            theme = theme,
            cornerRadiusPx = 18f * density,
            density = density,
            state = FrostedGlassDrawable.GlassState.DIALOG_PANEL
        )

        val scrollView = ScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(20), dp(16), dp(20), dp(16))
            background = outerBg
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Title
        container.addView(TextView(context).apply {
            text = "阿卷触控板 · 设置"
            textSize = 18f
            setTextColor(theme.keyText)
            setPadding(0, 0, 0, dp(10))
            gravity = Gravity.CENTER
        })

        // --- Connection section ---
        container.addView(makeSectionLabel("蓝牙连接", theme))

        if (isConnected) {
            container.addView(makeButton("断开当前设备", theme.accent) {
                onDisconnect()
                dismiss()
            })
        } else {
            container.addView(makeButton("选择已配对设备连接", theme.accent) {
                onConnect()
                dismiss()
            })
        }

        container.addView(makeButton("开启蓝牙可被发现（配对新设备）", theme.textSecondary) {
            onMakeDiscoverable()
            dismiss()
        })

        container.addView(makeDivider())

        // --- Theme & Liquid Glass Glow section ---
        container.addView(makeSectionLabel("液态磨砂玻璃与底部光晕", theme))

        val themeScroll = HorizontalScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            isHorizontalScrollBarEnabled = false
            setPadding(0, dp(4), 0, dp(6))
        }

        val themeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        for (t in AppTheme.ALL_THEMES) {
            val isSelected = t.name == settings.themeName

            val item = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = dp(12)
                }
            }

            val swatch = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))

                val bg = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        t.background,
                        LiquidGlassKit.blend(t.background, t.glowColor, 0.55f)
                    )
                ).apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(10).toFloat()
                    if (isSelected) {
                        setStroke(dp(2), t.accent)
                    } else {
                        setStroke(dp(1), LiquidGlassKit.withAlpha(Color.WHITE, 55))
                    }
                }
                background = bg

                addView(FrameLayout(context).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(14), dp(14)).apply {
                        gravity = Gravity.CENTER
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(t.accent)
                    }
                })

                setOnClickListener {
                    settings.themeName = t.name
                    onThemeChanged(t)
                    dismiss()
                }
            }

            item.addView(swatch)
            item.addView(TextView(context).apply {
                text = t.displayName
                textSize = 11f
                setTextColor(if (isSelected) theme.accent else theme.textSecondary)
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, 0)
            })

            themeRow.addView(item)
        }

        themeScroll.addView(themeRow)
        container.addView(themeScroll)

        // Bottom ambient glow intensity slider (0% .. 100%, where 58% is subtle ethereal default)
        fun formatGlowLabel(v: Float): String {
            val pct = (v * 100f).toInt()
            val desc = when {
                pct == 0 -> "关闭"
                pct <= 40 -> "极微弱"
                pct <= 70 -> "似有若无（推荐）"
                else -> "明亮氛围"
            }
            return "底部朝上暗蓝光晕：$pct% · $desc"
        }

        val glowTitle = TextView(context).apply {
            text = formatGlowLabel(settings.underGlowIntensity)
            textSize = 13.5f
            setTextColor(theme.keyText)
            setPadding(0, dp(6), 0, dp(2))
        }
        container.addView(glowTitle)

        val glowSeekBar = SeekBar(context).apply {
            max = 110
            progress = (settings.underGlowIntensity * 100f).toInt().coerceIn(0, 110)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val value = p / 100f
                    settings.underGlowIntensity = value
                    glowTitle.text = formatGlowLabel(value)
                    onGlowIntensityChanged(value)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        container.addView(glowSeekBar)

        container.addView(makeDivider())

        // --- Mac & Trackpad section ---
        container.addView(makeSectionLabel("MAC 快捷键与触控操作", theme))

        container.addView(makeToggleRow(
            "UU 远程模式（⌘ 与全选/复制/粘贴发右 Ctrl）",
            "连鸿蒙平板用 UU 远程控 Mac 请开启（防拦截）；蓝牙直连 Mac 请关闭以发送原生 ⌘",
            settings.uuRemoteCmdMode,
            theme
        ) { checked ->
            settings.uuRemoteCmdMode = checked
            onUuModeChanged(checked)
        })

        container.addView(makeToggleRow(
            "Mac 自然滑动（双指滑屏方向）",
            "开启后与 Mac 触控板一致（双指上推页面上移）；关闭则为传统 Windows 滚轮方向",
            settings.naturalScroll,
            theme
        ) { checked ->
            settings.naturalScroll = checked
            onNaturalScrollChanged(checked)
        })

        // Pointer sensitivity slider (0.4x .. 3.0x)
        val sensTitle = TextView(context).apply {
            text = String.format(Locale.US, "鼠标移动灵敏度：%.1fx", settings.pointerSensitivity)
            textSize = 14f
            setTextColor(theme.keyText)
            setPadding(0, dp(6), 0, dp(2))
        }
        container.addView(sensTitle)

        val sensSeekBar = SeekBar(context).apply {
            max = 26
            progress = ((settings.pointerSensitivity - 0.4f) * 10f).toInt().coerceIn(0, 26)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val value = 0.4f + p * 0.1f
                    sensTitle.text = String.format(Locale.US, "鼠标移动灵敏度：%.1fx", value)
                    settings.pointerSensitivity = value
                    onSensitivityChanged(value)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        container.addView(sensSeekBar)

        // Bottom Up/Down arrow long-press repeat speed slider
        fun formatRepeatLabel(intervalMs: Long): String {
            val cps = (1000f / intervalMs).toInt()
            return "底部「▲/▼」键长按翻页速度：每秒约 ${cps} 次"
        }

        val repeatTitle = TextView(context).apply {
            text = formatRepeatLabel(settings.arrowRepeatIntervalMs)
            textSize = 14f
            setTextColor(theme.keyText)
            setPadding(0, dp(8), 0, dp(2))
        }
        container.addView(repeatTitle)

        val repeatSeekBar = SeekBar(context).apply {
            max = 18
            progress = ((125L - settings.arrowRepeatIntervalMs) / 5L).toInt().coerceIn(0, 18)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val interval = (125L - p * 5L).coerceIn(35L, 125L)
                    settings.arrowRepeatIntervalMs = interval
                    repeatTitle.text = formatRepeatLabel(interval)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        container.addView(repeatSeekBar)

        container.addView(makeDivider())

        // --- Layout & Orientation section ---
        container.addView(makeSectionLabel("屏幕方向与界面布局", theme))

        container.addView(makeToggleRow(
            "启动默认进入横屏",
            "打开软件时自动强制锁定横屏模式（无需关闭手机系统方向锁定）",
            settings.defaultLandscape,
            theme
        ) { checked ->
            settings.defaultLandscape = checked
            onDefaultLandscapeChanged(checked)
        })

        container.addView(makeToggleRow(
            "当前切换为竖屏模式",
            "临时切换为竖屏大触控板（可调出手机系统输入法）",
            isPortrait,
            theme
        ) { checked ->
            onOrientationChanged(checked)
        })

        container.addView(makeToggleRow(
            "触控板放在左侧（横屏分屏）",
            "开启为左触控板 + 右键盘；关闭为左键盘 + 右触控板",
            settings.trackpadOnLeft,
            theme
        ) { checked ->
            settings.trackpadOnLeft = checked
            onTrackpadPositionChanged(checked)
        })

        container.addView(makeToggleRow(
            "按键震动反馈",
            "点击磨砂玻璃按键、快捷键与底部控制栏时提供细腻震动",
            settings.hapticEnabled,
            theme
        ) { checked ->
            settings.hapticEnabled = checked
            onHapticChanged(checked)
        })

        container.addView(makeToggleRow(
            "保持屏幕常亮",
            "软件在前台运行时防止手机自动息屏锁屏",
            settings.keepScreenOn,
            theme
        ) { checked ->
            settings.keepScreenOn = checked
            onKeepScreenOnChanged(checked)
        })

        container.addView(makeDivider())

        // Close button
        container.addView(makeButton("关闭", theme.textSecondary) {
            dismiss()
        })

        scrollView.addView(container)
        setContentView(scrollView)

        window?.apply {
            setLayout(
                (context.resources.displayMetrics.widthPixels * 0.84).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            setBackgroundDrawableResource(android.R.color.transparent)
            setDimAmount(0.68f)
        }
    }

    private fun dp(value: Int): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }

    private fun makeSectionLabel(text: String, theme: AppTheme): TextView {
        return TextView(context).apply {
            this.text = text
            textSize = 12f
            setTextColor(theme.accent)
            setPadding(0, dp(6), 0, dp(4))
        }
    }

    private fun makeDivider(): android.view.View {
        return android.view.View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(6)
            }
            setBackgroundColor(Color.argb(34, 210, 230, 255))
        }
    }

    private fun makeButton(text: String, color: Int, onClick: () -> Unit): Button {
        return Button(context).apply {
            this.text = text
            textSize = 14f
            isAllCaps = false
            setTextColor(color)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2)
                bottomMargin = dp(2)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun makeToggleRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        theme: AppTheme,
        onChanged: (Boolean) -> Unit
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setPadding(0, dp(6), 0, dp(6))
            gravity = Gravity.CENTER_VERTICAL

            val textContainer = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(0, 0, dp(8), 0)
            }

            textContainer.addView(TextView(context).apply {
                text = title
                textSize = 14f
                setTextColor(theme.keyText)
            })

            textContainer.addView(TextView(context).apply {
                text = subtitle
                textSize = 11f
                setTextColor(theme.textSecondary)
                setPadding(0, dp(2), 0, 0)
            })

            addView(textContainer)

            addView(Switch(context).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, isChecked -> onChanged(isChecked) }
            })
        }
    }
}
