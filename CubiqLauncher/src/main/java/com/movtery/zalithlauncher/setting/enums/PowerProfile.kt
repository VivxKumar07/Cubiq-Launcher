/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.setting.enums

import com.movtery.zalithlauncher.game.launch.MCOptions
import com.movtery.zalithlauncher.setting.AllSettings

enum class PowerProfile(
    val displayName: String,
    val resolutionRatio: Int,
    val maxFps: Int,
    val sustainedPerformance: Boolean
) {
    BATTERY_SAVER(
        displayName = "Battery Saver",
        resolutionRatio = 70,
        maxFps = 30,
        sustainedPerformance = true
    ),
    BALANCED(
        displayName = "Balanced",
        resolutionRatio = 85,
        maxFps = 60,
        sustainedPerformance = true
    ),
    PERFORMANCE(
        displayName = "Max Performance",
        resolutionRatio = 100,
        maxFps = 120,
        sustainedPerformance = false
    )
}

object PowerProfileManager {
    fun apply(profile: PowerProfile, updateMcOptions: Boolean = false) {
        AllSettings.powerProfile.save(profile)
        AllSettings.resolutionRatio.save(profile.resolutionRatio)
        AllSettings.sustainedPerformance.save(profile.sustainedPerformance)
        if (updateMcOptions) {
            runCatching {
                MCOptions.set("maxFps", profile.maxFps.toString())
                MCOptions.save()
            }
        }
    }
}
