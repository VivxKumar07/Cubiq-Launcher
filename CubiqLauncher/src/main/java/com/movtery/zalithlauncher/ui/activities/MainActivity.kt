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

package com.movtery.zalithlauncher.ui.activities

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import java.util.Locale
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.firstOrNull
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.movtery.guide.GuideHost
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.context.COPY_LABEL_LINK
import com.movtery.zalithlauncher.context.getFileName
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.coroutine.TaskSystem
import com.movtery.zalithlauncher.filemanager.FileManagerLauncher
import com.movtery.zalithlauncher.filemanager.events.FileManagerEvent
import com.movtery.zalithlauncher.filemanager.events.FileManagerEventRegistrar
import com.movtery.zalithlauncher.game.control.ControlManager
import com.movtery.zalithlauncher.game.path.getVersionsHome
import com.movtery.zalithlauncher.game.plugin.PluginLoader
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.notification.NotificationManager
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.path.URL_SUPPORT
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.base.BaseAppCompatActivity
import com.movtery.zalithlauncher.ui.base.ObserveFullScreenSetting
import com.movtery.zalithlauncher.ui.buildAppendedText
import com.movtery.zalithlauncher.ui.components.SimpleAlertDialog
import com.movtery.zalithlauncher.ui.guide.NextTipLabel
import com.movtery.zalithlauncher.ui.guide.rememberAppGuides
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.content.elements.Background
import com.movtery.zalithlauncher.ui.screens.content.elements.LaunchGameOperation
import com.movtery.zalithlauncher.ui.screens.content.elements.TitleTaskFlowDialog
import com.movtery.zalithlauncher.ui.screens.content.navigateToLogView
import com.movtery.zalithlauncher.ui.screens.content.navigateToWeb
import com.movtery.zalithlauncher.ui.screens.main.MainScreen
import com.movtery.zalithlauncher.ui.screens.main.crashlogs.LogShareMenu
import com.movtery.zalithlauncher.ui.screens.main.crashlogs.LogShareMenuOperation
import com.movtery.zalithlauncher.ui.screens.main.crashlogs.ShareLinkOperation
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.StageBackdrop
import com.movtery.zalithlauncher.ui.theme.ZalithLauncherTheme
import com.movtery.zalithlauncher.ui.sound.CubiqUiAudio
import com.movtery.zalithlauncher.ui.sound.LobbyAudioEngine
import com.movtery.zalithlauncher.ui.components.CubiqLobbyBackground
import com.movtery.zalithlauncher.ui.theme.festivals.FestivalEffects
import com.movtery.zalithlauncher.ui.theme.festivals.FestivalTapObserver
import com.movtery.zalithlauncher.ui.theme.showThemed
import com.movtery.zalithlauncher.ui.toAndroidString
import com.movtery.zalithlauncher.ui.vulkan_checker.VCOperation
import com.movtery.zalithlauncher.ui.vulkan_checker.VulkanChecker
import com.movtery.zalithlauncher.upgrade.TooFrequentOperationException
import com.movtery.zalithlauncher.utils.compareLangTag
import com.movtery.zalithlauncher.utils.copyText
import com.movtery.zalithlauncher.utils.festival.getTodayFestivals
import com.movtery.zalithlauncher.utils.file.shareFile
import com.movtery.zalithlauncher.utils.isChinese
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.network.openLink
import com.movtery.zalithlauncher.utils.network.openLinkInternal
import com.movtery.zalithlauncher.utils.string.getMessageOrToString
import com.movtery.zalithlauncher.viewmodel.BackgroundViewModel
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import com.movtery.zalithlauncher.viewmodel.LaunchGameViewModel
import com.movtery.zalithlauncher.viewmodel.LauncherUpgradeOperation
import com.movtery.zalithlauncher.viewmodel.LauncherUpgradeViewModel
import com.movtery.zalithlauncher.viewmodel.LogShareViewModel
import com.movtery.zalithlauncher.viewmodel.LogsUploadViewModel
import com.movtery.zalithlauncher.viewmodel.ModpackConfirmUseMobileDataOperation
import com.movtery.zalithlauncher.viewmodel.ModpackImportOperation
import com.movtery.zalithlauncher.viewmodel.ModpackImportViewModel
import com.movtery.zalithlauncher.viewmodel.ModpackVersionNameOperation
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel
import com.movtery.zalithlauncher.viewmodel.VulkanCheckerViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration

