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

package com.movtery.zalithlauncher.ui.screens.content.elements

import android.app.Activity
import android.net.Uri
import android.os.Build
import android.os.Parcelable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.movtery.zalithlauncher.utils.logging.Logger
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.gif.GifDecoder
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.coroutine.TaskSystem
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.accountErrorText
import com.movtery.zalithlauncher.game.account.auth_server.AuthServerHelper
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.game.account.microsoftLogin
import com.movtery.zalithlauncher.game.plugin.ApkPlugin
import com.movtery.zalithlauncher.game.plugin.natives.NativePluginManager
import com.movtery.zalithlauncher.game.plugin.renderer.RendererPluginManager
import com.movtery.zalithlauncher.game.renderer.RendererInterface
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.game.renderer.renderers.KopperZinkRenderer
import com.movtery.zalithlauncher.game.renderer.renderers.NGGL4ESRenderer
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.hasVulkanBackend
import com.movtery.zalithlauncher.game.version.installed.utils.isBiggerVer
import com.movtery.zalithlauncher.game.version.installed.utils.isLowerVer
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.enums.BackgroundBlur
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.components.ButtonPosition
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.PositionButton
import com.movtery.zalithlauncher.ui.components.PositionFilledTonalButton
import com.movtery.zalithlauncher.ui.components.SimpleAlertDialog
import com.movtery.zalithlauncher.ui.components.VideoPlayer
import com.movtery.zalithlauncher.ui.components.rememberDialogMaxHeight
import com.movtery.zalithlauncher.ui.screens.content.FirstLoginMenu
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import com.movtery.zalithlauncher.utils.canHandlePermission
import com.movtery.zalithlauncher.utils.checkStoragePermissions
import com.movtery.zalithlauncher.utils.file.InvalidFilenameException
import com.movtery.zalithlauncher.utils.file.checkFilenameValidity
import com.movtery.zalithlauncher.utils.hasStoragePermission
import com.movtery.zalithlauncher.utils.image.isGifFile
import com.movtery.zalithlauncher.viewmodel.BackgroundViewModel
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import com.movtery.zalithlauncher.viewmodel.LaunchGameViewModel
import com.movtery.zalithlauncher.viewmodel.sendToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import java.io.File

@Parcelize
sealed interface QuickPlay : Parcelable {
    /** 快速启动游玩存档  仅支持 1.20+ 23w14a+ */
    @Parcelize
    data class Save(val saveName: String): QuickPlay

    /** 快速启动游玩服务器 */
    @Parcelize
    data class Server(val serverAddress: String): QuickPlay
}

sealed interface LaunchGameOperation {
    data object None : LaunchGameOperation
    /** 没有安装版本/没有选中有效版本 */
    data object NoVersion : LaunchGameOperation
    /** 版本名称非法时 */
    data class InvalidVersionName(val th: InvalidFilenameException) : LaunchGameOperation
    /** 没有可用账号 */
    data object NoAccount : LaunchGameOperation

    /** 渲染器可配置，但需要用到文件管理权限 */
    data class RendererNoStoragePermission(
        val renderer: RendererInterface,
        val version: Version,
        val quickPlay: QuickPlay?
    ) : LaunchGameOperation

    /** 当前渲染器不支持选中版本 */
    data class UnsupportedRenderer(
        val renderer: RendererInterface,
        val version: Version,
        val quickPlay: QuickPlay?
    ): LaunchGameOperation

    /** 当前已加载的插件不支持选中的版本 */
    data class UnsupportedPlugins(
        val plugins: List<ApkPlugin>,
        val version: Version,
        val quickPlay: QuickPlay?
    ): LaunchGameOperation

    /** 尝试启动：启动前检查一些东西 */
    data class TryLaunch(
        val version: Version?,
        val quickPlay: QuickPlay? = null
    ) : LaunchGameOperation

    /** 账号凭据已被服务端拒绝，需要重新登录 */
    data class AccountRelogin(
        val account: Account,
        val version: Version,
        val quickPlay: QuickPlay?,
        val logging: Boolean = false,
        val error: Throwable? = null
    ) : LaunchGameOperation

    /** 账号刷新失败，可选择跳过刷新继续启动 */
    data class AccountRefreshFailed(
        val account: Account,
        val error: Throwable,
        val version: Version,
        val quickPlay: QuickPlay?
    ) : LaunchGameOperation

