package com.movtery.zalithlauncher.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import com.movtery.zalithlauncher.ui.theme.UiSoundMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

private val CubicOutEasing = CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)
private const val BREAK_MOMENT_MS = 980L

// 5x7 crisp pixel grids to render "2026" breaking cleanly into individual voxel shards
private val PIXEL_2 = arrayOf("01110", "10001", "00001", "00110", "01000", "10000", "11111")
private val PIXEL_0 = arrayOf("01110", "10001", "10011", "10101", "11001", "10001", "01110")
private val PIXEL_6 = arrayOf("01110", "10000", "11110", "10001", "10001", "10001", "01110")
private val DIGITS_2026 = listOf(PIXEL_2, PIXEL_0, PIXEL_2, PIXEL_6)

private data class ShatterVoxel(
    val normX: Float, // offset relative to 2026 lockup width (-0.5..0.5)
    val normY: Float, // offset relative to 2026 lockup height (-0.5..0.5)
    val vx: Float,
    val vy: Float,
    val spinDeg: Float,
    val sizeFactor: Float,
    val isGold: Boolean,
    val isBright: Boolean,
)

private data class AmbientStar(
    val x: Float,
    val y: Float,
    val radiusDp: Float,
    val speed: Float,
    val phase: Float,
    val isGold: Boolean,
)

