package com.example.remoteinput.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.example.remoteinput.R
import com.example.remoteinput.settings.AppTheme
import kotlin.math.abs

class TrackpadView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface TrackpadListener {
        fun onMove(dx: Int, dy: Int)
        fun onTap()
        fun onTwoFingerTap()
        fun onScroll(amount: Int)
    }

    var listener: TrackpadListener? = null
    var sensitivity: Float = 1.4f
    // true = Mac Natural Scrolling (two fingers swipe UP -> content moves UP / views below; swipe DOWN -> content moves DOWN)
    var naturalScroll: Boolean = true
    var isLeftLocked: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private var lastX = 0f
    private var lastY = 0f
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchStartTime = 0L
    private var isMoving = false
    private var pointerCount = 0
    private var lastScrollY = 0f
    private var wasTwoFinger = false

    private val density = resources.displayMetrics.density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.trackpad_bg)
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.trackpad_border)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val lockedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.accent)
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        textSize = 14f * density
        textAlign = Paint.Align.CENTER
    }

    private val lockedLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.accent)
        textSize = 13f * density
        textAlign = Paint.Align.CENTER
    }

    private val trackpadLabel: String = context.getString(R.string.trackpad_label)
    private val lockedLabel: String = context.getString(R.string.trackpad_locked_label)

    fun applyTheme(theme: AppTheme) {
        bgPaint.color = theme.trackpadBg
        borderPaint.color = theme.trackpadBorder
        lockedBorderPaint.color = theme.accent
        labelPaint.color = theme.textSecondary
        lockedLabelPaint.color = theme.accent
        invalidate()
    }

    private val bounds = RectF()
    private val cornerRadius = 12f * density

    override fun onDraw(canvas: Canvas) {
        val pad = if (isLeftLocked) 1.5f * density else 0f
        bounds.set(pad, pad, width.toFloat() - pad, height.toFloat() - pad)
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(
            bounds,
            cornerRadius,
            cornerRadius,
            if (isLeftLocked) lockedBorderPaint else borderPaint
        )

        if (isLeftLocked) {
            canvas.drawText(lockedLabel, width / 2f, height / 2f + lockedLabelPaint.textSize / 3f, lockedLabelPaint)
        } else if (!isMoving) {
            canvas.drawText(trackpadLabel, width / 2f, height / 2f + labelPaint.textSize / 3f, labelPaint)
        }
    }

    private fun twoFingerCenterY(event: MotionEvent): Float {
        return if (event.pointerCount >= 2) {
            (event.getY(0) + event.getY(1)) * 0.5f
        } else {
            event.y
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        pointerCount = event.pointerCount

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = event.x
                lastY = event.y
                touchStartX = event.x
                touchStartY = event.y
                touchStartTime = System.currentTimeMillis()
                isMoving = false
                wasTwoFinger = false
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                wasTwoFinger = true
                if (event.pointerCount >= 2) {
                    lastScrollY = twoFingerCenterY(event)
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (pointerCount == 1 && !wasTwoFinger) {
                    val dx = ((event.x - lastX) * sensitivity).toInt()
                    val dy = ((event.y - lastY) * sensitivity).toInt()
                    if (dx != 0 || dy != 0) {
                        isMoving = true
                        listener?.onMove(dx, dy)
                    }
                    lastX = event.x
                    lastY = event.y
                } else if (pointerCount >= 2) {
                    val currentCenterY = twoFingerCenterY(event)
                    val scrollDy = currentCenterY - lastScrollY
                    val rawTicks = (scrollDy * 0.15f).toInt()
                    // Mac Natural Scroll: swipe fingers UP (scrollDy < 0) -> negative wheel (scroll page down)
                    // Traditional Scroll: swipe fingers UP (scrollDy < 0) -> positive wheel (scroll page up)
                    val scrollAmount = if (naturalScroll) rawTicks else -rawTicks
                    if (scrollAmount != 0) {
                        isMoving = true
                        listener?.onScroll(scrollAmount)
                        lastScrollY = currentCenterY
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                val elapsed = System.currentTimeMillis() - touchStartTime
                val distX = abs(event.x - touchStartX)
                val distY = abs(event.y - touchStartY)
                val tapThreshold = 15f

                if (!isLeftLocked && elapsed < 250 && distX < tapThreshold && distY < tapThreshold) {
                    if (wasTwoFinger) {
                        listener?.onTwoFingerTap()
                    } else {
                        listener?.onTap()
                    }
                }

                isMoving = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