    /** 正式启动 */
    data class RealLaunch(
        val version: Version,
        val quickPlay: QuickPlay?,
        val skipAccountRefresh: Boolean = false
    ) : LaunchGameOperation
}

@Composable
fun LaunchGameOperation(
    activity: Activity,
    eventViewModel: EventViewModel,
    launchGameViewModel: LaunchGameViewModel,
    exitActivity: () -> Unit,
    ensureVulkanSupported: suspend (Version) -> Boolean,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit,
    toAccountManageScreen: (FirstLoginMenu) -> Unit = {},
    toVersionManageScreen: () -> Unit = {},
    navigateToWeb: (String) -> Unit = {},
    backToMain: () -> Unit = {},
    checkIfInWebScreen: () -> Boolean = { false }
) {
    val launchGameOperation by launchGameViewModel.launchGameOperation.collectAsStateWithLifecycle()
    val quickLaunchReadyVersion = remember { mutableStateOf<Version?>(null) }

    quickLaunchReadyVersion.value?.let { readyVer ->
        SimpleAlertDialog(
            title = "Ready to Play!",
            text = "Minecraft ${readyVer.getVersionName()} has been downloaded and optimized for your device.",
            confirmText = "Launch Game",
            onConfirm = {
                quickLaunchReadyVersion.value = null
                launchGameViewModel.tryLaunch(readyVer)
            },
            dismissText = stringResource(R.string.generic_close),
            onDismiss = {
                quickLaunchReadyVersion.value = null
            }
        )
    }

    when (val operation = launchGameOperation) {
        is LaunchGameOperation.None -> {}
        is LaunchGameOperation.NoVersion -> {
            LaunchedEffect(Unit) {
                if (AccountsManager.currentAccountFlow.value == null) {
                    withContext(Dispatchers.IO) {
                        com.movtery.zalithlauncher.game.account.localLogin("Player", null)
                    }
                }
                val latestVer = withContext(Dispatchers.IO) {
                    runCatching {
                        val jsonStr = java.net.URL(com.movtery.zalithlauncher.path.URL_MINECRAFT_VERSION_REPOS).readText()
                        org.json.JSONObject(jsonStr).getJSONObject("latest").getString("release")
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.21.4"
                }
                com.movtery.zalithlauncher.ui.screens.content.minecraft.InstallationDownloadManager.startInstallation(
                    context = activity,
                    name = latestVer,
                    version = latestVer,
                    loader = "Vanilla",
                    iconRes = R.drawable.img_cubiq_emblem,
                    onSuccess = { installedName ->
                        val installedVer: Version? = com.movtery.zalithlauncher.game.version.installed.VersionsManager.versions.value
                            .firstOrNull { it.getVersionName() == installedName }
                            ?: com.movtery.zalithlauncher.game.version.installed.VersionsManager.currentVersion.value
                        if (installedVer != null) {
                            val bestRenderer = com.movtery.zalithlauncher.utils.device.DeviceAutoProfiler
                                .getBestRendererForVersion(activity, latestVer)
                            installedVer.getVersionConfig().apply {
                                renderer = bestRenderer.getUniqueIdentifier()
                                runCatching { saveWithThrowable() }
                            }
                            quickLaunchReadyVersion.value = installedVer
                        }
                    }
                )
                launchGameViewModel.updateOperation(LaunchGameOperation.None)
            }
        }
        is LaunchGameOperation.InvalidVersionName -> {
            val th = operation.th
            SimpleAlertDialog(
                title = stringResource(R.string.versions_manage_invalid),
                text = th.getInvalidSummary(),
                confirmText = stringResource(R.string.generic_cancel),
                onDismiss = {
                    launchGameViewModel.updateOperation(LaunchGameOperation.None)
                }
            )
        }
        is LaunchGameOperation.NoAccount -> {
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    com.movtery.zalithlauncher.game.account.localLogin("Player", null)
                }
                val currentVer = com.movtery.zalithlauncher.game.version.installed.VersionsManager.currentVersion.value
                if (currentVer != null) {
                    launchGameViewModel.updateOperation(LaunchGameOperation.TryLaunch(currentVer))
                } else {
                    launchGameViewModel.updateOperation(LaunchGameOperation.NoVersion)
                }
            }
        }
        is LaunchGameOperation.RendererNoStoragePermission -> {
            LaunchedEffect(Unit) {
                val renderer = operation.renderer
                val version = operation.version
                val quickPlay = operation.quickPlay
                withContext(Dispatchers.Main) {
                    checkStoragePermissions(
                        activity = activity,
                        message = activity.getString(R.string.renderer_version_storage_permissions, renderer.getRendererName()),
                        messageSdk30 = activity.getString(R.string.renderer_version_storage_permissions_sdk30, renderer.getRendererName()),
                        onDialogCancel = {
                            //用户拒绝授权，但仍然允许启动（不过这会导致配置无法读取）
                            launchGameViewModel.updateOperation(LaunchGameOperation.RealLaunch(version, quickPlay))
                        }
                    )
                }
                launchGameViewModel.updateOperation(LaunchGameOperation.None)
            }
        }
        is LaunchGameOperation.UnsupportedRenderer -> {
            val renderer = operation.renderer
            val version = operation.version
            val quickPlay = operation.quickPlay
            val mcVer = version.getVersionInfo()?.minecraftVersion ?: version.getVersionName()
            val fallback = com.movtery.zalithlauncher.game.renderer.Renderers.getRecommendedFallback(mcVer, activity)

            val reason = if (renderer.getUniqueIdentifier() == com.movtery.zalithlauncher.game.renderer.renderers.MobileGluesRenderer.PACKAGE_NAME &&
                !com.movtery.zalithlauncher.game.renderer.renderers.MobileGluesRenderer.isInstalled(activity)
            ) {
                "MobileGlues renderer requires the companion standalone app to be installed on your device."
            } else {
                "The selected renderer '${renderer.getRendererName()}' is incompatible with Minecraft $mcVer (${renderer.getCompatibilityDescription()})."
            }

            SimpleAlertDialog(
                title = "Incompatible Renderer Warning",
                text = "$reason\n\nSuggested Fallback Renderer:\n• ${fallback.getRendererName()} (${fallback.getCompatibilityDescription()})\n\nWould you like to switch to ${fallback.getRendererName()} and launch?",
                confirmText = "Switch & Play",
                onConfirm = {
                    val fallbackId = fallback.getUniqueIdentifier()
                    com.movtery.zalithlauncher.game.renderer.Renderers.setCurrentRenderer(fallbackId)
                    if (version.getVersionConfig().renderer.isEmpty()) {
                        com.movtery.zalithlauncher.setting.AllSettings.renderer.save(fallbackId)
                    }
                    version.getVersionConfig().apply {
                        this.renderer = fallbackId
                        if (this.graphicsApi == com.movtery.zalithlauncher.game.version.installed.GraphicsApi.VULKAN) {
                            this.graphicsApi = com.movtery.zalithlauncher.game.version.installed.GraphicsApi.DEFAULT_OPENGL
                        }
                        runCatching { saveWithThrowable() }
                    }
                    launchGameViewModel.updateOperation(LaunchGameOperation.RealLaunch(version, quickPlay))
                },
                dismissText = stringResource(R.string.generic_cancel),
                onDismiss = {
                    launchGameViewModel.updateOperation(LaunchGameOperation.None)
                }
            )
        }
        is LaunchGameOperation.UnsupportedPlugins -> {
            val plugins = operation.plugins
            val version = operation.version
            val quickPlay = operation.quickPlay
            SimpleAlertDialog(
                title = stringResource(R.string.generic_warning),
                text = stringResource(R.string.plugin_unsupported_warning, plugins.joinToString(", ") { it.appName }),
                confirmText = stringResource(R.string.generic_anyway),
                onConfirm = {
                    launchGameViewModel.updateOperation(LaunchGameOperation.RealLaunch(version, quickPlay))
                },
                onDismiss = {
                    launchGameViewModel.updateOperation(LaunchGameOperation.None)
                }
            )
        }
        is LaunchGameOperation.TryLaunch -> {
            LaunchedEffect(Unit) {
                val version = operation.version ?: run {
                    launchGameViewModel.updateOperation(LaunchGameOperation.NoVersion)
                    return@LaunchedEffect
                }

                try {
                    checkFilenameValidity(version.getVersionName())
                } catch (th: InvalidFilenameException) {
                    launchGameViewModel.updateOperation(LaunchGameOperation.InvalidVersionName(th))
                    return@LaunchedEffect
                }

                val quickPlay = operation.quickPlay

                if (AccountsManager.currentAccountFlow.value == null) {
                    withContext(Dispatchers.IO) {
                        com.movtery.zalithlauncher.game.account.localLogin("Player", null)
                    }
                }
                AccountsManager.currentAccountFlow.value ?: run {
                    launchGameViewModel.updateOperation(LaunchGameOperation.NoAccount)
                    return@LaunchedEffect
                }

                Renderers.setCurrentRenderer(version.getRenderer())
                val currentRenderer = Renderers.getCurrentRenderer()

                val mcVer = version.getVersionInfo()?.minecraftVersion ?: version.getVersionName()

                // Check renderer & hardware compatibility FIRST before any Vulkan eligibility popup
                val rendererType = com.movtery.zalithlauncher.game.renderer.RendererType.fromRendererInterface(currentRenderer)
                val isHardwareUnsupported = !rendererType.isHardwareSupported(activity)
                val isVersionUnsupported = !rendererType.isCompatibleWithVersion(mcVer)
                if (isHardwareUnsupported || isVersionUnsupported || !currentRenderer.isCompatibleWith(mcVer, activity)) {
                    launchGameViewModel.updateOperation(LaunchGameOperation.UnsupportedRenderer(currentRenderer, version, quickPlay))
                    return@LaunchedEffect
                }

                // Check Vulkan only if the selected renderer actually requires Vulkan (e.g., Kopper/Zink)
                val currentRendererId = currentRenderer.getRendererId().lowercase()
                val rendererRequiresVulkan = currentRenderer == KopperZinkRenderer || currentRendererId.contains("zink")
                if (rendererRequiresVulkan) {
                    val isVulkanSupported = ensureVulkanSupported(version)
                    if (!isVulkanSupported) {
                        Logger.warning("LaunchCheck", "Vulkan is not supported for renderer ${currentRenderer.getRendererName()}")
                        launchGameViewModel.updateOperation(LaunchGameOperation.UnsupportedRenderer(currentRenderer, version, quickPlay))
                        return@LaunchedEffect
                    }
                }

                val unsupportedPlugins = NativePluginManager.getCheckedPlugins().filter { plugin ->
                    (plugin.minMCVer?.let { mcVer.isLowerVer(it) } ?: false) ||
                            (plugin.maxMCVer?.let { mcVer.isBiggerVer(it) } ?: false)
                }
                if (unsupportedPlugins.isNotEmpty()) {
                    launchGameViewModel.updateOperation(LaunchGameOperation.UnsupportedPlugins(unsupportedPlugins, version, quickPlay))
                    return@LaunchedEffect
                }

                //为可配置的渲染器检查文件管理权限
                //前提：系统支持这个设置
                if (
                    canHandlePermission &&  !hasStoragePermission &&
                    RendererPluginManager.isConfigurablePlugin(version.getRenderer())
                ) {
                    launchGameViewModel.updateOperation(LaunchGameOperation.RendererNoStoragePermission(currentRenderer, version, quickPlay))
                    return@LaunchedEffect
                }

                // 检查版本文件是否已经下载完成
                val clientJar = version.getClientJar()
                val targetMcVer = version.getVersionInfo()?.minecraftVersion ?: version.getVersionName()
                val inheritedJar = version.getInheritedClientJar(targetMcVer)
                val isDownloaded = (clientJar.exists() && clientJar.length() > 0) || (inheritedJar != null && inheritedJar.exists() && inheritedJar.length() > 0)
                if (!isDownloaded) {
                    android.widget.Toast.makeText(activity, "Version is not downloaded yet! Starting download...", android.widget.Toast.LENGTH_LONG).show()
                    runCatching {
                        val downloadTask = com.movtery.zalithlauncher.game.version.download.MinecraftDownloader(
                            context = activity,
                            version = targetMcVer,
                            customName = version.getVersionName(),
                            gameHome = version.getGameHome(),
                            mode = com.movtery.zalithlauncher.game.version.download.DownloadMode.VERIFY_AND_REPAIR,
                            onError = { }
                        ).getDownloadTask()
                        com.movtery.zalithlauncher.coroutine.TaskSystem.submitTask(downloadTask)
                        com.movtery.zalithlauncher.setting.AllSettings.launcherTaskMenuExpanded.save(true)
                    }
                    launchGameViewModel.updateOperation(LaunchGameOperation.None)
                    return@LaunchedEffect
                }

                //正式启动游戏
                launchGameViewModel.updateOperation(LaunchGameOperation.RealLaunch(version, quickPlay))
            }
        }
        is LaunchGameOperation.AccountRelogin -> {
            if (operation.account.isMicrosoftAccount()) {
                MicrosoftReloginDialog(
                    onDismissRequest = {
                        launchGameViewModel.updateOperation(LaunchGameOperation.None)
                    },
                    onConfirm = {
                        launchGameViewModel.updateOperation(LaunchGameOperation.None)
                        microsoftLogin(
                            context = activity,
                            toWeb = navigateToWeb,
                            backToMain = backToMain,
                            checkIfInWebScreen = checkIfInWebScreen,
                            updateOperation = {},
                            showToast = { text, duration -> eventViewModel.sendToast(text, duration) },
                            submitError = submitError
                        ) {
                            activity.runOnUiThread {
                                launchGameViewModel.updateOperation(
                                    LaunchGameOperation.RealLaunch(
                                        operation.version,
                                        operation.quickPlay
                                    )
                                )
                            }
                        }
                    }
                )
            } else {
                OtherAccountReloginDialog(
                    account = operation.account,
                    logging = operation.logging,
                    error = operation.error,
                    onDismissRequest = {
                        launchGameViewModel.updateOperation(LaunchGameOperation.None)
                    },
                    onConfirm = { password ->
                        launchGameViewModel.updateOperation(operation.copy(logging = true, error = null))
                        AuthServerHelper(
                            baseUrl = operation.account.otherBaseUrl!!,
                            serverName = operation.account.accountType!!,
                            email = operation.account.otherAccount!!,
                            password = password,
                            onSuccess = { acc, _ ->
                                AccountsManager.markSessionValidated(acc)
                                AccountsManager.suspendSaveAccount(acc)
                                activity.runOnUiThread {
                                    launchGameViewModel.updateOperation(
                                        LaunchGameOperation.RealLaunch(
                                            operation.version,
                                            operation.quickPlay)
                                    )
                                }
                            },
                            onFailed = { th ->
                                activity.runOnUiThread {
                                    launchGameViewModel.updateOperation(
                                        operation.copy(
                                            logging = false,
                                            error = th
                                        ))
                                }
                            }
                        ).let { helper ->
                            TaskSystem.submitTask(helper.justLogin(activity, operation.account))
                        }
                    }
                )
            }
        }
        is LaunchGameOperation.AccountRefreshFailed -> {
            val state = operation
            AccountRefreshFailedDialog(
                error = state.error,
                onSkip = {
                    launchGameViewModel.updateOperation(
                        LaunchGameOperation.RealLaunch(
                            state.version,
                            state.quickPlay,
                            skipAccountRefresh = true
                        )
                    )
                },
                onRetry = {
                    launchGameViewModel.updateOperation(LaunchGameOperation.RealLaunch(state.version, state.quickPlay))
                },
                onCancel = {
                    launchGameViewModel.updateOperation(LaunchGameOperation.None)
                }
            )
        }
        is LaunchGameOperation.RealLaunch -> {
            LaunchedEffect(Unit) {
                val version = operation.version
                val quickPlay = operation.quickPlay
                version.apply {
                    offlineAccountLogin = false
                    quickPlaySingle = quickPlay
                }
                launchGameViewModel.start(
                    activity = activity,
                    version = version,
                    exitActivity = exitActivity,
                    submitError = submitError,
                    quickPlay = quickPlay,
                    skipAccountRefresh = operation.skipAccountRefresh
                )
                launchGameViewModel.updateOperation(LaunchGameOperation.None)
            }
        }
    }
}

