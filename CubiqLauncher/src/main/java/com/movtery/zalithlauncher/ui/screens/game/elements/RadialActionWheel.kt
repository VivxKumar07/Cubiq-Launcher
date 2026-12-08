/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.ui.screens.game.elements

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.movtery.inputmap.keycodes.ControlEventKeycode
import com.movtery.zalithlauncher.setting.AllSettings
import org.json.JSONArray
import org.json.JSONObject
import org.lwjgl.glfw.CallbackBridge
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class RadialWheelAction(
    val label: String,
    val keyLabel: String,
    val eventKey: String
)

object RadialWheelStorage {
    val defaultActions = listOf(
        RadialWheelAction("Debug", "F3", "GLFW_KEY_F3"),
        RadialWheelAction("Camera", "F5", "GLFW_KEY_F5"),
        RadialWheelAction("Chat", "T", "GLFW_KEY_T"),
        RadialWheelAction("Drop", "Q", "GLFW_KEY_Q"),
        RadialWheelAction("Offhand", "F", "GLFW_KEY_F"),
        RadialWheelAction("Hide HUD", "F1", "GLFW_KEY_F1"),
        RadialWheelAction("Map", "M", "GLFW_KEY_M"),
        RadialWheelAction("Mod Key", "K", "GLFW_KEY_K")
    )

    fun load(): List<RadialWheelAction> {
        val raw = AllSettings.radialWheelActions.getValue()
        if (raw.isBlank()) return defaultActions
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) return defaultActions
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                RadialWheelAction(
                    label = obj.optString("label", "Action"),
                    keyLabel = obj.optString("keyLabel", "?"),
                    eventKey = obj.optString("eventKey", "GLFW_KEY_K")
                )
            }
        }.getOrDefault(defaultActions)
    }

    fun save(actions: List<RadialWheelAction>) {
        val arr = JSONArray()
        actions.forEach { action ->
            arr.put(
                JSONObject().apply {
                    put("label", action.label)
                    put("keyLabel", action.keyLabel)
                    put("eventKey", action.eventKey)
                }
            )
        }
        AllSettings.radialWheelActions.save(arr.toString())
    }
}