/**
 * New Year 2027 Cinematic Cold-Launch Intro:
 * 1) Glowing "2026" appears on a warm obsidian-gold canvas with tiny diamond stars (no chunky grid!).
 * 2) A golden lightning crack slices down "2026" and it SHATTERS into tumbling voxel shards.
 * 3) Out of the flash, vibrant pixelated "2027" foil balloons burst forward with fireworks,
 *    Cubiq emblem & "HAPPY NEW YEAR 2027".
 * 4) Smooth golden radial fade-and-zoom dissolve reveals the launcher.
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
    val isNewYear = customState.isNewYearThemeActive

    var shattered by remember { mutableStateOf(false) }

    val year2026Alpha = remember { Animatable(0f) }
    val year2026Scale = remember { Animatable(0.84f) }
    val year2026Shake = remember { Animatable(0f) }
    val crackProgress = remember { Animatable(0f) }

    val shardProgress = remember { Animatable(0f) }
    val flashAlpha = remember { Animatable(0f) }
    val fireworkProgress = remember { Animatable(0f) }

    val revealScale = remember { Animatable(0.58f) }
    val revealAlpha = remember { Animatable(0f) }
    val revealOffsetY = remember { Animatable(38f) }

    val exitAlpha = remember { Animatable(1f) }
    val exitZoom = remember { Animatable(1f) }
    val starTime = remember { Animatable(0f) }

    val introAudio = remember { IntroFanfarePlayer() }

    // Precompute actual voxel shards directly from the "2026" pixel coordinates!
    val voxels = remember {
        val rng = Random(2027)
        val out = ArrayList<ShatterVoxel>(140)
        val totalCols = 4 * 6 - 1
        DIGITS_2026.forEachIndexed { dIdx, grid ->
            val colStart = dIdx * 6
            for (r in grid.indices) {
                for (c in grid[r].indices) {
                    if (grid[r][c] == '1') {
                        val nx = ((colStart + c) / totalCols.toFloat()) - 0.5f
                        val ny = (r / 6f) - 0.5f
                        val angle = kotlin.math.atan2(ny.toDouble(), nx.toDouble()).toFloat() + (rng.nextFloat() - 0.5f) * 0.7f
                        val speed = 170f + rng.nextFloat() * 340f
                        out.add(
                            ShatterVoxel(
                                normX = nx,
                                normY = ny,
                                vx = cos(angle) * speed + nx * 160f,
                                vy = sin(angle) * speed - 90f - rng.nextFloat() * 140f,
                                spinDeg = (rng.nextFloat() - 0.5f) * 720f,
                                sizeFactor = 0.85f + rng.nextFloat() * 0.5f,
                                isGold = rng.nextFloat() < 0.55f,
                                isBright = rng.nextFloat() < 0.30f,
                            )
                        )
                    }
                }
            }
        }
        out
    }

    val stars = remember {
        val rng = Random(77)
        List(28) {
            AmbientStar(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                radiusDp = 1.4f + rng.nextFloat() * 2.8f,
                speed = 0.02f + rng.nextFloat() * 0.05f,
                phase = rng.nextFloat() * 6.283f,
                isGold = it % 3 != 0,
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose { introAudio.stop() }
    }

    LaunchedEffect(Unit) {
        // Play ambient twinkle continuously during intro
        launch {
            starTime.animateTo(10f, tween(3400, easing = LinearEasing))
        }

        if (
            customState.soundMode != UiSoundMode.OFF &&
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

        if (isNewYear) {
            // Phase 1: 2026 appears & pulses with anticipation
            launch { year2026Alpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
            launch { year2026Scale.animateTo(1.04f, tween(580, easing = FastOutSlowInEasing)) }
            delay(460L)

            // Crack spreads through 2026 + subtle micro-shake
            launch { crackProgress.animateTo(1f, tween(430, easing = FastOutSlowInEasing)) }
            launch {
                repeat(6) { idx ->
                    year2026Shake.animateTo(if (idx % 2 == 0) 6f else -6f, tween(55))
                }
                year2026Shake.animateTo(0f, tween(50))
            }
            delay(480L)

            // Phase 2: 2026 SHATTERS into voxel shards!
            shattered = true
            launch {
                flashAlpha.snapTo(0.88f)
                flashAlpha.animateTo(0f, tween(460, easing = CubicOutEasing))
            }
            launch { shardProgress.animateTo(1f, tween(1150, easing = CubicOutEasing)) }
            launch {
                delay(120L)
                fireworkProgress.animateTo(1f, tween(1350, easing = LinearEasing))
            }

            // Phase 3: 2027 balloons + Cubiq lockup soar in!
            delay(160L)
            launch { revealAlpha.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
            launch { revealOffsetY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)) }
            revealScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow))

            delay(980L)
        } else {
            // Clean non-New-Year fallback reveal
            shattered = true
            launch { revealAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
            launch { revealOffsetY.animateTo(0f, tween(520, easing = FastOutSlowInEasing)) }
            revealScale.animateTo(1f, tween(580, easing = CubicOutEasing))
            delay(1150L)
        }

        // Phase 4: Smooth golden fade + gentle scale exit (no clunky square wipe!)
        launch { exitZoom.animateTo(1.12f, tween(420, easing = CubicOutEasing)) }
        exitAlpha.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
        onFinished()
    }

    val bgTop = if (isNewYear) Color(0xFF1A1306) else colors.bg
    val bgMid = if (isNewYear) Color(0xFF0E0A04) else colors.inset
    val bgBottom = Color(0xFF060402)
    val glowColor = if (isNewYear) Color(0xFFFFCA28) else colors.accent

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(Brush.verticalGradient(listOf(bgTop, bgMid, bgBottom)))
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
        val lockup2026PixelDp = if (isPortrait) 8.5.dp else 11.dp
        val balloonPixelDp = if (isPortrait) 5.5.dp else 7.dp
        val logoBoxSize = if (isPortrait) 62.dp else 70.dp
        val logoImgSize = if (isPortrait) 46.dp else 52.dp
        val titleSize = if (isPortrait) 19.sp else 23.sp

        // Background: silky golden radial glow, floating bokeh & crisp 4-point diamond stars (NO ugly squares!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = starTime.value
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = if (shattered) 0.28f else 0.18f),
                        glowColor.copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = size.maxDimension * 0.56f,
                ),
                center = center,
                radius = size.maxDimension * 0.56f,
            )

            // Soft warm bokeh orbs floating gently upward
            for (i in 0 until 7) {
                val bx = ((i * 0.17f + 0.09f) % 1f) * size.width + sin(t * 0.5f + i) * 18.dp.toPx()
                val by = (((1.1f - (i * 0.19f) - t * 0.04f) % 1f) + 1f) % 1f * size.height
                val br = (22f + (i % 3) * 14f).dp.toPx()
                val orbColor = if (i % 2 == 0) Color(0xFFFFD54F) else Color(0xFFFFF3B0)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbColor.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(bx, by),
                        radius = br,
                    ),
                    center = Offset(bx, by),
                    radius = br,
                )
            }

            // Crisp twinkling 4-point starlight sparkles
            stars.forEach { st ->
                val twinkle = (sin(t * 1.6f + st.phase) * 0.5f + 0.5f)
                val sx = st.x * size.width
                val sy = (((st.y - t * st.speed * 0.35f) % 1f) + 1f) % 1f * size.height
                val r = st.radiusDp.dp.toPx() * (0.65f + 0.55f * twinkle)
                val sc = (if (st.isGold) Color(0xFFFFE082) else Color.White).copy(alpha = 0.25f + 0.65f * twinkle)
                drawDiamondStar(Offset(sx, sy), r, sc)
            }

            // Phase 1: Draw glowing "2026" waiting to crack & shatter
            if (isNewYear && !shattered && year2026Alpha.value > 0.01f) {
                val px = lockup2026PixelDp.toPx()
                val totalW = (4 * 6 - 1) * px
                val totalH = 7 * px
                val ox = center.x - totalW / 2f + year2026Shake.value.dp.toPx()
                val oy = center.y - totalH / 2f
                val sc = year2026Scale.value

                val drawOx = center.x - (totalW * sc) / 2f + year2026Shake.value.dp.toPx()
                val drawOy = center.y - (totalH * sc) / 2f
                val spx = px * sc

                DIGITS_2026.forEachIndexed { dIdx, grid ->
                    val colStart = dIdx * 6
                    for (r in grid.indices) {
                        for (c in grid[r].indices) {
                            if (grid[r][c] == '1') {
                                val x = drawOx + (colStart + c) * spx
                                val y = drawOy + r * spx
                                // Depth shadow
                                drawRect(
                                    color = Color(0xFF4A310A).copy(alpha = year2026Alpha.value),
                                    topLeft = Offset(x + spx * 0.16f, y + spx * 0.16f),
                                    size = Size(spx, spx),
                                )
                                // Warm weathered antique-gold face
                                val face = if (r <= 1) Color(0xFFD9B56A) else Color(0xFFA68544)
                                drawRect(
                                    color = face.copy(alpha = year2026Alpha.value),
                                    topLeft = Offset(x, y),
                                    size = Size(spx - 1f, spx - 1f),
                                )
                            }
                        }
                    }
                }

                // Glowing golden lightning cracks slicing across 2026 before the shatter!
                val cp = crackProgress.value
                if (cp > 0.02f) {
                    val crackPath = Path().apply {
                        moveTo(ox + totalW * 0.50f, oy - 10.dp.toPx())
                        lineTo(ox + totalW * 0.45f, oy + totalH * 0.28f * cp)
                        lineTo(ox + totalW * 0.56f, oy + totalH * 0.58f * cp)
                        lineTo(ox + totalW * 0.48f, oy + totalH * 1.05f * cp)
                    }
                    val branchPath = Path().apply {
                        if (cp > 0.35f) {
                            val bp = ((cp - 0.35f) / 0.65f).coerceIn(0f, 1f)
                            moveTo(ox + totalW * 0.45f, oy + totalH * 0.28f)
                            lineTo(ox + totalW * (0.45f - 0.36f * bp), oy + totalH * (0.28f + 0.30f * bp))
                            moveTo(ox + totalW * 0.56f, oy + totalH * 0.58f)
                            lineTo(ox + totalW * (0.56f + 0.34f * bp), oy + totalH * (0.58f - 0.22f * bp))
                        }
                    }
                    drawPath(crackPath, Color(0xFFFFF8E1).copy(alpha = cp), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(crackPath, Color(0xFFFFCA28).copy(alpha = cp * 0.55f), style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(branchPath, Color(0xFFFFF59D).copy(alpha = cp * 0.9f), style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                }
            }

            // Phase 2: Tumbling voxel shards from the broken 2026!
            if (isNewYear && shattered && shardProgress.value in 0.001f..0.99f) {
                val p = shardProgress.value
                val baseW = (4 * 6 - 1) * lockup2026PixelDp.toPx()
                val baseH = 7 * lockup2026PixelDp.toPx()
                val shardBase = lockup2026PixelDp.toPx() * 0.92f
                val alpha = (1f - p * p).coerceIn(0f, 1f)
                voxels.forEach { v ->
                    val sx = center.x + v.normX * baseW + v.vx.dp.toPx() * p
                    val sy = center.y + v.normY * baseH + v.vy.dp.toPx() * p + 210.dp.toPx() * p * p
                    val sz = shardBase * v.sizeFactor * (1f - 0.35f * p)
                    val col = when {
                        v.isBright -> Color(0xFFFFF5CC)
                        v.isGold -> Color(0xFFFFCA28)
                        else -> Color(0xFF7A5A20)
                    }.copy(alpha = alpha)
                    rotate(degrees = v.spinDeg * p, pivot = Offset(sx, sy)) {
                        drawRect(color = col, topLeft = Offset(sx - sz / 2f, sy - sz / 2f), size = Size(sz, sz))
                    }
                }
            }

            // Celebratory starburst fireworks behind the 2027 reveal!
            if (isNewYear && fireworkProgress.value in 0.01f..0.99f) {
                val fp = fireworkProgress.value
                val bursts = listOf(
                    Triple(0.20f, 0.28f, Color(0xFFFFD54F)),
                    Triple(0.80f, 0.26f, Color(0xFF4FE0FF)),
                    Triple(0.26f, 0.72f, Color(0xFFFF78C4)),
                    Triple(0.76f, 0.74f, Color(0xFFFFE57F)),
                )
                bursts.forEachIndexed { idx, (fx, fy, col) ->
                    val local = ((fp - idx * 0.12f) / 0.65f).coerceIn(0f, 1f)
                    if (local in 0.01f..0.99f) {
                        val bAlpha = (1f - local * local).coerceIn(0f, 1f)
                        val cx = fx * size.width
                        val cy = fy * size.height
                        val rad = (12f + 78f * (1f - (1f - local) * (1f - local))).dp.toPx()
                        for (ray in 0 until 12) {
                            val ang = (ray / 12f) * 6.28318f + idx * 0.3f
                            val ex = cx + cos(ang) * rad
                            val ey = cy + sin(ang) * rad
                            val tx = cx + cos(ang) * (rad * 0.58f)
                            val ty = cy + sin(ang) * (rad * 0.58f)
                            drawLine(
                                color = col.copy(alpha = bAlpha * 0.85f),
                                start = Offset(tx, ty),
                                end = Offset(ex, ey),
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawDiamondStar(Offset(ex, ey), 3.dp.toPx() * (1f - local * 0.4f), Color.White.copy(alpha = bAlpha))
                        }
                    }
                }
            }

            // Golden break flash pulse
            if (flashAlpha.value > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF8E1).copy(alpha = flashAlpha.value),
                            Color(0xFFFFCA28).copy(alpha = flashAlpha.value * 0.45f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.maxDimension * 0.6f,
                    ),
                    center = center,
                    radius = size.maxDimension * 0.6f,
                )
            }
        }

        // Phase 3: Shiny pixelated 2027 balloons + Cubiq emblem & title!
        if (revealAlpha.value > 0.01f) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        translationY = revealOffsetY.value * density
                        scaleX = revealScale.value * exitZoom.value
                        scaleY = revealScale.value * exitZoom.value
                        alpha = revealAlpha.value
                    },
            ) {
                if (isNewYear) {
                    Minecraft2027Balloons(
                        digitPixelSize = balloonPixelDp,
                        stringLength = 18.dp,
                        showStrings = true,
                        showCaption = false,
                        motionOn = true,
                        interactive = false,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(logoBoxSize)
                        .clip(RoundedCornerShape(16.dp))
                        .background(glowColor.copy(alpha = 0.20f)),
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
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "CUBIQ LAUNCHER",
                        color = Color(0xFFFFFBF0),
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = titleSize,
                        letterSpacing = 2.sp,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            shadow = Shadow(
                                color = Color(0xFF5A3B00),
                                offset = Offset(2f, 2f),
                                blurRadius = 0f,
                            )
                        ),
                    )
                    Text(
                        text = when {
                            isNewYear -> "HAPPY NEW YEAR 2027 • GOLDEN EDITION"
                            customState.isSantaThemeActive -> "CHRISTMAS SEASON • JAVA & CUBIQ"
                            else -> "MINECRAFT JAVA & CUBIQ EDITION"
                        },
                        color = if (isNewYear) Color(0xFFFFE066) else colors.accentText,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.4.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawDiamondStar(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius * 1.4f)
        lineTo(center.x + radius * 0.42f, center.y - radius * 0.42f)
        lineTo(center.x + radius * 1.4f, center.y)
        lineTo(center.x + radius * 0.42f, center.y + radius * 0.42f)
        lineTo(center.x, center.y + radius * 1.4f)
        lineTo(center.x - radius * 0.42f, center.y + radius * 0.42f)
        lineTo(center.x - radius * 1.4f, center.y)
        lineTo(center.x - radius * 0.42f, center.y - radius * 0.42f)
        close()
    }
    drawPath(path, color)
}

/**
 * Brand-new cinematic New Year 2027 fanfare synthesized cleanly in stereo:
 * - Warm rising shimmer countdown (0.0 -> 0.98s)
 * - Crisp crystalline break / celebration drop right as "2026" shatters (0.98s)
 * - Euphoric Dmaj9 golden brass-bell swell + sparkling high harp cascade (1.0 -> 3.25s)
 */
