package com.gojo.assistant

import android.app.Activity
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

class ImageViewerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE)
        val root = FrameLayout(this).apply { setBackgroundColor(0xFF000000.toInt()) }
        val image = ZoomImageView(this).apply {
            scaleType = ImageView.ScaleType.MATRIX
            setImageURI(intent.data)
            contentDescription = "Zoomable image preview"
            setOnClickListener { finish() }
        }
        root.addView(image, FrameLayout.LayoutParams(-1, -1))
        root.addView(TextView(this).apply {
            text = "Pinch to zoom · tap to close"
            setTextColor(0xFFEAFBFF.toInt())
            setPadding(16, 16, 16, 16)
            setOnClickListener { finish() }
            isClickable = true
        }, FrameLayout.LayoutParams(-2, -2, android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL))
        setContentView(root)
    }
}

private class ZoomImageView(context: android.content.Context) : ImageView(context) {
    private val matrixValues = android.graphics.Matrix()
    private val detector = android.view.ScaleGestureDetector(context, object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: android.view.ScaleGestureDetector): Boolean {
            val nextScale = (scale * detector.scaleFactor).coerceIn(1f, 6f)
            val factor = nextScale / scale
            matrixValues.postScale(factor, factor, detector.focusX, detector.focusY)
            scale = nextScale
            imageMatrix = matrixValues
            return true
        }
    })
    private var scale = 1f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val image = drawable ?: return
        if (image.intrinsicWidth <= 0 || image.intrinsicHeight <= 0) return
        val base = minOf(w.toFloat() / image.intrinsicWidth, h.toFloat() / image.intrinsicHeight)
        val dx = (w - image.intrinsicWidth * base) / 2f
        val dy = (h - image.intrinsicHeight * base) / 2f
        matrixValues.reset()
        matrixValues.setScale(base, base)
        matrixValues.postTranslate(dx, dy)
        imageMatrix = matrixValues
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        detector.onTouchEvent(event)
        if (event.action == android.view.MotionEvent.ACTION_UP && !detector.isInProgress) performClick()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
