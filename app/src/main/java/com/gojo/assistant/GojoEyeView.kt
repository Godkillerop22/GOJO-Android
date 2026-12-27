package com.gojo.assistant

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import android.view.animation.AnimationUtils
import kotlin.math.min

class GojoEyeView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bounds = RectF()
    private var rotation = 0f
    private var limitless = false
    private var pulse = 0f
    private var lastFrame = 0L
    private val frame = object : Runnable {
        override fun run() {
            val now = AnimationUtils.currentAnimationTimeMillis()
            if (lastFrame != 0L) rotation = (rotation + (now - lastFrame) * 0.018f) % 360f
            lastFrame = now
            invalidate()
            if (isAttachedToWindow) postDelayed(this, 33L)
        }
    }

    var audioLevel: Float
        get() = pulse
        set(value) {
            pulse = value.coerceIn(0f, 1f)
            invalidate()
        }

    var hollowPurple: Boolean
        get() = limitless
        set(value) {
            limitless = value
            invalidate()
        }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        contentDescription = "Animated Six Eyes infinity HUD"
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(frame)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(frame)
        lastFrame = 0L
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) * 0.34f
        if (radius <= 0f) return
        val cyan = 0xFF00E5FF.toInt()
        val purple = if (limitless) 0xFFB388FF.toInt() else 0xFF7C4DFF.toInt()
        val glowColor = if (limitless) 0xFFB388FF.toInt() else cyan
        val glow = radius * (0.18f + pulse * 0.14f)

        paint.color = glowColor
        paint.strokeWidth = 3f
        paint.setShadowLayer(glow, 0f, 0f, glowColor)
        canvas.drawCircle(cx, cy, radius * (0.94f + pulse * 0.035f), paint)
        paint.clearShadowLayer()

        paint.strokeWidth = 2f
        paint.shader = SweepGradient(cx, cy, intArrayOf(cyan, purple, cyan), null)
        canvas.save()
        canvas.rotate(rotation, cx, cy)
        canvas.drawCircle(cx, cy, radius * 0.78f, paint)
        bounds.set(cx - radius, cy - radius, cx + radius, cy + radius)
        for (index in 0 until 3) {
            val start = index * 120f + 12f
            canvas.drawArc(bounds, start, 72f, false, paint)
        }
        canvas.restore()
        paint.shader = null

        paint.color = 0x889DEFFF.toInt()
        paint.strokeWidth = 1.5f
        canvas.save()
        canvas.rotate(-rotation * 0.45f, cx, cy)
        for (index in 0 until 48) {
            val angle = Math.toRadians(index * 7.5)
            val inner = radius * if (index % 4 == 0) 1.04f else 1.08f
            val outer = radius * if (index % 4 == 0) 1.17f else 1.12f
            val sx = cx + kotlin.math.cos(angle).toFloat() * inner
            val sy = cy + kotlin.math.sin(angle).toFloat() * inner
            val ex = cx + kotlin.math.cos(angle).toFloat() * outer
            val ey = cy + kotlin.math.sin(angle).toFloat() * outer
            canvas.drawLine(sx, sy, ex, ey, paint)
        }
        canvas.restore()

        core.color = 0x2237C8FF
        canvas.drawCircle(cx, cy, radius * 0.42f, core)
        core.color = purple
        core.setShadowLayer(glow * 0.55f, 0f, 0f, purple)
        canvas.drawCircle(cx, cy, radius * 0.19f, core)
        core.clearShadowLayer()
        core.color = 0xFFEAFBFF.toInt()
        canvas.drawCircle(cx, cy, radius * 0.095f, core)
        core.color = 0xFF00E5FF.toInt()
        core.strokeWidth = 1.5f
        core.style = Paint.Style.STROKE
        for (index in 0 until 6) {
            canvas.save()
            canvas.rotate(index * 60f + rotation * 0.35f, cx, cy)
            canvas.drawOval(RectF(cx - radius * 0.32f, cy - radius * 0.1f, cx + radius * 0.32f, cy + radius * 0.1f), core)
            canvas.restore()
        }
        core.style = Paint.Style.FILL
    }
}
