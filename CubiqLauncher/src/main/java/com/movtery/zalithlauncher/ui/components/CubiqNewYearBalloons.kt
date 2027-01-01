package com.movtery.zalithlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pixel art foil balloon color palette for a single voxel digit.
 */
internal data class BalloonPalette(
    val face: Color,
    val faceLight: Color,
    val highlight: Color,
    val depthSide: Color,
    val outline: Color,
    val glow: Color,
    val knot: Color,
)

internal val NewYear2027Palettes = listOf(
    // '2' - Champagne Gold
    BalloonPalette(
        face = Color(0xFFFFCA28),
        faceLight = Color(0xFFFFE066),
        highlight = Color(0xFFFFFBE0),
        depthSide = Color(0xFFB27600),
        outline = Color(0xFF3E2400),
        glow = Color(0x44FFD54F),
        knot = Color(0xFFC98A00),
    ),
    // '0' - Diamond Cyan
    BalloonPalette(
        face = Color(0xFF29D3F5),
        faceLight = Color(0xFF7CEBFF),
        highlight = Color(0xFFE6FCFF),
        depthSide = Color(0xFF0A7D9E),
        outline = Color(0xFF062C3B),
        glow = Color(0x444FE0FF),
        knot = Color(0xFF0E8FB3),
    ),
    // '2' - Starlight Rose / Amethyst
    BalloonPalette(
        face = Color(0xFFFF6EB4),
        faceLight = Color(0xFFFFA5D1),
        highlight = Color(0xFFFFECF5),
        depthSide = Color(0xFFA92B68),
        outline = Color(0xFF3B0C24),
        glow = Color(0x44FF78C4),
        knot = Color(0xFFC2367A),
    ),
    // '7' - Solar Gold / Emerald Mint shimmer -> crisp warm gold
    BalloonPalette(
        face = Color(0xFFFFD84D),
        faceLight = Color(0xFFFFEB8A),
        highlight = Color(0xFFFFFFFF),
        depthSide = Color(0xFFAC7D00),
        outline = Color(0xFF382700),
        glow = Color(0x44FFE066),
        knot = Color(0xFFC7940A),
    ),
)

internal val NewYear2026Palettes = listOf(
    // '2' - Weathered Antique Gold
    BalloonPalette(
        face = Color(0xFFC29B48),
        faceLight = Color(0xFFE0C078),
        highlight = Color(0xFFF5E6C0),
        depthSide = Color(0xFF6B501B),
        outline = Color(0xFF2B1E08),
        glow = Color(0x33C8A44E),
        knot = Color(0xFF7D5F22),
    ),
    // '0' - Smoked Bronze
    BalloonPalette(
        face = Color(0xFFA68646),
        faceLight = Color(0xFFCBA966),
        highlight = Color(0xFFECE0BE),
        depthSide = Color(0xFF5A4519),
        outline = Color(0xFF261C09),
        glow = Color(0x2EBB994E),
        knot = Color(0xFF6E5320),
    ),
    // '2' - Vintage Champagne
    BalloonPalette(
        face = Color(0xFFBFA058),
        faceLight = Color(0xFFDEC480),
        highlight = Color(0xFFF6E9C8),
        depthSide = Color(0xFF6D5422),
        outline = Color(0xFF2B1F0A),
        glow = Color(0x30CAA854),
        knot = Color(0xFF7E6128),
    ),
    // '6' - Aged Copper-Gold
    BalloonPalette(
        face = Color(0xFFA87D3E),
        faceLight = Color(0xFFCFA460),
        highlight = Color(0xFFEFDFB8),
        depthSide = Color(0xFF5B3F17),
        outline = Color(0xFF261907),
        glow = Color(0x2EBC8E45),
        knot = Color(0xFF6D4C1D),
    ),
)

// 7x9 chunky voxel pixel bitmaps for balloon digits '2', '0', '6', '7'
private val DIGIT_2 = arrayOf(
    "0111110",
    "1111111",
    "1100011",
    "0000111",
    "0011110",
    "0111000",
    "1110000",
    "1111111",
    "1111111",
)

private val DIGIT_0 = arrayOf(
    "0111110",
    "1111111",
    "1100011",
    "1100011",
    "1100011",
    "1100011",
    "1100011",
    "1111111",
    "0111110",
)

