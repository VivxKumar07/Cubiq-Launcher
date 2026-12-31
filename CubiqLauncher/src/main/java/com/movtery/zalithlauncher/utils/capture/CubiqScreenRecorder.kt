package com.movtery.zalithlauncher.utils.capture

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.Surface
import android.view.SurfaceView
import android.view.TextureView
import android.view.Window
import androidx.compose.runtime.mutableStateOf
import com.movtery.zalithlauncher.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

object CubiqScreenRecorder {

    /**
     * Implemented by game activities that host a SurfaceView/TextureView without
     * R.id.main_game_render_view (ZL2/PE in VMActivity) or render directly to a
     * NativeActivity SurfaceHolder (HorizonActivity).
     */
    interface GameSurfaceProvider {
        fun getGameSurface(): Surface?
        fun getGameSurfaceSize(): Pair<Int, Int>?
        fun getGameTextureView(): TextureView? = null
    }

    private sealed class GameCaptureTarget(val width: Int, val height: Int) {
        class Texture(val view: TextureView, width: Int, height: Int) : GameCaptureTarget(width, height)
        class SurfaceRef(val surface: Surface, width: Int, height: Int) : GameCaptureTarget(width, height)
        class WindowRef(val window: Window, width: Int, height: Int) : GameCaptureTarget(width, height)
    }

    private fun resolveGameTarget(activity: Activity): GameCaptureTarget? {
        val renderView = activity.findViewById<android.view.View?>(R.id.main_game_render_view)
        val surfaceView = renderView as? SurfaceView
        if (surfaceView != null && surfaceView.width > 0 && surfaceView.height > 0 && surfaceView.holder.surface?.isValid == true) {
            return GameCaptureTarget.SurfaceRef(surfaceView.holder.surface, surfaceView.width, surfaceView.height)
        }
        val provider = activity as? GameSurfaceProvider
        val textureView = provider?.getGameTextureView()
        if (textureView != null && textureView.isAvailable && textureView.width > 0 && textureView.height > 0) {
            return GameCaptureTarget.Texture(textureView, textureView.width, textureView.height)
        }
        val surface = provider?.getGameSurface()?.takeIf { it.isValid }
        if (surface != null) {
            val size = provider.getGameSurfaceSize()
            val w = (size?.first ?: 0).takeIf { it > 0 } ?: activity.window?.decorView?.width ?: 0
            val h = (size?.second ?: 0).takeIf { it > 0 } ?: activity.window?.decorView?.height ?: 0
            if (w > 0 && h > 0) {
                return GameCaptureTarget.SurfaceRef(surface, w, h)
            }
        }
        val window = activity.window
        val decor = window?.decorView
        if (window != null && decor != null && decor.isAttachedToWindow && decor.width > 0 && decor.height > 0) {
            return GameCaptureTarget.WindowRef(window, decor.width, decor.height)
        }
        return null
    }

    @Volatile
    var lastError: String? = null
        private set

    private val _isRecordingFlow = MutableStateFlow(false)
    val isRecordingFlow: StateFlow<Boolean> = _isRecordingFlow.asStateFlow()

    val recordingState = mutableStateOf(false)

    val isRecording: Boolean
        get() = _isRecordingFlow.value

    var onFinishedCallback: ((File?) -> Unit)? = null

    private var cachedResultCode: Int? = null
    private var cachedResultData: Intent? = null

    @Volatile
    var isProjectionActive: Boolean = false

    @Volatile
    private var isGameOnlyRecording: Boolean = false
    private val stopGameOnlyRequested = AtomicBoolean(false)
    private var gameOnlyThread: HandlerThread? = null
    private var gameOnlyMuxThread: Thread? = null
    private var gameOnlyCodec: MediaCodec? = null
    private var gameOnlyInputSurface: Surface? = null
    private var gameOnlyOutputFile: File? = null

