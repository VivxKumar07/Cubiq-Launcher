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



package com.movtery.zalithlauncher.setting



import android.os.Build

import androidx.compose.ui.geometry.Offset

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.graphics.toArgb

import com.materialkolor.PaletteStyle

import com.movtery.layer_controller.utils.snap.SnapMode

import com.movtery.zalithlauncher.BuildKeys

import com.movtery.zalithlauncher.game.download.assets.platform.Platform

import com.movtery.zalithlauncher.game.path.GamePathManager

import com.movtery.zalithlauncher.game.version.installed.GraphicsApi

import com.movtery.zalithlauncher.setting.enums.ActionMenuSide

import com.movtery.zalithlauncher.setting.enums.AppLanguage

import com.movtery.zalithlauncher.setting.enums.AudioBackend

import com.movtery.zalithlauncher.setting.enums.BackgroundBlur

import com.movtery.zalithlauncher.setting.enums.DarkMode

import com.movtery.zalithlauncher.setting.enums.GamepadInputMode

import com.movtery.zalithlauncher.setting.enums.GestureActionType

import com.movtery.zalithlauncher.setting.enums.MirrorSourceType

import com.movtery.zalithlauncher.setting.enums.MouseControlMode

import com.movtery.zalithlauncher.setting.enums.PowerProfile

import com.movtery.zalithlauncher.setting.enums.ResolutionRule

import com.movtery.zalithlauncher.ui.control.HotbarRule

import com.movtery.zalithlauncher.ui.control.gamepad.JoystickMode

import com.movtery.zalithlauncher.ui.control.mouse.CENTER_HOTSPOT

import com.movtery.zalithlauncher.ui.control.mouse.CursorHotspot

import com.movtery.zalithlauncher.ui.control.mouse.LEFT_TOP_HOTSPOT

import com.movtery.zalithlauncher.ui.theme.ColorThemeType

import com.movtery.zalithlauncher.utils.animation.TransitionAnimationType



object AllSettings : SettingsRegistry() {

    //Renderer

    /**

     * 全局渲染器 (默认 Krypton Wrapper)

     */

    val renderer = stringSetting("renderer", "e7b90ed6-e518-4d4e-93dc-5c7133cd5b31")



    /**

     * Vulkan 驱动器

     */

    val vulkanDriver = stringSetting("vulkanDriver", "default turnip")



    /**

     * 图形 API（Minecraft 26.2+）

     */

    val graphicsApi = enumSetting("graphicsApi", GraphicsApi.DEFAULT_OPENGL)



    /**

     * 分辨率

     */

    val resolutionRatio = intSetting("resolutionRatio", 100, 25..300)



    /**

     * 分辨率规则

     */

    val resolutionRule = enumSetting("resolutionRule", ResolutionRule.PERCENTAGE)



    /**

     * 自定义分辨率宽度，0 表示尚未初始化

     */

    val customResolutionWidth = intSetting("customResolutionWidth", 0)



    /**

     * 自定义分辨率高度，0 表示尚未初始化

     */

    val customResolutionHeight = intSetting("customResolutionHeight", 0)



    /**

     * 游戏页面全屏化

     */

    val gameFullScreen = boolSetting("gameFullScreen", true)



    /**

     * 使用 SurfaceView 渲染

     */

    val useSurfaceView = boolSetting("useSurfaceView", true)



    /**

     * 持续性能模式

     */

    val automaticGameTuning = boolSetting("automaticGameTuning", true)
    val sustainedPerformance = boolSetting("sustainedPerformance", false)



    /**

     * 使用系统的 Vulkan 驱动

     */

    val zinkPreferSystemDriver = boolSetting("zinkPreferSystemDriver", false)



    /**

     * Zink 垂直同步

     */

    val vsyncInZink = boolSetting("vsyncInZink", false)



    /**

     * 启用着色器日志输出

     */

    val dumpShaders = boolSetting("dumpShaders", false)



    //Game

    /**

     * 版本隔离

     */

    val versionIsolation = boolSetting("versionIsolation", true)



    /**

     * 不检查游戏完整性

     */

    val skipGameIntegrityCheck = boolSetting("skipGameIntegrityCheck", false)



