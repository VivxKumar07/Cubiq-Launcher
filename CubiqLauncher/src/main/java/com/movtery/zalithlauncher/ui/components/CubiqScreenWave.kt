package com.movtery.zalithlauncher.ui.components

import android.app.ActivityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

private const val WAVE_MS = 240
private const val FLASH_MS = 50
private const val TOTAL_MS = WAVE_MS + FLASH_MS
private const val SCATTER_CELLS = 2.4f
private const val DISTANCE_WEIGHT = 0.72f
private const val ACCENT_SETTLE_MS = 450L
private val WAVE_CELL = 44.dp

@Immutable
internal data class CubiqWaveTone(val fill: Color, val flash: Color)

@Immutable
internal data class CubiqWaveInstance(val tone: CubiqWaveTone, val seed: Int)

/**
 * Smooth pixel-dissolve screen transition wave.
 * Renders above content without intercepting pointer events, sweeping out from
 * screen center with a brief lighter pixel front.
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
                    tween(TOTAL_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing)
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
                fill = lerp(accent, Color(0xFF0E1014), 0.58f),
                flash = lerp(accent, Color.White, 0.25f),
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
                fill = lerp(accent, Color(0xFF0E1014), 0.52f),
                flash = lerp(accent, Color.White, 0.30f),
            )
        )
    }

    val current = wave ?: return
    Canvas(modifier = modifier.fillMaxSize()) {
        drawCubiqPixelDissolve(current, progress.value * TOTAL_MS)
    }
}

internal fun DrawScope.drawCubiqPixelDissolve(wave: CubiqWaveInstance, elapsedMs: Float) {
    val cell = WAVE_CELL.toPx()
    val columns = ceil(size.width / cell).toInt()
    val rows = ceil(size.height / cell).toInt()
    val center = Offset(size.width / 2f, size.height / 2f)
    val reach = hypot(center.x, center.y) * DISTANCE_WEIGHT + cell * SCATTER_CELLS
    val tile = Size(cell + 1f, cell + 1f)
    for (y in 0 until rows) {
        for (x in 0 until columns) {
            val distance = hypot((x + 0.5f) * cell - center.x, (y + 0.5f) * cell - center.y) * DISTANCE_WEIGHT +
                scatterCell(x, y, wave.seed) * cell * SCATTER_CELLS
            val at = distance / reach * WAVE_MS
            if (elapsedMs >= at + FLASH_MS) continue
            drawRect(
                color = if (elapsedMs >= at) wave.tone.flash else wave.tone.fill,
                topLeft = Offset(x * cell, y * cell),
                size = tile,
            )
        }
    }
}

private fun scatterCell(x: Int, y: Int, seed: Int): Float {
    var hash = x * 73_856_093 xor y * 19_349_663 xor seed * 83_492_791
    hash = hash xor (hash ushr 13)
    hash *= 1_274_126_177
    return ((hash ushr 8) and 0xFFFF) / 65_535f
}