private const val TAG = "MainActivity"

@AndroidEntryPoint
class MainActivity : BaseAppCompatActivity() {
    private fun isTabletOrEmulator(context: Context): Boolean {
        val config = context.resources.configuration
        val isTablet = config.smallestScreenWidthDp >= 600 ||
            (config.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK) >= Configuration.SCREENLAYOUT_SIZE_LARGE
        val isEmulator = Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.startsWith("unknown") ||
            Build.MODEL.contains("google_sdk", ignoreCase = true) ||
            Build.MODEL.contains("Emulator", ignoreCase = true) ||
            Build.MODEL.contains("Android SDK", ignoreCase = true) ||
            Build.MANUFACTURER.contains("Genymotion", ignoreCase = true) ||
            Build.HARDWARE.contains("goldfish", ignoreCase = true) ||
            Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
            Build.PRODUCT.contains("sdk", ignoreCase = true) ||
            Build.PRODUCT.contains("emulator", ignoreCase = true)
        return isTablet || isEmulator
    }

    override fun isFullScreenActivity(): Boolean {
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return isLandscape && AllSettings.launcherFullScreen.getValue()
    }

    override fun isIgnoreNotch(): Boolean {
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return isLandscape && AllSettings.launcherFullScreen.getValue()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshFullscreen()
        refreshIgnoreNotch()
    }

    private var isMainResumed by mutableStateOf(false)

    override fun onResume() {
        super.onResume()
        isMainResumed = true
        refreshFullscreen()
        refreshIgnoreNotch()
        ControlManager.checkDefaultAndRefresh(this@MainActivity)
        com.movtery.zalithlauncher.game.horizon.HorizonManager.consumeLastError(this)?.let { horizonErr ->
            errorViewModel.showError(
                ErrorViewModel.ThrowableMessage(
                    title = androidText("Minecraft Cubiq Edition Crashed"),
                    message = androidText(horizonErr)
                )
            )
        }
    }

    override fun onPause() {
        isMainResumed = false
        val cs = CubiqCustomizationManager.state
        CubiqUiAudio.lobbyEngine?.syncConfig(
            enabled = cs.musicEnabled,
            selectedStation = cs.musicStation,
            volumePct = cs.musicVolumePct,
            isResumed = false,
        )
        super.onPause()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        FestivalTapObserver.observe(event)
        return super.dispatchTouchEvent(event)
    }

    /**
     * 屏幕堆栈管理ViewModel
     */
    private val screenBackStackModel: ScreenBackStackViewModel by viewModels()

    /**
     * 启动游戏ViewModel
     */
    private val launchGameViewModel: LaunchGameViewModel by viewModels()

    /**
     * 错误信息ViewModel
     */
    private val errorViewModel: ErrorViewModel by viewModels()

    /**
     * 与Compose交互的事件ViewModel
     */
    val eventViewModel: EventViewModel by viewModels()

    /**
     * 启动器背景内容管理 ViewModel
     */
    val backgroundViewModel: BackgroundViewModel by viewModels()

    /**
     * 整合包导入 ViewModel
     */
    val modpackImportViewModel: ModpackImportViewModel by viewModels()

    /**
     * 启动器更新状态 ViewModel
     */
    val launcherUpgradeViewModel: LauncherUpgradeViewModel by viewModels()

    /**
     * 游戏日志分享菜单 ViewModel
     */
    private val logShareViewModel: LogShareViewModel by viewModels()

    /**
     * 游戏日志上传 ViewModel
     */
    private val logsUploadViewModel: LogsUploadViewModel by viewModels()

    /**
     * Vulkan检测状态 ViewModel
     */
    private val vulkanCheckerViewModel: VulkanCheckerViewModel by viewModels()

    /**
     * 是否开启捕获按键模式
     */
    private var isCaptureKey = false

