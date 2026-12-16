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

    private val MIGRATION_V120_NOTE = 1
    fun startGameOnlyRecording(
        activity: Activity,
        fps: Int = 30,
        bitrate: Int = 8
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        if (isRecording || isGameOnlyRecording) return false
        if (activity.isFinishing || activity.isDestroyed) return false

        return try {
            val renderView = activity.findViewById<android.view.View?>(R.id.main_game_render_view)
            val surfaceView = renderView as? SurfaceView
            val useSurfaceView = surfaceView != null && surfaceView.width > 0 && surfaceView.height > 0 && surfaceView.holder.surface?.isValid == true
            if (!useSurfaceView) {
                return false
            }
            val srcW = surfaceView!!.width.coerceAtLeast(2)
            val srcH = surfaceView.height.coerceAtLeast(2)

            val scale = if (srcW > 1280) 1280f / srcW.toFloat() else 1f
            val encW = ((srcW * scale).toInt() and 1.inv()).coerceAtLeast(2)
            val encH = ((srcH * scale).toInt() and 1.inv()).coerceAtLeast(2)
            val targetFps = fps.coerceIn(15, 60)
            val intervalMs = (1000L / targetFps).coerceAtLeast(16L)

            val tempDir = File(activity.cacheDir, "recordings").apply { if (!exists()) mkdirs() }
            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val tempFile = File(tempDir, "Cubiq_Game_$timeStamp.mp4")
            gameOnlyOutputFile = tempFile

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, encW, encH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate.coerceIn(2, 50) * 1_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, targetFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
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

            val muxThread = Thread({
                val bufferInfo = MediaCodec.BufferInfo()
                var trackIndex = -1
                try {
                    while (true) {
                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                        when {
                            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                                // keep waiting for frames or EOS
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
                } finally {
                    coordinator.stopAndRelease()
                    runCatching { codec.stop() }
                    runCatching { codec.release() }
                    runCatching { inputSurface.release() }
                    gameOnlyCodec = null
                    gameOnlyInputSurface = null
                    isGameOnlyRecording = false
                    updateRecordingStatus(false)

                    val finalOut = if (tempFile.exists() && tempFile.length() > 0L) {
                        exportVideoToGallery(activity.applicationContext, tempFile)
                    } else null
                    Handler(Looper.getMainLooper()).post {
                        notifyRecordingFinished(finalOut)
                    }
                }
            }, "CubiqGameMuxer").also { it.start() }
            gameOnlyMuxThread = muxThread

            val handlerThread = HandlerThread("CubiqGameRecorder").also { it.start() }
            gameOnlyThread = handlerThread
            val handler = Handler(handlerThread.looper)
            val bitmap = Bitmap.createBitmap(srcW, srcH, Bitmap.Config.ARGB_8888)
            val destRect = Rect(0, 0, encW, encH)
            val drawPaint = Paint(Paint.FILTER_BITMAP_FLAG)
            val copyInFlight = AtomicBoolean(false)

            val frameTick = object : Runnable {
                override fun run() {
                    if (stopGameOnlyRequested.get()) {
                        runCatching { codec.signalEndOfInputStream() }
                        handlerThread.quitSafely()
                        return
                    }
                    if (!copyInFlight.getAndSet(true)) {
                        try {
                            val onCopied = PixelCopy.OnPixelCopyFinishedListener { result ->
                                try {
                                    if (result == PixelCopy.SUCCESS && !stopGameOnlyRequested.get()) {
                                        val canvas = inputSurface.lockCanvas(null)
                                        try {
                                            canvas.drawBitmap(bitmap, null, destRect, drawPaint)
                                        } finally {
                                            inputSurface.unlockCanvasAndPost(canvas)
                                        }
                                    }
                                } catch (_: Throwable) {
                                } finally {
                                    copyInFlight.set(false)
                                }
                            }
                            if (useSurfaceView && surfaceView != null && surfaceView.holder.surface?.isValid == true) {
                                PixelCopy.request(surfaceView, bitmap, onCopied, handler)
                            } else if (!activity.isFinishing && !activity.isDestroyed && activity.window?.decorView?.isAttachedToWindow == true) {
                                PixelCopy.request(activity.window, bitmap, onCopied, handler)
                            } else {
                                copyInFlight.set(false)
                            }
                        } catch (_: Throwable) {
                            copyInFlight.set(false)
                        }
                    }
                    if (!stopGameOnlyRequested.get()) {
                        handler.postDelayed(this, intervalMs)
                    }
                }
            }
            handler.post(frameTick)
            true
        } catch (e: Throwable) {
            e.printStackTrace()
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
        val renderView = activity.findViewById<android.view.View?>(R.id.main_game_render_view)
        val surfaceView = renderView as? SurfaceView
        val useSurfaceView = com.movtery.zalithlauncher.setting.AllSettings.hudRecordGameOnly.getValue() &&
            surfaceView != null && surfaceView.width > 0 && surfaceView.height > 0 && surfaceView.holder.surface?.isValid == true

        val width = (if (useSurfaceView) surfaceView!!.width else decorView.width).coerceAtLeast(1)
        val height = (if (useSurfaceView) surfaceView!!.height else decorView.height).coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val onCopyDone = PixelCopy.OnPixelCopyFinishedListener { result ->
                if (result == PixelCopy.SUCCESS) {
                    val file = saveBitmap(activity, bitmap)
                    onComplete(file)
                } else {
                    runCatching {
                        val c = android.graphics.Canvas(bitmap)
                        decorView.draw(c)
                        saveBitmap(activity, bitmap)
                    }.onSuccess { onComplete(it) }.onFailure { onComplete(null) }
                }
            }
            if (useSurfaceView) {
                PixelCopy.request(surfaceView!!, bitmap, onCopyDone, Handler(Looper.getMainLooper()))
            } else {
                val location = IntArray(2)
                decorView.getLocationInWindow(location)
                PixelCopy.request(
                    window,
                    Rect(location[0], location[1], location[0] + width, location[1] + height),
                    bitmap,
                    onCopyDone,
                    Handler(Looper.getMainLooper())
                )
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
