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

package com.movtery.zalithlauncher.game.control

import android.content.Context
import com.movtery.layer_controller.data.lang.createTranslatable
import com.movtery.layer_controller.layout.ControlLayout
import com.movtery.layer_controller.layout.loadLayoutFromFile
import com.movtery.layer_controller.layout.loadLayoutFromFileUncheck
import com.movtery.layer_controller.layout.loadLayoutFromString
import com.movtery.layer_controller.observable.ObservableControlLayout
import com.movtery.layer_controller.utils.newRandomFileName
import com.movtery.layer_controller.utils.saveToFile
import com.movtery.zalithlauncher.context.copyAssetFile
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.file.readString
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import org.apache.commons.io.FileUtils
import java.io.File
import java.io.InputStream

private const val TAG = "ControlManager"

/**
 * 控制布局管理者
 */
object ControlManager {
    fun isLegacyOrThirdPartyLayout(content: String): Boolean {
        return content.contains("mControlDataList") ||
                content.contains("controlDataList") ||
                content.contains("mControlLayoutVersion") ||
                content.contains("mControlInfoDataList") ||
                content.contains("\"buttons\"") ||
                content.contains("\"joysticks\"") ||
                content.contains("\"version\":") ||
                content.contains("\"version\" :") ||
                content.contains("\"layoutVersion\"") ||
                content.contains("mLayoutVersion")
    }

    fun resolveCustomLayoutName(file: java.io.File): String {
        return runCatching {
            val content = file.readText()
            val jobj = org.json.JSONObject(content)
            val extracted = if (jobj.has("mControlInfoDataList")) {
                val infoObj = jobj.optJSONObject("mControlInfoDataList")
                if (infoObj != null && infoObj.has("name")) infoObj.optString("name") else null
            } else if (jobj.has("name")) {
                jobj.optString("name")
            } else if (jobj.has("layout_name")) {
                jobj.optString("layout_name")
            } else null
            extracted?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        }.getOrNull() ?: when (file.name) {
            "zalith_1_layout.json" -> "Zalith Launcher 1 Controls"
            "zalith_2_layout.json" -> "Zalith Launcher 2 Controls"
            "pocket_edition_layout.json" -> "Pocket Edition Controls"
            else -> {
                val clean = file.nameWithoutExtension.replace("_", " ").replace("-", " ").trim()
                if (clean.isBlank() || clean.equals("null", ignoreCase = true)) "Custom Controls" else clean
            }
        }
    }

    private val scope = CoroutineScope(Dispatchers.IO)

    private val _dataList = MutableStateFlow<List<ControlData>>(emptyList())
    val dataList = _dataList.asStateFlow()

    private var currentJob: Job? = null

    private val _selectedLayout = MutableStateFlow<ControlData?>(null)
    /** 当前选择的控制布局 */
    val selectedLayout = _selectedLayout.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    /** 是否正在刷新控制布局 */
    val isRefreshing = _isRefreshing.asStateFlow()

    /**
     * 获取一个新的布局文件文件，名称随机
     */
    private fun getNewRandomFile() = File(PathManager.DIR_CONTROL_LAYOUTS, "${newRandomFileName()}.json")

    /**
     * 检查当前是否不存在控制布局，不存在则解压一份默认控制布局
     * @param context 访问assets的上下文
     */
    fun checkDefaultAndRefresh(context: Context) {
        scope.launch(Dispatchers.IO) {
            // Delete corrupt, legacy, or removed files if present
            runCatching {
                val legacyFiles = listOf("default_layout.json", "default.json", "mojo_layout.json")
                for (legacy in legacyFiles) {
                    val f = File(PathManager.DIR_CONTROL_LAYOUTS, legacy)
                    if (f.exists()) f.delete()
                }
            }

            val defaultPresets = listOf(
                "zalith_1_layout.json",
                "zalith_2_layout.json",
                "pocket_edition_layout.json"
            )

            for (preset in defaultPresets) {
                val targetFile = File(PathManager.DIR_CONTROL_LAYOUTS, preset)
                val isZl1 = preset == "zalith_1_layout.json"
                val zl1Content = if (isZl1 && targetFile.exists()) runCatching { targetFile.readText() }.getOrNull() else null
                val needsUpdate = !targetFile.exists() || (isZl1 && (zl1Content == null || !zl1Content.contains("◤") || !zl1Content.contains("GUI") || zl1Content.contains("control_debug") || zl1Content.contains("CHAT") || zl1Content.contains("DEBUG")))
                if (needsUpdate) {
                    runCatching {
                        context.copyAssetFile(fileName = preset, output = targetFile, overwrite = true)
                    }
                }
            }

            val curSetting = AllSettings.controlLayout.getValue()
            if (curSetting.equals("default.json", ignoreCase = true) || curSetting.isBlank()) {
                AllSettings.controlLayout.save("zalith_1_layout.json")
            }

            val files = PathManager.DIR_CONTROL_LAYOUTS.listFiles()
                ?.filter { file ->
                    file.isFile && file.exists() && file.extension.equals("json", true)
                }
            if (files.isNullOrEmpty()) {
                unpackDefaultControl(context)
            }
            refresh()
        }
    }