@Composable
private fun AccountRefreshFailedDialog(
    error: Throwable,
    onSkip: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    com.movtery.zalithlauncher.ui.components.MinecraftDialogContainer(
        onDismissRequest = onCancel
    ) {
        Text(
            text = stringResource(R.string.account_refresh_failed_title),
            color = Color.White,
            fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = com.movtery.zalithlauncher.ui.resolveAndroidString(accountErrorText(error)),
                color = Color(0xFFFF5555),
                fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                fontSize = 12.sp
            )
            Text(
                text = stringResource(R.string.account_refresh_failed_skip_message),
                color = Color(0xFFAAAAAA),
                fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                fontSize = 11.sp
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            com.movtery.zalithlauncher.ui.components.MinecraftButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                onClick = onRetry,
                style = com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle.GREEN,
                text = stringResource(R.string.account_refresh_failed_retry).uppercase(),
                fontSize = 12.sp
            )
            com.movtery.zalithlauncher.ui.components.MinecraftButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                onClick = onSkip,
                style = com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle.STONE,
                text = stringResource(R.string.account_refresh_failed_skip).uppercase(),
                fontSize = 12.sp
            )
            com.movtery.zalithlauncher.ui.components.MinecraftButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                onClick = onCancel,
                style = com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle.STONE,
                text = stringResource(R.string.generic_cancel).uppercase(),
                fontSize = 12.sp
            )
        }
    }
}

