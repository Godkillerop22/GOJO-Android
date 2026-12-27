package com.gojo.assistant

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class GojoEyeView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    var limitless: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) * 0.30f).coerceAtLeast(36f)
        ringPaint.color = if (limitless) 0xFFB36BFF.toInt() else 0xFF00E5FF.toInt()
        ringPaint.alpha = 210
        canvas.drawCircle(cx, cy, radius, ringPaint)
        ringPaint.alpha = 110
        canvas.drawCircle(cx, cy, radius * 0.76f, ringPaint)
        canvas.drawArc(RectF(cx - radius * 1.2f, cy - radius * 1.2f, cx + radius * 1.2f, cy + radius * 1.2f), 210f, 115f, false, ringPaint)
        corePaint.color = if (limitless) 0xFFB36BFF.toInt() else 0xFFEAFBFF.toInt()
        canvas.drawCircle(cx, cy, radius * 0.16f, corePaint)
    }
}
