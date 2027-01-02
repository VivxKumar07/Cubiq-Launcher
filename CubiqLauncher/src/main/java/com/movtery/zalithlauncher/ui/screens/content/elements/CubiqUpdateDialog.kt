/*
 * Cubiq Launcher
 * Update Available Notification Dialog
 * Prompts user on app launch when GitHub has a new release.
 * Features:
 * - High-end Minecraft/Cubiq Emerald & Slate header banner (no empty grey space)
 * - Constrained landscape & portrait responsive dimensions
 * - Scrollable release notes changelog
 * - Real-time in-app APK download engine with progress bar, downloaded MBs, and speed
 * - Automatic installation trigger on download completion
 * - Optional secondary action to view release notes on GitHub
 */

package com.movtery.zalithlauncher.ui.screens.content.elements

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.versioninfo.CubiqGitHubManager
import com.movtery.zalithlauncher.game.versioninfo.CubiqReleaseItem
import com.movtery.zalithlauncher.ui.components.MinecraftButton
import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import com.movtery.zalithlauncher.utils.GSON
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CubiqUpdateDialog(
    release: CubiqReleaseItem,
    onDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var isDownloading by remember { mutableStateOf(false) }
    var downloadComplete by remember { mutableStateOf(false) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadStatusText by remember { mutableStateOf("") }
    var downloadSpeedText by remember { mutableStateOf("") }
    var downloadError by remember { mutableStateOf<String?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    fun startInAppDownload() {
        if (isDownloading) return
        isDownloading = true
        downloadComplete = false
        downloadProgress = 0f
        downloadStatusText = "Connecting to GitHub..."
        downloadSpeedText = ""
        downloadError = null

        downloadJob = scope.launch(Dispatchers.IO) {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build()

                val targetKeyword = CubiqGitHubManager.getTargetApkKeyword()
                val cleanTag = release.tagName.removePrefix("v").trim()
                val tag = release.tagName

                // Build prioritized list of candidate APK URLs
                val candidateUrls = mutableListOf<String>()
                if (!release.downloadUrl.isNullOrBlank() && release.downloadUrl.contains(".apk", ignoreCase = true)) {
                    candidateUrls.add(release.downloadUrl)
                }
                candidateUrls.add("https://github.com/VivxKumar07/Cubiq-Launcher/releases/download/$tag/Cubiq-$cleanTag-$targetKeyword.apk")
                candidateUrls.add("https://github.com/VivxKumar07/Cubiq-Launcher/releases/download/$tag/Cubiq-$cleanTag-arm64-v8a.apk")
                candidateUrls.add("https://github.com/VivxKumar07/Cubiq-Launcher/releases/download/$tag/Cubiq-$cleanTag.apk")
                candidateUrls.add("https://github.com/VivxKumar07/Cubiq-Launcher/releases/download/$tag/CubiqLauncher-$cleanTag.apk")
                candidateUrls.add("https://github.com/VivxKumar07/Cubiq-Launcher/releases/download/$tag/app-release.apk")

                var activeResponse: Response? = null
                var successfulUrl: String? = null

                for (candUrl in candidateUrls.distinct()) {
                    withContext(Dispatchers.Main) {
                        downloadStatusText = "Connecting to update server..."
                    }
                    val req = Request.Builder()
                        .url(candUrl)
                        .header("User-Agent", "CubiqLauncher-Updater")
                        .build()

                    val resp = runCatching { client.newCall(req).execute() }.getOrNull()
                    if (resp != null && resp.isSuccessful && resp.body != null) {
                        activeResponse = resp
                        successfulUrl = candUrl
                        break
                    } else {
                        resp?.close()
                    }
                }

                // If direct candidates failed, query GitHub API release endpoint
                if (activeResponse == null) {
                    withContext(Dispatchers.Main) {
                        downloadStatusText = "Querying release assets..."
                    }
                    val apiReq = Request.Builder()
                        .url("https://api.github.com/repos/VivxKumar07/Cubiq-Launcher/releases/tags/$tag")
                        .header("User-Agent", "CubiqLauncher-Updater")
                        .build()

                    val apiResp = runCatching { client.newCall(apiReq).execute() }.getOrNull()
                    if (apiResp != null && apiResp.isSuccessful) {
                        val bodyText = apiResp.body?.string() ?: ""
                        apiResp.close()
                        val releaseObj = runCatching { GSON.fromJson(bodyText, JsonObject::class.java) }.getOrNull()
                        val assets = releaseObj?.getAsJsonArray("assets")
                        if (assets != null) {
                            var assetUrl: String? = null
                            for (a in assets) {
                                val aObj = a.asJsonObject
                                val name = aObj.get("name")?.asString ?: ""
                                val dl = aObj.get("browser_download_url")?.asString
                                if (name.endsWith(".apk", ignoreCase = true) && !dl.isNullOrBlank()) {
                                    if (name.contains(targetKeyword, ignoreCase = true) || assetUrl == null) {
                                        assetUrl = dl
                                        if (name.contains(targetKeyword, ignoreCase = true)) break
                                    }
                                }
                            }
                            if (assetUrl != null) {
                                val req = Request.Builder()
                                    .url(assetUrl)
                                    .header("User-Agent", "CubiqLauncher-Updater")
                                    .build()
                                val resp = runCatching { client.newCall(req).execute() }.getOrNull()
                                if (resp != null && resp.isSuccessful && resp.body != null) {
                                    activeResponse = resp
                                    successfulUrl = assetUrl
                                } else {
                                    resp?.close()
                                }
                            }
                        }
                    } else {
                        apiResp?.close()
                    }
                }

                val response = activeResponse ?: throw RuntimeException("Could not locate APK download asset for ${release.tagName}")
                val body = response.body ?: throw RuntimeException("Empty response body from update server")

                val contentLength = body.contentLength()
                val cacheDir = context.externalCacheDir ?: context.cacheDir
                val apkFile = File(cacheDir, "Cubiq-Update-${release.tagName}.apk")
                if (apkFile.exists()) apkFile.delete()

                var totalRead = 0L
                val buffer = ByteArray(16384)
                var lastTime = System.currentTimeMillis()
                var bytesSinceLast = 0L

                body.byteStream().use { input ->
                    FileOutputStream(apkFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            totalRead += read
                            bytesSinceLast += read

                            val now = System.currentTimeMillis()
                            val elapsed = now - lastTime
                            if (elapsed >= 300) {
                                val speedMbps = (bytesSinceLast / (1024.0 * 1024.0)) / (elapsed / 1000.0)
                                lastTime = now
                                bytesSinceLast = 0L

                                val mbRead = totalRead / (1024f * 1024f)
                                if (contentLength > 0) {
                                    val frac = (totalRead.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                    val mbTotal = contentLength / (1024f * 1024f)
                                    val pct = (frac * 100).toInt()
                                    val readStr = String.format(java.util.Locale.US, "%.1f", mbRead)
                                    val totalStr = String.format(java.util.Locale.US, "%.1f", mbTotal)
                                    val speedStr = String.format(java.util.Locale.US, "%.1f", speedMbps)
                                    withContext(Dispatchers.Main) {
                                        downloadProgress = frac
                                        downloadStatusText = "Downloading: $pct% • $readStr / $totalStr MB"
                                        downloadSpeedText = "$speedStr MB/s"
                                    }
                                } else {
                                    val readStr = String.format(java.util.Locale.US, "%.1f", mbRead)
                                    val speedStr = String.format(java.util.Locale.US, "%.1f", speedMbps)
                                    withContext(Dispatchers.Main) {
                                        downloadStatusText = "Downloading: $readStr MB"
                                        downloadSpeedText = "$speedStr MB/s"
                                    }
                                }
                            }
                        }
                    }
                }
                response.close()

                withContext(Dispatchers.Main) {
                    downloadProgress = 1f
                    downloadSpeedText = ""
                    downloadStatusText = "Download complete! Opening package installer..."
                    isDownloading = false
                    downloadComplete = true
                    downloadedApkFile = apkFile
                    installApk(context, apkFile)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isDownloading = false
                    downloadError = e.localizedMessage ?: "Download failed: connection error"
                    downloadStatusText = "Download failed."
                    Toast.makeText(context, "Update download failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    BasicAlertDialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        }
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = if (isLandscape) 520.dp else 440.dp)
                .fillMaxWidth(if (isLandscape) 0.78f else 0.94f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF181C19))
                .border(BorderStroke(2.dp, Color(0xFF3C8527)), RoundedCornerShape(8.dp))
        ) {
            // ==========================================
            // TOP HEADER BANNER (NO EMPTY GREY SPACE)
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF131714))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_cubiq_emblem),
                            contentDescription = "Cubiq Launcher",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(BorderStroke(1.dp, Color(0xFF3C8527)), RoundedCornerShape(6.dp))
                        )

                        Column(
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "CUBIQ UPDATE",
                                    color = Color(0xFF55FF55),
                                    fontFamily = MinecraftFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xFF1E3A5F))
                                        .border(BorderStroke(1.dp, Color(0xFF3B82F6)), RoundedCornerShape(3.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = release.tagName.uppercase(),
                                        color = Color(0xFF93C5FD),
                                        fontFamily = MinecraftFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.5.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Text(
                                text = release.title.ifBlank { "New version released on GitHub" },
                                color = Color.White,
                                fontFamily = MinecraftFontFamily,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Close (X) button
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF222823))
                            .border(BorderStroke(1.dp, Color(0xFF333D35)), CircleShape)
                            .clickable {
                                if (isDownloading) {
                                    downloadJob?.cancel()
                                }
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Close",
                            tint = Color(0xFFAAAAAA),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Divider below header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFF2C382E))
            )

            // ==========================================
            // CONTENT BODY & CHANGELOG
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                // Changelog Header Label
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_article_outlined),
                            contentDescription = null,
                            tint = Color(0xFF55FFFF),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "WHAT'S NEW IN THIS VERSION:",
                            color = Color(0xFFCCCCCC),
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        )
                    }

                    if (release.publishedAt.isNotBlank()) {
                        Text(
                            text = release.publishedAt,
                            color = Color(0xFF888888),
                            fontFamily = MinecraftFontFamily,
                            fontSize = 9.5.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Scrollable Changelog Box with constrained height
                val changelogMaxHeight = if (isLandscape) 120.dp else 190.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp, max = changelogMaxHeight)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF0F1210))
                        .border(BorderStroke(1.dp, Color(0xFF263228)), RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScrollWithBar(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val rawBody = release.body.ifBlank { "Performance improvements and bug fixes." }
                        val lines = remember(rawBody) {
                            rawBody.lineSequence()
                                .map { it.trim() }
                                .filter { it.isNotBlank() && !it.startsWith("---") }
                                .toList()
                        }
                        if (lines.isEmpty()) {
                            Text(
                                text = "Performance improvements and bug fixes.",
                                color = Color(0xFFE2E2E2),
                                fontFamily = MinecraftFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        } else {
                            lines.forEach { rawLine ->
                                val isHeading = rawLine.startsWith("#") ||
                                    (rawLine.startsWith("**") && rawLine.endsWith("**"))
                                val cleanText = rawLine
                                    .removePrefix("### ").removePrefix("## ").removePrefix("# ")
                                    .removePrefix("- ").removePrefix("* ").removePrefix("• ")
                                    .replace("**", "")
                                    .replace("`", "")
                                    .trim()
                                if (cleanText.isNotEmpty()) {
                                    if (isHeading) {
                                        Text(
                                            text = cleanText,
                                            color = Color(0xFF55FF55),
                                            fontFamily = MinecraftFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                text = "•",
                                                color = Color(0xFF55FF55),
                                                fontFamily = MinecraftFontFamily,
                                                fontSize = 11.sp
                                            )
                                            Text(
                                                text = cleanText,
                                                color = Color(0xFFE2E2E2),
                                                fontFamily = MinecraftFontFamily,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // ==========================================
                // IN-APP DOWNLOAD PROGRESS SECTION
                // ==========================================
                AnimatedVisibility(visible = isDownloading || downloadComplete || downloadError != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF131714))
                            .border(BorderStroke(1.dp, Color(0xFF28342A)), RoundedCornerShape(4.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = downloadStatusText,
                                color = when {
                                    downloadError != null -> Color(0xFFFF5555)
                                    downloadComplete -> Color(0xFF55FF55)
                                    else -> Color(0xFF55FFFF)
                                },
                                fontFamily = MinecraftFontFamily,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (downloadSpeedText.isNotBlank()) {
                                Text(
                                    text = downloadSpeedText,
                                    color = Color(0xFFFFAA00),
                                    fontFamily = MinecraftFontFamily,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        if (isDownloading) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = Color(0xFF3C8527),
                                trackColor = Color(0xFF242A25)
                            )
                        }

                        if (downloadError != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = downloadError ?: "",
                                color = Color(0xFFFF8888),
                                fontFamily = MinecraftFontFamily,
                                fontSize = 9.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // ==========================================
                // ACTION BUTTONS
                // ==========================================
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when {
                        downloadComplete && downloadedApkFile != null -> {
                            MinecraftButton(
                                onClick = {
                                    installApk(context, downloadedApkFile!!)
                                },
                                style = MinecraftButtonStyle.GREEN,
                                text = "✓ INSTALL UPDATE NOW",
                                fontSize = 11.5.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                            )
                        }

                        isDownloading -> {
                            MinecraftButton(
                                onClick = {
                                    downloadJob?.cancel()
                                    isDownloading = false
                                    downloadStatusText = "Download cancelled."
                                },
                                style = MinecraftButtonStyle.STONE,
                                text = "CANCEL DOWNLOAD",
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                            )
                        }

                        else -> {
                            // Primary Download Action: 100% In-App
                            MinecraftButton(
                                onClick = {
                                    startInAppDownload()
                                },
                                style = MinecraftButtonStyle.GREEN,
                                text = if (downloadError != null) "↻ RETRY IN-APP DOWNLOAD" else "⬇ DOWNLOAD & INSTALL UPDATE",
                                fontSize = 11.5.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                            )

                            // Secondary action: dismiss inside app (never opens browser/GitHub)
                            MinecraftButton(
                                onClick = onDismiss,
                                style = MinecraftButtonStyle.STONE,
                                text = "NOT NOW",
                                fontSize = 10.5.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun installApk(context: Context, apkFile: File) {
    runCatching {
        if (!apkFile.exists() || apkFile.length() <= 0) {
            Toast.makeText(context, "Downloaded APK file not found or empty", Toast.LENGTH_SHORT).show()
            return
        }

        // Check Unknown App Install permission for Android 8.0+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                Toast.makeText(
                    context,
                    "Please allow installation from Cubiq Launcher, then return to install",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
        }

        val authority = "${context.packageName}.provider"
        val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }.onFailure { e ->
        Toast.makeText(context, "Could not open package installer: ${e.message}", Toast.LENGTH_LONG).show()
    }
}
