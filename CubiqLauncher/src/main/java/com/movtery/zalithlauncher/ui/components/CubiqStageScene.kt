package com.movtery.zalithlauncher.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as NativeGraphicsCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LightingColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as NativePath
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.NativeCanvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationState
import com.movtery.zalithlauncher.ui.theme.FestiveScene
import com.movtery.zalithlauncher.ui.theme.StageBackdrop
import com.movtery.zalithlauncher.ui.theme.blendSrgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class SkinPose(val id: String, val label: String) {
    STILL("still", "Still"),
    IDLE("idle", "Idle"),
    WALKING("walk", "Walk"),
    WAVING("wave", "Wave"),
    DANCE("dance", "Dance");

    companion object {
        fun fromId(id: String): SkinPose = entries.find { it.id == id } ?: DANCE
    }
}

/**
 * Optional 3D cosmetic box attached to a bone on the character rig (head, body, arms, legs, or companion pet).
 */
data class CubiqCosmeticBox(
    val bone: Int,
    val x0: Float,
    val y0: Float,
    val z0: Float,
    val x1: Float,
    val y1: Float,
    val z1: Float,
    val faces: Array<Bitmap?>,
    val bobAmplitude: Float = 0f,
    val bobSpeed: Float = 2f,
    val spinSpeed: Float = 0f,
    val mirrorX: Boolean = false,
    val flapAmplitude: Float = 0f,
    val flapSpeed: Float = 0f,
    val flapSign: Float = 1f,
    val cullBackface: Boolean = true,
) {
    object Bone {
        const val HEAD = 0
        const val BODY = 1
        const val RIGHT_ARM = 2
        const val LEFT_ARM = 3
        const val RIGHT_LEG = 4
        const val LEFT_LEG = 5
        const val CAPE = 6
        const val PET_ORBIT = 7
        const val PET_COMPANION = 8
    }
}

@Composable
fun CubiqLobbyBackground(
    state: CubiqCustomizationState,
    figureX: Dp = 150.dp,
    feetFromBottom: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val colors = remember(state.themePackId, state.accentId, state.customAccentHex) { state.resolveColors() }
    val dimAlpha = (state.wallpaperDimPct.coerceIn(0, 85) / 100f)

    Box(modifier.fillMaxSize()) {
        when (state.backdrop) {
            StageBackdrop.NONE -> {
                Box(Modifier.fillMaxSize().background(if (colors.dark) Color.Black else colors.bg))
            }
            StageBackdrop.SCENE -> {
                Box(Modifier.fillMaxSize().cubiqStageScene(colors.accent, feetFromBottom, figureX))
                if (state.wallpaperMotionOn) PixelSceneMotion(colors.accent, Modifier.fillMaxSize())
            }
            StageBackdrop.CHERRY_VIDEO,
            StageBackdrop.CAVE_VIDEO,
            StageBackdrop.TOWN_VIDEO,
            StageBackdrop.FIREPLACE_VIDEO -> {
                val id = state.backdrop.assetKey
                AssetImageLayer("wallpapers/$id.jpg", Modifier.fillMaxSize())
                if (state.wallpaperMotionOn) {
                    androidx.compose.runtime.key(id) {
                        WallpaperVideoLayer("wallpapers/$id.mp4", Modifier.fillMaxSize())
                    }
                }
            }
            StageBackdrop.GOLDEN_STILL,
            StageBackdrop.CAVE_STILL,
            StageBackdrop.TOWN_STILL,
            StageBackdrop.FIREPLACE_STILL -> {
                AssetImageLayer("wallpaper-stills/${state.backdrop.assetKey}.webp", Modifier.fillMaxSize())
            }
            StageBackdrop.CUSTOM_IMAGE -> {
                if (state.customWallpaperUri.isNotBlank()) {
                    CustomWallpaperLayer(state.customWallpaperUri, Modifier.fillMaxSize())
                } else {
                    Box(Modifier.fillMaxSize().cubiqStageScene(colors.accent, feetFromBottom, figureX))
                }
            }
        }

        if (dimAlpha > 0f && state.backdrop != StageBackdrop.NONE && state.backdrop != StageBackdrop.SCENE) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimAlpha)))
        }

        // Midnight New Year 2027 champagne-gold & cyan spotlight rays, or legacy warm Santa overlay
        if (state.isNewYearThemeActive && state.backdrop != StageBackdrop.NONE && state.backdrop != StageBackdrop.SCENE) {
            Box(
                Modifier
                    .fillMaxSize()
                    .cubiqNewYearSpotlightOverlay(colors.accent, feetFromBottom, figureX)
            )
        } else if (state.isSantaThemeActive && state.backdrop != StageBackdrop.NONE && state.backdrop != StageBackdrop.SCENE) {
            Box(
                Modifier
                    .fillMaxSize()
                    .cubiqWarmSantaOverlay(colors.accent, feetFromBottom, figureX)
            )
        }

        // FestiveLayer is rendered on the background layer behind the launcher UI.
    }
}

@Composable
fun FestiveLayer(
    scene: FestiveScene,
    snow: Boolean,
    motionOn: Boolean,
    santaPalette: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    var frameMs by remember { mutableLongStateOf(0L) }
    val flakes = remember {
        val rng = Random(2027)
        List(64) {
            SnowFlake(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                speed = 0.025f + rng.nextFloat() * 0.055f,
                phase = rng.nextFloat() * 6.283f,
                big = it % 3 == 0,
            )
        }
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

    val isNewYear = scene == FestiveScene.NEW_YEAR
    val bulbColors = remember(isNewYear) {
        if (isNewYear) {
            // Cohesive New Year 2027 champagne gold, amber, warm ivory & diamond sparkle
            listOf(
                Color(0xFFFFD54F),
                Color(0xFFFFE57F),
                Color(0xFFFFA726),
                Color(0xFFFFF8E1),
            )
        } else {
            // Authentic MeliDa FestiveLayer crisp pixel-art holiday bulb palette
            listOf(
                Color(0xFFFF5A5A),
                Color(0xFFFFD24A),
                Color(0xFF5AD06A),
                Color(0xFF5AB4FF),
            )
        }
    }
    val confettiColors = remember {
        listOf(
            Color(0xFFFFD54F),
            Color(0xFFFFE082),
            Color(0xFFFFB300),
            Color(0xFFFFFFFF),
            Color(0xFF4FE0FF),
            Color(0xFFFF78C4),
        )
    }

    Canvas(modifier) {
        val t = (frameMs % 600_000L) / 1000f
        val px = max(2f, floor(3f * density))

        // Shimmering golden dust & confetti ribbons (New Year 2027) or crisp snowfall (Winter)
        if (snow) {
            val count = if (isNewYear) 38 else 30
            for (i in 0 until count) {
                val f = flakes[i]
                val speedMult = if (isNewYear) 1.05f else 1f
                val py = if (motionOn) ((f.y + t * f.speed * speedMult) % 1f) else f.y
                val drift = sin(t * (if (isNewYear) 1.15f else 0.75f) + f.phase) * 0.02f * size.width
                val pxX = (f.x * size.width + drift).coerceIn(0f, size.width)
                if (isNewYear) {
                    val col = confettiColors[i % confettiColors.size]
                    val twinkle = if (motionOn) (0.55f + 0.45f * sin(t * 3.4f + f.phase)) else 0.85f
                    if (i % 3 == 0) {
                        // Delicate tiny glowing starlight orb
                        val r = (if (f.big) 2.6f else 1.8f) * density
                        drawCircle(col.copy(alpha = 0.25f * twinkle), r * 2.1f, Offset(pxX, py * size.height))
                        drawCircle(col.copy(alpha = 0.92f * twinkle), r, Offset(pxX, py * size.height))
                    } else {
                        // Soft floating diagonal confetti shimmer
                        val w = (if (f.big) 4.2f else 3f) * density
                        val h = 1.8f * density
                        drawRect(col.copy(alpha = 0.78f * twinkle), Offset(pxX, py * size.height), Size(w, h))
                    }
                } else {
                    val side = if (f.big) px * 1.8f else px
                    drawRect(Color(0xDDF4F9FF), Offset(floor(pxX), floor(py * size.height)), Size(side, side))
                }
            }
        }

        // Dynamic hanging golden fairy lights (New Year 2027) or holiday garland (Winter)
        val bulbs = 14
        val sway = if (motionOn) sin(t * 1.35f) * 2.2f * density else 0f
        val wireTopY = 2f * density
        val drapeDepth = 17f * density + sway
        val wireMidY = drapeDepth + 13f * density
        val wireColor = if (isNewYear) Color(0xFF7A5A1A) else Color(0xFF2E4A2E)
        val socketColor = if (isNewYear) Color(0xFF2E220B) else Color(0xFF1A221A)
        val wirePath = Path().apply {
            moveTo(0f, wireTopY)
            quadraticTo(size.width * 0.5f, wireMidY, size.width, wireTopY)
        }
        drawPath(wirePath, wireColor, style = Stroke(width = max(1.5f, px * 0.7f)))

        val cycleOffset = if (motionOn) (t * (if (isNewYear) 2.1f else 1.5f)).toInt() else 0
        for (i in 1..bulbs) {
            val u = i / (bulbs + 1f)
            val inv = 1f - u
            val cx = u * size.width + (if (motionOn) sin(t * 1.8f + i * 0.6f) * 1.2f * density else 0f)
            val cy = inv * inv * wireTopY + 2f * inv * u * wireMidY + u * u * wireTopY
            val tone = bulbColors[(i + cycleOffset) % bulbColors.size]
            val pulse = if (motionOn) (0.78f + 0.22f * sin(t * 2.6f + i * 0.9f)) else 1f
            if (isNewYear) {
                // Smooth warm glowing golden fairy bulb
                drawLine(wireColor, Offset(cx, cy), Offset(cx, cy + 5f * density), strokeWidth = 1.2f * density)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tone.copy(alpha = 0.48f * pulse), Color.Transparent),
                        center = Offset(cx, cy + 8.5f * density),
                        radius = 12f * density,
                    ),
                    center = Offset(cx, cy + 8.5f * density),
                    radius = 12f * density,
                )
                drawCircle(socketColor, 2.2f * density, Offset(cx, cy + 5.6f * density))
                drawCircle(tone.copy(alpha = pulse), 3.6f * density, Offset(cx, cy + 8.5f * density))
                drawCircle(Color(0xEEFFFFFF), 1.3f * density, Offset(cx - 1f * density, cy + 7.4f * density))
            } else {
                drawRect(wireColor, Offset(floor(cx - px * 0.25f), floor(cy)), Size(max(1f, px * 0.5f), px * 1.5f))
                drawRect(tone.copy(alpha = 0.28f * pulse), Offset(floor(cx - px * 1.9f), floor(cy + px * 1.1f)), Size(px * 3.8f, px * 4.8f))
                drawRect(socketColor, Offset(floor(cx - px * 0.7f), floor(cy + px * 1.3f)), Size(px * 1.4f, px * 0.9f))
                drawRect(tone.copy(alpha = pulse), Offset(floor(cx - px), floor(cy + px * 2.1f)), Size(px * 2f, px * 3f))
                drawRect(Color(0xCCFFFFFF), Offset(floor(cx - px * 0.5f), floor(cy + px * 2.6f)), Size(px * 0.7f, px * 0.9f))
            }
        }

        // Smooth golden starburst fireworks for New Year 2027!
        if (isNewYear && motionOn) {
            val anchors = listOf(
                0.15f to 0.24f,
                0.36f to 0.16f,
                0.56f to 0.22f,
                0.76f to 0.18f,
                0.88f to 0.30f,
            )
            val fwColors = listOf(
                Color(0xFFFFD54F),
                Color(0xFFFFE57F),
                Color(0xFF4FE0FF),
                Color(0xFFFF78C4),
                Color(0xFFFFCA28),
            )
            for (b in anchors.indices) {
                val period = 3.2f
                val cycle = ((t + b * 0.67f) % period) / period
                if (cycle <= 0.68f) {
                    val prog = cycle / 0.68f
                    val ease = 1f - (1f - prog) * (1f - prog)
                    val alpha = (1f - prog * prog).coerceIn(0f, 1f)
                    val cx = anchors[b].first * size.width
                    val cy = anchors[b].second * size.height + (prog * prog * 18f * density)
                    val outerRadius = ease * (58f + (b % 2) * 14f) * density
                    val innerRadius = outerRadius * 0.52f
                    val col = fwColors[b].copy(alpha = alpha)
                    val coreCol = Color(0xFFFFFFFF).copy(alpha = (alpha * 1.1f).coerceAtMost(1f))
                    // Soft radial flash glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(col.copy(alpha = alpha * 0.42f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = (outerRadius * 0.6f).coerceAtLeast(1f),
                        ),
                        center = Offset(cx, cy),
                        radius = (outerRadius * 0.6f).coerceAtLeast(1f),
                    )
                    // Outer radial spark streaks with glowing tips
                    val rays = 12
                    for (ray in 0 until rays) {
                        val ang = (ray / rays.toFloat()) * 6.28318f + (b * 0.22f)
                        val ex = cx + cos(ang) * outerRadius
                        val ey = cy + sin(ang) * outerRadius
                        val tx = cx + cos(ang) * (outerRadius * 0.62f)
                        val ty = cy + sin(ang) * (outerRadius * 0.62f)
                        drawLine(col.copy(alpha = alpha * 0.85f), Offset(tx, ty), Offset(ex, ey), strokeWidth = 1.9f * density)
                        drawCircle(coreCol, 1.9f * density * (1f - prog * 0.4f), Offset(ex, ey))
                    }
                    // Inner counter-rotated sparkle ring
                    for (ray in 0 until 6) {
                        val ang = (ray / 6f) * 6.28318f + 0.52f
                        val ix = cx + cos(ang) * innerRadius
                        val iy = cy + sin(ang) * innerRadius
                        drawCircle(coreCol.copy(alpha = alpha * 0.8f), 1.5f * density, Offset(ix, iy))
                    }
                }
            }
        }
    }
}

