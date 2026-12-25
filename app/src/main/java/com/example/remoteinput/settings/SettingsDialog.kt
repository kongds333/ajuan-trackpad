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
    private val onTrackpadPositionChanged: (Boolean) -> Unit,
    private val onOrientationChanged: (Boolean) -> Unit,
    private val onUuModeChanged: (Boolean) -> Unit,
    private val onSensitivityChanged: (Float) -> Unit,
    private val onNaturalScrollChanged: (Boolean) -> Unit,
    private val onHapticChanged: (Boolean) -> Unit,
    private val onKeepScreenOnChanged: (Boolean) -> Unit
) : Dialog(context) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val theme = settings.currentTheme

        val outerBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor(theme.surface)
        }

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
            text = "设置"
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

        // --- Mac & Trackpad section ---
        container.addView(makeSectionLabel("MAC 键盘与触控板", theme))

        container.addView(makeToggleRow(
            "UU 远程模式（⌘ 发送右 Ctrl）",
            "连鸿蒙平板用 UU 远程控 Mac 请开启（防平板拦截 ⌘）；蓝牙直连 Mac 时请关闭以发送原生 ⌘",
            settings.uuRemoteCmdMode,
            theme
        ) { checked ->
            settings.uuRemoteCmdMode = checked
            onUuModeChanged(checked)
        })

        // Pointer sensitivity slider (0.4x .. 3.0x)
        val sensTitle = TextView(context).apply {
            text = String.format(Locale.US, "鼠标移动灵敏度：%.1fx", settings.pointerSensitivity)
            textSize = 14f
            setTextColor(theme.keyText)
            setPadding(0, dp(6), 0, dp(2))
        }
        container.addView(sensTitle)

        val seekBar = SeekBar(context).apply {
            max = 26 // 0 -> 0.4x, 26 -> 3.0x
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
        container.addView(seekBar)

        container.addView(makeToggleRow(
            "反转双指滚动方向",
            "切换双指上下滑动时的滚轮滚动方向（适配 Mac 自然滚动）",
            settings.naturalScroll,
            theme
        ) { checked ->
            settings.naturalScroll = checked
            onNaturalScrollChanged(checked)
        })

        container.addView(makeDivider())

        // --- Layout & Feedback section ---
        container.addView(makeSectionLabel("界面与操作体验", theme))

        container.addView(makeToggleRow(
            "触控板放在左侧（横屏）",
            "开启为左触控板 + 右键盘；关闭为左键盘 + 右触控板",
            settings.trackpadOnLeft,
            theme
        ) { checked ->
            settings.trackpadOnLeft = checked
            onTrackpadPositionChanged(checked)
        })

        container.addView(makeToggleRow(
            "竖屏纯触控板模式",
            "切换为竖屏大触控板（可调出手机系统输入法）",
            isPortrait,
            theme
        ) { checked ->
            onOrientationChanged(checked)
        })

        container.addView(makeToggleRow(
            "按键震动反馈",
            "点击虚拟键盘与鼠标左右键时提供轻微马达震动",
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

        // --- Theme section ---
        container.addView(makeSectionLabel("主题配色", theme))

        val themeScroll = HorizontalScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            isHorizontalScrollBarEnabled = false
            setPadding(0, dp(4), 0, dp(4))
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
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))

                val bg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(8).toFloat()
                    setColor(t.background)
                    if (isSelected) {
                        setStroke(dp(3), t.accent)
                    } else {
                        setStroke(dp(1), t.trackpadBorder)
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

        container.addView(makeDivider())

        // Close button
        container.addView(makeButton("关闭", theme.textSecondary) {
            dismiss()
        })

        scrollView.addView(container)
        setContentView(scrollView)

        window?.apply {
            setLayout(
                (context.resources.displayMetrics.widthPixels * 0.82).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            setBackgroundDrawableResource(android.R.color.transparent)
            setDimAmount(0.6f)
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
            setBackgroundColor(Color.argb(40, 255, 255, 255))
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
