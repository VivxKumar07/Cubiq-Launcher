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
import org.json.JSONObject
import java.io.File

private const val TAG = "MobileOptimizationPreset"

data class MobileOptimizationResult(
    val renderDistance: Int,
    val simulationDistance: Int,
    val tierLabel: String,
    val sodiumUpdated: Boolean
)

/**
 * Applies mobile-friendly Minecraft options (options.txt and optional sodium-options.json)
 * tailored to the current device's hardware tier, reducing stutter, heat, and OOM risk.
 */
object MobileOptimizationPreset {

    fun applyToVersion(context: Context, version: Version): MobileOptimizationResult {
        return applyToGameDir(context, version.getGameDir())
    }

    fun applyToGameDir(context: Context, gameDir: File): MobileOptimizationResult {
        val profile = DeviceAutoProfiler.analyze(context)
        if (!gameDir.exists()) {
            gameDir.mkdirs()
        }

        val optionsFile = File(gameDir, "options.txt")
        if (!optionsFile.exists()) {
            runCatching {
                context.copyAssetFile("game/options.txt", gameDir.absolutePath, false)
            }.onFailure {
                Logger.warning(TAG, "Failed to unpack default options.txt", it)
            }
        }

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
            }
        }

        val entityDist = when (profile.tier) {
            DevicePerformanceTier.LOW_END -> "0.75"
            DevicePerformanceTier.MID_RANGE -> "0.85"
            DevicePerformanceTier.HIGH_END -> "1.0"
        }
        val ao = if (profile.tier == DevicePerformanceTier.LOW_END) "1" else "2"
        val graphicsMode = if (profile.tier == DevicePerformanceTier.LOW_END) "0" else "1"
        val clouds = if (profile.tier == DevicePerformanceTier.LOW_END) "false" else "fast"

        existing["renderDistance"] = profile.recommendedRenderDistance.toString()
        existing["simulationDistance"] = profile.recommendedSimulationDistance.toString()
        existing["entityDistanceScaling"] = entityDist
        existing["mipmapLevels"] = "2"
        existing["particles"] = "1"
        existing["enableVsync"] = "false"
        existing["maxFps"] = "60"
        existing["biomeBlendRadius"] = "1"
        existing["ao"] = ao
        existing["graphicsMode"] = graphicsMode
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

        val sodiumUpdated = updateSodiumConfigIfPresent(gameDir, profile.recommendedRenderDistance)

        Logger.info(
            TAG,
            "Applied mobile optimization [${profile.tier.name}] to ${gameDir.name}: " +
                "renderDist=${profile.recommendedRenderDistance}, simDist=${profile.recommendedSimulationDistance}, sodium=$sodiumUpdated"
        )

        return MobileOptimizationResult(
            renderDistance = profile.recommendedRenderDistance,
            simulationDistance = profile.recommendedSimulationDistance,
            tierLabel = profile.tier.label,
            sodiumUpdated = sodiumUpdated
        )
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
