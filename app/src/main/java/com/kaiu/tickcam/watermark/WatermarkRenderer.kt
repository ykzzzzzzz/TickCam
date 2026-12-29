package com.kaiu.tickcam.watermark

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

class WatermarkRenderer(
    private val timeSource: () -> Long = System::currentTimeMillis
) {
    @Volatile
    var settings: AppSettings = AppSettings.DEFAULT
        private set

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        style = Paint.Style.STROKE
        color = Color.BLACK
    }
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.BLACK
    }

    fun updateSettings(settings: AppSettings) {
        this.settings = settings
    }

    private fun fittedSize(text: String, width: Int, height: Int, scale: Float): Float {
        val requested = WatermarkLayout.fontSize(width, height, scale)
        textPaint.textSize = requested
        // Include both horizontal pads and leave space for edge margins.
        val fullWidth = textPaint.measureText(text) + requested * 0.7f
        return requested * minOf(1f, width * 0.92f / fullWidth)
    }

    fun drawCurrentTime(canvas: Canvas, width: Int, height: Int) {
        draw(canvas, width, height, timeSource(), settings)
    }

    fun draw(canvas: Canvas, width: Int, height: Int, timestampMillis: Long, config: AppSettings = settings) {
        if (!config.watermarkEnabled || width <= 0 || height <= 0) return
        val text = WatermarkFormatter.format(timestampMillis, config.timeFormat)
        val fontSize = fittedSize(text, width, height, config.fontScale)
        textPaint.textSize = fontSize
        strokePaint.textSize = fontSize
        val metrics = TextMetrics(
            width = textPaint.measureText(text),
            ascent = textPaint.ascent(),
            descent = textPaint.descent()
        )
        val box = WatermarkLayout.calculate(width, height, metrics, fontSize, config)

        if (config.backgroundEnabled) {
            backgroundPaint.alpha = (config.backgroundOpacity.coerceIn(0, 100) * 255) / 100
            canvas.drawRoundRect(
                RectF(box.left, box.top, box.right, box.bottom),
                fontSize * 0.18f,
                fontSize * 0.18f,
                backgroundPaint
            )
        }

        val textAlpha = (config.textOpacity.coerceIn(0, 100) * 255) / 100
        if (config.strokeEnabled) {
            strokePaint.strokeWidth = fontSize * 0.08f
            strokePaint.alpha = textAlpha
            canvas.drawText(text, box.textLeft, box.baseline, strokePaint)
        }
        textPaint.color = config.textColor
        textPaint.alpha = textAlpha
        canvas.drawText(text, box.textLeft, box.baseline, textPaint)
    }

    fun measure(width: Int, height: Int, timestampMillis: Long, config: AppSettings = settings): WatermarkBox? {
        if (!config.watermarkEnabled || width <= 0 || height <= 0) return null
        val text = WatermarkFormatter.format(timestampMillis, config.timeFormat)
        val fontSize = fittedSize(text, width, height, config.fontScale)
        textPaint.textSize = fontSize
        val metrics = TextMetrics(textPaint.measureText(text), textPaint.ascent(), textPaint.descent())
        return WatermarkLayout.calculate(width, height, metrics, fontSize, config)
    }
}
