package com.example.remoteinput.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.example.remoteinput.R
import com.example.remoteinput.settings.AppTheme
import kotlin.math.abs

class ScrollWheelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface WheelListener {
        fun onWheelScroll(steps: Int)
    }

    var listener: WheelListener? = null
    var naturalScroll: Boolean = false
    var hapticEnabled: Boolean = true
    var scrollSpeedMultiplier: Float = 1.0f

    private val density = resources.displayMetrics.density
    private val cornerRadius = 10f * density
    private val bounds = RectF()

    private var lastY = 0f
    private var accumDy = 0f
    private var visualOffsetPx = 0f
    private var isDragging = false

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.key_bg)
        style = Paint.Style.FILL
    }

    private val activeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.key_pressed)
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.trackpad_border)
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
    }

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        strokeCap = Paint.Cap.ROUND
    }

    private val accentTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.accent)
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = Paint.Cap.ROUND
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        textSize = 10f * density
        textAlign = Paint.Align.CENTER
    }

    fun applyTheme(theme: AppTheme) {
        bgPaint.color = theme.keyBg
        activeBgPaint.color = theme.keyPressed
        borderPaint.color = theme.trackpadBorder
        tickPaint.color = Color.argb(110, Color.red(theme.textSecondary), Color.green(theme.textSecondary), Color.blue(theme.textSecondary))
        accentTickPaint.color = theme.accent
        textPaint.color = theme.textSecondary
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val pad = 1f * density
        bounds.set(pad, pad, width - pad, height - pad)
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, if (isDragging) activeBgPaint else bgPaint)
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, borderPaint)

        // Top and bottom small arrows
        val cx = width / 2f
        val topY = 15f * density
        val botY = height - 8f * density
        canvas.drawText("▲", cx, topY, textPaint)
        canvas.drawText("▼", cx, botY, textPaint)

        // Draw moving scroll wheel ribs in the middle section
        val trackTop = 22f * density
        val trackBottom = height - 22f * density
        if (trackBottom <= trackTop) return

        val spacing = 11f * density
        val modOffset = ((visualOffsetPx % spacing) + spacing) % spacing
        var y = trackTop + modOffset
        val lineHalfW = (width * 0.28f).coerceAtLeast(4f * density)

        var idx = 0
        while (y < trackBottom) {
            val paint = if (isDragging && idx % 3 == 0) accentTickPaint else tickPaint
            canvas.drawLine(cx - lineHalfW, y, cx + lineHalfW, y, paint)
            y += spacing
            idx++
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastY = event.y
                accumDy = 0f
                isDragging = true
                if (hapticEnabled) {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dy = event.y - lastY
                lastY = event.y
                visualOffsetPx += dy
                accumDy += dy

                // Step threshold in pixels (~14dp per wheel notch, scaled by scrollSpeedMultiplier)
                val stepPx = (14f * density) / scrollSpeedMultiplier.coerceIn(0.4f, 3.0f)
                val rawSteps = (accumDy / stepPx).toInt()
                if (rawSteps != 0) {
                    accumDy -= rawSteps * stepPx
                    // Standard wheel: drag finger DOWN -> page scrolls DOWN (negative HID wheel value)
                    // Natural scroll: drag finger DOWN -> page moves DOWN (positive HID wheel value)
                    val outSteps = if (naturalScroll) rawSteps else -rawSteps
                    listener?.onWheelScroll(outSteps)
                    if (hapticEnabled) {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                accumDy = 0f
                invalidate()
                return true
            }
        }
        return true
    }
}