    /**

     * Show game loading dialog while Minecraft is booting up

     */

    val showGameLoadingDialog = boolSetting("showGameLoadingDialog", true)



    /**

     * 版本自定义信息

     */

    val versionCustomInfo = stringSetting("versionCustomInfo", "${BuildKeys.LAUNCHER_IDENTIFIER}[zl_version]")



    /**

     * 启动器的Java环境

     */

    val javaRuntime = stringSetting("javaRuntime", "")



    /**

     * 自动选择Java环境

     */

    val autoPickJavaRuntime = boolSetting("autoPickJavaRuntime", true)



    /**

     * 游戏内存分配大小

     */

    val ramAllocation = intSetting("ramAllocation", null, min = 256)



    /**

     * 自定义Jvm启动参数

     */

    val jvmArgs = stringSetting("jvmArgs", "")



    /**

     * 已禁用的原生库插件列表

     */

    val disableNativeLibPlugins = stringListSetting("nativeLibPlugins", emptyList())



    /**

     * 启动游戏时自动展示日志，直到游戏开始渲染

     */

    val showLogAutomatic = boolSetting("showLogAutomatic", false)



    /**

     * 日志字体大小

     */

    val logTextSize = intSetting("logTextSize", 15, 5..20)



    /**

     * 日志缓冲区刷新时间

     */

    val logBufferFlushInterval = intSetting("logBufferFlushInterval", 200, 100..1000)



    //Control

    /**

     * 实体鼠标控制

     */

    val physicalMouseMode = boolSetting("physicalMouseMode", true)
    val customCursorPack = stringSetting("customCursorPack", "Default Classic")
    val customCursorUri = stringSetting("customCursorUri", "")
    val mouseRemapBindings = stringSetting("mouseRemapBindings", "")
    val keyboardRemapBindings = stringSetting("keyboardRemapBindings", "")



    /**

     * 按键键值，按下按键呼出输入法

     */

    val physicalKeyImeCode = intSetting("physicalKeyImeCode", null)



    /**

     * 隐藏虚拟鼠标

     */

    val hideMouse = boolSetting("hideMouse", true)



    /**

     * 虚拟鼠标大小（Dp）

     */

    val mouseSize = intSetting("mouseSize", 24, 5..50)



    /**

     * 虚拟鼠标箭头热点坐标

     */

    val arrowMouseHotspot = parcelableSetting("arrowMouseHotspot", LEFT_TOP_HOTSPOT)



    /**

     * 虚拟鼠标链接选择热点坐标

     */

    val linkMouseHotspot = parcelableSetting("linkMouseHotspot", CursorHotspot(xPercent = 23, yPercent = 0))



    /**

     * 虚拟鼠标输入选择热点坐标

     */

    val iBeamMouseHotspot = parcelableSetting("iBeamMouseHotspot", CENTER_HOTSPOT)



    /**

     * 虚拟鼠标十字热点坐标

     */

    val crossHairMouseHotspot = parcelableSetting("crossHairMouseHotspot", CENTER_HOTSPOT)



    /**

     * 虚拟鼠标调整大小（上下）热点坐标

     */

    val resizeNSMouseHotspot = parcelableSetting("resizeNSMouseHotspot", CENTER_HOTSPOT)



    /**

     * 虚拟鼠标调整大小（左右）热点坐标

     */

    val resizeEWMouseHotspot = parcelableSetting("resizeEWMouseHotspot", CENTER_HOTSPOT)



    /**

     * 虚拟鼠标调整大小（全部方向）热点坐标

     */

    val resizeAllMouseHotspot = parcelableSetting("resizeAllMouseHotspot", CENTER_HOTSPOT)



    /**

     * 虚拟鼠标禁止/无效操作热点坐标

     */

    val notAllowedMouseHotspot = parcelableSetting("notAllowedMouseHotspot", CENTER_HOTSPOT)



    /**

     * 虚拟鼠标灵敏度

     */

    val cursorSensitivity = intSetting("cursorSensitivity", 100, 25..300)



    /**

     * 被抓获指针移动灵敏度

     */

    val mouseCaptureSensitivity = intSetting("mouseCaptureSensitivity", 100, 25..300)



