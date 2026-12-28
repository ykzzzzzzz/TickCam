package com.kaiu.tickcam.ui

import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import com.kaiu.tickcam.R

class PlaybackActivity : AppCompatActivity() {
    private lateinit var video: VideoView
    private lateinit var controls: MediaController
    private var position = 0
    private var playWhenReady = true
    private var prepared = false
    private var foreground = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        position = savedInstanceState?.getInt("position") ?: 0
        playWhenReady = savedInstanceState?.getBoolean("playing") ?: true
        val root = FrameLayout(this).apply { fitsSystemWindows = true }
        video = VideoView(this)
        root.addView(video, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        val size = (52 * resources.displayMetrics.density).toInt()
        root.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_back)
            setBackgroundResource(R.drawable.control_background)
            contentDescription = getString(R.string.back)
            setOnClickListener { finish() }
        }, FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.START))
        setContentView(root)
        controls = MediaController(this)
        video.setMediaController(controls)
        video.setOnPreparedListener {
            prepared = true
            if (position > 0) video.seekTo(position)
            if (foreground) {
                if (playWhenReady) video.start()
                controls.show()
            }
        }
        video.setOnCompletionListener {
            position = 0
            playWhenReady = false
            if (foreground && !isFinishing) controls.show(0)
        }
        video.setOnErrorListener { _, _, _ ->
            Toast.makeText(this, R.string.playback_error, Toast.LENGTH_LONG).show()
            finish()
            true
        }
    }

    override fun onStart() {
        super.onStart()
        val uri = intent.data
        if (uri?.scheme != "content") {
            finish()
            return
        }
        video.setVideoURI(uri)
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        if (prepared && playWhenReady) video.start()
    }

    override fun onPause() {
        foreground = false
        if (prepared) {
            playWhenReady = video.isPlaying
            position = video.currentPosition.coerceAtLeast(0)
        }
        video.pause()
        controls.hide()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("position", position)
        outState.putBoolean("playing", playWhenReady)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        prepared = false
        video.stopPlayback()
        super.onStop()
    }
}
