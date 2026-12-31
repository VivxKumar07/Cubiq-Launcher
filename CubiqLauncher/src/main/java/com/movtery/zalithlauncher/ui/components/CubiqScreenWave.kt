package com.movtery.zalithlauncher.ui.components

import android.app.ActivityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

private const val WAVE_MS = 280
private const val ACCENT_SETTLE_MS = 450L

@Immutable
internal data class CubiqWaveTone(val fill: Color, val flash: Color)

@Immutable
internal data class CubiqWaveInstance(val tone: CubiqWaveTone, val seed: Int)

/**
 * Silky smooth radial shimmer screen transition (replaces the old chunky square grid dissolve).
 * Sweeps outward from center as a soft glowing ring and gentle translucent tint without intercepting touches.
 */
@Composable
fun CubiqScreenWaveOverlay(
    routeKey: Any?,
    accentKey: String,
    modifier: Modifier = Modifier,
) {
    val customState = CubiqCustomizationManager.state
    val context = LocalContext.current
    val weakDevice = remember(context) {
        context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
    }
    if (weakDevice) return

    val resolvedColors by rememberUpdatedState(customState.resolveColors())
    val progress = remember { Animatable(1f) }
    var wave by remember { mutableStateOf<CubiqWaveInstance?>(null) }
    var played by remember { mutableIntStateOf(0) }
    var shownRoute by remember { mutableStateOf(routeKey) }
    var shownAccent by remember { mutableStateOf(accentKey) }
    val scope = rememberCoroutineScope()

    fun play(tone: CubiqWaveTone) {
        played += 1
        val next = CubiqWaveInstance(tone, played)
        wave = next
        scope.launch {
            try {
                progress.snapTo(0f)
                progress.animateTo(
                    1f,
                    tween(WAVE_MS, easing = FastOutSlowInEasing)
                )
            } finally {
                if (wave == next) wave = null
            }
        }
    }

    LaunchedEffect(routeKey) {
        val prev = shownRoute
        shownRoute = routeKey
        if (prev == routeKey) return@LaunchedEffect
        val accent = resolvedColors.accent
        play(
            CubiqWaveTone(
                fill = lerp(accent, Color(0xFF0E0B06), 0.72f),
                flash = lerp(accent, Color.White, 0.35f),
            )
        )
    }

    LaunchedEffect(accentKey) {
        if (accentKey == shownAccent) return@LaunchedEffect
        delay(ACCENT_SETTLE_MS)
        shownAccent = accentKey
        val accent = resolvedColors.accent
        play(
            CubiqWaveTone(
                fill = lerp(accent, Color(0xFF0E0B06), 0.65f),
                flash = lerp(accent, Color.White, 0.42f),
            )
        )
    }

    val current = wave ?: return
    Canvas(modifier = modifier.fillMaxSize()) {
        drawCubiqPixelDissolve(current, progress.value * WAVE_MS)
    }
}

internal fun DrawScope.drawCubiqPixelDissolve(wave: CubiqWaveInstance, elapsedMs: Float) {
    val p = (elapsedMs / WAVE_MS).coerceIn(0f, 1f)
    if (p >= 1f) return
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxR = hypot(center.x, center.y) * 1.15f
    val radius = (0.12f + 0.88f * p) * maxR
    val fade = (1f - p) * (1f - p)

    // Soft translucent radial wash
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                wave.tone.fill.copy(alpha = fade * 0.22f),
                wave.tone.flash.copy(alpha = fade * 0.14f),
            ),
            center = center,
            radius = radius.coerceAtLeast(1f),
        )
    )

    // Crisp luminous expanding ring wave
    drawCircle(
        color = wave.tone.flash.copy(alpha = fade * 0.45f),
        radius = radius,
        center = center,
        style = Stroke(width = (10f * (1f - p) + 1.5f).dp.toPx()),
    )
}