    /**
     * 虚拟鼠标控制模式
     */
    val mouseControlMode = enumSetting("mouseControlMode", MouseControlMode.SLIDE)

    /**
     * Cubiq Edition (Horizon) 虚拟鼠标控制模式 (默认点击模式，避免标题画面点击错位)
     */
    val horizonMouseControlMode = enumSetting("horizonMouseControlMode", MouseControlMode.CLICK)



    /**

     * 鼠标控制长按延迟

     */

    val mouseLongPressDelay = intSetting("mouseLongPressDelay", 300, 100..1000)



    /**

     * 是否开启虚拟鼠标点击操作

     */

    val enableMouseClick = boolSetting("enableMouseClick", true)

    /**
     * Disable double tap to swap hand items
     */
    val disableDoubleTap = boolSetting("disableDoubleTap", false)



    /**

     * 是否启用手柄控制

     */

    val gamepadControl = boolSetting("gamepadControl", true)



    /**

     * SDL 下是否允许自动唤起输入法

     */

    val sdlAutoShowIme = boolSetting("sdlAutoShowIme", true)

    /**
     * Show floating game screen magnifier by default when typing
     */
    val imeMagnifierAutoShow = boolSetting("imeMagnifierAutoShow", true)



    /**

     * 手柄输入模式（映射虚拟按键 / SDL 直通）

     */

    val gamepadInputMode = enumSetting("gamepadInputMode", GamepadInputMode.Mapped)



    /**

     * 是否已完成手柄输入模式的选择询问

     */

    val gamepadInputModePrompted = boolSetting("gamepadInputModePrompted", false)



    /**

     * 摇杆死区缩放

     */

    val gamepadDeadZoneScale = intSetting("gamepadDeadZoneScale", 100, 50..200)



    /**

     * 手柄映射配置

     */

    val gamepadMappingConfig = stringSetting("gamepadMappingConfig", "default")



    /**

     * 摇杆控制模式

     */

    val joystickControlMode = enumSetting("joystickControlMode", JoystickMode.LeftMovement)



    /**

     * 手柄摇杆控制鼠标指针时的灵敏度

     */

    val gamepadCursorSensitivity = intSetting("gamepadCursorSensitivity", 100, 25..300)



    /**

     * 手柄摇杆控制游戏视角时的灵敏度

     */

    val gamepadCameraSensitivity = intSetting("gamepadCameraSensitivity", 100, 25..300)



    /**

     * 手势控制

     */

    val gestureControl = boolSetting("gestureControl", false)



    /**

     * 手势控制点击时触发的鼠标按钮

     */

    val gestureTapMouseAction = enumSetting("gestureTapMouseAction", GestureActionType.MOUSE_RIGHT)



    /**

     * 手势控制长按时触发的鼠标按钮

     */

    val gestureLongPressMouseAction = enumSetting("gestureLongPressMouseAction", GestureActionType.MOUSE_LEFT)



    /**

     * 手势控制长按延迟

     */

    val gestureLongPressDelay = intSetting("gestureLongPressDelay", 300, 100..1000)



    /**

     * 陀螺仪控制

     */

    val gyroscopeControl = boolSetting("gyroscopeControl", false)



    /**

     * 陀螺仪控制灵敏度

     */

    val gyroscopeSensitivity = intSetting("gyroscopeSensitivity", 100, 25..300)



    /**

     * 陀螺仪采样率

     */

    val gyroscopeSampleRate = intSetting("gyroscopeSampleRate", 16, 5..50)



    /**

     * 陀螺仪数值平滑

     */

    val gyroscopeSmoothing = boolSetting("gyroscopeSmoothing", true)



    /**

     * 陀螺仪平滑处理的窗口大小

     */

    val gyroscopeSmoothingWindow = intSetting("gyroscopeSmoothingWindow", 4, 2..10)



    /**

     * 反转 X 轴

     */

    val gyroscopeInvertX = boolSetting("gyroscopeInvertX", false)



    /**

     * 反转 Y 轴

     */

    val gyroscopeInvertY = boolSetting("gyroscopeInvertY", false)



    /** Inbuilt screen recorder and screenshot taker HUD toggle */

    val hudScreenCaptureTools = boolSetting("hudScreenCaptureTools", true)