private val DIGIT_6 = arrayOf(
    "0111110",
    "1111111",
    "1100000",
    "1111110",
    "1111111",
    "1100011",
    "1100011",
    "1111111",
    "0111110",
)

private val DIGIT_7 = arrayOf(
    "1111111",
    "1111111",
    "0000011",
    "0000111",
    "0001110",
    "0011100",
    "0011000",
    "0011000",
    "0011000",
)

internal val DIGITS_2026 = listOf(DIGIT_2, DIGIT_0, DIGIT_2, DIGIT_6)
internal val DIGITS_2027 = listOf(DIGIT_2, DIGIT_0, DIGIT_2, DIGIT_7)

private data class BalloonPopParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val color: Color,
    val createdMs: Long,
    val sizePx: Float,
)

/**
 * Interactive Minecraft-pixelated 3D-shaded floating "2027" foil balloons.
 * Each digit bobs gently on its swaying string, casts soft pixel glow, and bursts
 * into pixel confetti when tapped!
 */
@Composable
fun Minecraft2027Balloons(
    modifier: Modifier = Modifier,
    digitPixelSize: Dp = 6.dp,
    stringLength: Dp = 28.dp,
    showStrings: Boolean = true,
    showCaption: Boolean = true,
    motionOn: Boolean = true,
    interactive: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    var frameMs by remember { mutableLongStateOf(0L) }
    val bounces = remember { List(4) { Animatable(0f) } }
    val particles = remember { mutableStateListOf<BalloonPopParticle>() }
    val sparklePalette = remember {
        listOf(
            Color(0xFFFFD54F),
            Color(0xFF4FE0FF),
            Color(0xFFFF78C4),
            Color(0xFFFFFFFF),
            Color(0xFF7AE842),
        )
    }

    LaunchedEffect(motionOn) {
        if (!motionOn) {
            frameMs = 0L
            return@LaunchedEffect
        }
        while (true) {
            withFrameNanos { frameMs = it / 1_000_000L }
            delay(33L)
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val digitW = digitPixelSize * 8.2f
        val digitH = digitPixelSize * 10.8f + (if (showStrings) stringLength else 0.dp)
        val totalW = digitW * 4 + 12.dp

        Box(
            modifier = Modifier
                .width(totalW)
                .height(digitH)
                .then(
                    if (interactive) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            MinecraftSoundHelper.playClickSound()
                            val now = frameMs
                            val rng = Random(now + particles.size * 31L)
                            bounces.forEachIndexed { idx, anim ->
                                scope.launch {
                                    delay(idx * 45L)
                                    anim.animateTo(-16f - (idx % 2) * 5f, tween(130, easing = FastOutSlowInEasing))
                                    anim.animateTo(
                                        0f,
                                        spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                }
                            }
                            repeat(24) { i ->
                                val ang = (i / 24f) * 6.28318f + rng.nextFloat() * 0.25f
                                val spd = 55f + rng.nextFloat() * 135f
                                particles.add(
                                    BalloonPopParticle(
                                        x = (0.15f + (i % 4) * 0.23f) + (rng.nextFloat() - 0.5f) * 0.1f,
                                        y = 0.34f + (rng.nextFloat() - 0.5f) * 0.12f,
                                        vx = cos(ang) * spd,
                                        vy = sin(ang) * spd - 45f,
                                        color = sparklePalette[rng.nextInt(sparklePalette.size)],
                                        createdMs = now,
                                        sizePx = if (i % 3 == 0) 6f else 4f,
                                    )
                                )
                            }
                            if (particles.size > 60) {
                                particles.removeRange(0, particles.size - 60)
                            }
                        }
                    } else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = (frameMs % 600_000L) / 1000f
                val px = digitPixelSize.toPx()
                val strLen = if (showStrings) stringLength.toPx() else 0f
                val cellStride = px * 8.2f
                val totalDrawW = cellStride * 4f - px * 0.4f
                val startX = (size.width - totalDrawW) / 2f
                val baseTopY = (size.height - (px * 9.5f + strLen)) / 2f + px * 0.9f

                // Draw floating ambient sparkles behind balloons
                if (motionOn) {
                    for (s in 0 until 6) {
                        val spPhase = s * 1.15f
                        val twinkle = (sin(t * 2.8f + spPhase) * 0.5f + 0.5f)
                        if (twinkle > 0.35f) {
                            val sx = startX + ((s * 0.19f + 0.05f) % 1f) * totalDrawW
                            val sy = baseTopY + sin(t * 1.1f + spPhase) * px * 1.6f + (s % 3) * px * 3f
                            val sc = sparklePalette[s % sparklePalette.size].copy(alpha = twinkle * 0.85f)
                            val dot = floor(px * 0.55f).coerceAtLeast(2f)
                            drawRect(sc, Offset(sx, sy), Size(dot, dot))
                            if (twinkle > 0.7f) {
                                drawRect(sc.copy(alpha = twinkle * 0.5f), Offset(sx - dot, sy), Size(dot, dot))
                                drawRect(sc.copy(alpha = twinkle * 0.5f), Offset(sx + dot, sy), Size(dot, dot))
                                drawRect(sc.copy(alpha = twinkle * 0.5f), Offset(sx, sy - dot), Size(dot, dot))
                                drawRect(sc.copy(alpha = twinkle * 0.5f), Offset(sx, sy + dot), Size(dot, dot))
                            }
                        }
                    }
                }

                // Draw each Minecraft voxel balloon digit: 2 - 0 - 2 - 7
                DIGITS_2027.forEachIndexed { idx, grid ->
                    val palette = NewYear2027Palettes[idx]
                    val phase = idx * 1.35f
                    val bobY = if (motionOn) sin(t * 1.9f + phase) * (px * 0.75f) else 0f
                    val tiltDeg = if (motionOn) sin(t * 1.35f + phase * 0.8f) * 3.8f else (if (idx % 2 == 0) -2f else 2f)
                    val bounceOffset = bounces[idx].value * (px / 6f)
                    val bx = startX + idx * cellStride
                    val by = baseTopY + bobY + bounceOffset
                    val pivot = Offset(bx + px * 3.5f, by + px * 4.5f)

                    // Gently swaying pixel balloon string underneath
                    if (showStrings && strLen > 4f) {
                        val knotX = bx + px * 3.5f
                        val knotY = by + px * 9.3f
                        val segs = 7
                        val stepY = strLen / segs
                        for (k in 0 until segs) {
                            val u = (k + 1).toFloat() / segs
                            val swayX = if (motionOn) sin(t * 2.1f + phase - u * 2.0f) * px * 0.9f * u else 0f
                            val segW = (px * 0.28f).coerceAtLeast(1.5f)
                            drawRect(
                                color = Color(0xCCEEF6FF),
                                topLeft = Offset(floor(knotX + swayX - segW / 2f), floor(knotY + k * stepY)),
                                size = Size(segW, stepY + 1f),
                            )
                        }
                    }

                    rotate(degrees = tiltDeg, pivot = pivot) {
                        drawVoxelBalloonDigit(
                            grid = grid,
                            origin = Offset(bx, by),
                            px = px,
                            palette = palette,
                            shimmerPhase = if (motionOn) (t * 1.6f + idx * 0.7f) else 0f,
                        )
                    }
                }

                // Draw tap confetti burst particles
                if (particles.isNotEmpty()) {
                    val now = frameMs
                    particles.removeAll { (now - it.createdMs) > 950L }
                    for (p in particles) {
                        val age = ((now - p.createdMs).coerceAtLeast(0L)) / 1000f
                        val alpha = (1f - age / 0.95f).coerceIn(0f, 1f)
                        val pxX = p.x * size.width + p.vx * age * density
                        val pxY = p.y * size.height + (p.vy * age + 140f * age * age) * density
                        val sz = p.sizePx * density * (0.6f + 0.4f * alpha)
                        drawRect(
                            color = p.color.copy(alpha = alpha),
                            topLeft = Offset(floor(pxX), floor(pxY)),
                            size = Size(sz, sz),
                        )
                    }
                }
            }
        }

        if (showCaption) {
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xCC1C1509))
                    .border(BorderStroke(1.dp, Color(0xAAFFD54F)), RoundedCornerShape(4.dp))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "HAPPY NEW YEAR!",
                    color = Color(0xFFFFE57F),
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 1.2.sp,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color(0xFF3E2600),
                            offset = Offset(1.2f, 1.2f),
                            blurRadius = 0f,
                        )
                    ),
                )
            }
        }
    }
}

