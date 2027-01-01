/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.ui.screens.content.versions.elements

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.movtery.zalithlauncher.game.version.mod.ModBisect

/**
 * Interactive binary-search crash finder dialog inspired by Millida Mobile's ModBisect.
 */
@Composable
fun ModBisectDialog(
    session: ModBisect.Session?,
    enabledModCount: Int,
    onStart: () -> Unit,
    onReportCrash: () -> Unit,
    onReportWorks: () -> Unit,
    onKeepCulpritDisabled: () -> Unit,
    onRestoreAll: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF1E1E22),
            contentColor = Color.White,
            border = BorderStroke(1.dp, Color(0xFF3A3A42)),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Mod Bisect (Crash Finder)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                when {
                    session == null -> {
                        Text(
                            text = if (enabledModCount >= 2) {
                                "Automatically find which mod is causing crashes using binary search. " +
                                    "Cubiq will enable half of your $enabledModCount active mods at a time " +
                                    "(about ${ModBisect.estimateSteps(enabledModCount)} test launches) " +
                                    "without touching mods you already disabled."
                            } else {
                                "Enable at least 2 mods to start a Mod Bisect session."
                            },
                            fontSize = 13.sp,
                            color = Color(0xFFD0D0D8)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(onClick = onDismiss) {
                                Text("Close")
                            }
                            if (enabledModCount >= 2) {
                                Button(
                                    onClick = onStart,
                                    modifier = Modifier.padding(start = 8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B8526))
                                ) {
                                    Text("Start Bisect", color = Color.White)
                                }
                            }
                        }
                    }

                    session.isComplete -> {
                        Text(
                            text = "Culprit Found!",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFFFFB74D)
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF2B2222),
                            border = BorderStroke(1.dp, Color(0xFF8E4343))
                        ) {
                            Text(
                                text = session.culprit.orEmpty(),
                                modifier = Modifier.padding(12.dp),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFFCDD2)
                            )
                        }
                        Text(
                            text = "Finished in ${session.step} step(s). All other originally enabled mods " +
                                "have been re-enabled, and the culprit is currently disabled.",
                            fontSize = 12.sp,
                            color = Color(0xFFD0D0D8)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(onClick = onRestoreAll) {
                                Text("Re-enable All")
                            }
                            Button(
                                onClick = onKeepCulpritDisabled,
                                modifier = Modifier.padding(start = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B8526))
                            ) {
                                Text("Done", color = Color.White)
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "Step ${session.step + 1} · ~${session.estimatedRemainingSteps} test(s) left",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF80CBC4)
                        )
                        Text(
                            text = "${session.activeTestBatch.size} of ${session.suspects.size} suspect mods are " +
                                "currently enabled. Launch the game, test if it crashes, then come back here and report the result.",
                            fontSize = 13.sp,
                            color = Color(0xFFD0D0D8)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onReportCrash,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                            ) {
                                Text("Still Crashes", color = Color.White, maxLines = 1)
                            }
                            Button(
                                onClick = onReportWorks,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                            ) {
                                Text("Works Fine", color = Color.White, maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            OutlinedButton(onClick = onRestoreAll) {
                                Text("Cancel & Restore")
                            }
                            OutlinedButton(onClick = onDismiss) {
                                Text("Hide")
                            }
                        }
                    }
                }
            }
        }
    }
}
