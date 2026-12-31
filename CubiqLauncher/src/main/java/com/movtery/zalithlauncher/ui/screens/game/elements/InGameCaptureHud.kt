package com.movtery.zalithlauncher.ui.screens.game.elements

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper
import com.movtery.zalithlauncher.utils.capture.CubiqScreenRecorder
import kotlinx.coroutines.delay
import org.lwjgl.glfw.CallbackBridge
import kotlin.math.roundToInt

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext?.findHostActivity()
    else -> null
}

/**
 * Modern floating HUD for instantaneous Screenshot & Screen Recording.
 * Directly accessible without nested expandable popups, with live recording timer and stop control.
 */
@Composable
fun InGameCaptureHud(
    modifier: Modifier = Modifier,
    alpha: Float = 0.85f
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findHostActivity() }
    val currentCtrl = AllSettings.controlLayout.getValue()
    val isPocket = currentCtrl.contains("pocket", ignoreCase = true)
    val isZl1 = currentCtrl.contains("zalith_1", ignoreCase = true) ||
            currentCtrl.contains("zl1", ignoreCase = true) ||
            currentCtrl.contains("zalith 1", ignoreCase = true) ||
            currentCtrl.contains("zalith1", ignoreCase = true)

    val posSetting = when {
        isPocket -> AllSettings.hudCapturePosPocket
        isZl1 -> AllSettings.hudCapturePosZl1
        else -> AllSettings.hudCapturePosZl2
    }

    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val screenWidthPx = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * density
    // Place default position immediately to the right of the top-center menu button
    val defaultOffset = remember(screenWidthPx, density, isPocket, isZl1) {
        val rightOfMenuX = ((screenWidthPx / 2f) + 64f * density).coerceIn(16f, (screenWidthPx - 140f * density).coerceAtLeast(16f))
        Offset(rightOfMenuX, 16f)
    }

    val initialPos = remember(posSetting.state, defaultOffset) {
        if (posSetting.state != Offset.Zero) posSetting.state else defaultOffset
    }

    var offsetX by remember(posSetting) { mutableFloatStateOf(initialPos.x) }
    var offsetY by remember(posSetting) { mutableFloatStateOf(initialPos.y) }
    val isRecording by CubiqScreenRecorder.recordingState
    var recordSeconds by remember { mutableIntStateOf(0) }
    val isMicEnabled by com.movtery.zalithlauncher.utils.microphone.CubiqMicManager.micEnabledState

    val registryOwner = LocalActivityResultRegistryOwner.current
    val micPermissionLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                com.movtery.zalithlauncher.utils.microphone.CubiqMicManager.setMicEnabled(context, true)
                Toast.makeText(context, "Microphone ON (ready for voice chat)", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Microphone permission denied", Toast.LENGTH_SHORT).show()
            }
        }
    } else null

    val projectionLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                val fpsVal = AllSettings.recordFps.state
                val bitVal = AllSettings.recordBitrate.state
                val started = CubiqScreenRecorder.startRecording(
                    context = context,
                    resultCode = result.resultCode,
                    data = result.data!!,
                    fps = fpsVal,
                    bitrate = bitVal
                )
                if (!started) {
                    Toast.makeText(context, "Failed to start screen recorder", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, "Screen recording permission cancelled", Toast.LENGTH_SHORT).show()
            }
        }
    } else null

    val requestScreenRecordingPermission: () -> Unit = {
        val projectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (projectionLauncher != null && projectionManager != null) {
            projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
        } else {
            Toast.makeText(context, "Screen recording not supported", Toast.LENGTH_SHORT).show()
        }
    }

    val startRecordingWithPerms: () -> Unit = {
        CubiqScreenRecorder.onFinishedCallback = { savedFile ->
            if (savedFile != null) {
                Toast.makeText(
                    context,
                    "Recording saved to Movies/Cubiq!",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                val err = CubiqScreenRecorder.lastError
                if (!err.isNullOrBlank()) {
                    Toast.makeText(
                        context,
                        "Recording failed: $err",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        val fpsVal = AllSettings.recordFps.state
        val bitVal = AllSettings.recordBitrate.state
        runCatching {
            if (AllSettings.hudRecordGameOnly.state && activity != null) {
                val started = CubiqScreenRecorder.startGameOnlyRecording(
                    activity = activity,
                    fps = fpsVal,
                    bitrate = bitVal
                )
                if (!started) {
                    val reason = CubiqScreenRecorder.lastError
                    Toast.makeText(
                        context,
                        if (!reason.isNullOrBlank()) "1-click capture unavailable ($reason); requesting screen capture" else "Game-only capture unavailable; switching to screen capture",
                        Toast.LENGTH_SHORT
                    ).show()
                    if (CubiqScreenRecorder.hasCachedPermission()) {
                        val screenStarted = CubiqScreenRecorder.startRecordingWithCache(
                            context = context,
                            fps = fpsVal,
                            bitrate = bitVal
                        )
                        if (!screenStarted) {
                            CubiqScreenRecorder.clearCachedPermission()
                            requestScreenRecordingPermission()
                        }
                    } else {
                        requestScreenRecordingPermission()
                    }
                }
            } else if (CubiqScreenRecorder.hasCachedPermission()) {
                val started = CubiqScreenRecorder.startRecordingWithCache(
                    context = context,
                    fps = fpsVal,
                    bitrate = bitVal
                )
                if (!started) {
                    CubiqScreenRecorder.clearCachedPermission()
                    requestScreenRecordingPermission()
                }
            } else {
                requestScreenRecordingPermission()
            }
        }.onFailure { err ->
            Toast.makeText(context, "Recorder error: ${err.message ?: "unavailable"}", Toast.LENGTH_SHORT).show()
        }
    }

    val audioPermissionLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) {
            startRecordingWithPerms()
        }
    } else null

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording) {
                delay(1000L)
                recordSeconds++
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "RecPulse")
    val recAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "RecAlpha"
    )

    BoxWithConstraints(modifier = modifier) {
        var hudSize by remember { mutableStateOf(IntSize.Zero) }
        val maxOffsetX = (constraints.maxWidth - hudSize.width).coerceAtLeast(0).toFloat()
        val maxOffsetY = (constraints.maxHeight - hudSize.height).coerceAtLeast(0).toFloat()

        LaunchedEffect(maxOffsetX, maxOffsetY) {
            offsetX = offsetX.coerceIn(0f, maxOffsetX)
            offsetY = offsetY.coerceIn(0f, maxOffsetY)
        }

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        offsetX.coerceIn(0f, maxOffsetX).roundToInt(),
                        offsetY.coerceIn(0f, maxOffsetY).roundToInt()
                    )
                }
                .onSizeChanged { hudSize = it }
                .pointerInput(posSetting, maxOffsetX, maxOffsetY) {
                    detectDragGestures(
                        onDragEnd = {
                            offsetX = offsetX.coerceIn(0f, maxOffsetX)
                            offsetY = offsetY.coerceIn(0f, maxOffsetY)
                            posSetting.updateState(Offset(offsetX, offsetY))
                            posSetting.save()
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(0f, maxOffsetX)
                        offsetY = (offsetY + dragAmount.y).coerceIn(0f, maxOffsetY)
                    }
                }
        ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 32.dp)
                .shadow(4.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xCC10121A))
                .border(0.75.dp, Color(0x38FFFFFF), RoundedCornerShape(16.dp))
                .alpha(alpha)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 1. Direct Screenshot Button (Camera Shutter Icon)
            Row(
                modifier = Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x28FFFFFF))
                    .border(0.5.dp, Color(0x30FFFFFF), RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (AllSettings.hudCaptureSound.state) {
                            MinecraftSoundHelper.playClickSound()
                        }
                        if (activity != null) {
                            CubiqScreenRecorder.takeScreenshot(activity) { file ->
                                if (file != null) {
                                    Toast.makeText(
                                        context,
                                        "Screenshot saved to Pictures/Cubiq!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Screenshot captured!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        } else {
                            Toast.makeText(
                                context,
                                "Screenshot captured!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 3.5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_camera_capture),
                    contentDescription = "Take Screenshot",
                    tint = Color(0xFFF0F4F8),
                    modifier = Modifier.size(12.dp)
                )
            }

            // Sleek vertical divider
            Box(
                modifier = Modifier
                    .width(0.8.dp)
                    .height(10.dp)
                    .background(Color(0x28FFFFFF))
            )

            // 2. Built-in In-Game Mic Toggle
            Row(
                modifier = Modifier
                    .height(22.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isMicEnabled) Color(0x3022C55E) else Color(0x28FFFFFF))
                    .border(
                        0.5.dp,
                        if (isMicEnabled) Color(0x994ADE80) else Color(0x30FFFFFF),
                        RoundedCornerShape(10.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (AllSettings.hudCaptureSound.state) {
                            MinecraftSoundHelper.playClickSound()
                        }
                        if (!isMicEnabled && !com.movtery.zalithlauncher.utils.microphone.CubiqMicManager.hasMicPermission(context)) {
                            if (micPermissionLauncher != null) {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                Toast.makeText(context, "Grant microphone permission in Settings", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            val active = com.movtery.zalithlauncher.utils.microphone.CubiqMicManager.toggleMic(context)
                            Toast.makeText(
                                context,
                                if (active) "Microphone ON (ready for voice chat)" else "Microphone Muted",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 3.5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isMicEnabled) Color(0xFF4ADE80) else Color(0xFF9CA3AF))
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (isMicEnabled) "MIC ON" else "MIC",
                    color = if (isMicEnabled) Color(0xFF86EFAC) else Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    style = androidx.compose.ui.text.TextStyle(lineHeight = 10.sp),
                    modifier = Modifier.offset(y = (-1).dp)
                )
            }

            // Sleek vertical divider
            Box(
                modifier = Modifier
                    .width(0.8.dp)
                    .height(10.dp)
                    .background(Color(0x28FFFFFF))
            )

            // 3. Direct Screen Recorder Control
            if (!isRecording) {
                Row(
                    modifier = Modifier
                        .height(22.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x2EFF3B30))
                        .border(0.5.dp, Color(0x88FF3B30), RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (AllSettings.hudCaptureSound.state) {
                                MinecraftSoundHelper.playClickSound()
                            }
                            val recSrc = AllSettings.recordAudioSource.state
                            val needsMicPerm = recSrc == "both" || recSrc == "mic"
                            if (needsMicPerm &&
                                audioPermissionLauncher != null &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                            ) {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                startRecordingWithPerms()
                            }
                        }
                        .padding(horizontal = 7.dp, vertical = 3.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_video_record),
                        contentDescription = "Start Recording",
                        tint = Color(0xFFFF453A),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "REC",
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        style = androidx.compose.ui.text.TextStyle(lineHeight = 10.5.sp),
                        modifier = Modifier.offset(y = (-1).dp)
                    )
                }
            } else {
                // Recording Active State: Pulsing Red Dot + Live Monospace Timer + Explicit STOP Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(22.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x38FF2222))
                            .border(0.5.dp, Color(0x88FF3333), RoundedCornerShape(10.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .alpha(recAlpha)
                                .clip(CircleShape)
                                .background(Color(0xFFFF3B30))
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        val m = recordSeconds / 60
                        val s = recordSeconds % 60
                        Text(
                            text = String.format("%02d:%02d", m, s),
                            color = Color(0xFFFF5252),
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            style = androidx.compose.ui.text.TextStyle(
                                lineHeight = 12.sp,
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
                            ),
                            modifier = Modifier.height(12.dp)
                        )
                    }

                    // Explicit STOP Button with Red Square Icon
                    Row(
                        modifier = Modifier
                            .height(22.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xD9FF3B30))
                            .border(0.5.dp, Color(0xFFFF8888), RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (AllSettings.hudCaptureSound.state) {
                                    MinecraftSoundHelper.playClickSound()
                                }
                                CubiqScreenRecorder.stopRecording(context)
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_stop_record),
                            contentDescription = "Stop Recording",
                            tint = Color.White,
                            modifier = Modifier.size(8.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "STOP",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            style = androidx.compose.ui.text.TextStyle(
                                lineHeight = 12.sp,
                                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)
                            ),
                            modifier = Modifier.height(12.dp)
                        )
                    }
                }
            }
        }
        }
    }
}
