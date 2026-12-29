package com.kaiu.tickcam

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.effects.OverlayEffect
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import com.kaiu.tickcam.camera.WatermarkFrameRenderer
import com.kaiu.tickcam.settings.SettingsRepository
import com.kaiu.tickcam.storage.MediaStoreManager
import com.kaiu.tickcam.ui.SettingsActivity
import com.kaiu.tickcam.watermark.AppSettings
import com.kaiu.tickcam.watermark.VideoQuality
import com.kaiu.tickcam.watermark.WatermarkFormatter
import com.kaiu.tickcam.watermark.WatermarkPosition
import com.kaiu.tickcam.watermark.WatermarkRenderer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.launch

class MainActivity : SessionActivity() {
    private enum class CaptureMode { PHOTO, VIDEO }

    private lateinit var previewView: PreviewView
    private lateinit var flashButton: ImageButton
    private lateinit var settingsButton: ImageButton
    private lateinit var galleryButton: ImageButton
    private lateinit var shutterButton: ImageButton
    private lateinit var switchCameraButton: ImageButton
    private lateinit var photoModeButton: TextView
    private lateinit var videoModeButton: TextView
    private lateinit var recordingIndicator: LinearLayout
    private lateinit var recordingTimer: TextView
    private lateinit var permissionMessage: TextView
    private lateinit var focusIndicator: View
    private lateinit var shutterFlash: View

    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val timerHandler = Handler(Looper.getMainLooper())
    private val effectRenderer = WatermarkRenderer()

