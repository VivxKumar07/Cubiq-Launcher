package com.movtery.zalithlauncher.utils.capture

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

internal class DualTrackMuxerCoordinator(
    private val muxer: MediaMuxer,
    private var expectAudio: Boolean
) {
    private val lock = Object()
    private var videoTrack = -1
    private var audioTrack = -1
    @Volatile var started = false
        private set
    private var stopped = false
    private val firstPtsUsByTrack = HashMap<Int, Long>()

    fun addVideoTrack(format: MediaFormat): Int {
        synchronized(lock) {
            if (videoTrack >= 0) return videoTrack
            videoTrack = muxer.addTrack(format)
            tryStartLocked()
            return videoTrack
        }
    }

    fun addAudioTrack(format: MediaFormat): Int {
        synchronized(lock) {
            if (audioTrack >= 0) return audioTrack
            audioTrack = muxer.addTrack(format)
            tryStartLocked()
            return audioTrack
        }
    }

    fun disableAudioExpectation() {
        synchronized(lock) {
            expectAudio = false
            tryStartLocked()
        }
    }

    private fun tryStartLocked() {
        if (!started && !stopped && videoTrack >= 0 && (!expectAudio || audioTrack >= 0)) {
            muxer.start()
            started = true
            lock.notifyAll()
        }
    }

    fun waitForMuxerStart(timeoutMs: Long = 1500L): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        synchronized(lock) {
            while (!started && !stopped) {
                val rem = deadline - System.currentTimeMillis()
                if (rem <= 0L) break
                try {
                    lock.wait(rem)
                } catch (_: InterruptedException) {
                    break
                }
            }
            return started
        }
    }

    fun writeSample(trackIndex: Int, buffer: ByteBuffer, info: MediaCodec.BufferInfo) {
        if (trackIndex < 0 || stopped) return
        synchronized(lock) {
            if (!started || stopped) return
            val basePts = firstPtsUsByTrack.getOrPut(trackIndex) { info.presentationTimeUs }
            val normalizedPts = (info.presentationTimeUs - basePts).coerceAtLeast(0L)
            val normalizedInfo = MediaCodec.BufferInfo().apply {
                set(info.offset, info.size, normalizedPts, info.flags)
            }
            muxer.writeSampleData(trackIndex, buffer, normalizedInfo)
        }
    }

    fun stopAndRelease() {
        synchronized(lock) {
            stopped = true
            lock.notifyAll()
            if (started) {
                runCatching { muxer.stop() }
                started = false
            }
            runCatching { muxer.release() }
        }
    }
}

internal object CubiqAudioCapture {
    private const val TAG = "CubiqAudioCapture"
    private const val SAMPLE_RATE = 44100
    private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_STEREO
    private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT

    fun hasAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun startAudioCapture(
        context: Context,
        projection: MediaProjection?,
        coordinator: DualTrackMuxerCoordinator,
        stopFlag: AtomicBoolean,
        startTimeNs: Long,
        includeMic: Boolean = false
    ): Thread? {
        if (!hasAudioPermission(context)) {
            coordinator.disableAudioExpectation()
            return null
        }

        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
            .coerceAtLeast(4096)

        val audioRecord = createAudioRecord(projection, minBuf * 2, includeMic)
        if (audioRecord == null) {
            coordinator.disableAudioExpectation()
            return null
        }

        val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, 2).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, minBuf * 2)
        }

        val audioCodec = try {
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Audio codec init failed: ${t.message}")
            runCatching { audioRecord.release() }
            coordinator.disableAudioExpectation()
            return null
        }

        return Thread({
            val pcmBuf = ByteArray(minBuf)
            val info = MediaCodec.BufferInfo()
            var audioTrack = -1
            var eosSent = false
            try {
                audioRecord.startRecording()
                while (!eosSent) {
                    val stopping = stopFlag.get()
                    val readBytes = if (!stopping) audioRecord.read(pcmBuf, 0, pcmBuf.size) else 0
                    if (readBytes > 0) {
                        val inIdx = audioCodec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = audioCodec.getInputBuffer(inIdx)
                            val safeLen = if (inBuf != null) readBytes.coerceAtMost(inBuf.capacity()) else 0
                            if (inBuf != null && safeLen > 0) {
                                inBuf.clear()
                                inBuf.put(pcmBuf, 0, safeLen)
                                val ptsUs = ((System.nanoTime() - startTimeNs) / 1000L).coerceAtLeast(0L)
                                audioCodec.queueInputBuffer(inIdx, 0, safeLen, ptsUs, 0)
                            } else {
                                audioCodec.queueInputBuffer(inIdx, 0, 0, 0L, 0)
                            }
                        }
                    } else if (stopping) {
                        val inIdx = audioCodec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val ptsUs = ((System.nanoTime() - startTimeNs) / 1000L).coerceAtLeast(0L)
                            audioCodec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            eosSent = true
                        }
                    }

                    while (true) {
                        val outIdx = audioCodec.dequeueOutputBuffer(info, 0L)
                        when {
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                audioTrack = coordinator.addAudioTrack(audioCodec.outputFormat)
                            }
                            outIdx >= 0 -> {
                                val outBuf = audioCodec.getOutputBuffer(outIdx)
                                if (outBuf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    if (!coordinator.started) {
                                        coordinator.waitForMuxerStart(800L)
                                    }
                                    outBuf.position(info.offset)
                                    outBuf.limit(info.offset + info.size)
                                    coordinator.writeSample(audioTrack, outBuf, info)
                                }
                                audioCodec.releaseOutputBuffer(outIdx, false)
                                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    eosSent = true
                                    break
                                }
                            }
                            else -> break
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Audio capture loop terminated: ${t.message}")
                coordinator.disableAudioExpectation()
            } finally {
                runCatching { audioRecord.stop() }
                runCatching { audioRecord.release() }
                runCatching { audioCodec.stop() }
                runCatching { audioCodec.release() }
            }
        }, "CubiqAudioCapture").also { it.start() }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(projection: MediaProjection?, bufferSize: Int, includeMic: Boolean): AudioRecord? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && projection != null && !includeMic) {
            runCatching {
                val config = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
                val rec = AudioRecord.Builder()
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AUDIO_FORMAT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(CHANNEL_CONFIG)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setAudioPlaybackCaptureConfig(config)
                    .build()
                if (rec.state == AudioRecord.STATE_INITIALIZED) return rec
                rec.release()
            }
            return null
        }
        if (!includeMic) return null
        return runCatching {
            val rec = AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize)
            if (rec.state == AudioRecord.STATE_INITIALIZED) rec else {
                rec.release()
                null
            }
        }.getOrNull()
    }
}
