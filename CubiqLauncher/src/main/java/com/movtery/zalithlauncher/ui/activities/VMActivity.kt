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

import android.content.Context

import android.content.Intent

import android.content.pm.ActivityInfo

import android.content.res.Configuration

import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.Looper
import com.movtery.zalithlauncher.bridge.ZLNativeInvoker
import android.view.PixelCopy

import com.movtery.zalithlauncher.game.renderer.renderers.LTWRenderer

import android.os.Build

import android.os.Bundle

import android.view.InputDevice

import android.view.KeyEvent

import android.view.MotionEvent

import android.view.Surface

import android.view.SurfaceHolder

import android.view.SurfaceView

import android.view.TextureView

import android.view.TextureView.SurfaceTextureListener

import android.view.View

import android.view.ViewGroup

import android.view.WindowManager

import android.widget.Toast

import androidx.activity.OnBackPressedCallback

import androidx.activity.compose.setContent

import androidx.activity.viewModels

import androidx.annotation.Keep

import androidx.compose.foundation.background

import androidx.compose.foundation.layout.BoxWithConstraints

import androidx.compose.foundation.layout.WindowInsets

import androidx.compose.foundation.layout.absoluteOffset

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.ime

import androidx.compose.foundation.layout.size

import androidx.compose.runtime.Composable

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.runtime.getValue

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.setValue

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.core.graphics.createBitmap

import androidx.core.graphics.drawable.toDrawable

import androidx.lifecycle.Lifecycle

import androidx.lifecycle.ViewModel

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.lifecycle.lifecycleScope

import androidx.lifecycle.repeatOnLifecycle

import com.jakewharton.processphoenix.ProcessPhoenix

import com.movtery.inputmap.keycodes.LwjglGlfwKeycode

import com.movtery.zalithlauncher.R

import com.movtery.zalithlauncher.bridge.CURSOR_DISABLED

import com.movtery.zalithlauncher.bridge.FliteTts

import com.movtery.zalithlauncher.bridge.LoggerBridge

import com.movtery.zalithlauncher.bridge.ZLBridge

import com.movtery.zalithlauncher.bridge.ZLBridgeStates

import com.movtery.zalithlauncher.coroutine.DataBridge

import com.movtery.zalithlauncher.event.single.RefreshHotbarEvent

import com.movtery.zalithlauncher.game.account.Account

import com.movtery.zalithlauncher.game.control.ControlManager

import com.movtery.zalithlauncher.ui.control.zl1.ZL1InGameController

import org.greenrobot.eventbus.EventBus

import com.movtery.zalithlauncher.game.input.AWTCharSender

import com.movtery.zalithlauncher.game.input.CharacterSenderStrategy

import com.movtery.zalithlauncher.game.input.LWJGLCharSender

import com.movtery.zalithlauncher.game.launch.GameLauncher

import com.movtery.zalithlauncher.game.launch.GameService

import com.movtery.zalithlauncher.game.launch.JvmLaunchInfo

import com.movtery.zalithlauncher.game.launch.JvmLauncher

import com.movtery.zalithlauncher.game.launch.LaunchConfig

import com.movtery.zalithlauncher.game.launch.Launcher

import com.movtery.zalithlauncher.game.launch.handler.AbstractHandler

import com.movtery.zalithlauncher.game.launch.handler.GameHandler

import com.movtery.zalithlauncher.game.launch.handler.HandlerType

import com.movtery.zalithlauncher.game.launch.handler.JVMHandler

import com.movtery.zalithlauncher.game.multirt.RuntimesManager

import com.movtery.zalithlauncher.game.plugin.PluginLoader

import com.movtery.zalithlauncher.game.renderer.Renderers

import com.movtery.zalithlauncher.game.sdl.SdlBridge

import com.movtery.zalithlauncher.game.version.installed.Version

import com.movtery.zalithlauncher.setting.AllSettings

import com.movtery.zalithlauncher.setting.enums.ResolutionRule

import com.movtery.zalithlauncher.terracotta.TerracottaVPNService

import com.movtery.zalithlauncher.ui.base.BaseAppCompatActivity

import com.movtery.zalithlauncher.ui.base.ObserveFullScreenSetting

import com.movtery.zalithlauncher.ui.components.rememberBoxSize

import com.movtery.zalithlauncher.ui.control.input.HidableInputLayout
import com.movtery.zalithlauncher.ui.control.input.InputMagnifier
import com.movtery.zalithlauncher.ui.control.input.InputMagnifierState
import com.movtery.zalithlauncher.ui.control.input.TextInputMode

import com.movtery.zalithlauncher.ui.screens.game.elements.OpenFolderLayer

import com.movtery.zalithlauncher.ui.screens.game.elements.OpenFolderOperation

import com.movtery.zalithlauncher.ui.theme.ZalithLauncherTheme

import com.movtery.zalithlauncher.ui.toAndroidString

import com.movtery.zalithlauncher.utils.computeGameDisplayLayout

import com.movtery.zalithlauncher.utils.computeGameRenderSize

import com.movtery.zalithlauncher.utils.device.PhysicalMouseChecker

import com.movtery.zalithlauncher.utils.getDisplayFriendlyRes

import com.movtery.zalithlauncher.utils.getParcelableSafely

import com.movtery.zalithlauncher.utils.rememberGameRenderSize
import com.movtery.zalithlauncher.utils.needsGameLetterbox

import com.movtery.zalithlauncher.viewmodel.ErrorViewModel

import com.movtery.zalithlauncher.viewmodel.EventViewModel

import com.movtery.zalithlauncher.viewmodel.GamepadViewModel

import kotlinx.coroutines.Dispatchers

import kotlinx.coroutines.Job

import kotlinx.coroutines.delay

import kotlinx.coroutines.flow.MutableStateFlow

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow

import kotlinx.coroutines.flow.update

import kotlinx.coroutines.launch

import kotlinx.coroutines.withContext

import org.libsdl.app.SDLActivity

import org.libsdl.app.SDLSurface

import org.lwjgl.glfw.CallbackBridge

import java.io.File

import java.io.IOException

import kotlin.time.Duration.Companion.milliseconds

import android.graphics.Color as NativeColor





private const val INTENT_RUN_GAME = "BUNDLE_RUN_GAME"

private const val INTENT_RUN_JAR = "INTENT_RUN_JAR"

private const val INTENT_GAME_CONFIG = "INTENT_GAME_CONFIG"

private const val INTENT_JAR_INFO = "INTENT_JAR_INFO"



data class LaunchSession(

    val activityTitle: String,

    val launcher: Launcher,

    val handler: AbstractHandler,

    val inputSender: CharacterSenderStrategy

)



/**

 * 一些关键状态须在此存放

 */

class VMViewModel : ViewModel() {

    var isRunning = false



    /**

     * 是否允许VMActivity处理按键

     */

    var keyHandle = true



    val screenSizeBridge = DataBridge<IntSize>()

    var screenSize: IntSize = IntSize.Zero



    private val _onConfigurationChanged = MutableStateFlow(false)

    val onConfigurationChanged = _onConfigurationChanged.asStateFlow()



    fun onConfigurationChanged(value: Boolean = true) {

        _onConfigurationChanged.update { value }

    }



