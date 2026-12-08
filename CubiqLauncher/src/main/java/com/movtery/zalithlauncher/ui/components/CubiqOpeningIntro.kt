package com.movtery.zalithlauncher.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private val CubicInEasing = CubicBezierEasing(0.32f, 0.0f, 0.67f, 0.0f)
private val GravityFallEasing = CubicBezierEasing(0.55f, 0.0f, 1.0f, 0.45f)

/**
 * Cold-launch beaty intro animation:
 * 1) Logo rises from downwards with cubic-in animation, "CUBIQ LAUNCHER" rises smoothly from bottom.
 * 2) Plays a beaty build-up track with a bass drop at ~950ms.
 * 3) On the drop, every element falls downward together.
 * 4) Transitions into the Millida-style pixel dissolve wave.
 */
@Composable
fun CubiqOpeningIntroOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val customState = CubiqCustomizationManager.state
    val colors = remember(customState.themePackId, customState.accentId, customState.customAccentHex) {
        customState.resolveColors()
    }
    var dissolving by remember { mutableStateOf(false) }

    val logoOffsetY = remember { Animatable(130f) }
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.84f) }

    val textOffsetY = remember { Animatable(72f) }
    val textAlpha = remember { Animatable(0f) }

    val dropFallOffsetY = remember { Animatable(0f) }
    val dropFallAlpha = remember { Animatable(1f) }
    val dropFallRotate = remember { Animatable(0f) }

    val waveProgress = remember { Animatable(0f) }
    val introAudio = remember { IntroBeatPlayer() }

    DisposableEffect(Unit) {
        onDispose { introAudio.stop() }
    }

    LaunchedEffect(Unit) {
        if (!MinecraftSoundHelper.isDeviceAudioMuted()) {
            launch(Dispatchers.Default) {
                introAudio.play(volumePct = customState.soundVolumePct.coerceAtLeast(65))
            }
        }

        // Phase 1: Logo rises from bottom with cubic-in, text rises smoothly from bottom
        launch {
            logoAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            logoOffsetY.animateTo(0f, tween(520, easing = CubicInEasing))
        }
        launch {
            logoScale.animateTo(1f, tween(540, easing = FastOutSlowInEasing))
        }
        launch {
            delay(140L)
            launch { textAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
            textOffsetY.animateTo(0f, tween(560, easing = FastOutSlowInEasing))
        }

        // Phase 2: Hold so text is clearly readable, then at the beat drop (~1900ms), every element falls downward
        delay(1900L)
        val fallJob = launch {
            launch { dropFallOffsetY.animateTo(340f, tween(480, easing = GravityFallEasing)) }
            launch { dropFallRotate.animateTo(5.5f, tween(480, easing = GravityFallEasing)) }
            launch {
                delay(160L)
                dropFallAlpha.animateTo(0f, tween(320, easing = CubicInEasing))
            }
        }
        fallJob.join()

        // Phase 3: Millida-style pixel dissolve reveals the launcher
        dissolving = true
        waveProgress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        onFinished()
    }

    val bgTop = lerp(colors.accent, Color(0xFF0C0E12), 0.88f)
    val bgBottom = Color(0xFF0A0B0E)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    introAudio.stop()
                    onFinished()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (!dissolving) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(bgTop, bgBottom))),
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = 36.dp.toPx()
                val cols = (size.width / cell).toInt() + 1
                val rows = (size.height / cell).toInt() + 1
                val tint = colors.accent.copy(alpha = 0.055f)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        if (((r * 7 + c * 13) and 7) == 0) {
                            drawRect(
                                color = tint,
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell - 2f, cell - 2f),
                            )
                        }
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        translationY = dropFallOffsetY.value * density
                        rotationZ = dropFallRotate.value
                        alpha = dropFallAlpha.value
                    },
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .graphicsLayer {
                            translationY = logoOffsetY.value * density
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_cubiq_emblem),
                        contentDescription = "Cubiq Launcher",
                        modifier = Modifier.size(64.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer {
                        translationY = textOffsetY.value * density
                        alpha = textAlpha.value
                    },
                ) {
                    Text(
                        text = "CUBIQ LAUNCHER",
                        color = Color.White,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = 2.sp,
                    )

                    Text(
                        text = if (customState.isSantaThemeActive) "SANTA EDITION • JAVA & CUBIQ" else "MINECRAFT JAVA & CUBIQ EDITION",
                        color = colors.accentText,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.2.sp,
                    )
                }
            }
        } else {
            val dissolveWave = remember(colors.accent) {
                CubiqWaveInstance(
                    tone = CubiqWaveTone(
                        fill = bgTop,
                        flash = lerp(colors.accent, Color.White, 0.35f),
                    ),
                    seed = 777,
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCubiqPixelDissolve(dissolveWave, waveProgress.value * 290f)
            }
        }
    }
}