    /**
     * 文件管理器事件监听
     */
    private var fmEventRegistrar: FileManagerEventRegistrar? = null

    /**
     * Cubiq Open Link Dialog State
     */
    var openLinkTarget by mutableStateOf<Pair<String, String?>?>(null)
        internal set

    fun showOpenLink(link: String, dataType: String? = null) {
        openLinkTarget = link to dataType
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Apply saved orientation lock, defaulting to landscape mode
        val savedOrientation = AllSettings.launcherOrientationLock.getValue()
        if (savedOrientation == "portrait") {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        //处理外部导入
        val isImporting = handleImportIfNeeded(intent)

        //加载渲染器
        Renderers.init()
        //加载插件
        PluginLoader.loadAllPlugins(this, false)
        refreshData()

        //注册文件管理器事件监听
        fmEventRegistrar = FileManagerEventRegistrar(this, ::onFileManagerEvent).also { it.start() }

        // Initialize customization store, click sounds & lobby music
        CubiqCustomizationManager.init(this)
        com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.init(this)
        CubiqUiAudio.installClickHook()
        if (CubiqUiAudio.lobbyEngine == null) {
            CubiqUiAudio.lobbyEngine = LobbyAudioEngine(applicationContext, lifecycleScope)
        }
        lifecycleScope.launch(Dispatchers.IO) {
            com.movtery.zalithlauncher.ui.screens.content.minecraft.MillidaWardrobeCatalog.restoreSavedWardrobe(applicationContext)
        }

        //初始化通知管理（创建渠道）
        NotificationManager.initManager(this)

        val isDirectShortcut = intent?.getBooleanExtra("EXTRA_DIRECT_LAUNCH_RUST", false) == true ||
            !intent?.getStringExtra("EXTRA_DIRECT_LAUNCH_VERSION").isNullOrBlank()

        //检查更新 via CubiqGitHubManager (in-app download & install only; skip on direct shortcut launch)
        if (!isImporting && !isDirectShortcut) {
            com.movtery.zalithlauncher.game.versioninfo.CubiqGitHubManager.fetchReleases()
        }

        //错误信息展示
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                errorViewModel.errorEvents.collect { tm ->
                    errorViewModel.showErrorDialog(
                        context = this@MainActivity,
                        tm = tm
                    )
                }
            }
        }

        //事件处理
        lifecycleScope.launch {
            eventViewModel.events.collect { event ->
                when (event) {
                    is EventViewModel.Event.Key.StartKeyCapture -> {
                        Logger.info("CollectEvent", "Start key capture!")
                        isCaptureKey = true
                    }
                    is EventViewModel.Event.Key.StopKeyCapture -> {
                        Logger.info("CollectEvent", "Stop key capture!")
                        isCaptureKey = false
                    }
                    is EventViewModel.Event.OpenLink -> {
                        val url = event.url
                        withContext(Dispatchers.Main) {
                            this@MainActivity.showOpenLink(url)
                        }
                    }
                    is EventViewModel.Event.CheckUpdate -> {
                        checkUpdate()
                    }
                    is EventViewModel.Event.KeepScreen -> {
                        keepScreen(event.on)
                    }
                    is EventViewModel.Event.ImportControls -> {
                        importControlFiles(event.uris)
                    }
                    is EventViewModel.Event.DownloadPlugins -> {
                        showDownloadPlugins(event.link)
                    }
                    is EventViewModel.Event.Launch.Game -> {
                        launchGameViewModel.tryLaunch(event.version)
                    }
                    is EventViewModel.Event.Launch.PlayServer -> {
                        launchGameViewModel.quickPlayServer(event.version, event.address)
                    }
                    is EventViewModel.Event.Launch.PlaySave -> {
                        launchGameViewModel.quickPlaySave(event.version, event.saveName)
                    }
                    is EventViewModel.Event.LogShare.ShareGameLog -> {
                        val file = event.logFile
                        if (file.exists()) {
                            logsUploadViewModel.check(file)
                            logShareViewModel.openMenu(file)
                        }
                    }
                    is EventViewModel.Event.VulkanCheck -> {
                        checkVulkan(event.version)
                    }
                    is EventViewModel.Event.ShowToast -> {
                        Toast.makeText(
                            this@MainActivity,
                            event.text.toAndroidString(this@MainActivity),
                            event.duration
                        ).show()
                    }
                    is EventViewModel.Event.OpenFileManager -> {
                        FileManagerLauncher.launch(
                            context = this@MainActivity,
                            rootPath = event.rootPath,
                            currentPath = event.currentPath,
                            logsDir = PathManager.DIR_LAUNCHER_LOGS.absolutePath
                        )
                    }
                    else -> {
                        //忽略
                    }
                }
            }
        }