    /** Play camera shutter sound when capturing screenshots */
    val hudCaptureSound = boolSetting("hudCaptureSound", true)

    /** Automatically save in-game screenshots to Android Pictures */
    val hudSaveToGallery = boolSetting("hudSaveToGallery", true)

    /** Show real-time recording timer counter on HUD */
    val hudShowRecordTimer = boolSetting("hudShowRecordTimer", true)

    /** Record only the game window/surface without on-screen controls, HUD, or Android screen-capture popup */
    val hudRecordGameOnly = boolSetting("hudRecordGameOnly", true)
    val recordResolution = stringSetting("recordResolution", "1080p")
    val recordFps = intSetting("recordFps", 60, 15..120)
    val recordBitrate = intSetting("recordBitrate", 8, 2..50)
    val recordWithMic = boolSetting("recordWithMic", false)
    val recordAudioSource = stringSetting("recordAudioSource", "internal")

    /** Enable in-game microphone capture for Minecraft voice chat mods */
    val inGameMicEnabled = boolSetting("inGameMicEnabled", false)



    //Launcher

    /**

     * 颜色主题色

     * Android 12+ 默认动态主题色

     */

    val launcherColorTheme = enumSetting(

        "launcherColorTheme",

        ColorThemeType.VERDANTFIELD

    )



    /**

     * 自定义颜色主题色

     */

    val launcherCustomColor = intSetting("launcherCustomColor", Color.Blue.toArgb())



    /**

     * 自定义颜色配色风格

     */

    val launcherCustomPaletteStyle = enumSetting("launcherCustomPaletteStyle", PaletteStyle.TonalSpot)



    /**

     * 启动器UI深色主题

     */

    val launcherDarkMode = enumSetting("launcherDarkMode", DarkMode.FollowSystem)



    /**

     * 启动器语言

     */

    val launcherLanguage = enumSetting("launcherLanguage", AppLanguage.FOLLOW_SYSTEM)



    /**

     * 启动器部分屏幕全屏

     */

    val launcherFullScreen = boolSetting("launcherFullScreen", true)



    /**

     * 持续型节日彩蛋效果

     */

    val launcherFestivalEffects = boolSetting("launcherFestivalEffects", false)
    val heroCardAutoScroll = boolSetting("heroCardAutoScroll", false)



    /**

     * 动画倍速

     */

    val launcherAnimateSpeed = intSetting("launcherAnimateSpeed", 5, 0..10)



    /**

     * 动画幅度

     */

    val launcherAnimateExtent = intSetting("launcherAnimateExtent", 5, 0..10)



    /**

     * 启动器页面切换动画类型

     */

    val launcherSwapAnimateType = enumSetting("launcherSwapAnimateType", TransitionAnimationType.JELLY_BOUNCE)



    /**

     * 主界面操作菜单的停泊侧

     */

    val launcherActionMenuSide = enumSetting("launcherActionMenuSide", ActionMenuSide.END)



    /**

     * 启动器背景元素不透明度

     */

    val launcherBackgroundOpacity = intSetting("launcherBackgroundOpacity", 80, 20..100)



    /**

     * 启动器视频背景音量

     */

    val videoBackgroundVolume = intSetting("videoBackgroundVolume", 0, 0..100)



    /**

     * 启动器背景模糊效果

     */

    val backgroundBlur = intSetting("backgroundBlur", 0, 0..40)



    /**

     * 启动器背景模糊效果类型

     */

    val backgroundBlurType = enumSetting("backgroundBlurType", BackgroundBlur.Background)



    /**

     * 启动器上次检查更新时，用户选择忽略的版本号

     */

    val lastIgnoredVersion = intSetting("lastIgnoredVersion", null)



    /**

     * 启动器日志保留天数

     */

    val launcherLogRetentionDays = intSetting("launcherLogRetentionDays", 7, 1..14)



    /**

     * 游戏内容下载源

     */

    val gameDownloadSource = enumSetting(

        "gameDownloadSource",

        MirrorSourceType.OFFICIAL,

        MirrorSourceType.LEGACY_NAMES

    )



    /**

     * 资源平台下载源

     */

