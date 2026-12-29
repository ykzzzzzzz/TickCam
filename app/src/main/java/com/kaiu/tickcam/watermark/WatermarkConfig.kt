package com.kaiu.tickcam.watermark

enum class TimeFormat {
    DATE_TIME,
    TIME_ONLY,
    DATE_TIME_MILLIS,
    TIME_ONLY_MILLIS
}

enum class WatermarkPosition {
    LEFT_BOTTOM,
    LEFT_TOP,
    RIGHT_BOTTOM,
    RIGHT_TOP,
    CUSTOM
}

enum class VideoQuality {
    FULL_HD,
    HD
}

data class AppSettings(
    val watermarkEnabled: Boolean = true,
    val timeFormat: TimeFormat = TimeFormat.DATE_TIME,
    val fontScale: Float = 1.0f,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val textOpacity: Int = 100,
    val strokeEnabled: Boolean = false,
    val backgroundEnabled: Boolean = true,
    val backgroundOpacity: Int = 55,
    val position: WatermarkPosition = WatermarkPosition.LEFT_BOTTOM,
    val customX: Float = 0.5f,
    val customY: Float = 0.85f,
    val audioEnabled: Boolean = true,
    val videoQuality: VideoQuality = VideoQuality.FULL_HD
) {
    companion object {
        val DEFAULT = AppSettings()
    }
}