private class IntroBeatPlayer {
    @Volatile
    private var track: AudioTrack? = null
    @Volatile
    private var stopped = false

    fun play(volumePct: Int) {
        if (stopped) return
        val sampleRate = 22050
        val durationSec = 2.45
        val totalSamples = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(totalSamples)
        val masterGain = (volumePct.coerceIn(10, 100) / 100.0) * 14500.0
        val dropTime = 1.90

        // Build-up kick/snare hits + heavy drop at 1.90s
        val kickTimes = doubleArrayOf(0.0, 0.45, 0.90, 1.35, 1.65, 1.90)
        val hatTimes = doubleArrayOf(0.22, 0.67, 1.12, 1.50, 1.78)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            var sample = 0.0

            // Rising synth pad before drop
            if (t < dropTime) {
                val rise = t / dropTime
                val f1 = 196.0 + rise * 130.0
                val f2 = 293.66 + rise * 195.0
                val env = (t / 0.15).coerceAtMost(1.0) * (0.28 + 0.32 * rise)
                sample += (sin(2.0 * PI * f1 * t) + 0.6 * sin(2.0 * PI * f2 * t)) * env * 0.42
            } else {
                // Warm drop chord (C4 + G4 + C5) + sub-bass boom
                val dt = t - dropTime
                val subFreq = 110.0 * exp(-dt * 4.5) + 48.0
                val subEnv = exp(-dt * 3.4)
                val chordEnv = exp(-dt * 2.8)
                sample += sin(2.0 * PI * subFreq * dt) * subEnv * 0.85
                sample += (
                    sin(2.0 * PI * 261.63 * dt) +
                        0.7 * sin(2.0 * PI * 392.00 * dt) +
                        0.5 * sin(2.0 * PI * 523.25 * dt)
                    ) * chordEnv * 0.32
            }

            // Punchy kicks
            for (kt in kickTimes) {
                if (t >= kt) {
                    val dt = t - kt
                    if (dt < 0.18) {
                        val isDropKick = kt >= dropTime - 0.01
                        val amp = if (isDropKick) 0.95 else 0.55
                        val freq = 140.0 * exp(-dt * 26.0) + 45.0
                        sample += sin(2.0 * PI * freq * dt) * exp(-dt * 16.0) * amp
                    }
                }
            }

            // Crisp rhythmic ticks
            for (ht in hatTimes) {
                if (t >= ht) {
                    val dt = t - ht
                    if (dt < 0.045) {
                        val tick = sin(2.0 * PI * 2400.0 * dt) * 0.5 + sin(2.0 * PI * 3700.0 * dt) * 0.5
                        sample += tick * exp(-dt * 85.0) * 0.22
                    }
                }
            }

            // Tail fade-out
            val tail = if (t > 2.20) ((2.45 - t) / 0.25).coerceIn(0.0, 1.0) else 1.0
            val v = (sample * masterGain * tail).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = v.toShort()
        }

        if (stopped) return
        runCatching {
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (stopped) {
                audioTrack.release()
                return
            }
            track = audioTrack
            audioTrack.write(pcm, 0, pcm.size)
            audioTrack.play()
        }
    }

    fun stop() {
        stopped = true
        val t = track
        track = null
        if (t != null) {
            runCatching {
                t.stop()
                t.release()
            }
        }
    }
}
