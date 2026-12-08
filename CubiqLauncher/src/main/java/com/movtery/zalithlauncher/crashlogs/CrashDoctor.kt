/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.crashlogs

import android.content.Context
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.game.renderer.renderers.KopperZinkRenderer
import com.movtery.zalithlauncher.game.renderer.renderers.NGGL4ESRenderer
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.device.DeviceAutoProfiler
import java.io.File
import java.io.RandomAccessFile

data class CrashDiagnosis(
    val title: String,
    val advice: String,
    val fixLabel: String? = null,
    val onApplyFix: (() -> Unit)? = null
)

/**
 * Analyzes Minecraft/JVM crash logs and provides plain-English diagnoses
 * with one-tap fixes where safe.
 */
object CrashDoctor {

    private val missingModRegex = Regex(
        """(?:Requires\s+mod|Missing\s+or\s+unsupported\s+mandatory\s+dependencies?|Mod\s+'?)([a-zA-Z0-9_\-]+)""",
        RegexOption.IGNORE_CASE
    )

    fun readLogTail(file: File, maxBytes: Long = 24_576L): String {
        return runCatching {
            val len = file.length()
            if (len <= maxBytes) {
                file.readText()
            } else {
                RandomAccessFile(file, "r").use { raf ->
                    raf.seek(len - maxBytes)
                    val buf = ByteArray(maxBytes.toInt())
                    val read = raf.read(buf)
                    if (read > 0) String(buf, 0, read) else ""
                }
            }
        }.getOrDefault("")
    }

    fun diagnose(logFile: File, context: Context? = null): CrashDiagnosis? {
        val tail = readLogTail(logFile)
        if (tail.isBlank()) return null
        return diagnoseText(tail, context)
    }

