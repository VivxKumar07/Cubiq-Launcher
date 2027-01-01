/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.game.version.installed

import android.content.Context
import com.movtery.zalithlauncher.context.copyAssetFile
import com.movtery.zalithlauncher.utils.device.DeviceAutoProfiler
import com.movtery.zalithlauncher.utils.device.DevicePerformanceTier
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.game.version.installed.utils.isLowerVer
import org.json.JSONObject
import java.io.File

private const val TAG = "MobileOptimizationPreset"

data class MobileOptimizationResult(
    val renderDistance: Int,
    val simulationDistance: Int,
    val tierLabel: String,
    val sodiumUpdated: Boolean = false
)

/**
 * Applies mobile-friendly Minecraft options to new game directories
 * tailored to the current device's hardware tier, reducing stutter, heat, and OOM risk.
 */
object MobileOptimizationPreset {

    fun applyToVersion(context: Context, version: Version): MobileOptimizationResult {
        return applyOptions(context, version.getGameDir(), minecraftVersion(version), overwrite = true)
    }

    fun seedForVersion(context: Context, version: Version) {
        seedForGameDir(context, version.getGameDir(), minecraftVersion(version))
    }

    fun seedForGameDir(context: Context, gameDir: File, minecraftVersion: String) {
        if (File(gameDir, "options.txt").exists()) return
        applyOptions(context, gameDir, minecraftVersion, overwrite = false)
    }

    private fun minecraftVersion(version: Version): String =
        version.getVersionInfo()?.minecraftVersion ?: version.getVersionName()

    private fun applyOptions(
        context: Context,
        gameDir: File,
        minecraftVersion: String,
        overwrite: Boolean
    ): MobileOptimizationResult {
        val profile = DeviceAutoProfiler.analyze(context)
        if (!gameDir.exists()) {
            gameDir.mkdirs()
        }

        val optionsFile = File(gameDir, "options.txt")
        val legacy = minecraftVersion.isLowerVer("1.17")
        val distance = profile.recommendedRenderDistance + if (legacy) 2 else 0
        val result = MobileOptimizationResult(distance, profile.recommendedSimulationDistance, profile.tier.label)
        if (optionsFile.exists() && !overwrite) return result

        if (!optionsFile.exists()) {
            runCatching {
                context.copyAssetFile("game/options.txt", gameDir.absolutePath, false)
            }.onFailure {
                Logger.warning(TAG, "Failed to unpack default options.txt", it)
            }
        }

        if (!overwrite && !AllSettings.automaticGameTuning.getValue()) return result

        val existing = linkedMapOf<String, String>()
        if (optionsFile.exists()) {
            runCatching {
                optionsFile.readLines().forEach { line ->
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        existing[line.take(idx)] = line.substring(idx + 1)
                    }
                }
            }.onFailure {
                Logger.warning(TAG, "Failed to read existing options.txt", it)
                return result
            }
        }

        val entityDist = when (profile.tier) {
            DevicePerformanceTier.LOW_END -> "0.75"
            DevicePerformanceTier.MID_RANGE -> "0.85"
            DevicePerformanceTier.HIGH_END -> "1.0"
        }
        val graphicsMode = if (profile.tier == DevicePerformanceTier.LOW_END) "0" else "1"
        val clouds = if (profile.tier == DevicePerformanceTier.LOW_END) "false" else "fast"

        existing["renderDistance"] = distance.toString()
        if (!legacy) existing["entityDistanceScaling"] = entityDist
        if (!minecraftVersion.isLowerVer("1.18")) {
            existing["simulationDistance"] = profile.recommendedSimulationDistance.toString()
        }
        existing["mipmapLevels"] = "2"
        existing["particles"] = "1"
        existing["enableVsync"] = "false"
        existing["maxFps"] = if (profile.tier == DevicePerformanceTier.HIGH_END) "120" else "60"
        existing["biomeBlendRadius"] = "1"
        if (legacy) {
            existing["fancyGraphics"] = (graphicsMode != "0").toString()
        } else {
            existing["graphicsMode"] = graphicsMode
        }
        existing["renderClouds"] = clouds

        runCatching {
            val tempFile = File(gameDir, "options.txt.tmp")
            tempFile.writeText(existing.entries.joinToString("\n") { "${it.key}:${it.value}" })
            if (!tempFile.renameTo(optionsFile)) {
                optionsFile.writeText(tempFile.readText())
                tempFile.delete()
            }
        }.onFailure {
            Logger.error(TAG, "Failed to write optimized options.txt", it)
        }

        return result.copy(sodiumUpdated = overwrite && updateSodiumConfigIfPresent(gameDir, distance))
    }

    private fun updateSodiumConfigIfPresent(gameDir: File, renderDistance: Int): Boolean {
        val sodiumFile = File(gameDir, "config/sodium-options.json")
        if (!sodiumFile.exists()) return false
        return runCatching {
            val json = JSONObject(sodiumFile.readText())
            val quality = json.optJSONObject("quality") ?: JSONObject().also { json.put("quality", it) }
            quality.put("view_distance", renderDistance)

            val performance = json.optJSONObject("performance") ?: JSONObject().also { json.put("performance", it) }
            performance.put("use_block_face_culling", true)
            performance.put("use_fog_occlusion", true)
            performance.put("animate_only_visible_textures", true)

            sodiumFile.writeText(json.toString(2))
            true
        }.getOrElse {
            Logger.warning(TAG, "Failed to update sodium-options.json", it)
            false
        }
    }
}
