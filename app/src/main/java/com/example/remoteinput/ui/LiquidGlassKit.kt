package com.example.remoteinput.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import com.example.remoteinput.settings.AppTheme
import kotlin.math.max

object LiquidGlassKit {

    // Cached 96x96 fine sandblasted frosted-glass micro-grain shader (zero runtime overhead)
    val frostNoiseShader: BitmapShader by lazy {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        var seed = 0x5F3759DF
        for (i in pixels.indices) {
            // Deterministic LCG + Xorshift mix for even, non-clumping quartz frost grain
            seed = seed xor (seed shl 13)
            seed = seed xor (seed ushr 17)
            seed = seed xor (seed shl 5)
            val r = (seed ushr 16) and 0xFF
            val isLight = (seed and 1) == 0
            pixels[i] = if (isLight) {
                // Cool ice-white micro-crystal fleck (alpha 4..13)
                val a = 4 + (r % 10)
                Color.argb(a, 225, 238, 255)
            } else {
                // Micro-shadow pore for matte depth (alpha 3..10)
                val a = 3 + (r % 8)
                Color.argb(a, 4, 10, 22)
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    fun blend(c1: Int, c2: Int, ratioC2: Float): Int {
        val t = ratioC2.coerceIn(0f, 1f)
        val inv = 1f - t
        val a = (Color.alpha(c1) * inv + Color.alpha(c2) * t).toInt()
        val r = (Color.red(c1) * inv + Color.red(c2) * t).toInt()
        val g = (Color.green(c1) * inv + Color.green(c2) * t).toInt()
        val b = (Color.blue(c1) * inv + Color.blue(c2) * t).toInt()
        return Color.argb(a, r, g, b)
    }
}

/**
 * Root backdrop drawable: deep dark obsidian base with an ethereal, subtle dark-blue ambient glow
 * shining upward from beneath the bottom edge.
 */
class LiquidBackdropDrawable(
    private var theme: AppTheme,
    private var glowIntensity: Float = 0.58f
) : Drawable() {

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val radialGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val horizonGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LiquidGlassKit.frostNoiseShader
        alpha = 140
    }

    fun update(newTheme: AppTheme, newIntensity: Float) {
        theme = newTheme
        glowIntensity = newIntensity
        rebuildShaders(bounds)
        invalidateSelf()
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rebuildShaders(bounds)
    }

    private fun rebuildShaders(b: Rect) {
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return

        val intensity = glowIntensity.coerceIn(0f, 1.25f)
        val glow = theme.glowColor
        val bg = theme.background

        // 1. Deep obsidian vertical base: pitch dark top -> subtle midnight blue-tinted bottom
        val bottomBase = LiquidGlassKit.blend(bg, glow, 0.14f * intensity)
        basePaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(
                bg,
                LiquidGlassKit.blend(bg, glow, 0.03f * intensity),
                bottomBase
            ),
            floatArrayOf(0f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )

        // 2. Wide elliptical upward ambient glow anchored just below bottom center
        val cx = w * 0.50f
        val cy = h * 1.05f
        val radius = max(w * 0.65f, h * 0.90f)
        val coreAlpha = (118 * intensity).toInt().coerceIn(0, 200)
        val midAlpha = (62 * intensity).toInt().coerceIn(0, 150)
        val softAlpha = (20 * intensity).toInt().coerceIn(0, 90)

        val radial = RadialGradient(
            cx, cy, radius,
            intArrayOf(
                LiquidGlassKit.withAlpha(glow, coreAlpha),
                LiquidGlassKit.withAlpha(glow, midAlpha),
                LiquidGlassKit.withAlpha(glow, softAlpha),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.40f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        val matrix = Matrix().apply {
            // Stretch horizontally and compress vertically so light fans upward across the entire bottom bar & lower keys
            setScale(1.32f, 0.64f, cx, cy)
        }
        radial.setLocalMatrix(matrix)
        radialGlowPaint.shader = radial

        // 3. Soft upward horizon graze along the bottom 24% of the screen
        val horizonAlpha = (56 * intensity).toInt().coerceIn(0, 130)
        horizonGlowPaint.shader = LinearGradient(
            0f, h * 0.76f, 0f, h,
            intArrayOf(
                Color.TRANSPARENT,
                LiquidGlassKit.withAlpha(glow, horizonAlpha / 3),
                LiquidGlassKit.withAlpha(LiquidGlassKit.blend(glow, Color.rgb(90, 165, 255), 0.25f), horizonAlpha)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        canvas.drawRect(b, basePaint)
        if (glowIntensity > 0.01f) {
            canvas.drawRect(b, radialGlowPaint)
            canvas.drawRect(b, horizonGlowPaint)
        }
        canvas.drawRect(b, grainPaint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/**
 * Smoked frosted-glass top status bar with a hair-thin bottom liquid refraction edge.
 */
class LiquidTopBarDrawable(
    private var theme: AppTheme,
    private val density: Float
) : Drawable() {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LiquidGlassKit.frostNoiseShader
        alpha = 180
    }
    private val bottomLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.9f * density
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return

        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.surface, Color.WHITE, 0.06f), 195),
            LiquidGlassKit.withAlpha(theme.surface, 168),
            Shader.TileMode.CLAMP
        )

        bottomLinePaint.shader = LinearGradient(
            0f, h, w, h,
            intArrayOf(
                LiquidGlassKit.withAlpha(Color.WHITE, 18),
                LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.accent, Color.WHITE, 0.55f), 52),
                LiquidGlassKit.withAlpha(Color.WHITE, 18)
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        canvas.drawRect(b, fillPaint)
        canvas.drawRect(b, frostPaint)
        val y = b.bottom - 0.5f * density
        canvas.drawLine(b.left.toFloat(), y, b.right.toFloat(), y, bottomLinePaint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Fine frosted liquid-glass drawable for bottom 6 buttons, top shortcut pills, and floating Settings sheet.
 */
class FrostedGlassDrawable(
    private val theme: AppTheme,
    private val cornerRadiusPx: Float,
    private val density: Float,
    private val state: GlassState = GlassState.NORMAL
) : Drawable() {

    enum class GlassState {
        NORMAL,
        PRESSED,
        ACTIVE_LOCKED,
        DIALOG_PANEL
    }

    private val shadowRect = RectF()
    private val glassRect = RectF()
    private val meniscusRect = RectF()

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(105, 0, 0, 0)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = LiquidGlassKit.frostNoiseShader
        alpha = if (state == GlassState.DIALOG_PANEL) 235 else 210
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = if (state == GlassState.ACTIVE_LOCKED) 1.35f * density else 1.0f * density
    }
    private val meniscusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.85f * density
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val inset = 0.8f * density
        glassRect.set(
            bounds.left + inset,
            bounds.top + inset,
            bounds.right - inset,
            bounds.bottom - inset - (if (state == GlassState.DIALOG_PANEL) 0f else 0.7f * density)
        )
        shadowRect.set(
            glassRect.left,
            glassRect.top + 1.3f * density,
            glassRect.right,
            glassRect.bottom + 1.3f * density
        )
        val mInset = 1.0f * density
        meniscusRect.set(
            glassRect.left + mInset,
            glassRect.top + mInset,
            glassRect.right - mInset,
            glassRect.bottom - mInset
        )

        val top = glassRect.top
        val bot = glassRect.bottom
        if (bot <= top) return

        val iceWhite = Color.rgb(228, 240, 255)
        val glow = theme.glowColor
        val accent = theme.accent

        when (state) {
            GlassState.NORMAL -> {
                fillPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.keyBg, iceWhite, 0.42f), 88),
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.keyBg, iceWhite, 0.18f), 58),
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.keyBg, glow, 0.48f), 78)
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(iceWhite, 96),
                        LiquidGlassKit.withAlpha(iceWhite, 28),
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(accent, glow, 0.4f), 72)
                    ),
                    floatArrayOf(0f, 0.50f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            GlassState.PRESSED -> {
                fillPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(accent, iceWhite, 0.30f), 145),
                        LiquidGlassKit.withAlpha(theme.keyPressed, 120),
                        LiquidGlassKit.withAlpha(glow, 135)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(Color.WHITE, 175),
                        LiquidGlassKit.withAlpha(accent, 110),
                        LiquidGlassKit.withAlpha(accent, 150)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            GlassState.ACTIVE_LOCKED -> {
                fillPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(accent, Color.WHITE, 0.25f), 178),
                        LiquidGlassKit.withAlpha(accent, 140),
                        LiquidGlassKit.withAlpha(glow, 165)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(Color.WHITE, 215),
                        LiquidGlassKit.withAlpha(iceWhite, 130),
                        LiquidGlassKit.withAlpha(accent, 190)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            GlassState.DIALOG_PANEL -> {
                fillPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.surface, iceWhite, 0.08f), 236),
                        LiquidGlassKit.withAlpha(theme.surface, 232),
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(theme.surface, glow, 0.22f), 238)
                    ),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, top, 0f, bot,
                    intArrayOf(
                        LiquidGlassKit.withAlpha(iceWhite, 98),
                        LiquidGlassKit.withAlpha(iceWhite, 26),
                        LiquidGlassKit.withAlpha(LiquidGlassKit.blend(accent, glow, 0.5f), 90)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        }

        meniscusPaint.shader = LinearGradient(
            0f, meniscusRect.top, 0f, meniscusRect.top + (meniscusRect.height() * 0.38f).coerceAtLeast(2f),
            LiquidGlassKit.withAlpha(Color.WHITE, if (state == GlassState.NORMAL) 44 else 72),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        if (state != GlassState.DIALOG_PANEL && state != GlassState.PRESSED) {
            canvas.drawRoundRect(shadowRect, cornerRadiusPx, cornerRadiusPx, shadowPaint)
        }
        canvas.drawRoundRect(glassRect, cornerRadiusPx, cornerRadiusPx, fillPaint)
        canvas.drawRoundRect(glassRect, cornerRadiusPx, cornerRadiusPx, frostPaint)
        canvas.drawRoundRect(meniscusRect, (cornerRadiusPx - density).coerceAtLeast(2f), (cornerRadiusPx - density).coerceAtLeast(2f), meniscusPaint)
        canvas.drawRoundRect(glassRect, cornerRadiusPx, cornerRadiusPx, rimPaint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