internal fun DrawScope.drawVoxelBalloonDigit(
    grid: Array<String>,
    origin: Offset,
    px: Float,
    palette: BalloonPalette,
    shimmerPhase: Float,
) {
    val rows = grid.size
    val cols = grid[0].length
    val depth = (px * 0.42f).coerceAtLeast(1.5f)
    val strokePad = (px * 0.18f).coerceAtLeast(1f)

    // Soft halo behind the balloon
    drawRect(
        color = palette.glow,
        topLeft = Offset(origin.x - px * 0.35f, origin.y - px * 0.35f),
        size = Size(cols * px + px * 0.7f, rows * px + px * 0.7f),
    )

    // Pass 1: dark pixel outline & 3D extrusion side/bottom depth
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            if (grid[r][c] == '1') {
                val x = floor(origin.x + c * px)
                val y = floor(origin.y + r * px)
                // Dark voxel outline
                drawRect(
                    color = palette.outline,
                    topLeft = Offset(x - strokePad, y - strokePad),
                    size = Size(px + depth + strokePad * 2f, px + depth + strokePad * 2f),
                )
                // 3D depth face (shifted bottom-right)
                drawRect(
                    color = palette.depthSide,
                    topLeft = Offset(x + depth * 0.65f, y + depth * 0.65f),
                    size = Size(px, px),
                )
            }
        }
    }

    // Pass 2: front metallic foil face with top-left specular highlights & subtle shimmer
    val shimmerBand = (shimmerPhase % 3.5f) * 3.5f - 2f
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            if (grid[r][c] == '1') {
                val x = floor(origin.x + c * px)
                val y = floor(origin.y + r * px)
                val topEmpty = r == 0 || grid[r - 1][c] == '0'
                val leftEmpty = c == 0 || grid[r][c - 1] == '0'
                val distShimmer = kotlin.math.abs((c + r * 0.6f) - shimmerBand)
                val faceColor = when {
                    distShimmer < 0.7f -> palette.highlight
                    topEmpty && leftEmpty -> palette.highlight
                    topEmpty || leftEmpty || (r <= 1 && c <= 3) -> palette.faceLight
                    else -> palette.face
                }
                drawRect(
                    color = faceColor,
                    topLeft = Offset(x, y),
                    size = Size(px + 0.5f, px + 0.5f),
                )
                // Crisp foil seam highlight pixel on top-left corner blocks
                if (topEmpty && leftEmpty && px >= 4f) {
                    drawRect(
                        color = Color(0xCCFFFFFF),
                        topLeft = Offset(x + px * 0.16f, y + px * 0.16f),
                        size = Size(px * 0.36f, px * 0.36f),
                    )
                }
            }
        }
    }

    // Pass 3: tied balloon knot at bottom center
    val kx = floor(origin.x + 3f * px)
    val ky = floor(origin.y + rows * px)
    drawRect(
        color = palette.outline,
        topLeft = Offset(kx - strokePad, ky - strokePad * 0.5f),
        size = Size(px + strokePad * 2f, px * 0.68f + strokePad),
    )
    drawRect(
        color = palette.knot,
        topLeft = Offset(kx, ky),
        size = Size(px, px * 0.55f),
    )
}