    private val touchRenderer = WatermarkRenderer()
    private lateinit var effectThread: HandlerThread
    private lateinit var effectHandler: Handler
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var mediaStoreManager: MediaStoreManager
    private lateinit var scaleGestureDetector: ScaleGestureDetector
    private lateinit var orientationListener: OrientationEventListener

    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recorder: Recorder? = null
    private var overlayEffect: OverlayEffect? = null
    private var currentRecording: Recording? = null
    private var captureMode = CaptureMode.PHOTO
    private var lensFacing = CameraSelector.LENS_FACING_BACK
    private var flashMode = ImageCapture.FLASH_MODE_OFF
    private var torchEnabled = false
    private var currentSettings = AppSettings.DEFAULT
    private var isTakingPhoto = false
    private var settingsReady = false
    private var recordingStartedAt = 0L
    private var draggingWatermark = false
    private var multiTouch = false
    private var draggedSettings: AppSettings? = null

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionMessage.isVisible = !granted
        if (granted) bindUseCases() else showToast("相机权限被拒绝，无法拍摄")
    }

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) showToast("麦克风权限被拒绝，本次将静音录像")
        startRecording(withAudio = granted && currentSettings.audioEnabled)
    }

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (currentRecording == null) return
            recordingTimer.text = WatermarkFormatter.formatDuration(
                SystemClock.elapsedRealtime() - recordingStartedAt
            )
            timerHandler.postDelayed(this, 500L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        arrangeControls(resources.configuration)
        settingsRepository = SettingsRepository(this)
        mediaStoreManager = MediaStoreManager(this)
        effectThread = HandlerThread("TickCamWatermark").apply { start() }
        effectHandler = Handler(effectThread.looper)
        setupButtons()
        setupGestures()
        setupOrientationListener()
        observeSettings()

        ProcessCameraProvider.getInstance(this).also { future ->
            future.addListener({
                if (isDestroyed || isFinishing) return@addListener
                cameraProvider = runCatching { future.get() }.getOrElse {
                    showToast("无法初始化相机")
                    return@addListener
                }
                if (hasCameraPermission()) bindUseCases()
                refreshThumbnail()
            }, ContextCompat.getMainExecutor(this))
        }

        if (hasCameraPermission()) {
            permissionMessage.isVisible = false
        } else {
            permissionMessage.isVisible = true
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    override fun onResume() {
        super.onResume()
        permissionMessage.isVisible = !hasCameraPermission()
        if (camera == null && hasCameraPermission()) {
            bindUseCases()
        }
        refreshThumbnail()
    }

    override fun onStop() {
        shutterFlash.animate().cancel()
        shutterFlash.visibility = View.INVISIBLE
        resetThumbnail()
        currentRecording?.stop()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onStop()
    }

    override fun onDestroy() {
        orientationListener.disable()
        timerHandler.removeCallbacks(timerRunnable)
        cameraProvider?.unbindAll()
        overlayEffect?.close()
        cameraExecutor.shutdown()
        effectThread.quitSafely()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        arrangeControls(newConfig)
        updateTargetRotation()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            captureMode == CaptureMode.PHOTO && event?.repeatCount == 0
        ) {
            takePhoto()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            captureMode == CaptureMode.PHOTO
        ) return true
        return super.onKeyUp(keyCode, event)
    }

    private fun arrangeControls(config: Configuration) {
        val landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
        fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
        val controls = findViewById<LinearLayout>(R.id.captureControls)
        val params = controls.layoutParams as android.widget.FrameLayout.LayoutParams
        params.gravity = if (landscape) android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL
            else android.view.Gravity.BOTTOM
        params.width = if (landscape) dp(200) else -1
        controls.layoutParams = params
        val buttons = controls.getChildAt(1) as android.widget.FrameLayout
        val row = buttons.layoutParams
        row.height = if (landscape) dp(172) else dp(96)
        buttons.layoutParams = row
        listOf(galleryButton, switchCameraButton).forEachIndexed { index, button ->
            val item = button.layoutParams as android.widget.FrameLayout.LayoutParams
            item.gravity = if (landscape) {
                android.view.Gravity.CENTER_HORIZONTAL or
                    (if (index == 0) android.view.Gravity.TOP else android.view.Gravity.BOTTOM)
            } else android.view.Gravity.CENTER_VERTICAL or
                (if (index == 0) android.view.Gravity.START else android.view.Gravity.END)
            item.width = dp(if (landscape) 44 else 56)
            item.height = item.width
            item.marginStart = if (!landscape && index == 0) dp(28) else 0
            item.marginEnd = if (!landscape && index == 1) dp(28) else 0
            button.layoutParams = item
        }
        val frame = previewView.layoutParams as android.widget.FrameLayout.LayoutParams
        frame.topMargin = if (landscape) 0 else dp(62)
        frame.bottomMargin = if (landscape) 0 else dp(160)
        frame.marginStart = if (landscape) dp(64) else 0
        frame.marginEnd = if (landscape) dp(200) else 0
        previewView.layoutParams = frame
        shutterFlash.layoutParams = android.widget.FrameLayout.LayoutParams(frame)
    }

    private fun bindViews() {
        previewView = findViewById(R.id.previewView)
        previewView.scaleType = PreviewView.ScaleType.FIT_CENTER
        flashButton = findViewById(R.id.flashButton)
        settingsButton = findViewById(R.id.settingsButton)
        galleryButton = findViewById(R.id.galleryButton)
        shutterButton = findViewById(R.id.shutterButton)
        switchCameraButton = findViewById(R.id.switchCameraButton)
        photoModeButton = findViewById(R.id.photoModeButton)
        videoModeButton = findViewById(R.id.videoModeButton)
        recordingIndicator = findViewById(R.id.recordingIndicator)
        recordingTimer = findViewById(R.id.recordingTimer)
        permissionMessage = findViewById(R.id.permissionMessage)
        focusIndicator = findViewById(R.id.focusIndicator)
        shutterFlash = findViewById(R.id.shutterFlash)
    }

    private fun setupButtons() {
        permissionMessage.setOnClickListener {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
        photoModeButton.setOnClickListener { switchMode(CaptureMode.PHOTO) }
        videoModeButton.setOnClickListener { switchMode(CaptureMode.VIDEO) }
        shutterButton.setOnClickListener {
            when {
                captureMode == CaptureMode.PHOTO -> takePhoto()
                currentRecording != null -> currentRecording?.stop()
                else -> requestRecordingStart()
            }
        }
        switchCameraButton.setOnClickListener { switchCamera() }
        flashButton.setOnClickListener { cycleFlash() }
        settingsButton.setOnClickListener {
            settingsReady = false
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        galleryButton.setOnClickListener { openLatestMedia() }
    }

    private fun observeSettings() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                settingsRepository.settings.collect { settings ->
                    val rebind = !settingsReady || settings.videoQuality != currentSettings.videoQuality
                    settingsReady = true
                    currentSettings = settings
                    effectRenderer.updateSettings(settings)
                    if (rebind) bindUseCases()
                }
            }
        }
    }

    private fun bindUseCases() {
        val provider = cameraProvider ?: return
        if (!settingsReady || !hasCameraPermission() || currentRecording != null || isDestroyed) return
        camera = null
        try {
            provider.unbindAll()
            overlayEffect?.close()
            val rotation = previewView.display?.rotation ?: Surface.ROTATION_0
            val previewUseCase = Preview.Builder().setTargetRotation(rotation).build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            preview = previewUseCase
            val groupBuilder = UseCaseGroup.Builder().addUseCase(previewUseCase)
            var targets = CameraEffect.PREVIEW

            when (captureMode) {
                CaptureMode.PHOTO -> {
                    imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(flashMode)
                        .setTargetRotation(rotation)
                        .build()
                    videoCapture = null
                    recorder = null
                    groupBuilder.addUseCase(imageCapture!!)
                }
                CaptureMode.VIDEO -> {
                    imageCapture = null
                    val quality = when (currentSettings.videoQuality) {
                        VideoQuality.FULL_HD -> Quality.FHD
                        VideoQuality.HD -> Quality.HD
                    }
                    val selector = QualitySelector.fromOrderedList(
                        listOf(quality, Quality.HD, Quality.SD).distinct(),
                        FallbackStrategy.higherQualityOrLowerThan(quality)
                    )
                    recorder = Recorder.Builder().setQualitySelector(selector).build()
                    videoCapture = VideoCapture.Builder(recorder!!)
                        .setMirrorMode(androidx.camera.core.MirrorMode.MIRROR_MODE_ON_FRONT_ONLY)
                        .build().apply {
                        targetRotation = rotation
                    }
                    groupBuilder.addUseCase(videoCapture!!)
                    targets = targets or CameraEffect.VIDEO_CAPTURE
                }
            }

            overlayEffect = OverlayEffect(targets, 0, effectHandler) { error ->
                Log.e(TAG, "Watermark effect failed", error)
                runOnUiThread {
                    if (!isDestroyed) showToast("实时水印处理失败，请重新打开相机")
                }
            }.apply {
                setOnDrawListener { frame ->
                    WatermarkFrameRenderer.draw(frame, effectRenderer)
                    true
                }
            }
            groupBuilder.addEffect(overlayEffect!!)
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            camera = provider.bindToLifecycle(this, selector, groupBuilder.build())
            if (captureMode == CaptureMode.VIDEO && torchEnabled) {
                camera?.cameraControl?.enableTorch(true)
            }
            flashButton.isEnabled = camera?.cameraInfo?.hasFlashUnit() == true
            updateModeUi()
        } catch (error: Exception) {
            Log.e(TAG, "Camera binding failed", error)
            showToast("相机启动失败，请检查摄像头或权限")
        }
    }

    private fun switchMode(mode: CaptureMode) {
        if (isTakingPhoto || currentRecording != null || captureMode == mode) return
        captureMode = mode
        torchEnabled = false
        updateModeUi()
        bindUseCases()
    }

    private fun updateModeUi() {
        val isPhoto = captureMode == CaptureMode.PHOTO
        photoModeButton.setTextColor(ContextCompat.getColor(this, if (isPhoto) R.color.accent else R.color.text_secondary))
        videoModeButton.setTextColor(ContextCompat.getColor(this, if (isPhoto) R.color.text_secondary else R.color.accent))
        photoModeButton.isEnabled = currentRecording == null
        videoModeButton.isEnabled = currentRecording == null
        if (currentRecording == null) {
            shutterButton.setBackgroundResource(if (isPhoto) R.drawable.shutter_photo else R.drawable.shutter_video)
            shutterButton.contentDescription = getString(if (isPhoto) R.string.take_photo else R.string.record_video)
        }
        updateFlashUi()
    }

    private fun takePhoto() {
        if (!settingsReady || camera == null) return
        val photoRenderer = WatermarkRenderer().apply { updateSettings(currentSettings) }
        val capture = imageCapture ?: return
        if (isTakingPhoto || currentRecording != null || !hasCameraPermission()) return
        val token = CaptureSession.generation
        isTakingPhoto = true
        shutterButton.isEnabled = false
        val captureStartedAt = AtomicLong(System.currentTimeMillis())
        try {
            capture.takePicture(cameraExecutor, object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureStarted() {
                    captureStartedAt.set(System.currentTimeMillis())
                }

                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        val bytes: ByteArray
                        val rotation: Int
                        image.use {
                            val buffer = it.planes[0].buffer
                            bytes = ByteArray(buffer.remaining()).also(buffer::get)
                            rotation = it.imageInfo.rotationDegrees
                        }
                        runOnUiThread {
                            if (token == CaptureSession.generation && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                showShutterFlash()
                            }
                        }
                        val uri = mediaStoreManager.savePhoto(
                            bytes,
                            rotation,
                            captureStartedAt.get(),
                            photoRenderer
                        )
                        runOnUiThread {
                            CaptureSession.add(token, uri, false)
                            showToast(getString(R.string.saved_photo))
                            finishPhotoCapture()
                            refreshThumbnail()
                        }
                    } catch (error: Exception) {
                        Log.e(TAG, "Saving photo failed", error)
                        runOnUiThread {
                            showToast("照片保存失败，请检查存储空间")
                            finishPhotoCapture()
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Photo capture failed", exception)
                    runOnUiThread {
                        showToast(getString(R.string.capture_failed))
                        finishPhotoCapture()
                    }
                }
            })
        } catch (error: Exception) {
            Log.e(TAG, "Starting photo capture failed", error)
            finishPhotoCapture()
        }
    }

    private fun showShutterFlash() {
        shutterFlash.animate().cancel()
        shutterFlash.alpha = 0.65f
        shutterFlash.visibility = View.VISIBLE
        shutterFlash.animate().alpha(0f)
            .setStartDelay(45L)
            .setDuration(135L)
            .withEndAction { shutterFlash.visibility = View.INVISIBLE }
            .start()
    }

    private fun finishPhotoCapture() {
        isTakingPhoto = false
        shutterButton.isEnabled = currentRecording == null
    }

    private fun requestRecordingStart() {
        val audioRequired = currentSettings.audioEnabled &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        if (audioRequired) {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            startRecording(currentSettings.audioEnabled)
        }
    }

    private fun startRecording(withAudio: Boolean) {
        if (!settingsReady || camera == null || !hasCameraPermission() || currentRecording != null || captureMode != CaptureMode.VIDEO) return
        val capture = videoCapture ?: return
        val recorder = recorder ?: return
        try {
            var pending = recorder.prepareRecording(this, mediaStoreManager.createVideoOutput(System.currentTimeMillis()))
            if (withAudio && ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                pending = pending.withAudioEnabled()
            }
            capture.targetRotation = previewView.display?.rotation ?: Surface.ROTATION_0
            val token = CaptureSession.generation
            currentRecording = pending.start(ContextCompat.getMainExecutor(this)) { event ->
                if (isDestroyed) return@start
                when (event) {
                    is VideoRecordEvent.Start -> onRecordingStarted()
                    is VideoRecordEvent.Finalize -> {
                        if (!event.hasError()) CaptureSession.add(token, event.outputResults.outputUri, true)
                        onRecordingFinalized(event)
                    }
                }
            }
            settingsButton.isEnabled = false
            galleryButton.isEnabled = false
            switchCameraButton.isEnabled = false
            updateModeUi()
        } catch (error: Exception) {
            currentRecording = null
            Log.e(TAG, "Starting video failed", error)
            showToast("无法开始录像，请检查麦克风权限和存储空间")
        }
    }

    private fun onRecordingStarted() {
        recordingStartedAt = SystemClock.elapsedRealtime()
        recordingTimer.text = getString(R.string.recording_time_zero)
        recordingIndicator.isVisible = true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        shutterButton.setBackgroundResource(R.drawable.shutter_recording)
        shutterButton.contentDescription = getString(R.string.stop_recording)
        settingsButton.isEnabled = false
        galleryButton.isEnabled = false
        switchCameraButton.isEnabled = false
        updateModeUi()
        timerHandler.removeCallbacks(timerRunnable)
        timerHandler.post(timerRunnable)
    }

    private fun onRecordingFinalized(event: VideoRecordEvent.Finalize) {
        currentRecording = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        timerHandler.removeCallbacks(timerRunnable)
        recordingIndicator.isVisible = false
        settingsButton.isEnabled = true
        galleryButton.isEnabled = true
        switchCameraButton.isEnabled = true
        updateModeUi()
        if (event.error == VideoRecordEvent.Finalize.ERROR_NONE) {
            showToast(getString(R.string.saved_video))
        } else {
            Log.e(TAG, "Video finalize error ${event.error}", event.cause)
            val message = when (event.error) {
                VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE -> "存储空间不足，录像未能完整保存"
                VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA -> "录像没有有效数据"
                else -> "录像已停止，请检查文件和存储状态"
            }
            showToast(message)
        }
        refreshThumbnail()
    }

    private fun switchCamera() {
        if (currentRecording != null || isTakingPhoto) return
        val newFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        val selector = CameraSelector.Builder().requireLensFacing(newFacing).build()
        try {
            if (cameraProvider?.hasCamera(selector) == true) {
                camera?.cameraControl?.enableTorch(false)
                torchEnabled = false
                lensFacing = newFacing
                bindUseCases()
            } else {
                showToast("此设备没有可用的另一摄像头")
            }
        } catch (error: Exception) {
            Log.e(TAG, "Switching camera failed", error)
            showToast("无法切换摄像头")
        }
    }

    private fun cycleFlash() {
        if (captureMode == CaptureMode.VIDEO) {
            torchEnabled = !torchEnabled
            camera?.cameraControl?.enableTorch(torchEnabled)
        } else {
            flashMode = when (flashMode) {
                ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
                ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                else -> ImageCapture.FLASH_MODE_OFF
            }
            imageCapture?.flashMode = flashMode
        }
        updateFlashUi()
    }

    private fun updateFlashUi() {
        val active = if (captureMode == CaptureMode.VIDEO) {
            torchEnabled
        } else {
            flashMode != ImageCapture.FLASH_MODE_OFF
        }
        flashButton.alpha = if (active) 1f else 0.55f
        val state = when {
            captureMode == CaptureMode.VIDEO && torchEnabled -> "常亮"
            captureMode == CaptureMode.VIDEO -> "关闭"
            flashMode == ImageCapture.FLASH_MODE_AUTO -> "自动"
            flashMode == ImageCapture.FLASH_MODE_ON -> "开启"
            else -> "关闭"
        }
        flashButton.contentDescription = "闪光灯：$state"
    }

    private fun setupGestures() {
        scaleGestureDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val currentCamera = camera ?: return true
                val zoom = currentCamera.cameraInfo.zoomState.value ?: return true
                val ratio = (zoom.zoomRatio * detector.scaleFactor)
                    .coerceIn(zoom.minZoomRatio, zoom.maxZoomRatio)
                currentCamera.cameraControl.setZoomRatio(ratio)
                return true
            }
        })

        val dragBounds = android.graphics.RectF()
        previewView.setOnTouchListener { _, event ->
            scaleGestureDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    multiTouch = false
                    val info = preview?.resolutionInfo ?: return@setOnTouchListener true
                    val crop = info.cropRect
                    val rotated = info.rotationDegrees % 180 != 0
                    val w = if (rotated) crop.height() else crop.width()
                    val h = if (rotated) crop.width() else crop.height()
                    val scale = minOf(previewView.width.toFloat() / w, previewView.height.toFloat() / h)
                    val dx = (previewView.width - w * scale) / 2
                    val dy = (previewView.height - h * scale) / 2
                    dragBounds.set(dx, dy, dx + w * scale, dy + h * scale)
                    val box = touchRenderer.measure(
                        w, h,
                        System.currentTimeMillis(),
                        currentSettings
                    )
                    draggingWatermark = box?.contains((event.x - dx) / scale, (event.y - dy) / scale) == true
                    draggedSettings = null
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    multiTouch = true
                    draggingWatermark = false
                }
                MotionEvent.ACTION_MOVE -> if (draggingWatermark) {
                    val updated = currentSettings.copy(
                        position = WatermarkPosition.CUSTOM,
                        customX = ((event.x - dragBounds.left) / dragBounds.width()).coerceIn(0f, 1f),
                        customY = ((event.y - dragBounds.top) / dragBounds.height()).coerceIn(0f, 1f)
                    )
                    currentSettings = updated
                    draggedSettings = updated
                    effectRenderer.updateSettings(updated)

                }
                MotionEvent.ACTION_UP -> {
                    val dragged = draggedSettings
                    if (draggingWatermark && dragged != null) {
                        lifecycleScope.launch {
                            settingsRepository.update {
                                it.copy(
                                    position = WatermarkPosition.CUSTOM,
                                    customX = dragged.customX,
                                    customY = dragged.customY
                                )
                            }
                        }
                    } else if (!multiTouch && !scaleGestureDetector.isInProgress) {
                        previewView.performClick()
                        focusAt(event.x, event.y)
                    }
                    draggingWatermark = false
                    draggedSettings = null
                }
                MotionEvent.ACTION_CANCEL -> {
                    draggingWatermark = false
                    draggedSettings = null
                }
            }
            true
        }
    }

    private fun focusAt(x: Float, y: Float) {
        val currentCamera = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        currentCamera.cameraControl.startFocusAndMetering(action)
        focusIndicator.animate().cancel()
        focusIndicator.x = previewView.x + x - focusIndicator.width / 2
        focusIndicator.y = previewView.y + y - focusIndicator.height / 2
        focusIndicator.alpha = 1f
        focusIndicator.isVisible = true
        focusIndicator.animate()
            .alpha(0f)
            .setDuration(650L)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction { focusIndicator.isVisible = false }
            .start()
    }

    private fun setupOrientationListener() {
        var lastRotation = previewView.display?.rotation ?: Surface.ROTATION_0
        orientationListener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                val rotation = previewView.display?.rotation ?: return
                if (rotation != lastRotation) {
                    lastRotation = rotation
                    updateTargetRotation()
                }
            }
        }
        if (orientationListener.canDetectOrientation()) orientationListener.enable()
    }

    private fun updateTargetRotation() {
        val rotation = previewView.display?.rotation ?: return
        preview?.targetRotation = rotation
        imageCapture?.targetRotation = rotation
        videoCapture?.targetRotation = rotation
    }

    private fun resetThumbnail() {
        galleryButton.setImageResource(R.drawable.ic_gallery)
        val padding = (15 * resources.displayMetrics.density).toInt()
        galleryButton.setPadding(padding, padding, padding, padding)
    }

    private fun refreshThumbnail() {
        if (isDestroyed || cameraExecutor.isShutdown || !::mediaStoreManager.isInitialized) return
        val item = CaptureSession.latest
        if (item == null) {
            resetThumbnail()
            return
        }
        cameraExecutor.execute {
            val thumbnail = item.let {
                runCatching {
                    contentResolver.loadThumbnail(it.uri, Size(256, 256), null)
                }.getOrNull()
            }
            runOnUiThread {
                if (isDestroyed || item !== CaptureSession.latest || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@runOnUiThread
                if (thumbnail == null) {
                    galleryButton.setImageResource(R.drawable.ic_gallery)
                    val padding = (15 * resources.displayMetrics.density).toInt()
                    galleryButton.setPadding(padding, padding, padding, padding)
                    galleryButton.scaleType = ImageView.ScaleType.CENTER_CROP
                } else {
                    galleryButton.setImageBitmap(thumbnail)
                    galleryButton.setPadding(0, 0, 0, 0)
                    galleryButton.scaleType = ImageView.ScaleType.CENTER_CROP
                }
            }
        }
    }

    private fun openLatestMedia() {
        if (CaptureSession.latest == null) {
            showToast(getString(R.string.no_media))
            return
        }
        startActivity(Intent(this, com.kaiu.tickcam.ui.PlaybackActivity::class.java))
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val TAG = "TickCam"
    }
}