    var sender: CharacterSenderStrategy = LWJGLCharSender

        private set



    private val _openFolderOperation = MutableStateFlow<OpenFolderOperation>(OpenFolderOperation.None)

    /** 启动器内浏览目录（将文件导入该目录） */

    val openFolderOperation = _openFolderOperation.asStateFlow()



    /** 关闭浏览目录 */

    fun clearFolder() {

        _openFolderOperation.update {

            OpenFolderOperation.None

        }

    }



    private var _session: LaunchSession? = null

    val session: LaunchSession

        get() = _session ?: error("LaunchSession not initialized")



    fun initSession(

        activity: VMActivity,

        bundle: Bundle,

        errorViewModel: ErrorViewModel,

        eventViewModel: EventViewModel,

        gamepadViewModel: GamepadViewModel,

        exitListener: (Int, Boolean) -> Unit,

    ) {

        if (_session != null) return



        _session = when {

            bundle.getBoolean(INTENT_RUN_GAME) -> {

                val config: LaunchConfig = bundle.getParcelableSafely(INTENT_GAME_CONFIG, LaunchConfig::class.java)

                    ?: throw IllegalStateException("No launch config has been set.")



                val launcher = GameLauncher(

                    activity = activity,

                    config = config,

                    onExit = { code, isSignal ->

                        if (code == 0) {

                            val finishedCount = AllSettings.finishedGame.getValue()

                            if (finishedCount < Int.MAX_VALUE)  {

                                AllSettings.finishedGame.save(finishedCount + 1)

                            }

                        }

                        exitListener(code, isSignal)

                    },

                    openPath = { folder ->

                        _openFolderOperation.update {

                            OpenFolderOperation.OpenFolder(folder)

                        }

                    }

                )



                sender = LWJGLCharSender



                LaunchSession(

                    activityTitle = config.version.getVersionName(),

                    launcher = launcher,

                    handler = GameHandler(

                        activity = activity,

                        config = config,

                        errorViewModel = errorViewModel,

                        eventViewModel = eventViewModel,

                        gamepadViewModel = gamepadViewModel,

                        gameLauncher = launcher

                    ) { code ->

                        ZLNativeInvoker.jvmExit(code, false)

                    },

                    inputSender = LWJGLCharSender

                )

            }

            bundle.getBoolean(INTENT_RUN_JAR) -> {

                val jvmLaunchInfo: JvmLaunchInfo = bundle.getParcelableSafely(INTENT_JAR_INFO, JvmLaunchInfo::class.java)

                    ?: throw IllegalStateException("No launch jar info has been set.")



                val launcher = JvmLauncher(

                    context = activity,

                    jvmLaunchInfo = jvmLaunchInfo,

                    onExit = exitListener,

                    openPath = { folder ->

                        _openFolderOperation.update {

                            OpenFolderOperation.OpenFolder(folder)

                        }

                    }

                )



                sender = AWTCharSender



                LaunchSession(

                    activityTitle = activity.getString(R.string.execute_jar_title),

                    launcher = launcher,

                    handler = JVMHandler(

                        jvmLauncher = launcher,

                        errorViewModel = errorViewModel,

                        eventViewModel = eventViewModel,

                    ) { code ->

                        ZLNativeInvoker.jvmExit(code, false)

                    },

                    inputSender = AWTCharSender

                )

            }

            else -> error("Unknown VM launch mode")

        }

    }



    /**

     * 当前输入法开启状态

     */

    var textInputMode by mutableStateOf(TextInputMode.DISABLE)

    val inputMagnifierState = InputMagnifierState()



    fun disableInputMode() {

        if (textInputMode == TextInputMode.ENABLE) textInputMode = TextInputMode.DISABLE

    }





    /**

     * 直接发送文本到游戏

     */

    private fun String.sendText() {

        forEach { char ->

            sender.sendChar(char)

        }

    }



    fun sendInputText(text: String) {

        text.sendText()

    }



    fun sendBackspace() {

        sender.sendBackspace()

    }



    fun sendEnder() {

        sender.sendEnter()

    }



    /**

     * 仅处理特殊按键

     */

    fun handleSpecialKey(keyEvent: KeyEvent) {

        when (keyEvent.keyCode) {

            KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_ENTER -> {

                //忽略掉删除事件，避免状态不同步

            }



            KeyEvent.KEYCODE_DPAD_LEFT -> sender.sendLeft()

            KeyEvent.KEYCODE_DPAD_RIGHT -> sender.sendRight()

            KeyEvent.KEYCODE_DPAD_UP -> sender.sendUp()

            KeyEvent.KEYCODE_DPAD_DOWN -> sender.sendDown()



            KeyEvent.KEYCODE_TAB -> sender.sendTab()



            else -> {

                //输入法产生的字符类按键事件不能转发给游戏

                val isSoftKeyboard = (keyEvent.flags and KeyEvent.FLAG_SOFT_KEYBOARD) != 0

                if (!isSoftKeyboard) sender.sendOther(keyEvent)

            }

        }

    }



    /**

     * 返回这个按键事件是否允许被处理

     */

    fun keyCanHandle(keyEvent: KeyEvent): Boolean {

        val keyCode = keyEvent.keyCode

        //因为输入法选区时会发出Shift键的事件，但同步为游戏内的文本进行选区会比较复杂

        //比如选区时没法拿到当前输入框选择了哪些文本，极容易导致输入框与游戏内的文本出现状态差异

        //这类比较打破预期的情况应该尽量避免，所以应该忽略Shift

        val isShift = keyCode == KeyEvent.KEYCODE_SHIFT_LEFT || keyCode == KeyEvent.KEYCODE_SHIFT_RIGHT

        //避免处理Ctrl，大部分输入法不支持处理这个，而在游戏内可能会影响到指针位置

        val isCtrl = keyCode == KeyEvent.KEYCODE_CTRL_LEFT || keyCode == KeyEvent.KEYCODE_CTRL_RIGHT

        return !isShift && !isCtrl

    }

}



class VMActivity : BaseAppCompatActivity(), SurfaceTextureListener, SurfaceHolder.Callback, com.movtery.zalithlauncher.utils.capture.CubiqScreenRecorder.GameSurfaceProvider {

    override fun getGameSurface(): Surface? {
        val view = gameSurfaceView
        if (view is SurfaceView && view.holder.surface?.isValid == true) {
            return view.holder.surface
        }
        return null
    }

    override fun getGameSurfaceSize(): Pair<Int, Int>? {
        val view = gameSurfaceView ?: return null
        val w = view.width
        val h = view.height
        return if (w > 0 && h > 0) w to h else null
    }

    override fun getGameTextureView(): TextureView? {
        return (gameSurfaceView as? TextureView)?.takeIf { it.isAvailable }
    }

    override fun isFullScreenActivity(): Boolean = true

    override fun isIgnoreNotch(): Boolean = AllSettings.gameFullScreen.getValue()



    private val errorViewModel: ErrorViewModel by viewModels()



    private val eventViewModel: EventViewModel by viewModels()

    /**

     * 手柄状态存储 ViewModel

     */

    private val gamepadViewModel: GamepadViewModel by viewModels()



    private val vmViewModel: VMViewModel by viewModels()



    /** View used to locate the layout hosting SDL's text input bridge. */