/**
 * Pixel firework starburst icon used in the Happy New Year 2027 badges.
 */
@Composable
fun PixelFireworkIcon(
    modifier: Modifier = Modifier,
    primaryColor: Color = Color(0xFFFFD54F),
    secondaryColor: Color = Color(0xFF4FE0FF),
) {
    Canvas(modifier = modifier) {
        val px = size.minDimension / 9f
        fun dot(cx: Int, cy: Int, col: Color) {
            drawRect(col, Offset(cx * px, cy * px), Size(px + 0.4f, px + 0.4f))
        }
        // Center star core
        dot(4, 4, Color.White)
        // Cardinal rays
        dot(4, 2, primaryColor); dot(4, 0, secondaryColor)
        dot(4, 6, primaryColor); dot(4, 8, secondaryColor)
        dot(2, 4, primaryColor); dot(0, 4, secondaryColor)
        dot(6, 4, primaryColor); dot(8, 4, secondaryColor)
        // Diagonal sparks
        dot(2, 2, secondaryColor); dot(1, 1, primaryColor)
        dot(6, 2, secondaryColor); dot(7, 1, primaryColor)
        dot(2, 6, secondaryColor); dot(1, 7, primaryColor)
        dot(6, 6, secondaryColor); dot(7, 7, primaryColor)
    }
}

