package com.kaiu.tickcam.watermark

import kotlin.math.max
import kotlin.math.min

data class TextMetrics(
    val width: Float,
    val ascent: Float,
    val descent: Float
)

data class WatermarkBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val textLeft: Float,
    val baseline: Float
) {
    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom
}

object WatermarkLayout {
    fun fontSize(width: Int, height: Int, scale: Float): Float {
        val shortSide = min(width, height).coerceAtLeast(1)
        return shortSide * 0.035f * scale.coerceIn(0.5f, 2.5f)
    }

    fun calculate(
        width: Int,
        height: Int,
        metrics: TextMetrics,
        fontSize: Float,
        settings: AppSettings
    ): WatermarkBox {
        val paddingX = fontSize * 0.35f
        val paddingY = fontSize * 0.22f
        val textHeight = metrics.descent - metrics.ascent
        val boxWidth = metrics.width + paddingX * 2
        val boxHeight = textHeight + paddingY * 2
        val availableWidth = (width - boxWidth).coerceAtLeast(0f)
        val availableHeight = (height - boxHeight).coerceAtLeast(0f)
        val margin = min(min(width, height) * 0.035f, min(availableWidth, availableHeight) / 2)
            .coerceAtLeast(0f)

        val left = when (settings.position) {
            WatermarkPosition.LEFT_BOTTOM, WatermarkPosition.LEFT_TOP -> margin
            WatermarkPosition.RIGHT_BOTTOM, WatermarkPosition.RIGHT_TOP -> width - boxWidth - margin
            WatermarkPosition.CUSTOM -> width * settings.customX.coerceIn(0f, 1f) - boxWidth / 2
        }.coerceIn(margin, (width - boxWidth - margin).coerceAtLeast(margin))

        val top = when (settings.position) {
            WatermarkPosition.LEFT_TOP, WatermarkPosition.RIGHT_TOP -> margin
            WatermarkPosition.LEFT_BOTTOM, WatermarkPosition.RIGHT_BOTTOM -> height - boxHeight - margin
            WatermarkPosition.CUSTOM -> height * settings.customY.coerceIn(0f, 1f) - boxHeight / 2
        }.coerceIn(margin, (height - boxHeight - margin).coerceAtLeast(margin))

        return WatermarkBox(
            left = left,
            top = top,
            right = left + boxWidth,
            bottom = top + boxHeight,
            textLeft = left + paddingX,
            baseline = top + paddingY - metrics.ascent
        )
    }

    fun orientedWidth(cropWidth: Int, cropHeight: Int, rotationDegrees: Int): Int =
        if (normalizedRotation(rotationDegrees) == 90 || normalizedRotation(rotationDegrees) == 270) {
            cropHeight
        } else {
            cropWidth
        }

    fun orientedHeight(cropWidth: Int, cropHeight: Int, rotationDegrees: Int): Int =
        if (normalizedRotation(rotationDegrees) == 90 || normalizedRotation(rotationDegrees) == 270) {
            cropWidth
        } else {
            cropHeight
        }

    fun normalizedRotation(rotationDegrees: Int): Int {
        val normalized = ((rotationDegrees % 360) + 360) % 360
        return max(0, normalized / 90 * 90)
    }
}
