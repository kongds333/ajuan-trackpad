package com.example.remoteinput.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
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
    var naturalScroll: Boolean = true

    // 0 = unlocked, 1 = left button locked, 2 = right button locked
    var lockedButton: Int = 0
        set(value) {
            field = value
            invalidate()
        }

    private var currentTheme: AppTheme = AppTheme.LIQUID_GLASS

    private var lastX = 0f
    private var lastY = 0f
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchStartTime = 0L
    private var isMoving = false
    private var isTouching = false
    private var pointerCount = 0
    private var lastScrollY = 0f
    private var wasTwoFinger = false

    private val density = resources.displayMetrics.density
    private val cornerRadius = 14f * density

    private val shadowRect = RectF()
    private val bounds = RectF()
    private val meniscusRect = RectF()
    private val clipPath = Path()

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(115, 0, 0, 0)
        style = Paint.Style.FILL
    }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = LiquidGlassKit.frostNoiseShader
        alpha = 205
    }

    private val meniscusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.9f * density
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.15f * density
    }

    private val lockedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.accent)
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
    }

    private val touchAuraPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val auraMatrix = Matrix()
    private var baseAuraShader: RadialGradient? = null
    private val auraRadius = 48f * density

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.text_secondary)
        textSize = 13.5f * density
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.08f
    }

    private val lockedLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.accent)
        textSize = 13f * density
        textAlign = Paint.Align.CENTER
    }

    private val trackpadLabel: String = context.getString(R.string.trackpad_label)
    private val leftLockedLabel: String = context.getString(R.string.trackpad_left_locked_label)
    private val rightLockedLabel: String = context.getString(R.string.trackpad_right_locked_label)

    fun applyTheme(theme: AppTheme) {
        currentTheme = theme
        lockedBorderPaint.color = theme.accent
        labelPaint.color = LiquidGlassKit.withAlpha(theme.textSecondary, 175)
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

        val pad = 1.2f * density
        bounds.set(pad, pad, w - pad, h - pad - 1.0f * density)
        shadowRect.set(bounds.left, bounds.top + 1.6f * density, bounds.right, bounds.bottom + 1.6f * density)
        val mInset = 1.1f * density
        meniscusRect.set(bounds.left + mInset, bounds.top + mInset, bounds.right - mInset, bounds.bottom - mInset)

        clipPath.reset()
        clipPath.addRoundRect(bounds, cornerRadius, cornerRadius, Path.Direction.CW)

        val iceWhite = Color.rgb(226, 238, 255)
        val glow = currentTheme.glowColor
        val accent = currentTheme.accent

        // Smoked translucent frosted glass body: deep dark top -> subtle upward dark-blue refraction near bottom
        bgPaint.shader = LinearGradient(
            0f, bounds.top, 0f, bounds.bottom,
            intArrayOf(
                LiquidGlassKit.withAlpha(LiquidGlassKit.blend(currentTheme.trackpadBg, iceWhite, 0.14f), 120),
                LiquidGlassKit.withAlpha(currentTheme.trackpadBg, 102),
                LiquidGlassKit.withAlpha(LiquidGlassKit.blend(currentTheme.trackpadBg, glow, 0.34f), 118)
            ),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )

        // Liquid glass beveled rim: crisp frost top -> subtle side refraction -> blue-lit bottom bevel
        borderPaint.shader = LinearGradient(
            0f, bounds.top, 0f, bounds.bottom,
            intArrayOf(
                LiquidGlassKit.withAlpha(iceWhite, 96),
                LiquidGlassKit.withAlpha(iceWhite, 24),
                LiquidGlassKit.withAlpha(LiquidGlassKit.blend(accent, glow, 0.45f), 84)
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )

        // Top inner liquid meniscus sheen
        meniscusPaint.shader = LinearGradient(
            0f, meniscusRect.top, 0f, meniscusRect.top + (meniscusRect.height() * 0.25f).coerceAtLeast(4f),
            LiquidGlassKit.withAlpha(Color.WHITE, 42),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )

        // Soft liquid-blue touch aura centered at (0,0), translated via Matrix on touch
        baseAuraShader = RadialGradient(
            0f, 0f, auraRadius,
            intArrayOf(
                LiquidGlassKit.withAlpha(accent, 42),
                LiquidGlassKit.withAlpha(glow, 18),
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

        // 1. Floating shadow
        canvas.drawRoundRect(shadowRect, cornerRadius, cornerRadius, shadowPaint)

        // 2. Smoked frosted glass surface + micro-frost grain
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, bgPaint)
        canvas.drawRoundRect(bounds, cornerRadius, cornerRadius, frostPaint)

        // 3. Subtle liquid-blue fingertip aura clipped inside trackpad glass
        if (isTouching && baseAuraShader != null) {
            auraMatrix.setTranslate(lastX, lastY)
            baseAuraShader?.setLocalMatrix(auraMatrix)
            val saveCount = canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawCircle(lastX, lastY, auraRadius, touchAuraPaint)
            canvas.restoreToCount(saveCount)
        }

        // 4. Inner liquid meniscus + outer refractive bevel border
        val innerR = (cornerRadius - density).coerceAtLeast(4f)
        canvas.drawRoundRect(meniscusRect, innerR, innerR, meniscusPaint)
        canvas.drawRoundRect(
            bounds,
            cornerRadius,
            cornerRadius,
            if (isLocked) lockedBorderPaint else borderPaint
        )

        // 5. Center watermark / lock indicator
        when (lockedButton) {
            1 -> canvas.drawText(leftLockedLabel, width / 2f, height / 2f + lockedLabelPaint.textSize / 3f, lockedLabelPaint)
            2 -> canvas.drawText(rightLockedLabel, width / 2f, height / 2f + lockedLabelPaint.textSize / 3f, lockedLabelPaint)
            else -> if (!isMoving) {
                canvas.drawText(trackpadLabel, width / 2f, height / 2f + labelPaint.textSize / 3f, labelPaint)
            }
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
                isTouching = true
                wasTwoFinger = false
                invalidate()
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
                    invalidate()
                } else if (pointerCount >= 2) {
                    val currentCenterY = twoFingerCenterY(event)
                    val scrollDy = currentCenterY - lastScrollY
                    val rawTicks = (scrollDy * 0.15f).toInt()
                    val scrollAmount = if (naturalScroll) rawTicks else -rawTicks
                    if (scrollAmount != 0) {
                        isMoving = true
                        listener?.onScroll(scrollAmount)
                        lastScrollY = currentCenterY
                        lastX = (event.getX(0) + event.getX(1)) * 0.5f
                        lastY = currentCenterY
                        invalidate()
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    val elapsed = System.currentTimeMillis() - touchStartTime
                    val distX = abs(event.x - touchStartX)
                    val distY = abs(event.y - touchStartY)
                    val tapThreshold = 15f

                    if (lockedButton == 0 && elapsed < 250 && distX < tapThreshold && distY < tapThreshold) {
                        if (wasTwoFinger) {
                            listener?.onTwoFingerTap()
                        } else {
                            listener?.onTap()
                        }
                    }
                }

                isMoving = false
                isTouching = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
