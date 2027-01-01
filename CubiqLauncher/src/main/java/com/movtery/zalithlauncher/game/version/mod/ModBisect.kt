/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.game.version.mod

import com.movtery.zalithlauncher.utils.GSON
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.ceil
import kotlin.math.ln

/**
 * Pure binary-search helper for finding which enabled mod causes a game crash,
 * inspired by Millida Mobile's ModBisect.
 *
 * Tracks base filenames (without the `.disabled` suffix) and persists state to
 * `.cubiq_mod_bisect.json` inside the version's `mods` directory so sessions
 * survive launching Minecraft and returning to the launcher.
 */
object ModBisect {
    const val STATE_FILE_NAME = ".cubiq_mod_bisect.json"

    data class Session(
        /** Mods that were enabled when the bisect session began (sorted base names). */
        val initialEnabled: List<String>,
        /** Current candidate pool that may contain the crashing mod. */
        val suspects: List<String>,
        /** Subset of [suspects] currently enabled for the next test launch. */
        val activeTestBatch: List<String>,
        /** Number of test verdicts recorded so far. */
        val step: Int = 0,
        /** Final narrowed culprit base filename when found. */
        val culprit: String? = null
    ) {
        val isComplete: Boolean get() = culprit != null

        val estimatedRemainingSteps: Int
            get() = estimateSteps(suspects.size)

        /** Mods in [suspects] that are currently disabled during this step. */
        val inactiveSuspects: List<String>
            get() {
                val activeSet = activeTestBatch.toHashSet()
                return suspects.filterNot { it in activeSet }
            }
    }

    /** Computes the worst-case binary-search steps needed for [count] suspects. */
    fun estimateSteps(count: Int): Int {
        if (count <= 1) return 0
        return ceil(ln(count.toDouble()) / ln(2.0)).toInt()
    }

    /** Strips a trailing `.disabled` suffix (case-insensitive) to obtain a stable base name. */
    fun baseName(fileName: String): String {
        return if (fileName.endsWith(".disabled", ignoreCase = true)) {
            fileName.dropLast(".disabled".length)
        } else {
            fileName
        }
    }

    /**
     * Starts a new bisect session from currently enabled mod filenames.
     * Requires at least 2 enabled mods to bisect.
     */
    fun createSession(enabledBaseNames: List<String>): Session {
        val normalized = enabledBaseNames
            .map { baseName(it) }
            .distinct()
            .sorted()
        require(normalized.size >= 2) {
            "Need at least 2 enabled mods to start Mod Bisect (found ${normalized.size})."
        }
        val mid = (normalized.size + 1) / 2
        return Session(
            initialEnabled = normalized,
            suspects = normalized,
            activeTestBatch = normalized.subList(0, mid),
            step = 0,
            culprit = null
        )
    }

    /**
     * Advances [session] after a test launch:
     * - [crashed] = true: culprit is inside [Session.activeTestBatch].
     * - [crashed] = false: culprit is inside [Session.inactiveSuspects].
     */
    fun advance(session: Session, crashed: Boolean): Session {
        if (session.isComplete) return session

        val nextSuspects = if (crashed) {
            session.activeTestBatch
        } else {
            session.inactiveSuspects
        }.ifEmpty {
            session.suspects
        }

        val nextStep = session.step + 1
        if (nextSuspects.size <= 1) {
            return session.copy(
                suspects = nextSuspects,
                activeTestBatch = nextSuspects,
                step = nextStep,
                culprit = nextSuspects.firstOrNull()
            )
        }

        val mid = (nextSuspects.size + 1) / 2
        return session.copy(
            suspects = nextSuspects,
            activeTestBatch = nextSuspects.subList(0, mid),
            step = nextStep,
            culprit = null
        )
    }

    /**
     * Returns the set of base filenames that should be ENABLED right now for [session].
     * During an active test, only [Session.activeTestBatch] is enabled.
     * Once complete, all originally enabled mods except the culprit are enabled.
     */
    fun desiredEnabledSet(session: Session): Set<String> {
        return if (session.isComplete) {
            session.initialEnabled.filterNot { it == session.culprit }.toSet()
        } else {
            session.activeTestBatch.toSet()
        }
    }

    /** Applies [desiredEnabled] to the `.jar` / `.jar.disabled` files inside [modsDir]. */
    fun applyToDirectory(modsDir: File, desiredEnabled: Set<String>, managedBaseNames: Set<String>): Int {
        if (!modsDir.isDirectory) return 0
        var changed = 0
        val files = modsDir.listFiles() ?: return 0
        for (file in files) {
            if (!file.isFile) continue
            val name = file.name
            val base = baseName(name)
            if (base !in managedBaseNames) continue
            val currentlyEnabled = file.isEnabled()
            val shouldBeEnabled = base in desiredEnabled
            if (currentlyEnabled == shouldBeEnabled) continue

            val target = if (shouldBeEnabled) {
                File(modsDir, base)
            } else {
                File(modsDir, "$base.disabled")
            }
            val moved = runCatching {
                Files.move(file.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                true
            }.getOrDefault(false)
            if (moved) changed++
        }
        return changed
    }

    /** Restores all mods tracked by [session] back to their original enabled state and clears state file. */
    fun restoreAndClear(modsDir: File, session: Session): Int {
        val managed = session.initialEnabled.toSet()
        val changed = applyToDirectory(modsDir, managed, managed)
        clearState(modsDir)
        return changed
    }

    fun startInDirectory(modsDir: File): Session? {
        val enabled = modsDir.listFiles()
            ?.filter { it.isFile && it.isEnabled() && it.name.endsWith(".jar", ignoreCase = true) }
            ?.map { it.name }
            .orEmpty()
        if (enabled.size < 2) return null
        val session = createSession(enabled)
        applyToDirectory(modsDir, desiredEnabledSet(session), session.initialEnabled.toSet())
        saveState(modsDir, session)
        return session
    }

    fun recordResult(modsDir: File, session: Session, crashed: Boolean): Session {
        val next = advance(session, crashed)
        applyToDirectory(modsDir, desiredEnabledSet(next), next.initialEnabled.toSet())
        saveState(modsDir, next)
        return next
    }

    fun loadState(modsDir: File): Session? {
        val file = File(modsDir, STATE_FILE_NAME)
        if (!file.isFile) return null
        return runCatching {
            GSON.fromJson(file.readText(), Session::class.java)
        }.getOrNull()
    }

    fun saveState(modsDir: File, session: Session) {
        if (!modsDir.exists()) modsDir.mkdirs()
        val file = File(modsDir, STATE_FILE_NAME)
        file.writeText(GSON.toJson(session))
    }

    fun clearState(modsDir: File) {
        val file = File(modsDir, STATE_FILE_NAME)
        if (file.exists()) file.delete()
    }
}