/**
 * Compact celebratory New Year 2027 header badge for Unpack screen and featured strips.
 */
@Composable
fun HappyNewYear2027Badge(
    accentColor: Color = Color(0xFFFFD54F),
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xDD1C1509))
                .border(BorderStroke(1.2.dp, accentColor), RoundedCornerShape(6.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PixelFireworkIcon(
                modifier = Modifier.size(22.dp),
                primaryColor = Color(0xFFFFD54F),
                secondaryColor = Color(0xFFFFE57F),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "HAPPY NEW YEAR 2027!",
                    color = Color(0xFFFFF8E1),
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.9.sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color(0xFF5A3B00),
                            offset = Offset(1.5f, 1.5f),
                            blurRadius = 0f,
                        )
                    ),
                )
                Text(
                    text = "GOLDEN CELEBRATION EDITION",
                    color = Color(0xFFFFD54F),
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.8.sp,
                    textAlign = TextAlign.Center,
                )
            }
            PixelFireworkIcon(
                modifier = Modifier.size(22.dp),
                primaryColor = Color(0xFFFFE082),
                secondaryColor = Color(0xFFFFCA28),
            )
        }
    }
}

/**
 * Shared trigger counter so tapping the countdown pill or Firework button launches
 * an instant celebratory golden firework salute across the Home screen!
 */
object NewYearFireworkSalute {
    var triggerCount by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    fun launch() {
        triggerCount++
    }
}

/**
 * Live ticking New Year 2027 countdown pill (automatically flips to "HAPPY NEW YEAR 2027!"
 * once midnight 2027-01-01 00:00:00 arrives). Tapping launches a golden firework salute!
 */
@Composable
fun NewYear2027CountdownPill(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    var label by remember { androidx.compose.runtime.mutableStateOf("2027 READY") }
    var isMidnightPassed by remember { androidx.compose.runtime.mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val target = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 1, 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        while (true) {
            val remaining = target - System.currentTimeMillis()
            if (remaining <= 0L) {
                isMidnightPassed = true
                label = "HAPPY NEW YEAR 2027!"
            } else {
                isMidnightPassed = false
                val totalSec = remaining / 1000L
                val days = totalSec / 86400L
                val hrs = (totalSec % 86400L) / 3600L
                val mins = (totalSec % 3600L) / 60L
                val secs = totalSec % 60L
                label = if (days > 0L) {
                    String.format("%dd %02d:%02d:%02d TO 2027", days, hrs, mins, secs)
                } else {
                    String.format("2027 IN %02d:%02d:%02d", hrs, mins, secs)
                }
            }
            delay(1000L)
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xD81C1509))
            .border(BorderStroke(1.2.dp, Color(0xBBFFD54F)), RoundedCornerShape(50))
            .clickable {
                MinecraftSoundHelper.playClickSound()
                NewYearFireworkSalute.launch()
            }
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
    ) {
        PixelFireworkIcon(
            modifier = Modifier.size(if (compact) 13.dp else 16.dp),
            primaryColor = Color(0xFFFFD54F),
            secondaryColor = if (isMidnightPassed) Color(0xFFFF78C4) else Color(0xFFFFF8E1),
        )
        Text(
            text = label,
            color = Color(0xFFFFE57F),
            fontFamily = MinecraftFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 8.5.sp else 10.5.sp,
            letterSpacing = if (compact) 0.5.sp else 0.8.sp,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = TextStyle(
                shadow = Shadow(
                    color = Color(0xFF3E2600),
                    offset = Offset(1f, 1f),
                    blurRadius = 0f,
                )
            ),
        )
    }
}

/**
 * Delicate golden filigree corner ornaments for framing Hero Cards & Lobby stage.
 */