    val assetPlatformSource = enumSetting(

        "assetPlatformSource",

        MirrorSourceType.OFFICIAL,

        MirrorSourceType.LEGACY_NAMES

    )



    //Control

    /**

     * 全局默认控制布局文件名

     */

    val controlLayout = stringSetting("controlLayout", "zalith_1_layout.json")



    //Other

    /**

     * 当前选择的账号

     */

    val currentAccount = stringSetting("currentAccount", "")



    /**

     * 当前选择的游戏目录id

     */

    val currentGamePathId = stringSetting("currentGamePathId", GamePathManager.DEFAULT_ID)



    /**

     * 启动器任务菜单是否展开

     */

    val launcherTaskMenuExpanded = boolSetting("launcherTaskMenuExpanded", false)



    /**

     * 在游戏菜单悬浮窗上显示帧率

     */

    val showFPS = boolSetting("showFPS", true)



    /**

     * 在游戏菜单悬浮窗上显示内存

     */

    val showMemory = boolSetting("showMemory", false)



    /**

     * 在游戏画面上展示菜单悬浮窗

     */

    val showMenuBall = boolSetting("showMenuBall", true)



    /**

     * 游戏菜单悬浮窗位置

     */

    val menuBallPos = offsetSetting("menuBallPos", Offset.Zero)

    val menuBallPosPocket = offsetSetting("menuBallPosPocket", Offset.Zero)

    val hudCapturePosPocket = offsetSetting("hudCapturePosPocket", Offset.Zero)
    val hudCapturePosZl1 = offsetSetting("hudCapturePosZl1", Offset.Zero)
    val hudCapturePosZl2 = offsetSetting("hudCapturePosZl2", Offset.Zero)



    /**

     * 游戏菜单悬浮窗不透明度

     */

    val menuBallOpacity = intSetting("menuBallOpacity", 100, 20..100)



    /**

     * 快捷栏判定箱计算规则

     */

    val hotbarRule = enumSetting("hotbarRule", HotbarRule.Auto)



    /**

     * 快捷栏宽度百分比

     */

    val hotbarWidth = intSetting("hotbarWidth", 500, 0..1000)



    /**

     * 快捷栏高度百分比

     */

    val hotbarHeight = intSetting("hotbarHeight", 100, 0..1000)



    /**

     * 快捷栏双击与副手交换物品

     */

    val hotbarDoubleClick = boolSetting("hotbarDoubleClick", true)



    /**

     * 快捷栏长按丢弃所选物品

     */

    val hotbarLongClick = boolSetting("hotbarLongClick", true)



    /**

     * 快捷栏长按快捷栏触发延迟

     */

    val hotbarLongClickDelay = intSetting("hotbarLongClickDelay", 300, 100..1000)



    /**

     * 游戏内控制布局的整体不透明度

     */

    val controlsOpacity = intSetting("controlsOpacity", 100, 0..100)



    /**

     * 控制布局按钮整体缩放比例 (50% - 200%)

     */

    val controlsButtonScale = intSetting("controlsButtonScale", 100, 50..200)



    /**

     * 控制布局编辑器：是否开启控件吸附功能

     */

    val editorEnableWidgetSnap = boolSetting("editorEnableWidgetSnap", true)



    /**

     * 控制布局编辑器：是否在所有控件层范围内吸附

     */

    val editorSnapInAllLayers = boolSetting("editorSnapInAllLayers", false)



    /**

     * 控制布局编辑器：控件吸附模式

     */

    val editorWidgetSnapMode = enumSetting("editorWidgetSnapMode", SnapMode.FullScreen)



    /**

     * 是否启用陶瓦联机

     */

    val enableTerracotta = boolSetting("enableTerracotta", false)



    /**

     * 是否使用自定义 EasyTier 服务器节点

     */

    val enableTerracottaNodes = boolSetting("enableTerracottaNodes", false)



    /**

     * 陶瓦联机：自定义 EasyTier 服务器节点

     */

    val terracottaNodes = stringSetting("terracottaNodes", "")



    /**

     * 陶瓦联机公告版本号

     */

    val terracottaNoticeVer = intSetting("terracottaNoticeVer", -1)



    /**

     * 上次检查更新的时间戳

     */

