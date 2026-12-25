package com.example.remoteinput.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.example.remoteinput.R
import com.example.remoteinput.settings.AppTheme
import kotlin.math.abs
import kotlin.math.hypot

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
        fun onDragStateChanged(dragging: Boolean)
    }

    var listener: TrackpadListener? = null
    var sensitivity: Float = 1.4f
    var naturalScroll: Boolean = false
    var hapticEnabled: Boolean = true
    var scrollSpeedMultiplier: Float = 1.0f
    // Double-tap-and-drag (Mac three-finger/double-tap drag style)
    var doubleTapDragEnabled: Boolean = true

    private val density = resources.displayMetrics.density

    private var lastX = 0f
    private var lastY = 0f
    private var moveRemainX = 0f
    private var moveRemainY = 0f

    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchStartTime = 0L
    private var isMoving = false
    private var wasTwoFinger = false
    private var twoFingerMoved = false

    // Two-finger scroll accumulator (fixes original bug where fractional scrollDy was discarded!)
    private var lastTwoFingerCenterY = 0f
    private var scrollAccumPx = 0f

    // Double-tap-and-drag tracking
    private var lastSingleTapTime = 0L
    private var lastSingleTapX = 0f
    private var lastSingleTapY = 0f
    private var isDoubleTapDragging = false

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.trackpad_bg)
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.trackpad_border)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        textSize = 13f * density
        textAlign = Paint.Align.CENTER
    }

    private val subHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        alpha = 150
        textSize = 10f * density
        textAlign = Paint.Align.CENTER
    }

    private val trackpadLabel: String = context.getString(R.string.trackpad_label)

    fun applyTheme(theme: AppTheme) {
        bgPaint.color = theme.trackpadBg
        borderPaint.color = theme.trackpadBorder
        labelPaint.color = theme.textSecondary
        subHintPaint.color = theme.textSecondary
        subHintPaint.alpha = 140
        invalidate()
    }

    private val bounds = RectF()
    private val cornerRadius = 12f * density

    override fun onDraw(canvas: Canvas) {
        bounds.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, borderPaint)

        if (!isMoving && !isDoubleTapDragging) {
            val cy = height / 2f
            canvas.drawText(trackpadLabel, width / 2f, cy - 2f * density, labelPaint)
            canvas.drawText("单指移动/轻点 · 双指右键/滑屏", width / 2f, cy + 16f * density, subHintPaint)
        } else if (isDoubleTapDragging) {
            canvas.drawText("拖拽锁定中...", width / 2f, height / 2f + labelPaint.textSize / 3f, labelPaint)
        }
    }

    private fun twoFingerAvgY(event: MotionEvent): Float {
        return if (event.pointerCount >= 2) {
            (event.getY(0) + event.getY(1)) * 0.5f
        } else {
            event.y
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val pCount = event.pointerCount

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val now = System.currentTimeMillis()
                lastX = event.x
                lastY = event.y
                moveRemainX = 0f
                moveRemainY = 0f
                touchStartX = event.x
                touchStartY = event.y
                touchStartTime = now
                isMoving = false
                wasTwoFinger = false
                twoFingerMoved = false
                scrollAccumPx = 0f

                // Detect double-tap-and-hold within 280ms and 32dp radius
                if (doubleTapDragEnabled &&
                    now - lastSingleTapTime < 280L &&
                    hypot(event.x - lastSingleTapX, event.y - lastSingleTapY) < 32f * density
                ) {
                    isDoubleTapDragging = true
                    listener?.onDragStateChanged(true)
                    if (hapticEnabled) {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    }
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (isDoubleTapDragging) {
                    isDoubleTapDragging = false
                    listener?.onDragStateChanged(false)
                }
                wasTwoFinger = true
                lastTwoFingerCenterY = twoFingerAvgY(event)
                scrollAccumPx = 0f
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                // When lifting one of two fingers, update baseline so cursor doesn't jump
                if (event.pointerCount >= 2) {
                    val remainingIdx = if (event.actionIndex == 0) 1 else 0
                    lastX = event.getX(remainingIdx)
                    lastY = event.getY(remainingIdx)
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (pCount == 1 && !wasTwoFinger) {
                    val totalDx = (event.x - lastX) * sensitivity + moveRemainX
                    val totalDy = (event.y - lastY) * sensitivity + moveRemainY
                    val dx = totalDx.toInt()
                    val dy = totalDy.toInt()
                    moveRemainX = totalDx - dx
                    moveRemainY = totalDy - dy

                    if (dx != 0 || dy != 0) {
                        isMoving = true
                        listener?.onMove(dx, dy)
                    }
                    lastX = event.x
                    lastY = event.y
                } else if (pCount >= 2) {
                    val centerY = twoFingerAvgY(event)
                    val dy = centerY - lastTwoFingerCenterY
                    lastTwoFingerCenterY = centerY
                    scrollAccumPx += dy

                    if (abs(scrollAccumPx) > 6f * density) {
                        twoFingerMoved = true
                    }

                    // 12dp per HID wheel tick (smooth, reliable across HarmonyOS + UU Remote)
                    val stepPx = (12f * density) / scrollSpeedMultiplier.coerceIn(0.4f, 3.0f)
                    val ticks = (scrollAccumPx / stepPx).toInt()
                    if (ticks != 0) {
                        scrollAccumPx -= ticks * stepPx
                        isMoving = true
                        // Touchpad natural direction: two fingers swipe UP (dy < 0) -> page scrolls DOWN (wheel < 0)
                        // Standard/reversed: swipe UP -> wheel > 0
                        val wheelAmount = if (naturalScroll) -ticks else ticks
                        listener?.onScroll(wheelAmount)
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val now = System.currentTimeMillis()
                if (isDoubleTapDragging) {
                    isDoubleTapDragging = false
                    listener?.onDragStateChanged(false)
                    lastSingleTapTime = 0L
                    isMoving = false
                    invalidate()
                    return true
                }

                val elapsed = now - touchStartTime
                val distX = abs(event.x - touchStartX)
                val distY = abs(event.y - touchStartY)
                val singleTapSlop = 12f * density
                val twoFingerTapSlop = 22f * density

                if (wasTwoFinger) {
                    if (!twoFingerMoved && elapsed < 320L && distX < twoFingerTapSlop && distY < twoFingerTapSlop) {
                        if (hapticEnabled) {
                            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                        listener?.onTwoFingerTap()
                    }
                    lastSingleTapTime = 0L
                } else {
                    if (elapsed < 250L && distX < singleTapSlop && distY < singleTapSlop) {
                        if (hapticEnabled) {
                            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        }
                        listener?.onTap()
                        lastSingleTapTime = now
                        lastSingleTapX = event.x
                        lastSingleTapY = event.y
                    } else {
                        lastSingleTapTime = 0L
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
