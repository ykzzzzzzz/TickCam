package com.kaiu.tickcam.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kaiu.tickcam.watermark.TimeFormat
import com.kaiu.tickcam.watermark.VideoQuality
import com.kaiu.tickcam.watermark.WatermarkPosition
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class SettingsRepositoryTest {
    @Test
    fun `settings are readable from a new repository instance`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = SettingsRepository(context)
        repository.reset()
        repository.update {
            it.copy(
                timeFormat = TimeFormat.TIME_ONLY,
                fontScale = 1.5f,
                textOpacity = 72,
                backgroundOpacity = 44,
                position = WatermarkPosition.RIGHT_TOP,
                audioEnabled = false,
                videoQuality = VideoQuality.HD
            )
        }

        val restored = SettingsRepository(context).settings.first()
        assertEquals(TimeFormat.TIME_ONLY, restored.timeFormat)
        assertEquals(1.5f, restored.fontScale)
        assertEquals(72, restored.textOpacity)
        assertEquals(44, restored.backgroundOpacity)
        assertEquals(WatermarkPosition.RIGHT_TOP, restored.position)
        assertEquals(false, restored.audioEnabled)
        assertEquals(VideoQuality.HD, restored.videoQuality)
        repository.reset()
    }
}
