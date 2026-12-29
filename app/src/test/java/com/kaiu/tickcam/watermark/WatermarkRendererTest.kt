package com.kaiu.tickcam.watermark

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WatermarkRendererTest {
    @Test
    fun `watermark changes pixels and survives jpeg encoding`() {
        val timestamp = 1_789_873_976_000L
        val bitmap = Bitmap.createBitmap(720, 1280, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(24, 48, 72))
        val renderer = WatermarkRenderer { timestamp }

        renderer.drawCurrentTime(Canvas(bitmap), bitmap.width, bitmap.height)
        var directlyChanged = 0
        for (y in 1000 until 1280) {
            for (x in 0 until 720) {
                if (bitmap.getPixel(x, y) != Color.rgb(24, 48, 72)) directlyChanged++
            }
        }
        assertTrue("Expected direct bitmap changes, got $directlyChanged", directlyChanged > 500)

        val output = ByteArrayOutputStream()
        assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output))
        val decoded = BitmapFactoryCompat.decode(output.toByteArray())

        var changedPixels = 0
        for (y in 1000 until 1280) {
            for (x in 0 until 720) {
                if (Color.red(decoded.getPixel(x, y)) > 160) changedPixels++
            }
        }
        assertTrue("Expected embedded watermark pixels, got $changedPixels", changedPixels > 500)
    }

    @Test
    fun `frame pixels change only at second boundaries`() {
        var now = 1_789_873_976_000L
        val renderer = WatermarkRenderer { now }
        fun frame() = Bitmap.createBitmap(720, 1280, Bitmap.Config.ARGB_8888).also {
            renderer.drawCurrentTime(Canvas(it), it.width, it.height)
        }
        val first = frame()
        now += 999
        assertTrue(first.sameAs(frame()))
        now++
        assertTrue(!first.sameAs(frame()))
    }

    @Test
    fun `millisecond frames differ within one second and fit portrait`() {
        var now = 1_789_873_976_000L
        val renderer = WatermarkRenderer { now }
        renderer.updateSettings(AppSettings(timeFormat = TimeFormat.DATE_TIME_MILLIS, fontScale = 2f))
        val box = requireNotNull(renderer.measure(720, 1280, now))
        assertTrue(box.left >= 0 && box.right <= 720)
        fun frame() = Bitmap.createBitmap(720, 1280, Bitmap.Config.ARGB_8888).also {
            renderer.drawCurrentTime(Canvas(it), it.width, it.height)
        }
        val first = frame()
        now += 33
        assertTrue(!first.sameAs(frame()))
    }

    @Test
    fun `disabled watermark leaves bitmap unchanged`() {
        val bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLACK)
        val renderer = WatermarkRenderer { 0L }
        renderer.updateSettings(AppSettings.DEFAULT.copy(watermarkEnabled = false))
        renderer.drawCurrentTime(Canvas(bitmap), bitmap.width, bitmap.height)
        assertEquals(Color.BLACK, bitmap.getPixel(20, 200))
    }
}

private object BitmapFactoryCompat {
    fun decode(bytes: ByteArray): android.graphics.Bitmap =
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}
