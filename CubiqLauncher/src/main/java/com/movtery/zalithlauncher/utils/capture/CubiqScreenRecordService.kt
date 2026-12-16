package com.movtery.zalithlauncher.utils.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.movtery.zalithlauncher.R
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

open class CubiqScreenRecordService : Service() {

    companion object {
        const val TAG = "CubiqRecordService"
        const val NOTIFICATION_ID = 10099
        const val CHANNEL_ID = "cubiq_screen_recorder"

        const val ACTION_START = "com.movtery.cubiq.action.START_RECORD"
        const val ACTION_STOP = "com.movtery.cubiq.action.STOP_RECORD"
        const val ACTION_RELEASE = "com.movtery.cubiq.action.RELEASE_RECORD"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_FPS = "extra_fps"
        const val EXTRA_BITRATE = "extra_bitrate"
        const val EXTRA_WIDTH = "extra_width"
        const val EXTRA_HEIGHT = "extra_height"
        const val EXTRA_INCLUDE_MIC = "extra_include_mic"
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var videoCodec: MediaCodec? = null
    private var videoInputSurface: Surface? = null
    private var muxCoordinator: DualTrackMuxerCoordinator? = null
    private var videoMuxThread: Thread? = null
    private var audioCaptureThread: Thread? = null
    private val stopRequested = AtomicBoolean(false)
    private var currentTempFile: File? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        try {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            Log.i(TAG, "Service started in foreground successfully via onCreate")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to startForeground in onCreate: ${t.message}", t)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Guarantee foreground state regardless of intent or Android version
        try {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "startForeground in onStartCommand: ${t.message}")
        }

        val action = intent?.action ?: run {
            Log.w(TAG, "onStartCommand received null intent or action")
            stopRecordingSession()
            return START_NOT_STICKY
        }

        when (action) {
            ACTION_START -> {
                startRecordingSession(intent)
            }
            ACTION_STOP -> {
                stopRecordingSession()
            }
            ACTION_RELEASE -> {
                stopRecordingSession()
                stopForeground(true)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Screen Recording",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notifies when screen recording is in progress"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }

        val stopIntent = Intent(this, CubiqScreenRecordService::class.java).apply {
            this.action = ACTION_STOP
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val stopPendingIntent = PendingIntent.getService(this, 0, stopIntent, flags)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Cubiq Screen Recorder")
            .setContentText("Recording gameplay in progress...")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .addAction(R.drawable.ic_close, "Stop Recording", stopPendingIntent)
            .build()
    }

    private fun startRecordingSession(intent: Intent) {
        val notification = buildNotification()

        // 1. MUST invoke startForeground BEFORE obtaining MediaProjection on Android 14+
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "startForeground failed in startRecordingSession: ${t.message}", t)
            mainHandler.post {
                Toast.makeText(this, "Screen recording foreground service blocked", Toast.LENGTH_SHORT).show()
            }
            stopSelf()
            return
        }

        val projection = mediaProjection ?: run {
            val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
            @Suppress("DEPRECATION")
            val resultData = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            } else {
                intent.getParcelableExtra(EXTRA_RESULT_DATA)
            })

            if (resultCode == 0 || resultData == null) {
                Log.e(TAG, "Missing MediaProjection permission intent extras")
                stopSelf()
                return
            }

            val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
            if (projectionManager == null) {
                Log.e(TAG, "MediaProjectionManager not available")
                stopSelf()
                return
            }

