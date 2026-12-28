package com.kaiu.tickcam.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.kaiu.tickcam.watermark.AppSettings
import com.kaiu.tickcam.watermark.WatermarkPosition
import com.kaiu.tickcam.watermark.WatermarkRenderer

class WatermarkPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val renderer = WatermarkRenderer()
    private var config = AppSettings.DEFAULT
    private var dragging = false
    var onPositionChanged: ((Float, Float) -> Unit)? = null

    private val ticker = object : Runnable {
        override fun run() {
            invalidate()
            postDelayed(this, 200L)
        }
    }

    init {
        isClickable = true
    }

    fun setConfig(settings: AppSettings) {
        config = settings
        renderer.updateSettings(settings)
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(ticker)
        post(ticker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.rgb(16, 24, 32))
        renderer.drawCurrentTime(canvas, width, height)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val box = renderer.measure(width, height, System.currentTimeMillis(), config)
                dragging = box?.contains(event.x, event.y) == true
                if (dragging) parent.requestDisallowInterceptTouchEvent(true)
                return dragging || super.onTouchEvent(event)
            }
            MotionEvent.ACTION_MOVE -> if (dragging) {
                updatePosition(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_UP -> if (dragging) {
                updatePosition(event.x, event.y)
                dragging = false
                onPositionChanged?.invoke(config.customX, config.customY)
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun updatePosition(x: Float, y: Float) {
        if (width == 0 || height == 0) return
        val normalizedX = (x / width).coerceIn(0f, 1f)
        val normalizedY = (y / height).coerceIn(0f, 1f)
        config = config.copy(
            position = WatermarkPosition.CUSTOM,
            customX = normalizedX,
            customY = normalizedY
        )
        renderer.updateSettings(config)
        invalidate()
    }
}