private data class SnowFlake(val x: Float, val y: Float, val speed: Float, val phase: Float, val big: Boolean)

@Composable
private fun AssetImageLayer(assetPath: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, assetPath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(assetPath).use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
            }.getOrNull()
        }
    }
    bitmap?.let { img ->
        Image(bitmap = img, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    }
}

@Composable
private fun CustomWallpaperLayer(uriOrPath: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uriOrPath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(uriOrPath)
                if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                } else {
                    context.contentResolver.openInputStream(Uri.parse(uriOrPath))?.use {
                        BitmapFactory.decodeStream(it)?.asImageBitmap()
                    }
                }
            }.getOrNull()
        }
    }
    bitmap?.let { img ->
        Image(bitmap = img, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    }
}

@Composable
private fun WallpaperVideoLayer(assetPath: String, modifier: Modifier = Modifier) {
    var sizeW by remember { mutableStateOf(0) }
    var sizeH by remember { mutableStateOf(0) }
    var mediaSize by remember { mutableStateOf(0 to 0) }
    var viewRef by remember { mutableStateOf<TextureView?>(null) }

    LaunchedEffect(sizeW, sizeH, mediaSize, viewRef) {
        val view = viewRef ?: return@LaunchedEffect
        val (mw, mh) = mediaSize
        if (sizeW <= 0 || sizeH <= 0 || mw <= 0 || mh <= 0) return@LaunchedEffect
        val scaleFactor = max(sizeW.toFloat() / mw, sizeH.toFloat() / mh)
        val sx = mw * scaleFactor / sizeW
        val sy = mh * scaleFactor / sizeH
        view.setTransform(Matrix().apply { setScale(sx, sy, sizeW / 2f, sizeH / 2f) })
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                viewRef = this
                var player: MediaPlayer? = null
                var surface: Surface? = null

                fun releaseAll() {
                    runCatching { player?.release() }; player = null
                    runCatching { surface?.release() }; surface = null
                }

                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        sizeW = width; sizeH = height
                        val s = Surface(st).also { surface = it }
                        runCatching {
                            MediaPlayer().apply {
                                setSurface(s)
                                val fdOk = runCatching {
                                    val afd = ctx.assets.openFd(assetPath)
                                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                    afd.close()
                                    true
                                }.getOrDefault(false)
                                if (!fdOk) {
                                    val cacheDir = File(ctx.cacheDir, "wallpaper_videos").apply { mkdirs() }
                                    val cached = File(cacheDir, assetPath.replace('/', '_'))
                                    if (!cached.exists() || cached.length() < 1024L) {
                                        ctx.assets.open(assetPath).use { input ->
                                            cached.outputStream().use { out -> input.copyTo(out) }
                                        }
                                    }
                                    setDataSource(cached.absolutePath)
                                }
                                isLooping = true
                                setVolume(0f, 0f)
                                setOnPreparedListener { mp ->
                                    mediaSize = mp.videoWidth to mp.videoHeight
                                    mp.start()
                                }
                                setOnErrorListener { _, _, _ -> true }
                                prepareAsync()
                            }.also { player = it }
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                        sizeW = width; sizeH = height
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        releaseAll()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
        modifier = modifier.onSizeChanged { sizeW = it.width; sizeH = it.height },
    )
}

fun Modifier.cubiqNewYearSpotlightOverlay(accent: Color, feetFromBottom: Dp, figureX: Dp): Modifier = drawWithCache {
    val width = size.width; val height = size.height
    val feetX = if (layoutDirection == LayoutDirection.Ltr) figureX.toPx() else width - figureX.toPx()
    val centre = Offset(feetX, height * 0.48f)
    val diagonal = hypot(width, height)
    // Cohesive rich obsidian-gold celebration wash & champagne spotlight rays
    val nightTint = Brush.verticalGradient(
        0f to Color(0x66161005),
        0.55f to Color(0x331E1608),
        1f to Color(0x700B0802),
    )
    val goldGlow = Brush.radialGradient(
        0f to blendSrgb(accent, Color.White, 0.72f).copy(alpha = 0.28f),
        0.35f to Color(0xFFFFCA28).copy(alpha = 0.14f),
        0.72f to Color.Transparent,
        center = centre,
        radius = max(diagonal * 0.44f, 1f),
    )
    val cornerGlow = Brush.radialGradient(
        0f to Color(0xFFFFE082).copy(alpha = 0.16f),
        0.48f to Color(0xFFFFB300).copy(alpha = 0.06f),
        1f to Color.Transparent,
        center = Offset(width * 0.84f, height * 0.18f),
        radius = max(diagonal * 0.36f, 1f),
    )
    val reach = max(diagonal * 0.58f, 1f)
    val rayBrush = Brush.radialGradient(
        0f to Color(0xFFFFE57F).copy(alpha = 0.09f),
        0.5f to Color(0xFFFFCA28).copy(alpha = 0.03f),
        1f to Color.Transparent,
        center = centre,
        radius = reach * 0.82f,
    )
    val rays = Path()
    val bounds = Rect(centre.x - reach, centre.y - reach, centre.x + reach, centre.y + reach)
    val countRays = 14
    for (ray in 0 until countRays) {
        rays.moveTo(centre.x, centre.y)
        rays.arcTo(bounds, ray * 360f / countRays + 4.5f, (180f / countRays) * 0.82f, false)
        rays.close()
    }
    onDrawBehind {
        drawRect(nightTint)
        drawRect(goldGlow)
        drawRect(cornerGlow)
        drawPath(rays, rayBrush)
    }
}

fun Modifier.cubiqWarmSantaOverlay(accent: Color, feetFromBottom: Dp, figureX: Dp): Modifier = drawWithCache {
    val width = size.width; val height = size.height
    val feetX = if (layoutDirection == LayoutDirection.Ltr) figureX.toPx() else width - figureX.toPx()
    val centre = Offset(feetX, height / 2f)
    val diagonal = hypot(width, height)
    val warmGlow = Brush.radialGradient(
        0f to blendSrgb(accent, Color.White, 0.72f).copy(alpha = 0.26f),
        0.35f to accent.copy(alpha = 0.14f),
        0.72f to Color.Transparent,
        center = centre,
        radius = max(diagonal * 0.44f, 1f),
    )
    val reach = max(diagonal * 0.55f, 1f)
    val rayBrush = Brush.radialGradient(
        0f to Color.White.copy(alpha = 0.06f),
        0.5f to Color.White.copy(alpha = 0.025f),
        1f to Color.Transparent,
        center = centre,
        radius = reach * 0.78f,
    )
    val rays = Path()
    val bounds = Rect(centre.x - reach, centre.y - reach, centre.x + reach, centre.y + reach)
    val countRays = 14
    for (ray in 0 until countRays) {
        rays.moveTo(centre.x, centre.y)
        rays.arcTo(bounds, ray * 360f / countRays + 6.3f, (180f / countRays) * 0.9f, false)
        rays.close()
    }
    onDrawBehind {
        drawRect(warmGlow)
        drawPath(rays, rayBrush)
    }
}

fun Modifier.cubiqStageScene(accent: Color, feetFromBottom: Dp, figureX: Dp): Modifier = drawWithCache {
    val width = size.width; val height = size.height
    val core = blendSrgb(accent, Color.White, 0.68f)
    val mid = blendSrgb(accent, Color.Black, 0.82f)
    val edge = blendSrgb(accent, Color.Black, 0.66f)
    val deep = blendSrgb(accent, Color.Black, 0.50f)
    val voidCol = blendSrgb(accent, Color.Black, 0.34f)

    val feetX = if (layoutDirection == LayoutDirection.Ltr) figureX.toPx() else width - figureX.toPx()
    val centre = Offset(feetX, height / 2f)
    val diagonal = hypot(width, height)

    val glow = Brush.radialGradient(
        0f to core, 0.16f to core, 0.40f to mid, 0.62f to edge, 0.82f to deep, 1f to voidCol,
        center = centre, radius = max(diagonal * 0.42f, 1f),
    )

    val reach = max(diagonal * 0.55f, 1f)
    val rayLight = Color.White
    val rayBrush = Brush.radialGradient(
        0f to rayLight.copy(alpha = 0.08f), 0.08f to rayLight.copy(alpha = 0.08f),
        0.54f to rayLight.copy(alpha = 0.03f), 1f to rayLight.copy(alpha = 0f),
        center = centre, radius = reach * 0.78f,
    )
    val rays = Path()
    val bounds = Rect(centre.x - reach, centre.y - reach, centre.x + reach, centre.y + reach)
    val countRays = 14
    for (ray in 0 until countRays) {
        rays.moveTo(centre.x, centre.y)
        rays.arcTo(bounds, ray * 360f / countRays + 6.3f, (180f / countRays) * 0.9f, false)
        rays.close()
    }

    val unit = density
    val pixels = generateStagePixels(width / unit, height / unit)
    val feetY = height - feetFromBottom.toPx()
    val poolBrush = Brush.radialGradient(
        0f to Color.White.copy(alpha = 0.16f), 0.6f to Color.White.copy(alpha = 0.07f), 1f to Color.Transparent,
        center = Offset(feetX, feetY + 2f * unit), radius = max(width * 0.2f, 1f),
    )
    val shadeBrush = Brush.radialGradient(
        0f to Color(0xFF00280C).copy(alpha = 0.38f), 0.55f to Color(0xFF00280C).copy(alpha = 0.2f), 1f to Color.Transparent,
        center = Offset(feetX, feetY + 4f * unit), radius = max(width * 0.085f, 1f),
    )
    val floorTop = height * 0.7f
    val floor = Brush.verticalGradient(0f to Color.Black.copy(alpha = 0f), 1f to Color.Black.copy(alpha = 0.28f), startY = floorTop, endY = height)

    onDrawBehind {
        drawRect(glow)
        drawPath(rays, rayBrush)
        var at = 0
        while (at < pixels.size) {
            val r = (pixels[at + 2] * 0.18f * unit).coerceAtLeast(1.4f * unit)
            val cx = pixels[at] * unit
            val cy = pixels[at + 1] * unit
            val a = pixels[at + 3] * 1.4f
            // Soft bokeh glow dot instead of dull blocky square
            drawCircle(rayLight.copy(alpha = a * 0.45f), r * 2.2f, Offset(cx, cy))
            drawCircle(rayLight.copy(alpha = a), r * 0.7f, Offset(cx, cy))
            at += 4
        }
        drawEllipseGlow(Offset(feetX, feetY + 2f * unit), width * 0.2f, height * 0.05f, poolBrush)
        drawEllipseGlow(Offset(feetX, feetY + 4f * unit), width * 0.085f, height * 0.02f, shadeBrush)
        drawRect(floor, Offset(0f, floorTop), Size(width, height - floorTop))
    }
}

private fun DrawScope.drawEllipseGlow(centre: Offset, rx: Float, ry: Float, brush: Brush) {
    if (rx <= 0f || ry <= 0f) return
    scale(scaleX = 1f, scaleY = ry / rx, pivot = centre) {
        drawRect(brush, Offset(centre.x - rx, centre.y - rx), Size(rx * 2f, rx * 2f))
    }
}

private fun generateStagePixels(widthDp: Float, heightDp: Float): FloatArray {
    if (widthDp <= 0f || heightDp <= 0f) return FloatArray(0)
    val count = round(widthDp * heightDp / 26_000f).toInt()
    val out = FloatArray(count * 4); val cx = widthDp / 2f; val cy = heightDp / 2f; val reach = hypot(widthDp, heightDp) * 0.6f
    var seed = 1337L
    for (i in 0 until count) {
        seed = seed * 16807L % 2147483647L; val x = seed.toFloat() / 2147483647L * widthDp
        seed = seed * 16807L % 2147483647L; val y = seed.toFloat() / 2147483647L * heightDp
        seed = seed * 16807L % 2147483647L; val side = 10f + floor(seed.toDouble() / 2147483647L * 3f).toFloat() * 7f
        seed = seed * 16807L % 2147483647L
        val near = max(0.4f, 1f - hypot(x - cx, y - cy) / max(reach, 1f))
        val alpha = (0.05f + seed.toFloat() / 2147483647L * 0.07f) * near
        val at = i * 4; out[at] = x; out[at + 1] = y; out[at + 2] = side; out[at + 3] = alpha
    }
    return out
}

@Composable
private fun PixelSceneMotion(accent: Color, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    var frameAt by remember { mutableLongStateOf(0L) }
    val sparks = remember {
        List(16) {
            SparkItem(Random.nextFloat(), Random.nextFloat() * 0.85f + 0.08f, 0.025f + Random.nextFloat() * 0.035f, Random.nextFloat() * 6.28f, if (it % 3 == 0) 7f else 5f, it % 4 == 0)
        }
    }
    var waveOrigin by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { nanos ->
                val ms = nanos / 1_000_000L
                frameAt = ms
                if (waveOrigin == 0L || ms - waveOrigin > 6800L) waveOrigin = ms
            }
            delay(33L)
        }
    }

    Canvas(modifier) {
        val now = frameAt
        val waveAge = (now - waveOrigin).toFloat()
        // Smooth expanding luminous halo ring (replaces the old chunky square grid wave!)
        if (waveAge in 0f..2200f) {
            val wp = waveAge / 2200f
            val radius = hypot(size.width, size.height) * 0.75f * wp
            val fade = (1f - wp) * (1f - wp)
            drawCircle(
                color = accent.copy(alpha = 0.08f * fade),
                radius = radius,
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = (18f * (1f - wp) + 2f) * density),
            )
        }
        val t = (now % 100_000L) / 1000f
        for (s in sparks) {
            val py = ((s.y - (t * s.speed)) % 1f + 1f) % 1f
            val twinkle = 0.45f + 0.55f * sin(t * 2.8f + s.phase)
            val alpha = twinkle * 0.78f
            val r = (s.sizeDp * 0.36f) * density
            val x = s.x * size.width + sin(t * 1.3f + s.phase) * 8f * density
            val y = py * size.height
            val col = if (s.warm) Color(0xFFFFE082) else Color.White
            // Soft bokeh glow + crisp tiny sparkle dot
            drawCircle(col.copy(alpha = alpha * 0.28f), r * 2.6f, Offset(x, y))
            drawCircle(col.copy(alpha = alpha), r, Offset(x, y))
        }
    }
}