    val lastUpgradeCheck = longSetting("lastUpgradeCheck", 0L)



    /**

     * 玩家结束运行游戏的次数

     */

    val finishedGame = intSetting("finishedGame", 0)



    /**

     * 是否在打开启动器时，根据特定的运行游戏次数，显示赞助支持弹窗

     */

    val showSponsorship = boolSetting("showSponsorship", true)



    /**

     * 搜索模组的初始搜索平台

     */

    val searchModPlatform = enumSetting("searchModPlatform", Platform.CURSEFORGE)



    /**

     * 搜索整合包的初始搜索平台

     */

    val searchModpackPlatform = enumSetting("searchModpackPlatform", Platform.CURSEFORGE)



    /**

     * 搜索资源包的初始搜索平台

     */

    val searchResourcePackPlatform = enumSetting("searchResourcePackPlatform", Platform.CURSEFORGE)



    /**

     * 搜索光影的初始搜索平台

     */

    val searchShadersPlatform = enumSetting("searchShadersPlatform", Platform.CURSEFORGE)



    /**
     * Cubiq Launcher custom font style ("manrope", "minecraft", "plus_jakarta", "outfit", "space_grotesk", "jetbrains_mono", "sans", "serif", "system", "custom")
     */
    val launcherFont = stringSetting("launcherFont", "manrope")

    /**
     * Custom font file path
     */
    val customFontPath = stringSetting("customFontPath", "")

    /**
     * Play authentic Minecraft click sound on UI interactions across the launcher
     */
    val launcherClickSound = boolSetting("launcherClickSound", false)



    /**

     * Whether the Zalith Launcher 2 unofficial fork notice has been dismissed

     */

    val forkNoticeDismissed = boolSetting("forkNoticeDismissed", false)



    /**

     * Persistent Crash Reporting Settings

     */

    val lastCrashCode = intSetting("lastCrashCode", 0)

    val lastCrashIsSignal = boolSetting("lastCrashIsSignal", false)

    val lastCrashLogPath = stringSetting("lastCrashLogPath", "")

    val lastCrashTimestamp = longSetting("lastCrashTimestamp", 0L)



    /**
     * Launcher Orientation Lock ("landscape", "portrait", "unspecified")
     */
    val launcherOrientationLock = stringSetting("launcherOrientationLock", "landscape")



    /**
     * ZL1 Control Subsystem Settings
     */
    @JvmField
    val buttonSnapping = boolSetting("buttonSnapping", true)
    @JvmField
    val buttonSnappingDistance = intSetting("buttonSnappingDistance", 16, 2..64)
    @JvmField
    val buttonAllCaps = boolSetting("buttonAllCaps", true)

    @JvmField
    val mouseSpeed = intSetting("zl1MouseSpeed", 100, 25..300)
    @JvmField
    val mouseScale = intSetting("zl1MouseScale", 100, 25..300)
    @JvmField
    val disableGestures = boolSetting("zl1DisableGestures", false)
    @JvmField
    val timeLongPressTrigger = intSetting("zl1TimeLongPressTrigger", 300, 100..1000)
    @JvmField
    val virtualMouseStart = boolSetting("zl1MouseStart", false)
    @JvmField
    val customMouse = stringSetting("zl1CustomMouse", "")

    @JvmField
    val gameMenuShowMemory = boolSetting("zl1GameMenuShowMemory", false)
    @JvmField
    val gameMenuShowFPS = boolSetting("zl1GameMenuShowFPS", false)
    @JvmField
    val gameMenuMemoryText = stringSetting("zl1GameMenuMemoryText", "M:")
    @JvmField
    val gameMenuLocation = stringSetting("zl1GameMenuLocation", "center")
    @JvmField
    val gameMenuInfoRefreshRate = intSetting("zl1GameMenuInfoRefreshRate", 1000, 100..5000)
    @JvmField
    val gameMenuAlpha = intSetting("zl1GameMenuAlpha", 100, 20..100)
    @JvmField
    val zl1GameMenuPos = stringSetting("zl1GameMenuPos", "")

