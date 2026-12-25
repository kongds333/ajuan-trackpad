package com.example.remoteinput.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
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
        fun onTwoFingerHorizontalStep(dir: Int, isReverseOfInitial: Boolean)
        fun onTwoFingerHorizontalFinish()
        fun onThreeFingerBack()
        fun onFourFingerHome()
    }

    companion object {
        private const val AXIS_NONE = 0
        private const val AXIS_VERTICAL = 1
        private const val AXIS_HORIZONTAL = 2
    }

    var listener: TrackpadListener? = null
    var sensitivity: Float = 1.4f
    var naturalScroll: Boolean = true
    var multiFingerNavEnabled: Boolean = true
    var hapticEnabled: Boolean = true

    // 0 = unlocked, 1 = left button locked, 2 = right button locked
    var lockedButton: Int = 0
        set(value) {
            field = value
            invalidate()
        }

    private var currentTheme: AppTheme = AppTheme.STREAM_STONE

    private var lastX = 0f
    private var lastY = 0f
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchStartTime = 0L
    private var isMoving = false
    private var isTouching = false
    private var pointerCount = 0
    private var maxPointersInGesture = 0

    // Two-finger axis-locked scroll & horizontal app/desktop switch state
    private var wasTwoFinger = false
    private var twoFingerStartX = 0f
    private var twoFingerStartY = 0f
    private var lastScrollY = 0f
    private var lastHorizX = 0f
    private var twoFingerAxis = AXIS_NONE
    private var initialHorizSign = 0
    private var horizSwitchStarted = false

    private val density = resources.displayMetrics.density
    private val cornerRadius = 14f * density

    private val shadowRect = RectF()
    private val bounds = RectF()
    private val clipPath = Path()

    // Feather-light shadow (alpha 20 instead of 115)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(20, 0, 0, 0)
        style = Paint.Style.FILL
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = LiquidGlassKit.frostNoiseShader
        alpha = 185
    }

    // Whisper-thin single border (0.65dp instead of heavy double border)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.65f * density
    }

    private val lockedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.accent)
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
    }

    private val touchAuraPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val auraMatrix = Matrix()
    private var baseAuraShader: RadialGradient? = null
    private val auraRadius = 50f * density

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.key_text)
        textSize = 13.5f * density
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.08f
    }

    private val subHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        textSize = 10f * density
        textAlign = Paint.Align.CENTER
    }

    private val lockedLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.accent)
        textSize = 13f * density
        textAlign = Paint.Align.CENTER
    }

    private val trackpadLabel: String = context.getString(R.string.trackpad_label)
    private val subHintLabel: String = context.getString(R.string.trackpad_sub_hint)
    private val leftLockedLabel: String = context.getString(R.string.trackpad_left_locked_label)
    private val rightLockedLabel: String = context.getString(R.string.trackpad_right_locked_label)

    fun applyTheme(theme: AppTheme) {
        currentTheme = theme
        lockedBorderPaint.color = LiquidGlassKit.withAlpha(theme.accent, 175)
        labelPaint.color = LiquidGlassKit.withAlpha(theme.keyText, 150)
        subHintPaint.color = LiquidGlassKit.withAlpha(theme.textSecondary, 130)
        lockedLabelPaint.color = theme.accent
        rebuildGlassShaders(width, height)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildGlassShaders(w, h)
    }

    private fun rebuildGlassShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return

        val pad = 0.8f * density
        bounds.set(pad, pad, w - pad, h - pad - 0.6f * density)
        shadowRect.set(bounds.left, bounds.top + 0.8f * density, bounds.right, bounds.bottom + 0.8f * density)

        clipPath.reset()
        clipPath.addRoundRect(bounds, cornerRadius, cornerRadius, Path.Direction.CW)

        val glow = currentTheme.glowColor
        val accent = currentTheme.accent

        bgPaint.shader = LinearGradient(
            0f, bounds.top, 0f, bounds.bottom,
            intArrayOf(
                LiquidGlassKit.withAlpha(LiquidGlassKit.blend(currentTheme.trackpadBg, accent, 0.08f), 165),
                LiquidGlassKit.withAlpha(currentTheme.trackpadBg, 148),
                LiquidGlassKit.withAlpha(LiquidGlassKit.blend(currentTheme.trackpadBg, glow, 0.28f), 162)
            ),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )

        borderPaint.shader = LinearGradient(
            0f, bounds.top, 0f, bounds.bottom,
            intArrayOf(
                LiquidGlassKit.withAlpha(accent, 36),
                LiquidGlassKit.withAlpha(accent, 14),
                LiquidGlassKit.withAlpha(glow, 30)
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )

        baseAuraShader = RadialGradient(
            0f, 0f, auraRadius,
            intArrayOf(
                LiquidGlassKit.withAlpha(accent, 38),
                LiquidGlassKit.withAlpha(glow, 14),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        touchAuraPaint.shader = baseAuraShader
    }

    override fun onDraw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val isLocked = lockedButton != 0

        canvas.drawRoundRect(shadowRect, cornerRadius, cornerRadius, shadowPaint)
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, frostPaint)

        if (isTouching && baseAuraShader != null) {
            auraMatrix.setTranslate(lastX, lastY)
            baseAuraShader?.setLocalMatrix(auraMatrix)
            val saveCount = canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawCircle(lastX, lastY, auraRadius, touchAuraPaint)
            canvas.restoreToCount(saveCount)
        }

        canvas.drawRoundRect(
            bounds,
            cornerRadius,
            cornerRadius,
            if (isLocked) lockedBorderPaint else borderPaint
        )

        when (lockedButton) {
            1 -> canvas.drawText(leftLockedLabel, width / 2f, height / 2f + lockedLabelPaint.textSize / 3f, lockedLabelPaint)
            2 -> canvas.drawText(rightLockedLabel, width / 2f, height / 2f + lockedLabelPaint.textSize / 3f, lockedLabelPaint)
            else -> if (!isMoving) {
                val cy = height / 2f
                canvas.drawText(trackpadLabel, width / 2f, cy - 2f * density, labelPaint)
                if (multiFingerNavEnabled) {
                    canvas.drawText(subHintLabel, width / 2f, cy + 15f * density, subHintPaint)
                }
            }
        }
    }

    private fun twoFingerCenterX(event: MotionEvent): Float {
        return if (event.pointerCount >= 2) {
            (event.getX(0) + event.getX(1)) * 0.5f
        } else {
            event.x
        }
    }

    private fun twoFingerCenterY(event: MotionEvent): Float {
        return if (event.pointerCount >= 2) {
            (event.getY(0) + event.getY(1)) * 0.5f
        } else {
            event.y
        }
    }

    private fun hapticTick() {
        if (hapticEnabled) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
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
                isTouching = true
                wasTwoFinger = false
                maxPointersInGesture = 1
                twoFingerAxis = AXIS_NONE
                initialHorizSign = 0
                horizSwitchStarted = false
                invalidate()
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount > maxPointersInGesture) {
                    maxPointersInGesture = event.pointerCount
                }
                if (maxPointersInGesture == 2 && event.pointerCount == 2) {
                    wasTwoFinger = true
                    twoFingerStartX = twoFingerCenterX(event)
                    twoFingerStartY = twoFingerCenterY(event)
                    lastScrollY = twoFingerStartY
                    lastHorizX = twoFingerStartX
                    twoFingerAxis = AXIS_NONE
                } else if (maxPointersInGesture >= 3) {
                    // 3 or 4 fingers placed: freeze cursor/scroll and release any active 2-finger switcher
                    if (horizSwitchStarted) {
                        horizSwitchStarted = false
                        listener?.onTwoFingerHorizontalFinish()
                    }
                    isMoving = false
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                // Suppress 1- and 2-finger movement once 3+ fingers are involved in this gesture
                if (maxPointersInGesture >= 3) {
                    return true
                }

                if (pointerCount == 1 && !wasTwoFinger) {
                    val dx = ((event.x - lastX) * sensitivity).toInt()
                    val dy = ((event.y - lastY) * sensitivity).toInt()
                    if (dx != 0 || dy != 0) {
                        isMoving = true
                        listener?.onMove(dx, dy)
                    }
                    lastX = event.x
                    lastY = event.y
                    invalidate()
                } else if (pointerCount == 2 && maxPointersInGesture == 2) {
                    val curX = twoFingerCenterX(event)
                    val curY = twoFingerCenterY(event)

                    // Decide vertical scroll vs horizontal app/desktop switch cleanly
                    if (twoFingerAxis == AXIS_NONE) {
                        val totalDx = curX - twoFingerStartX
                        val totalDy = curY - twoFingerStartY
                        if (hypot(totalDx, totalDy) > 10f * density) {
                            twoFingerAxis = if (abs(totalDx) > abs(totalDy) * 1.22f) {
                                AXIS_HORIZONTAL
                            } else {
                                AXIS_VERTICAL
                            }
                            lastScrollY = curY
                            lastHorizX = curX
                        }
                    }

                    if (twoFingerAxis == AXIS_VERTICAL) {
                        val scrollDy = curY - lastScrollY
                        val rawTicks = (scrollDy * 0.15f).toInt()
                        val scrollAmount = if (naturalScroll) rawTicks else -rawTicks
                        if (scrollAmount != 0) {
                            isMoving = true
                            listener?.onScroll(scrollAmount)
                            lastScrollY = curY
                            lastX = curX
                            lastY = curY
                            invalidate()
                        }
                    } else if (twoFingerAxis == AXIS_HORIZONTAL) {
                        val stepThreshold = 40f * density
                        val deltaX = curX - lastHorizX
                        if (abs(deltaX) >= stepThreshold) {
                            val sign = if (deltaX > 0f) 1 else -1
                            if (initialHorizSign == 0) {
                                initialHorizSign = sign
                            }
                            val isReverse = (sign != initialHorizSign)
                            lastHorizX += sign * stepThreshold
                            isMoving = true
                            horizSwitchStarted = true
                            hapticTick()
                            listener?.onTwoFingerHorizontalStep(sign, isReverse)
                            lastX = curX
                            lastY = curY
                            invalidate()
                        }
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (horizSwitchStarted) {
                    horizSwitchStarted = false
                    listener?.onTwoFingerHorizontalFinish()
                }

                val elapsed = System.currentTimeMillis() - touchStartTime

                if (multiFingerNavEnabled && maxPointersInGesture >= 4 && elapsed < 850L) {
                    hapticTick()
                    listener?.onFourFingerHome()
                } else if (multiFingerNavEnabled && maxPointersInGesture == 3 && elapsed < 850L) {
                    hapticTick()
                    listener?.onThreeFingerBack()
                } else if (maxPointersInGesture <= 2) {
                    val distX = abs(event.x - touchStartX)
                    val distY = abs(event.y - touchStartY)
                    val tapThreshold = 15f * density * 0.55f

                    if (lockedButton == 0 && twoFingerAxis == AXIS_NONE && elapsed < 260 && distX < tapThreshold && distY < tapThreshold) {
                        if (wasTwoFinger) {
                            listener?.onTwoFingerTap()
                        } else {
                            listener?.onTap()
                        }
                    }
                }

                isMoving = false
                isTouching = false
                twoFingerAxis = AXIS_NONE
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                if (horizSwitchStarted) {
                    horizSwitchStarted = false
                    listener?.onTwoFingerHorizontalFinish()
                }
                isMoving = false
                isTouching = false
                twoFingerAxis = AXIS_NONE
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