private data class SparkItem(val x: Float, val y: Float, val speed: Float, val phase: Float, val sizeDp: Float, val warm: Boolean)

private object StageSnapshotCache {
    private const val MAX_ENTRIES = 48
    private val map = Collections.synchronizedMap(
        object : LinkedHashMap<String, Bitmap>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > MAX_ENTRIES
        },
    )
    fun get(key: String): Bitmap? = map[key]
    fun put(key: String, bmp: Bitmap) { map[key] = bmp }
}

/**
 * Interactive 3D UV-mapped skin character stage matching Cubiq Reimagined / Millida physics,
 * supporting Steve & Alex slim arms, outer skin overlays, 3D capes + moving/animated capes,
 * dancing/waving/walking/idle poses, tap hop, drag spin, and 3D Millida-style cosmetic overlays.
 */
@Composable
fun Cubiq3DSkinStage(
    skinBitmap: Bitmap?,
    capeBitmap: Bitmap?,
    slim: Boolean,
    modifier: Modifier = Modifier,
    pose: SkinPose = SkinPose.DANCE,
    interactive: Boolean = true,
    background: Color = Color.Transparent,
    onTap: (() -> Unit)? = null,
    hopKey: Any? = null,
    clipToFrame: Boolean = false,
    snapshotKey: String? = null,
    heroZoom: Float = 1f,
    animatedCapeFrames: List<Bitmap>? = null,
    animatedCapeFps: Float = 8f,
    capeFlutter: Boolean = true,
    cosmeticBoxes: List<CubiqCosmeticBox> = emptyList(),
) {
    val wardrobeRev = com.movtery.zalithlauncher.ui.screens.content.CubiqStageWardrobeState.wardrobeRevision
    val maskBitmaps = com.movtery.zalithlauncher.ui.screens.content.CubiqStageWardrobeState.activeMaskBitmaps
    val skinAtlas = remember(skinBitmap, slim, wardrobeRev, maskBitmaps.size) {
        skinBitmap?.let { buildSkinAtlas(it, slim, maskBitmaps) }
    }
    val staticCapeAtlas = remember(capeBitmap) { capeBitmap?.let { buildCapeAtlas(it) } }
    val animCapeAtlases = remember(animatedCapeFrames) {
        animatedCapeFrames?.mapNotNull { buildCapeAtlas(it) }?.takeIf { it.isNotEmpty() }
    }
    val motion = remember { StageMotion(hopKey) }
    val renderer = remember { SkinRenderer() }
    val tap = rememberUpdatedState(onTap)
    val silhouette = Color(0x88E0EAFF)
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var onScreen by remember { mutableStateOf(true) }

    val useSnapshot = !interactive && snapshotKey != null
    val hasAnimatedCape = animCapeAtlases != null && animCapeAtlases.size > 1
    val animatePose = (pose != SkinPose.STILL || hasAnimatedCape || cosmeticBoxes.any { it.bobAmplitude > 0f || it.spinSpeed != 0f }) && !useSnapshot
    val live = (animatePose || interactive) && !useSnapshot
    val running = live && onScreen && lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val roomy = interactive || pose == SkinPose.WAVING || pose == SkinPose.DANCE

    LaunchedEffect(motion, hopKey) { motion.hopFor(hopKey) }

    LaunchedEffect(motion, running, animatePose) {
        if (!running) return@LaunchedEffect
        if (animatePose) {
            motion.play(animatePose = true)
        } else {
            snapshotFlow { motion.moving.value }.collectLatest { active ->
                if (active) motion.play(animatePose = false)
            }
        }
    }

    val watched = if (live) {
        Modifier.onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInWindow()
            val visible = bounds.width > 0f && bounds.height > 0f
            if (visible != onScreen) onScreen = visible
        }
    } else {
        Modifier
    }
    val touch = if (interactive) Modifier.stageGestures(motion, tap) else Modifier

    Canvas(
        modifier
            .background(background)
            .then(if (clipToFrame) Modifier.clipToBounds() else Modifier)
            .then(watched)
            .then(touch),
    ) {
        motion.frame.longValue
        val time = if (animatePose) motion.clock else pose.restTime()
        val activeCapeAtlas = when {
            animCapeAtlases != null -> {
                val frameIdx = ((time * animatedCapeFps).toInt().coerceAtLeast(0)) % animCapeAtlases.size
                animCapeAtlases[frameIdx]
            }
            else -> staticCapeAtlas
        }

        if (useSnapshot && snapshotKey != null && size.width >= 2f && size.height >= 2f) {
            val iw = size.width.roundToInt().coerceAtLeast(2)
            val ih = size.height.roundToInt().coerceAtLeast(2)
            val cacheId = "$snapshotKey|${skinBitmap != null}|$slim|${pose.name}|${cosmeticBoxes.size}|${iw}x$ih"
            val cached = StageSnapshotCache.get(cacheId)
            val bmp = cached ?: run {
                val created = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888)
                val offCanvas = NativeGraphicsCanvas(created)
                renderer.render(
                    canvas = offCanvas,
                    width = size.width,
                    height = size.height,
                    atlas = skinAtlas,
                    capeFaces = activeCapeAtlas?.faces,
                    capeHasAlpha = activeCapeAtlas?.hasAlpha ?: false,
                    stance = pose,
                    time = time,
                    motion = motion,
                    slim = slim,
                    silhouette = silhouette,
                    roomy = roomy,
                    heroZoom = heroZoom,
                    capeFlutter = capeFlutter,
                    cosmeticBoxes = cosmeticBoxes,
                )
                StageSnapshotCache.put(cacheId, created)
                created
            }
            drawIntoCanvas { canvas -> canvas.nativeCanvas.drawBitmap(bmp, 0f, 0f, null) }
        } else {
            drawIntoCanvas { canvas ->
                renderer.render(
                    canvas = canvas.nativeCanvas,
                    width = size.width,
                    height = size.height,
                    atlas = skinAtlas,
                    capeFaces = activeCapeAtlas?.faces,
                    capeHasAlpha = activeCapeAtlas?.hasAlpha ?: false,
                    stance = pose,
                    time = time,
                    motion = motion,
                    slim = slim,
                    silhouette = silhouette,
                    roomy = roomy,
                    heroZoom = heroZoom,
                    capeFlutter = capeFlutter,
                    cosmeticBoxes = cosmeticBoxes,
                )
            }
        }
    }
}