            try {
                projectionManager.getMediaProjection(resultCode, resultData)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to get MediaProjection: ${t.message}", t)
                mainHandler.post {
                    Toast.makeText(this, "Screen record permission failed: ${t.message}", Toast.LENGTH_SHORT).show()
                }
                stopSelf()
                return
            }
        }

        if (projection == null) {
            Log.e(TAG, "MediaProjection returned null")
            stopSelf()
            return
        }
        mediaProjection = projection
        CubiqScreenRecorder.isProjectionActive = true

        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                mediaProjection = null
                CubiqScreenRecorder.isProjectionActive = false
                stopRecordingSession()
            }
        }, mainHandler)

        val fps = intent.getIntExtra(EXTRA_FPS, 30).coerceIn(15, 60)
        val bitrate = intent.getIntExtra(EXTRA_BITRATE, 6).coerceIn(1, 20)
        val metrics = resources.displayMetrics

        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels
        val isLandscape = screenW >= screenH

        // Standard high-compatibility resolutions guaranteed on all hardware encoders
        var width = if (isLandscape) 1920 else 1080
        var height = if (isLandscape) 1080 else 1920
        if (bitrate < 6 || (if (isLandscape) screenH else screenW) < 1080) {
            width = if (isLandscape) 1280 else 720
            height = if (isLandscape) 720 else 1280
        }
        val dpi = metrics.densityDpi

        val tempDir = File(cacheDir, "recordings").apply { if (!exists()) mkdirs() }
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val tempFile = File(tempDir, "Recording_$timeStamp.mp4")
        currentTempFile = tempFile

        var started = false
        val resolutionsToTry = listOf(
            width to height,
            (if (isLandscape) 1280 else 720) to (if (isLandscape) 720 else 1280)
        ).distinct()

        for ((w, h) in resolutionsToTry) {
            try {
                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrate * 1_000_000)
                    setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }
                val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val surface = codec.createInputSurface()
                codec.start()

                val muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val includeMic = intent.getBooleanExtra(EXTRA_INCLUDE_MIC, false)
                val canCaptureGameAudio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && CubiqAudioCapture.hasAudioPermission(this)
                val expectAudio = canCaptureGameAudio || (includeMic && CubiqAudioCapture.hasAudioPermission(this))
                val coordinator = DualTrackMuxerCoordinator(muxer, expectAudio = expectAudio)
                videoCodec = codec
                videoInputSurface = surface
                muxCoordinator = coordinator
                stopRequested.set(false)

                val startNs = System.nanoTime()
                audioCaptureThread = if (expectAudio) {
                    CubiqAudioCapture.startAudioCapture(
                        context = this,
                        projection = projection,
                        coordinator = coordinator,
                        stopFlag = stopRequested,
                        startTimeNs = startNs,
                        includeMic = includeMic
                    )
                } else null

                videoMuxThread = Thread({
                    val bufferInfo = MediaCodec.BufferInfo()
                    var trackIdx = -1
                    try {
                        while (true) {
                            val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                            when {
                                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {}
                                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                    trackIdx = coordinator.addVideoTrack(codec.outputFormat)
                                }
                                outIdx >= 0 -> {
                                    val encoded = codec.getOutputBuffer(outIdx)
                                    if (encoded != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                        if (!coordinator.started) {
                                            if (!coordinator.waitForMuxerStart(600L)) {
                                                coordinator.disableAudioExpectation()
                                                coordinator.waitForMuxerStart(300L)
                                            }
                                        }
                                        encoded.position(bufferInfo.offset)
                                        encoded.limit(bufferInfo.offset + bufferInfo.size)
                                        coordinator.writeSample(trackIdx, encoded, bufferInfo)
                                    }
                                    codec.releaseOutputBuffer(outIdx, false)
                                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                        break
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Video mux loop error: ${e.message}")
                    }
                }, "CubiqServiceVideoMux").also { it.start() }

                virtualDisplay = projection.createVirtualDisplay(
                    "CubiqRecorderDisplay",
                    w,
                    h,
                    dpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    surface,
                    null,
                    null
                )

                started = true
                CubiqScreenRecorder.updateRecordingStatus(true)
                Log.i(TAG, "Screen recording started successfully (${w}x${h} @ ${fps}fps, audio=$expectAudio)")
                mainHandler.post {
                    Toast.makeText(this, "Screen recording started!", Toast.LENGTH_SHORT).show()
                }
                break
            } catch (e: Exception) {
                Log.w(TAG, "Encoder failed for ${w}x${h}: ${e.message}, attempting fallback...")
                stopRequested.set(true)
                runCatching { videoCodec?.stop() }
                runCatching { videoCodec?.release() }
                videoCodec = null
                runCatching { videoInputSurface?.release() }
                videoInputSurface = null
                runCatching { muxCoordinator?.stopAndRelease() }
                muxCoordinator = null
                runCatching { virtualDisplay?.release() }
                virtualDisplay = null
            }
        }

        if (!started) {
            Log.e(TAG, "Failed to initialize encoder with any resolution")
            mainHandler.post {
                Toast.makeText(this, "Screen recording failed to initialize", Toast.LENGTH_SHORT).show()
            }
            stopRecordingSession()
        }
    }

    private fun stopRecordingSession() {
        CubiqScreenRecorder.updateRecordingStatus(false)
        stopRequested.set(true)
        val file = currentTempFile

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { videoCodec?.signalEndOfInputStream() }
        runCatching { videoMuxThread?.join(2500L) }
        runCatching { audioCaptureThread?.join(1500L) }
        videoMuxThread = null
        audioCaptureThread = null

        runCatching { muxCoordinator?.stopAndRelease() }
        muxCoordinator = null
        runCatching { videoCodec?.stop() }
        runCatching { videoCodec?.release() }
        videoCodec = null
        runCatching { videoInputSurface?.release() }
        videoInputSurface = null

        var savedFile: File? = null
        if (file != null && file.exists() && file.length() > 0) {
            savedFile = exportVideo(this, file)
            runCatching { file.delete() }
        }
        currentTempFile = null

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val readyNotification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Cubiq Screen Recorder")
            .setContentText("Recorder is ready")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(false)
            .build()
        nm?.notify(NOTIFICATION_ID, readyNotification)

        val finalFile = savedFile
        mainHandler.post {
            if (finalFile != null) {
                Toast.makeText(
                    this,
                    "🎥 Recording saved to Movies/Cubiq (${finalFile.name})!",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(this, "🎥 Recording stopped", Toast.LENGTH_SHORT).show()
            }
            CubiqScreenRecorder.notifyRecordingFinished(finalFile)
        }
    }

    private fun exportVideo(context: Context, sourceFile: File): File? {
        val fileName = sourceFile.name
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Cubiq")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    sourceFile.inputStream().use { input ->
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            input.copyTo(output)
                        }
                    }
                    context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
                    return File(
                        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Cubiq"),
                        fileName
                    )
                }
            }
        }

        var exportedFile: File? = null
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Cubiq")
        if (!dir.exists()) dir.mkdirs()
        val destFile = File(dir, fileName)
        try {
            sourceFile.inputStream().use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0) {
                exportedFile = destFile
            }
        } catch (e: Exception) {
            Log.w(TAG, "Direct public Movies copy warning: ${e.message}")
        }

        if (exportedFile == null || !exportedFile.exists() || exportedFile.length() == 0L) {
            val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "Cubiq").apply { if (!exists()) mkdirs() }
            val fallbackFile = File(fallbackDir, fileName)
            runCatching {
                sourceFile.inputStream().use { input ->
                    FileOutputStream(fallbackFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (fallbackFile.exists() && fallbackFile.length() > 0) {
                    exportedFile = fallbackFile
                }
            }
        }

        if (exportedFile != null) {
            MediaScannerConnection.scanFile(context, arrayOf(exportedFile.absolutePath), arrayOf("video/mp4"), null)
        }
        return exportedFile ?: if (sourceFile.exists() && sourceFile.length() > 0) sourceFile else null
    }

    override fun onDestroy() {
        stopRecordingSession()
        try {
            mediaProjection?.stop()
        } catch (_: Exception) {}
        mediaProjection = null
        CubiqScreenRecorder.isProjectionActive = false
        super.onDestroy()
    }
}