/**
 * 启动器背景图片/视频层
 */
@Composable
fun Background(
    viewModel: BackgroundViewModel,
    modifier: Modifier = Modifier,
    allowVideo: Boolean = true
) {
    val blur = AllSettings.backgroundBlur.state
    val opacity = AllSettings.launcherBackgroundOpacity.state
    val backgroundMode = AllSettings.backgroundBlurType.state == BackgroundBlur.Background
    val backgroundBlurEnabled = backgroundMode && blur > 0 && opacity < 100
    val layerCapture = !backgroundMode && blur > 0 && opacity < 100 && viewModel.isValid
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .then(
                if (backgroundBlurEnabled && Build.VERSION.SDK_INT >= 31) {
                    Modifier.blur(blur.dp)
                } else {
                    Modifier
                }
            )
            .backgroundCapture(
                store = viewModel,
                recordContent = layerCapture,
                blurRadiusPx = blur * density.density,
                whiteOverlayAlpha = if (backgroundBlurEnabled) whiteOverlayAlpha(blur) else 0f
            )
    ) {
        if (viewModel.isValid) {
            when {
                viewModel.isVideo && allowVideo -> {
                    VideoPlayer(
                        videoUri = Uri.fromFile(viewModel.backgroundFile),
                        modifier = Modifier.fillMaxSize(),
                        refreshTrigger = viewModel.refreshTrigger,
                        volume = AllSettings.videoBackgroundVolume.state / 100f
                    )
                }
                viewModel.isImage -> {
                    val blurred = viewModel.blurredBackground
                    if (backgroundBlurEnabled && Build.VERSION.SDK_INT < 31 && blurred != null) {
                        Image(
                            bitmap = blurred,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        BackgroundImage(
                            modifier = Modifier.fillMaxSize(),
                            imageFile = viewModel.backgroundFile,
                            refreshTrigger = viewModel.refreshTrigger
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundImage(
    refreshTrigger: Any,
    imageFile: File,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val imageLoader = remember(refreshTrigger) {
        ImageLoader.Builder(context)
            .components { add(GifDecoder.Factory()) }
            .build()
    }
    val request = remember(refreshTrigger) {
        ImageRequest.Builder(context)
            .data(imageFile)
            .allowHardware(false)
            .crossfade(false)
            .build()
    }

    //GIF 的动画帧由绘制 → invalidateSelf → 再绘制的自续循环推进，
    //任何一帧失效丢失都会让动画永久冻结，由帧时钟显式逐帧驱动重绘，保证循环自愈
    val isAnimatedState = remember(refreshTrigger) { mutableStateOf(false) }
    LaunchedEffect(refreshTrigger) {
        isAnimatedState.value = withContext(Dispatchers.IO) {
            imageFile.isGifFile()
        }
    }
    val isAnimated = isAnimatedState.value

    val frameTick = remember { mutableIntStateOf(0) }
    if (isAnimated) {
        LaunchedEffect(Unit) {
            while (isActive) {
                withFrameNanos { }
                frameTick.intValue++
            }
        }
    }

    AsyncImage(
        modifier = modifier.then(
            if (isAnimated) {
                Modifier.drawBehind {
                    frameTick.intValue
                }
            } else {
                Modifier
            }
        ),
        model = request,
        imageLoader = imageLoader,
        contentDescription = null,
        contentScale = ContentScale.Crop
    )
}