private fun Modifier.stageGestures(motion: StageMotion, onTap: State<(() -> Unit)?>): Modifier =
    pointerInput(motion) {
        detectTapGestures(onTap = {
            motion.jump()
            onTap.value?.invoke()
        })
    }.pointerInput(motion) {
        val tracker = VelocityTracker()
        val turnPerPixel = TURN_PER_DP / density
        val tiltPerPixel = TILT_PER_DP / density
        detectHorizontalDragGestures(
            onDragStart = { tracker.resetTracking(); motion.grab() },
            onDragEnd = { motion.release(tracker.calculateVelocity().x * turnPerPixel) },
            onDragCancel = { motion.release(0f) },
        ) { change, dragAmount ->
            tracker.addPosition(change.uptimeMillis, change.position)
            motion.drag(dragAmount * turnPerPixel, change.positionChange().y * tiltPerPixel)
            change.consume()
        }
    }

private fun SkinPose.restTime(): Float = when (this) {
    SkinPose.STILL, SkinPose.IDLE, SkinPose.DANCE -> 0f
    SkinPose.WALKING -> WALK_PERIOD / 4f
    SkinPose.WAVING -> WAVE_PERIOD / 4f
}

private class StageMotion(private var hopKey: Any?) {
    val frame = mutableLongStateOf(0L)
    val moving = mutableStateOf(false)

    var yaw = HOME_YAW; private set
    var pitch = HOME_PITCH; private set
    var hop = NO_HOP; private set
    var clock = 0f; private set
    var capeSwing = 0f; private set

    private var spin = 0f
    private var dragging = false
    private var dragTurn = 0f
    private var rest = 0f
    private var dirty = false

    fun grab() { dragging = true; spin = 0f; dragTurn = 0f; rest = 0f; moving.value = true }
    fun drag(turn: Float, tilt: Float) { yaw = wrapAngle(yaw + turn); pitch = (pitch + tilt).coerceIn(PITCH_MIN, PITCH_MAX); dragTurn += turn; dirty = true }
    fun release(velocity: Float) { dragging = false; rest = 0f; spin = velocity.coerceIn(-SPIN_LIMIT, SPIN_LIMIT); dirty = true; moving.value = true }
    fun jump() { if (hop >= 0f && hop < HOP_RETRIGGER) return; hop = 0f; moving.value = true }
    fun hopFor(key: Any?) { if (key == hopKey) return; hopKey = key; if (key != null) jump() }

    suspend fun play(animatePose: Boolean) {
        var last = -1L
        while (true) {
            val proceed = withFrameNanos { now ->
                val step = if (last < 0L) 0f else ((now - last) / NANOS_PER_SECOND).coerceIn(0f, MAX_STEP)
                last = now
                if (advance(step, animatePose)) frame.longValue = now
                animatePose || !settled()
            }
            if (!proceed) { moving.value = false; return }
        }
    }

    private fun advance(step: Float, animatePose: Boolean): Boolean {
        var changed = dirty; dirty = false
        if (animatePose) { clock = (clock + step) % CLOCK_WRAP; changed = true }
        if (hop >= 0f) { val next = hop + step / HOP_SECONDS; hop = if (next >= 1f) NO_HOP else next; changed = true }
        val turning: Float
        if (dragging) {
            turning = if (step > 0f) dragTurn / step else 0f; dragTurn = 0f
        } else {
            turning = spin
            if (spin != 0f) {
                yaw = wrapAngle(yaw + spin * step)
                spin *= exp(-SPIN_FRICTION * step)
                if (abs(spin) < SPIN_REST) spin = 0f
                rest = 0f; changed = true
            } else if (!atHome()) {
                rest += step
                if (rest >= RETURN_DELAY) { returnHome(step); changed = true }
            }
        }
        if (easeCape(turning, step)) changed = true
        return changed
    }

    private fun settled(): Boolean = !dragging && hop < 0f && spin == 0f && capeSwing == 0f && atHome()
    private fun easeCape(turning: Float, step: Float): Boolean {
        val target = min(abs(turning) * CAPE_SPIN_GAIN, CAPE_SPIN_LIMIT)
        val eased = capeSwing + (target - capeSwing) * (1f - exp(-CAPE_EASE * step))
        val next = if (target == 0f && eased < SETTLE_EPSILON) 0f else eased
        if (next == capeSwing) return false
        capeSwing = next; return true
    }
    private fun returnHome(step: Float) {
        val ease = 1f - exp(-RETURN_RATE * step)
        yaw = wrapAngle(yaw + wrapAngle(homeYaw() - yaw) * ease)
        pitch += (HOME_PITCH - pitch) * ease
        if (atHome()) { yaw = homeYaw(); pitch = HOME_PITCH }
    }
    private fun homeYaw(): Float = if (abs(wrapAngle(HOME_YAW - yaw)) <= abs(wrapAngle(-HOME_YAW - yaw))) HOME_YAW else -HOME_YAW
    private fun atHome(): Boolean = abs(wrapAngle(homeYaw() - yaw)) < SETTLE_EPSILON && abs(HOME_PITCH - pitch) < SETTLE_EPSILON
}

private fun wrapAngle(angle: Float): Float {
    var wrapped = angle % TAU
    if (wrapped > PI_F) wrapped -= TAU
    if (wrapped <= -PI_F) wrapped += TAU
    return wrapped
}

private class SkinRenderer {
    private val view = SkinView()
    private val pose = RigPose()
    private val projection = RigProjection()
    private val texturePaint = Paint().apply { isAntiAlias = false; isFilterBitmap = false; isDither = false }
    private val flatPaint = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
    private val capeSheenPaint = Paint().apply { isAntiAlias = true; style = Paint.Style.FILL }
    private var currentRenderTime: Float = 0f
    private var currentCapeFlutter: Boolean = true
    private var currentCapeHasAlpha: Boolean = false
    private val mapping = Matrix()
    private val source = FloatArray(8)
    private val target = FloatArray(8)
    private val outline = NativePath()
    private val shades = Array(SHADE_LEVELS) { level ->
        val gray = channel(shadeOf(level))
        LightingColorFilter(AndroidColor.rgb(gray, gray, gray), 0)
    }

    private data class DrawFace(
        val depth: Float,
        val boxIdx: Int,
        val faceIdx: Int,
        val bitmap: Bitmap?,
        val shade: Int,
        val mirrored: Boolean,
        val screenX: FloatArray,
        val screenY: FloatArray,
        val cornersBase: Int,
        val cornerIndices: IntArray,
    )

    fun render(
        canvas: NativeCanvas,
        width: Float,
        height: Float,
        atlas: SkinAtlas?,
        capeFaces: Array<Bitmap?>?,
        capeHasAlpha: Boolean = false,
        stance: SkinPose,
        time: Float,
        motion: StageMotion,
        slim: Boolean,
        silhouette: Color,
        roomy: Boolean,
        heroZoom: Float = 1f,
        capeFlutter: Boolean = true,
        cosmeticBoxes: List<CubiqCosmeticBox> = emptyList(),
    ) {
        if (width < 1f || height < 1f) return
        currentRenderTime = time
        currentCapeFlutter = capeFlutter && capeFaces != null
        currentCapeHasAlpha = capeHasAlpha
        val rig = atlas?.rig ?: SkinRig.of(slim, legacy = false)
        view.frame(width, height, roomy, heroZoom)
        view.orient(motion.yaw, motion.pitch)
        poseRig(stance, time, motion.hop, motion.capeSwing, capeFlutter, pose)
        projection.project(rig, pose, view, cosmeticBoxes, time)
        drawFloor(canvas)
        if (atlas == null) {
            drawSilhouette(canvas, rig, width, height, silhouette)
        } else {
            drawTexturedAndCosmetics(canvas, rig, atlas.faces, capeFaces, cosmeticBoxes)
        }
    }

    private fun drawFloor(canvas: NativeCanvas) {
        val fade = (1f - max(pose.lift, 0f) / FLOOR_FADE_LIFT).coerceIn(0f, 1f)
        if (fade <= 0f) return
        val basis = view.basis; val floorY = -view.orbitY
        for (slot in 0 until 4) {
            val x = if (slot == 1 || slot == 2) FLOOR_HALF_WIDTH else -FLOOR_HALF_WIDTH
            val z = if (slot >= 2) FLOOR_HALF_DEPTH else -FLOOR_HALF_DEPTH
            val vx = basis[0] * x + basis[1] * floorY + basis[2] * z
            val vy = basis[3] * x + basis[4] * floorY + basis[5] * z
            val vz = basis[6] * x + basis[7] * floorY + basis[8] * z
            val scale = view.scaleAt(vz)
            target[slot * 2] = view.centerX + vx * scale
            target[slot * 2 + 1] = view.centerY - vy * scale
        }
        traceTarget()
        flatPaint.color = AndroidColor.argb(channel(FLOOR_ALPHA * fade), 0, 0, 0)
        canvas.drawPath(outline, flatPaint)
    }