    private var gameSurfaceView: View? = null
    private val usesVulkan: Boolean
        get() = (vmViewModel.session.handler as? GameHandler)?.usesVulkan == true
    private val surfaceBufferSize = MutableStateFlow(IntSize.Zero)

    private var magnifierBitmap: Bitmap? = null
    private var magnifierFrame by mutableStateOf<ImageBitmap?>(null)
    private var magnifierFrameVersion by mutableLongStateOf(0L)
    private val magnifierHandler = Handler(Looper.getMainLooper())
    private var magnifierCopyInFlight = false

    private fun captureMagnifierFrame() {
        if (!vmViewModel.inputMagnifierState.isVisible) return
        val view = gameSurfaceView ?: return
        val width = view.width
        val height = view.height
        if (width <= 0 || height <= 0) return

        val bitmap = magnifierBitmap
            ?.takeIf { it.width == width && it.height == height }
            ?: createBitmap(width, height).also {
                magnifierBitmap = it
            }

        if (view is TextureView) {
            if (!view.isAvailable) return
            val captured = runCatching { view.getBitmap(bitmap) }.getOrNull() ?: return
            if (magnifierBitmap !== captured || magnifierFrame == null) {
                magnifierBitmap = captured
                magnifierFrame = captured.asImageBitmap()
            }
            magnifierFrameVersion++
        } else if (view is SurfaceView && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (magnifierCopyInFlight || !view.holder.surface.isValid) return
            magnifierCopyInFlight = true
            runCatching {
                PixelCopy.request(
                    view,
                    bitmap,
                    { result ->
                        magnifierCopyInFlight = false
                        if (result == PixelCopy.SUCCESS) {
                            if (magnifierFrame == null || magnifierBitmap === bitmap) {
                                magnifierFrame = bitmap.asImageBitmap()
                            }
                            magnifierFrameVersion++
                        }
                    },
                    magnifierHandler
                )
            }.onFailure {
                magnifierCopyInFlight = false
            }
        }
    }



    private var applySizeToSurface: ((width: Int, height: Int) -> Unit)? = null

    private var zl1Controller: ZL1InGameController? = null

    private val isZl1GameMode: Boolean
        get() = runCatching {
            withHandler { type } == HandlerType.GAME && ControlManager.isZl1ControlModeActive()
        }.getOrDefault(false)



    private inline fun <T> withHandler(block: AbstractHandler.() -> T): T {

        return vmViewModel.session.handler.block()

    }



    private inline fun <T> withLauncher(block: Launcher.() -> T): T {

        return vmViewModel.session.launcher.block()

    }



    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        //加载渲染器

        Renderers.init()

        //加载插件

        PluginLoader.loadAllPlugins(this, false)

        refreshData()



        //初始化物理鼠标连接检查器

        PhysicalMouseChecker.initChecker(this)

