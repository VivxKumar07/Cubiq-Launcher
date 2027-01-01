/*
 * Zalith Launcher 2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.launch

import android.content.Context
import android.os.Build
import android.os.FileObserver
import com.movtery.zalithlauncher.game.version.installed.MobileOptimizationPreset
import com.movtery.zalithlauncher.event.single.MCOptionChangeEvent
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.string.splitPreservingQuotes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.greenrobot.eventbus.EventBus
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "MCOptions"

object MCOptions {
    private val lock = Any()
    private val parameterMap = ConcurrentHashMap<String, String>()
    private val pendingChanges = mutableMapOf<String, String>()
    private var fileObserver: FileObserver? = null
    private lateinit var version: Version

    private val _refreshKey = MutableStateFlow(false)
    /** options.txt 文件刷新 */
    val refreshKey = _refreshKey.asStateFlow()

    /**
     * 初始化 Minecraft 选项配置
     */
    fun setup(context: Context, version: Version) {
        synchronized(lock) {
            this.version = version
            parameterMap.clear()
            pendingChanges.clear()
            fileObserver?.stopWatching()

            val optionsFile = getOptionsFile()
            optionsFile.parentFile?.takeIf { !it.exists() }?.mkdirs()
            if (!optionsFile.exists()) {
                MobileOptimizationPreset.seedForVersion(context, version)
            }

            loadInternal()
            setupFileObserver()
        }
    }

    private fun loadInternal() {
        val optionsFile = getOptionsFile()
        runCatching {
            val latest = readOptions(optionsFile)
            parameterMap.clear()
            parameterMap.putAll(latest + pendingChanges)

            _refreshKey.update { it.not() }
            EventBus.getDefault().post(MCOptionChangeEvent())
        }.onFailure {
            Logger.warning(TAG, "Failed to load options!", it)
        }
    }

    private fun readOptions(file: File): Map<String, String> = file.useLines { lines ->
        lines.mapNotNull { line ->
            val separator = line.indexOf(':')
            if (separator > 0) line.take(separator) to line.substring(separator + 1) else null
        }.toMap()
    }

    fun set(key: String, value: String) = synchronized(lock) {
        if (parameterMap[key] != value) pendingChanges[key] = value
        parameterMap.put(key, value)
    }

    fun set(key: String, value: List<String>) {
        set(key, value.joinToString(prefix = "[", postfix = "]") { "\"$it\"" })
    }

    fun get(key: String): String? = parameterMap[key]

    fun getAsList(key: String): List<String> {
        val raw = get(key) ?: return emptyList()

        return raw
            .removeSurrounding("[", "]")
            .takeIf { it.isNotBlank() }
            ?.splitPreservingQuotes(',')
            ?.map { it.trim() }
            ?: emptyList()
    }

    fun containsKey(key: String): Boolean = parameterMap.containsKey(key)

    @JvmStatic
    fun getMcScale(): Int {
        val guiScale = get("guiScale")?.toIntOrNull() ?: 0
        val scale = minOf(CallbackBridge.windowWidth / 320, CallbackBridge.windowHeight / 240).coerceAtLeast(1)
        return if (guiScale == 0 || scale < guiScale) scale else guiScale
    }

    fun save() {
        synchronized(lock) {
            if (pendingChanges.isEmpty()) return
            val file = getOptionsFile()
            val tempFile = File(file.parentFile, "${file.name}.tmp")
            runCatching {
                // Minecraft may have saved since the last observer event.
                val latest = if (file.exists()) readOptions(file) else emptyMap()
                val merged = latest + pendingChanges
                tempFile.writeText(merged.entries.joinToString("\n", postfix = "\n") { "${it.key}:${it.value}" })
                check(tempFile.renameTo(file)) { "Could not replace ${file.name}" }
                pendingChanges.clear()
                loadInternal()
            }.onFailure {
                Logger.error(TAG, "Failed to save options.txt!", it)
                tempFile.delete()
            }
        }
    }

    fun getGuiScaleFactor(): Float {
        val guiScale = get("guiScale")?.toIntOrNull() ?: 0
        return when (guiScale) {
            1 -> 1.0f  // Small
            2 -> 1.25f // Normal
            3 -> 1.50f // Large
            4 -> 1.75f // Huge
            else -> 1.35f // 0 (Auto) or higher
        }
    }

    private fun getOptionsFile() = File(version.getGameDir(), "options.txt")

    private fun setupFileObserver() {
        fileObserver?.stopWatching()
        fileObserver = createPlatformFileObserver().apply {
            startWatching()
        }
    }

    @Suppress("DEPRECATION")
    private fun createPlatformFileObserver(): FileObserver {
        val file = getOptionsFile()
        val directory = checkNotNull(file.parentFile)
        val mask = FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            object : FileObserver(directory, mask) {
                override fun onEvent(event: Int, path: String?) {
                    if (path == file.name) synchronized(lock) { loadInternal() }
                }
            }
        } else {
            object : FileObserver(directory.absolutePath, mask) {
                override fun onEvent(event: Int, path: String?) {
                    if (path == file.name) synchronized(lock) { loadInternal() }
                }
            }
        }
    }
}
