package com.kaiu.tickcam.watermark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatermarkLayoutTest {
    private val metrics = TextMetrics(width = 300f, ascent = -30f, descent = 8f)

    @Test
    fun `default position is left bottom`() {
        val box = WatermarkLayout.calculate(1080, 1920, metrics, 36f, AppSettings.DEFAULT)
        assertTrue(box.left > 0)
        assertTrue(box.bottom <= 1920)
        assertTrue(box.top > 1920 / 2)
        assertTrue(box.textLeft > box.left)
        assertTrue(box.baseline > box.top && box.baseline < box.bottom)
    }

    @Test
    fun `all preset positions stay inside landscape and portrait frames`() {
        WatermarkPosition.entries.filter { it != WatermarkPosition.CUSTOM }.forEach { position ->
            listOf(1080 to 1920, 1920 to 1080).forEach { (width, height) ->
                val settings = AppSettings.DEFAULT.copy(position = position)
                val box = WatermarkLayout.calculate(width, height, metrics, 36f, settings)
                assertTrue(box.left >= 0 && box.top >= 0)
                assertTrue(box.right <= width && box.bottom <= height)
            }
        }
    }

    @Test
    fun `custom position is clamped to visible frame`() {
        val settings = AppSettings.DEFAULT.copy(
            position = WatermarkPosition.CUSTOM,
            customX = -1f,
            customY = 2f
        )
        val box = WatermarkLayout.calculate(1080, 1920, metrics, 36f, settings)
        assertTrue(box.left >= 0)
        assertTrue(box.bottom <= 1920)
    }

    @Test
    fun `rotation swaps output dimensions only for quarter turns`() {
        assertEquals(1080, WatermarkLayout.orientedWidth(1920, 1080, 90))
        assertEquals(1920, WatermarkLayout.orientedHeight(1920, 1080, 90))
        assertEquals(1080, WatermarkLayout.orientedWidth(1920, 1080, 270))
        assertEquals(1920, WatermarkLayout.orientedWidth(1920, 1080, 180))
        assertEquals(270, WatermarkLayout.normalizedRotation(-90))
    }

    @Test
    fun `font size uses short side in both orientations`() {
        val portrait = WatermarkLayout.fontSize(1080, 1920, 1f)
        val landscape = WatermarkLayout.fontSize(1920, 1080, 1f)
        assertEquals(portrait, landscape, 0.001f)
    }
}
