package com.kaiu.tickcam.ui

import android.graphics.ImageDecoder
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.MediaController
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.kaiu.tickcam.CaptureSession
import com.kaiu.tickcam.R
import com.kaiu.tickcam.SessionActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlaybackActivity : SessionActivity() {
    private val token = CaptureSession.generation
    private val items = CaptureSession.snapshot()
    private var index = 0
    private lateinit var video: VideoView
    private lateinit var photo: ImageView
    private lateinit var controls: MediaController
    private var load: Job? = null
    private var downX = 0f
    private var downY = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_playback)
        video = findViewById(R.id.video)
        photo = findViewById(R.id.photo)
        controls = MediaController(this)
        video.setMediaController(controls)
        findViewById<View>(R.id.close).setOnClickListener { finish() }
        findViewById<View>(R.id.previous).setOnClickListener { show(index - 1) }
        findViewById<View>(R.id.next).setOnClickListener { show(index + 1) }
        video.setOnErrorListener { _, _, _ ->
            Toast.makeText(this, R.string.playback_error, Toast.LENGTH_SHORT).show()
            true
        }
        video.setOnCompletionListener { controls.show(0) }
    }

    override fun onStart() {
        super.onStart()
        if (items.isEmpty() || token != CaptureSession.generation) finish() else show(index)
    }

    private fun show(target: Int) {
        if (target !in items.indices || token != CaptureSession.generation) return
        clearPlayer()
        index = target
        val item = items[index]
        findViewById<TextView>(R.id.counter).text = getString(R.string.counter, index + 1, items.size)
        findViewById<View>(R.id.previous).isEnabled = index > 0
        findViewById<View>(R.id.next).isEnabled = index < items.lastIndex
        video.isVisible = item.video
        photo.isVisible = !item.video
        if (item.video) {
            video.setVideoURI(item.uri)
            video.start()
        } else {
            load = lifecycleScope.launch {
                val bitmap = withContext(Dispatchers.IO) {
                    runCatching {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, item.uri)) { decoder, info, _ ->
                            val longest = maxOf(info.size.width, info.size.height)
                            decoder.setTargetSampleSize((longest / 1600).coerceAtLeast(1))
                        }
                    }.getOrNull()
                }
                if (token != CaptureSession.generation || target != index) return@launch
                if (bitmap == null) Toast.makeText(this@PlaybackActivity, R.string.no_viewer, Toast.LENGTH_SHORT).show()
                photo.setImageBitmap(bitmap)
            }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - downX
                if (kotlin.math.abs(dx) > maxOf(64 * resources.displayMetrics.density, kotlin.math.abs(event.y - downY))) {
                    val cancel = MotionEvent.obtain(event)
                    cancel.action = MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                    show(index + if (dx < 0) 1 else -1)
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun clearPlayer() {
        load?.cancel()
        controls.hide()
        video.stopPlayback()
        photo.setImageDrawable(null)
    }

    override fun onPause() {
        video.pause()
        controls.hide()
        super.onPause()
    }

    override fun onStop() {
        clearPlayer()
        super.onStop()
        if (!isFinishing) finish()
    }
}