@Composable
fun NewYear2027CornerOrnaments(
    modifier: Modifier = Modifier,
    color: Color = Color(0xBBFFD54F),
) {
    Canvas(modifier = modifier) {
        val len = 18.dp.toPx()
        val stroke = 2.dp.toPx()
        val pad = 5.dp.toPx()
        val w = size.width
        val h = size.height
        // Top-left bracket
        drawLine(color, Offset(pad, pad), Offset(pad + len, pad), strokeWidth = stroke)
        drawLine(color, Offset(pad, pad), Offset(pad, pad + len), strokeWidth = stroke)
        // Top-right bracket
        drawLine(color, Offset(w - pad, pad), Offset(w - pad - len, pad), strokeWidth = stroke)
        drawLine(color, Offset(w - pad, pad), Offset(w - pad, pad + len), strokeWidth = stroke)
        // Bottom-left bracket
        drawLine(color, Offset(pad, h - pad), Offset(pad + len, h - pad), strokeWidth = stroke)
        drawLine(color, Offset(pad, h - pad), Offset(pad, h - pad - len), strokeWidth = stroke)
        // Bottom-right bracket
        drawLine(color, Offset(w - pad, h - pad), Offset(w - pad - len, h - pad), strokeWidth = stroke)
        drawLine(color, Offset(w - pad, h - pad), Offset(w - pad, h - pad - len), strokeWidth = stroke)
        // Tiny golden accent sparkles in bottom corners
        val dot = 2.4.dp.toPx()
        drawCircle(Color(0xFFFFF8E1), dot, Offset(pad + 1.5f, h - pad - 1.5f))
        drawCircle(Color(0xFFFFF8E1), dot, Offset(w - pad - 1.5f, h - pad - 1.5f))
    }
}

private data class SaluteBurst(
    val cx: Float,
    val cy: Float,
    val color: Color,
    val startedMs: Long,
    val radiusDp: Float,
)

/**
 * Interactive non-blocking overlay that fires celebratory golden firework bursts
 * whenever [NewYearFireworkSalute.launch] is called!
 */
@Composable
fun NewYear2027FireworkBurstOverlay(modifier: Modifier = Modifier) {
    val trigger = NewYearFireworkSalute.triggerCount
    var frameMs by remember { mutableLongStateOf(0L) }
    val bursts = remember { mutableStateListOf<SaluteBurst>() }
    val colors = remember {
        listOf(
            Color(0xFFFFD54F),
            Color(0xFFFFE57F),
            Color(0xFF4FE0FF),
            Color(0xFFFF78C4),
            Color(0xFFFFFFFF),
        )
    }

    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        val rng = Random(trigger * 997L + System.currentTimeMillis())
        repeat(4) { i ->
            val now = System.currentTimeMillis()
            bursts.add(
                SaluteBurst(
                    cx = 0.14f + rng.nextFloat() * 0.72f,
                    cy = 0.16f + rng.nextFloat() * 0.42f,
                    color = colors[rng.nextInt(colors.size)],
                    startedMs = now,
                    radiusDp = 64f + rng.nextFloat() * 44f,
                )
            )
            delay(130L)
        }
    }

    if (bursts.isEmpty()) return

    LaunchedEffect(bursts.size) {
        while (bursts.isNotEmpty()) {
            withFrameNanos { frameMs = System.currentTimeMillis() }
            bursts.removeAll { (System.currentTimeMillis() - it.startedMs) > 1250L }
            delay(24L)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val now = if (frameMs == 0L) System.currentTimeMillis() else frameMs
        for (b in bursts) {
            val age = ((now - b.startedMs).coerceAtLeast(0L)) / 1250f
            if (age in 0f..1f) {
                val ease = 1f - (1f - age) * (1f - age)
                val alpha = (1f - age * age).coerceIn(0f, 1f)
                val cx = b.cx * size.width
                val cy = b.cy * size.height + (age * age * 26.dp.toPx())
                val r = ease * b.radiusDp.dp.toPx()
                for (ray in 0 until 14) {
                    val ang = (ray / 14f) * 6.28318f
                    val ex = cx + cos(ang) * r
                    val ey = cy + sin(ang) * r
                    val tx = cx + cos(ang) * (r * 0.56f)
                    val ty = cy + sin(ang) * (r * 0.56f)
                    drawLine(
                        color = b.color.copy(alpha = alpha * 0.88f),
                        start = Offset(tx, ty),
                        end = Offset(ex, ey),
                        strokeWidth = 2.4.dp.toPx(),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = 2.2.dp.toPx() * (1f - age * 0.35f),
                        center = Offset(ex, ey),
                    )
                }
                for (ray in 0 until 7) {
                    val ang = (ray / 7f) * 6.28318f + 0.4f
                    val ix = cx + cos(ang) * (r * 0.48f)
                    val iy = cy + sin(ang) * (r * 0.48f)
                    drawCircle(Color(0xFFFFF8E1).copy(alpha = alpha * 0.9f), 1.8.dp.toPx(), Offset(ix, iy))
                }
            }
        }
    }
}
