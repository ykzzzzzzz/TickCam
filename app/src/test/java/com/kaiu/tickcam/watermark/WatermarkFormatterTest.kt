package com.kaiu.tickcam.watermark

import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class WatermarkFormatterTest {
    private val zone = ZoneOffset.UTC

    @Test
    fun `formats full date time and time only`() {
        val timestamp = Instant.parse("2026-12-28T14:32:56Z").toEpochMilli()
        assertEquals("2026-12-28 14:32:56", WatermarkFormatter.format(timestamp, TimeFormat.DATE_TIME, zone))
        assertEquals("14:32:56", WatermarkFormatter.format(timestamp, TimeFormat.TIME_ONLY, zone))
    }

    @Test
    fun `seconds advance across minute boundary`() {
        val before = Instant.parse("2026-12-28T14:32:59Z").toEpochMilli()
        assertEquals("14:32:59", WatermarkFormatter.format(before, TimeFormat.TIME_ONLY, zone))
        assertEquals("14:33:00", WatermarkFormatter.format(before + 1000, TimeFormat.TIME_ONLY, zone))
    }

    @Test
    fun `date advances across hour and day boundaries`() {
        val before = Instant.parse("2026-12-31T23:59:59Z").toEpochMilli()
        assertEquals("2026-12-31 23:59:59", WatermarkFormatter.format(before, TimeFormat.DATE_TIME, zone))
        assertEquals("2027-01-01 00:00:00", WatermarkFormatter.format(before + 1000, TimeFormat.DATE_TIME, zone))
    }

    @Test
    fun `milliseconds preserve leading zeroes and roll over at midnight`() {
        val time = Instant.parse("2026-12-31T23:59:59.999Z").toEpochMilli()
        assertEquals("2026-12-31 23:59:59.999", WatermarkFormatter.format(time, TimeFormat.DATE_TIME_MILLIS, zone))
        assertEquals("2027-01-01 00:00:00.000", WatermarkFormatter.format(time + 1, TimeFormat.DATE_TIME_MILLIS, zone))
        assertEquals("00:00:00.007", WatermarkFormatter.format(time + 8, TimeFormat.TIME_ONLY_MILLIS, zone))
    }

    @Test
    fun `duration is independent from wall clock watermark`() {
        assertEquals("00:00:00", WatermarkFormatter.formatDuration(0))
        assertEquals("00:10:00", WatermarkFormatter.formatDuration(600_000))
        assertEquals("100:00:00", WatermarkFormatter.formatDuration(360_000_000))
    }
}
