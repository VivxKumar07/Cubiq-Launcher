package com.movtery.zalithlauncher.game.horizon

import android.content.Context
import android.content.Intent
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.isAuthServerAccount
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.utils.logging.Logger
import dev.horizon.android.HorizonActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile

data class CubiqEditionRelease(
    val id: String,
    val vanillaVersion: String,
    val displayName: String,
    val subtitle: String,
    val badge: String,
    val engineSoUrl: String? = null,
    val pinnedClientSha1: String? = null,
    val bundledEngineSupported: Boolean = false,
)

object HorizonManager {
    const val VANILLA_VERSION = "26.3"
    const val PINNED_CLIENT_SHA1 = "e877b6a07acd633fb3bb475002175cec036e7b87"
    const val VERSION_MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"

    private const val PREFS_NAME = "cubiq_horizon_prefs"
    private const val KEY_SELECTED_EDITION = "selected_edition_id"

    /**
     * Registry of supported Cubiq Edition (Horizon Rust rewrite) releases.
     * Each edition keeps an isolated directory under `.local/horizon-client/<id>` and
     * an isolated native library under `app_data/lib/<id>/libhorizon_android.so`.
     */
    val availableEditions: List<CubiqEditionRelease> = listOf(
        CubiqEditionRelease(
            id = "26.3",
            vanillaVersion = "26.3",
            displayName = "Minecraft Cubiq Edition (26.3)",
            subtitle = "Starling Rust Engine (v0.9.4) · Clean Test",
            badge = "STARLING",
            engineSoUrl = null,
            pinnedClientSha1 = PINNED_CLIENT_SHA1,
            bundledEngineSupported = true,
        ),
        CubiqEditionRelease(
            id = "26.4.1",
            vanillaVersion = "26.4.1",
            displayName = "Minecraft Cubiq Edition (26.4.1)",
            subtitle = "Cubiq Rust Engine · Latest 26.4.1",
            badge = "LATEST",
            engineSoUrl = null,
            pinnedClientSha1 = null,
            bundledEngineSupported = true,
        ),
    )

    private val _selectedEditionId = MutableStateFlow(VANILLA_VERSION)
    val selectedEditionId = _selectedEditionId.asStateFlow()

    private val _activeSetupVersion = MutableStateFlow<String?>(null)
    val activeSetupVersion = _activeSetupVersion.asStateFlow()

    fun getRelease(versionId: String?): CubiqEditionRelease =
        availableEditions.find { it.id == versionId } ?: availableEditions.first()

