/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.utils.device

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.view.Window
import com.movtery.zalithlauncher.game.renderer.RendererInterface
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.game.renderer.renderers.GL4ESRenderer
import com.movtery.zalithlauncher.game.renderer.renderers.LTWRenderer
import com.movtery.zalithlauncher.game.renderer.renderers.MobileGluesRenderer
import com.movtery.zalithlauncher.game.renderer.renderers.NGGL4ESRenderer
import org.jackhuang.hmcl.util.versioning.GameVersionNumber
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.enums.PowerProfile
import com.movtery.zalithlauncher.setting.findBestRAMAllocation
import com.movtery.zalithlauncher.utils.isAdrenoGPU
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.platform.bytesToMB
import com.movtery.zalithlauncher.utils.platform.getTotalMemory
import java.util.Locale

private const val TAG = "DeviceAutoProfiler"

enum class DevicePerformanceTier(val label: String) {
    LOW_END("Entry / Battery"),
    MID_RANGE("Balanced"),
    HIGH_END("High-End")
}

data class DeviceHardwareProfile(
    val totalRamMb: Int,
    val cpuCores: Int,
    val is32Bit: Boolean,
    val isAdreno: Boolean,
    val hasVulkan: Boolean,
    val socLabel: String,
    val tier: DevicePerformanceTier,
    val recommendedRendererId: String,
    val recommendedRendererName: String,
    val recommendedRamMb: Int,
    val recommendedResolutionRatio: Int,
    val recommendedRenderDistance: Int,
    val recommendedSimulationDistance: Int,
    val shadersViable: Boolean,
    val availableRamMb: Int = 0,
) {
    fun summaryText(): String {
        val ramGb = String.format(Locale.US, "%.1f GB RAM", totalRamMb / 1024f)
        val gpu = if (isAdreno) "Adreno GPU" else "Mali / Other GPU"
        val vk = if (hasVulkan) "Vulkan" else "OpenGL ES"
        return "$ramGb • $cpuCores Cores • $gpu • $vk (${tier.label})"
    }
}

/**
 * Inspects device hardware (RAM, available memory, CPU cores, 32/64-bit, Adreno GPU, Vulkan support)
 * and computes safe, high-FPS default settings for mobile Minecraft: Java Edition.
 */
object DeviceAutoProfiler {

    @Volatile
    var lastProfile: DeviceHardwareProfile? = null
        private set

    fun analyze(context: Context): DeviceHardwareProfile {
        val totalRamMb = runCatching { getTotalMemory(context).bytesToMB().toInt() }
            .getOrDefault(4096)
        val availableRamMb = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            (memInfo.availMem / (1024L * 1024L)).toInt()
        }.getOrDefault((totalRamMb * 0.45f).toInt())
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val is32Bit = Architecture.is32BitsDevice
        val isAdreno = runCatching { isAdrenoGPU() }.getOrDefault(false)
        val hasVulkan = runCatching { checkVulkanSupport(context.packageManager) }.getOrDefault(false)
        val socLabel = resolveSocLabel()

        val tier = when {
            is32Bit || totalRamMb <= 3600 || cpuCores <= 4 -> DevicePerformanceTier.LOW_END
            totalRamMb <= 6200 -> DevicePerformanceTier.MID_RANGE
            else -> DevicePerformanceTier.HIGH_END
        }

        val recommendedRenderer = when {
            is32Bit || totalRamMb <= 2500 -> GL4ESRenderer
            !isAdreno && MobileGluesRenderer.isInstalled(context) -> MobileGluesRenderer
            else -> LTWRenderer
        }

        val baseRam = findBestRAMAllocation(context)
        val recommendedRamMb = when {
            is32Bit -> minOf(baseRam, 696)
            totalRamMb <= 3600 -> maxOf(baseRam, 1536).coerceAtMost((totalRamMb * 0.48f).toInt())
            totalRamMb <= 6200 -> maxOf(baseRam, 2560).coerceAtMost((totalRamMb * 0.48f).toInt())
            totalRamMb <= 8500 -> maxOf(baseRam, 3584).coerceAtMost((totalRamMb * 0.48f).toInt())
            else -> 4096
        }.coerceIn(512, 4096)

        val recommendedResolutionRatio = when (tier) {
            DevicePerformanceTier.LOW_END -> 75
            DevicePerformanceTier.MID_RANGE -> 85
            DevicePerformanceTier.HIGH_END -> 100
        }

        val recommendedRenderDistance = when (tier) {
            DevicePerformanceTier.LOW_END -> 5
            DevicePerformanceTier.MID_RANGE -> 6
            DevicePerformanceTier.HIGH_END -> 8
        }

        val recommendedSimulationDistance = when (tier) {
            DevicePerformanceTier.LOW_END -> 4
            DevicePerformanceTier.MID_RANGE -> 5
            DevicePerformanceTier.HIGH_END -> 6
        }