@Composable
fun RadialActionWheelOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onShowToast: (String) -> Unit = {}
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.88f),
        exit = fadeOut() + scaleOut(targetScale = 0.88f)
    ) {
        val view = LocalView.current
        val density = LocalDensity.current
        var actions by remember(visible) { mutableStateOf(RadialWheelStorage.load()) }
        var selectedIndex by remember { mutableIntStateOf(-1) }
        var editingIndex by remember { mutableIntStateOf(-1) }

        val primaryColor = MaterialTheme.colorScheme.primary
        val wheelSizeDp = 280.dp
        val wheelSizePx = with(density) { wheelSizeDp.toPx() }
        val innerRadiusPx = wheelSizePx * 0.22f
        val outerRadiusPx = wheelSizePx * 0.49f
        val labelRadiusPx = wheelSizePx * 0.35f

        if (editingIndex in actions.indices) {
            val target = actions[editingIndex]
            var labelInput by remember(editingIndex) { mutableStateOf(target.label) }
            var keyInput by remember(editingIndex) { mutableStateOf(target.keyLabel) }

            AlertDialog(
                onDismissRequest = { editingIndex = -1 },
                title = { Text("Edit Wheel Slice") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = labelInput,
                            onValueChange = { labelInput = it.take(12) },
                            label = { Text("Label (e.g. Map, Vein)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it.uppercase().take(6) },
                            label = { Text("Key (e.g. M, K, F3, F5, B, TAB)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val normalizedKey = keyInput.trim().uppercase()
                            val candidateEventKey = if (normalizedKey.startsWith("GLFW_KEY_")) {
                                normalizedKey
                            } else {
                                "GLFW_KEY_$normalizedKey"
                            }
                            if (ControlEventKeycode.getKeycodeFromEvent(candidateEventKey) == null) {
                                onShowToast("Unknown key: $normalizedKey")
                            } else {
                                val updated = actions.toMutableList()
                                updated[editingIndex] = RadialWheelAction(
                                    label = labelInput.ifBlank { normalizedKey },
                                    keyLabel = normalizedKey,
                                    eventKey = candidateEventKey
                                )
                                actions = updated
                                RadialWheelStorage.save(updated)
                                editingIndex = -1
                            }
                        }
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editingIndex = -1 }) {
                        Text("Cancel")
                    }
                }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Quick Action Wheel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Box(
                    modifier = Modifier
                        .size(wheelSizeDp)
                        .pointerInput(actions) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: continue
                                    val dx = change.position.x - wheelSizePx / 2f
                                    val dy = change.position.y - wheelSizePx / 2f
                                    val dist = hypot(dx, dy)
                                    val newIndex = if (dist in innerRadiusPx..outerRadiusPx && actions.isNotEmpty()) {
                                        var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                        angleDeg = (angleDeg + 360f + 90f) % 360f
                                        val sweep = 360f / actions.size
                                        ((angleDeg + sweep / 2f) % 360f / sweep).toInt().coerceIn(0, actions.lastIndex)
                                    } else {
                                        -1
                                    }
                                    if (newIndex != selectedIndex) {
                                        selectedIndex = newIndex
                                        if (newIndex != -1 && AllSettings.touchControlsHaptics.getValue()) {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        }
                                    }
                                    if (!change.pressed && newIndex in actions.indices) {
                                        val chosen = actions[newIndex]
                                        ControlEventKeycode.getKeycodeFromEvent(chosen.eventKey)?.toInt()?.let { code ->
                                            CallbackBridge.sendKeyPress(code)
                                            onShowToast("${chosen.label} (${chosen.keyLabel})")
                                        }
                                        onDismiss()
                                    }
                                    change.consume()
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val count = actions.size.coerceAtLeast(1)
                        val sweep = 360f / count
                        val ringRadius = (innerRadiusPx + outerRadiusPx) / 2f
                        val strokeWidth = outerRadiusPx - innerRadiusPx

                        for (i in 0 until count) {
                            val startAngle = -90f - sweep / 2f + i * sweep
                            val isSelected = i == selectedIndex
                            drawArc(
                                color = if (isSelected) {
                                    primaryColor.copy(alpha = 0.88f)
                                } else {
                                    Color(0xFF1D1F24).copy(alpha = 0.90f)
                                },
                                startAngle = startAngle + 1.5f,
                                sweepAngle = sweep - 3f,
                                useCenter = false,
                                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                                size = Size(ringRadius * 2f, ringRadius * 2f),
                                style = Stroke(width = strokeWidth)
                            )
                        }
                    }

                    actions.forEachIndexed { index, action ->
                        val angleRad = (-90.0 + index * (360.0 / actions.size)) * PI / 180.0
                        val offsetX = (cos(angleRad) * labelRadiusPx).roundToInt()
                        val offsetY = (sin(angleRad) * labelRadiusPx).roundToInt()
                        Column(
                            modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = action.keyLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .clickable { onDismiss() },
                        shape = CircleShape,
                        color = Color(0xFF14161A).copy(alpha = 0.94f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (selectedIndex in actions.indices) {
                                    actions[selectedIndex].label
                                } else {
                                    "Close"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF1D1F24).copy(alpha = 0.9f),
                        modifier = Modifier.clickable {
                            editingIndex = if (selectedIndex in actions.indices) selectedIndex else 0
                        }
                    ) {
                        Text(
                            text = "Customize Slice",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF1D1F24).copy(alpha = 0.9f),
                        modifier = Modifier.clickable {
                            actions = RadialWheelStorage.defaultActions
                            RadialWheelStorage.save(actions)
                            onShowToast("Radial wheel reset to defaults")
                        }
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