    private fun configureAvcEncoder(
        encW: Int,
        encH: Int,
        targetFps: Int,
        bitrateMbps: Int
    ): Triple<MediaCodec, Int, Int>? {
        val isLandscape = encW >= encH
        val candidates = listOf(
            encW to encH,
            (if (isLandscape) 1280 else 720) to (if (isLandscape) 720 else 1280),
            (if (isLandscape) 854 else 480) to (if (isLandscape) 480 else 854)
        ).distinct()
        for ((wRaw, hRaw) in candidates) {
            val w = (wRaw and 1.inv()).coerceAtLeast(2)
            val h = (hRaw and 1.inv()).coerceAtLeast(2)
            var codec: MediaCodec? = null
            try {
                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, bitrateMbps.coerceIn(2, 50) * 1_000_000)
                    setInteger(MediaFormat.KEY_FRAME_RATE, targetFps)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                }
                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                return Triple(codec, w, h)
            } catch (t: Throwable) {
                android.util.Log.w("CubiqScreenRecorder", "Encoder init failed for ${w}x${h}: ${t.message}")
                runCatching { codec?.release() }
            }
        }
        return null
    }

    fun startGameOnlyRecording(
        activity: Activity,
        fps: Int = 30,
        bitrate: Int = 8
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            lastError = "Requires Android 8.0 or newer"
            return false
        }
        if (isRecording || isGameOnlyRecording) return false
        if (activity.isFinishing || activity.isDestroyed) return false
        lastError = null

        return try {
            val initialTarget = resolveGameTarget(activity) ?: run {
                lastError = "No active game surface found"
                return false
            }
            val srcW = initialTarget.width.coerceAtLeast(2)
            val srcH = initialTarget.height.coerceAtLeast(2)

            val scale = if (maxOf(srcW, srcH) > 1280) 1280f / maxOf(srcW, srcH).toFloat() else 1f
            val requestedW = ((srcW * scale).toInt() and 1.inv()).coerceAtLeast(2)
            val requestedH = ((srcH * scale).toInt() and 1.inv()).coerceAtLeast(2)
            val targetFps = fps.coerceIn(15, 60)
            val intervalMs = (1000L / targetFps).coerceAtLeast(16L)

            val encoderSetup = configureAvcEncoder(requestedW, requestedH, targetFps, bitrate) ?: run {
                lastError = "Hardware video encoder unavailable"
                return false
            }
            val codec = encoderSetup.first
            val encW = encoderSetup.second
            val encH = encoderSetup.third

            val tempDir = File(activity.cacheDir, "recordings").apply { if (!exists()) mkdirs() }
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val tempFile = File(tempDir, "Cubiq_Game_$timeStamp.mp4")
            gameOnlyOutputFile = tempFile

            val inputSurface = codec.createInputSurface()
            codec.start()

            val muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val includeMic = (com.movtery.zalithlauncher.setting.AllSettings.recordAudioSource.getValue().let { it == "both" || it == "mic" })
            val hasAudioPerm = includeMic && CubiqAudioCapture.hasAudioPermission(activity)
            val coordinator = DualTrackMuxerCoordinator(muxer, expectAudio = hasAudioPerm)
            gameOnlyCodec = codec
            gameOnlyInputSurface = inputSurface
            stopGameOnlyRequested.set(false)
            isGameOnlyRecording = true
            updateRecordingStatus(true)

            val framesEncoded = java.util.concurrent.atomic.AtomicInteger(0)
            val startNs = System.nanoTime()
            val audioThread = if (hasAudioPerm) {
                CubiqAudioCapture.startAudioCapture(
                    context = activity.applicationContext,
                    projection = null,
                    coordinator = coordinator,
                    stopFlag = stopGameOnlyRequested,
                    startTimeNs = startNs,
                    includeMic = true
                )
            } else null

            // Capture directly at encoder resolution (encW x encH) to minimize GPU readback & CPU overhead.
            val bitmap = Bitmap.createBitmap(encW, encH, Bitmap.Config.ARGB_8888)
            val destRect = Rect(0, 0, encW, encH)
            val drawPaint = Paint(Paint.FILTER_BITMAP_FLAG)
            val copyInFlight = AtomicBoolean(false)
            val surfaceFailures = java.util.concurrent.atomic.AtomicInteger(0)
            val forceWindowCapture = AtomicBoolean(false)
            val handlerThread = HandlerThread("CubiqGameRecorder").also { it.start() }
            gameOnlyThread = handlerThread
            val handler = Handler(handlerThread.looper)

            fun postBitmapFrame() {
                if (stopGameOnlyRequested.get()) return
                try {
                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        canvas.drawBitmap(bitmap, null, destRect, drawPaint)
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    framesEncoded.incrementAndGet()
                } catch (t: Throwable) {
                    android.util.Log.w("CubiqScreenRecorder", "Failed to post frame to encoder: ${t.message}")
                }
            }

            val frameTick = object : Runnable {
                override fun run() {
                    if (stopGameOnlyRequested.get()) {
                        runCatching { codec.signalEndOfInputStream() }
                        handlerThread.quitSafely()
                        return
                    }
                    if (!copyInFlight.getAndSet(true)) {
                        try {
                            val currentTarget = resolveGameTarget(activity) ?: initialTarget
                            val onCopied = PixelCopy.OnPixelCopyFinishedListener { result ->
                                try {
                                    if (result == PixelCopy.SUCCESS) {
                                        surfaceFailures.set(0)
                                        postBitmapFrame()
                                    } else {
                                        val fails = surfaceFailures.incrementAndGet()
                                        if (fails == 1 || fails % 30 == 0) {
                                            android.util.Log.w("CubiqScreenRecorder", "PixelCopy failed (code=$result, count=$fails)")
                                        }
                                        // If direct Surface PixelCopy keeps failing (common on Vulkan/ANGLE NativeActivity),
                                        // automatically fall back to capturing the activity window.
                                        if (fails >= 3 && currentTarget is GameCaptureTarget.SurfaceRef && !forceWindowCapture.getAndSet(true)) {
                                            android.util.Log.i("CubiqScreenRecorder", "Falling back to window PixelCopy for recording")
                                        }
                                    }
                                } finally {
                                    copyInFlight.set(false)
                                }
                            }

                            when {
                                currentTarget is GameCaptureTarget.Texture && currentTarget.view.isAvailable -> {
                                    val copied = runCatching { currentTarget.view.getBitmap(bitmap) }.getOrNull()
                                    if (copied != null) {
                                        postBitmapFrame()
                                    }
                                    copyInFlight.set(false)
                                }
                                !forceWindowCapture.get() && currentTarget is GameCaptureTarget.SurfaceRef && currentTarget.surface.isValid -> {
                                    PixelCopy.request(currentTarget.surface, bitmap, onCopied, handler)
                                }
                                !activity.isFinishing && !activity.isDestroyed && activity.window?.decorView?.isAttachedToWindow == true -> {
                                    PixelCopy.request(activity.window, bitmap, onCopied, handler)
                                }
                                else -> {
                                    copyInFlight.set(false)
                                }
                            }
                        } catch (t: Throwable) {
                            android.util.Log.w("CubiqScreenRecorder", "Frame capture tick error: ${t.message}")
                            copyInFlight.set(false)
                        }
                    }
                    if (!stopGameOnlyRequested.get()) {
                        handler.postDelayed(this, intervalMs)
                    } else {
                        runCatching { codec.signalEndOfInputStream() }
                        handlerThread.quitSafely()
                    }
                }
            }
            handler.post(frameTick)

            val muxThread = Thread({
                val bufferInfo = MediaCodec.BufferInfo()
                var trackIndex = -1
                var stopDeadlineMs = 0L
                try {
                    while (true) {
                        if (stopGameOnlyRequested.get()) {
                            if (stopDeadlineMs == 0L) {
                                stopDeadlineMs = System.currentTimeMillis() + 2500L
                            } else if (System.currentTimeMillis() >= stopDeadlineMs) {
                                android.util.Log.w("CubiqScreenRecorder", "Muxer EOS timeout after stop (frames=${framesEncoded.get()})")
                                break
                            }
                        }
                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 20_000L)
                        when {
                            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                                if (stopGameOnlyRequested.get() && framesEncoded.get() == 0) {
                                    break
                                }
                            }
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                trackIndex = coordinator.addVideoTrack(codec.outputFormat)
                            }
                            outIdx >= 0 -> {
                                val encodedData = codec.getOutputBuffer(outIdx)
                                if (encodedData != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    if (!coordinator.started) {
                                        if (!coordinator.waitForMuxerStart(600L)) {
                                            coordinator.disableAudioExpectation()
                                            coordinator.waitForMuxerStart(300L)
                                        }
                                    }
                                    if (trackIndex >= 0) {
                                        encodedData.position(bufferInfo.offset)
                                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                        coordinator.writeSample(trackIndex, encodedData, bufferInfo)
                                    }
                                }
                                codec.releaseOutputBuffer(outIdx, false)
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    break
                                }
                            }
                        }
                    }
                    runCatching { audioThread?.join(1500L) }
                } catch (e: Exception) {
                    e.printStackTrace()
                    lastError = e.message ?: "Encoder error"
                } finally {
                    runCatching { handlerThread.quitSafely(); handlerThread.join(1000L) }
                    runCatching { if (!copyInFlight.get()) bitmap.recycle() }
                    coordinator.stopAndRelease()
                    runCatching { codec.stop() }
                    runCatching { codec.release() }
                    runCatching { inputSurface.release() }
                    gameOnlyCodec = null
                    gameOnlyInputSurface = null
                    gameOnlyThread = null
                    isGameOnlyRecording = false
                    updateRecordingStatus(false)

                    val finalOut = if (framesEncoded.get() > 0 && tempFile.exists() && tempFile.length() > 0L) {
                        exportVideoToGallery(activity.applicationContext, tempFile)
                    } else {
                        if (framesEncoded.get() == 0) {
                            lastError = "No frames could be captured from this renderer"
                        }
                        runCatching { tempFile.delete() }
                        null
                    }
                    Handler(Looper.getMainLooper()).post {
                        notifyRecordingFinished(finalOut)
                    }
                }
            }, "CubiqGameMuxer").also { it.start() }
            gameOnlyMuxThread = muxThread
            true
        } catch (e: Throwable) {
            e.printStackTrace()
            lastError = e.message ?: "Failed to start recording"
            isGameOnlyRecording = false
            updateRecordingStatus(false)
            false
        }
    }

    private fun exportVideoToGallery(context: Context, sourceFile: File): File? {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, sourceFile.name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Cubiq")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                    }
                    val update = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    context.contentResolver.update(uri, update, null, null)
                    runCatching { sourceFile.delete() }
                    return File(
                        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Cubiq"),
                        sourceFile.name
                    )
                }
            }
            val moviesDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Cubiq")
            if (!moviesDir.exists()) moviesDir.mkdirs()
            val destFile = File(moviesDir, sourceFile.name)
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { out -> input.copyTo(out) }
            }
            if (destFile.exists() && destFile.length() > 0L) {
                runCatching { sourceFile.delete() }
                MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf("video/mp4"), null)
                return destFile
            }
        } catch (_: Throwable) {}
        return sourceFile
    }

    fun hasCachedPermission(): Boolean = isProjectionActive || (cachedResultCode != null && cachedResultData != null)

    fun setCachedPermission(resultCode: Int, data: Intent) {
        cachedResultCode = resultCode
        cachedResultData = Intent(data)
    }

    fun clearCachedPermission() {
        cachedResultCode = null
        cachedResultData = null
    }

    private fun getRecordServiceClass(): Class<*> {
        val processName = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                android.app.Application.getProcessName()
            } else {
                java.io.File("/proc/self/cmdline").readText().trim()
            }
        } catch (_: Exception) { "" }
        return when {
            processName.endsWith(":game") -> GameScreenRecordService::class.java
            processName.endsWith(":horizon") -> HorizonScreenRecordService::class.java
            else -> CubiqScreenRecordService::class.java
        }
    }

    fun startRecordingWithCache(
        context: Context,
        resWidth: Int = 0,
        resHeight: Int = 0,
        fps: Int = 30,
        bitrate: Int = 6
    ): Boolean {
        if (isProjectionActive) {
            return try {
                val serviceIntent = Intent(context, getRecordServiceClass()).apply {
                    action = CubiqScreenRecordService.ACTION_START
                    putExtra(CubiqScreenRecordService.EXTRA_FPS, fps)
                    putExtra(CubiqScreenRecordService.EXTRA_BITRATE, bitrate)
                    putExtra(CubiqScreenRecordService.EXTRA_WIDTH, resWidth)
                    putExtra(CubiqScreenRecordService.EXTRA_HEIGHT, resHeight)
                    putExtra(CubiqScreenRecordService.EXTRA_INCLUDE_MIC, (com.movtery.zalithlauncher.setting.AllSettings.recordAudioSource.getValue().let { it == "both" || it == "mic" }))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
        val code = cachedResultCode ?: return false
        val data = cachedResultData ?: return false
        return startRecording(context, code, Intent(data), resWidth, resHeight, fps, bitrate)
    }

    internal fun updateRecordingStatus(recording: Boolean) {
        _isRecordingFlow.value = recording
        recordingState.value = recording
    }

    internal fun notifyRecordingFinished(file: File?) {
        updateRecordingStatus(false)
        onFinishedCallback?.invoke(file)
    }

    fun takeScreenshot(activity: Activity, onComplete: (File?) -> Unit) {
        val window = activity.window ?: return onComplete(null)
        val decorView = window.decorView
        val gameTarget = if (com.movtery.zalithlauncher.setting.AllSettings.hudRecordGameOnly.getValue()) {
            resolveGameTarget(activity)
        } else null

        val width = (gameTarget?.width ?: decorView.width).coerceAtLeast(1)
        val height = (gameTarget?.height ?: decorView.height).coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val mainHandler = Handler(Looper.getMainLooper())

        fun copyFromWindow() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && decorView.isAttachedToWindow) {
                val wBmp = Bitmap.createBitmap(decorView.width.coerceAtLeast(1), decorView.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                val location = IntArray(2)
                decorView.getLocationInWindow(location)
                PixelCopy.request(
                    window,
                    Rect(location[0], location[1], location[0] + wBmp.width, location[1] + wBmp.height),
                    wBmp,
                    { result ->
                        if (result == PixelCopy.SUCCESS) {
                            onComplete(saveBitmap(activity, wBmp))
                        } else {
                            runCatching {
                                val c = android.graphics.Canvas(wBmp)
                                decorView.draw(c)
                                saveBitmap(activity, wBmp)
                            }.onSuccess { onComplete(it) }.onFailure { onComplete(null) }
                        }
                    },
                    mainHandler
                )
            } else {
                runCatching {
                    val c = android.graphics.Canvas(bitmap)
                    decorView.draw(c)
                    saveBitmap(activity, bitmap)
                }.onSuccess { onComplete(it) }.onFailure { onComplete(null) }
            }
        }

        if (gameTarget is GameCaptureTarget.Texture && gameTarget.view.isAvailable) {
            val copied = runCatching { gameTarget.view.getBitmap(bitmap) }.getOrNull()
            if (copied != null) {
                onComplete(saveBitmap(activity, copied))
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (gameTarget is GameCaptureTarget.SurfaceRef && gameTarget.surface.isValid) {
                PixelCopy.request(gameTarget.surface, bitmap, { result ->
                    if (result == PixelCopy.SUCCESS) {
                        onComplete(saveBitmap(activity, bitmap))
                    } else {
                        copyFromWindow()
                    }
                }, mainHandler)
            } else {
                copyFromWindow()
            }
        } else {
            @Suppress("DEPRECATION")
            decorView.isDrawingCacheEnabled = true
            @Suppress("DEPRECATION")
            val cache = decorView.drawingCache
            val file = if (cache != null) saveBitmap(activity, cache) else null
            @Suppress("DEPRECATION")
            decorView.isDrawingCacheEnabled = false
            onComplete(file)
        }
    }

    private fun saveBitmap(context: Context, bitmap: Bitmap): File? {
        return try {
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "Screenshot_$timeStamp.png"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Cubiq")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    val out = context.contentResolver.openOutputStream(uri) ?: return null
                    out.use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                        it.flush()
                    }
                    context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                    return File(
                        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Cubiq"),
                        fileName
                    )
                }
            }

            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Cubiq")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun startRecording(
        context: Context,
        resultCode: Int,
        data: Intent,
        resWidth: Int = 0,
        resHeight: Int = 0,
        fps: Int = 30,
        bitrate: Int = 6
    ): Boolean {
        setCachedPermission(resultCode, data)
        return try {
            val serviceIntent = Intent(context, getRecordServiceClass()).apply {
                action = CubiqScreenRecordService.ACTION_START
                putExtra(CubiqScreenRecordService.EXTRA_RESULT_CODE, resultCode)
                putExtra(CubiqScreenRecordService.EXTRA_RESULT_DATA, data)
                putExtra(CubiqScreenRecordService.EXTRA_FPS, fps)
                putExtra(CubiqScreenRecordService.EXTRA_BITRATE, bitrate)
                putExtra(CubiqScreenRecordService.EXTRA_WIDTH, resWidth)
                putExtra(CubiqScreenRecordService.EXTRA_HEIGHT, resHeight)
                putExtra(CubiqScreenRecordService.EXTRA_INCLUDE_MIC, (com.movtery.zalithlauncher.setting.AllSettings.recordAudioSource.getValue().let { it == "both" || it == "mic" }))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun stopRecording(context: Context) {
        if (isGameOnlyRecording) {
            stopGameOnlyRequested.set(true)
            return
        }
        try {
            val serviceIntent = Intent(context, getRecordServiceClass()).apply {
                action = CubiqScreenRecordService.ACTION_STOP
            }
            context.startService(serviceIntent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun release(context: Context) {
        if (isGameOnlyRecording) {
            stopGameOnlyRequested.set(true)
        }
        clearCachedPermission()
        try {
            val serviceIntent = Intent(context, getRecordServiceClass()).apply {
                action = CubiqScreenRecordService.ACTION_RELEASE
            }
            context.startService(serviceIntent)
        } catch (_: Exception) {}
    }
}
