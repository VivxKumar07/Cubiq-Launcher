package com.movtery.zalithlauncher.ui.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import java.util.concurrent.atomic.AtomicBoolean

object MinecraftSoundHelper {
    private var appContext: Context? = null
    private var audioManager: AudioManager? = null
    private var soundPool: SoundPool? = null
    private var clickSoundId: Int = 0
    private var lastStreamId: Int = 0
    private var lastPlayMs: Long = 0L
    private var lastHapticMs: Long = 0L
    private val isLoaded = AtomicBoolean(false)

    /** Global volume 0f..1f controlled by Sound Settings / Customization tab */
    @Volatile var clickVolume: Float = 0.85f
    /** Optional hook overridden by CubiqUiAudio to play pack-specific synthesized/custom sounds */
    var customClickPlayer: (() -> Boolean)? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        if (audioManager == null) {
            audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }
        if (soundPool != null) return
        try {
            // UI clicks ride the media stream, so the hardware volume rocker (and a
            // muted device) silences them exactly like launcher music.
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val pool = SoundPool.Builder()
                .setMaxStreams(2)
                .setAudioAttributes(audioAttributes)
                .build()

            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0 && sampleId == clickSoundId) {
                    isLoaded.set(true)
                }
            }

            clickSoundId = pool.load(context.applicationContext, R.raw.minecraft_click, 1)
            soundPool = pool
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * True when the device media stream is muted (volume rocker all the way down).
     * Launcher clicks are mixed on the media stream, so honour the same meter the
     * rest of the phone uses instead of playing through the untouched system stream.
     */
    fun isDeviceAudioMuted(): Boolean {
        val am = audioManager
            ?: (appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.also { audioManager = it }
            ?: return false
        return runCatching {
            am.getStreamVolume(AudioManager.STREAM_MUSIC) <= 0
        }.getOrDefault(false)
    }

    fun performUiHaptic() {
        if (!CubiqCustomizationManager.state.hapticsEnabled) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastHapticMs < 45L) return
        lastHapticMs = now
        val ctx = appContext ?: return
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                } else {
                    vibrator.vibrate(VibrationEffect.createOneShot(14L, 120))
                }
            }
        }
    }

    fun playClickSound() {
        performUiHaptic()
        if (isDeviceAudioMuted()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayMs < 75L) return
        lastPlayMs = now

        val customHook = customClickPlayer
        if (customHook != null) {
            if (customHook.invoke()) return
        } else {
            if (!AllSettings.launcherClickSound.getValue()) return
        }

        try {
            val pool = soundPool ?: return
            if (!isLoaded.get()) return
            if (lastStreamId != 0) {
                runCatching { pool.stop(lastStreamId) }
            }
            val vol = clickVolume.coerceIn(0f, 1f)
            lastStreamId = pool.play(clickSoundId, vol, vol, 1, 0, 1.0f)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
