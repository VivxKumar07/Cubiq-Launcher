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

package com.movtery.zalithlauncher.game.plugin.driver

import android.content.Context
import android.content.pm.ApplicationInfo
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.plugin.ApkPlugin
import com.movtery.zalithlauncher.game.plugin.ApkPluginManager
import com.movtery.zalithlauncher.game.plugin.cacheAppIcon
import com.movtery.zalithlauncher.setting.AllSettings

/**
 * FCL 驱动器插件
 * [FCL DriverPlugin.kt](https://github.com/FCL-Team/FoldCraftLauncher/blob/main/FCLauncher/src/main/java/com/tungsten/fclauncher/plugins/DriverPlugin.kt)
 */
object DriverPluginManager: ApkPluginManager() {
    private val driverList: MutableList<Driver> = mutableListOf()

    fun getDriverList(): List<Driver> = driverList.toList()

    fun getDriver(driverId: String): Driver {
        return driverList.find { it.id == driverId }
            ?: driverList.firstOrNull()
            ?: Driver(
                id = AllSettings.vulkanDriver.defaultValue,
                appName = "",
                appVersion = "",
                name = "Turnip (Default)",
                summary = "Default bundled Turnip driver for Adreno GPUs",
                path = "",
                isLauncher = true
            )
    }

    /**
     * Safely unpacks an imported AdrenoTools Turnip `.zip` driver archive into a dedicated
     * directory so `loadTurnipVulkan` can locate the contained `.so` library.
     */
    fun extractDriverZip(zipFile: java.io.File, destDir: java.io.File): Boolean {
        if (!zipFile.isFile) return false
        val staging = java.io.File(destDir.parentFile, "${destDir.name}.tmp").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val canonicalRoot = staging.canonicalPath + java.io.File.separator
        var extractedSo = false
        return try {
            java.util.zip.ZipFile(zipFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val outFile = java.io.File(staging, entry.name)
                    if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                        throw SecurityException("Blocked zip slip entry: ${entry.name}")
                    }
                    outFile.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (outFile.extension.equals("so", ignoreCase = true)) {
                        extractedSo = true
                    }
                }
            }
            if (!extractedSo) {
                staging.deleteRecursively()
                false
            } else {
                if (destDir.exists()) destDir.deleteRecursively()
                staging.renameTo(destDir)
            }
        } catch (_: Throwable) {
            staging.deleteRecursively()
            false
        }
    }

    private fun resolveDriverLibraryDir(entry: java.io.File): java.io.File? {
        if (entry.isDirectory) {
            val direct = entry.listFiles()?.any { it.isFile && it.extension.equals("so", ignoreCase = true) } == true
            if (direct) return entry
            return entry.walkTopDown().maxDepth(3).firstOrNull {
                it.isFile && it.extension.equals("so", ignoreCase = true)
            }?.parentFile
        }
        if (entry.extension.equals("so", ignoreCase = true)) return entry.parentFile
        if (entry.extension.equals("zip", ignoreCase = true)) {
            val unpackedDir = java.io.File(entry.parentFile, entry.nameWithoutExtension)
            if (!unpackedDir.isDirectory) {
                extractDriverZip(entry, unpackedDir)
            }
            if (unpackedDir.isDirectory) {
                return resolveDriverLibraryDir(unpackedDir)
            }
        }
        return null
    }

    /**
     * 初始化驱动器
     */
    fun initDriver(context: Context) {
        driverList.clear()
        val applicationInfo = context.applicationInfo
        driverList.add(
            Driver(
                id = AllSettings.vulkanDriver.defaultValue,
                appName = "",
                appVersion = "",
                name = "Turnip (Default)",
                summary = "Default bundled Turnip driver for Adreno GPUs",
                path = applicationInfo.nativeLibraryDir,
                isLauncher = true
            )
        )
        // Load custom imported drivers from internal storage
        val customDriversDir = java.io.File(context.filesDir, "custom_drivers").apply { mkdirs() }
        val seenIds = mutableSetOf<String>()
        customDriversDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".tmp")) return@forEach
            val isCandidate = file.isDirectory || file.extension.lowercase() in listOf("so", "zip")
            if (!isCandidate) return@forEach
            val libDir = resolveDriverLibraryDir(file) ?: return@forEach
            val id = if (file.extension.equals("zip", ignoreCase = true)) file.nameWithoutExtension else file.name
            if (!seenIds.add(id)) return@forEach
            driverList.add(
                Driver(
                    id = id,
                    appName = file.nameWithoutExtension,
                    appVersion = "Custom",
                    name = file.nameWithoutExtension,
                    summary = "Imported custom driver: ${file.name}",
                    path = libDir.absolutePath,
                    isLauncher = false
                )
            )
        }
    }

    /**
     * 通用 FCL 插件
     */
    override fun parseApkPlugin(
        context: Context,
        info: ApplicationInfo,
        loaded: (ApkPlugin) -> Unit
    ) {
        if (info.flags and ApplicationInfo.FLAG_SYSTEM == 0) {
            val metaData = info.metaData ?: return
            if (metaData.getBoolean("fclPlugin", false)) {
                val driver = metaData.getString("driver") ?: return
                val nativeLibraryDir = info.nativeLibraryDir

                val packageManager = context.packageManager
                val packageName = info.packageName
                val appName = info.loadLabel(packageManager).toString()
                val appVersion = packageManager.getPackageInfo(packageName, 0).versionName ?: ""

                val plugin = Driver(
                    id = packageName,
                    appName = appName,
                    appVersion = appVersion,
                    name = driver,
                    summary = context.getString(R.string.settings_renderer_from_plugins, appName),
                    path = nativeLibraryDir,
                    isLauncher = false
                )

                driverList.add(plugin)

                runCatching {
                    cacheAppIcon(context, info)
                    loaded(plugin)
                }
            }
        }
    }
}