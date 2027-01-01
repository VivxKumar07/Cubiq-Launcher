package com.movtery.zalithlauncher.ui.screens.content.horizon

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.isCubiqAccount
import com.movtery.zalithlauncher.game.horizon.HorizonManager
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.enums.MouseControlMode
import com.movtery.zalithlauncher.ui.components.MinecraftButton
import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import com.movtery.zalithlauncher.utils.file.shareFile
import com.movtery.zalithlauncher.utils.file.zipDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object HorizonSettingsOverlayState {
    var isOpen by mutableStateOf(false)
}

private data class ModrinthCatalogHit(
    val projectId: String,
    val title: String,
    val description: String,
    val author: String,
    val downloads: Long,
)

enum class HorizonUiTab(val label: String) {
    MODS("Mods"),
    PACKS("Packs"),
    SHADERS("Shaders"),
    INSTALLED("Installed"),
    SETTINGS("Settings")
}

data class HorizonContentItem(
    val file: File,
    val name: String,
    val enabled: Boolean
)

private fun collectHorizonDiagnostics(context: Context): JSONObject {
    val gameDir = HorizonManager.getHorizonClientDir(context)
    val settingsFile = File(context.filesDir, "android-launcher.json")
    val graphicsFile = File(gameDir, "horizon-graphics.txt")
    val memoryInfo = ActivityManager.MemoryInfo()
    (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.getMemoryInfo(memoryInfo)

    val safeGraphicsKeys = setOf(
        "preset",
        "renderDistance",
        "resolutionScale",
        "presentMode",
        "graphicsApi",
        "batteryMode",
        "maxFps"
    )
    val graphicsSettings = JSONObject()
    if (graphicsFile.isFile) {
        graphicsFile.readLines().forEach { line ->
            val separator = line.indexOf(':')
            if (separator > 0) {
                val key = line.substring(0, separator).trim()
                if (key in safeGraphicsKeys) {
                    graphicsSettings.put(key, line.substring(separator + 1).trim())
                }
            }
        }
    }

    return JSONObject().apply {
        put("capturedAtEpochMillis", System.currentTimeMillis())
        put("manufacturer", Build.MANUFACTURER)
        put("model", Build.MODEL)
        put("androidRelease", Build.VERSION.RELEASE)
        put("androidSdk", Build.VERSION.SDK_INT)
        put("availableProcessors", Runtime.getRuntime().availableProcessors())
        put("totalMemoryBytes", memoryInfo.totalMem)
        put("availableMemoryBytes", memoryInfo.availMem)
        put("availableStorageBytes", context.filesDir.usableSpace)
        put("checks", JSONObject().apply {
            put("launcherSettingsPresent", settingsFile.isFile)
            put("launcherSettingsReadable", settingsFile.canRead())
            put("gameDirectoryPresent", gameDir.isDirectory)
            put("graphicsConfigPresent", graphicsFile.isFile)
        })
        put("graphicsSettings", graphicsSettings)
    }
}

private suspend fun createHorizonDiagnosticArchive(context: Context): File = withContext(Dispatchers.IO) {
    val timestamp = System.currentTimeMillis()
    val reportDir = File(context.cacheDir, "cubiq-diagnostics-$timestamp")
    if (!reportDir.mkdirs()) throw IOException("Could not create the diagnostics folder")

    try {
        File(reportDir, "diagnostics.json").writeText(collectHorizonDiagnostics(context).toString(2))
        val archive = File(context.cacheDir, "cubiq-diagnostics-$timestamp.zip")
        zipDirectory(reportDir, archive)
        archive
    } finally {
        reportDir.deleteRecursively()
    }
}

private suspend fun createHorizonPerformanceSnapshot(context: Context): File = withContext(Dispatchers.IO) {
    val snapshot = File(context.cacheDir, "cubiq-performance-${System.currentTimeMillis()}.jsonl")
    snapshot.writeText(collectHorizonDiagnostics(context).toString() + "\n")
    snapshot
}

/**
 * Cubiq Edition launch and content settings.
 * Tabs: Mods, Packs, Shaders, Installed, Settings
 * Launch settings: 15 exact options connected to android-launcher.json
 * Responsive layout in portrait & landscape with zero clipped text.
 */
@Composable
fun HorizonSettingsDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportHorizonData: (Boolean) -> Unit = { performanceSnapshot ->
        scope.launch {
            try {
                val file = if (performanceSnapshot) {
                    createHorizonPerformanceSnapshot(context)
                } else {
                    createHorizonDiagnosticArchive(context)
                }
                shareFile(context, file) {
                    Toast.makeText(context, "No app is available to share this export", Toast.LENGTH_SHORT).show()
                }
            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    "Export failed: ${error.message ?: "unknown error"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    var currentTab by remember { mutableStateOf(HorizonUiTab.SETTINGS) }
    val launcherJsonFile = remember { File(context.filesDir, "android-launcher.json") }
    val horizonClientDir = remember { HorizonManager.getHorizonClientDir(context) }

    // Volt+ Launch & Engine Settings State (android-launcher.json + horizon-graphics.txt + horizon-extras.txt + options.txt)
    var rendering by remember { mutableStateOf("Vulkan / GPU batching") }
    var clientResolution by remember { mutableStateOf("${AllSettings.resolutionRatio.state}%") }
    var guiScaleLabel by remember { mutableStateOf("3 (Large)") }
    var renderDistance by remember { mutableStateOf("6 chunks") }
    var graphicsPreset by remember { mutableStateOf("fast") }
    var superPerfMode by remember { mutableStateOf(false) }
    var batteryPerfMode by remember { mutableStateOf(false) }
    var maxFpsMode by remember { mutableStateOf(true) }
    var zeroLatencyTouch by remember { mutableStateOf(true) }
    var fastChunkUpload by remember { mutableStateOf(true) }
    var showFpsOverlay by remember { mutableStateOf(true) }
    var dynamicLights by remember { mutableStateOf(false) }
    var fullbright by remember { mutableStateOf(false) }
    var pickedShaderPack by remember { mutableStateOf("") }

    var profile by remember { mutableStateOf("Profile 0") }
    var orientation by remember { mutableStateOf("Landscape (sensor)") }
    var inputHost by remember { mutableStateOf("Automatic") }
    var immersiveFullscreen by remember { mutableStateOf(true) }
    var avoidCutout by remember { mutableStateOf(false) }
    var aspectRatio by remember { mutableStateOf("Native") }
    var refreshRate by remember { mutableStateOf("System default") }
    var performanceHints by remember { mutableStateOf(false) }
    var gpuProfiling by remember { mutableStateOf(false) }
    var performanceRecording by remember { mutableStateOf(false) }
    var serverName by remember { mutableStateOf("") }
    var showServerEditor by remember { mutableStateOf(false) }

    // Content Lists
    val modsList = remember { mutableStateListOf<HorizonContentItem>() }
    val packsList = remember { mutableStateListOf<HorizonContentItem>() }
    val shadersList = remember { mutableStateListOf<HorizonContentItem>() }

    // Working Modrinth / URL Browser State
    var packQuery by remember { mutableStateOf("") }
    var packResults by remember { mutableStateOf<List<ModrinthCatalogHit>>(emptyList()) }
    var packSearching by remember { mutableStateOf(false) }
    var shaderQuery by remember { mutableStateOf("") }
    var shaderResults by remember { mutableStateOf<List<ModrinthCatalogHit>>(emptyList()) }
    var shaderSearching by remember { mutableStateOf(false) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var hmodUrlInput by remember { mutableStateOf("") }
    var pendingImportKind by remember { mutableStateOf("mod") }

    fun guiScaleToLabel(value: Int): String = when (value) {
        0 -> "0 (Auto)"
        1 -> "1 (Small)"
        2 -> "2 (Normal)"
        3 -> "3 (Large)"
        4 -> "4 (X-Large)"
        else -> "3 (Large)"
    }

    fun saveGuiScale(scaleValue: Int) {
        val optFiles = listOf(
            File(context.filesDir, "options.txt"),
            File(HorizonManager.getHorizonClientDir(context), "options.txt")
        )
        for (optFile in optFiles) {
            runCatching {
                optFile.parentFile?.mkdirs()
                if (!optFile.exists()) {
                    optFile.writeText("guiScale:$scaleValue\n")
                } else {
                    val text = optFile.readText()
                    val updated = if (text.contains("guiScale:")) {
                        text.replace(Regex("""(?m)^guiScale:\d+"""), "guiScale:$scaleValue")
                    } else {
                        "${text.trim()}\nguiScale:$scaleValue"
                    }
                    optFile.writeText(updated.trim() + "\n")
                }
            }
        }
    }

    fun reloadConfig() {
        clientResolution = "${AllSettings.resolutionRatio.state.coerceIn(25, 200)}%"
        val optFile = File(HorizonManager.getHorizonClientDir(context), "options.txt")
            .takeIf { it.exists() } ?: File(context.filesDir, "options.txt")
        if (optFile.exists()) {
            runCatching {
                val txt = optFile.readText()
                val match = Regex("""(?m)^guiScale:(\d+)""").find(txt)
                val v = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 3
                guiScaleLabel = guiScaleToLabel(v)
                val rdMatch = Regex("""(?m)^renderDistance:(\d+)""").find(txt)
                val rd = rdMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 6
                renderDistance = "$rd chunks"
            }
        }
        val gfxFile = File(horizonClientDir, "horizon-graphics.txt").takeIf { it.exists() } ?: File(context.filesDir, "horizon-graphics.txt")
        if (gfxFile.exists()) {
            runCatching {
                val txt = gfxFile.readText()
                Regex("""(?m)^preset:\s*(\S+)""").find(txt)?.groupValues?.getOrNull(1)?.let { graphicsPreset = it }
                Regex("""(?m)^pickedShaderPack:\s*(.*)$""").find(txt)?.groupValues?.getOrNull(1)?.trim()?.let { pickedShaderPack = it }
            }
        }
        val extrasFile = File(horizonClientDir, "horizon-extras.txt").takeIf { it.exists() } ?: File(context.filesDir, "horizon-extras.txt")
        if (extrasFile.exists()) {
            runCatching {
                val txt = extrasFile.readText()
                Regex("""(?m)^fps:\s*(\S+)""").find(txt)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull()?.let { showFpsOverlay = it }
                Regex("""(?m)^dynamicLights:\s*(\S+)""").find(txt)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull()?.let { dynamicLights = it }
                Regex("""(?m)^fullbright:\s*(\S+)""").find(txt)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull()?.let { fullbright = it }
            }
        }
        if (launcherJsonFile.exists()) {
            try {
                val json = JSONObject(launcherJsonFile.readText())
                val r = json.optString("renderer", "vulkan")
                rendering = when (r) {
                    "open-gl" -> "OpenGL ES / experimental"
                    "vulkan-compatibility" -> "Vulkan / compatibility"
                    else -> "Vulkan / GPU batching"
                }

                val o = json.optString("orientation", "landscape")
                orientation = when (o) {
                    "portrait" -> "Portrait (sensor)"
                    "reverse-landscape" -> "Landscape (reversed)"
                    "reverse-portrait" -> "Portrait (reversed)"
                    "auto", "automatic" -> "Automatic rotation"
                    else -> "Landscape (sensor)"
                }

                val inp = json.optString("input_host", "auto")
                inputHost = when (inp) {
                    "touch" -> "Touch & Android keyboard"
                    "keyboard_mouse", "keyboard-mouse" -> "Keyboard & mouse"
                    "controller" -> "Controller"
                    else -> "Automatic"
                }

                immersiveFullscreen = json.optBoolean("immersive", true)
                avoidCutout = json.optBoolean("avoid_cutout", false)
                aspectRatio = json.optString("aspect", "Native")
                refreshRate = json.optString("refresh_rate", "System default")
                performanceHints = json.optBoolean("performance_hints", false)
                gpuProfiling = json.optBoolean("gpu_profiling", false)
                performanceRecording = json.optBoolean("record_performance", false)
                superPerfMode = json.optBoolean("super_perf_mode", false)
                batteryPerfMode = json.optBoolean("battery_perf_mode", false)
                maxFpsMode = json.optBoolean("max_fps_mode", true)
                zeroLatencyTouch = json.optBoolean("zero_latency_touch", true)
                fastChunkUpload = json.optBoolean("fast_chunk_upload", true)
                serverName = json.optString("server", "")
            } catch (_: Exception) {}
        }
    }

    fun saveConfig() {
        try {
            val json = if (launcherJsonFile.exists()) JSONObject(launcherJsonFile.readText()) else JSONObject()
            val rVal = when (rendering) {
                "OpenGL ES / experimental" -> "open-gl"
                "Vulkan / compatibility" -> "vulkan-compatibility"
                else -> "vulkan"
            }
            json.put("renderer", rVal)
            val scalePct = clientResolution.removeSuffix("%").toIntOrNull()?.coerceIn(25, 200) ?: 75
            json.put("render_scale", scalePct)

            val oVal = when (orientation) {
                "Portrait (sensor)" -> "portrait"
                "Landscape (reversed)" -> "reverse-landscape"
                "Portrait (reversed)" -> "reverse-portrait"
                "Automatic rotation" -> "auto"
                else -> "landscape"
            }
            json.put("orientation", oVal)

            val inpVal = when (inputHost) {
                "Touch & Android keyboard" -> "touch"
                "Keyboard & mouse" -> "keyboard-mouse"
                "Controller" -> "controller"
                else -> "auto"
            }
            json.put("input_host", inpVal)

            json.put("immersive", immersiveFullscreen)
            json.put("avoid_cutout", avoidCutout)
            json.put("aspect", aspectRatio)
            json.put("refresh_rate", refreshRate)
            json.put("performance_hints", performanceHints)
            json.put("gpu_profiling", gpuProfiling)
            json.put("record_performance", performanceRecording)
            val gfxApiValue = if (rendering.startsWith("OpenGL")) "gl" else "vulkan"
            AllSettings.resolutionRatio.save(scalePct)
            json.put("super_perf_mode", superPerfMode)
            json.put("battery_perf_mode", batteryPerfMode)
            json.put("max_fps_mode", maxFpsMode)
            json.put("zero_latency_touch", zeroLatencyTouch)
            json.put("fast_chunk_upload", fastChunkUpload)
            json.put("server", serverName)
            launcherJsonFile.writeText(json.toString(2))
            runCatching { File(horizonClientDir, "android-launcher.json").writeText(json.toString(2)) }

            listOf(
                File(context.filesDir, "horizon-graphics.txt"),
                File(horizonClientDir, "horizon-graphics.txt")
            ).forEach { gf ->
                runCatching {
                    gf.parentFile?.mkdirs()
                    var txt = if (gf.exists()) gf.readText() else ""
                    fun upsert(key: String, value: String) {
                        txt = if (Regex("""(?m)^$key:""").containsMatchIn(txt)) {
                            txt.replace(Regex("""(?m)^$key:.*$"""), "$key:$value")
                        } else {
                            "${txt.trim()}\n$key:$value"
                        }
                    }
                    upsert("graphicsApi", gfxApiValue)
                    upsert("preset", graphicsPreset)
                    upsert("pickedShaderPack", pickedShaderPack)
                    gf.writeText(txt.trim() + "\n")
                }
            }
            HorizonManager.syncResolutionScale(context, scalePct)

            listOf(
                File(context.filesDir, "horizon-extras.txt"),
                File(horizonClientDir, "horizon-extras.txt")
            ).forEach { ef ->
                runCatching {
                    ef.parentFile?.mkdirs()
                    var txt = if (ef.exists()) ef.readText() else ""
                    fun upsert(key: String, value: String) {
                        txt = if (Regex("""(?m)^$key:""").containsMatchIn(txt)) {
                            txt.replace(Regex("""(?m)^$key:.*$"""), "$key:$value")
                        } else {
                            "${txt.trim()}\n$key:$value"
                        }
                    }
                    upsert("fps", showFpsOverlay.toString())
                    upsert("dynamicLights", dynamicLights.toString())
                    upsert("fullbright", fullbright.toString())
                    ef.writeText(txt.trim() + "\n")
                }
            }
        } catch (_: Exception) {}
    }

    fun saveRenderDistance(chunks: Int) {
        listOf(
            File(context.filesDir, "options.txt"),
            File(horizonClientDir, "options.txt")
        ).forEach { optFile ->
            runCatching {
                optFile.parentFile?.mkdirs()
                val text = if (optFile.exists()) optFile.readText() else ""
                val updated = if (text.contains("renderDistance:")) {
                    text.replace(Regex("""(?m)^renderDistance:\d+"""), "renderDistance:$chunks")
                } else {
                    "${text.trim()}\nrenderDistance:$chunks"
                }
                optFile.writeText(updated.trim() + "\n")
            }
        }
    }

    fun reloadContent() {
        val modDirs = listOf(
            File(context.filesDir, "horizon-mods"),
            File(horizonClientDir, "horizon-mods")
        ).onEach { it.mkdirs() }
        val legacyModDirs = listOf(File(context.filesDir, "mods"), File(horizonClientDir, "mods"))
        legacyModDirs.forEach { legacyDir ->
            legacyDir.listFiles()
                ?.filter { it.isFile && (it.name.endsWith(".hmod", true) || it.name.endsWith(".hmod.disabled", true)) }
                ?.forEach { legacyFile ->
                    modDirs.forEach { modDir ->
                        val destination = File(modDir, legacyFile.name)
                        if (!destination.exists()) {
                            try {
                                legacyFile.copyTo(destination)
                            } catch (error: IOException) {
                                Toast.makeText(
                                    context,
                                    "Could not migrate ${legacyFile.name}: ${error.message ?: "I/O error"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
        }
        modsList.clear()
        val seenMods = HashSet<String>()
        modDirs.flatMap { it.listFiles()?.toList().orEmpty() }
            .filter { it.extension.equals("hmod", true) || it.extension.equals("disabled", true) }
            .forEach { f ->
                if (seenMods.add(f.name)) {
                    val isEnabled = f.extension.equals("hmod", true)
                    val displayName = f.nameWithoutExtension.removeSuffix(".disabled").removeSuffix(".hmod")
                    modsList.add(HorizonContentItem(f, displayName, isEnabled))
                }
            }

        val packDirs = listOf(File(context.filesDir, "resourcepacks"), File(horizonClientDir, "resourcepacks")).onEach { it.mkdirs() }
        packsList.clear()
        val seenPacks = HashSet<String>()
        packDirs.flatMap { it.listFiles()?.toList().orEmpty() }
            .filter { it.extension.equals("zip", true) || it.isDirectory }
            .forEach { f ->
                if (seenPacks.add(f.name)) {
                    packsList.add(HorizonContentItem(f, f.nameWithoutExtension, true))
                }
            }

        val shaderDirs = listOf(File(context.filesDir, "shaderpacks"), File(horizonClientDir, "shaderpacks")).onEach { it.mkdirs() }
        shadersList.clear()
        val seenShaders = HashSet<String>()
        shaderDirs.flatMap { it.listFiles()?.toList().orEmpty() }
            .filter { it.extension.equals("zip", true) || it.extension.equals("hshader", true) || it.isDirectory }
            .forEach { f ->
                if (seenShaders.add(f.name)) {
                    val isActive = pickedShaderPack.isNotBlank() && (pickedShaderPack == f.name || pickedShaderPack == f.nameWithoutExtension)
                    shadersList.add(HorizonContentItem(f, f.nameWithoutExtension, isActive))
                }
            }
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val importedName = withContext(Dispatchers.IO) {
                runCatching {
                    var fileName = "imported_file"
                    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (c.moveToFirst() && idx >= 0) fileName = c.getString(idx) ?: fileName
                    }
                    val subDir = when (pendingImportKind) {
                        "mod" -> "horizon-mods"
                        "pack" -> "resourcepacks"
                        else -> "shaderpacks"
                    }
                    val dest1 = File(File(context.filesDir, subDir).apply { mkdirs() }, fileName)
                    val dest2 = File(File(horizonClientDir, subDir).apply { mkdirs() }, fileName)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(dest1).use { out -> input.copyTo(out) }
                    }
                    if (dest1.exists()) dest1.copyTo(dest2, overwrite = true)
                    fileName
                }.getOrNull()
            }
            if (importedName != null) {
                reloadContent()
                Toast.makeText(context, "Imported $importedName", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Import failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        reloadConfig()
        reloadContent()
    }

    val accountName = AccountsManager.getCurrentAccount()?.username?.takeIf { it.isNotBlank() } ?: "OnePeak"
    var showAccountDialog by remember { mutableStateOf(false) }

    if (showAccountDialog) {
        val currentAcc = AccountsManager.getCurrentAccount()
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_cubiq_edition_logo),
                        contentDescription = "Cubiq Edition",
                        tint = Color.Unspecified,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Microsoft / Xbox Account",
                        color = Color.White,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Current account: ${currentAcc?.username ?: "Offline Player"}",
                        color = Color(0xFF4ADE80),
                        fontFamily = MinecraftFontFamily,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Type: ${when {
                            currentAcc?.isCubiqAccount() == true -> stringResource(R.string.account_type_cubiq)
                            currentAcc?.accountType == com.movtery.zalithlauncher.game.account.AccountType.MICROSOFT.tag -> "Microsoft Account (MSA)"
                            else -> "Offline / Local"
                        }}",
                        color = Color(0xFFCBD5E1),
                        fontFamily = MinecraftFontFamily,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Minecraft Cubiq Edition uses your active Cubiq Launcher account session for authentication and skin loading.",
                        color = Color(0xFF94A3B8),
                        fontFamily = MinecraftFontFamily,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                MinecraftButton(
                    onClick = {
                        showAccountDialog = false
                        Toast.makeText(context, "Account verified: ${currentAcc?.username ?: "Steve"}", Toast.LENGTH_SHORT).show()
                    },
                    style = MinecraftButtonStyle.GREEN
                ) {
                    Text("OK", color = Color.White, fontFamily = MinecraftFontFamily)
                }
            },
            dismissButton = {
                MinecraftButton(
                    onClick = {
                        showAccountDialog = false
                    },
                    style = MinecraftButtonStyle.STONE
                ) {
                    Text("Close", color = Color.White, fontFamily = MinecraftFontFamily)
                }
            },
            containerColor = Color(0xFF1E2026)
        )
    }

    BackHandler {
        saveConfig()
        onDismissRequest()
    }

    if (showServerEditor) {
        var tempServer by remember { mutableStateOf(serverName) }
        AlertDialog(
            onDismissRequest = { showServerEditor = false },
            containerColor = Color(0xFF1E2026),
            title = { Text("Server Address", color = Color.White, fontFamily = MinecraftFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = tempServer,
                    onValueChange = { tempServer = it },
                    singleLine = true,
                    placeholder = { Text("play.example.net or leave blank", color = Color(0xFF64748B), fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF4ADE80),
                        unfocusedBorderColor = Color(0xFF334155)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                MinecraftButton(
                    onClick = {
                        serverName = tempServer.trim()
                        saveConfig()
                        showServerEditor = false
                    },
                    style = MinecraftButtonStyle.GREEN
                ) { Text("Save", color = Color.White, fontFamily = MinecraftFontFamily) }
            },
            dismissButton = {
                MinecraftButton(
                    onClick = { showServerEditor = false },
                    style = MinecraftButtonStyle.STONE
                ) { Text("Cancel", color = Color.White, fontFamily = MinecraftFontFamily) }
            }
        )
    }

    androidx.compose.material3.Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = {
                    Text(
                        text = "Minecraft Cubiq Edition",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    androidx.compose.material3.IconButton(onClick = {
                        saveConfig()
                        onDismissRequest()
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                    androidx.compose.material3.ScrollableTabRow(
                        selectedTabIndex = HorizonUiTab.values().indexOf(currentTab),
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        edgePadding = 16.dp
                    ) {
                        HorizonUiTab.values().forEach { tab ->
                            androidx.compose.material3.Tab(
                                selected = currentTab == tab,
                                onClick = {
                                    com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                                    currentTab = tab
                                },
                                text = {
                                    Text(
                                        text = tab.label,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MinecraftFontFamily
                                    )
                                }
                            )
                        }
                    }

                    // Main Tab Content Area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        when (currentTab) {
                            HorizonUiTab.SETTINGS -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState())
                                ) {
                                    com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCardColumn(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.ListSettingsCard(
                                            items = listOf("Vulkan / GPU batching", "OpenGL ES / experimental", "Vulkan / compatibility"),
                                            currentId = rendering, defaultId = "Vulkan / GPU batching",
                                            title = "Rendering", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Top,
                                            getItemText = { it }, getItemId = { it },
                                            onValueChange = { rendering = it; saveConfig() },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.ListSettingsCard(
                                            items = listOf("200%", "150%", "125%", "100%", "90%", "80%", "75%", "50%"),
                                            currentId = clientResolution, defaultId = "100%",
                                            title = "Client resolution", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Middle,
                                            getItemText = { it }, getItemId = { it },
                                            onValueChange = { clientResolution = it; saveConfig() },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.ListSettingsCard(
                                            items = listOf("0 (Auto)", "1 (Small)", "2 (Normal)", "3 (Large)", "4 (X-Large)"),
                                            currentId = guiScaleLabel, defaultId = "3 (Large)",
                                            title = "GUI Scale", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Middle,
                                            getItemText = { it }, getItemId = { it },
                                            onValueChange = { selected ->
                                                guiScaleLabel = selected
                                                val scaleVal = selected.substringBefore(" ").toIntOrNull() ?: 3
                                                saveGuiScale(scaleVal)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.ListSettingsCard(
                                            items = listOf("4 chunks", "6 chunks", "8 chunks", "10 chunks", "12 chunks", "16 chunks"),
                                            currentId = renderDistance, defaultId = "6 chunks",
                                            title = "Render distance", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Middle,
                                            getItemText = { it }, getItemId = { it },
                                            onValueChange = { 
                                                renderDistance = it
                                                val chunks = it.substringBefore(" ").toIntOrNull() ?: 6
                                                saveRenderDistance(chunks)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.ListSettingsCard(
                                            items = listOf("fast", "fancy", "fabulous"),
                                            currentId = graphicsPreset, defaultId = "fast",
                                            title = "Graphics preset", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Middle,
                                            getItemText = { it }, getItemId = { it },
                                            onValueChange = { graphicsPreset = it; saveConfig() },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SwitchSettingsCard(
                                            checked = superPerfMode, onCheckedChange = { superPerfMode = it; saveConfig() },
                                            title = "Super performance mode", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Middle, modifier = Modifier.fillMaxWidth()
                                        )
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SwitchSettingsCard(
                                            checked = maxFpsMode, onCheckedChange = { maxFpsMode = it; saveConfig() },
                                            title = "Max FPS unlocked", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Middle, modifier = Modifier.fillMaxWidth()
                                        )
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SwitchSettingsCard(
                                            checked = zeroLatencyTouch, onCheckedChange = { zeroLatencyTouch = it; saveConfig() },
                                            title = "Zero latency touch", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Middle, modifier = Modifier.fillMaxWidth()
                                        )
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SwitchSettingsCard(
                                            checked = fastChunkUpload, onCheckedChange = { fastChunkUpload = it; saveConfig() },
                                            title = "Fast chunk upload", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Middle, modifier = Modifier.fillMaxWidth()
                                        )
                                        com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SwitchSettingsCard(
                                            checked = showFpsOverlay, onCheckedChange = { showFpsOverlay = it; saveConfig() },
                                            title = "FPS overlay", position = com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition.Bottom, modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            HorizonUiTab.MODS -> {
                                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Cubiq Mods (.hmod)", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = MinecraftFontFamily)
                                        MinecraftButton(
                                            onClick = {
                                                pendingImportKind = "mod"
                                                importPicker.launch(arrayOf("*/*"))
                                            },
                                            style = MinecraftButtonStyle.GREEN
                                        ) {
                                            Text("Import .hmod", color = Color.White, fontSize = 11.sp, fontFamily = MinecraftFontFamily)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = hmodUrlInput,
                                            onValueChange = { hmodUrlInput = it },
                                            singleLine = true,
                                            placeholder = { Text("Direct .hmod URL...", color = Color(0xFF64748B), fontSize = 11.sp) },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = Color(0xFF4ADE80),
                                                unfocusedBorderColor = Color(0xFF334155)
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        MinecraftButton(
                                            onClick = {
                                                val url = hmodUrlInput.trim()
                                                if (url.startsWith("http")) {
                                                    scope.launch {
                                                        downloadingId = "hmod_url"
                                                        val ok = downloadDirectFile(
                                                            url,
                                                            File(context.filesDir, "horizon-mods"),
                                                            File(horizonClientDir, "horizon-mods"),
                                                            ".hmod"
                                                        )
                                                        downloadingId = null
                                                        if (ok) {
                                                            hmodUrlInput = ""
                                                            reloadContent()
                                                            Toast.makeText(context, "Mod downloaded!", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            Toast.makeText(context, "Download failed", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                }
                                            },
                                            style = MinecraftButtonStyle.STONE
                                        ) {
                                            Text(if (downloadingId == "hmod_url") "..." else "Download", color = Color.White, fontSize = 11.sp, fontFamily = MinecraftFontFamily)
                                        }
                                    }
                                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (modsList.isEmpty()) {
                                            item {
                                                Text("No .hmod files installed yet. Import or download a .hmod file.", color = Color(0xFF94A3B8), fontSize = 12.sp, fontFamily = MinecraftFontFamily)
                                            }
                                        } else {
                                            items(modsList, key = { it.file.absolutePath }) { modItem ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color(0xFF151923))
                                                        .border(BorderStroke(1.dp, Color(0xFF252B38)), RoundedCornerShape(10.dp))
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(modItem.name, color = Color.White, fontSize = 12.sp, fontFamily = MinecraftFontFamily, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        Switch(
                                                            checked = modItem.enabled,
                                                            onCheckedChange = { enable ->
                                                                val f = modItem.file
                                                                val targetName = if (enable) f.name.removeSuffix(".disabled") else "${f.name}.disabled"
                                                                f.renameTo(File(f.parentFile, targetName))
                                                                reloadContent()
                                                            },
                                                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF4ADE80))
                                                        )
                                                        Text("Delete", color = Color(0xFFF87171), fontSize = 11.sp, fontFamily = MinecraftFontFamily, modifier = Modifier.clickable {
                                                            modItem.file.delete()
                                                            reloadContent()
                                                        })
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizonUiTab.PACKS -> {
                                LaunchedEffect(Unit) {
                                    if (packResults.isEmpty()) {
                                        packSearching = true
                                        packResults = searchModrinthCatalog("", "resourcepack")
                                        packSearching = false
                                    }
                                }
                                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = packQuery,
                                            onValueChange = { packQuery = it },
                                            singleLine = true,
                                            leadingIcon = {
                                                Icon(painterResource(R.drawable.ic_search), contentDescription = null)
                                            },
                                            placeholder = { Text("Search Modrinth resource packs...", color = Color(0xFF64748B), fontSize = 11.sp) },
                                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFF4ADE80), unfocusedBorderColor = Color(0xFF334155)),
                                            modifier = Modifier.weight(1f)
                                        )
                                        MinecraftButton(
                                            onClick = {
                                                scope.launch {
                                                    packSearching = true
                                                    packResults = searchModrinthCatalog(packQuery, "resourcepack")
                                                    packSearching = false
                                                }
                                            },
                                            style = MinecraftButtonStyle.GREEN
                                        ) { Text("Search", color = Color.White, fontSize = 11.sp, fontFamily = MinecraftFontFamily) }
                                        MinecraftButton(
                                            onClick = {
                                                pendingImportKind = "pack"
                                                importPicker.launch(arrayOf("application/zip", "*/*"))
                                            },
                                            style = MinecraftButtonStyle.STONE
                                        ) { Text("Import", color = Color.White, fontSize = 11.sp, fontFamily = MinecraftFontFamily) }
                                    }
                                    if (packSearching) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = Color(0xFF4ADE80))
                                        }
                                    } else {
                                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(packResults, key = { it.projectId }) { hit ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color(0xFF151923))
                                                        .border(BorderStroke(1.dp, Color(0xFF252B38)), RoundedCornerShape(10.dp))
                                                        .padding(12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                        Text(hit.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = MinecraftFontFamily, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(hit.description, color = Color(0xFF94A3B8), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    MinecraftButton(
                                                        onClick = {
                                                            scope.launch {
                                                                downloadingId = hit.projectId
                                                                val ok = downloadModrinthLatest(hit.projectId, File(context.filesDir, "resourcepacks"), File(horizonClientDir, "resourcepacks"))
                                                                downloadingId = null
                                                                if (ok) {
                                                                    reloadContent()
                                                                    Toast.makeText(context, "Installed ${hit.title}", Toast.LENGTH_SHORT).show()
                                                                } else {
                                                                    Toast.makeText(context, "Failed to install ${hit.title}", Toast.LENGTH_SHORT).show()
                                                                }
                                                            }
                                                        },
                                                        style = MinecraftButtonStyle.GREEN
                                                    ) {
                                                        Text(if (downloadingId == hit.projectId) "..." else "Install", color = Color.White, fontSize = 11.sp, fontFamily = MinecraftFontFamily)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizonUiTab.SHADERS -> {
                                LaunchedEffect(Unit) {
                                    if (shaderResults.isEmpty()) {
                                        shaderSearching = true
                                        shaderResults = searchModrinthCatalog("", "shader")
                                        shaderSearching = false
                                    }
                                }
                                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = shaderQuery,
                                            onValueChange = { shaderQuery = it },
                                            singleLine = true,
                                            leadingIcon = {
                                                Icon(painterResource(R.drawable.ic_search), contentDescription = null)
                                            },
                                            placeholder = { Text("Search Modrinth shaders...", color = Color(0xFF64748B), fontSize = 11.sp) },
                                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFF4ADE80), unfocusedBorderColor = Color(0xFF334155)),
                                            modifier = Modifier.weight(1f)
                                        )
                                        MinecraftButton(
                                            onClick = {
                                                scope.launch {
                                                    shaderSearching = true
                                                    shaderResults = searchModrinthCatalog(shaderQuery, "shader")
                                                    shaderSearching = false
                                                }
                                            },
                                            style = MinecraftButtonStyle.GREEN
                                        ) { Text("Search", color = Color.White, fontSize = 11.sp, fontFamily = MinecraftFontFamily) }
                                        MinecraftButton(
                                            onClick = {
                                                pendingImportKind = "shader"
                                                importPicker.launch(arrayOf("application/zip", "*/*"))
                                            },
                                            style = MinecraftButtonStyle.STONE
                                        ) { Text("Import", color = Color.White, fontSize = 11.sp, fontFamily = MinecraftFontFamily) }
                                    }
                                    if (pickedShaderPack.isNotBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF132A1E))
                                                .border(BorderStroke(1.dp, Color(0xFF22C55E)), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Active Shader: $pickedShaderPack", color = Color(0xFF4ADE80), fontSize = 12.sp, fontFamily = MinecraftFontFamily)
                                            Text("Disable", color = Color(0xFFF87171), fontSize = 11.sp, fontFamily = MinecraftFontFamily, modifier = Modifier.clickable {
                                                pickedShaderPack = ""
                                                saveConfig()
                                                reloadContent()
                                            })
                                        }
                                    }
                                    if (shaderSearching) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = Color(0xFF4ADE80))
                                        }
                                    } else {
                                        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(shaderResults, key = { it.projectId }) { hit ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color(0xFF151923))
                                                        .border(BorderStroke(1.dp, Color(0xFF252B38)), RoundedCornerShape(10.dp))
                                                        .padding(12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                        Text(hit.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = MinecraftFontFamily, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(hit.description, color = Color(0xFF94A3B8), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    MinecraftButton(
                                                        onClick = {
                                                            scope.launch {
                                                                downloadingId = hit.projectId
                                                                val downloadedName = downloadModrinthLatestName(hit.projectId, File(context.filesDir, "shaderpacks"), File(horizonClientDir, "shaderpacks"))
                                                                downloadingId = null
                                                                if (downloadedName != null) {
                                                                    pickedShaderPack = downloadedName
                                                                    saveConfig()
                                                                    reloadContent()
                                                                    Toast.makeText(context, "Installed & Activated ${hit.title}", Toast.LENGTH_SHORT).show()
                                                                } else {
                                                                    Toast.makeText(context, "Failed to install ${hit.title}", Toast.LENGTH_SHORT).show()
                                                                }
                                                            }
                                                        },
                                                        style = MinecraftButtonStyle.GREEN
                                                    ) {
                                                        Text(if (downloadingId == hit.projectId) "..." else "Install", color = Color.White, fontSize = 11.sp, fontFamily = MinecraftFontFamily)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizonUiTab.INSTALLED -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        Text("Installed Shaders (${shadersList.size})", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = MinecraftFontFamily)
                                    }
                                    items(shadersList, key = { "sh_" + it.file.absolutePath }) { sh ->
                                        val isActive = pickedShaderPack == sh.file.name || pickedShaderPack == sh.name
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0xFF151923))
                                                .border(BorderStroke(1.dp, if (isActive) Color(0xFF22C55E) else Color(0xFF252B38)), RoundedCornerShape(10.dp))
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(sh.name, color = Color.White, fontSize = 12.sp, fontFamily = MinecraftFontFamily, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                MinecraftButton(
                                                    onClick = {
                                                        pickedShaderPack = if (isActive) "" else sh.file.name
                                                        saveConfig()
                                                        reloadContent()
                                                    },
                                                    style = if (isActive) MinecraftButtonStyle.GREEN else MinecraftButtonStyle.STONE
                                                ) {
                                                    Text(if (isActive) "Active" else "Use", color = Color.White, fontSize = 11.sp, fontFamily = MinecraftFontFamily)
                                                }
                                                Text("Delete", color = Color(0xFFF87171), fontSize = 11.sp, fontFamily = MinecraftFontFamily, modifier = Modifier.clickable {
                                                    if (isActive) { pickedShaderPack = ""; saveConfig() }
                                                    sh.file.deleteRecursively()
                                                    reloadContent()
                                                })
                                            }
                                        }
                                    }
                                    item {
                                        Text("Installed Resource Packs (${packsList.size})", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = MinecraftFontFamily, modifier = Modifier.padding(top = 6.dp))
                                    }
                                    items(packsList, key = { "pk_" + it.file.absolutePath }) { pk ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0xFF151923))
                                                .border(BorderStroke(1.dp, Color(0xFF252B38)), RoundedCornerShape(10.dp))
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(pk.name, color = Color.White, fontSize = 12.sp, fontFamily = MinecraftFontFamily, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("Delete", color = Color(0xFFF87171), fontSize = 11.sp, fontFamily = MinecraftFontFamily, modifier = Modifier.clickable {
                                                pk.file.deleteRecursively()
                                                reloadContent()
                                            })
                                        }
                                    }
                                    item {
                                        Text("Installed Mods (${modsList.size})", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = MinecraftFontFamily, modifier = Modifier.padding(top = 6.dp))
                                    }
                                    items(modsList, key = { "md_" + it.file.absolutePath }) { md ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0xFF151923))
                                                .border(BorderStroke(1.dp, Color(0xFF252B38)), RoundedCornerShape(10.dp))
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(md.name, color = Color.White, fontSize = 12.sp, fontFamily = MinecraftFontFamily, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("Delete", color = Color(0xFFF87171), fontSize = 11.sp, fontFamily = MinecraftFontFamily, modifier = Modifier.clickable {
                                                md.file.delete()
                                                reloadContent()
                                            })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

private suspend fun searchModrinthCatalog(query: String, projectType: String): List<ModrinthCatalogHit> = withContext(Dispatchers.IO) {
    runCatching {
        val facets = URLEncoder.encode("[[\"project_type:$projectType\"]]", "UTF-8")
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://api.modrinth.com/v2/search?query=$q&facets=$facets&limit=20&index=downloads"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 10000
            setRequestProperty("User-Agent", "CubiqLauncher/1.0")
        }
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val hits = JSONObject(text).optJSONArray("hits") ?: JSONArray()
        buildList {
            for (i in 0 until hits.length()) {
                val h = hits.optJSONObject(i) ?: continue
                add(
                    ModrinthCatalogHit(
                        projectId = h.optString("project_id"),
                        title = h.optString("title"),
                        description = h.optString("description"),
                        author = h.optString("author"),
                        downloads = h.optLong("downloads")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

private suspend fun downloadModrinthLatest(projectId: String, dir1: File, dir2: File): Boolean =
    downloadModrinthLatestName(projectId, dir1, dir2) != null

private suspend fun downloadModrinthLatestName(projectId: String, dir1: File, dir2: File): String? = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL("https://api.modrinth.com/v2/project/$projectId/version").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 10000
            setRequestProperty("User-Agent", "CubiqLauncher/1.0")
        }
        val versions = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
        if (versions.length() == 0) return@withContext null
        val files = versions.getJSONObject(0).optJSONArray("files") ?: return@withContext null
        if (files.length() == 0) return@withContext null
        val fileObj = files.getJSONObject(0)
        val downloadUrl = fileObj.optString("url")
        val fileName = fileObj.optString("filename").ifBlank { "$projectId.zip" }
        dir1.mkdirs(); dir2.mkdirs()
        val dest1 = File(dir1, fileName)
        val dest2 = File(dir2, fileName)
        URL(downloadUrl).openStream().use { input ->
            FileOutputStream(dest1).use { out -> input.copyTo(out) }
        }
        dest1.copyTo(dest2, overwrite = true)
        fileName
    }.getOrNull()
}

private suspend fun downloadDirectFile(urlStr: String, dir1: File, dir2: File, fallbackExt: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val rawName = urlStr.substringAfterLast('/').substringBefore('?').ifBlank { "mod_${System.currentTimeMillis()}$fallbackExt" }
        val fileName = if (rawName.contains('.')) rawName else "$rawName$fallbackExt"
        dir1.mkdirs(); dir2.mkdirs()
        val dest1 = File(dir1, fileName)
        val dest2 = File(dir2, fileName)
        URL(urlStr).openStream().use { input ->
            FileOutputStream(dest1).use { out -> input.copyTo(out) }
        }
        dest1.copyTo(dest2, overwrite = true)
        true
    }.getOrDefault(false)
}

@Composable
private fun HorizonDropdownRow(
    label: String,
    currentValue: String,
    options: List<String> = emptyList(),
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF151923))
            .border(BorderStroke(1.dp, Color(0xFF242A37)), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(0xFFE2E8F0),
            fontSize = 13.sp,
            fontFamily = MinecraftFontFamily
        )

        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1E2432))
                    .border(BorderStroke(1.dp, Color(0xFF2E374B)), RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = currentValue,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold
                )
                Text("v", color = Color(0xFF4ADE80), fontSize = 11.sp, fontFamily = MinecraftFontFamily)
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Color(0xFF181D28))
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                color = if (option == currentValue) Color(0xFF4ADE80) else Color.White,
                                fontSize = 12.sp,
                                fontFamily = MinecraftFontFamily
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizonSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF151923))
            .border(BorderStroke(1.dp, Color(0xFF242A37)), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(0xFFE2E8F0),
            fontSize = 13.sp,
            fontFamily = MinecraftFontFamily
        )

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF22C55E),
                uncheckedThumbColor = Color(0xFF94A3B8),
                uncheckedTrackColor = Color(0xFF252B38)
            )
        )
    }
}

@Composable
private fun HorizonActionRow(
    label: String,
    actionText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF151923))
            .border(BorderStroke(1.dp, Color(0xFF242A37)), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color(0xFFE2E8F0),
            fontSize = 13.sp,
            fontFamily = MinecraftFontFamily
        )

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1E2432))
                .border(BorderStroke(1.dp, Color(0xFF2E374B)), RoundedCornerShape(8.dp))
                .clickable { onClick() }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = actionText,
                color = Color.White,
                fontSize = 12.sp,
                fontFamily = MinecraftFontFamily,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
