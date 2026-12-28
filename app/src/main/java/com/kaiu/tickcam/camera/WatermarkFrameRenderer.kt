package com.kaiu.tickcam.camera

import android.graphics.Color
import android.graphics.PorterDuff
import androidx.camera.effects.Frame
import com.kaiu.tickcam.watermark.WatermarkLayout
import com.kaiu.tickcam.watermark.WatermarkRenderer

object WatermarkFrameRenderer {
    fun draw(frame: Frame, renderer: WatermarkRenderer) {
        val canvas = frame.overlayCanvas
        canvas.setMatrix(null)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        if (!renderer.settings.watermarkEnabled) return

        val crop = frame.cropRect
        val rotation = WatermarkLayout.normalizedRotation(frame.rotationDegrees)
        val outputWidth = WatermarkLayout.orientedWidth(crop.width(), crop.height(), rotation)
        val outputHeight = WatermarkLayout.orientedHeight(crop.width(), crop.height(), rotation)

        canvas.save()
        canvas.translate(crop.exactCenterX(), crop.exactCenterY())
        canvas.rotate(-rotation.toFloat())
        if (frame.isMirroring) canvas.scale(-1f, 1f)
        canvas.translate(-outputWidth / 2f, -outputHeight / 2f)
        renderer.drawCurrentTime(canvas, outputWidth, outputHeight)
        canvas.restore()
    }
}