        if (AllSettings.inGameMicEnabled.getValue()) {
            if (com.movtery.zalithlauncher.utils.microphone.CubiqMicManager.hasMicPermission(this)) {
                com.movtery.zalithlauncher.utils.microphone.CubiqMicManager.setMicEnabled(this, true)
            } else {
                androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.RECORD_AUDIO),
                    9042
                )
            }
        }



        // Performance & Thread Priority for silky-smooth 60+ FPS gameplay

        runCatching {

            window.setBackgroundDrawableResource(android.R.color.black)

            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY)

            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        }



        //启动前台服务，防止后台网络中断

        runCatching {

            //应用处于后台等受限状态时系统会拒绝启动，此时无需保活，忽略即可

            startService(Intent(this, GameService::class.java))

        }



        val bundle = intent.extras ?: throw IllegalStateException("Unknown VM launch state!")



        val launchStartTime = System.currentTimeMillis()

        vmViewModel.initSession(

            activity = this,

            bundle = bundle,

            errorViewModel = errorViewModel,

            eventViewModel = eventViewModel,

            gamepadViewModel = gamepadViewModel,

            exitListener = { exitCode: Int, isSignal: Boolean ->

                // The native hook terminates :game when this callback returns.
                // Hand off synchronously before stopping services.
                val elapsedMs = System.currentTimeMillis() - launchStartTime

                val logPath = runCatching { withLauncher { getLogFile().absolutePath } }.getOrDefault("")

                val logFile = File(logPath)

                val isPrematureExit = elapsedMs < 6000L && !ZLNativeInvoker.userRequestedExit

                val hasCrash = isSignal || exitCode != 0 || (isPrematureExit && logFile.exists() && logFile.length() > 0)



                if (hasCrash) {

                    val codeToReport = if (exitCode != 0) exitCode else -1

                    AllSettings.lastCrashCode.save(codeToReport)

                    AllSettings.lastCrashIsSignal.save(isSignal)

                    AllSettings.lastCrashLogPath.save(logPath)

                    AllSettings.lastCrashTimestamp.save(System.currentTimeMillis())

                    showExitMessage(this@VMActivity, codeToReport, isSignal, logPath)

                } else {

                    AllSettings.lastCrashCode.save(0)
                    AllSettings.lastCrashLogPath.save("")
                    val mainIntent = Intent(this@VMActivity, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra("FROM_GAME_EXIT", true)
                    }
                    startActivity(mainIntent)
                    finish()
                }
                runCatching { stopAllService() }
            }
        )
        ZLNativeInvoker.staticLauncher = vmViewModel.session.launcher
        com.movtery.zalithlauncher.utils.vulkanLandscape = usesVulkan

        //设置画面渲染输出回调

        CallbackBridge.setGraphicOutputListener {

            withHandler { onGraphicOutput() }

        }

        val gameHandlerForRpc = vmViewModel.session.handler as? GameHandler
        if (gameHandlerForRpc != null) {
            com.movtery.zalithlauncher.social.DiscordRpcManager.setPlayingJava(
                context = this,
                versionName = vmViewModel.session.activityTitle,
                accountName = gameHandlerForRpc.getAccountName()
            )
        }



        window?.apply {

            setBackgroundDrawable(NativeColor.BLACK.toDrawable())

            com.movtery.zalithlauncher.utils.device.DeviceAutoProfiler.applyGameWindowPolicy(this@VMActivity, this)

            addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // 防止系统息屏

        }



        val logFile = withLauncher { getLogFile() }

        logFile.parentFile?.mkdirs() // 换过一次日志文件路径，此处创建父目录是必要的

        if (!logFile.exists() && !logFile.createNewFile()) throw IOException("Failed to create a new log file")

        LoggerBridge.start(logFile.absolutePath)



        //错误信息展示

        lifecycleScope.launch {

            repeatOnLifecycle(Lifecycle.State.STARTED) {

                errorViewModel.errorEvents.collect { tm ->

                    errorViewModel.showErrorDialog(

                        context = this@VMActivity,

                        tm = tm

                    )

                }

            }

        }



        lifecycleScope.launch {

            //开始接收事件

            eventViewModel.events.collect { event ->

                when (event) {

                    is EventViewModel.Event.Game.RefreshSize -> {

                        vmViewModel.onConfigurationChanged()

                    }

                    is EventViewModel.Event.Game.SwitchIme -> {
                        if (SdlBridge.sdlEnabled && SdlBridge.isSdlRenderActive()) {
                            val wantOpen = when (event.mode) {
                                TextInputMode.ENABLE -> true
                                TextInputMode.DISABLE -> false
                                null -> !SDLActivity.isSDLKeyboardShown() && !SdlBridge.imeVisible.value
                            }
                            if (wantOpen) {
                                SDLActivity.enableSDLEditKeyboard()
                                vmViewModel.textInputMode = TextInputMode.ENABLE
                            } else {
                                SDLActivity.disableSDLEditKeyboard()
                                vmViewModel.textInputMode = TextInputMode.DISABLE
                            }
                        } else if (isZl1GameMode) {
                            when (event.mode) {
                                TextInputMode.ENABLE -> com.movtery.zalithlauncher.ui.control.zl1.ZL1InGameController.toggleKeyboard()
                                TextInputMode.DISABLE -> com.movtery.zalithlauncher.ui.control.zl1.ZL1InGameController.hideKeyboard()
                                null -> com.movtery.zalithlauncher.ui.control.zl1.ZL1InGameController.toggleKeyboard()
                            }
                        } else {
                            vmViewModel.textInputMode = event.mode ?: vmViewModel.textInputMode.switch()
                        }
                    }

                    is EventViewModel.Event.Game.KeyHandle -> {

                        vmViewModel.keyHandle = event.handle

                    }

                    is EventViewModel.Event.ShowToast -> {

                        Toast.makeText(

                            this@VMActivity,

                            event.text.toAndroidString(this@VMActivity),

                            event.duration

                        ).show()

                    }

                    else -> { /* Ignore */ }

                }

            }

        }



        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {

            override fun handleOnBackPressed() {

                if (isZl1GameMode) {
                    if (zl1Controller?.handleBackPressed() == true) return
                }

                if (vmViewModel.textInputMode == TextInputMode.ENABLE) {

                    //那应该是想退出输入框了

                    vmViewModel.disableInputMode()

                    return

                }

                if (!vmViewModel.keyHandle) return



                eventViewModel.sendEvent(EventViewModel.Event.Game.OnBack)

            }

        })



        //关闭菜单之后，每次启动游戏都提醒，防止部分人误触了不知道怎么解决 >:(

        if (!isZl1GameMode && !AllSettings.showMenuBall.getValue()) {

            Toast.makeText(

                this@VMActivity,

                getString(R.string.game_menu_option_show_menu_hided),

                Toast.LENGTH_LONG

            ).show()

        }



        setContent {

            ZalithLauncherTheme {

                ObserveFullScreenSetting(AllSettings.gameFullScreen.state)

                Screen {
                    val sdlEnabled by SdlBridge.enabled.collectAsStateWithLifecycle()
                    val sdlImeVisible by SdlBridge.imeVisible.collectAsStateWithLifecycle()
                    val sdlFieldCenter by SdlBridge.imeFieldCenter.collectAsStateWithLifecycle()
                    val cursorMode by ZLBridgeStates.cursorMode.collectAsStateWithLifecycle()
                    val gameInputArea by withHandler { inputArea }.collectAsStateWithLifecycle()
                    val sdlRenderActive = sdlEnabled && SdlBridge.isSdlRenderActive()

                    withHandler {
                        ComposableLayout(vmViewModel.textInputMode)
                    }

                    // Do NOT mount HidableInputLayout (TouchCharInput) when SDL owns text input (MC 26.3+/26.4.1):
                    // mounting it alongside SDLDummyEdit fights for focus, hijacks OnKeyboardClosed, and calls
                    // disableSDLEditKeyboard() on dispose, breaking typing and dismissing the keyboard mid-input.
                    if (!isZl1GameMode && !sdlRenderActive && vmViewModel.textInputMode == TextInputMode.ENABLE) {

                        //输入栏控制区域

                        HidableInputLayout(

                            onSend = { text ->

                                vmViewModel.sendInputText(text)

                            },

                            onBackspace = {

                                vmViewModel.sendBackspace()

                            },

                            onEnter = {

                                vmViewModel.sendEnder()

                            },

                            onClose = {

                                vmViewModel.textInputMode = TextInputMode.DISABLE

                            }

                        )

                    }

                    val magnifierVisible = vmViewModel.inputMagnifierState.isVisible
                    val zl1Typing = isZl1GameMode && com.movtery.zalithlauncher.ui.control.zl1.ZL1InGameController.isKeyboardActiveState
                    LaunchedEffect(magnifierVisible, vmViewModel.textInputMode, zl1Typing) {
                        if (magnifierVisible) {
                            while (vmViewModel.inputMagnifierState.isVisible) {
                                captureMagnifierFrame()
                                delay(66L.milliseconds)
                            }
                        }
                    }

                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    val isImeInsetVisible = WindowInsets.isImeVisible
                    val sdlTyping = sdlEnabled && (sdlImeVisible || isImeInsetVisible)

                    LaunchedEffect(sdlEnabled, sdlImeVisible) {
                        if (sdlEnabled) {
                            val desired = if (sdlImeVisible) TextInputMode.ENABLE else TextInputMode.DISABLE
                            if (vmViewModel.textInputMode != desired) {
                                vmViewModel.textInputMode = desired
                            }
                        }
                    }

                    val magnifierFocusCenter = remember(
                        sdlFieldCenter,
                        gameInputArea,
                        vmViewModel.screenSize,
                        cursorMode
                    ) {
                        val area = gameInputArea
                        when {
                            sdlFieldCenter != null -> sdlFieldCenter
                            area != null && vmViewModel.screenSize.width > 0 && vmViewModel.screenSize.height > 0 -> {
                                androidx.compose.ui.geometry.Offset(
                                    x = ((area.left + area.right) / 2f / vmViewModel.screenSize.width).coerceIn(0f, 1f),
                                    y = ((area.top + area.bottom) / 2f / vmViewModel.screenSize.height).coerceIn(0f, 1f)
                                )
                            }
                            cursorMode == CURSOR_DISABLED -> androidx.compose.ui.geometry.Offset(0.5f, 0.92f)
                            else -> androidx.compose.ui.geometry.Offset(0.5f, 0.14f)
                        }
                    }

                    InputMagnifier(
                        inputEnabled = vmViewModel.textInputMode == TextInputMode.ENABLE || sdlTyping || zl1Typing,
                        state = vmViewModel.inputMagnifierState,
                        frame = { magnifierFrame },
                        frameVersion = { magnifierFrameVersion },
                        focusCenter = magnifierFocusCenter,
                        floatingContent = {
                            MagnifierFloatingControls(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(all = 4.dp),
                                onClose = { vmViewModel.inputMagnifierState.close() }
                            )
                        }
                    )

                    //鼠标变更为抓获模式时，应该关闭输入框
                    LaunchedEffect(cursorMode) {
                        if (cursorMode == CURSOR_DISABLED && !sdlImeVisible) vmViewModel.disableInputMode()
                    }

                    // Unified Cubiq-style fullscreen loading screen for Java Edition across ALL control modes (ZL1, ZL2, Pocket, SDL)
                    val javaGameHandler = vmViewModel.session.handler as? GameHandler
                    if (javaGameHandler != null) {
                        var userDismissedLoading by remember { mutableStateOf(false) }
                        var showCloseConfirm by remember { mutableStateOf(false) }
                        var loadingStatus by remember { mutableStateOf("Initializing game engine...") }
                        LaunchedEffect(javaGameHandler.isGameRendering, userDismissedLoading) {
                            if (javaGameHandler.isGameRendering || userDismissedLoading) return@LaunchedEffect
                            delay(1500L)
                            if (!javaGameHandler.isGameRendering) loadingStatus = "Loading core resources..."
                            delay(2500L)
                            if (!javaGameHandler.isGameRendering) loadingStatus = "Preparing graphics renderer..."
                            delay(3000L)
                            if (!javaGameHandler.isGameRendering) loadingStatus = "Starting title screen..."
                        }

                        if (showCloseConfirm) {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { showCloseConfirm = false },
                                containerColor = Color(0xFF1E2026),
                                title = {
                                    Text(
                                        text = "Close Minecraft?",
                                        fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = Color.White
                                    )
                                },
                                text = {
                                    Text(
                                        text = "Do you really want to close Minecraft?",
                                        fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                                        color = Color(0xFFE0E0E0)
                                    )
                                },
                                confirmButton = {
                                    com.movtery.zalithlauncher.ui.components.MinecraftButton(
                                        text = "YES",
                                        style = com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle.RED,
                                        onClick = {
                                            showCloseConfirm = false
                                            com.movtery.zalithlauncher.terracotta.Terracotta.setWaiting(false)
                                            runCatching {
                                                CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt(), 0, true)
                                                CallbackBridge.sendKeyPress(LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt(), 0, false)
                                                CallbackBridge.nativeSetWindowAttrib(0x00020001, 1)
                                            }
                                            ZLNativeInvoker.closeFromMenu()
                                        },
                                        modifier = Modifier.height(34.dp),
                                        fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)
                                    )
                                },
                                dismissButton = {
                                    com.movtery.zalithlauncher.ui.components.MinecraftButton(
                                        text = "NO",
                                        style = com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle.STONE,
                                        onClick = { showCloseConfirm = false },
                                        modifier = Modifier.height(34.dp),
                                        fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)
                                    )
                                }
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = !javaGameHandler.isGameRendering && !userDismissedLoading,
                            enter = androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.fadeOut()
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.foundation.Image(
                                    painter = painterResource(R.drawable.art_mounts_of_mayhem),
                                    contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.55f))
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Text(
                                        text = "Cubiq Launcher",
                                        color = Color.White,
                                        fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        fontSize = androidx.compose.ui.unit.TextUnit(32f, androidx.compose.ui.unit.TextUnitType.Sp)
                                    )
                                    Text(
                                        text = "Minecraft Java Edition",
                                        color = Color(0xFFD0D0D0),
                                        fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                                        fontSize = androidx.compose.ui.unit.TextUnit(18f, androidx.compose.ui.unit.TextUnitType.Sp)
                                    )
                                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
                                    com.movtery.zalithlauncher.ui.components.MinecraftPixelDonutSpinner(size = 38.dp)
                                    Text(
                                        text = loadingStatus,
                                        color = Color(0xFFA0A0A0),
                                        fontFamily = com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily,
                                        fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 18.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    com.movtery.zalithlauncher.ui.components.MinecraftButton(
                                        text = "HIDE",
                                        style = com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle.STONE,
                                        onClick = { userDismissedLoading = true },
                                        modifier = Modifier.height(34.dp).widthIn(min = 84.dp),
                                        fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)
                                    )
                                    com.movtery.zalithlauncher.ui.components.MinecraftButton(
                                        text = "CLOSE",
                                        style = com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle.RED,
                                        onClick = { showCloseConfirm = true },
                                        modifier = Modifier.height(34.dp).widthIn(min = 84.dp),
                                        fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)
                                    )
                                }
                            }
                        }
                    }



                    val operation by vmViewModel.openFolderOperation.collectAsStateWithLifecycle()

                    OpenFolderLayer(

                        modifier = Modifier.fillMaxSize(),

                        operation = operation,

                        requestClose = {

                            vmViewModel.clearFolder()

                        },

                        lifecycleScope = lifecycleScope

                    )

                }

            }

        }

    }



    override fun getTaskDescriptionTitle(): String? {

        return runCatching {

            vmViewModel.session.activityTitle

        }.getOrNull()

    }



    private var multicastLock: android.net.wifi.WifiManager.MulticastLock? = null



    override fun onResume() {

        super.onResume()

        runCatching {

            val wifi = applicationContext.getSystemService(android.content.Context.WIFI_SERVICE) as? android.net.wifi.WifiManager

            if (multicastLock == null) {

                multicastLock = wifi?.createMulticastLock("CubiqLANMulticastLock")?.apply {

                    setReferenceCounted(true)

                }

            }

            multicastLock?.acquire()

        }

        runCatching {
            val view = gameSurfaceView
            // Do NOT call ZLBridge.setupBridgeWindow() from onResume() on an already-bound surface:
            // invoking br_setup_window() on the UI thread while the render thread owns the EGLSurface/swapchain
            // triggers EGL_BAD_ACCESS / BLASTBufferQueue NO_BUFFER_AVAILABLE black screens.
            // surfaceCreated() handles rebinding whenever Android creates a fresh surface.
            if (SdlBridge.sdlEnabled) {
                org.libsdl.app.SDLActivity.getSDLSurface()?.let { surface ->
                    surface.post {
                        surface.surfaceChanged()
                    }
                }
            }
            val viewWidth = view?.width ?: 0
            val viewHeight = view?.height ?: 0
            if (viewWidth > 0 && viewHeight > 0) {
                requestRefreshWindowSize(screenSize = referenceScreenSize(fallback = IntSize(viewWidth, viewHeight)))
            }
        }

        withHandler { onResume() }

        zl1Controller?.onResume()

        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_FOCUSED, 1)

        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_HOVERED, 1)

    }



    override fun onPause() {

        super.onPause()

        runCatching {

            if (multicastLock?.isHeld == true) {

                multicastLock?.release()

            }

        }

        withHandler { onPause() }

        zl1Controller?.onPause()

        CallbackBridge.resetInputState()

        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_FOCUSED, 0)

        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_HOVERED, 0)

    }



    override fun onStart() {

        super.onStart()

        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_HOVERED, 1)

    }



    override fun onStop() {

        super.onStop()

        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_HOVERED, 0)

    }



    override fun onWindowFocusChanged(hasFocus: Boolean) {

        super.onWindowFocusChanged(hasFocus)

        if (!hasFocus) {

            CallbackBridge.resetInputState()

        }

        CallbackBridge.nativeSetWindowAttrib(LwjglGlfwKeycode.GLFW_FOCUSED, if (hasFocus) 1 else 0)

    }



    override fun onConfigurationChanged(newConfig: Configuration) {

        super.onConfigurationChanged(newConfig)

        vmViewModel.onConfigurationChanged()

        zl1Controller?.onConfigurationChanged(newConfig)

    }



    /**

     * SDL 会在窗口创建等时机按窗口宽高动态请求方向，导致有可能被设置为竖屏,

     * 在此处重写强制锁定为 sensorLandscape 即可

     */

    override fun setRequestedOrientation(requestedOrientation: Int) {

        super.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)

    }



    override fun onPostResume() {

        super.onPostResume()

        if (vmViewModel.isRunning) {

            requestRefreshWindowSize(screenSize = vmViewModel.screenSize)

        }

    }



    /**

     * 尺寸刷新的参照屏幕尺寸

     * 自定义分辨率下游戏 Surface 不再铺满全屏，其视图尺寸不能作为参照，此时优先使用全屏布局尺寸

     */

    private fun referenceScreenSize(fallback: IntSize): IntSize {

        return vmViewModel.screenSize.takeIf { it.width > 0 && it.height > 0 } ?: fallback

    }



    private var lastWindowSize: IntSize? = null

    private var refreshSizeJob: Job? = null

    private var pendingRefreshSize: IntSize? = null

    /**

     * 事件驱动的窗口尺寸刷新入口

     */

    private fun requestRefreshWindowSize(screenSize: IntSize) {

        if (screenSize.width <= 0 || screenSize.height <= 0) return

        if (screenSize.width < screenSize.height && vmViewModel.screenSize != screenSize) return
        pendingRefreshSize = screenSize

        refreshSizeJob?.cancel()

        refreshSizeJob = lifecycleScope.launch {

            delay(50L.milliseconds)

            val size = pendingRefreshSize ?: return@launch

            pendingRefreshSize = null

            withContext(Dispatchers.Main) {

                refreshWindowSize(screenSize = size)

            }

        }

    }



    private fun refreshWindowSize(

        screenSize: IntSize

    ): IntSize {

        val newSize = withHandler {

            when (type) {

                HandlerType.GAME -> computeGameRenderSize(screenSize)

                HandlerType.JVM -> IntSize(

                    getDisplayFriendlyRes(screenSize.width, 0.8f),

                    getDisplayFriendlyRes(screenSize.height, 0.8f)

                )

            }

        }

        // Reapplying setFixedSize from surfaceChanged can trigger another resize.
        if (usesVulkan && lastWindowSize == newSize && surfaceBufferSize.value == newSize) return newSize
        lastWindowSize = newSize



        val surfaceView = gameSurfaceView as? SurfaceView
        if (usesVulkan && surfaceView != null) {
            surfaceView.holder.setFixedSize(newSize.width, newSize.height)
        } else {
            applySizeToSurface?.invoke(newSize.width, newSize.height)
        }

        ZLBridgeStates.onWindowChange()

        CallbackBridge.sendUpdateWindowSize(newSize.width, newSize.height)

        EventBus.getDefault().post(RefreshHotbarEvent())

        if (SdlBridge.sdlEnabled) {

            SDLActivity.getSDLSurface()?.let { surface ->

                surface.surfaceChanged()

                surface.nativeResize(newSize.width, newSize.height)

            }

        }



        return newSize

    }



    override fun onDestroy() {
        com.movtery.zalithlauncher.social.DiscordRpcManager.setInLauncher(this)
        magnifierHandler.removeCallbacksAndMessages(null)
        magnifierBitmap?.recycle()
        magnifierBitmap = null
        magnifierFrame = null
        stopAllService()
        zl1Controller?.onDestroy()
        zl1Controller = null
        runCatching {
            CallbackBridge.nativeSetWindowAttrib(0x00020001, 1)
        }
        withHandler { onDestroy() }
        SdlBridge.reset()
        FliteTts.shutdown()
        super.onDestroy()
    }



    private fun stopAllService() {

        stopService(Intent(this, GameService::class.java))

        if (TerracottaVPNService.isRunning()) {

            //停止指令必须用 stopService 下发

            stopService(Intent(this, TerracottaVPNService::class.java))

        }

    }



    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && SdlBridge.sdlEnabled) {
            org.libsdl.app.SDLActivity.onGameTouch(event.rawX, event.rawY)
        }
        return super.dispatchTouchEvent(event)
    }

    @SuppressLint("RestrictedApi")

    override fun dispatchTrackballEvent(event: MotionEvent): Boolean {

        if (isZl1GameMode && zl1Controller?.dispatchTrackballEvent(event) == true) {
            return true
        }

        return super.dispatchTrackballEvent(event)

    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {

        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            return super.dispatchKeyEvent(event)
        }

        if (!vmViewModel.keyHandle) return super.dispatchKeyEvent(event)

        if (isZl1GameMode) {
            val controller = zl1Controller
            if (controller != null) {
                val fromMouse = event.device != null &&
                        ((event.source and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE ||
                         (event.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE)
                if (event.keyCode == KeyEvent.KEYCODE_BACK && !fromMouse) {
                    return super.dispatchKeyEvent(event)
                }
                if (controller.dispatchKeyEvent(event)) {
                    return true
                }
            }
            return super.dispatchKeyEvent(event)
        }



        val isPressed = event.action == KeyEvent.ACTION_DOWN



        val code = AllSettings.physicalKeyImeCode.state

        if (isPressed && code != null && event.keyCode == code) {

            //用户按下了绑定呼出输入法的按键

            //开启或关闭输入法

            vmViewModel.textInputMode = vmViewModel.textInputMode.switch()

            return true

        }

        if (vmViewModel.textInputMode == TextInputMode.ENABLE) {

            if (isPressed && !vmViewModel.keyCanHandle(event)) {

                return super.dispatchKeyEvent(event)

            }



            if (isPressed) {

                vmViewModel.handleSpecialKey(event)

            }



            if (event.keyCode == KeyEvent.KEYCODE_TAB) {

                //对于Tab键，为了避免选中其他的组件，这里应该直接拦截

                return true

            }

            //在输入文本的时候，应该避免继续处理按键事件

            //否则输入法的一些功能键会失效

            return super.dispatchKeyEvent(event)

        }

        event.device?.let {

            val source = event.source

            if (source and InputDevice.SOURCE_MOUSE_RELATIVE == InputDevice.SOURCE_MOUSE_RELATIVE ||

                source and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE) {



                if (event.keyCode == KeyEvent.KEYCODE_BACK) {

                    //一些系统会将鼠标右键当成KEYCODE_BACK来处理，需要在这里进行拦截

                    //然后发送真实的鼠标右键

                    withHandler { sendMouseRight(isPressed) }

                    return false

                }

            }

        }

        withHandler {

            if (shouldIgnoreKeyEvent(event)) {

                return super.dispatchKeyEvent(event)

            }

        }

        return true

    }



    @Keep

    fun messageboxShowMessageBox(

        flags: Int,

        title: String?,

        message: String?,

        buttonFlags: IntArray,

        buttonIds: IntArray,

        buttonTexts: Array<String?>,

        colors: IntArray?

    ): Int = SDLActivity.messageboxShowMessageBox(

        this, flags, title, message, buttonFlags, buttonIds, buttonTexts, colors

    )



    /**

     * 请求系统将屏幕切换到设备支持的最高刷新率，避免游戏帧率被系统限制在自选的较低刷新档位

     *

     * 参考 MinecraftGLSurface（https://github.com/AngelAuraMC/Amethyst-Android/blob/v3_openjdk/app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/MinecraftGLSurface.java）

     */

    private fun voteMaxDisplayRefreshRate(surface: Surface) {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

        val mode = display.mode
        val maxRefreshRate = maxOf(mode.refreshRate, *mode.alternativeRefreshRates)

        surface.setFrameRate(

            maxRefreshRate,

            Surface.FRAME_RATE_COMPATIBILITY_DEFAULT,

            Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS

        )

    }



    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {

        val nativeSurface = Surface(surface)

        withHandler { mIsSurfaceDestroyed = false }

        voteMaxDisplayRefreshRate(nativeSurface)

        SdlBridge.prepareSurface(this, nativeSurface, gameSurfaceView?.parent as? ViewGroup, surface)

        //游戏请求 GLFW direct gamepad 时的通知接收方

        CallbackBridge.setDirectGamepadEnableHandler {

            LoggerBridge.append("ZalithLauncher: Direct gamepad handler enabled")

        }

        if (vmViewModel.isRunning) {

            if (SdlBridge.sdlEnabled) {

                SDLActivity.getSDLSurface()?.surfaceCreated()

            }

            ZLBridge.setupBridgeWindow(nativeSurface)

            return

        }

        vmViewModel.isRunning = true



        lifecycleScope.launch(Dispatchers.Default) {

            val screenSize = vmViewModel.screenSizeBridge.awaitData()

            val currentSize = withContext(Dispatchers.Main) {

                refreshWindowSize(screenSize = screenSize)

            }

            withHandler {

                execute(

                    surface = Surface(surface),

                    screenSize = currentSize,

                    scope = lifecycleScope

                )

            }

        }

    }



    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {

        if (withHandler { mIsSurfaceDestroyed }) return

        requestRefreshWindowSize(screenSize = referenceScreenSize(fallback = IntSize(width, height)))

    }



    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {

        val nativeSurface = SDLSurface.getNativeSurface()

        if (SdlBridge.beginSurfaceDestroy(surface, nativeSurface)) {

            if (SdlBridge.sdlEnabled) {

                SDLActivity.getSDLSurface()?.surfaceDestroyed()

            }

            SdlBridge.unregisterSurface(nativeSurface)

        }

        withHandler { mIsSurfaceDestroyed = true }

        return true

    }



    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        captureMagnifierFrame()
    }



    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        surfaceBufferSize.value = IntSize(width, height)

        if (withHandler { mIsSurfaceDestroyed }) return

        val viewWidth = gameSurfaceView?.width ?: 0

        val viewHeight = gameSurfaceView?.height ?: 0

        if (viewWidth <= 0 || viewHeight <= 0) return

        if (vmViewModel.isRunning && !usesVulkan && holder.surface.isValid) {
            ZLBridge.setupBridgeWindow(holder.surface)
        }

        requestRefreshWindowSize(screenSize = referenceScreenSize(fallback = IntSize(viewWidth, viewHeight)))

    }



    override fun surfaceCreated(holder: SurfaceHolder) {

        val surface = holder.surface

        withHandler { mIsSurfaceDestroyed = false }

        voteMaxDisplayRefreshRate(surface)

        SdlBridge.prepareSurface(this, surface, gameSurfaceView?.parent as? ViewGroup, holder)

        if (vmViewModel.isRunning) {
            if (SdlBridge.sdlEnabled) {
                SDLActivity.getSDLSurface()?.surfaceCreated(holder)
            }
            ZLBridge.setupBridgeWindow(surface)
            val viewWidth = gameSurfaceView?.width ?: 0
            val viewHeight = gameSurfaceView?.height ?: 0
            if (viewWidth > 0 && viewHeight > 0) {
                requestRefreshWindowSize(screenSize = referenceScreenSize(fallback = IntSize(viewWidth, viewHeight)))
            }
            return
        }

        vmViewModel.isRunning = true



        lifecycleScope.launch(Dispatchers.Default) {

            val screenSize = vmViewModel.screenSizeBridge.awaitData()

            val currentSize = withContext(Dispatchers.Main) {

                refreshWindowSize(screenSize = screenSize)

            }

            // Vulkan chooses its swapchain extent at startup. Let Android
            // acknowledge the requested buffer before starting the JVM, but never
            // block forever if the surface is destroyed during launch/rotation.
            if (usesVulkan) {
                kotlinx.coroutines.withTimeoutOrNull(2000L) {
                    surfaceBufferSize.first { it == currentSize || !surface.isValid }
                }
                if (!surface.isValid) {
                    vmViewModel.isRunning = false
                    return@launch
                }
            }

            withHandler {

                execute(

                    surface = surface,

                    screenSize = currentSize,

                    scope = lifecycleScope

                )

            }

        }

    }



    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceBufferSize.value = IntSize.Zero
        lastWindowSize = null

        val nativeSurface = holder.surface

        if (SdlBridge.beginSurfaceDestroy(holder, nativeSurface)) {

            if (SdlBridge.sdlEnabled) {

                SDLActivity.getSDLSurface()?.surfaceDestroyed(holder)

            }

            SdlBridge.unregisterSurface(nativeSurface)

        }

        if (!usesVulkan) {
            ZLBridge.releaseBridgeWindow()
        }

        withHandler { mIsSurfaceDestroyed = true }

    }



    @Composable

    private fun Screen(

        content: @Composable () -> Unit = {}

    ) {

        val imeInsets = WindowInsets.ime

        val inputArea by withHandler { inputArea }.collectAsStateWithLifecycle()

        val density = LocalDensity.current



        BoxWithConstraints(

            modifier = Modifier

                .fillMaxSize()

                .background(Color.Black)

        ) {

            val screenSize = rememberBoxSize()



            val changed by vmViewModel.onConfigurationChanged.collectAsStateWithLifecycle()

            LaunchedEffect(screenSize, changed) {
                val isGamePortrait = withHandler { type } == HandlerType.GAME && screenSize.width < screenSize.height
                if (screenSize.width <= 0 || screenSize.height <= 0) return@LaunchedEffect
                if (isGamePortrait) {
                    if (!usesVulkan) return@LaunchedEffect
                    // A rotation cancels this effect. In persistent portrait windows,
                    // fit a landscape buffer instead of waiting forever for rotation.
                    delay(500L)
                }
                vmViewModel.screenSize = screenSize
                vmViewModel.screenSizeBridge.provideData(screenSize)
                if (changed || (usesVulkan && vmViewModel.isRunning)) {
                    requestRefreshWindowSize(screenSize = screenSize)
                    vmViewModel.onConfigurationChanged(false)
                }
            }



            //游戏模式下使用自定义分辨率时，游戏画面等比缩放居中显示（黑边）

            val letterboxed = withHandler { type } == HandlerType.GAME &&

                    needsGameLetterbox(screenSize)

            val renderSize = rememberGameRenderSize(screenSize)

            val displaySize = if (letterboxed && screenSize.width > 0 && screenSize.height > 0) computeGameDisplayLayout(screenSize, renderSize).displaySize else screenSize



            val startedWithZl1 = androidx.compose.runtime.remember {
                isZl1GameMode.also { zl1Active ->
                    (vmViewModel.session.handler as? GameHandler)?.isZl1HostActive = zl1Active
                }
            }

            AndroidView(

                modifier = Modifier

                    .then(

                        if (displaySize == screenSize) Modifier.fillMaxSize()

                        else Modifier

                            .align(Alignment.Center)

                            .size(

                                width = with(density) { displaySize.width.toDp() },

                                height = with(density) { displaySize.height.toDp() }

                            )

                    )

                    .absoluteOffset {

                        val area = inputArea ?: return@absoluteOffset IntOffset.Zero

                        val imeHeight = imeInsets.getBottom(this@absoluteOffset)

                        val bottomDistance = screenSize.height - area.bottom

                        val bottomPadding = (imeHeight - bottomDistance).coerceAtLeast(0)

                        IntOffset(0, -bottomPadding)

                    },

                factory = { context ->

                    val isLtw = runCatching {
                        val r = Renderers.getCurrentRenderer()
                        r == LTWRenderer || r.getRendererId().contains("ltw")
                    }.getOrDefault(false)

                    val isMobileGlues = runCatching {
                        val r = Renderers.getCurrentRenderer()
                        r == com.movtery.zalithlauncher.game.renderer.renderers.MobileGluesRenderer ||
                            r.getRendererId().contains("mobileglues")
                    }.getOrDefault(false)

                    val shouldUseSurfaceView = usesVulkan || AllSettings.useSurfaceView.getValue() || isLtw || isMobileGlues

                    val insetsListener = View.OnApplyWindowInsetsListener { v, insets ->

                        if (SdlBridge.sdlEnabled && android.os.Build.VERSION.SDK_INT >= 30) {

                            SDLActivity.notifyImeVisibilityChanged(

                                insets.isVisible(android.view.WindowInsets.Type.ime())

                            )

                        }

                        v.onApplyWindowInsets(insets)

                    }

                    if (startedWithZl1) {

                        val controller = zl1Controller ?: ZL1InGameController(

                            activity = this@VMActivity,

                            lifecycleScope = lifecycleScope,

                            useTouchControllerProxy = (vmViewModel.session.handler as? GameHandler)?.enableTouchProxy == true,

                            useSurfaceView = shouldUseSurfaceView,

                            surfaceCallback = this@VMActivity,

                            textureListener = this@VMActivity,

                            insetsListener = insetsListener,

                            renderViewCreatedListener = { renderView, isSurface ->

                                gameSurfaceView = renderView

                                applySizeToSurface = if (isSurface) {

                                    val surfaceView = renderView as SurfaceView

                                    { width, height ->

                                        surfaceView.post {

                                            surfaceView.holder.setFixedSize(width, height)

                                        }

                                    }

                                } else {

                                    val textureView = renderView as TextureView

                                    { width, height ->

                                        textureView.surfaceTexture?.setDefaultBufferSize(width, height)

                                    }

                                }

                            },

                            onToggleLog = {
                                (vmViewModel.session.handler as? GameHandler)?.toggleLogState()
                            }
                        ).also { zl1Controller = it }
                        controller.rootBinding.root
                    } else {

                        val view = if (shouldUseSurfaceView) {

                            //使用 SurfaceView 渲染 (RGBX_8888 强制完全不透明，消除透明混合导致的白色发灰遮罩)

                            SurfaceView(context).apply {
                                // Use default SurfaceView lifecycle so backgrounding cleanly fires
                                // surfaceDestroyed() and resuming delivers a fresh Surface to surfaceCreated(),
                                // preventing Android 14/15 BLASTBufferQueue stale-buffer black screens.
                                holder.setFormat(PixelFormat.RGBX_8888)

                                holder.addCallback(this@VMActivity)

                                // SDL 模式需要父 ViewGroup（输入法 EditText 附加用）

                                gameSurfaceView = this

                            }.also { surface ->

                                applySizeToSurface = { width, height ->

                                    surface.post {

                                        surface.holder.setFixedSize(width, height)

                                    }

                                }

                            }

                        } else {

                            TextureView(context).apply {

                                isOpaque = true

                                alpha = 1.0f



                                surfaceTextureListener = this@VMActivity

                            }.also { texture ->

                                gameSurfaceView = texture

                                applySizeToSurface = { width, height ->

                                    texture.surfaceTexture?.setDefaultBufferSize(width, height)

                                }

                            }

                        }

                        view.setOnApplyWindowInsetsListener(insetsListener)

                        view

                    }

                }

            )



            content()

        }

    }

}