    fun refresh() {
        currentJob?.cancel()
        currentJob = scope.launch(Dispatchers.IO) {
            _isRefreshing.update { true }

            _dataList.update { emptyList() }
            PathManager.DIR_CONTROL_LAYOUTS.listFiles()?.mapNotNull { file ->
                if (!(file.isFile && file.exists() && file.extension.equals("json", true))) return@mapNotNull null
                if (file.name.equals("default.json", ignoreCase = true) ||
                    file.name.equals("default_layout.json", ignoreCase = true)) return@mapNotNull null

                var isSupport = true
                val layout: ControlLayout = try {
                    loadLayoutFromFile(file)
                } catch (_: IllegalArgumentException) {
                    val rawText = runCatching { file.readText() }.getOrDefault("")
                    val isCustom = isLegacyOrThirdPartyLayout(rawText) ||
                            file.name.contains("zl1", ignoreCase = true) ||
                            file.name.contains("zalith_1", ignoreCase = true)
                    if (isCustom) {
                        isSupport = true
                        val authorTag = when {
                            file.name.contains("zl1", ignoreCase = true) || file.name.contains("zalith_1", ignoreCase = true) -> "ZL1 Controls"
                            else -> "Custom / Pojav"
                        }
                        com.movtery.layer_controller.layout.EmptyControlLayout.copy(
                            info = com.movtery.layer_controller.layout.EmptyLayoutInfo.copy(
                                name = com.movtery.layer_controller.data.lang.createTranslatable(default = resolveCustomLayoutName(file)),
                                author = com.movtery.layer_controller.data.lang.createTranslatable(default = authorTag),
                                versionName = "1.0"
                            )
                        )
                    } else {
                        isSupport = false
                        runCatching {
                            loadLayoutFromFileUncheck(file)
                        }.onFailure { e ->
                            Logger.warning(TAG, "Failed to load control layout! file = $file", e)
                        }.getOrNull() ?: return@mapNotNull null
                    }
                } catch (e: Exception) {
                    val rawText = runCatching { file.readText() }.getOrDefault("")
                    val isCustom = isLegacyOrThirdPartyLayout(rawText) ||
                            file.name.contains("zl1", ignoreCase = true) ||
                            file.name.contains("zalith_1", ignoreCase = true)
                    if (isCustom) {
                        isSupport = true
                        com.movtery.layer_controller.layout.EmptyControlLayout.copy(
                            info = com.movtery.layer_controller.layout.EmptyLayoutInfo.copy(
                                name = com.movtery.layer_controller.data.lang.createTranslatable(default = resolveCustomLayoutName(file)),
                                author = com.movtery.layer_controller.data.lang.createTranslatable(default = if (file.name.contains("zl1", ignoreCase = true) || file.name.contains("zalith_1", ignoreCase = true)) "ZL1 Controls" else "Custom / Pojav"),
                                versionName = "1.0"
                            )
                        )
                    } else {
                        Logger.warning(TAG, "Failed to load control layout! file = $file", e)
                        return@mapNotNull null
                    }
                }

                ControlData(
                    file = file,
                    controlLayout = ObservableControlLayout(layout),
                    isSupport = isSupport
                )
            }?.let { list ->
                _dataList.update {
                    list.sortedBy {
                        if (it.isSupport) it.controlLayout.info.name.default
                        else it.file.name
                    }
                }
            }
            checkSettings()

            _isRefreshing.update { false }
        }
    }

    /**
     * 检查并更新设置
     */
    private fun checkSettings() {
        val setting = AllSettings.controlLayout.getValue()

        val layout = _dataList.value.find { it.file.name == setting }
            ?: _dataList.value.find { it.file.name == "zalith_1_layout.json" }
                ?.also { AllSettings.controlLayout.save(it.file.name) }
            ?: _dataList.value.firstOrNull()
                ?.also { AllSettings.controlLayout.save(it.file.name) }

        if (layout == null) {
            AllSettings.controlLayout.reset()
        } else if (AllSettings.controlLayout.getValue().isEmpty()) {
            AllSettings.controlLayout.save(layout.file.name)
        }

        _selectedLayout.update { layout }
    }

    /**
     * Unpack default control layouts
     */
    private suspend fun unpackDefaultControl(
        context: Context
    ) = withContext(Dispatchers.IO) {
        try {
            val defaultPresets = listOf(
                "zalith_1_layout.json",
                "zalith_2_layout.json",
                "pocket_edition_layout.json"
            )
            for (preset in defaultPresets) {
                val targetFile = File(PathManager.DIR_CONTROL_LAYOUTS, preset)
                context.copyAssetFile(fileName = preset, output = targetFile, overwrite = true)
            }
        } catch (e: Exception) {
            Logger.warning(TAG, "Failed to unpack default control layouts", e)
        }
    }

    /**
     * 选择控制布局
     */
    fun selectControl(data: ControlData) {
        if (!data.file.exists()) return
        AllSettings.controlLayout.save(data.file.name)
        _selectedLayout.update { data }
    }