private class IntroFanfarePlayer {
    private companion object {
        const val SAMPLE_RATE = 22050
    }

    @Volatile private var track: AudioTrack? = null
    @Volatile private var stopped = false
    @Volatile private var preparedPcm: ShortArray? = null

    fun prepare(volumePct: Int) {
        if (stopped || volumePct <= 0) return
        val durationSec = 3.25
        val totalSamples = (SAMPLE_RATE * durationSec).toInt()
        val pcm = ShortArray(totalSamples * 2)
        val masterGain = (volumePct.coerceIn(0, 100) / 100.0) * 28500.0
        val drop = BREAK_MOMENT_MS / 1000.0

        // Euphoric D-major-9 celebratory chord frequencies
        val fanfarePad = doubleArrayOf(146.83, 220.0, 293.66, 369.99, 440.0, 554.37, 659.25)
        // Sparkling cascading celebration harp notes right after 2026 shatters
        val sparkleNotes = doubleArrayOf(587.33, 739.99, 880.0, 1108.73, 1174.66, 1479.98, 1760.0)
        // Subtle tension ticks leading up to break
        val riserNotes = doubleArrayOf(293.66, 369.99, 440.0, 554.37)
        var rngState = 20270101L
        fun nextNoise(): Double {
            rngState = rngState * 6364136223846793005L + 1442695040888963407L
            return ((rngState ushr 33).toDouble() / Int.MAX_VALUE.toDouble()) * 2.0 - 1.0
        }

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var left = 0.0
            var right = 0.0

            // 1) Anticipation shimmer riser before 2026 cracks
            if (t < drop) {
                val u = t / drop
                val riserFreq = 220.0 + u * u * 660.0
                val riser = sin(2.0 * PI * riserFreq * t) * (u * u) * 0.14
                left += riser
                right += riser
                for (rIdx in riserNotes.indices) {
                    val start = rIdx * 0.22
                    if (t >= start) {
                        val dt = t - start
                        val env = exp(-dt * 7.5) * 0.16
                        val bell = sin(2.0 * PI * riserNotes[rIdx] * dt) + 0.25 * sin(2.0 * PI * riserNotes[rIdx] * 2.0 * dt)
                        val pan = if (rIdx % 2 == 0) 0.35 else 0.65
                        left += bell * env * (1.0 - pan)
                        right += bell * env * pan
                    }
                }
            }

            // 2) Shatter impact & crystalline sparkle pop right at BREAK_MOMENT_MS
            val dtDrop = t - drop
            if (dtDrop >= 0.0) {
                // Warm deep sub-boom
                if (dtDrop < 0.85) {
                    val subFreq = 48.0 + 78.0 * exp(-dtDrop * 12.0)
                    val boom = sin(2.0 * PI * subFreq * dtDrop) * exp(-dtDrop * 5.2) * 0.42
                    left += boom
                    right += boom
                }
                // Crisp crystalline burst (band-limited airy sparkle)
                if (dtDrop < 0.38) {
                    val crackEnv = exp(-dtDrop * 18.0) * 0.28
                    val n1 = nextNoise()
                    val n2 = nextNoise()
                    left += n1 * crackEnv * sin(2.0 * PI * 3200.0 * dtDrop)
                    right += n2 * crackEnv * sin(2.0 * PI * 3800.0 * dtDrop)
                }

                // 3) Lush golden major-9th celebratory swell
                val swellAttack = (dtDrop / 0.16).coerceIn(0.0, 1.0)
                val swellDecay = exp(-dtDrop * 0.95)
                val swellEnv = swellAttack * swellDecay * 0.26
                for (pIdx in fanfarePad.indices) {
                    val f = fanfarePad[pIdx]
                    val det = 1.0 + (pIdx - 3) * 0.0018
                    val tone = sin(2.0 * PI * f * dtDrop) * 0.72 + sin(2.0 * PI * f * 2.0 * dtDrop) * 0.14 * exp(-dtDrop * 1.8)
                    val pan = (pIdx.toDouble() / (fanfarePad.size - 1)).coerceIn(0.15, 0.85)
                    left += tone * swellEnv * (1.0 - pan * 0.6)
                    right += tone * swellEnv * (0.4 + pan * 0.6)
                }

                // 4) Joyful twinkling bell arpeggio announcing 2027!
                for (sIdx in sparkleNotes.indices) {
                    val start = 0.04 + sIdx * 0.095
                    val dt = dtDrop - start
                    if (dt in 0.0..1.6) {
                        val f = sparkleNotes[sIdx]
                        val env = (1.0 - exp(-dt * 180.0)) * exp(-dt * 2.8) * 0.19
                        val chime = sin(2.0 * PI * f * dt) +
                            0.35 * sin(2.0 * PI * f * 2.003 * dt) * exp(-dt * 4.5) +
                            0.14 * sin(2.0 * PI * f * 3.006 * dt) * exp(-dt * 7.5)
                        val pan = (sIdx.toDouble() / (sparkleNotes.size - 1))
                        left += chime * env * cos(pan * PI * 0.5)
                        right += chime * env * sin(pan * PI * 0.5)
                    }
                }
            }

            // Smooth cosine fade in & tail fade out
            val fi = (t / 0.03).coerceIn(0.0, 1.0)
            val fo = if (t > durationSec - 0.55) {
                ((durationSec - t) / 0.55).coerceIn(0.0, 1.0)
            } else 1.0
            val env = (0.5 - 0.5 * cos(PI * fi)) * (0.5 - 0.5 * cos(PI * fo))

            pcm[i * 2] = (tanh(left * 1.1) * masterGain * env).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            pcm[i * 2 + 1] = (tanh(right * 1.1) * masterGain * env).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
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
