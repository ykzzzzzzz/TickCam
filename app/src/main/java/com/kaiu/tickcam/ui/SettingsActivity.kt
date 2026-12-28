package com.kaiu.tickcam.ui

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.Button
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.kaiu.tickcam.R
import com.kaiu.tickcam.settings.SettingsRepository
import com.kaiu.tickcam.watermark.AppSettings
import com.kaiu.tickcam.watermark.TimeFormat
import com.kaiu.tickcam.watermark.VideoQuality
import com.kaiu.tickcam.watermark.WatermarkPosition
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {
    private lateinit var repository: SettingsRepository
    private lateinit var preview: WatermarkPreviewView
    private lateinit var enabledSwitch: SwitchCompat
    private lateinit var formatSpinner: Spinner
    private lateinit var fontSizeLabel: TextView
    private lateinit var fontSizeSeekBar: SeekBar
    private lateinit var colorSpinner: Spinner
    private lateinit var textOpacityLabel: TextView
    private lateinit var textOpacitySeekBar: SeekBar
    private lateinit var strokeSwitch: SwitchCompat
    private lateinit var backgroundSwitch: SwitchCompat
    private lateinit var backgroundOpacityLabel: TextView
    private lateinit var backgroundOpacitySeekBar: SeekBar
    private lateinit var positionSpinner: Spinner
    private lateinit var audioSwitch: SwitchCompat
    private lateinit var qualitySpinner: Spinner

    private var currentSettings = AppSettings.DEFAULT
    private var updatingUi = false

    private val colors = listOf(Color.WHITE, Color.YELLOW, Color.RED, Color.GREEN, Color.CYAN)
    private val positions = listOf(
        WatermarkPosition.LEFT_BOTTOM,
        WatermarkPosition.LEFT_TOP,
        WatermarkPosition.RIGHT_BOTTOM,
        WatermarkPosition.RIGHT_TOP,
        WatermarkPosition.CUSTOM
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        repository = SettingsRepository(this)
        bindViews()
        findViewById<ImageButton>(R.id.backButton).setOnClickListener { finish() }
        findViewById<Button>(R.id.resetButton).setOnClickListener {
            lifecycleScope.launch {
                repository.reset()
                Toast.makeText(this@SettingsActivity, "已恢复默认设置", Toast.LENGTH_SHORT).show()
            }
        }
        preview.onPositionChanged = { x, y ->
            if (!updatingUi) update {
                it.copy(position = WatermarkPosition.CUSTOM, customX = x, customY = y)
            }
        }
        setupListeners()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.settings.collect { settings ->
                    currentSettings = settings
                    renderSettings(settings)
                }
            }
        }
    }

    private fun bindViews() {
        preview = findViewById(R.id.watermarkPreview)
        enabledSwitch = findViewById(R.id.enabledSwitch)
        formatSpinner = findViewById(R.id.formatSpinner)
        fontSizeLabel = findViewById(R.id.fontSizeLabel)
        fontSizeSeekBar = findViewById(R.id.fontSizeSeekBar)
        colorSpinner = findViewById(R.id.colorSpinner)
        textOpacityLabel = findViewById(R.id.textOpacityLabel)
        textOpacitySeekBar = findViewById(R.id.textOpacitySeekBar)
        strokeSwitch = findViewById(R.id.strokeSwitch)
        backgroundSwitch = findViewById(R.id.backgroundSwitch)
        backgroundOpacityLabel = findViewById(R.id.backgroundOpacityLabel)
        backgroundOpacitySeekBar = findViewById(R.id.backgroundOpacitySeekBar)
        positionSpinner = findViewById(R.id.positionSpinner)
        audioSwitch = findViewById(R.id.audioSwitch)
        qualitySpinner = findViewById(R.id.qualitySpinner)
    }

    private fun renderSettings(settings: AppSettings) {
        updatingUi = true
        enabledSwitch.isChecked = settings.watermarkEnabled
        formatSpinner.setSelection(settings.timeFormat.ordinal)
        fontSizeSeekBar.progress = (settings.fontScale * 100).toInt() - 50
        fontSizeLabel.text = getString(R.string.font_size_format, (settings.fontScale * 100).toInt())
        colorSpinner.setSelection(colors.indexOf(settings.textColor).coerceAtLeast(0))
        textOpacitySeekBar.progress = settings.textOpacity
        textOpacityLabel.text = getString(R.string.text_opacity_format, settings.textOpacity)
        strokeSwitch.isChecked = settings.strokeEnabled
        backgroundSwitch.isChecked = settings.backgroundEnabled
        backgroundOpacitySeekBar.progress = settings.backgroundOpacity
        backgroundOpacityLabel.text = getString(R.string.background_opacity_format, settings.backgroundOpacity)
        positionSpinner.setSelection(positions.indexOf(settings.position).coerceAtLeast(0))
        audioSwitch.isChecked = settings.audioEnabled
        qualitySpinner.setSelection(settings.videoQuality.ordinal)
        preview.setConfig(settings)
        updatingUi = false
    }

    private fun setupListeners() {
        enabledSwitch.setOnCheckedChangeListener { _, enabled ->
            if (!updatingUi) update { it.copy(watermarkEnabled = enabled) }
        }
        strokeSwitch.setOnCheckedChangeListener { _, enabled ->
            if (!updatingUi) update { it.copy(strokeEnabled = enabled) }
        }
        backgroundSwitch.setOnCheckedChangeListener { _, enabled ->
            if (!updatingUi) update { it.copy(backgroundEnabled = enabled) }
        }
        audioSwitch.setOnCheckedChangeListener { _, enabled ->
            if (!updatingUi) update { it.copy(audioEnabled = enabled) }
        }

        formatSpinner.onItemSelected { index ->
            update { it.copy(timeFormat = TimeFormat.values()[index]) }
        }
        colorSpinner.onItemSelected { index ->
            update { it.copy(textColor = colors[index]) }
        }
        positionSpinner.onItemSelected { index ->
            update { it.copy(position = positions[index]) }
        }
        qualitySpinner.onItemSelected { index ->
            update { it.copy(videoQuality = VideoQuality.values()[index]) }
        }

        fontSizeSeekBar.onChange(
            onProgress = { progress ->
                fontSizeLabel.text = getString(R.string.font_size_format, progress + 50)
                preview.setConfig(currentSettings.copy(fontScale = (progress + 50) / 100f))
            },
            onStopped = { progress -> update { it.copy(fontScale = (progress + 50) / 100f) } }
        )
        textOpacitySeekBar.onChange(
            onProgress = { progress ->
                textOpacityLabel.text = getString(R.string.text_opacity_format, progress)
                preview.setConfig(currentSettings.copy(textOpacity = progress))
            },
            onStopped = { progress -> update { it.copy(textOpacity = progress) } }
        )
        backgroundOpacitySeekBar.onChange(
            onProgress = { progress ->
                backgroundOpacityLabel.text = getString(R.string.background_opacity_format, progress)
                preview.setConfig(currentSettings.copy(backgroundOpacity = progress))
            },
            onStopped = { progress -> update { it.copy(backgroundOpacity = progress) } }
        )
    }

    private fun Spinner.onItemSelected(action: (Int) -> Unit) {
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (!updatingUi) action(position)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun SeekBar.onChange(onProgress: (Int) -> Unit, onStopped: (Int) -> Unit) {
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser && !updatingUi) onProgress(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                if (!updatingUi) onStopped(seekBar.progress)
            }
        })
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        lifecycleScope.launch { repository.update(transform) }
    }
}