        val shadersViable = !is32Bit && totalRamMb >= 5800 && (hasVulkan || isAdreno)

        return DeviceHardwareProfile(
            totalRamMb = totalRamMb,
            cpuCores = cpuCores,
            is32Bit = is32Bit,
            isAdreno = isAdreno,
            hasVulkan = hasVulkan,
            socLabel = socLabel,
            tier = tier,
            recommendedRendererId = recommendedRenderer.getUniqueIdentifier(),
            recommendedRendererName = recommendedRenderer.getRendererName(),
            recommendedRamMb = recommendedRamMb,
            recommendedResolutionRatio = recommendedResolutionRatio,
            recommendedRenderDistance = recommendedRenderDistance,
            recommendedSimulationDistance = recommendedSimulationDistance,
            shadersViable = shadersViable,
            availableRamMb = availableRamMb,
        ).also { lastProfile = it }
    }

    /**
     * Applies recommended renderer, resolution ratio, RAM allocation, power profile & Vulkan driver.
     */
    fun applyRecommendedDefaults(context: Context): DeviceHardwareProfile {
        val profile = analyze(context)
        AllSettings.renderer.save(profile.recommendedRendererId)
        runCatching {
            Renderers.setCurrentRenderer(profile.recommendedRendererId, retryToFirstOnFailure = true)
        }
        AllSettings.resolutionRatio.save(profile.recommendedResolutionRatio)
        AllSettings.ramAllocation.save(profile.recommendedRamMb)
        val power = when (profile.tier) {
            DevicePerformanceTier.LOW_END -> PowerProfile.BATTERY_SAVER
            DevicePerformanceTier.MID_RANGE -> PowerProfile.BALANCED
            DevicePerformanceTier.HIGH_END -> PowerProfile.PERFORMANCE
        }
        AllSettings.powerProfile.save(power)
        AllSettings.sustainedPerformance.save(profile.tier != DevicePerformanceTier.HIGH_END)
        AllSettings.useSurfaceView.save(true)
        Logger.info(
            TAG,
            "Applied auto-profile [${profile.tier.name}] (${profile.socLabel}): renderer=${profile.recommendedRendererName}, " +
                "res=${profile.recommendedResolutionRatio}%, ram=${profile.recommendedRamMb}MB, avail=${profile.availableRamMb}MB"
        )
        return profile
    }

    /**
     * Verifies hardware bounds on every launcher startup so RAM allocation and renderer stay safe & tuned.
     */
    fun verifyAndTuneOnLaunch(context: Context): DeviceHardwareProfile {
        val profile = analyze(context)
        val currentRam = AllSettings.ramAllocation.getValue()
        val maxSafeRam = ((profile.totalRamMb * 0.55f).toInt()).coerceAtLeast(512)
        if (currentRam == null || currentRam <= 0 || currentRam > maxSafeRam) {
            AllSettings.ramAllocation.save(profile.recommendedRamMb.coerceAtMost(maxSafeRam))
        }
        if (AllSettings.renderer.getValue().isBlank()) {
            AllSettings.renderer.save(profile.recommendedRendererId)
        }
        return profile
    }

    fun applyGameWindowPolicy(context: Context, window: Window) {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return
        if (!powerManager.isSustainedPerformanceModeSupported) return
        val enabled = if (AllSettings.automaticGameTuning.getValue()) {
            (lastProfile ?: analyze(context)).tier != DevicePerformanceTier.HIGH_END
        } else {
            AllSettings.sustainedPerformance.getValue()
        }
        window.setSustainedPerformanceMode(enabled)
    }

    private fun resolveSocLabel(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val soc = Build.SOC_MODEL
            if (!soc.isNullOrBlank() && soc != Build.UNKNOWN) {
                return soc
            }
        }
        return Build.HARDWARE ?: Build.BOARD ?: "Android"
    }

    /**
     * Picks the best renderer for the given Minecraft version and current device hardware.
     */
    fun getBestRendererForVersion(context: Context, mcVersion: String): RendererInterface {
        val profile = lastProfile ?: analyze(context)
        val parsed = Regex("""^\s*(\d+(?:\.\d+){1,2})""").find(mcVersion)?.groupValues?.getOrNull(1) ?: mcVersion.trim()
        val isLegacy = runCatching { GameVersionNumber.compare(parsed, "1.16.5") <= 0 }.getOrDefault(false)
        if (isLegacy) {
            return GL4ESRenderer
        }
        if (!profile.isAdreno && MobileGluesRenderer.isInstalled(context)) {
            return MobileGluesRenderer
        }
        return if (profile.is32Bit || profile.tier == DevicePerformanceTier.LOW_END ||
            (!profile.isAdreno && !mcVersion.startsWith("26."))) NGGL4ESRenderer else LTWRenderer
    }
}