    @JvmField
    val hotbarType = stringSetting("zl1HotbarType", "auto")
    @JvmField
    val zl1HotbarWidth = intSetting("zl1HotbarWidth", 0, 0..8192)
    @JvmField
    val zl1HotbarHeight = intSetting("zl1HotbarHeight", 0, 0..8192)

    /**
     * 首次启动自动硬件配置标志
     */
    val hasRunAutoProfiler = boolSetting("hasRunAutoProfiler", false)

    /**
     * 外接手柄或鼠标操作时自动隐藏触控按钮
     */
    val autoHideTouchOnExternalInput = boolSetting("autoHideTouchOnExternalInput", false)

    /**
     * 触控按钮与快捷轮盘触觉反馈
     */
    val touchControlsHaptics = boolSetting("touchControlsHaptics", true)

    /**
     * 快捷轮盘自定义动作配置 (JSON)
     */
    val radialWheelActions = stringSetting("radialWheelActions", "")

    /**
     * 性能与功耗预设模式
     */
    val powerProfile = enumSetting("powerProfile", PowerProfile.BALANCED)

    /**
     * 在悬浮球显示设备温度与电量状态
     */
    val showThermalHud = boolSetting("showThermalHud", false)

    /**
     * 主页 Hero 背景主题 ("auto" 或特定版本艺术图 ID)
     */
    val homeHeroTheme = stringSetting("homeHeroTheme", "auto")

    /**
     * Cubiq 社交账号会话 (JSON)
     */
    val cubiqSocialSessionJson = stringSetting("cubiqSocialSessionJson", "")

    /**
     * Discord Rich Presence 设置
     */
    val discordRpcEnabled = boolSetting("discordRpcEnabled", false)
    val discordRpcToken = stringSetting("discordRpcToken", "")
    val discordRpcAppId = stringSetting("discordRpcAppId", "")
    val discordRpcShowVersion = boolSetting("discordRpcShowVersion", true)
    val discordRpcShowAccount = boolSetting("discordRpcShowAccount", false)

    /**
     * OpenAL Soft audio backend (OpenSL ES vs Oboe)
     */
    val audioBackend = enumSetting("audioBackend", AudioBackend.OPENSL)

    @JvmStatic fun getButtonAllCaps() = buttonAllCaps
    @JvmStatic fun getButtonSnapping() = buttonSnapping
    @JvmStatic fun getButtonSnappingDistance() = buttonSnappingDistance
    @JvmStatic fun getButtonScale() = controlsButtonScale
    @JvmStatic fun getDefaultCtrl() = controlLayout
    @JvmStatic fun getEnableGyro() = gyroscopeControl
    @JvmStatic fun getGyroSmoothing() = gyroscopeSmoothing
    @JvmStatic fun getGyroSampleRate() = gyroscopeSampleRate
    @JvmStatic fun getGyroSensitivity() = gyroscopeSensitivity
    @JvmStatic fun getGyroInvertX() = gyroscopeInvertX
    @JvmStatic fun getGyroInvertY() = gyroscopeInvertY
    @JvmStatic fun getDisableGestures() = disableGestures
    @JvmStatic fun getTimeLongPressTrigger() = timeLongPressTrigger
    @JvmStatic fun getMouseSpeed() = mouseSpeed
    @JvmStatic fun getMouseScale() = mouseScale
    @JvmStatic fun getVirtualMouseStart() = virtualMouseStart
    @JvmStatic fun getCustomMouse() = customMouse
    @JvmStatic fun getGamepadDeadzoneScale() = gamepadDeadZoneScale
    @JvmStatic fun getGameMenuShowMemory() = gameMenuShowMemory
    @JvmStatic fun getGameMenuShowFPS() = gameMenuShowFPS
    @JvmStatic fun getGameMenuMemoryText() = gameMenuMemoryText
    @JvmStatic fun getGameMenuLocation() = gameMenuLocation
    @JvmStatic fun getGameMenuInfoRefreshRate() = gameMenuInfoRefreshRate
    @JvmStatic fun getGameMenuAlpha() = gameMenuAlpha
    @JvmStatic fun getHotbarType() = hotbarType
    @JvmStatic fun getZl1HotbarWidth() = zl1HotbarWidth
    @JvmStatic fun getZl1HotbarHeight() = zl1HotbarHeight

}