/**

 * 让VMActivity进入运行游戏模式

 * @param version 指定版本

 */

fun runGame(

    context: Context,

    version: Version,

    account: Account,

) {

    startGameService(context)

    val intent = Intent(context, VMActivity::class.java).apply {

        putExtra(INTENT_RUN_GAME, true)

        putExtra(INTENT_GAME_CONFIG, LaunchConfig(version, account))

    }

    context.startActivity(intent)

}



/**

 * 让VMActivity进入运行Jar模式

 * @param jarFile 指定 jar 文件

 * @param jreName 指定使用的 Java 环境，null 则为自动选择

 * @param customArgs 指定 jvm 参数

 */

fun runJar(

    context: Context,

    jarFile: File,

    jreName: String? = null,

    customArgs: String? = null

) {

    val targetJre = jreName ?: RuntimesManager.getExactJreName(8) ?: com.movtery.zalithlauncher.components.jre.Jre.JRE_8.jreName



    val jvmArgsPrefix = customArgs?.let { "$it " } ?: ""

    val jvmArgs = "$jvmArgsPrefix-jar ${jarFile.absolutePath}"



    val jvmLaunchInfo = JvmLaunchInfo(

        jvmArgs = jvmArgs,

        jreName = targetJre

    )



    startGameService(context)



    val intent = Intent(context, VMActivity::class.java).apply {

        putExtra(INTENT_RUN_JAR, true)

        putExtra(INTENT_JAR_INFO, jvmLaunchInfo)

    }

    context.startActivity(intent)

}



