package com.kaiu.tickcam.watermark

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object WatermarkFormatter {
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)

    private val dateMillis = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT)
    private val timeMillis = DateTimeFormatter.ofPattern("HH:mm:ss.SSS", Locale.ROOT)

    fun format(
        timestampMillis: Long,
        format: TimeFormat,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val instant = Instant.ofEpochMilli(timestampMillis)
        return when (format) {
            TimeFormat.DATE_TIME -> dateTimeFormatter.format(instant.atZone(zoneId))
            TimeFormat.TIME_ONLY -> timeFormatter.format(instant.atZone(zoneId))
            TimeFormat.DATE_TIME_MILLIS -> dateMillis.format(instant.atZone(zoneId))
            TimeFormat.TIME_ONLY_MILLIS -> timeMillis.format(instant.atZone(zoneId))
        }
    }

    fun formatDuration(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis.coerceAtLeast(0L)) / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return "%02d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds)
    }
}