    fun diagnoseText(tail: String, context: Context? = null): CrashDiagnosis? {
        if (tail.isBlank()) return null

        val hasShaderHint = tail.contains("net.irisshaders", ignoreCase = true) ||
            tail.contains("net.coderbot.iris", ignoreCase = true) ||
            tail.contains("ShaderException", ignoreCase = true) ||
            tail.contains("shadersmod", ignoreCase = true)

        if (hasShaderHint && (tail.contains("GL_INVALID", ignoreCase = true) ||
                tail.contains("compile", ignoreCase = true) ||
                tail.contains("OpenGL", ignoreCase = true) ||
                tail.contains("EGL_", ignoreCase = true))
        ) {
            val hasVulkan = context?.let { DeviceAutoProfiler.analyze(it).hasVulkan } ?: false
            return if (hasVulkan) {
                CrashDiagnosis(
                    title = "Shader + Renderer Incompatibility",
                    advice = "This shader pack failed to compile on the current OpenGL ES wrapper. Try switching to Kopper Zink (Vulkan) or disabling shaders.",
                    fixLabel = "Switch to Kopper Zink",
                    onApplyFix = {
                        val id = KopperZinkRenderer.getUniqueIdentifier()
                        AllSettings.renderer.save(id)
                        runCatching { Renderers.setCurrentRenderer(id) }
                    }
                )
            } else {
                CrashDiagnosis(
                    title = "Shader Pack Not Supported",
                    advice = "This shader pack failed to compile on your GPU/OpenGL ES driver. Disable shaders in Video Settings or use a lightweight mobile shader."
                )
            }
        }

        if (tail.contains("UnsupportedClassVersionError", ignoreCase = true) ||
            tail.contains("class file version", ignoreCase = true)
        ) {
            return CrashDiagnosis(
                title = "Wrong Java Version",
                advice = "This Minecraft version or modpack needs a different Java runtime (Java 8 for ≤1.16, Java 17 for 1.17–1.20.4, Java 21 for 1.20.5+).",
                fixLabel = "Reset Java Runtime to Auto",
                onApplyFix = { AllSettings.javaRuntime.save("") }
            )
        }

        if (tail.contains("OutOfMemoryError", ignoreCase = true) ||
            tail.contains("Java heap space", ignoreCase = true) ||
            tail.contains("GC overhead limit exceeded", ignoreCase = true)
        ) {
            val recommendedMb = context?.let {
                val profile = DeviceAutoProfiler.analyze(it)
                minOf(3072, (profile.totalRamMb * 0.55).toInt().coerceAtLeast(profile.recommendedRamMb))
            } ?: 2048
            return CrashDiagnosis(
                title = "Out of Memory",
                advice = "Minecraft ran out of allocated RAM. Applying a safe memory limit (${recommendedMb} MB for your device) and lowering render distance helps prevent heap crashes.",
                fixLabel = "Set RAM to ${recommendedMb} MB",
                onApplyFix = { AllSettings.ramAllocation.save(recommendedMb) }
            )
        }

        if (tail.contains("DuplicateModsFoundException", ignoreCase = true) ||
            tail.contains("duplicate mod", ignoreCase = true)
        ) {
            return CrashDiagnosis(
                title = "Duplicate Mod Installed",
                advice = "Two copies or versions of the same mod were found in your mods folder. Open the version's Mods Manager and remove the duplicate."
            )
        }

        if (tail.contains("ModResolutionException", ignoreCase = true) ||
            tail.contains("Incompatible mods found", ignoreCase = true) ||
            tail.contains("Missing or unsupported mandatory dependencies", ignoreCase = true)
        ) {
            val detectedMod = missingModRegex.find(tail)?.groupValues?.getOrNull(1)
            val modHint = if (!detectedMod.isNullOrBlank()) " (looks related to: $detectedMod)" else ""
            return CrashDiagnosis(
                title = "Missing or Incompatible Mod",
                advice = "One or more mods conflict or are missing a required dependency$modHint. Check your profile's Mods list and verify Minecraft/loader versions match."
            )
        }

        if (tail.contains("MixinApplyError", ignoreCase = true) ||
            tail.contains("MixinTransformerError", ignoreCase = true)
        ) {
            return CrashDiagnosis(
                title = "Mod Mixin Conflict",
                advice = "A mod failed to patch the game at startup (usually caused by an outdated mod or two mods modifying the same game class). Check the log for the offending mod name."
            )
        }

        if (tail.contains("RegionFile", ignoreCase = true) ||
            tail.contains("Failed to load level", ignoreCase = true) ||
            tail.contains("CorruptChunk", ignoreCase = true)
        ) {
            return CrashDiagnosis(
                title = "World / Chunk Error",
                advice = "A world save or chunk file appears corrupted. Try loading a different world or restoring a backup before relaunching."
            )
        }

        if (tail.contains("GLFW error", ignoreCase = true) ||
            tail.contains("EGL_", ignoreCase = true) ||
            tail.contains("OpenGL", ignoreCase = true) ||
            tail.contains("VK_ERROR_", ignoreCase = true) ||
            tail.contains("zink", ignoreCase = true)
        ) {
            return CrashDiagnosis(
                title = "Renderer / GPU Driver Error",
                advice = "The active graphics renderer failed to initialize on your GPU. Switching to Krypton GL4ES is the safest fix.",
                fixLabel = "Switch to Krypton GL4ES",
                onApplyFix = {
                    val id = NGGL4ESRenderer.getUniqueIdentifier()
                    AllSettings.renderer.save(id)
                    runCatching { Renderers.setCurrentRenderer(id) }
                }
            )
        }

        if (tail.contains("SIGSEGV", ignoreCase = true) ||
            tail.contains("SIGABRT", ignoreCase = true)
        ) {
            return CrashDiagnosis(
                title = "Native Crash (Driver / Memory)",
                advice = "A native library crashed. Switching to Krypton GL4ES and 75% resolution scale improves stability.",
                fixLabel = "Apply Safe Mode (GL4ES + 75% Res)",
                onApplyFix = {
                    val id = NGGL4ESRenderer.getUniqueIdentifier()
                    AllSettings.renderer.save(id)
                    runCatching { Renderers.setCurrentRenderer(id) }
                    AllSettings.resolutionRatio.save(75)
                }
            )
        }

        return null
    }
}