        val finishedGame = AllSettings.finishedGame
        val showSponsorship = AllSettings.showSponsorship

        val festivals = getTodayFestivals(
            containsChinese = isChinese(this@MainActivity)
        )

        // Direct Shortcut Launch Handler
        handleShortcutLaunch(intent)

        val fromGameExit = intent?.getBooleanExtra("FROM_GAME_EXIT", false) == true

        setContent {
            val customState = CubiqCustomizationManager.state
            var showOpeningIntro by androidx.compose.runtime.remember { mutableStateOf(!fromGameExit) }
            LaunchedEffect(Unit) {
                com.movtery.zalithlauncher.social.CubiqCloudSync.pullAndApply(applicationContext)
                com.movtery.zalithlauncher.ui.screens.content.minecraft.MillidaWardrobeCatalog.restoreSavedWardrobe(
                    applicationContext
                )
            }
            LaunchedEffect(
                customState.musicEnabled,
                customState.musicStation,
                customState.musicVolumePct,
                isMainResumed,
                showOpeningIntro,
            ) {
                CubiqUiAudio.lobbyEngine?.syncConfig(
                    enabled = customState.musicEnabled,
                    selectedStation = customState.musicStation,
                    volumePct = customState.musicVolumePct,
                    isResumed = isMainResumed && !showOpeningIntro,
                )
            }

            ZalithLauncherTheme(
                backgroundViewModel = backgroundViewModel,
                festivals = festivals
            ) {
                ObserveFullScreenSetting(AllSettings.launcherFullScreen.state)

                Box(modifier = Modifier.fillMaxSize()) {
                    Background(
                        modifier = Modifier.fillMaxSize(),
                        viewModel = backgroundViewModel
                    )
                    CubiqLobbyBackground(
                        state = customState,
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (customState.festiveScene != com.movtery.zalithlauncher.ui.theme.FestiveScene.OFF || customState.festiveSnowEnabled) {
                        com.movtery.zalithlauncher.ui.components.FestiveLayer(
                            scene = if (customState.festiveScene != com.movtery.zalithlauncher.ui.theme.FestiveScene.OFF) {
                                customState.festiveScene
                            } else {
                                com.movtery.zalithlauncher.ui.theme.FestiveScene.NEW_YEAR
                            },
                            snow = customState.festiveSnowEnabled,
                            motionOn = customState.wallpaperMotionOn,
                            santaPalette = customState.isSantaThemeActive,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    MainScreen(
                        screenBackStackModel = screenBackStackModel,
                        eventViewModel = eventViewModel,
                        modpackImportViewModel = modpackImportViewModel,
                        submitError = {
                            errorViewModel.showError(it)
                        }
                    )

                    com.movtery.zalithlauncher.ui.components.CubiqScreenWaveOverlay(
                        routeKey = Triple(
                            screenBackStackModel.mainScreen.currentKey,
                            com.movtery.zalithlauncher.ui.screens.content.LauncherNavState.selectedBottomNav,
                            com.movtery.zalithlauncher.ui.screens.content.LauncherNavState.activeTab,
                        ),
                        accentKey = "${customState.themePackId}:${customState.accentId}:${customState.customAccentHex}",
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (customState.isNewYearThemeActive) {
                        com.movtery.zalithlauncher.ui.components.NewYear2027FireworkBurstOverlay(
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    //节日彩蛋效果层
                    FestivalEffects(
                        modifier = Modifier.fillMaxSize(),
                        festivals = festivals
                    )

                    if (com.movtery.zalithlauncher.ui.screens.content.horizon.HorizonSettingsOverlayState.isOpen) {
                        com.movtery.zalithlauncher.ui.screens.content.horizon.HorizonSettingsDialog(
                            onDismissRequest = {
                                com.movtery.zalithlauncher.ui.screens.content.horizon.HorizonSettingsOverlayState.isOpen = false
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(900f),
                        )
                    }

                    if (!customState.onboardingCompleted) {
                        com.movtery.zalithlauncher.ui.screens.content.CubiqOnboardingOverlay(
                            onFinished = { CubiqCustomizationManager.markOnboardingCompleted() },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    if (showOpeningIntro) {
                        com.movtery.zalithlauncher.ui.components.CubiqOpeningIntroOverlay(
                            onFinished = { showOpeningIntro = false },
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(999f),
                        )
                    }

                    // Instant fullscreen loading screen while Horizon/Rust Edition prepares files before HorizonActivity opens
                    val isHorizonLaunching by com.movtery.zalithlauncher.game.horizon.HorizonManager.launchInProgress.collectAsStateWithLifecycle()
                    if (isHorizonLaunching) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(950f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.art_mounts_of_mayhem),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.55f)),
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Text(
                                    text = "Cubiq Launcher",
                                    color = Color.White,
                                    fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = TextUnit(32f, TextUnitType.Sp),
                                )
                                Text(
                                    text = "Minecraft Cubiq Edition",
                                    color = Color(0xFFD0D0D0),
                                    fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                                    fontSize = TextUnit(18f, TextUnitType.Sp),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                com.movtery.zalithlauncher.ui.components.MinecraftPixelDonutSpinner(size = 38.dp)
                                Text(
                                    text = "Initializing game engine...",
                                    color = Color(0xFFA0A0A0),
                                    fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                                    fontSize = TextUnit(13f, TextUnitType.Sp),
                                )
                            }
                        }
                    }

                    //启动游戏操作流程
                    LaunchGameOperation(
                        activity = this@MainActivity,
                        eventViewModel = eventViewModel,
                        launchGameViewModel = launchGameViewModel,
                        exitActivity = {
                            this@MainActivity.finish()
                        },
                        ensureVulkanSupported = vulkanCheckerViewModel::ensureSupported,
                        submitError = {
                            errorViewModel.showError(it)
                        },
                        toAccountManageScreen = { menu ->
                            com.movtery.zalithlauncher.ui.screens.content.LauncherNavState.selectedBottomNav = 3
                            com.movtery.zalithlauncher.ui.screens.content.LauncherNavState.activeTab = -1
                            screenBackStackModel.mainScreen.clearWith(NormalNavKey.LauncherMain)
                        },
                        toVersionManageScreen = {
                            com.movtery.zalithlauncher.ui.screens.content.LauncherNavState.selectedBottomNav = 1
                            com.movtery.zalithlauncher.ui.screens.content.LauncherNavState.activeTab = 0
                            screenBackStackModel.mainScreen.clearWith(NormalNavKey.LauncherMain)
                        },
                        navigateToWeb = { url ->
                            screenBackStackModel.mainScreen.backStack.navigateToWeb(url)
                        },
                        backToMain = {
                            screenBackStackModel.mainScreen.clearWith(NormalNavKey.LauncherMain)
                        },
                        checkIfInWebScreen = {
                            screenBackStackModel.mainScreen.currentKey is NormalNavKey.WebScreen
                        }
                    )

                    //启动游戏流程展示
                    val launchFlow by launchGameViewModel.launchFlow.collectAsStateWithLifecycle()
                    val flow = launchFlow
                    if (flow != null) {
                        val launchTasks by flow.tasksFlow.collectAsStateWithLifecycle()
                        TitleTaskFlowDialog(
                            title = stringResource(R.string.main_launch_game),
                            tasks = launchTasks,
                            onCancel = {
                                launchGameViewModel.cancel()
                            }
                        )
                    }

                    // Cubiq Open Link Confirmation Dialog
                    val openLink = openLinkTarget
                    if (openLink != null) {
                        val (link, dataType) = openLink
                        com.movtery.zalithlauncher.ui.components.OpenLinkDialog(
                            link = link,
                            onConfirm = {
                                openLinkTarget = null
                                openLinkInternal(link, dataType)
                            },
                            onCopy = {
                                com.movtery.zalithlauncher.utils.copyText(com.movtery.zalithlauncher.context.COPY_LABEL_LINK, link, this@MainActivity)
                                openLinkTarget = null
                            },
                            onDismiss = {
                                openLinkTarget = null
                            }
                        )
                    }
                }

                //显示赞助支持的小弹窗
                if (!isImporting && finishedGame.state >= 100 && showSponsorship.state) {
                    SimpleAlertDialog(
                        title = stringResource(R.string.about_sponsor),
                        text = stringResource(R.string.game_saponsorship_finished_game, finishedGame.state),
                        dismissText = stringResource(R.string.generic_close),
                        onDismiss = {
                            showSponsorship.save(false)
                        },
                        onConfirm = {
                            showSponsorship.save(false)
                            eventViewModel.sendEvent(
                                EventViewModel.Event.OpenLink(URL_SUPPORT)
                            )
                        }
                    )
                }

                ModpackImportOperation(
                    operation = modpackImportViewModel.importOperation,
                    changeOperation = { modpackImportViewModel.importOperation = it },
                    importer = modpackImportViewModel.importer,
                    onCancel = {
                        modpackImportViewModel.cancel()
                        lifecycleScope.launch {
                            keepScreen(false)
                        }
                    }
                )

                //用户确认版本名称 操作流程
                ModpackVersionNameOperation(
                    operation = modpackImportViewModel.versionNameOperation,
                    onConfirmVersionName = { name ->
                        modpackImportViewModel.confirmVersionName(name)
                    },
                    onCancel = {
                        modpackImportViewModel.cancel()
                    }
                )

                //用户确认使用移动网络 操作流程
                ModpackConfirmUseMobileDataOperation(
                    operation = modpackImportViewModel.confirmMobileDataOperation,
                    onConfirmUse = { use ->
                        modpackImportViewModel.confirmUseMobileData(use)
                    }
                )

                //游戏日志分享菜单
                val logFile = logShareViewModel.currentLogFile
                if (logShareViewModel.showMenu && logFile != null) {
                    LogShareMenu(
                        operation = LogShareMenuOperation.ShowMenu,
                        onChange = { operation ->
                            if (operation == LogShareMenuOperation.None) {
                                logShareViewModel.closeMenu()
                            }
                        },
                        onView = {
                            screenBackStackModel.mainScreen.backStack.navigateToLogView(
                                logPath = logFile.absolutePath
                            )
                            logShareViewModel.closeMenu()
                        },
                        onShare = {
                            shareFile(this@MainActivity, logFile)
                            logShareViewModel.closeMenu()
                        },
                        canUpload = logsUploadViewModel.canUpload,
                        onUpload = {
                            logsUploadViewModel.operation = ShareLinkOperation.Tip
                            logShareViewModel.closeMenu()
                        }
                    )
                }

                ShareLinkOperation(
                    operation = logsUploadViewModel.operation,
                    onChange = { logsUploadViewModel.operation = it },
                    onUploadChancel = { logsUploadViewModel.cancel() },
                    onUpload = {
                        logFile?.let { file ->
                            logsUploadViewModel.upload(file) { link ->
                                openLink(link)
                                copyText(COPY_LABEL_LINK, link, this@MainActivity)
                            }
                        }
                    }
                )

                // Cubiq Launcher In-App Update Dialog (downloads & installs APK directly inside the launcher)
                val cubiqUpdate by com.movtery.zalithlauncher.game.versioninfo.CubiqGitHubManager.newUpdate.collectAsStateWithLifecycle()
                cubiqUpdate?.let { release ->
                    com.movtery.zalithlauncher.ui.screens.content.elements.CubiqUpdateDialog(
                        release = release,
                        onDismiss = {
                            com.movtery.zalithlauncher.game.versioninfo.CubiqGitHubManager.dismissUpdate(ignoreForVersion = true)
                        }
                    )
                }

                val vcOperation by vulkanCheckerViewModel.vcOperation.collectAsStateWithLifecycle()
                VulkanChecker(
                    operation = vcOperation,
                    onChange = {
                        vulkanCheckerViewModel.changeOperation(it)
                    },
                    startCheck = { version ->
                        eventViewModel.sendEvent(
                            EventViewModel.Event.VulkanCheck(version)
                        )
                    },
                    confirmResult = {
                        vulkanCheckerViewModel.resumeCont()
                    }
                )

            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutLaunch(intent)
        handleImportIfNeeded(intent)
        // 重载渲染器
        Renderers.init(true)
        // 重载插件
        PluginLoader.loadAllPlugins(this, true)
    }

    override fun onDestroy() {
        CubiqUiAudio.lobbyEngine?.release()
        CubiqUiAudio.lobbyEngine = null
        fmEventRegistrar?.stop()
        fmEventRegistrar = null
        super.onDestroy()
    }

    /**
     * 文件管理器文件变更事件处理
     */
    private fun onFileManagerEvent(event: FileManagerEvent) {
        val versionsHome = File(getVersionsHome()).absolutePath
        val touchesVersions = event.changedDirs.any { dir ->
            val normalized = File(dir).absolutePath
            normalized == versionsHome || normalized.startsWith("$versionsHome${File.separator}")
        }
        if (touchesVersions) {
            VersionsManager.refresh("[FileManager] ${event.type.name}")
        }
    }

    /**
     * 检查设备 Vulkan 支持情况
     */
    private suspend fun checkVulkan(version: Version) {
        withContext(Dispatchers.Main) {
            val (result, useTurnip) = vulkanCheckerViewModel.check(version)
            vulkanCheckerViewModel.changeOperation(VCOperation.Result(result, useTurnip))
        }
    }

    /**
     * 检查启动器更新
     */
    private fun checkUpdate() {
        lifecycleScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, getString(R.string.generic_in_progress), Toast.LENGTH_SHORT).show()
            }
            com.movtery.zalithlauncher.game.versioninfo.CubiqGitHubManager.checkManually()
                .onSuccess { release ->
                    if (release == null) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@MainActivity, getString(R.string.upgrade_is_latest), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .onFailure {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, getString(R.string.upgrade_get_remote_failed), Toast.LENGTH_SHORT).show()
                    }
                }
        }
    }

    /**
     * 是否保持屏幕不熄屏
     */
    private suspend fun keepScreen(on: Boolean) {
        withContext(Dispatchers.Main) {
            window?.apply {
                if (on) {
                    addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
    }

    /**
     * 弹出下载插件的链接提示对话框
     */
    private suspend fun showDownloadPlugins(link: EventViewModel.Event.DownloadPlugins.Links) {
        //匹配当前系统语言可见的网盘链接
        val locale = Locale.getDefault()
        val cloudDrive = link.cloudDrives.sortedByDescending {
            it.language.contains("_")
        }.find { drive ->
            locale.compareLangTag(drive.language)
        }

        withContext(Dispatchers.Main) {
            val builder = MaterialAlertDialogBuilder(this@MainActivity)
                .setTitle(R.string.plugin_download_title)
                .setMessage(R.string.plugin_download_summary)
                .setPositiveButton("Github") { dialog, _ ->
                    openLinkInternal(link.github)
                    dialog.dismiss()
                }

            cloudDrive?.link?.let { link ->
                builder.setNegativeButton(R.string.upgrade_cloud_drive) { dialog, _ ->
                    openLinkInternal(link)
                    dialog.dismiss()
                }
            }

            builder.showThemed()
        }
    }

    /**
     * 导入控制布局
     */
    private fun importControlFiles(uris: List<Uri>) {
        fun showError(
            title: AndroidStringText = androidText(R.string.control_manage_import_failed),
            message: AndroidStringText
        ) {
            errorViewModel.showError(
                ErrorViewModel.ThrowableMessage(
                    title = title,
                    message = message
                )
            )
        }
        TaskSystem.submitTask(
            Task.runTask(
                dispatcher = Dispatchers.IO,
                task = {
                    var done = false
                    uris.forEach { uri ->
                        val targetFileName = getFileName(uri)
                        val inputStream = contentResolver.openInputStream(uri) ?: run {
                            showError(message = androidText(R.string.multirt_runtime_import_failed_input_stream))
                            return@forEach
                        }
                        ControlManager.importControl(
                            inputStream = inputStream,
                            targetFileName = targetFileName,
                            onSerializationError = {
                                showError(
                                    message = buildAppendedText {
                                        append(R.string.control_manage_import_failed_to_parse)
                                        append("\n")
                                        append(it.getMessageOrToString())
                                    }
                                )
                            },
                            catchedError =  {
                                showError(message = androidText(it.getMessageOrToString()))
                            },
                            onFinished = {
                                done = true
                            }
                        )
                    }
                    ControlManager.refresh()
                    if (done) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                this@MainActivity,
                                getString(R.string.generic_done),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            )
        )
    }

    /**
     * 处理外部导入
     * @return 是否有导入任务正在进行中
     */
    private fun handleImportIfNeeded(intent: Intent?): Boolean {
        if (intent == null) return false

        val type = intent.getStringExtra(EXTRA_IMPORT_TYPE) ?: return false

        val importing = when (type) {
            IMPORT_TYPE_MODPACK -> handleModpackImport(intent)
            IMPORT_TYPE_CONTROLS -> handleControlsImport(intent)
            else -> false
        }

        intent.removeExtra(EXTRA_IMPORT_TYPE)
        return importing
    }

    /**
     * @return 是否已经触发了整合包导入程序
     */
    private fun handleModpackImport(intent: Intent): Boolean {
        val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_IMPORT_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_IMPORT_URI)
        }
        if (uri != null) {
            modpackImportViewModel.import(
                context = this@MainActivity,
                uri = uri,
                onStart = {
                    lifecycleScope.launch {
                        keepScreen(true)
                    }
                },
                onStop = {
                    lifecycleScope.launch {
                        keepScreen(false)
                    }
                }
            )
        }
        return uri != null
    }

    /**
     * @return 是否已经触发了控制布局导入程序
     */
    private fun handleControlsImport(intent: Intent): Boolean {
        val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_IMPORT_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_IMPORT_URI)
        }
        if (uri != null) {
            importControlFiles(listOf(uri))
        }
        return uri != null
    }

    private fun handleShortcutLaunch(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra("EXTRA_DIRECT_LAUNCH_RUST", false)) {
            intent.removeExtra("EXTRA_DIRECT_LAUNCH_RUST")
            com.movtery.zalithlauncher.game.horizon.HorizonManager.launchHorizon(this)
            return
        }
        val targetVer = intent.getStringExtra("EXTRA_DIRECT_LAUNCH_VERSION")
        if (!targetVer.isNullOrBlank()) {
            intent.removeExtra("EXTRA_DIRECT_LAUNCH_VERSION")
            lifecycleScope.launch {
                val versionsFlow = com.movtery.zalithlauncher.game.version.installed.VersionsManager.versions
                var version = versionsFlow.value.find { it.getVersionName() == targetVer }
                if (version == null) {
                    com.movtery.zalithlauncher.game.version.installed.VersionsManager.refresh("ShortcutLaunch")
                    val waited = kotlinx.coroutines.withTimeoutOrNull(5000L) {
                        versionsFlow.firstOrNull { list ->
                            list.any { it.getVersionName() == targetVer } ||
                                (!com.movtery.zalithlauncher.game.version.installed.VersionsManager.isRefreshing.value && list.isNotEmpty())
                        }
                    } ?: versionsFlow.value
                    version = waited.find { it.getVersionName() == targetVer } ?: waited.firstOrNull()
                }
                if (version != null) {
                    launchGameViewModel.tryLaunch(version)
                }
            }
        }
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isCaptureKey) {
            Logger.info(TAG, "Capture key event: $event")
            eventViewModel.sendEvent(EventViewModel.Event.Key.OnKeyDown(event))
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}