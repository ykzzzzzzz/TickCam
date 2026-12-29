package com.kaiu.tickcam

import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity

// Only successful capture callbacks on the main thread can add items.
data class Capture(val uri: Uri, val video: Boolean)

object CaptureSession {
    private val items = mutableListOf<Capture>()
    var generation = 0L
        private set
    val latest get() = items.lastOrNull()
    fun snapshot() = items.asReversed().toList()

    fun add(token: Long, uri: Uri, video: Boolean) {
        if (token == generation && uri.scheme == "content") items.add(Capture(uri, video))
    }

    fun clear() {
        generation++
        items.clear()
    }
}

abstract class SessionActivity : AppCompatActivity() {
    private companion object {
        var visibleScreens = 0
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onStart() {
        super.onStart()
        visibleScreens++
    }

    override fun onStop() {
        if (--visibleScreens == 0) CaptureSession.clear()
        super.onStop()
    }
}