    /**
     * 在协程内删除控制布局
     */
    fun deleteControl(data: ControlData) {
        scope.launch(Dispatchers.IO) {
            if (!data.file.exists()) return@launch
            FileUtils.deleteQuietly(data.file)
            refresh()
        }
    }

    /**
     * 在协程内保存控制布局的数据
     */
    fun isZl1LayoutFile(file: File?): Boolean {
        if (file == null || !file.exists() || !file.isFile) return false
        if (file.name.equals("zalith_1_layout.json", ignoreCase = true)) return true
        return runCatching {
            val content = file.readText()
            !content.contains("\"controlDataList\"") &&
                (content.contains("mControlDataList") ||
                    content.contains("mControlInfoDataList"))
        }.getOrDefault(false)
    }

    fun getSelectedLayoutFile(): File? {
        val selected = _selectedLayout.value?.file
        if (selected != null && selected.exists()) return selected
        val fileName = AllSettings.controlLayout.getValue()
            .takeIf { it.isNotBlank() } ?: "zalith_1_layout.json"
        val file = File(PathManager.DIR_CONTROL_LAYOUTS, fileName)
        if (file.exists()) return file
        val zl1Default = File(PathManager.DIR_CONTROL_LAYOUTS, "zalith_1_layout.json")
        return if (zl1Default.exists()) zl1Default else null
    }

    fun isZl1ControlModeActive(): Boolean = isZl1LayoutFile(getSelectedLayoutFile())

    fun selectLayoutByFileName(fileName: String) {
        val target = File(PathManager.DIR_CONTROL_LAYOUTS, fileName)
        if (!target.exists()) return
        AllSettings.controlLayout.save(target.name)
        _dataList.value.find { it.file.name == target.name }?.let { matched ->
            _selectedLayout.update { matched }
        }
        refresh()
    }

    fun saveControl(
        data: ControlData,
        submitError: (Exception) -> Unit
    ) {
        scope.launch(Dispatchers.IO) {
            if (!data.file.exists()) {
                refresh()
                return@launch
            }
            val layout = data.controlLayout.pack()
            try {
                layout.saveToFile(data.file)
            } catch (e: Exception) {
                submitError(e)
//                FileUtils.deleteQuietly(data.file)
            }
            refresh()
        }
    }

    /**
     * 尝试导入控制布局
     */
    suspend fun importControl(
        inputStream: InputStream,
        targetFileName: String? = null,
        onSerializationError: (Exception) -> Unit,
        catchedError: (Exception) -> Unit,
        onFinished: () -> Unit = {},
    ) = withContext(Dispatchers.IO) {
        val baseName = targetFileName?.substringBeforeLast(".")?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        val file = if (baseName != null) {
            val safeBase = baseName.trim().replace(Regex("[^a-zA-Z0-9_ -]"), "_").ifBlank { "custom_controls" }
            var candidate = File(PathManager.DIR_CONTROL_LAYOUTS, "$safeBase.json")
            var count = 1
            while (candidate.exists()) {
                candidate = File(PathManager.DIR_CONTROL_LAYOUTS, "${safeBase}_$count.json")
                count++
            }
            candidate
        } else {
            getNewRandomFile()
        }
        try {
            val jsonString = inputStream.use { it.readString() }
            if (isLegacyOrThirdPartyLayout(jsonString)) {
                val cleanedJson = runCatching {
                    val jobj = org.json.JSONObject(jsonString)
                    val infoObj = if (jobj.has("mControlInfoDataList")) jobj.optJSONObject("mControlInfoDataList") else null
                    val curName = infoObj?.optString("name")?.trim()
                    if (infoObj != null && (curName == null || curName.isBlank() || curName.equals("null", ignoreCase = true))) {
                        val friendlyName = baseName?.replace("_", " ")?.replace("-", " ")?.trim()
                            ?: file.nameWithoutExtension.replace("_", " ").replace("-", " ").trim()
                        infoObj.put("name", friendlyName)
                        if (infoObj.optString("author").equals("null", ignoreCase = true)) {
                            infoObj.put("author", "Custom")
                        }
                        if (infoObj.optString("desc").equals("null", ignoreCase = true)) {
                            infoObj.put("desc", "")
                        }
                        if (infoObj.optString("version").equals("null", ignoreCase = true)) {
                            infoObj.put("version", "1.0")
                        }
                        jobj.put("mControlInfoDataList", infoObj)
                        jobj.toString(2)
                    } else {
                        jsonString
                    }
                }.getOrDefault(jsonString)
                file.writeText(cleanedJson)
            } else {
                try {
                    val layout = loadLayoutFromString(jsonString)
                    layout.saveToFile(file)
                } catch (se: SerializationException) {
                    // Fallback: If it's valid JSON from another launcher, save as third-party custom layout
                    runCatching { org.json.JSONObject(jsonString) }.getOrNull()?.let {
                        file.writeText(jsonString)
                    } ?: throw se
                }
            }
            refresh()
            onFinished()
        } catch (e: SerializationException) {
            FileUtils.deleteQuietly(file)
            onSerializationError(e)
        } catch (e: Exception) {
            FileUtils.deleteQuietly(file)
            catchedError(e)
        }
    }
}