    fun getSelectedEditionId(context: Context): String {
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SELECTED_EDITION, VANILLA_VERSION)
            .orEmpty()
        val resolved = availableEditions.find { it.id == saved }?.id ?: VANILLA_VERSION
        if (_selectedEditionId.value != resolved) _selectedEditionId.value = resolved
        return resolved
    }

    fun setSelectedEditionId(context: Context, versionId: String) {
        val resolved = getRelease(versionId).id
        _selectedEditionId.value = resolved
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_EDITION, resolved)
            .commit()
    }

    private val WORLDGEN_TABLES = listOf(
        "noises" to "worldgen/noise",
        "densities" to "worldgen/density_function",
        "rules" to "worldgen/material_rule",
        "conditions" to "worldgen/material_condition",
        "settings" to "worldgen/noise_settings",
        "carvers" to "worldgen/carver",
        "biomes" to "worldgen/biome",
        "world_presets" to "worldgen/world_preset",
        "features" to "worldgen/feature",
        "placed_features" to "worldgen/placed_feature",
        "state_providers" to "worldgen/block_state_provider",
        "biome_tags" to "tags/worldgen/biome",
        "feature_tags" to "tags/worldgen/feature",
        "block_tags" to "tags/block",
        "fluid_tags" to "tags/fluid",
        "processor_lists" to "worldgen/processor_list",
        "template_pools" to "worldgen/template_pool",
        "structures" to "worldgen/structure",
        "structure_sets" to "worldgen/structure_set"
    )

    private val ROOT_TAG_TABLES = listOf(
        "block-tags" to "tags/block",
        "damage-tags" to "tags/damage_type",
        "damage-types" to "damage_type"
    )

    sealed class InstallState {
        object Idle : InstallState()
        object Preparing : InstallState()
        data class Downloading(
            val currentBytes: Long,
            val totalBytes: Long,
            val currentItem: String,
            val percent: Float
        ) : InstallState()
        data class Configuring(
            val currentStep: String = "",
            val percent: Float = 0f
        ) : InstallState()
        object Finalizing : InstallState()
        object Success : InstallState()
        data class Failed(val error: String) : InstallState()
    }

    private val _installState = MutableStateFlow<InstallState>(InstallState.Idle)
    val installState = _installState.asStateFlow()

    private var setupJob: Job? = null

    fun getHorizonClientDir(context: Context, versionId: String = getSelectedEditionId(context)): File {
        return File(context.filesDir, ".local/horizon-client/$versionId")
    }

    fun getEngineSoFile(context: Context, versionId: String): File {
        return File(context.filesDir, "app_data/lib/$versionId/libhorizon_android.so")
    }

    fun hasEngineBinary(context: Context, versionId: String): Boolean {
        if (versionId == VANILLA_VERSION) {
            val starlingSo = File(context.applicationInfo.nativeLibraryDir, "libsunrise_android.so")
            if (starlingSo.isFile && starlingSo.length() > 100_000L) return true
        }
        val isolated = getEngineSoFile(context, versionId)
        if (isolated.isFile && isolated.length() > 1_000_000L) return true
        val rel = getRelease(versionId)
        if (rel.bundledEngineSupported) {
            val sysSo = File(context.applicationInfo.nativeLibraryDir, "libhorizon_android.so")
            if (sysSo.isFile && sysSo.length() > 1_000_000L) return true
            val legacySo = File(context.filesDir, "app_data/lib/libhorizon_android.so")
            if (legacySo.isFile && legacySo.length() > 1_000_000L) return true
        }
        return false
    }

    fun isEngineDownloadableOrLocal(context: Context, versionId: String): Boolean {
        return hasEngineBinary(context, versionId) || !getRelease(versionId).engineSoUrl.isNullOrBlank()
    }

    fun deleteInstallation(context: Context, versionId: String): Boolean {
        return runCatching {
            val dir = getHorizonClientDir(context, versionId)
            if (dir.exists()) dir.deleteRecursively()
            val soFile = getEngineSoFile(context, versionId)
            if (soFile.exists()) soFile.delete()
            true
        }.getOrDefault(false)
    }

    private val MIGRATION_MARKER_V122 = ".cubiq_gfx_v122"
    private val MIGRATION_MARKER_V131 = ".cubiq_gfx_v131"
    private val RESET_MARKER_V132 = ".cubiq_engine_reset_v132"

    /**
     * Resets launcher-overridden Horizon engine configs back to Horizon's clean upstream defaults
     * without touching saved worlds, resource packs, shader packs, mods, or appearance files.
     */
    fun resetEngineConfig(context: Context, root: File = getHorizonClientDir(context)) {
        val dirs = listOf(context.filesDir, root).distinct()
        val filesToClear = listOf(
            "horizon-graphics.txt",
            "horizon-extras.txt",
            "android-launcher.json",
            MIGRATION_MARKER_V122,
            MIGRATION_MARKER_V131,
        )
        for (dir in dirs) {
            for (name in filesToClear) {
                runCatching {
                    val f = File(dir, name)
                    if (f.exists()) f.delete()
                }
            }
        }
        runCatching {
            root.mkdirs()
            File(root, RESET_MARKER_V132).writeText("1", Charsets.UTF_8)
        }
        Logger.info("HorizonManager", "Reset Horizon engine config to clean native defaults (worlds preserved)")
    }

    fun syncFpsOverlay(context: Context, enabled: Boolean) {
        val root = getHorizonClientDir(context)
        listOf(File(context.filesDir, "horizon-extras.txt"), File(root, "horizon-extras.txt")).forEach { ef ->
            upsertTextSetting(ef, "fps", enabled.toString())
        }
    }
    private val ENGINE_UNPACK_MARKER = ".engine_data_unpacked_v2"

    fun unpackEngineData(context: Context, targetDir: File, force: Boolean = false): Boolean {
        return try {
            targetDir.mkdirs()
            val marker = File(targetDir, ENGINE_UNPACK_MARKER)
            val blockTags = File(targetDir, "block-tags.json")
            val damageTags = File(targetDir, "damage-tags.json")
            val worldgenBlockTags = File(targetDir, "worldgen/block_tags.json")
            if (!force && marker.exists() && blockTags.exists() && blockTags.length() > 100L && damageTags.exists() && worldgenBlockTags.exists()) {
                return true
            }
            val engineDataFile = File(context.filesDir, "engine-data.zip")
            if (force || !engineDataFile.exists() || engineDataFile.length() == 0L) {
                prepareEngineData(context)
            }
            val zipStream = try {
                if (engineDataFile.exists() && engineDataFile.length() > 0) {
                    java.io.FileInputStream(engineDataFile)
                } else {
                    context.assets.open("engine-data.zip")
                }
            } catch (e: Exception) {
                context.assets.open("engine-data.zip")
            }
            java.util.zip.ZipInputStream(zipStream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val outFile = File(targetDir, entry.name)
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            zis.copyTo(fos)
                        }
                    }
                    entry = zis.nextEntry
                }
            }
            runCatching { marker.writeText("2", Charsets.UTF_8) }
            Logger.info("HorizonManager", "Unpacked engine data tables to ${targetDir.absolutePath}")
            true
        } catch (e: Exception) {
            Logger.error("HorizonManager", "Failed to unpack engine data tables: ${e.message}", e)
            false
        }
    }

    fun isInstalled(context: Context, versionId: String = getSelectedEditionId(context)): Boolean {
        // 26.3 launches the clean Starling engine directly; Starling handles its own 26.3 setup/data.
        if (versionId == VANILLA_VERSION) {
            val starlingSo = File(context.applicationInfo.nativeLibraryDir, "libsunrise_android.so")
            if (starlingSo.isFile && starlingSo.length() > 100_000L) return true
        }
        val root = getHorizonClientDir(context, versionId)
        val hasResources = File(root, "horizon-resources.json").isFile
        val hasManifest = File(root, "android-downloads-v2.json").isFile
        val hasTextures = File(root, "assets/minecraft/textures").isDirectory

        return hasResources && hasManifest && hasTextures
    }

    fun prepareEngineData(context: Context): Boolean {
        return try {
            val target = File(context.filesDir, "engine-data.zip")
            if (!target.exists() || target.length() == 0L) {
                target.parentFile?.mkdirs()
                context.assets.open("engine-data.zip").use { input ->
                    FileOutputStream(target).use { output ->
                        input.copyTo(output)
                    }
                }
                Logger.info("HorizonManager", "Copied assets/engine-data.zip (${target.length()} bytes) to ${target.absolutePath}")
            }
            true
        } catch (e: Exception) {
            Logger.error("HorizonManager", "Failed to extract engine-data.zip: ${e.message}", e)
            false
        }
    }

    fun cancelSetup() {
        setupJob?.cancel()
        setupJob = null
        _installState.value = InstallState.Idle
    }

    fun resetState() {
        _installState.value = InstallState.Idle
    }

    fun findLocalClientJar(context: Context, versionId: String = getSelectedEditionId(context)): File? {
        val candidates = mutableListOf<File>()

        candidates.add(File(getHorizonClientDir(context, versionId), "client.jar"))
        if (versionId == VANILLA_VERSION) {
            candidates.add(File(context.filesDir, "client.jar"))
        }

        val searchDirs = mutableListOf<File>()
        searchDirs.add(File(context.getExternalFilesDir(null), ".minecraft/versions"))
        searchDirs.add(File(com.movtery.zalithlauncher.game.path.GamePathManager.currentPath.value, "versions"))
        searchDirs.add(File(context.filesDir, ".minecraft/versions"))

        for (versionsDir in searchDirs) {
            if (versionsDir.exists() && versionsDir.isDirectory) {
                candidates.add(File(versionsDir, "$versionId/$versionId.jar"))
                candidates.add(File(versionsDir, "$versionId/client.jar"))

                versionsDir.listFiles()?.forEach { dir ->
                    if (dir.isDirectory && (dir.name == versionId || dir.name.startsWith("$versionId."))) {
                        dir.listFiles()?.forEach { file ->
                            if (file.isFile && file.name.endsWith(".jar") && file.length() > 5_000_000L) {
                                candidates.add(file)
                            }
                        }
                    }
                }
            }
        }

        return candidates.firstOrNull { it.exists() && it.isFile && it.length() > 5_000_000L }
    }

    fun prepareResourcesFromJar(
        context: Context,
        clientJar: File,
        targetDir: File,
        onProgress: (String, Float) -> Unit = { _, _ -> }
    ) {
        targetDir.mkdirs()

        // 1. Only unpack 26.3's bundled engine-data.zip tables for 26.3 — never overwrite 26.4.1 with 26.3 tables.
        val isLegacy263 = targetDir.name.contains(VANILLA_VERSION)
        if (isLegacy263) {
            onProgress("Unpacking engine data tables...", 0.05f)
            unpackEngineData(context, targetDir, force = true)
            prepareEngineData(context)
        } else {
            onProgress("Preparing ${targetDir.name} client data...", 0.05f)
        }

        // 2. Extract client.jar assets and data preserving hierarchy
        onProgress("Extracting Minecraft client assets & data...", 0.15f)
        ZipFile(clientJar).use { zip ->
            val total = zip.size()
            var count = 0
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                count++
                val name = entry.name
                if ((name.startsWith("assets/") || name.startsWith("data/")) && !entry.isDirectory) {
                    val outFile = File(targetDir, name)
                    outFile.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { inStream ->
                        FileOutputStream(outFile).use { outStream ->
                            inStream.copyTo(outStream)
                        }
                    }
                }
                if (count % 400 == 0) {
                    val pct = 0.15f + 0.45f * (count.toFloat() / total.coerceAtLeast(1))
                    onProgress("Extracting client assets ($count / $total)...", pct)
                }
            }
        }

        // 3. Rebuild aggregated tables
        onProgress("Aggregating block tags and worldgen tables...", 0.65f)
        rebuildAggregatedResources(targetDir) { step, pct ->
            onProgress(step, 0.65f + 0.25f * pct)
        }

        // 4. Save copy of client.jar
        val destJar = File(targetDir, "client.jar")
        if (!destJar.exists() || destJar.length() != clientJar.length()) {
            try {
                clientJar.copyTo(destJar, overwrite = true)
            } catch (ignored: Exception) {}
        }

        // 5. Finalize metadata markers
        onProgress("Finalizing metadata markers...", 0.95f)
        File(targetDir, "android-downloads-v2.json").writeText("{\"schema\":2}", Charsets.UTF_8)
        File(targetDir, "audio-complete.json").writeText("{}", Charsets.UTF_8)

        Logger.info("HorizonManager", "Completed preparation of Horizon resources in ${targetDir.absolutePath}")
    }

    private fun rebuildAggregatedResources(root: File, onStep: (String, Float) -> Unit) {
        val totalSteps = WORLDGEN_TABLES.size + ROOT_TAG_TABLES.size + 1
        var current = 0

        // Root tables (block-tags, damage-tags, damage-types)
        for ((name, source) in ROOT_TAG_TABLES) {
            current++
            onStep("Building $name...", current.toFloat() / totalSteps)
            aggregate(root, source, "$name.json")
        }

        // Worldgen tables
        for ((name, source) in WORLDGEN_TABLES) {
            current++
            onStep("Building worldgen/$name...", current.toFloat() / totalSteps)
            aggregate(root, source, "worldgen/$name.json")
        }

        // Copy structure NBTs
        current++
        onStep("Copying structure templates...", current.toFloat() / totalSteps)
        val structureBase = File(root, "data/minecraft/structure")
        if (structureBase.exists() && structureBase.isDirectory) {
            val destBase = File(root, "worldgen/structure/minecraft")
            val nbtFiles = mutableListOf<File>()
            walkFiles(structureBase, nbtFiles)
            for (file in nbtFiles) {
                if (file.name.endsWith(".nbt")) {
                    val rel = file.relativeTo(structureBase).path
                    val dest = File(destBase, rel)
                    dest.parentFile?.mkdirs()
                    try {
                        file.copyTo(dest, overwrite = true)
                    } catch (e: Exception) {
                        Logger.warning("HorizonManager", "Could not copy NBT $file: ${e.message}")
                    }
                }
            }
        }
    }

    private fun aggregate(root: File, source: String, targetRelPath: String) {
        val base = File(root, "data/minecraft/$source")
        val targetFile = File(root, targetRelPath)
        targetFile.parentFile?.mkdirs()

        if (!base.exists() || !base.isDirectory) {
            if (!targetFile.exists()) {
                targetFile.writeText("{}", Charsets.UTF_8)
            }
            return
        }

        val files = mutableListOf<File>()
        walkFiles(base, files)
        files.sortBy { it.absolutePath }

        val map = JSONObject()
        for (file in files) {
            if (!file.name.endsWith(".json")) continue
            val rel = file.relativeTo(base).path.removeSuffix(".json").replace('\\', '/')
            val key = "minecraft:$rel"
            try {
                // Upstream Horizon (json_resources in horizon-prepare) expects Map<String, String>
                // where each value is the raw JSON text string, not a nested JSON object/array.
                val content = file.readText(Charsets.UTF_8).trim()
                map.put(key, content)
            } catch (e: Exception) {
                Logger.warning("HorizonManager", "Failed to aggregate $file: ${e.message}")
            }
        }
        targetFile.writeText(map.toString(), Charsets.UTF_8)
    }

    /**
     * Repairs previously generated Horizon resource bundles (block-tags.json, damage-tags.json,
     * damage-types.json, and worldgen json bundles) whose values were serialized as nested JSON objects/arrays
     * instead of raw JSON text strings expected by horizon-world (avoids "invalid block tag text").
     */
    private fun repairStringResourceBundles(targetDir: File) {
        val candidates = mutableListOf<File>()
        ROOT_TAG_TABLES.forEach { (name, _) -> candidates.add(File(targetDir, "$name.json")) }
        WORLDGEN_TABLES.forEach { (name, _) -> candidates.add(File(targetDir, "worldgen/$name.json")) }
        for (file in candidates) {
            if (!file.isFile || file.length() <= 2L) continue
            runCatching {
                val raw = file.readText(Charsets.UTF_8)
                val obj = JSONObject(raw)
                var modified = false
                val fixed = JSONObject()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.get(k)
                    if (v is String) {
                        fixed.put(k, v)
                    } else {
                        fixed.put(k, v.toString())
                        modified = true
                    }
                }
                if (modified) {
                    file.writeText(fixed.toString(), Charsets.UTF_8)
                    Logger.info("HorizonManager", "Repaired string-map format in ${file.name}")
                }
            }.onFailure { e ->
                Logger.warning("HorizonManager", "Could not repair ${file.name}: ${e.message}")
            }
        }
    }

    private fun walkFiles(dir: File, list: MutableList<File>) {
        dir.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                walkFiles(file, list)
            } else {
                list.add(file)
            }
        }
    }

    fun recheckFiles(context: Context, versionId: String = getSelectedEditionId(context)) {
        setupHorizon(context, versionId)
    }

    fun setupHorizon(context: Context, versionId: String = getSelectedEditionId(context)) {
        if (setupJob?.isActive == true) return
        val release = getRelease(versionId)
        setSelectedEditionId(context, release.id)
        _activeSetupVersion.value = release.id

        setupJob = CoroutineScope(Dispatchers.IO).launch {
            try {
                _installState.value = InstallState.Preparing
                prepareEngineData(context)

                // 1. Ensure Rust Engine Native Binary (libhorizon_android.so) exists for this edition
                val nativeLibDir = File(context.filesDir, "app_data/lib")
                nativeLibDir.mkdirs()
                val isolatedSoFile = getEngineSoFile(context, release.id)
                isolatedSoFile.parentFile?.mkdirs()

                if (!isolatedSoFile.exists() || isolatedSoFile.length() < 1_000_000L) {
                    val sysSo = File(context.applicationInfo.nativeLibraryDir, "libhorizon_android.so")
                    val legacySo = File(nativeLibDir, "libhorizon_android.so")
                    if (release.bundledEngineSupported && sysSo.exists() && sysSo.length() > 1_000_000L) {
                        sysSo.copyTo(isolatedSoFile, overwrite = true)
                        Logger.info("HorizonManager", "Copied bundled libhorizon_android.so for ${release.id} (${sysSo.length()} bytes)")
                    } else if (release.bundledEngineSupported && legacySo.exists() && legacySo.length() > 1_000_000L) {
                        legacySo.copyTo(isolatedSoFile, overwrite = true)
                    } else if (!release.engineSoUrl.isNullOrBlank()) {
                        _installState.value = InstallState.Downloading(
                            currentBytes = 0,
                            totalBytes = 35_000_000L,
                            currentItem = "Downloading ${release.displayName} Engine...",
                            percent = 0.05f
                        )
                        val tempSo = File(isolatedSoFile.parentFile, "libhorizon_android.so.tmp")
                        runCatching {
                            var dlBytes = 0L
                            downloadFileWithProgress(release.engineSoUrl, tempSo) { chunk ->
                                dlBytes += chunk
                                _installState.value = InstallState.Downloading(
                                    currentBytes = dlBytes,
                                    totalBytes = 35_000_000L,
                                    currentItem = "${release.displayName} Engine",
                                    percent = (dlBytes.toFloat() / 35_000_000f).coerceIn(0f, 1f)
                                )
                            }
                            if (tempSo.exists() && tempSo.length() > 1_000_000L) {
                                tempSo.renameTo(isolatedSoFile)
                            }
                        }.onFailure {
                            tempSo.delete()
                        }
                    }
                }

                val targetDir = getHorizonClientDir(context, release.id)
                val stage = File(context.filesDir, ".local/horizon-client/stage-${release.id}")
                if (stage.exists()) stage.deleteRecursively()
                stage.mkdirs()

                // Check if local client jar already exists for this edition
                val localJar = findLocalClientJar(context, release.id)
                val clientJar = if (localJar != null && localJar.exists()) {
                    Logger.info("HorizonManager", "Found local client jar for ${release.id} at ${localJar.absolutePath}, skipping download")
                    localJar
                } else {
                    // Download official Minecraft client jar for this edition
                    _installState.value = InstallState.Downloading(
                        currentBytes = 0,
                        totalBytes = 35_000_000L,
                        currentItem = "Resolving Minecraft ${release.vanillaVersion}...",
                        percent = 0.05f
                    )

                    val manifestJson = JSONObject(fetchString(VERSION_MANIFEST_URL))
                    val versions = manifestJson.getJSONArray("versions")
                    var versionMetaUrl: String? = null
                    for (i in 0 until versions.length()) {
                        val v = versions.getJSONObject(i)
                        val id = v.getString("id")
                        if (id == release.vanillaVersion || id.startsWith("${release.vanillaVersion}.")) {
                            versionMetaUrl = v.getString("url")
                            if (id == release.vanillaVersion) break
                        }
                    }
                    if (versionMetaUrl == null) {
                        for (i in 0 until versions.length()) {
                            val v = versions.getJSONObject(i)
                            if (v.getString("type") == "release") {
                                versionMetaUrl = v.getString("url")
                                break
                            }
                        }
                    }
                    if (versionMetaUrl == null) {
                        throw IllegalStateException("Failed to resolve official Minecraft ${release.vanillaVersion} metadata URL")
                    }

                    val versionMetaJson = JSONObject(fetchString(versionMetaUrl))
                    val downloads = versionMetaJson.getJSONObject("downloads")
                    val clientObj = downloads.getJSONObject("client")
                    val clientUrl = clientObj.getString("url")
                    val clientSize = clientObj.getLong("size")

                    val downloadedJar = File(stage, "client.jar")
                    var downloadedBytes = 0L

                    downloadFileWithProgress(clientUrl, downloadedJar) { chunk ->
                        downloadedBytes += chunk
                        val safeBytes = if (clientSize > 0) downloadedBytes.coerceAtMost(clientSize) else downloadedBytes
                        val pct = if (clientSize > 0) (safeBytes.toFloat() / clientSize.toFloat()).coerceIn(0f, 1f) else 0f
                        _installState.value = InstallState.Downloading(
                            currentBytes = safeBytes,
                            totalBytes = clientSize,
                            currentItem = "Minecraft ${release.vanillaVersion} client.jar",
                            percent = pct
                        )
                    }
                    downloadedJar
                }

                // Configuring / Preparing resources
                _installState.value = InstallState.Configuring("Extracting textures and models (${release.id})...", 0.05f)
                prepareResourcesFromJar(context, clientJar, stage) { step, pct ->
                    _installState.value = InstallState.Configuring(
                        currentStep = step,
                        percent = pct.coerceIn(0f, 1f)
                    )
                }

                // Finalizing
                _installState.value = InstallState.Finalizing
                if (targetDir.exists()) targetDir.deleteRecursively()
                stage.renameTo(targetDir)

                Logger.info("HorizonManager", "Setup for ${release.id} completed at ${targetDir.absolutePath}")
                _installState.value = InstallState.Success

            } catch (e: Exception) {
                Logger.error("HorizonManager", "Setup failed for ${release.id}: ${e.message}", e)
                _installState.value = InstallState.Failed(e.message ?: "Unknown setup error")
            } finally {
                _activeSetupVersion.value = null
            }
        }
    }

    fun ensureAssetsAndTouch(context: Context) {
        try {
            val root = getHorizonClientDir(context)
            root.mkdirs()

            // 1. Ensure Title Background Panorama faces exist (panorama_0.png .. panorama_5.png) with official Mojang textures
            val panoDir = File(root, "assets/minecraft/textures/gui/title/background")
            panoDir.mkdirs()
            val resPanoDir = File(context.filesDir, "resources/assets/minecraft/textures/gui/title/background")
            resPanoDir.mkdirs()

            for (i in 0..5) {
                val f1 = File(panoDir, "panorama_$i.png")
                val f2 = File(resPanoDir, "panorama_$i.png")
                val needUpdate1 = !f1.exists() || f1.length() < 20_000L
                val needUpdate2 = !f2.exists() || f2.length() < 20_000L

                if (needUpdate1) {
                    try {
                        context.assets.open("panorama/panorama_$i.png").use { input ->
                            FileOutputStream(f1).use { out -> input.copyTo(out) }
                        }
                    } catch (e: Throwable) {
                        Logger.warning("HorizonManager", "Could not copy panorama_$i: ${e.message}")
                    }
                }
                if (needUpdate2) {
                    try {
                        if (f1.exists() && f1.length() >= 20_000L) {
                            f1.copyTo(f2, overwrite = true)
                        } else {
                            context.assets.open("panorama/panorama_$i.png").use { input ->
                                FileOutputStream(f2).use { out -> input.copyTo(out) }
                            }
                        }
                    } catch (_: Throwable) {}
                }
            }

            // Also copy panorama_overlay.png
            val ov1 = File(panoDir, "panorama_overlay.png")
            val ov2 = File(resPanoDir, "panorama_overlay.png")
            if (!ov1.exists() || ov1.length() < 10L) {
                runCatching { context.assets.open("panorama/panorama_overlay.png").use { it.copyTo(FileOutputStream(ov1)) } }
            }
            if (!ov2.exists() || ov2.length() < 10L) {
                runCatching { context.assets.open("panorama/panorama_overlay.png").use { it.copyTo(FileOutputStream(ov2)) } }
            }

            // 2. Ensure official horizon-resources.json exists with valid data hashes
            val resourcesJson = File(root, "horizon-resources.json")
            val resResourcesJson = File(context.filesDir, "resources/horizon-resources.json")
            try {
                val fullRes = context.assets.open("horizon/horizon-resources.json").use { it.reader().readText() }
                if (!resourcesJson.exists() || !resourcesJson.readText().contains("client_sha256")) {
                    resourcesJson.writeText(fullRes, Charsets.UTF_8)
                }
                if (!resResourcesJson.exists() || !resResourcesJson.readText().contains("client_sha256")) {
                    resResourcesJson.parentFile?.mkdirs()
                    resResourcesJson.writeText(fullRes, Charsets.UTF_8)
                }
            } catch (e: Throwable) {
                Logger.warning("HorizonManager", "Could not copy horizon-resources.json: ${e.message}")
            }

            // 3. Deploy all 60 official Bedrock touch controls textures (dismount, dpad, attack, jump, etc.)
            val bedrockTarget = File(root, "assets/minecraft/textures/gui/bedrock")
            val resBedrockTarget = File(context.filesDir, "resources/assets/minecraft/textures/gui/bedrock")
            bedrockTarget.mkdirs()
            resBedrockTarget.mkdirs()
            try {
                copyAssetFolder(context, "horizon/bedrock", bedrockTarget)
                copyAssetFolder(context, "horizon/bedrock", resBedrockTarget)
            } catch (e: Throwable) {
                Logger.warning("HorizonManager", "Could not copy Bedrock touch assets: ${e.message}")
            }

            // Copy Cubiq Edition title banner (edition.png)
            val edition1 = File(root, "assets/minecraft/textures/gui/title/edition.png")
            val edition2 = File(context.filesDir, "resources/assets/minecraft/textures/gui/title/edition.png")
            runCatching {
                if (!edition1.exists() || edition1.length() == 0L) {
                    edition1.parentFile?.mkdirs()
                    context.assets.open("horizon/cubiq_edition.png").use { input ->
                        java.io.FileOutputStream(edition1).use { out -> input.copyTo(out) }
                    }
                }
                if (!edition2.exists() || edition2.length() != edition1.length()) {
                    edition2.parentFile?.mkdirs()
                    edition1.copyTo(edition2, overwrite = true)
                }
            }

            // 4. Disable native Bedrock touch controls
            val parentDir = context.filesDir.parentFile
            val touchJsonFiles = mutableListOf(
                File(context.filesDir, "horizon-touch.json"),
                File(root, "horizon-touch.json")
            )
            if (parentDir != null && parentDir.exists()) {
                touchJsonFiles.add(File(parentDir, "horizon-touch.json"))
            }
            context.getExternalFilesDir(null)?.let { ext ->
                touchJsonFiles.add(File(ext, "horizon-touch.json"))
            }
            val disabledTouchConfig = JSONObject().apply {
                put("schema", 1)
                put("elements", org.json.JSONArray())
            }.toString()
            for (f in touchJsonFiles) {
                runCatching {
                    f.parentFile?.mkdirs()
                    f.writeText(disabledTouchConfig, Charsets.UTF_8)
                }
            }

            // 5. Ensure options.txt and horizon-graphics.txt are optimized for high-end mobile rendering
            ensureOptimizedGraphicsSettings(context, root)

            // 6. Ensure resources directory beside executable or root
            val resourcesDir = File(context.filesDir, "resources")
            if (!resourcesDir.exists()) {
                try {
                    java.nio.file.Files.createSymbolicLink(resourcesDir.toPath(), root.toPath())
                } catch (_: Throwable) {
                    try { root.copyRecursively(resourcesDir, overwrite = false) } catch (_: Throwable) {}
                }
            }

            // 7. Ensure Minecraft sound assets and sounds.json are mapped
            ensureSoundAssets(context, root)
        } catch (e: Throwable) {
            Logger.warning("HorizonManager", "ensureAssetsAndTouch failed: ${e.message}")
        }
    }

    fun ensureOptimizedGraphicsSettings(context: Context, root: File) {
        if (!File(root, RESET_MARKER_V132).exists()) {
            resetEngineConfig(context, root)
        }

        // Only fill missing essential options.txt keys; never clamp/downgrade Horizon's own fast defaults.
        val optionsFiles = listOf(File(context.filesDir, "options.txt"), File(root, "options.txt"))
        for (optFile in optionsFiles) {
            runCatching {
                var content = if (optFile.exists()) optFile.readText() else ""
                val defaults = mapOf(
                    "guiScale:" to "guiScale:3",
                    "maxFps:" to "maxFps:${defaultFrameRate(context)}",
                )
                var changed = !optFile.exists()
                for ((prefix, fullLine) in defaults) {
                    if (!content.contains(prefix)) {
                        content = "$content\n$fullLine\n"
                        changed = true
                    }
                }
                if (changed) {
                    optFile.parentFile?.mkdirs()
                    optFile.writeText(content.trim() + "\n", Charsets.UTF_8)
                }
            }
        }

        // Let libhorizon_android.so generate horizon-graphics.txt with its own fast upstream defaults
        // (native Vulkan first, proper chunk update & upload budgets, no forced ANGLE/GL downgrade).

        val extrasFiles = listOf(File(context.filesDir, "horizon-extras.txt"), File(root, "horizon-extras.txt"))
        val extrasContent = """
fullbright:false
dynamicLights:false
zoom:false
zoomKey:key.keyboard.z
zoomLevel:4
zoomSmooth:true
zoomSensitivity:true
fps:true
fpsCorner:top_left
fpsLows:false
keystrokes:false
keystrokesCorner:top_left
keystrokesCps:true
movedToMods:fps_overlay,keystrokes,zoom,minimap
minimap:false
minimapCorner:top_right
minimapSize:96
minimapShape:square
minimapZoom:1
minimapRotate:false
autoReconnect:false
ownNameTag:false
mouseTweaks:false
mouseTweaksWheel:true
sort:false
sortKey:key.keyboard.unknown
noAi:false
agentControl:false
discordPresence:true
        """.trimIndent()
        for (ef in extrasFiles) {
            runCatching {
                if (!ef.exists()) {
                    ef.parentFile?.mkdirs()
                    ef.writeText(extrasContent, Charsets.UTF_8)
                }
            }
        }
    }

    private fun ensureSoundAssets(context: Context, root: File) {
        try {
            val mcAssetsDirs = listOf(
                File(root, "assets/minecraft"),
                File(context.filesDir, "resources/assets/minecraft")
            )

            val searchDirs = buildList {
                add(File(com.movtery.zalithlauncher.game.path.GamePathManager.currentPath.value, "assets"))
                add(File(com.movtery.zalithlauncher.path.PathManager.DIR_FILES_EXTERNAL, "assets"))
                add(File(com.movtery.zalithlauncher.path.PathManager.DIR_FILES_EXTERNAL, ".minecraft/assets"))
                add(File(context.getExternalFilesDir(null), ".minecraft/assets"))
                add(File(context.filesDir, ".minecraft/assets"))
            }.distinctBy { it.absolutePath }

            var foundIndex: File? = null
            var objectsDir: File? = null

            for (assetsBase in searchDirs) {
                if (assetsBase.exists() && assetsBase.isDirectory) {
                    val idxDir = File(assetsBase, "indexes")
                    val objDir = File(assetsBase, "objects")
                    if (idxDir.exists() && objDir.exists()) {
                        val indexes = idxDir.listFiles()
                        if (!indexes.isNullOrEmpty()) {
                            foundIndex = indexes.maxByOrNull { it.length() }
                            objectsDir = objDir
                            break
                        }
                    }
                }
            }

            if (foundIndex != null && objectsDir != null && foundIndex.exists()) {
                val indexJson = JSONObject(foundIndex.readText(Charsets.UTF_8))
                if (indexJson.has("objects")) {
                    val objects = indexJson.getJSONObject("objects")

                    fun copyAssetSafe(src: File, dst: File) {
                        if (!src.exists() || !src.isFile) return
                        val dstPath = dst.toPath()
                        if (java.nio.file.Files.isSymbolicLink(dstPath)) {
                            java.nio.file.Files.deleteIfExists(dstPath)
                        }
                        if (!dst.exists() || dst.length() != src.length()) {
                            dst.parentFile?.mkdirs()
                            src.copyTo(dst, overwrite = true)
                        }
                    }

                    val primaryAssetsDir = mcAssetsDirs.first()
                    val primarySoundsJson = File(primaryAssetsDir, "sounds.json")
                    val primarySoundsDir = File(primaryAssetsDir, "sounds")
                    primaryAssetsDir.mkdirs()
                    primarySoundsDir.mkdirs()

                    if (objects.has("minecraft/sounds.json")) {
                        val hash = objects.getJSONObject("minecraft/sounds.json").getString("hash")
                        val objFile = File(objectsDir, "${hash.substring(0, 2)}/$hash")
                        copyAssetSafe(objFile, primarySoundsJson)
                    }

                    val keys = objects.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key.startsWith("minecraft/sounds/")) {
                            val relSound = key.removePrefix("minecraft/sounds/")
                            val targetSound = File(primarySoundsDir, relSound)
                            val hash = objects.getJSONObject(key).getString("hash")
                            val objFile = File(objectsDir, "${hash.substring(0, 2)}/$hash")
                            copyAssetSafe(objFile, targetSound)
                        }
                    }

                    // Also mirror sounds.json & sounds/ into resources/assets/minecraft/ if needed
                    val resAssetsDir = mcAssetsDirs[1]
                    if (primarySoundsJson.exists()) {
                        copyAssetSafe(primarySoundsJson, File(resAssetsDir, "sounds.json"))
                    }
                    Logger.info("HorizonManager", "Mapped sound assets from ${foundIndex.name}")
                }
            }
        } catch (e: Throwable) {
            Logger.warning("HorizonManager", "ensureSoundAssets: ${e.message}")
        }
    }

    fun syncHorizonPaths(context: Context) {
        try {
            val filesDir = context.filesDir
            val parentDir = filesDir.parentFile
            if (parentDir != null && parentDir.exists()) {
                val parentLocal = File(parentDir, ".local")
                val filesLocal = File(filesDir, ".local")
                if (filesLocal.exists() && !parentLocal.exists()) {
                    try {
                        java.nio.file.Files.createSymbolicLink(parentLocal.toPath(), filesLocal.toPath())
                    } catch (ignored: Throwable) {
                        try { filesLocal.copyRecursively(parentLocal, overwrite = false) } catch (ignored2: Throwable) {}
                    }
                }
                val parentLauncher = File(parentDir, "android-launcher.json")
                val filesLauncher = File(filesDir, "android-launcher.json")
                if (filesLauncher.exists()) {
                    try { filesLauncher.copyTo(parentLauncher, overwrite = true) } catch (ignored: Throwable) {}
                }
                val parentTouch = File(parentDir, "horizon-touch.json")
                val filesTouch = File(filesDir, "horizon-touch.json")
                if (filesTouch.exists()) {
                    try { filesTouch.copyTo(parentTouch, overwrite = true) } catch (ignored: Throwable) {}
                }
            }
        } catch (e: Throwable) {
            Logger.warning("HorizonManager", "syncHorizonPaths failed: ${e.message}")
        }
    }

    @Volatile private var launchingHorizon = false
    private val _launchInProgress = MutableStateFlow(false)
    val launchInProgress = _launchInProgress.asStateFlow()

    fun launchHorizon(context: Context, versionId: String = getSelectedEditionId(context)) {
        if (launchingHorizon) return
        val release = getRelease(versionId)
        setSelectedEditionId(context, release.id)
        val appContext = context.applicationContext

        // Clean Cubiq-branded Starling v0.9.4 engine for 26.3: skip Starling's launcher UI and pass Cubiq account.
        if (release.id == VANILLA_VERSION) {
            runCatching {
                File(appContext.filesDir, "launcher-open").delete()
                File(appContext.filesDir, "launcher-play").writeText("")
            }
            val account = runCatching { AccountsManager.getCurrentAccount() }.getOrNull()
            val accountType = when {
                account?.isMicrosoftAccount() == true -> "microsoft"
                account?.isAuthServerAccount() == true -> "ely"
                else -> "offline"
            }
            val starlingIntent = Intent(appContext, io.github.juanluci.starling.GameActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("EXTRA_CUBIQ_PLAYER_NAME", account?.username?.takeIf { it.isNotBlank() } ?: "Steve")
                putExtra("EXTRA_CUBIQ_PLAYER_UUID", account?.profileId.orEmpty())
                putExtra("EXTRA_CUBIQ_ACCESS_TOKEN", account?.accessToken.orEmpty())
                putExtra("EXTRA_CUBIQ_ACCOUNT_TYPE", accountType)
            }
            appContext.startActivity(starlingIntent)
            Logger.info("HorizonManager", "Launched Cubiq Rust Engine (26.3) directly for ${account?.username ?: "Steve"}")
            return
        }

        val isMainThread = android.os.Looper.myLooper() == android.os.Looper.getMainLooper()
        if (isMainThread) {
            launchingHorizon = true
            _launchInProgress.value = true
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    prepareLaunchFilesSync(appContext, release.id)
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        startHorizonActivity(appContext, release.id)
                    }
                } finally {
                    launchingHorizon = false
                    _launchInProgress.value = false
                }
            }
        } else {
            launchingHorizon = true
            _launchInProgress.value = true
            try {
                prepareLaunchFilesSync(appContext, release.id)
                startHorizonActivity(appContext, release.id)
            } finally {
                launchingHorizon = false
                _launchInProgress.value = false
            }
        }
    }

    private fun ensureBundledPanorama(context: Context, targetDir: File) {
        val bgDir = File(targetDir, "assets/minecraft/textures/gui/title/background")
        bgDir.mkdirs()
        for (i in 0..5) {
            val name = "panorama_$i.png"
            val dst = File(bgDir, name)
            if (dst.isFile && dst.length() > 1024L) continue
            runCatching {
                context.assets.open("panorama/$name").use { input ->
                    FileOutputStream(dst).use { out -> input.copyTo(out) }
                }
            }
        }
    }

    private fun prepareLaunchFilesSync(context: Context, versionId: String = getSelectedEditionId(context)) {
        prepareEngineData(context)

        val targetDir = getHorizonClientDir(context, versionId)
        if (targetDir.exists()) {
            // Never overwrite 26.4.1 resources with 26.3's engine-data.zip tables.
            if (versionId == VANILLA_VERSION) {
                unpackEngineData(context, targetDir)
            }
            repairStringResourceBundles(targetDir)
            ensureBundledPanorama(context, targetDir)
        }
        // If not completely installed, but local jar is available, auto-prepare immediately!
        if (!isInstalled(context, versionId)) {
            val localJar = findLocalClientJar(context, versionId)
            if (localJar != null) {
                Logger.info("HorizonManager", "Auto-preparing Horizon $versionId resources from ${localJar.absolutePath}")
                prepareResourcesFromJar(context, localJar, targetDir) { step, _ ->
                    Logger.info("HorizonManager", "Preparation ($versionId): $step")
                }
            }
        }

        // NativeActivity and JNI must resolve the same library and share one input queue.
        val bundledSo = File(context.applicationInfo.nativeLibraryDir, "libhorizon_android.so")
        if (!getRelease(versionId).bundledEngineSupported || !bundledSo.isFile) runCatching {
            val isolatedSo = getEngineSoFile(context, versionId)
            if (isolatedSo.isFile && isolatedSo.length() > 1_000_000L) {
                val activeSo = File(context.filesDir, "app_data/lib/libhorizon_android.so")
                activeSo.parentFile?.mkdirs()
                if (!activeSo.exists() || activeSo.length() != isolatedSo.length()) {
                    isolatedSo.copyTo(activeSo, overwrite = true)
                }
            }
        }

        ensureAssetsAndTouch(context)
        syncHorizonPaths(context)

        // Ensure default control presets are unpacked before HorizonActivity (:horizon) starts
        runCatching {
            val dir = com.movtery.zalithlauncher.path.PathManager.DIR_CONTROL_LAYOUTS
            if (!dir.exists()) dir.mkdirs()
            listOf("zalith_1_layout.json", "zalith_2_layout.json", "pocket_edition_layout.json").forEach { preset ->
                val f = File(dir, preset)
                if (!f.exists() || f.length() == 0L) {
                    context.assets.open(preset).use { input ->
                        FileOutputStream(f).use { output -> input.copyTo(output) }
                    }
                }
            }
        }

        // 1. Synchronize Account Details from Cubiq
        try {
            val account = AccountsManager.getCurrentAccount()
            val playerName = account?.username?.takeIf { it.isNotBlank() } ?: "Steve"

            val launcherJson = File(context.filesDir, "android-launcher.json")
            val json = if (launcherJson.exists()) {
                try {
                    JSONObject(launcherJson.readText())
                } catch (e: Exception) {
                    JSONObject()
                }
            } else {
                JSONObject()
            }
            json.put("name", playerName)
            if (!json.has("profile")) json.put("profile", 0)
            if (!json.has("renderer")) {
                val configuredApi = readConfiguredGraphicsApi(context)
                json.put("renderer", if (configuredApi == "vulkan") "vulkan" else "open-gl")
            }
            if (!json.has("orientation")) json.put("orientation", "landscape")
            if (!json.has("input_host")) json.put("input_host", "auto")
            if (!json.has("keypad_controls")) json.put("keypad_controls", false)
            if (!json.has("record_performance")) json.put("record_performance", false)
            val workers = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
            val memInfo = android.app.ActivityManager.MemoryInfo()
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            am?.getMemoryInfo(memInfo)
            val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
            val cacheBudgetMib = if (totalRamGb >= 7.5) 512 else 256
            json.put("worker_limit", workers)
            json.put("cache_budget_mib", cacheBudgetMib)
            if (account != null && !account.accessToken.isNullOrBlank() && account.accessToken != "0" && !account.xUid.isNullOrBlank()) {
                val sessionsDir = File(targetDir, "sessions")
                sessionsDir.mkdirs()
                val sessionFile = File(sessionsDir, "session-${System.currentTimeMillis()}.json")
                val sessionObj = JSONObject().apply {
                    put("name", account.username)
                    put("uuid", account.profileId)
                    put("access_token", account.accessToken)
                    put("user_type", "msa")
                    put("xuid", account.xUid)
                }
                sessionFile.writeText(sessionObj.toString())
                json.put("session_file", sessionFile.absolutePath)
            } else {
                json.remove("session_file")
            }

            launcherJson.writeText(json.toString())
            val parentDir = context.filesDir.parentFile
            if (parentDir != null && parentDir.exists()) {
                try {
                    File(parentDir, "android-launcher.json").writeText(json.toString())
                } catch (_: Throwable) {}
            }
            try {
                File(targetDir, "android-launcher.json").writeText(json.toString())
            } catch (_: Throwable) {}

            // 2. Sync chosen Skin & Cape into Horizon's horizon-appearance.json (schema 1)
            writeHorizonAppearanceJson(context, targetDir, account)

            // 3. Ensure Cubiq Edition title banner overrides Volt+ Edition
            runCatching {
                val editionTarget = File(targetDir, "assets/minecraft/textures/gui/title/edition.png")
                if (!editionTarget.exists() || editionTarget.length() == 0L) {
                    editionTarget.parentFile?.mkdirs()
                    context.assets.open("horizon/cubiq_edition.png").use { input ->
                        editionTarget.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        } catch (e: Exception) {
            Logger.error("HorizonManager", "Failed to sync account: ${e.message}")
        }

        syncLaunchConfigFiles(context)
        ensureSoundAssets(context, targetDir)
        applyLaunchPerformanceSettings(context, targetDir)
        syncFpsOverlay(
            context,
            com.movtery.zalithlauncher.setting.AllSettings.showFPS.state
        )

        val selectedRenderer = if (versionId == "26.4.1") "vulkan" else readConfiguredGraphicsApi(context)
        // Deploy ANGLE only when explicitly using OpenGL ES fallback on 26.3; 26.4.1 uses native Vulkan.
        if (selectedRenderer == "gl") {
            setupAngleNativeLibs(context)
        }

        // Clear any stale android-error.txt before launch
        clearErrorFiles(context)

        // Ensure libvulkan.so.1 symlinks exist on device
        ensureVulkanSymlinks(context)

        try {
            val nativeLibDir = File(context.filesDir, "app_data/lib")
            val existingLd = android.system.Os.getenv("LD_LIBRARY_PATH") ?: ""
            android.system.Os.setenv("LD_LIBRARY_PATH", "${nativeLibDir.absolutePath}:$existingLd", true)
            when (selectedRenderer) {
                "vulkan" -> {
                    android.system.Os.setenv("WGPU_BACKEND", "vulkan", true)
                    android.system.Os.unsetenv("WGPU_GL_FENCE_BEHAVIOR")
                }
                "gl" -> {
                    android.system.Os.setenv("WGPU_BACKEND", "gl", true)
                    android.system.Os.setenv("WGPU_GL_FENCE_BEHAVIOR", "ignore", true)
                }
                else -> {
                    android.system.Os.unsetenv("WGPU_BACKEND")
                    android.system.Os.unsetenv("WGPU_GL_FENCE_BEHAVIOR")
                }
            }
        } catch (_: Throwable) {}
    }


    fun syncLaunchConfigFiles(context: Context) {
        runCatching {
            val root = getHorizonClientDir(context)
            root.mkdirs()
            if (!File(root, RESET_MARKER_V132).exists()) {
                resetEngineConfig(context, root)
            }
            val filesDir = context.filesDir

            val optFiles = listOf(File(filesDir, "options.txt"), File(root, "options.txt"))
            val defaultFps = defaultFrameRate(context)
            val soundDefaults = mapOf(
                "guiScale:" to "guiScale:3",
                "maxFps:" to "maxFps:$defaultFps",
                "soundCategory_master:" to "soundCategory_master:1.0",
                "soundCategory_music:" to "soundCategory_music:0.8",
                "soundCategory_record:" to "soundCategory_record:1.0",
                "soundCategory_weather:" to "soundCategory_weather:0.8",
                "soundCategory_block:" to "soundCategory_block:1.0",
                "soundCategory_hostile:" to "soundCategory_hostile:1.0",
                "soundCategory_neutral:" to "soundCategory_neutral:1.0",
                "soundCategory_player:" to "soundCategory_player:1.0",
                "soundCategory_ambient:" to "soundCategory_ambient:1.0",
                "soundCategory_voice:" to "soundCategory_voice:1.0"
            )

            for (optFile in optFiles) {
                var text = if (optFile.exists()) optFile.readText(Charsets.UTF_8) else ""
                var changed = false
                for ((prefix, fullLine) in soundDefaults) {
                    if (!text.contains(prefix)) {
                        text = "${text.trimEnd()}\n$fullLine\n"
                        changed = true
                    }
                }
                if (changed || !optFile.exists()) {
                    optFile.parentFile?.mkdirs()
                    optFile.writeText(text.trim() + "\n", Charsets.UTF_8)
                }
            }
            // Do not pre-write a throttled horizon-graphics.txt: let Horizon generate its native fast defaults.
        }
    }

    fun setupAngleNativeLibs(context: Context) {
        runCatching {
            val nativeLibDir = File(context.filesDir, "app_data/lib")
            nativeLibDir.mkdirs()
            val sysLibDir = File(context.applicationInfo.nativeLibraryDir)

            val angleEgl = File(sysLibDir, "libEGL_angle.so")
            val angleGles = File(sysLibDir, "libGLESv2_angle.so")

            val targetEgl = File(nativeLibDir, "libEGL.so")
            val targetGles = File(nativeLibDir, "libGLESv2.so")

            if (angleEgl.exists() && (!targetEgl.exists() || targetEgl.length() != angleEgl.length())) {
                angleEgl.copyTo(targetEgl, overwrite = true)
            }
            if (angleGles.exists() && (!targetGles.exists() || targetGles.length() != angleGles.length())) {
                angleGles.copyTo(targetGles, overwrite = true)
            }
            // Do not copy libhorizon_android.so into app_data/lib: loading it from a different path than
            // applicationInfo.nativeLibraryDir causes Android's linker to load two instances with separate
            // static input queues (breaking all touch, cursor, mouse, and keyboard input).
            val staleHorizon = File(nativeLibDir, "libhorizon_android.so")
            if (staleHorizon.exists() && File(sysLibDir, "libhorizon_android.so").exists()) {
                runCatching { staleHorizon.delete() }
            }
            Logger.info("HorizonManager", "Configured ANGLE EGL/GLES native libraries in ${nativeLibDir.absolutePath}")
        }.onFailure { e ->
            Logger.warning("HorizonManager", "setupAngleNativeLibs failed: ${e.message}")
        }
    }

    /**
     * Writes Horizon's `horizon-appearance.json` (schema 1) into `gameHome` so the Rust engine
     * renders the user's selected Cubiq skin and cape in-world.
     */
    private fun writeHorizonAppearanceJson(
        context: Context,
        gameHome: File,
        account: com.movtery.zalithlauncher.game.account.Account?
    ) {
        runCatching {
            val appearanceDir = File(gameHome, "cubiq-appearance").apply { mkdirs() }
            val skinTarget = File(appearanceDir, "skin.png")
            val capeTarget = File(appearanceDir, "cape.png")

            var skinPath: String? = null
            var capePath: String? = null
            val isSlim = account?.let {
                it.skinModelType == com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType.ALEX
            } ?: com.movtery.zalithlauncher.ui.screens.content.CubiqStageWardrobeState.guestSlim

            // Resolve skin file (Account skin -> Guest 3D wardrobe bitmap)
            val srcSkinFile = account?.getSkinFile()?.takeIf { it.exists() && it.length() > 0L }
            val skinBmp = when {
                srcSkinFile != null -> android.graphics.BitmapFactory.decodeFile(srcSkinFile.absolutePath)
                else -> com.movtery.zalithlauncher.ui.screens.content.CubiqStageWardrobeState.guestSkinBitmap
            }
            if (skinBmp != null) {
                val validSkin = if ((skinBmp.width == 64 && (skinBmp.height == 64 || skinBmp.height == 32))) {
                    skinBmp
                } else {
                    android.graphics.Bitmap.createScaledBitmap(skinBmp, 64, 64, false)
                }
                java.io.FileOutputStream(skinTarget).use { out ->
                    validSkin.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                }
                if (validSkin !== skinBmp) validSkin.recycle()
                if (srcSkinFile != null) skinBmp.recycle()
                skinPath = skinTarget.absolutePath
            }

            // Resolve cape file (Account cape -> Guest 3D wardrobe cape bitmap) and ensure 64x32 PNG
            val srcCapeFile = account?.getCapeFile()?.takeIf { it.exists() && it.length() > 0L }
            val capeBmp = when {
                srcCapeFile != null -> android.graphics.BitmapFactory.decodeFile(srcCapeFile.absolutePath)
                else -> com.movtery.zalithlauncher.ui.screens.content.CubiqStageWardrobeState.guestCapeBitmap
            }
            if (capeBmp != null) {
                val frameBmp = if (capeBmp.width == 64 && capeBmp.height == 32) {
                    capeBmp
                } else if (capeBmp.width == 22 && capeBmp.height == 17) {
                    android.graphics.Bitmap.createScaledBitmap(capeBmp, 64, 32, false)
                } else if (capeBmp.height > capeBmp.width && capeBmp.width >= 22) {
                    val cropH = (capeBmp.width / 2).coerceAtLeast(17).coerceAtMost(capeBmp.height)
                    val cropped = android.graphics.Bitmap.createBitmap(capeBmp, 0, 0, capeBmp.width, cropH)
                    val scaled = if (cropped.width == 64 && cropped.height == 32) cropped
                    else android.graphics.Bitmap.createScaledBitmap(cropped, 64, 32, false).also { cropped.recycle() }
                    scaled
                } else {
                    android.graphics.Bitmap.createScaledBitmap(capeBmp, 64, 32, false)
                }
                java.io.FileOutputStream(capeTarget).use { out ->
                    frameBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                }
                if (frameBmp !== capeBmp) frameBmp.recycle()
                if (srcCapeFile != null) capeBmp.recycle()
                capePath = capeTarget.absolutePath
            }

            val obj = JSONObject().apply {
                put("schema", 1)
                if (skinPath != null) put("skin", skinPath) else put("skin", JSONObject.NULL)
                if (capePath != null) put("cape", capePath) else put("cape", JSONObject.NULL)
                put("slim", isSlim)
                put("hide_cape", false)
            }
            File(gameHome, "horizon-appearance.json").writeText(obj.toString())
            // Also mirror to filesDir in case game_home resolves there
            File(context.filesDir, "horizon-appearance.json").writeText(obj.toString())
        }.onFailure { e ->
            Logger.error("HorizonManager", "Failed to write horizon-appearance.json: ${e.message}")
        }
    }

    fun isVulkanSupportedOnDevice(context: Context): Boolean {
        return runCatching {
            val hasFeature = context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
            val hasLib = listOf(
                "/system/lib64/libvulkan.so",
                "/system/lib/libvulkan.so",
                "/vendor/lib64/libvulkan.so",
                "/vendor/lib/libvulkan.so"
            ).any { File(it).exists() }
            hasFeature || hasLib
        }.getOrDefault(false)
    }

    private fun ensureVulkanSymlinks(context: Context) {
        runCatching {
            val sysVulkan = listOf(
                "/system/lib64/libvulkan.so",
                "/system/lib/libvulkan.so",
                "/vendor/lib64/libvulkan.so",
                "/vendor/lib/libvulkan.so"
            ).firstOrNull { File(it).exists() }
            if (sysVulkan != null) {
                val nativeLibDir = File(context.filesDir, "app_data/lib")
                nativeLibDir.mkdirs()
                val target = File(nativeLibDir, "libvulkan.so.1")
                if (!target.exists()) {
                    runCatching {
                        java.nio.file.Files.createSymbolicLink(target.toPath(), File(sysVulkan).toPath())
                    }.onFailure {
                        // Fallback to direct copy if symlink fails (e.g. filesystem doesn't support it)
                        File(sysVulkan).copyTo(target, overwrite = true)
                    }
                }
            }
        }.onFailure { e ->
            Logger.warning("HorizonManager", "Could not create Vulkan loader symlink: ${e.message}")
        }
    }

    private fun readConfiguredGraphicsApi(context: Context): String {
        val gfxCandidates = listOf(
            File(getHorizonClientDir(context), "horizon-graphics.txt"),
            File(context.filesDir, "horizon-graphics.txt"),
        )
        for (gfx in gfxCandidates) {
            if (gfx.exists()) {
                val api = runCatching {
                    Regex("""(?m)^graphicsApi:\s*(\S+)""").find(gfx.readText())?.groupValues?.getOrNull(1)
                }.getOrNull()
                if (api == "gl" || api == "gles") return "gl"
                if (api == "vulkan") return "vulkan"
            }
        }
        return "auto"
    }

    private fun defaultFrameRate(context: Context): Int {
        if (!com.movtery.zalithlauncher.setting.AllSettings.automaticGameTuning.getValue()) return 260
        val profiler = com.movtery.zalithlauncher.utils.device.DeviceAutoProfiler
        return when ((profiler.lastProfile ?: profiler.analyze(context)).tier) {
            com.movtery.zalithlauncher.utils.device.DevicePerformanceTier.LOW_END -> 30
            com.movtery.zalithlauncher.utils.device.DevicePerformanceTier.MID_RANGE -> 60
            com.movtery.zalithlauncher.utils.device.DevicePerformanceTier.HIGH_END -> 120
        }
    }

    private fun applyLaunchPerformanceSettings(context: Context, root: File) {
        val configFile = File(context.filesDir, "android-launcher.json")
        val config = if (configFile.exists()) {
            runCatching { JSONObject(configFile.readText()) }.getOrElse { JSONObject() }
        } else {
            JSONObject()
        }
        val automatic = com.movtery.zalithlauncher.setting.AllSettings.automaticGameTuning.getValue()
        val profiler = com.movtery.zalithlauncher.utils.device.DeviceAutoProfiler
        val tier = (profiler.lastProfile ?: profiler.analyze(context)).tier
        val batteryMode = config.optBoolean("battery_perf_mode", automatic &&
            tier == com.movtery.zalithlauncher.utils.device.DevicePerformanceTier.LOW_END)
        val uncapped = !batteryMode && (
            config.optBoolean("max_fps_mode", !automatic ||
                tier == com.movtery.zalithlauncher.utils.device.DevicePerformanceTier.HIGH_END) ||
                config.optBoolean("super_perf_mode", false)
            )
        val maxFps = if (uncapped) 260 else 60
        val presentMode = if (uncapped) "immediate" else "fifo"

        if (listOf("battery_perf_mode", "max_fps_mode", "super_perf_mode").any(config::has)) {
            listOf(File(context.filesDir, "options.txt"), File(root, "options.txt")).forEach {
                upsertTextSetting(it, "maxFps", maxFps.toString())
            }
            listOf(File(context.filesDir, "horizon-graphics.txt"), File(root, "horizon-graphics.txt")).forEach {
                if (it.exists()) {
                    upsertTextSetting(it, "presentMode", presentMode)
                    upsertTextSetting(it, "batteryMode", batteryMode.toString())
                }
            }
        }
    }

    fun syncResolutionScale(context: Context, resolutionPct: Int) {
        val scale = resolutionPct.coerceIn(25, 200)
        val root = getHorizonClientDir(context)
        listOf(File(context.filesDir, "horizon-graphics.txt"), File(root, "horizon-graphics.txt")).forEach {
            if (it.exists()) {
                upsertTextSetting(it, "resolutionScale", scale.toString())
            }
        }
        listOf(File(context.filesDir, "android-launcher.json"), File(root, "android-launcher.json")).forEach { file ->
            runCatching {
                val json = if (file.exists()) JSONObject(file.readText()) else JSONObject()
                if (json.optInt("render_scale", -1) != scale) {
                    json.put("render_scale", scale)
                    file.parentFile?.mkdirs()
                    file.writeText(json.toString(2), Charsets.UTF_8)
                }
            }.onFailure { error ->
                Logger.warning("HorizonManager", "Could not sync resolution scale in ${file.name}: ${error.message}")
            }
        }
    }

    private fun upsertTextSetting(file: File, key: String, value: String) {
        runCatching {
            val text = if (file.exists()) file.readText(Charsets.UTF_8) else ""
            val pattern = Regex("""(?m)^${Regex.escape(key)}:.*$""")
            val updated = if (pattern.containsMatchIn(text)) {
                pattern.replace(text, "$key:$value")
            } else {
                "${text.trimEnd()}\n$key:$value\n"
            }
            if (updated != text) {
                file.parentFile?.mkdirs()
                file.writeText(updated.trimStart('\n'), Charsets.UTF_8)
            }
        }.onFailure { error ->
            Logger.warning("HorizonManager", "Could not update $key in ${file.name}: ${error.message}")
        }
    }

    private fun startHorizonActivity(context: Context, versionId: String = getSelectedEditionId(context)) {
        if (!isInstalled(context, versionId)) {
            setupHorizon(context, versionId)
            return
        }

        val controlName = com.movtery.zalithlauncher.setting.AllSettings.controlLayout.getValue()
        val layoutFile = java.io.File(com.movtery.zalithlauncher.path.PathManager.DIR_CONTROL_LAYOUTS, controlName)
        val alpha = (com.movtery.zalithlauncher.setting.AllSettings.controlsOpacity.getValue().toFloat() / 100f).coerceIn(0.1f, 1f)

        val intent = Intent(context, HorizonActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_DIRECT_LAUNCH", true)
            putExtra("EXTRA_HORIZON_VERSION", versionId)
            putExtra("EXTRA_HORIZON_CLIENT_DIR", getHorizonClientDir(context, versionId).absolutePath)
            putExtra("EXTRA_CONTROL_LAYOUT_PATH", layoutFile.absolutePath)
            putExtra("EXTRA_CONTROL_LAYOUT_NAME", controlName)
            putExtra("EXTRA_CONTROLS_ALPHA", alpha)
        }
        context.startActivity(intent)
        Logger.info("HorizonManager", "Launched HorizonActivity ($versionId) with layout ${layoutFile.name}")
    }

    private fun errorFileCandidates(context: Context): List<File> {
        val root = getHorizonClientDir(context)
        val parent = context.filesDir.parentFile
        return buildList {
            add(File(context.filesDir, "android-error.txt"))
            add(File(root, "android-error.txt"))
            if (parent != null) add(File(parent, "android-error.txt"))
        }
    }

    private fun clearErrorFiles(context: Context) {
        for (f in errorFileCandidates(context)) {
            runCatching { if (f.exists()) f.delete() }
        }
    }

    /**
     * Reads and clears the latest native error written by libhorizon_android.so (if any)
     * so the launcher can surface crashes instead of silently returning to the menu.
     */
    fun consumeLastError(context: Context): String? {
        for (f in errorFileCandidates(context)) {
            val text = runCatching {
                if (f.exists() && f.isFile && f.length() > 0L) f.readText(Charsets.UTF_8).trim() else null
            }.getOrNull()
            if (!text.isNullOrBlank()) {
                clearErrorFiles(context)
                if (text.contains("Vulkan", ignoreCase = true) ||
                    text.contains("graphics driver", ignoreCase = true) ||
                    text.contains("graphics surface", ignoreCase = true) ||
                    text.contains("EGL", ignoreCase = true)
                ) {
                    forceGraphicsApiToOpenGl(context)
                }
                return text
            }
        }
        return null
    }

    fun forceGraphicsApiToOpenGl(context: Context) {
        runCatching {
            val root = getHorizonClientDir(context)
            listOf(File(context.filesDir, "horizon-graphics.txt"), File(root, "horizon-graphics.txt")).forEach { gf ->
                upsertTextSetting(gf, "graphicsApi", "gl")
            }
            listOf(File(context.filesDir, "android-launcher.json"), File(root, "android-launcher.json")).forEach { file ->
                runCatching {
                    val json = if (file.exists()) JSONObject(file.readText()) else JSONObject()
                    json.put("renderer", "open-gl")
                    file.parentFile?.mkdirs()
                    file.writeText(json.toString(2), Charsets.UTF_8)
                }
            }
            Logger.info("HorizonManager", "Automatically updated stored settings to OpenGL ES (open-gl) after driver error")
        }
    }

    private fun fetchString(urlStr: String): String {
        val url = URL(urlStr)
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        conn.instanceFollowRedirects = true
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    private fun downloadFileWithProgress(urlStr: String, dest: File, onChunk: (Long) -> Unit) {
        val url = URL(urlStr)
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 15000
        conn.instanceFollowRedirects = true

        dest.parentFile?.mkdirs()
        val temp = File(dest.parentFile, "${dest.name}.tmp")

        conn.inputStream.use { input ->
            FileOutputStream(temp).use { output ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                    onChunk(read.toLong())
                }
            }
        }
        temp.renameTo(dest)
    }

    fun calculateSha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun copyAssetFolder(context: Context, assetPath: String, targetDir: File) {
        val list = context.assets.list(assetPath) ?: return
        targetDir.mkdirs()
        for (item in list) {
            val subAsset = if (assetPath.isEmpty()) item else "$assetPath/$item"
            val subList = context.assets.list(subAsset)
            if (subList != null && subList.isNotEmpty()) {
                val subTarget = File(targetDir, item)
                copyAssetFolder(context, subAsset, subTarget)
            } else {
                val targetFile = File(targetDir, item)
                if (!targetFile.exists() || targetFile.length() == 0L) {
                    try {
                        context.assets.open(subAsset).use { input ->
                            FileOutputStream(targetFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                    } catch (ignored: Throwable) {}
                }
            }
        }
    }
}
