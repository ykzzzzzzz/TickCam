package com.kaiu.tickcam.ui

import com.kaiu.tickcam.CaptureSession
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.core.view.descendants
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class PlaybackActivityTest {
    @Test
    fun localVideoStaysInTickCam() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CaptureSession.add(CaptureSession.generation, Uri.parse("content://media/external/video/media/42"), true)
        val intent = Intent(context, PlaybackActivity::class.java)
        val info = context.packageManager.getActivityInfo(intent.component!!, 0)
        assertFalse(info.exported)
        val controller = Robolectric.buildActivity(PlaybackActivity::class.java, intent)
            .create().start().resume()
        val activity = controller.get()
        val root = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
        assertTrue(root.descendants.any { it is VideoView })
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
        assertNull(CaptureSession.latest)
    }

    @Test
    fun previousSessionCannotReappearAfterDelayedSave() {
        val token = CaptureSession.generation
        val uri = Uri.parse("content://media/external/images/media/43")
        CaptureSession.add(token, uri, false)
        CaptureSession.add(token, Uri.parse("content://media/external/video/media/44"), true)
        assertTrue(CaptureSession.snapshot().map { it.video } == listOf(true, false))
        CaptureSession.clear()
        CaptureSession.add(token, uri, false)
        assertTrue(CaptureSession.snapshot().isEmpty())
    }

    @Test
    fun staleIntentCannotOpenAnOldFile() {
        CaptureSession.clear()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(context, PlaybackActivity::class.java)
            .setData(Uri.parse("content://media/external/video/media/42"))
        val controller = Robolectric.buildActivity(PlaybackActivity::class.java, intent).create().start()
        assertTrue(controller.get().isFinishing)
        controller.stop().destroy()
    }
}
