package com.movtery.zalithlauncher.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

private val CubicInEasing = CubicBezierEasing(0.32f, 0.0f, 0.67f, 0.0f)
private val ShatterZoomEasing = CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
private const val BEAT_DROP_MS = 1850L

private data class ShatterShard(
    val startOffsetX: Float,
    val startOffsetY: Float,
    val velocityX: Float,
    val velocityY: Float,
    val sizeDp: Float,
    val spinDeg: Float,
    val isAccent: Boolean,
    val delayFactor: Float,
)

/**
 * Dynamic cold-launch intro animation (works in both portrait and landscape):
 * 1) Cubiq Launcher logo rises from the bottom to the center.
 * 2) Once the logo reaches the middle, typography rises in separately.
 * 3) On the audio resolve (1850ms), the lockup bursts into fragments, then pulls into
 *    a Millida-style pixel dissolve that reveals the launcher.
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
    var shattered by remember { mutableStateOf(false) }

    val logoOffsetY = remember { Animatable(92f) }
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.72f) }

    val textOffsetY = remember { Animatable(30f) }
    val textAlpha = remember { Animatable(0f) }
    val textScale = remember { Animatable(0.90f) }

    val lockupZoom = remember { Animatable(1f) }
    val lockupAlpha = remember { Animatable(1f) }
    val backgroundAlpha = remember { Animatable(0f) }
    val shatterProgress = remember { Animatable(0f) }
    val waveProgress = remember { Animatable(0f) }

    val introAudio = remember { IntroBeatPlayer() }

    val shards = remember {
        val rng = Random(2026)
        List(56) { idx ->
            val angle = (idx / 56f) * (2f * PI.toFloat()) + rng.nextFloat() * 0.28f
            val speed = 150f + rng.nextFloat() * 340f
            ShatterShard(
                startOffsetX = (rng.nextFloat() - 0.5f) * 140f,
                startOffsetY = (rng.nextFloat() - 0.5f) * 90f,
                velocityX = cos(angle) * speed,
                velocityY = sin(angle) * speed,
                sizeDp = 6f + rng.nextFloat() * 14f,
                spinDeg = (rng.nextFloat() - 0.5f) * 420f,
                isAccent = idx % 3 != 0,
                delayFactor = rng.nextFloat() * 0.14f,
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose { introAudio.stop() }
    }

    LaunchedEffect(Unit) {
        if (
            customState.soundMode != com.movtery.zalithlauncher.ui.theme.UiSoundMode.OFF &&
            customState.soundVolumePct > 0 &&
            !MinecraftSoundHelper.isDeviceAudioMuted()
        ) {
            withContext(Dispatchers.Default) {
                introAudio.prepare(volumePct = customState.soundVolumePct)
            }
            withContext(Dispatchers.IO) {
                introAudio.playPrepared()
            }
        }

        launch {
            delay(420L)
            backgroundAlpha.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }

        // Phase 1 (0ms -> 550ms): Logo rises from bottom to center
        val logoJob = launch {
            launch { logoAlpha.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
            launch {
                logoScale.animateTo(1.06f, tween(430, easing = FastOutSlowInEasing))
                logoScale.animateTo(1f, tween(120, easing = FastOutSlowInEasing))
            }
            logoOffsetY.animateTo(0f, tween(550, easing = FastOutSlowInEasing))
        }
        logoJob.join()

        // Phase 2 (550ms -> 1150ms): Typography rises in separately after logo is in middle
        launch { textAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        launch { textScale.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
        textOffsetY.animateTo(0f, tween(520, easing = FastOutSlowInEasing))

        launch {
            delay(250L)
            logoScale.animateTo(1.035f, tween(220, easing = FastOutSlowInEasing))
            logoScale.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        }

        delay((BEAT_DROP_MS - 1070L).coerceAtLeast(200L))

        // The lockup bursts outward, then its fragments converge into the pixel reveal.
        shattered = true
        val dropJob = launch {
            launch { lockupZoom.animateTo(2.5f, tween(420, easing = ShatterZoomEasing)) }
            launch { lockupAlpha.animateTo(0f, tween(260, easing = CubicInEasing)) }
            launch { shatterProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing)) }
            launch { waveProgress.animateTo(1f, tween(680, easing = LinearEasing)) }
        }
        dropJob.join()
        delay(120L)
        onFinished()
    }

    val bgTop = lerp(colors.accent, Color(0xFF0C0E12), 0.86f)
    val bgBottom = Color(0xFF090A0E)
    val dissolveWave = remember(colors.accent, bgTop) {
        CubiqWaveInstance(
            tone = CubiqWaveTone(
                fill = bgTop,
                flash = lerp(colors.accent, Color.White, 0.42f),
            ),
            seed = 777,
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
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
        val isPortrait = maxHeight > maxWidth
        val logoBoxSize = if (isPortrait) 78.dp else 88.dp
        val logoImgSize = if (isPortrait) 58.dp else 66.dp
        val titleSize = if (isPortrait) 20.sp else 23.sp

        if (!shattered) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = backgroundAlpha.value }
                    .background(Brush.verticalGradient(listOf(bgTop, bgBottom))),
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = backgroundAlpha.value },
            ) {
                val cell = 36.dp.toPx()
                val cols = (size.width / cell).toInt() + 1
                val rows = (size.height / cell).toInt() + 1
                val tint = colors.accent.copy(alpha = 0.06f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.64f,
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.minDimension * 0.64f,
                    alpha = logoAlpha.value,
                )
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
        } else {
            // Millida pixel dissolve wave mixed with zooming shatter shards
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCubiqPixelDissolve(dissolveWave, waveProgress.value * 310f)

                val p = shatterProgress.value
                val cx = size.width / 2f
                val cy = size.height / 2f
                val zoomFactor = 1f + p * 2.2f
                shards.forEach { shard ->
                    val localP = ((p - shard.delayFactor) / (1f - shard.delayFactor)).coerceIn(0f, 1f)
                    if (localP > 0f && localP < 1f) {
                        val localBurst = (localP / 0.42f).coerceIn(0f, 1f)
                        val localGather = ((localP - 0.42f) / 0.58f).coerceIn(0f, 1f)
                        val alpha = (1f - localGather) * 0.95f
                        val sx = cx + (
                            shard.startOffsetX.dp.toPx() +
                                shard.velocityX.dp.toPx() * 0.38f * localBurst
                            ) * zoomFactor
                        val sy = cy + (
                            shard.startOffsetY.dp.toPx() +
                                shard.velocityY.dp.toPx() * 0.38f * localBurst
                            ) * zoomFactor
                        val sz = shard.sizeDp.dp.toPx() * (1f + localBurst * 1.5f)
                        val shardColor = if (shard.isAccent) {
                            lerp(colors.accent, Color.White, 0.35f).copy(alpha = alpha)
                        } else {
                            Color.White.copy(alpha = alpha)
                        }
                        rotate(degrees = shard.spinDeg * localP, pivot = Offset(sx, sy)) {
                            drawRect(
                                color = shardColor,
                                topLeft = Offset(sx - sz / 2f, sy - sz / 2f),
                                size = Size(sz, sz),
                            )
                        }
                    }
                }
            }
        }

        if (lockupAlpha.value > 0.01f) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        scaleX = lockupZoom.value
                        scaleY = lockupZoom.value
                        alpha = lockupAlpha.value
                    },
            ) {
                Box(
                    modifier = Modifier
                        .size(logoBoxSize)
                        .graphicsLayer {
                            translationY = logoOffsetY.value * density
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_cubiq_emblem),
                        contentDescription = "Cubiq Launcher",
                        modifier = Modifier.size(logoImgSize),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer {
                        translationY = textOffsetY.value * density
                        scaleX = textScale.value
                        scaleY = textScale.value
                        alpha = textAlpha.value
                    },
                ) {
                    Text(
                        text = "CUBIQ LAUNCHER",
                        color = Color.White,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = titleSize,
                        letterSpacing = 2.sp,
                        textAlign = TextAlign.Center,
                    )

                    if (customState.isNewYearThemeActive) {
                        Minecraft2027Balloons(
                            digitPixelSize = 4.5.dp,
                            stringLength = 12.dp,
                            showStrings = false,
                            showCaption = false,
                            motionOn = true,
                            interactive = false,
                        )
                    }

                    Text(
                        text = when {
                            customState.isNewYearThemeActive -> "HAPPY NEW YEAR 2027 • JAVA & CUBIQ"
                            customState.isSantaThemeActive -> "CHRISTMAS SEASON • JAVA & CUBIQ"
                            else -> "MINECRAFT JAVA & CUBIQ EDITION"
                        },
                        color = colors.accentText,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private class IntroBeatPlayer {
    private companion object {
        const val SAMPLE_RATE = 22050
    }

    @Volatile
    private var track: AudioTrack? = null
    @Volatile
    private var stopped = false
    @Volatile
    private var preparedPcm: ShortArray? = null

    fun prepare(volumePct: Int) {
        if (stopped || volumePct <= 0) return
        val durationSec = 2.65
        val totalSamples = (SAMPLE_RATE * durationSec).toInt()
        val pcm = ShortArray(totalSamples * 2) // Stereo
        val masterGain = (volumePct.coerceIn(0, 100) / 100.0) * 30000.0
        val dropTime = BEAT_DROP_MS / 1000.0
        val chimeTimes = doubleArrayOf(0.0, 0.55, 1.10, 1.55, dropTime)
        val chimeFreqs = doubleArrayOf(392.0, 523.25, 587.33, 783.99, 1046.50)
        val padFreqs = doubleArrayOf(261.63, 329.63, 392.0)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var left = 0.0
            var right = 0.0

            val afterDrop = (t - dropTime).coerceAtLeast(0.0)
            val padEnvelope = if (t < dropTime) {
                0.16 + 0.08 * (t / dropTime)
            } else {
                0.24 * exp(-afterDrop * 1.8)
            }
            var pad = 0.0
            for (frequency in padFreqs) {
                pad += sin(2.0 * PI * frequency * t) / padFreqs.size
            }
            left += pad * padEnvelope * 0.46
            right += pad * padEnvelope * 0.46

            for (note in chimeTimes.indices) {
                val noteStart = chimeTimes[note]
                if (t >= noteStart) {
                    val dt = t - noteStart
                    if (dt < 0.9) {
                        val frequency = chimeFreqs[note]
                        val envelope = exp(-dt * 3.8) * 0.23
                        val bell = sin(2.0 * PI * frequency * dt) +
                            0.22 * sin(2.0 * PI * frequency * 2.01 * dt)
                        left += bell * envelope
                        right += bell * envelope
                    }
                }
            }

            for (beat in chimeTimes.indices) {
                val beatAge = t - chimeTimes[beat]
                if (beatAge in 0.0..0.24) {
                    val dropStrength = if (beat == chimeTimes.lastIndex) 0.46 else 0.24
                    val kickFrequency = 46.0 + (1.0 - (beatAge / 0.24)) * 38.0
                    val kick = sin(2.0 * PI * kickFrequency * beatAge) *
                        exp(-beatAge * 17.0) * dropStrength
                    val click = sin(2.0 * PI * 2600.0 * beatAge) *
                        exp(-beatAge * 210.0) * if (beat == chimeTimes.lastIndex) 0.10 else 0.045
                    left += kick + click
                    right += kick + click
                }
            }

            val fadeInProgress = (t / 0.035).coerceIn(0.0, 1.0)
            val fadeIn = 0.5 - 0.5 * cos(PI * fadeInProgress)
            val fadeOut = if (t > 2.30) {
                val fadeOutProgress = ((durationSec - t) / (durationSec - 2.30)).coerceIn(0.0, 1.0)
                0.5 - 0.5 * cos(PI * fadeOutProgress)
            } else {
                1.0
            }
            val envelope = fadeIn * fadeOut
            val outL = (tanh(left) * masterGain * envelope).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            val outR = (tanh(right) * masterGain * envelope).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i * 2] = outL.toShort()
            pcm[i * 2 + 1] = outR.toShort()
        }

        if (!stopped) preparedPcm = pcm
    }

    fun playPrepared() {
        if (stopped) return
        val pcm = preparedPcm ?: return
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
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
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
        }.onFailure { error ->
            android.util.Log.w("CubiqOpeningIntro", "Unable to play startup audio", error)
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