private fun startGameService(context: Context) {

    runCatching {

        //应用处于后台等受限状态时系统会拒绝启动，此时无需保活，忽略即可

        context.startService(Intent(context, GameService::class.java))

    }

}

@Composable
private fun MagnifierFloatingControls(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            color = Color.Black.copy(alpha = 0.55f),
            contentColor = Color.White,
            shape = MaterialTheme.shapes.small
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(
                        modifier = Modifier
                            .size(36.dp)
                            .focusProperties { canFocus = false },
                        onClick = { menuExpanded = true }
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = stringResource(R.string.generic_more)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = MaterialTheme.shapes.large,
                        properties = PopupProperties(focusable = false)
                    ) {
                        DropdownMenuItem(
                            modifier = Modifier.focusProperties { canFocus = false },
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.game_menu_option_ime_magnifier_auto_show)
                                    )
                                    Checkbox(
                                        modifier = Modifier.focusProperties { canFocus = false },
                                        checked = AllSettings.imeMagnifierAutoShow.state,
                                        onCheckedChange = {
                                            AllSettings.imeMagnifierAutoShow.save(
                                                !AllSettings.imeMagnifierAutoShow.state
                                            )
                                        }
                                    )
                                }
                            },
                            onClick = {
                                AllSettings.imeMagnifierAutoShow.save(
                                    !AllSettings.imeMagnifierAutoShow.state
                                )
                            }
                        )
                    }
                }
                IconButton(
                    modifier = Modifier
                        .size(36.dp)
                        .focusProperties { canFocus = false },
                    onClick = onClose
                ) {
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.generic_close)
                    )
                }
            }
        }
    }
}