    private fun drawSilhouette(canvas: NativeCanvas, rig: SkinRig, width: Float, height: Float, tint: Color) {
        val list = ArrayList<Triple<Int, Int, Float>>(40)
        for (part in 0 until SkinPart.CAPE) {
            val box = part * 2 + RigBox.BASE
            for (face in 0 until FACES_PER_BOX) {
                if (facing(rig.boxes[box], box, face) < MIN_FACE_AREA) continue
                list.add(Triple(box, face, meanDepth(rig.boxes[box], box, face)))
            }
        }
        list.sortBy { it.third }
        val layer = canvas.saveLayerAlpha(0f, 0f, width, height, channel(tint.alpha))
        for ((box, face, _) in list) {
            val shade = shadeOf(shadeLevel(rig.boxes[box], box, face, fromInside = false))
            flatPaint.color = AndroidColor.rgb(channel(tint.red * shade), channel(tint.green * shade), channel(tint.blue * shade))
            fillTarget(rig.boxes[box], box, face); traceTarget(); canvas.drawPath(outline, flatPaint)
        }
        canvas.restoreToCount(layer)
    }

    private fun drawTexturedAndCosmetics(
        canvas: NativeCanvas,
        rig: SkinRig,
        faces: Array<Bitmap?>,
        capeFaces: Array<Bitmap?>?,
        cosmeticBoxes: List<CubiqCosmeticBox>,
    ) {
        val drawList = ArrayList<DrawFace>(FACE_SLOTS + cosmeticBoxes.size * 6)
        val capeFromBehind = capeFaces != null && facing(rig.boxes[CAPE_BOX], CAPE_BOX, BoxFace.FRONT) > 0f

        for (box in 0 until BOX_COUNT) {
            val shape = rig.boxes[box]
            val layer = shape.layer
            for (face in 0 until FACES_PER_BOX) {
                val bmp = if (box == CAPE_BOX) capeFaces?.get(face) else faces[box * FACES_PER_BOX + face]
                bmp ?: continue
                val signedArea = facing(shape, box, face)
                if (abs(signedArea) < MIN_FACE_AREA) continue
                val fromInside = signedArea < 0f
                if (fromInside && layer != RigBox.OVERLAY) continue
                val depth = if (box == CAPE_BOX && capeFromBehind) nearestDepth(shape, box, face) else meanDepth(shape, box, face)
                val shade = shadeLevel(shape, box, face, fromInside)
                val corners = IntArray(4) { s -> shape.corner(face, s) }
                drawList.add(
                    DrawFace(
                        depth = depth,
                        boxIdx = box,
                        faceIdx = face,
                        bitmap = bmp,
                        shade = shade,
                        mirrored = shape.mirrored,
                        screenX = projection.screenX,
                        screenY = projection.screenY,
                        cornersBase = box * CORNERS_PER_BOX,
                        cornerIndices = corners,
                    )
                )
            }
        }

        for (cIdx in cosmeticBoxes.indices) {
            val cBox = cosmeticBoxes[cIdx]
            val base = (BOX_COUNT + cIdx) * CORNERS_PER_BOX
            for (face in 0 until FACES_PER_BOX) {
                val bmp = cBox.faces.getOrNull(face) ?: continue
                val corners = IntArray(4) { s -> BoxFace.corner(face, s) }
                var area = 0f
                for (s in 0 until 4) {
                    val f = base + corners[s]; val t = base + corners[(s + 1) % 4]
                    area += projection.screenX[f] * projection.screenY[t] - projection.screenX[t] * projection.screenY[f]
                }
                val signedArea = area * BoxFace.winding(face)
                if (abs(signedArea) < MIN_FACE_AREA) continue
                val fromInside = signedArea < 0f
                if (fromInside && cBox.cullBackface) continue
                var depthSum = 0f
                for (s in 0 until 4) depthSum += projection.viewZ[base + corners[s]]
                val topLeft = base + corners[0]; val topRight = base + corners[1]; val bottomLeft = base + corners[3]
                val shade = computeShade(topLeft, topRight, bottomLeft, BoxFace.winding(face), fromInside)
                drawList.add(
                    DrawFace(
                        depth = depthSum / 4f,
                        boxIdx = BOX_COUNT + cIdx,
                        faceIdx = face,
                        bitmap = bmp,
                        shade = shade,
                        mirrored = cBox.mirrorX,
                        screenX = projection.screenX,
                        screenY = projection.screenY,
                        cornersBase = base,
                        cornerIndices = corners,
                    )
                )
            }
        }

        drawList.sortBy { it.depth }
        for (item in drawList) {
            val bmp = item.bitmap ?: continue
            for (s in 0 until 4) {
                val idx = item.cornersBase + item.cornerIndices[s]
                target[s * 2] = item.screenX[idx]
                target[s * 2 + 1] = item.screenY[idx]
            }
            val w = bmp.width.toFloat(); val h = bmp.height.toFloat()
            val start = if (item.mirrored) w else 0f; val end = if (item.mirrored) 0f else w
            source[0] = start; source[1] = 0f; source[2] = end; source[3] = 0f
            source[4] = end; source[5] = h; source[6] = start; source[7] = h
            if (!mapping.setPolyToPoly(source, 0, target, 0, 4)) continue
            texturePaint.colorFilter = shades[item.shade]
            canvas.drawBitmap(bmp, mapping, texturePaint)
            if (item.boxIdx == CAPE_BOX && currentCapeFlutter && !currentCapeHasAlpha && (item.faceIdx == BoxFace.FRONT || item.faceIdx == BoxFace.BACK)) {
                traceTarget()
                val sx = (target[0] + target[2]) * 0.5f
                val sy = (target[1] + target[3]) * 0.5f
                val ex = (target[4] + target[6]) * 0.5f
                val ey = (target[5] + target[7]) * 0.5f
                val lenSq = (ex - sx) * (ex - sx) + (ey - sy) * (ey - sy)
                if (lenSq > 4f) {
                    val phase = (currentRenderTime * 0.52f) % 1f
                    val p0 = (phase - 0.24f).coerceIn(0f, 1f)
                    val p1 = phase.coerceIn(0f, 1f)
                    val p2 = (phase + 0.24f).coerceIn(0f, 1f)
                    capeSheenPaint.shader = LinearGradient(
                        sx, sy, ex, ey,
                        intArrayOf(
                            0x00FFFFFF,
                            0x14FFE6A8,
                            0x52FFFFFF,
                            0x14FFE6A8,
                            0x00FFFFFF,
                        ),
                        floatArrayOf(0f, p0, p1, p2, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawPath(outline, capeSheenPaint)
                }
            }
        }
    }

    private fun fillTarget(shape: RigBox, box: Int, face: Int) {
        for (slot in 0 until 4) {
            val corner = box * CORNERS_PER_BOX + shape.corner(face, slot)
            target[slot * 2] = projection.screenX[corner]; target[slot * 2 + 1] = projection.screenY[corner]
        }
    }

    private fun traceTarget() {
        outline.rewind(); outline.moveTo(target[0], target[1]); outline.lineTo(target[2], target[3])
        outline.lineTo(target[4], target[5]); outline.lineTo(target[6], target[7]); outline.close()
    }

    private fun facing(shape: RigBox, box: Int, face: Int): Float {
        val base = box * CORNERS_PER_BOX
        val x = projection.screenX; val y = projection.screenY; var area = 0f
        for (slot in 0 until 4) {
            val from = base + shape.corner(face, slot); val to = base + shape.corner(face, (slot + 1) % 4)
            area += x[from] * y[to] - x[to] * y[from]
        }
        return area * BoxFace.winding(face)
    }

    private fun meanDepth(shape: RigBox, box: Int, face: Int): Float {
        val base = box * CORNERS_PER_BOX; var sum = 0f
        for (slot in 0 until 4) sum += projection.viewZ[base + shape.corner(face, slot)]
        return sum / 4f
    }

    private fun nearestDepth(shape: RigBox, box: Int, face: Int): Float {
        val base = box * CORNERS_PER_BOX; var nearest = -Float.MAX_VALUE
        for (slot in 0 until 4) nearest = max(nearest, projection.viewZ[base + shape.corner(face, slot)])
        return nearest
    }

    private fun shadeLevel(shape: RigBox, box: Int, face: Int, fromInside: Boolean): Int {
        val base = box * CORNERS_PER_BOX
        val topLeft = base + shape.corner(face, 0); val topRight = base + shape.corner(face, 1); val bottomLeft = base + shape.corner(face, 3)
        return computeShade(topLeft, topRight, bottomLeft, BoxFace.winding(face), fromInside)
    }

    private fun computeShade(topLeft: Int, topRight: Int, bottomLeft: Int, winding: Int, fromInside: Boolean): Int {
        val x = projection.viewX; val y = projection.viewY; val z = projection.viewZ
        val acrossX = x[topRight] - x[topLeft]; val acrossY = y[topRight] - y[topLeft]; val acrossZ = z[topRight] - z[topLeft]
        val downX = x[bottomLeft] - x[topLeft]; val downY = y[bottomLeft] - y[topLeft]; val downZ = z[bottomLeft] - z[topLeft]
        val nx = downY * acrossZ - downZ * acrossY; val ny = downZ * acrossX - downX * acrossZ; val nz = downX * acrossY - downY * acrossX
        val length = sqrt(nx * nx + ny * ny + nz * nz)
        if (length < MIN_NORMAL) return SHADE_LEVELS - 1
        val side = if (fromInside) -winding else winding
        val lambert = ((nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z) * side / length).coerceAtLeast(0f)
        return (lambert * (SHADE_LEVELS - 1)).roundToInt().coerceIn(0, SHADE_LEVELS - 1)
    }
}

private fun shadeOf(level: Int): Float = AMBIENT + DIFFUSE * level / (SHADE_LEVELS - 1)
private fun channel(value: Float): Int = (value * 255f).roundToInt().coerceIn(0, 255)
private class SkinAtlas(val rig: SkinRig, val faces: Array<Bitmap?>)
private class CapeAtlas(val faces: Array<Bitmap?>, val hasAlpha: Boolean)

private fun cutSkinWithMasks(source: Bitmap, masks: List<Bitmap>): Bitmap {
    if (masks.isEmpty()) return source
    val w = source.width
    val h = source.height
    val out = source.copy(Bitmap.Config.ARGB_8888, true)
    val pixels = IntArray(w * h)
    out.getPixels(pixels, 0, w, 0, 0, w, h)
    for (mask in masks) {
        val mw = mask.width
        val mh = mask.height
        if (mw <= 0 || mh <= 0) continue
        val mPixels = IntArray(mw * mh)
        mask.getPixels(mPixels, 0, mw, 0, 0, mw, mh)
        for (y in 0 until h) {
            val my = (y * mh) / h
            for (x in 0 until w) {
                val mx = (x * mw) / w
                val mp = mPixels[my * mw + mx]
                val a = (mp ushr 24) and 0xFF
                if (a > 128) {
                    val r = (mp ushr 16) and 0xFF
                    val g = (mp ushr 8) and 0xFF
                    val b = mp and 0xFF
                    // Millida cosmetic mask encodes regions hidden underneath the cosmetic in black.
                    if ((r * 299 + g * 587 + b * 114) < 128000) {
                        pixels[y * w + x] = 0
                    }
                }
            }
        }
    }
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
}

private fun buildSkinAtlas(
    source: Bitmap,
    slim: Boolean,
    masks: List<Bitmap> = emptyList(),
): SkinAtlas? {
    val rawSrc = if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
    val src = if (masks.isNotEmpty()) cutSkinWithMasks(rawSrc, masks) else rawSrc
    val width = src.width; val height = src.height
    if (width < SHEET_UNITS || width % SHEET_UNITS != 0 || width / SHEET_UNITS > MAX_SKIN_UNIT) return null
    val legacy = height * 2 == width
    if (!legacy && height != width) return null
    val pixels = IntArray(width * height)
    src.getPixels(pixels, 0, width, 0, 0, width, height)
    val sheet = PixelSheet(pixels, width, width / SHEET_UNITS)
    if (masks.isEmpty()) {
        sheet.makeOpaque(0, 0, 32, 16); sheet.makeOpaque(0, 16, 64, 32)
        if (legacy) sheet.clearWhenSolid(32, 0, 64, 32) else sheet.makeOpaque(16, 48, 48, 64)
    } else {
        if (legacy) sheet.clearWhenSolid(32, 0, 64, 32)
    }
    val rig = SkinRig.of(slim, legacy)
    val faces = arrayOfNulls<Bitmap>(FACE_SLOTS)
    for (box in 0 until CAPE_BOX) {
        val shape = rig.boxes[box]; if (!shape.textured) continue
        for (face in 0 until FACES_PER_BOX) faces[box * FACES_PER_BOX + face] = sheet.slice(shape.textureRect(face), skipEmpty = shape.layer == RigBox.OVERLAY || masks.isNotEmpty())
    }
    return SkinAtlas(rig, faces)
}

private fun buildCapeAtlas(source: Bitmap): CapeAtlas? {
    val raw = if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
    val unit = when {
        raw.width >= 64 && raw.width % 64 == 0 -> raw.width / 64
        raw.width >= 46 && raw.width % 46 == 0 && raw.height * 46 == raw.width * 22 -> raw.width / 46
        raw.width >= 22 && raw.width % 22 == 0 && raw.height * 22 == raw.width * 17 -> raw.width / 22
        else -> (raw.width / SHEET_UNITS).coerceAtLeast(1)
    }
    val frameHeight = if (raw.width >= 64 && raw.width % 64 == 0 && raw.height >= 32 * unit) 32 * unit else raw.height
    val src = if (frameHeight < raw.height) Bitmap.createBitmap(raw, 0, 0, raw.width, frameHeight) else raw
    val width = CAPE_SHEET_COLUMNS * unit
    val height = CAPE_SHEET_ROWS * unit
    if (unit > MAX_CAPE_UNIT || src.width < width || src.height < height) return null
    val pixels = IntArray(width * height)
    src.getPixels(pixels, 0, width, 0, 0, width, height)
    // Preserve intentional cutout transparency (e.g. shaped Millida & OptiFine capes) instead of turning
    // transparent pixels into solid black via makeOpaque().
    val shape = SkinRig.of(slim = false, legacy = false).boxes[CAPE_BOX]
    val sheet = PixelSheet(pixels, width, unit)
    var hasAlpha = false
    val faces = arrayOfNulls<Bitmap>(FACES_PER_BOX)
    for (face in 0 until FACES_PER_BOX) {
        val rect = shape.textureRect(face)
        val l = rect.x * unit; val t = rect.y * unit; val sw = rect.width * unit; val sh = rect.height * unit
        if (face == BoxFace.FRONT || face == BoxFace.BACK) {
            outer@ for (y in t until min(t + sh, height)) {
                for (x in l until min(l + sw, width)) {
                    if ((pixels[y * width + x] ushr 24) < SOLID_ALPHA) {
                        hasAlpha = true
                        break@outer
                    }
                }
            }
        }
        faces[face] = sheet.slice(rect, skipEmpty = false)
    }
    return CapeAtlas(faces, hasAlpha)
}

private class PixelSheet(private val pixels: IntArray, private val width: Int, private val unit: Int) {
    private val height = pixels.size / width
    fun makeOpaque(left: Int, top: Int, right: Int, bottom: Int) {
        for (y in top * unit until min(bottom * unit, height)) for (x in left * unit until min(right * unit, width)) {
            val index = y * width + x; pixels[index] = pixels[index] or OPAQUE
        }
    }
    fun clearWhenSolid(left: Int, top: Int, right: Int, bottom: Int) {
        val rEnd = min(bottom * unit, height); val cEnd = min(right * unit, width)
        for (y in top * unit until rEnd) for (x in left * unit until cEnd) if ((pixels[y * width + x] ushr 24) < SOLID_ALPHA) return
        for (y in top * unit until rEnd) for (x in left * unit until cEnd) pixels[y * width + x] = 0
    }
    fun slice(rect: TexRect, skipEmpty: Boolean): Bitmap? {
        val l = rect.x * unit; val t = rect.y * unit; val sw = rect.width * unit; val sh = rect.height * unit
        if (sw <= 0 || sh <= 0 || l < 0 || t < 0 || l + sw > width || t + sh > height) return null
        if (skipEmpty && isClear(l, t, sw, sh)) return null
        return Bitmap.createBitmap(pixels, t * width + l, width, sw, sh, Bitmap.Config.ARGB_8888)
    }
    private fun isClear(l: Int, t: Int, sw: Int, sh: Int): Boolean {
        for (y in t until t + sh) for (x in l until l + sw) if ((pixels[y * width + x] ushr 24) != 0) return false
        return true
    }
}

private object SkinPart {
    const val HEAD = 0; const val BODY = 1; const val RIGHT_ARM = 2; const val LEFT_ARM = 3
    const val RIGHT_LEG = 4; const val LEFT_LEG = 5; const val CAPE = 6; const val COUNT = 7
}

private object BoxFace {
    const val TOP = 0; const val BOTTOM = 1; const val RIGHT = 2; const val FRONT = 3; const val LEFT = 4; const val BACK = 5
    private val corners = intArrayOf(2, 3, 7, 6, 0, 1, 5, 4, 2, 6, 4, 0, 6, 7, 5, 4, 7, 3, 1, 5, 3, 2, 0, 1)
    fun corner(face: Int, slot: Int): Int = corners[face * 4 + slot]
    fun winding(face: Int): Int = if (face == BOTTOM) -1 else 1
}

private class TexRect(val x: Int, val y: Int, val width: Int, val height: Int)

private fun unwrapFace(u: Int, v: Int, width: Int, height: Int, depth: Int, face: Int): TexRect = when (face) {
    BoxFace.TOP -> TexRect(u + depth, v, width, depth)
    BoxFace.BOTTOM -> TexRect(u + depth + width, v, width, depth)
    BoxFace.RIGHT -> TexRect(u, v + depth, depth, height)
    BoxFace.FRONT -> TexRect(u + depth, v + depth, width, height)
    BoxFace.LEFT -> TexRect(u + depth + width, v + depth, depth, height)
    else -> TexRect(u + depth * 2 + width, v + depth, width, height)
}

private class RigBox(
    val part: Int, val layer: Int, val x0: Float, val y0: Float, val z0: Float, val x1: Float, val y1: Float, val z1: Float,
    private val u: Int, private val v: Int, private val width: Int, private val height: Int, private val depth: Int,
    val mirrored: Boolean, val turned: Boolean, val textured: Boolean,
) {
    fun corner(face: Int, slot: Int): Int { val c = BoxFace.corner(face, slot); return if (turned) c xor TURN_MASK else c }
    fun textureRect(face: Int): TexRect {
        val r = when { !mirrored -> face; face == BoxFace.RIGHT -> BoxFace.LEFT; face == BoxFace.LEFT -> BoxFace.RIGHT; else -> face }
        return unwrapFace(u, v, width, height, depth, r)
    }
    companion object { const val BASE = 0; const val OVERLAY = 1; const val CLOAK = 2; private const val TURN_MASK = 5 }
}

private fun rigBox(part: Int, layer: Int, x: Float, y: Float, z: Float, width: Int, height: Int, depth: Int, u: Int, v: Int, inflate: Float = 0f, mirrored: Boolean = false, turned: Boolean = false, textured: Boolean = true): RigBox =
    RigBox(part, layer, x - inflate, y - inflate, z - inflate, x + width + inflate, y + height + inflate, z + depth + inflate, u, v, width, height, depth, mirrored, turned, textured)

private class SkinRig private constructor(val slim: Boolean, val legacy: Boolean) {
    val pivots: FloatArray; val boxes: Array<RigBox>
    init {
        val arm = if (slim) 3 else 4; val shoulder = if (slim) 21.5f else 22f; val layered = !legacy
        pivots = floatArrayOf(0f, 24f, 0f, 0f, 24f, 0f, -5f, shoulder, 0f, 5f, shoulder, 0f, -2f, 12f, 0f, 2f, 12f, 0f, 0f, 24f, -2f)
        val leftArm = if (legacy) rigBox(SkinPart.LEFT_ARM, RigBox.BASE, -1f, -10f, -2f, arm, 12, 4, 40, 16, mirrored = true) else rigBox(SkinPart.LEFT_ARM, RigBox.BASE, -1f, -10f, -2f, arm, 12, 4, 32, 48)
        val leftLeg = if (legacy) rigBox(SkinPart.LEFT_LEG, RigBox.BASE, -2f, -12f, -2f, 4, 12, 4, 0, 16, mirrored = true) else rigBox(SkinPart.LEFT_LEG, RigBox.BASE, -2f, -12f, -2f, 4, 12, 4, 16, 48)
        boxes = arrayOf(
            rigBox(SkinPart.HEAD, RigBox.BASE, -4f, 0f, -4f, 8, 8, 8, 0, 0),
            rigBox(SkinPart.HEAD, RigBox.OVERLAY, -4f, 0f, -4f, 8, 8, 8, 32, 0, inflate = 0.5f),
            rigBox(SkinPart.BODY, RigBox.BASE, -4f, -12f, -2f, 8, 12, 4, 16, 16),
            rigBox(SkinPart.BODY, RigBox.OVERLAY, -4f, -12f, -2f, 8, 12, 4, 16, 32, inflate = 0.25f, textured = layered),
            rigBox(SkinPart.RIGHT_ARM, RigBox.BASE, 1f - arm, -10f, -2f, arm, 12, 4, 40, 16),
            rigBox(SkinPart.RIGHT_ARM, RigBox.OVERLAY, 1f - arm, -10f, -2f, arm, 12, 4, 40, 32, inflate = 0.25f, textured = layered),
            leftArm,
            rigBox(SkinPart.LEFT_ARM, RigBox.OVERLAY, -1f, -10f, -2f, arm, 12, 4, 48, 48, inflate = 0.25f, textured = layered),
            rigBox(SkinPart.RIGHT_LEG, RigBox.BASE, -2f, -12f, -2f, 4, 12, 4, 0, 16),
            rigBox(SkinPart.RIGHT_LEG, RigBox.OVERLAY, -2f, -12f, -2f, 4, 12, 4, 0, 32, inflate = 0.25f, textured = layered),
            leftLeg,
            rigBox(SkinPart.LEFT_LEG, RigBox.OVERLAY, -2f, -12f, -2f, 4, 12, 4, 0, 48, inflate = 0.25f, textured = layered),
            rigBox(SkinPart.CAPE, RigBox.CLOAK, -5f, -16f, -1f, 10, 16, 1, 0, 0, turned = true),
        )
    }
    companion object {
        private val classic = SkinRig(slim = false, legacy = false); private val slender = SkinRig(slim = true, legacy = false)
        private val classicLegacy = SkinRig(slim = false, legacy = true); private val slenderLegacy = SkinRig(slim = true, legacy = true)
        fun of(slim: Boolean, legacy: Boolean): SkinRig = when { slim && legacy -> slenderLegacy; slim -> slender; legacy -> classicLegacy; else -> classic }
    }
}

private class RigPose {
    val rotation = FloatArray(SkinPart.COUNT * 3); val shift = FloatArray(SkinPart.COUNT * 3); var lift = 0f
    fun reset() { rotation.fill(0f); shift.fill(0f); lift = 0f }
    fun turn(part: Int, x: Float = 0f, y: Float = 0f, z: Float = 0f) { rotation[part * 3] += x; rotation[part * 3 + 1] += y; rotation[part * 3 + 2] += z }
    fun raise(part: Int, amount: Float) { shift[part * 3 + 1] += amount }
}

private fun poseRig(pose: SkinPose, time: Float, hop: Float, capeSwing: Float, capeFlutter: Boolean, out: RigPose) {
    out.reset()
    var capeTilt = CAPE_REST_TILT
    when (pose) {
        SkinPose.STILL -> Unit
        SkinPose.IDLE -> capeTilt += breathe(time, out)
        SkinPose.WALKING -> capeTilt = walk(time, out)
        SkinPose.WAVING -> { capeTilt += breathe(time, out); wave(time, out) }
        SkinPose.DANCE -> capeTilt = dance(time, out)
    }
    if (hop in 0f..1f) {
        val air = sin(PI_F * hop)
        out.lift += HOP_HEIGHT * 4f * hop * (1f - hop)
        out.turn(SkinPart.RIGHT_LEG, x = -0.3f * air); out.turn(SkinPart.LEFT_LEG, x = 0.22f * air)
        if (pose != SkinPose.WAVING) out.turn(SkinPart.RIGHT_ARM, z = -0.4f * air)
        out.turn(SkinPart.LEFT_ARM, z = 0.4f * air); capeTilt += 0.35f * air
    }
    val flutter = if (capeFlutter && pose != SkinPose.STILL) 0.08f * sin(time * 4.2f) + 0.04f * cos(time * 2.7f) else 0f
    out.rotation[SkinPart.CAPE * 3] += capeTilt + capeSwing + flutter
    if (capeFlutter && pose != SkinPose.STILL) {
        out.rotation[SkinPart.CAPE * 3 + 2] += 0.04f * sin(time * 3.1f)
    }
}

private fun breathe(time: Float, out: RigPose): Float {
    val breath = sin(TAU * time / BREATH_PERIOD); val bob = -0.3f * (0.5f + 0.5f * breath)
    for (part in UPPER_BODY) out.raise(part, bob)
    val sway = 0.07f * sin(TAU * time / SWAY_PERIOD); val spread = 0.035f + 0.025f * breath
    out.turn(SkinPart.RIGHT_ARM, x = sway, z = -spread); out.turn(SkinPart.LEFT_ARM, x = -sway, z = spread)
    out.turn(SkinPart.HEAD, x = 0.035f * sin(TAU * time / NOD_PERIOD), y = 0.09f * sin(TAU * time / GLANCE_PERIOD))
    return 0.03f * breath
}

private fun walk(time: Float, out: RigPose): Float {
    val phase = TAU * time / WALK_PERIOD; val stride = sin(phase); val leg = 0.52f * stride
    out.turn(SkinPart.RIGHT_LEG, x = leg); out.turn(SkinPart.LEFT_LEG, x = -leg)
    out.turn(SkinPart.RIGHT_ARM, x = -0.45f * stride, z = -0.03f); out.turn(SkinPart.LEFT_ARM, x = 0.45f * stride, z = 0.03f)
    out.turn(SkinPart.HEAD, x = 0.03f * sin(phase * 2f)); out.lift -= LEG_LENGTH * (1f - cos(leg))
    return 0.28f + 0.07f * sin(phase * 2f)
}

private fun wave(time: Float, out: RigPose) {
    val arm = SkinPart.RIGHT_ARM * 3
    out.rotation[arm] = -2.7f; out.rotation[arm + 1] = 0f; out.rotation[arm + 2] = 0.38f + 0.28f * sin(TAU * time / WAVE_PERIOD)
    out.turn(SkinPart.HEAD, z = 0.05f)
}

private fun dance(time: Float, out: RigPose): Float {
    val beat = TAU * time / 0.56f
    val halfBeat = TAU * time / 1.12f
    val bounce = 0.5f + 0.5f * cos(beat * 2f)
    out.lift += 1.4f * bounce
    val sway = sin(halfBeat)
    for (part in UPPER_BODY) {
        out.raise(part, -0.45f * bounce)
    }
    out.turn(SkinPart.BODY, y = 0.16f * sway, z = 0.08f * sway)
    out.turn(SkinPart.HEAD, x = 0.14f * sin(beat), y = 0.22f * sway, z = 0.09f * cos(halfBeat))
    val pump = sin(beat)
    out.turn(SkinPart.RIGHT_ARM, x = -1.35f + 0.72f * pump, z = -0.35f - 0.18f * abs(sway))
    out.turn(SkinPart.LEFT_ARM, x = -1.35f - 0.72f * pump, z = 0.35f + 0.18f * abs(sway))
    val step = 0.42f * sin(halfBeat)
    out.turn(SkinPart.RIGHT_LEG, x = step, z = -0.05f)
    out.turn(SkinPart.LEFT_LEG, x = -step, z = 0.05f)
    return 0.24f + 0.14f * bounce
}

private class SkinView {
    val basis = FloatArray(9); var focal = 1f; private set; var centerX = 0f; private set; var centerY = 0f; private set; var orbitY = REST_ORBIT_Y; private set
    fun frame(width: Float, height: Float, roomy: Boolean, heroZoom: Float = 1f) {
        val z = heroZoom.coerceIn(0.6f, 1.8f)
        val fh = (if (roomy) ROOMY_FIT_HEIGHT else REST_FIT_HEIGHT) / z
        val fw = (if (roomy) ROOMY_FIT_WIDTH else REST_FIT_WIDTH) / z
        focal = min(height / fh, width / fw) * CAMERA_DISTANCE; centerX = width / 2f; centerY = height / 2f
        orbitY = if (roomy) ROOMY_ORBIT_Y else REST_ORBIT_Y
    }
    fun orient(yaw: Float, pitch: Float) {
        val cy = cos(yaw); val sy = sin(yaw); val cp = cos(pitch); val sp = sin(pitch)
        basis[0] = cy; basis[1] = 0f; basis[2] = sy; basis[3] = sp * sy; basis[4] = cp; basis[5] = -sp * cy; basis[6] = -cp * sy; basis[7] = sp; basis[8] = cp * cy
    }
    fun scaleAt(depth: Float): Float = focal / max(CAMERA_DISTANCE - depth, NEAR_LIMIT)
}

private class RigProjection {
    var screenX = FloatArray(BOX_COUNT * CORNERS_PER_BOX); private set
    var screenY = FloatArray(BOX_COUNT * CORNERS_PER_BOX); private set
    var viewX = FloatArray(BOX_COUNT * CORNERS_PER_BOX); private set
    var viewY = FloatArray(BOX_COUNT * CORNERS_PER_BOX); private set
    var viewZ = FloatArray(BOX_COUNT * CORNERS_PER_BOX); private set
    private val parts = FloatArray(SkinPart.COUNT * PART_MATRIX)

    private fun ensureCapacity(totalBoxes: Int) {
        val needed = totalBoxes * CORNERS_PER_BOX
        if (screenX.size < needed) {
            screenX = FloatArray(needed)
            screenY = FloatArray(needed)
            viewX = FloatArray(needed)
            viewY = FloatArray(needed)
            viewZ = FloatArray(needed)
        }
    }

    fun project(rig: SkinRig, pose: RigPose, view: SkinView, cosmetics: List<CubiqCosmeticBox>, time: Float) {
        ensureCapacity(BOX_COUNT + cosmetics.size)
        val basis = view.basis
        for (part in 0 until SkinPart.COUNT) {
            val angles = part * 3
            val cx = cos(pose.rotation[angles]); val sx = sin(pose.rotation[angles])
            val cy = cos(pose.rotation[angles + 1]); val sy = sin(pose.rotation[angles + 1])
            val cz = cos(pose.rotation[angles + 2]); val sz = sin(pose.rotation[angles + 2])
            val l0 = cz * cy; val l1 = cz * sy * sx - sz * cx; val l2 = cz * sy * cx + sz * sx
            val l3 = sz * cy; val l4 = sz * sy * sx + cz * cx; val l5 = sz * sy * cx - cz * sx
            val l6 = -sy; val l7 = cy * sx; val l8 = cy * cx; val m = part * PART_MATRIX
            for (row in 0 until 3) {
                val b0 = basis[row * 3]; val b1 = basis[row * 3 + 1]; val b2 = basis[row * 3 + 2]
                parts[m + row * 3] = b0 * l0 + b1 * l3 + b2 * l6
                parts[m + row * 3 + 1] = b0 * l1 + b1 * l4 + b2 * l7
                parts[m + row * 3 + 2] = b0 * l2 + b1 * l5 + b2 * l8
            }
            val px = rig.pivots[angles] + pose.shift[angles]
            val py = rig.pivots[angles + 1] + pose.shift[angles + 1] + pose.lift - view.orbitY
            val pz = rig.pivots[angles + 2] + pose.shift[angles + 2]
            parts[m + 9] = basis[0] * px + basis[1] * py + basis[2] * pz
            parts[m + 10] = basis[3] * px + basis[4] * py + basis[5] * pz
            parts[m + 11] = basis[6] * px + basis[7] * py + basis[8] * pz
        }
        for (box in 0 until BOX_COUNT) {
            val shape = rig.boxes[box]; val m = shape.part * PART_MATRIX
            for (corner in 0 until CORNERS_PER_BOX) {
                val lx = if ((corner and 1) != 0) shape.x1 else shape.x0
                val ly = if ((corner and 2) != 0) shape.y1 else shape.y0
                val lz = if ((corner and 4) != 0) shape.z1 else shape.z0
                val x = parts[m] * lx + parts[m + 1] * ly + parts[m + 2] * lz + parts[m + 9]
                val y = parts[m + 3] * lx + parts[m + 4] * ly + parts[m + 5] * lz + parts[m + 10]
                val z = parts[m + 6] * lx + parts[m + 7] * ly + parts[m + 8] * lz + parts[m + 11]
                val index = box * CORNERS_PER_BOX + corner
                viewX[index] = x; viewY[index] = y; viewZ[index] = z
                val scale = view.scaleAt(z); screenX[index] = view.centerX + x * scale; screenY[index] = view.centerY - y * scale
            }
        }
        for (cIdx in cosmetics.indices) {
            val cBox = cosmetics[cIdx]
            val bobY = if (cBox.bobAmplitude != 0f) sin(time * cBox.bobSpeed) * cBox.bobAmplitude else 0f
            if (cBox.bone == CubiqCosmeticBox.Bone.PET_COMPANION) {
                // Independent floating 3D companion beside the player (separate from skin)
                val yawPet = 0.24f * sin(time * 1.4f)
                val cx = cos(yawPet); val sx = sin(yawPet)
                val px = 10.6f; val py = -5.5f + bobY - view.orbitY; val pz = 1.6f
                val m0 = basis[0] * cx - basis[2] * sx; val m1 = basis[1]; val m2 = basis[0] * sx + basis[2] * cx
                val m3 = basis[3] * cx - basis[5] * sx; val m4 = basis[4]; val m5 = basis[3] * sx + basis[5] * cx
                val m6 = basis[6] * cx - basis[8] * sx; val m7 = basis[7]; val m8 = basis[6] * sx + basis[8] * cx
                val tx = basis[0] * px + basis[1] * py + basis[2] * pz
                val ty = basis[3] * px + basis[4] * py + basis[5] * pz
                val tz = basis[6] * px + basis[7] * py + basis[8] * pz
                for (corner in 0 until CORNERS_PER_BOX) {
                    val lx = if ((corner and 1) != 0) cBox.x1 else cBox.x0
                    val ly = if ((corner and 2) != 0) cBox.y1 else cBox.y0
                    val lz = if ((corner and 4) != 0) cBox.z1 else cBox.z0
                    val x = m0 * lx + m1 * ly + m2 * lz + tx
                    val y = m3 * lx + m4 * ly + m5 * lz + ty
                    val z = m6 * lx + m7 * ly + m8 * lz + tz
                    val index = (BOX_COUNT + cIdx) * CORNERS_PER_BOX + corner
                    viewX[index] = x; viewY[index] = y; viewZ[index] = z
                    val scale = view.scaleAt(z); screenX[index] = view.centerX + x * scale; screenY[index] = view.centerY - y * scale
                }
            } else if (cBox.bone == CubiqCosmeticBox.Bone.PET_ORBIT || cBox.bone !in 0 until SkinPart.COUNT) {
                val orbitAngle = time * (if (cBox.spinSpeed != 0f) cBox.spinSpeed else 0.7f)
                val cx = cos(orbitAngle); val sx = sin(orbitAngle)
                val px = 0f; val py = 22f + bobY - view.orbitY; val pz = 0f
                val m0 = basis[0] * cx - basis[2] * sx; val m1 = basis[1]; val m2 = basis[0] * sx + basis[2] * cx
                val m3 = basis[3] * cx - basis[5] * sx; val m4 = basis[4]; val m5 = basis[3] * sx + basis[5] * cx
                val m6 = basis[6] * cx - basis[8] * sx; val m7 = basis[7]; val m8 = basis[6] * sx + basis[8] * cx
                val tx = basis[0] * px + basis[1] * py + basis[2] * pz
                val ty = basis[3] * px + basis[4] * py + basis[5] * pz
                val tz = basis[6] * px + basis[7] * py + basis[8] * pz
                for (corner in 0 until CORNERS_PER_BOX) {
                    val lx = if ((corner and 1) != 0) cBox.x1 else cBox.x0
                    val ly = if ((corner and 2) != 0) cBox.y1 else cBox.y0
                    val lz = if ((corner and 4) != 0) cBox.z1 else cBox.z0
                    val x = m0 * lx + m1 * ly + m2 * lz + tx
                    val y = m3 * lx + m4 * ly + m5 * lz + ty
                    val z = m6 * lx + m7 * ly + m8 * lz + tz
                    val index = (BOX_COUNT + cIdx) * CORNERS_PER_BOX + corner
                    viewX[index] = x; viewY[index] = y; viewZ[index] = z
                    val scale = view.scaleAt(z); screenX[index] = view.centerX + x * scale; screenY[index] = view.centerY - y * scale
                }
            } else if (cBox.flapAmplitude != 0f) {
                // Hinged wing flap rotation around Y-axis at back shoulder root
                val m = cBox.bone * PART_MATRIX
                val flap = (sin(time * cBox.flapSpeed) * cBox.flapAmplitude + 0.16f) * cBox.flapSign
                val cf = cos(flap); val sf = sin(flap)
                val rootX = if (cBox.flapSign < 0f) -1.2f else 1.2f
                val rootZ = -3.4f
                for (corner in 0 until CORNERS_PER_BOX) {
                    val rawX = (if ((corner and 1) != 0) cBox.x1 else cBox.x0) - rootX
                    val ly = (if ((corner and 2) != 0) cBox.y1 else cBox.y0) + bobY
                    val rawZ = (if ((corner and 4) != 0) cBox.z1 else cBox.z0) - rootZ
                    val lx = rootX + rawX * cf - rawZ * sf
                    val lz = rootZ + rawX * sf + rawZ * cf
                    val x = parts[m] * lx + parts[m + 1] * ly + parts[m + 2] * lz + parts[m + 9]
                    val y = parts[m + 3] * lx + parts[m + 4] * ly + parts[m + 5] * lz + parts[m + 10]
                    val z = parts[m + 6] * lx + parts[m + 7] * ly + parts[m + 8] * lz + parts[m + 11]
                    val index = (BOX_COUNT + cIdx) * CORNERS_PER_BOX + corner
                    viewX[index] = x; viewY[index] = y; viewZ[index] = z
                    val scale = view.scaleAt(z); screenX[index] = view.centerX + x * scale; screenY[index] = view.centerY - y * scale
                }
            } else {
                val m = cBox.bone * PART_MATRIX
                for (corner in 0 until CORNERS_PER_BOX) {
                    val lx = if ((corner and 1) != 0) cBox.x1 else cBox.x0
                    val ly = (if ((corner and 2) != 0) cBox.y1 else cBox.y0) + bobY
                    val lz = if ((corner and 4) != 0) cBox.z1 else cBox.z0
                    val x = parts[m] * lx + parts[m + 1] * ly + parts[m + 2] * lz + parts[m + 9]
                    val y = parts[m + 3] * lx + parts[m + 4] * ly + parts[m + 5] * lz + parts[m + 10]
                    val z = parts[m + 6] * lx + parts[m + 7] * ly + parts[m + 8] * lz + parts[m + 11]
                    val index = (BOX_COUNT + cIdx) * CORNERS_PER_BOX + corner
                    viewX[index] = x; viewY[index] = y; viewZ[index] = z
                    val scale = view.scaleAt(z); screenX[index] = view.centerX + x * scale; screenY[index] = view.centerY - y * scale
                }
            }
        }
    }
}

private val UPPER_BODY = intArrayOf(SkinPart.HEAD, SkinPart.BODY, SkinPart.RIGHT_ARM, SkinPart.LEFT_ARM, SkinPart.CAPE)
private const val PI_F = 3.1415927f; private const val TAU = 6.2831855f
private const val FACES_PER_BOX = 6; private const val CORNERS_PER_BOX = 8; private const val BOX_COUNT = 13; private const val CAPE_BOX = 12
private const val FACE_SLOTS = BOX_COUNT * FACES_PER_BOX; private const val PART_MATRIX = 12
private const val SHEET_UNITS = 64; private const val MAX_SKIN_UNIT = 16; private const val MAX_CAPE_UNIT = 32
private const val CAPE_SHEET_COLUMNS = 22; private const val CAPE_SHEET_ROWS = 17
private const val OPAQUE = 255 shl 24; private const val SOLID_ALPHA = 128
private const val CAMERA_DISTANCE = 96f; private const val NEAR_LIMIT = 1f
private const val REST_ORBIT_Y = 16f; private const val ROOMY_ORBIT_Y = 17.5f
private const val REST_FIT_HEIGHT = 35.5f; private const val ROOMY_FIT_HEIGHT = 40f
private const val REST_FIT_WIDTH = 19f; private const val ROOMY_FIT_WIDTH = 24f
private const val FLOOR_HALF_WIDTH = 5.5f; private const val FLOOR_HALF_DEPTH = 3.25f; private const val FLOOR_ALPHA = 0.22f; private const val FLOOR_FADE_LIFT = 10f
private const val MIN_FACE_AREA = 0.5f; private const val MIN_NORMAL = 0.000001f; private const val SHADE_LEVELS = 9; private const val AMBIENT = 0.6f; private const val DIFFUSE = 0.4f
private const val LIGHT_X = 0.617f; private const val LIGHT_Y = 0.617f; private const val LIGHT_Z = 0.488f
private const val BREATH_PERIOD = 3.2f; private const val SWAY_PERIOD = 2.8f; private const val GLANCE_PERIOD = 7.3f; private const val NOD_PERIOD = 5.1f
private const val WALK_PERIOD = 0.9f; private const val WAVE_PERIOD = 0.75f; private const val HOP_HEIGHT = 3.5f; private const val LEG_LENGTH = 12f; private const val CAPE_REST_TILT = 0.105f
private const val HOME_YAW = 0.45f; private const val HOME_PITCH = 0.18f; private const val PITCH_MIN = -0.05f; private const val PITCH_MAX = 0.55f
private const val TURN_PER_DP = 0.012f; private const val TILT_PER_DP = 0.004f; private const val SPIN_FRICTION = 3.2f; private const val SPIN_REST = 0.06f; private const val SPIN_LIMIT = 14f
private const val RETURN_DELAY = 1.4f; private const val RETURN_RATE = 3.5f; private const val HOP_SECONDS = 0.46f; private const val HOP_RETRIGGER = 0.7f; private const val NO_HOP = -1f
private const val CAPE_SPIN_GAIN = 0.05f; private const val CAPE_SPIN_LIMIT = 0.5f; private const val CAPE_EASE = 6f; private const val SETTLE_EPSILON = 0.002f
private const val MAX_STEP = 0.05f; private const val CLOCK_WRAP = 3600f; private const val NANOS_PER_SECOND = 1_000_000_000f
