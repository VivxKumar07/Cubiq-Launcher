package com.movtery.zalithlauncher.utils.microphone

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.movtery.zalithlauncher.setting.AllSettings

/**
 * Coordinates in-game Android microphone readiness for Minecraft voice chat mods
 * (Simple Voice Chat, Plasmo Voice, OpenAL Soft OpenSL capture) without holding
 * an exclusive AudioRecord stream that would conflict with OpenAL capture.
 */
object CubiqMicManager {
    val micEnabledState = mutableStateOf(AllSettings.inGameMicEnabled.getValue())

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun setMicEnabled(context: Context, enabled: Boolean) {
        val allowed = if (enabled) hasMicPermission(context) else false
        AllSettings.inGameMicEnabled.save(allowed)
        micEnabledState.value = allowed
        applyAudioMode(context, allowed)
    }

    fun toggleMic(context: Context): Boolean {
        val next = !micEnabledState.value
        setMicEnabled(context, next)
        return micEnabledState.value
    }

    fun applyAudioMode(context: Context, enabled: Boolean) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            am.isMicrophoneMute = !enabled
            if (enabled) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
            } else if (am.mode == AudioManager.MODE_IN_COMMUNICATION) {
                am.mode = AudioManager.MODE_NORMAL
            }
        }
    }
}
