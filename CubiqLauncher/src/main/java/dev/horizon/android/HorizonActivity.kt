package dev.horizon.android

import android.app.NativeActivity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.text.InputType
import android.util.Log
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.drawerlayout.widget.DrawerLayout
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.movtery.zalithlauncher.setting.AllStaticSettings
import com.movtery.zalithlauncher.ui.subassembly.view.GameMenuViewWrapper
import com.movtery.zalithlauncher.databinding.ViewGameMenuBinding
import net.kdt.pojavlaunch.customcontrols.mouse.HotbarView
import net.kdt.pojavlaunch.customcontrols.mouse.Touchpad
import net.kdt.pojavlaunch.customcontrols.mouse.InGUIEventProcessor
import net.kdt.pojavlaunch.customcontrols.mouse.InGameEventProcessor
import net.kdt.pojavlaunch.Tools
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.core.app.ActivityOptionsCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.savedstate.*
import com.movtery.inputmap.keycodes.ControlEventKeycode
import com.movtery.layer_controller.ControlBoxLayout
import com.movtery.layer_controller.data.HideLayerWhen
import com.movtery.layer_controller.event.ClickEvent
import com.movtery.layer_controller.event.EventHandler
import com.movtery.layer_controller.layout.ControlLayout
import com.movtery.layer_controller.layout.loadLayoutFromFile
import com.movtery.layer_controller.layout.loadLayoutFromString
import com.movtery.layer_controller.observable.ObservableControlLayout
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.bridge.CURSOR_DISABLED
import com.movtery.zalithlauncher.bridge.CURSOR_ENABLED
import com.movtery.zalithlauncher.bridge.ZLBridgeStates
import com.movtery.zalithlauncher.game.input.EfficientAndroidLWJGLKeycode
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.enums.MouseControlMode
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import com.movtery.zalithlauncher.ui.components.MinecraftPixelDonutSpinner
import com.movtery.zalithlauncher.ui.components.MenuState
import com.movtery.zalithlauncher.ui.control.input.InputMagnifier
import com.movtery.zalithlauncher.ui.control.input.InputMagnifierState
import com.movtery.zalithlauncher.ui.control.Keyboard
import com.movtery.zalithlauncher.ui.control.MinecraftHotbar
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_DOWN
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_DOWN_SINGLE
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_UP
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SCROLL_UP_SINGLE
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SWITCH_IME
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SWITCH_MENU
import com.movtery.zalithlauncher.ui.control.event.LAUNCHER_EVENT_SWITCH_MOUSE
import com.movtery.zalithlauncher.ui.control.gamepad.GamepadKeyListener
import com.movtery.zalithlauncher.ui.control.gamepad.GamepadOnActionListener
import com.movtery.zalithlauncher.ui.control.gamepad.GamepadStickMovementListener
import com.movtery.zalithlauncher.ui.control.gamepad.SimpleGamepadCapture
import com.movtery.zalithlauncher.context.copyAssetFile
import com.movtery.zalithlauncher.game.control.ControlManager
import com.movtery.zalithlauncher.setting.enums.toAction
import com.movtery.zalithlauncher.ui.activities.startEditorActivity
import com.movtery.zalithlauncher.ui.dialog.SelectMouseDialog
import com.movtery.zalithlauncher.ui.dialog.SelectControlsDialog
import com.movtery.zalithlauncher.ui.components.FloatingBall
import com.movtery.zalithlauncher.ui.screens.game.elements.DraggableGameBall
import com.movtery.zalithlauncher.ui.control.gyroscope.Zl1GyroControl
import com.movtery.zalithlauncher.ui.control.gyroscope.isGyroscopeAvailable
import com.movtery.zalithlauncher.ui.control.hotbarPercentage
import com.movtery.zalithlauncher.ui.control.mouse.MousePointer
import com.movtery.zalithlauncher.ui.control.mouse.SwitchableMouseLayout
import com.movtery.zalithlauncher.ui.control.mouse.getMouseFile
import com.movtery.zalithlauncher.ui.control.mouse.mouseFixedPosition
import com.movtery.zalithlauncher.utils.file.ifExists
import com.movtery.zalithlauncher.ui.screens.game.elements.*
import com.movtery.zalithlauncher.ui.screens.main.control_editor.ControlEditor
import com.movtery.zalithlauncher.ui.theme.ZalithLauncherTheme
import com.movtery.zalithlauncher.ui.toAndroidString
import com.movtery.zalithlauncher.ui.components.rememberBoxSize
import com.movtery.zalithlauncher.utils.capture.CubiqScreenRecorder
import com.movtery.zalithlauncher.utils.computeGameRenderSize
import com.movtery.zalithlauncher.utils.currentGameDisplayLayout
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.viewmodel.EditorViewModel
import com.movtery.zalithlauncher.viewmodel.GamepadViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Native host activity for Horizon (Minecraft Rust Edition).
 * Hosts the launcher controls UI (ZL1, ZL2, Mojo, Pocket) and forwards all game controls,
 * mouse/cursor, scroll, gamepad, gyro, and unconsumed multi-touch gestures directly into
 * NativeActivity's AInputQueue for libhorizon_android.so (winit).
 */
open class HorizonActivity : NativeActivity(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner, OnBackPressedDispatcherOwner, ActivityResultRegistryOwner, CubiqScreenRecorder.GameSurfaceProvider {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val appViewModelStore = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val backDispatcher = OnBackPressedDispatcher()

    private val activityResultRegistryImpl = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            val intent = contract.createIntent(this@HorizonActivity, input)
            if (intent.action == "androidx.activity.result.contract.action.REQUEST_PERMISSIONS") {
                val permissions = intent.getStringArrayExtra("androidx.activity.result.contract.extra.PERMISSIONS") ?: emptyArray()
                androidx.core.app.ActivityCompat.requestPermissions(this@HorizonActivity, permissions, requestCode)
            } else {
                this@HorizonActivity.startActivityForResult(intent, requestCode, options?.toBundle())
            }
        }
    }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = appViewModelStore
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val onBackPressedDispatcher: OnBackPressedDispatcher get() = backDispatcher
    override val activityResultRegistry: ActivityResultRegistry get() = activityResultRegistryImpl

    companion object {
        private const val TAG = "HorizonActivity"

        /** Blur radius (dp) applied to the game surface behind the menu/overlay window. */
        private const val OVERLAY_BLUR_RADIUS_DP = 24f

        @Volatile private var sCancelFolderCopy = false
        @Volatile private var sCopyFilesDone = 0
        @Volatile private var sCopyFilesTotal = 0
        @Volatile private var sCopyCurrentFile = ""

        @JvmStatic
        fun cancelFolderCopy() {
            sCancelFolderCopy = true
        }

        @JvmStatic
        fun getFolderCopyProgress(): String {
            return "$sCopyFilesDone|$sCopyFilesTotal|${sCopyCurrentFile}"
        }

        @JvmStatic
        fun copyFolderTree(context: Context?, treeUriString: String?, destDirPath: String?): String {
            sCancelFolderCopy = false
            sCopyFilesDone = 0
            sCopyFilesTotal = 0
            sCopyCurrentFile = "Scanning folder..."
            return try {
                if (context == null || treeUriString == null || destDirPath == null) {
                    return "ERROR: Invalid folder import arguments"
                }
                val treeUri = android.net.Uri.parse(treeUriString)
                val treeDocId = try {
                    android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                } catch (_: Throwable) {
                    android.provider.DocumentsContract.getDocumentId(treeUri)
                }
                if (treeDocId.isNullOrEmpty()) {
                    return "ERROR: Could not resolve selected folder ID"
                }
                var folderName: String? = null
                runCatching {
                    val docUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
                    context.contentResolver.query(
                        docUri,
                        arrayOf(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                        null, null, null
                    )?.use { c ->
                        if (c.moveToFirst() && !c.isNull(0)) {
                            val name = c.getString(0)?.trim()
                            if (!name.isNullOrEmpty()) folderName = name
                        }
                    }
                }
                val resolvedName = (folderName ?: treeDocId.substringAfterLast('/').substringAfterLast(':').ifEmpty { "imported_world" })
                    .replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]"), "_")
                    .trim()
                    .let { if (it.isEmpty() || it == "." || it == "..") "imported_world" else it }

                val baseDir = File(destDirPath).apply { if (!exists()) mkdirs() }
                var destFolder = File(baseDir, resolvedName)
                var suffix = 1
                while (destFolder.exists()) {
                    destFolder = File(baseDir, "$resolvedName ($suffix)")
                    suffix++
                }
                if (!destFolder.mkdirs() && !destFolder.exists()) {
                    return "ERROR: Failed to create destination folder ${destFolder.name}"
                }
                val totalCounter = intArrayOf(0)
                countFolderFiles(context.contentResolver, treeUri, treeDocId, 0, totalCounter)
                sCopyFilesTotal = totalCounter[0].coerceAtLeast(1)

                val fileCount = intArrayOf(0)
                copyFolderChildren(context.contentResolver, treeUri, treeDocId, destFolder, 0, fileCount)
                if (sCancelFolderCopy) {
                    destFolder.deleteRecursively()
                    return "ERROR: Import cancelled"
                }
                if (fileCount[0] == 0) {
                    destFolder.deleteRecursively()
                    return "ERROR: Selected folder was empty or required direct SAF stream"
                }
                destFolder.name
            } catch (err: Throwable) {
                Log.e(TAG, "copyFolderTree failed", err)
                "ERROR: ${err.message?.takeIf { it.isNotEmpty() } ?: err.javaClass.simpleName}"
            }
        }

        private fun countFolderFiles(
            resolver: android.content.ContentResolver?,
            treeUri: android.net.Uri?,
            parentDocId: String?,
            depth: Int,
            count: IntArray
        ) {
            if (sCancelFolderCopy || resolver == null || treeUri == null || parentDocId == null) return
            if (depth > 20 || count[0] > 20000) return
            val childrenUri = runCatching {
                android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            }.getOrNull() ?: return
            val subDirs = ArrayList<String>()
            runCatching {
                resolver.query(
                    childrenUri,
                    arrayOf(
                        android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null, null, null
                )?.use { c ->
                    while (!sCancelFolderCopy && c.moveToNext()) {
                        val childId = if (c.isNull(0)) null else c.getString(0)
                        val mime = if (c.isNull(1)) "" else c.getString(1)
                        if (childId != null) {
                            if (android.provider.DocumentsContract.Document.MIME_TYPE_DIR == mime) {
                                subDirs.add(childId)
                            } else {
                                count[0]++
                            }
                        }
                    }
                }
            }
            for (subId in subDirs) {
                if (sCancelFolderCopy) return
                countFolderFiles(resolver, treeUri, subId, depth + 1, count)
            }
        }

        private fun copyFolderChildren(
            resolver: android.content.ContentResolver?,
            treeUri: android.net.Uri?,
            parentDocId: String?,
            destDir: File?,
            depth: Int,
            fileCount: IntArray
        ) {
            if (sCancelFolderCopy || resolver == null || treeUri == null || parentDocId == null || destDir == null) return
            if (depth > 20 || fileCount[0] > 20000) return
            if (!destDir.exists()) destDir.mkdirs()
            val childrenUri = runCatching {
                android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            }.getOrNull() ?: return
            val entries = ArrayList<Array<String>>()
            runCatching {
                resolver.query(
                    childrenUri,
                    arrayOf(
                        android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null, null, null
                )?.use { c ->
                    while (!sCancelFolderCopy && c.moveToNext()) {
                        val id = if (c.isNull(0)) null else c.getString(0)
                        val name = if (c.isNull(1)) null else c.getString(1)
                        val mime = if (c.isNull(2)) "" else c.getString(2)
                        if (id != null && !name.isNullOrEmpty()) entries.add(arrayOf(id, name, mime))
                    }
                }
            }
            val buffer = ByteArray(65536)
            for (entry in entries) {
                if (sCancelFolderCopy) return
                val childDocId = entry[0]
                val childName = entry[1].replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]"), "_").trim()
                if (childName.isEmpty() || childName == "." || childName == "..") continue
                if (android.provider.DocumentsContract.Document.MIME_TYPE_DIR == entry[2]) {
                    copyFolderChildren(resolver, treeUri, childDocId, File(destDir, childName), depth + 1, fileCount)
                } else {
                    if (++fileCount[0] > 20000) break
                    sCopyCurrentFile = childName
                    val targetFile = File(destDir, childName)
                    runCatching {
                        val childUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                        resolver.openInputStream(childUri)?.use { input ->
                            targetFile.outputStream().use { out ->
                                var read = 0
                                while (!sCancelFolderCopy && input.read(buffer).also { read = it } != -1) {
                                    out.write(buffer, 0, read)
                                }
                            }
                        }
                    }
                    sCopyFilesDone = fileCount[0]
                }
            }
        }

        @JvmStatic
        fun installApk(context: Context, apkFilePath: String) {
            val file = File(apkFilePath)
            if (!file.exists()) return
            runCatching {
                val m = android.os.StrictMode::class.java.getMethod("disableDeathOnFileUriExposure")
                m.invoke(null)
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setDataAndType(android.net.Uri.fromFile(file), "application/vnd.android.package-archive")
            }
            runCatching { context.startActivity(intent) }
        }

        @JvmStatic
        fun unsealHiddenApis() {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions("L")
                    Log.i(TAG, "Successfully exempted hidden APIs via HiddenApiBypass")
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Hidden API unseal failed: ${t.message}")
            }
        }

        init {
            unsealHiddenApis()
            try {
                val nativeLibDir = com.movtery.zalithlauncher.path.PathManager.DIR_NATIVE_LIB
                val angleGles = File(nativeLibDir, "libGLESv2_angle.so")
                val angleEgl = File(nativeLibDir, "libEGL_angle.so")
                if (angleGles.exists()) runCatching { System.load(angleGles.absolutePath) }
                if (angleEgl.exists()) runCatching { System.load(angleEgl.absolutePath) }

                var filesDir = File("/data/user/0/com.cubiq.app/files")
                if (!filesDir.exists()) {
                    filesDir = File("/data/data/com.cubiq.app/files")
                }
                val gfx = File(filesDir, "horizon-graphics.txt").takeIf { it.exists() }
                    ?: File(filesDir, ".local/horizon-client/26.3/horizon-graphics.txt")
                val api = if (gfx.exists()) {
                    Regex("""(?m)^graphicsApi:\s*(\S+)""").find(gfx.readText())?.groupValues?.getOrNull(1)
                } else null
                if (api == "gl" || api == "gles") {
                    android.system.Os.setenv("WGPU_BACKEND", "gl", true)
                } else if (api == "vulkan") {
                    android.system.Os.setenv("WGPU_BACKEND", "vulkan", true)
                } else {
                    android.system.Os.unsetenv("WGPU_BACKEND")
                }
                android.system.Os.setenv("WGPU_GL_FENCE_BEHAVIOR", "ignore", true)
            } catch (_: Throwable) {}
            try {
                var filesDir = File("/data/user/0/com.cubiq.app/files")
                if (!filesDir.exists()) {
                    filesDir = File("/data/data/com.cubiq.app/files")
                }
                val nativeLibDir = File(filesDir, "app_data/lib")
                nativeLibDir.mkdirs()

                val existingLd = android.system.Os.getenv("LD_LIBRARY_PATH") ?: ""
                android.system.Os.setenv("LD_LIBRARY_PATH", "${nativeLibDir.absolutePath}:$existingLd", true)

                val horizonLoaded = runCatching {
                    System.loadLibrary("horizon_android")
                    Log.i(TAG, "Loaded bundled libhorizon_android.so via System.loadLibrary")
                    true
                }.getOrDefault(false)

                if (!horizonLoaded) {
                    val horizonLib = File(nativeLibDir, "libhorizon_android.so")
                    if (horizonLib.exists()) {
                        runCatching {
                            System.load(horizonLib.absolutePath)
                            Log.i(TAG, "Loaded fallback libhorizon_android.so from ${horizonLib.absolutePath}")
                        }
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    private fun injectNativeLibraryPath(libDir: File) {
        runCatching {
            val cl = classLoader
            val pathListField = Class.forName("dalvik.system.BaseDexClassLoader").getDeclaredField("pathList")
            pathListField.isAccessible = true
            val pathList = pathListField.get(cl)

            val nativeLibDirsField = pathList.javaClass.getDeclaredField("nativeLibraryDirectories")
            nativeLibDirsField.isAccessible = true

            @Suppress("UNCHECKED_CAST")
            val nativeLibDirs = nativeLibDirsField.get(pathList) as? MutableList<File>
            if (nativeLibDirs != null && !nativeLibDirs.contains(libDir)) {
                nativeLibDirs.add(0, libDir)
            }

            try {
                val elementsField = pathList.javaClass.getDeclaredField("nativeLibraryPathElements")
                elementsField.isAccessible = true
                if (nativeLibDirs != null) {
                    val newElements = runCatching {
                        val m3 = pathList.javaClass.getDeclaredMethod(
                            "makePathElements",
                            List::class.java,
                            File::class.java,
                            List::class.java
                        ).apply { isAccessible = true }
                        m3.invoke(null, nativeLibDirs, null, ArrayList<java.io.IOException>())
                    }.getOrElse {
                        val m1 = pathList.javaClass.getDeclaredMethod("makePathElements", List::class.java)
                            .apply { isAccessible = true }
                        m1.invoke(null, nativeLibDirs)
                    }
                    elementsField.set(pathList, newElements)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "makePathElements failed: ${t.message}")
            }
        }.onFailure { t ->
            Log.w(TAG, "Failed to inject native library path: ${t.message}")
        }
    }

    private external fun nativeDocumentResult(request: Int, result: Int, uri: String?)
    private external fun nativeIsCursorGrabbed(): Boolean
    private external fun nativeSendKey(glfwKey: Int, pressed: Boolean)
    private external fun nativeSendCursorPos(x: Float, y: Float)
    private external fun nativeSendCursorDelta(dx: Float, dy: Float)
    private external fun nativeSendMouseButton(button: Int, pressed: Boolean)
    private external fun nativeSendScroll(dx: Double, dy: Double)
    private external fun nativeSendText(text: String)

    // Volt+ Rust engine JNI callbacks
    fun startWallpaper(path: String, sourceWidth: Int, sourceHeight: Int, width: Int, height: Int) {
        WallpaperPlayer.get().start(path, sourceWidth, sourceHeight, width, height)
    }
    fun stopWallpaper() { WallpaperPlayer.get().stop() }
    fun acquireWallpaperFrame(): java.nio.ByteBuffer? = WallpaperPlayer.get().acquire()
    fun releaseWallpaperFrame() { WallpaperPlayer.get().releaseFrame() }
    fun wallpaperStatus(): String = WallpaperPlayer.get().status()
    fun hasZalithStudio(): Boolean = false
    fun openZalithStudio(layoutPath: String?): Boolean = false
    fun versionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    }.getOrDefault("")
    fun releaseBuild(): Boolean = false
    @androidx.annotation.Keep
    fun firstFrame() {
        NativeMods.started(this)
        runOnUiThread { firstGameFrameState.value = true }
    }
    fun restart() {
        runOnUiThread {
            val launch = packageManager.getLaunchIntentForPackage(packageName)
                ?: Intent(this, HorizonActivity::class.java)
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(launch)
            Runtime.getRuntime().exit(0)
        }
    }

    @Volatile private var nativeBridgeAvailable = true
    private val firstGameFrameState = mutableStateOf(false)

    @androidx.annotation.Keep
    fun onNativeGrabChanged(grabbed: Boolean) {
        isEnginePointerCaptured = grabbed
        runOnUiThread {
            CallbackBridge.setGrabbed(grabbed)
            if (grabbed) {
                ZLBridgeStates.changeCursorMode(CURSOR_DISABLED)
                isVirtualMouseActive = false
            } else {
                ZLBridgeStates.changeCursorMode(CURSOR_ENABLED)
                isVirtualMouseActive = true
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var sprintForwardKeyHeld = false
    @Volatile private var sprintModifierHeld = false
    @Volatile private var sprintPulsePending = false
    @Volatile private var sprintPulseToken = 0

    private var isOverlayAttached = false
    private var overlayContainer: PassthroughOverlayLayout? = null
    private var gameOverlayContent: ComposeView? = null
    private var magnifierOverlayContent: ComposeView? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var overlayNeedsFocus = false
    private val inputMagnifierState = InputMagnifierState()
    @Volatile private var lastGameTapNormalized: Offset? = null
    private var gameImeVisible by mutableStateOf(false)
    private var gameImeBottom by mutableIntStateOf(0)
    private var resumeNeedsRedraw = false
    private val gameEditorFocusListener = android.view.ViewTreeObserver.OnGlobalFocusChangeListener { _, focused ->
        if (focused is EditText) {
            // The Rust engine owns this editor and reads its Editable for text and deletions.
            focused.post {
                if (focused.hasFocus() && focused.hasWindowFocus()) showGameKeyboard(focused)
            }
        }
    }
    private val gameImeLayoutListener = android.view.ViewTreeObserver.OnGlobalLayoutListener {
        ViewCompat.getRootWindowInsets(window.decorView)?.let(::updateGameImeVisibility)
    }

    private fun updateGameImeVisibility(insets: WindowInsetsCompat) {
        val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        val editor = (window.currentFocus as? EditText) ?: findGameEditText(window.decorView)
        val visible = !overlayNeedsFocus &&
            insets.isVisible(WindowInsetsCompat.Type.ime()) &&
            imeBottom > 0 &&
            (gameImeVisible || editor != null)
        gameImeBottom = if (visible) imeBottom else 0
        if (gameImeVisible == visible) return
        gameImeVisible = visible
        gameOverlayContent?.visibility = if (visible) View.INVISIBLE else View.VISIBLE
        magnifierOverlayContent?.visibility = if (visible) View.VISIBLE else View.GONE
        applyOverlayInputFlags()
    }
    private var windowManagerRef: WindowManager? = null

    @Volatile private var nativeInputQueue: InputQueue? = null
    @Volatile private var isEditingControlsActive: Boolean = false
    @Volatile private var isVirtualMouseActive: Boolean = true
    private var isEnginePointerCapturedState by mutableStateOf(false)
    private var isEnginePointerCaptured: Boolean
        get() = isEnginePointerCapturedState
        set(value) { isEnginePointerCapturedState = value }
    @Volatile private var activeTouchpadRef: Touchpad? = null
    private val hudHitRects = ConcurrentHashMap<String, Rect>()

    private var inputReflectInitialized = false
    private var iqSendEventMethod: Method? = null
    private var iqFinishedCallbackProxy: Any? = null
    private var iqPtrField: Field? = null
    private var iqNativeSendKeyMethod: Method? = null
    private var iqNativeSendMotionMethod: Method? = null
    private var vriGetterMethod: Method? = null
    private var vriDispatchInputMethod: Method? = null
    private var vriEnqueueInputMethod: Method? = null
    private var loggedInputRoute: String? = null

    private fun ensureInputReflectionInitialized() {
        if (inputReflectInitialized) return
        inputReflectInitialized = true
        unsealHiddenApis()
        try {
            val iqClass = InputQueue::class.java
            val cbClass = runCatching { Class.forName("android.view.InputQueue\$FinishedInputEventCallback") }.getOrNull()
            if (cbClass != null) {
                iqSendEventMethod = runCatching {
                    iqClass.getDeclaredMethod(
                        "sendInputEvent",
                        InputEvent::class.java,
                        Any::class.java,
                        Boolean::class.javaPrimitiveType,
                        cbClass
                    ).apply { isAccessible = true }
                }.getOrNull()
                if (iqSendEventMethod != null) {
                    iqFinishedCallbackProxy = Proxy.newProxyInstance(
                        cbClass.classLoader,
                        arrayOf(cbClass)
                    ) { _, _, _ -> null }
                }
            }
            iqPtrField = runCatching { iqClass.getDeclaredField("mPtr").apply { isAccessible = true } }.getOrNull()
            iqNativeSendKeyMethod = runCatching {
                iqClass.getDeclaredMethod(
                    "nativeSendKeyEvent",
                    Long::class.javaPrimitiveType,
                    KeyEvent::class.java,
                    Boolean::class.javaPrimitiveType
                ).apply { isAccessible = true }
            }.getOrNull()
            iqNativeSendMotionMethod = runCatching {
                iqClass.getDeclaredMethod(
                    "nativeSendMotionEvent",
                    Long::class.javaPrimitiveType,
                    MotionEvent::class.java
                ).apply { isAccessible = true }
            }.getOrNull()
        } catch (t: Throwable) {
            Log.w(TAG, "InputQueue reflection setup issue: ${t.message}")
        }

        runCatching {
            vriGetterMethod = View::class.java.getDeclaredMethod("getViewRootImpl").apply { isAccessible = true }
            val vriClass = Class.forName("android.view.ViewRootImpl")
            vriDispatchInputMethod = runCatching {
                vriClass.getDeclaredMethod("dispatchInputEvent", InputEvent::class.java).apply { isAccessible = true }
            }.getOrNull()
            vriEnqueueInputMethod = runCatching {
                vriClass.getDeclaredMethod("enqueueInputEvent", InputEvent::class.java).apply { isAccessible = true }
            }.getOrNull()
        }
    }

    private fun cloneInputEvent(event: InputEvent): InputEvent = when (event) {
        is MotionEvent -> MotionEvent.obtain(event)
        is KeyEvent -> KeyEvent(event)
        else -> event
    }

    override fun onInputQueueCreated(queue: InputQueue) {
        super.onInputQueueCreated(queue)
        nativeInputQueue = queue
        Log.i(TAG, "Captured NativeActivity InputQueue")
    }

    override fun onInputQueueDestroyed(queue: InputQueue) {
        if (nativeInputQueue === queue) {
            nativeInputQueue = null
        }
        super.onInputQueueDestroyed(queue)
    }

    private var nativeSurfaceHolder: SurfaceHolder? = null

    override fun getGameSurface(): Surface? {
        return nativeSurfaceHolder?.surface?.takeIf { it.isValid }
    }

    override fun getGameSurfaceSize(): Pair<Int, Int>? {
        val frame = nativeSurfaceHolder?.surfaceFrame
        val w = if (frame != null && frame.width() > 0) frame.width() else surfaceRenderWidth
        val h = if (frame != null && frame.height() > 0) frame.height() else surfaceRenderHeight
        return if (w > 0 && h > 0) w to h else null
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        super.surfaceCreated(holder)
        nativeSurfaceHolder = holder
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        super.surfaceChanged(holder, format, width, height)
        nativeSurfaceHolder = holder
        if (width > 0 && height > 0) {
            surfaceRenderWidth = width
            surfaceRenderHeight = height
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        if (nativeSurfaceHolder === holder) {
            nativeSurfaceHolder = null
        }
        super.surfaceDestroyed(holder)
    }

    fun updateScaleFactor() {
        AllStaticSettings.scaleFactor = 1.0f
    }

    @Volatile private var surfaceRenderWidth = 0
    @Volatile private var surfaceRenderHeight = 0

    private fun mapToSurfaceCoords(x: Float, y: Float): Pair<Float, Float> {
        val winW = overlayContainer?.width?.takeIf { it > 0 } ?: CallbackBridge.windowWidth
        val winH = overlayContainer?.height?.takeIf { it > 0 } ?: CallbackBridge.windowHeight
        val frame = nativeSurfaceHolder?.surfaceFrame
        val surfW = if (frame != null && frame.width() > 0) frame.width() else surfaceRenderWidth
        val surfH = if (frame != null && frame.height() > 0) frame.height() else surfaceRenderHeight
        if (winW > 0 && winH > 0 && surfW > 0 && surfH > 0 && (surfW != winW || surfH != winH)) {
            return (x * surfW / winW.toFloat()) to (y * surfH / winH.toFloat())
        }
        return x to y
    }

    fun applyGameResolution(width: Int, height: Int) {
        updateScaleFactor()
        surfaceRenderWidth = if (width > 0) width else CallbackBridge.windowWidth
        surfaceRenderHeight = if (height > 0) height else CallbackBridge.windowHeight
        runOnUiThread {
            runCatching {
                runCatching { window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT) }
                val holder = nativeSurfaceHolder
                if (holder != null) {
                    if (width > 0 && height > 0) {
                        runCatching { holder.setFixedSize(width, height) }
                    } else {
                        runCatching { holder.setSizeFromLayout() }
                    }
                }
            }
        }
    }

    fun refreshGameResolution() {
        updateScaleFactor()
        val size = com.movtery.zalithlauncher.utils.getRealScreenSize(this)
        if (size.width > 0 && size.height > 0) {
            val renderSize = com.movtery.zalithlauncher.utils.computeGameRenderSize(size)
            if (renderSize.width > 0 && renderSize.height > 0 &&
                (renderSize.width != size.width || renderSize.height != size.height)) {
                applyGameResolution(renderSize.width, renderSize.height)
            } else {
                applyGameResolution(-1, -1)
            }
        }
    }

    /**
     * Dispatches any InputEvent (KeyEvent or MotionEvent) directly into NativeActivity's NDK AInputQueue
     * (with safe fallbacks to nativeSendKey/MotionEvent and ViewRootImpl), always marshalled to Main Looper.
     */
    fun dispatchInputEventToNative(event: InputEvent): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            val copy = cloneInputEvent(event)
            mainHandler.post { dispatchInputEventToNative(copy) }
            return true
        }

        ensureInputReflectionInitialized()
        val iq = nativeInputQueue

        if (iq != null) {
            // 1. Try InputQueue.sendInputEvent (standard Android framework queueing into AInputQueue)
            val sendMethod = iqSendEventMethod
            val cbProxy = iqFinishedCallbackProxy
            if (sendMethod != null && cbProxy != null) {
                try {
                    val copy = cloneInputEvent(event)
                    sendMethod.invoke(iq, copy, null, false, cbProxy)
                    if (loggedInputRoute != "InputQueue.sendInputEvent") {
                        loggedInputRoute = "InputQueue.sendInputEvent"
                        Log.i(TAG, "Native input route active: InputQueue.sendInputEvent")
                    }
                    return true
                } catch (t: Throwable) {
                    Log.w(TAG, "InputQueue.sendInputEvent failed, falling back: ${t.message}")
                }
            }

            // 2. Direct nativeSend
            val ptr = runCatching { (iqPtrField?.get(iq) as? Long) ?: 0L }.getOrDefault(0L)
            if (ptr != 0L) {
                try {
                    var dispatched = false
                    when (event) {
                        is KeyEvent -> {
                            if (iqNativeSendKeyMethod != null) {
                                iqNativeSendKeyMethod?.invoke(null, ptr, KeyEvent(event), false)
                                dispatched = true
                            }
                        }
                        is MotionEvent -> {
                            if (iqNativeSendMotionMethod != null) {
                                iqNativeSendMotionMethod?.invoke(null, ptr, MotionEvent.obtain(event))
                                dispatched = true
                            }
                        }
                    }
                    if (dispatched) {
                        if (loggedInputRoute != "InputQueue.nativeSend") {
                            loggedInputRoute = "InputQueue.nativeSend"
                            Log.i(TAG, "Native input route active: InputQueue.nativeSend")
                        }
                        return true
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "InputQueue.nativeSend failed, falling back: ${t.message}")
                }
            }
        }

        // 3. ViewRootImpl dispatch
        try {
            val decor = window?.decorView
            val vri = if (decor != null) vriGetterMethod?.invoke(decor) else null
            if (vri != null) {
                val method = vriDispatchInputMethod ?: vriEnqueueInputMethod
                if (method != null) {
                    method.invoke(vri, cloneInputEvent(event))
                    if (loggedInputRoute != "ViewRootImpl") {
                        loggedInputRoute = "ViewRootImpl"
                        Log.i(TAG, "Native input route active: ViewRootImpl")
                    }
                    return true
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "ViewRootImpl dispatch failed: ${t.message}")
        }

        // 4. Window & DecorView dispatch (handles SOURCE_MOUSE_RELATIVE generic motion)
        return try {
            val decor = window?.decorView
            when (event) {
                is KeyEvent -> window?.superDispatchKeyEvent(event) ?: decor?.dispatchKeyEvent(event) ?: false
                is MotionEvent -> {
                    if (event.source == InputDevice.SOURCE_MOUSE_RELATIVE) {
                        window?.superDispatchGenericMotionEvent(event) ?: decor?.dispatchGenericMotionEvent(event) ?: false
                    } else if (event.isFromSource(InputDevice.SOURCE_CLASS_POINTER)) {
                        window?.superDispatchTouchEvent(event) ?: decor?.dispatchTouchEvent(event) ?: false
                    } else {
                        window?.superDispatchGenericMotionEvent(event) ?: decor?.dispatchGenericMotionEvent(event) ?: false
                    }
                }
                else -> false
            }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Overlay container hosting the Compose UI.
     */
    inner class PassthroughOverlayLayout(context: Context) : FrameLayout(context) {
        private var isModalState = false

        fun setModalState(isModal: Boolean) {
            isModalState = isModal
        }

        private var forwardingTouch = false
        private var forwardingEditorTouch = false
        private var imeDismissDownX = 0f
        private var imeDismissDownY = 0f
        private var imeDismissCandidate = false
        private val imeTouchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                forwardingTouch = false
                imeDismissCandidate = false
                if (!gameImeVisible && width > 0 && height > 0) {
                    lastGameTapNormalized = Offset(
                        x = (ev.x / width.toFloat()).coerceIn(0f, 1f),
                        y = (ev.y / height.toFloat()).coerceIn(0f, 1f)
                    )
                }
                val editor = window.currentFocus as? EditText
                val bounds = Rect()
                forwardingEditorTouch = editor != null && editor.getGlobalVisibleRect(bounds) &&
                    bounds.contains(ev.rawX.toInt(), ev.rawY.toInt())
                if (forwardingEditorTouch && editor != null) showGameKeyboard(editor)
            }
            if (forwardingEditorTouch) return window.superDispatchTouchEvent(ev)
            if (!forwardingTouch && super.dispatchTouchEvent(ev)) {
                imeDismissCandidate = false
                return true
            }
            if (gameImeVisible) {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        val magBounds = inputMagnifierState.contentBoundsInWindow
                        val insideMag = magBounds != null && magBounds.contains(ev.x.toInt(), ev.y.toInt())
                        if (!insideMag) {
                            imeDismissCandidate = true
                            imeDismissDownX = ev.x
                            imeDismissDownY = ev.y
                        }
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (imeDismissCandidate) {
                            val dist = kotlin.math.hypot((ev.x - imeDismissDownX).toDouble(), (ev.y - imeDismissDownY).toDouble()).toFloat()
                            if (dist > imeTouchSlop) imeDismissCandidate = false
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        if (imeDismissCandidate) {
                            imeDismissCandidate = false
                            hideGameKeyboard()
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> imeDismissCandidate = false
                }
                return true
            }
            if (isModalState || isEditingControlsActive || isEnginePointerCaptured) {
                if (forwardingTouch) dispatchGlfwMouseButton(0, false)
                forwardingTouch = false
                return true
            }
            // Only claim a sequence when no control or Compose gesture accepted its down.
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    forwardingTouch = true
                    dispatchCursorMove(ev.x, ev.y)
                    dispatchGlfwMouseButton(0, true)
                }
                MotionEvent.ACTION_MOVE -> if (forwardingTouch) dispatchCursorMove(ev.x, ev.y)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (forwardingTouch) {
                    dispatchGlfwMouseButton(0, false)
                    forwardingTouch = false
                }
            }
            return true
        }

        override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
            if (isEditingControlsActive || isModalState) return super.dispatchGenericMotionEvent(ev)
            if (ev.source == InputDevice.SOURCE_MOUSE_RELATIVE && isEnginePointerCaptured) {
                val dx = ev.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
                val dy = ev.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)
                if (dx != 0f || dy != 0f) {
                    val speed = (runCatching { AllSettings.mouseCaptureSensitivity.state / 100f }.getOrDefault(1f)).coerceIn(0.2f, 3.5f)
                    dispatchRelativeMotion(dx * speed, dy * speed)
                    return true
                }
            }
            val previousMove = cursorMoveSequence
            val handled = super.dispatchGenericMotionEvent(ev)
            // Compose can consume hover for hit testing without forwarding it to the game.
            val hover = ev.actionMasked == MotionEvent.ACTION_HOVER_ENTER ||
                ev.actionMasked == MotionEvent.ACTION_HOVER_MOVE
            if (handled && (!hover || previousMove != cursorMoveSequence || isEnginePointerCaptured)) return true
            if (ev.isFromSource(InputDevice.SOURCE_CLASS_POINTER)) {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_HOVER_MOVE,
                    MotionEvent.ACTION_HOVER_ENTER,
                    MotionEvent.ACTION_MOVE -> {
                        dispatchCursorMove(ev.x, ev.y)
                        return true
                    }
                    MotionEvent.ACTION_SCROLL -> {
                        val h = ev.getAxisValue(MotionEvent.AXIS_HSCROLL).toDouble()
                        val v = ev.getAxisValue(MotionEvent.AXIS_VSCROLL).toDouble()
                        dispatchScroll(h, v)
                        return true
                    }
                }
            }
            return false
        }
    }

    override fun onPointerCaptureChanged(hasCapture: Boolean) {
        super.onPointerCaptureChanged(hasCapture)
        Log.i(TAG, "NativeActivity onPointerCaptureChanged: hasCapture=$hasCapture")
        isEnginePointerCaptured = hasCapture
        runOnUiThread {
            CallbackBridge.setGrabbed(hasCapture)
            if (hasCapture) {
                ZLBridgeStates.changeCursorMode(CURSOR_DISABLED)
                isVirtualMouseActive = false
            } else {
                ZLBridgeStates.changeCursorMode(CURSOR_ENABLED)
                isVirtualMouseActive = true
            }
        }
    }

    private var nativeSplashView: View? = null

    fun updateOverlayFocusable(focusable: Boolean) {
        overlayNeedsFocus = focusable
        applyOverlayInputFlags()
        hideSystemUI()
    }

    private fun applyOverlayInputFlags() {
        val wm = windowManagerRef
        val container = overlayContainer
        val params = overlayLayoutParams
        if (wm != null && container != null && params != null && isOverlayAttached) {
            // Keep the passive controls panel below the IME, with editor focus in the game window.
            val passiveFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
            val inputMask = passiveFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            val inputFlags = when {
                gameImeVisible -> passiveFlags
                overlayNeedsFocus -> 0
                else -> passiveFlags
            }
            val desiredFlags = (params.flags and inputMask.inv()) or inputFlags
            if (params.flags != desiredFlags) {
                params.flags = desiredFlags
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    params.setFitInsetsTypes(0)
                }
                runCatching { wm.updateViewLayout(container, params) }
            }
        }
    }

    private fun findGameEditText(view: View?): EditText? {
        if (view == null) return null
        if (view is EditText) return view
        if (view is ViewGroup) {
            for (i in view.childCount - 1 downTo 0) {
                findGameEditText(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    private fun sanitizeGameEditor(editor: EditText) {
        val type = editor.inputType
        val variation = type and InputType.TYPE_MASK_VARIATION
        val isPassword = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        if (!isPassword && (type and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT) {
            val desiredType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            if (desiredType != type) {
                editor.inputType = desiredType
            }
        }
        val desiredImeOptions = editor.imeOptions or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_FLAG_NO_FULLSCREEN or
            EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        if (desiredImeOptions != editor.imeOptions) {
            editor.imeOptions = desiredImeOptions
        }
    }

    private fun showGameKeyboard(editor: EditText) {
        sanitizeGameEditor(editor)
        if (!editor.isFocusable) editor.isFocusable = true
        if (!editor.isFocusableInTouchMode) editor.isFocusableInTouchMode = true
        if (!editor.hasFocus()) editor.requestFocus()
        val imm = getSystemService(InputMethodManager::class.java) ?: return
        if (!imm.showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT)) {
            editor.post {
                if (editor.hasFocus() && !isFinishing && !isDestroyed) {
                    imm.showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        }
    }

    private fun hideGameKeyboard() {
        val editor = (window.currentFocus as? EditText) ?: findGameEditText(window.decorView)
        val imm = getSystemService(InputMethodManager::class.java)
        val token = editor?.windowToken ?: window.decorView.windowToken
        imm?.hideSoftInputFromWindow(token, 0)
    }

    private fun toggleGameKeyboard() {
        val editor = (window.currentFocus as? EditText) ?: findGameEditText(window.decorView)
        if (editor == null) {
            Toast.makeText(this, "Tap a text box in-game first to open the keyboard", Toast.LENGTH_SHORT).show()
            return
        }
        if (gameImeVisible) {
            hideGameKeyboard()
        } else {
            showGameKeyboard(editor)
        }
    }

    /**
     * Applies or clears cross-window background blur on the Compose overlay window.
     *
     * The menu UI lives in a separate [WindowManager.LayoutParams.TYPE_APPLICATION_PANEL] window
     * layered over NativeActivity's SurfaceView, so the blur must be requested on that window.
     * It is only enabled while a menu/dialog is open, and fully cleared otherwise so normal
     * gameplay incurs zero blur overhead. Cross-window blur is only available on API 31+.
     */
    fun updateOverlayBlur(enable: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val wm = windowManagerRef ?: return
        val container = overlayContainer ?: return
        val params = overlayLayoutParams ?: return
        if (!isOverlayAttached) return

        // Disable window-behind blur to prevent GPU composition overhead and mouse cursor input lag
        val hasBlurFlag = (params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND) != 0
        if (hasBlurFlag || params.blurBehindRadius != 0) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            params.blurBehindRadius = 0
            runCatching { wm.updateViewLayout(container, params) }
        }
    }

    private fun ensurePresetLayoutsSync() {
        runCatching {
            val dir = PathManager.DIR_CONTROL_LAYOUTS
            if (!dir.exists()) dir.mkdirs()
            listOf("zalith_1_layout.json", "zalith_2_layout.json", "pocket_edition_layout.json").forEach { preset ->
                val f = File(dir, preset)
                if (!f.exists() || f.length() == 0L) {
                    assets.open(preset).use { input ->
                        f.outputStream().use { out -> input.copyTo(out) }
                    }
                }
            }
        }

        val pocketLayoutFile = File(PathManager.DIR_CONTROL_LAYOUTS, "pocket_edition_layout.json")
        if (!pocketLayoutFile.exists()) return
        try {
            val layout = org.json.JSONObject(pocketLayoutFile.readText())
            val info = layout.optJSONObject("info") ?: return
            if (info.optInt("versionCode", 0) >= 11) return

            val layers = layout.optJSONArray("layers")
            for (layerIndex in 0 until (layers?.length() ?: 0)) {
                val layer = layers?.optJSONObject(layerIndex) ?: continue
                val joysticks = layer.optJSONArray("joystickButtons") ?: continue
                for (joystickIndex in 0 until joysticks.length()) {
                    val joystick = joysticks.optJSONObject(joystickIndex) ?: continue
                    if (joystick.optString("uuid") != "pe_bedrock_joystick") continue

                    val lockEvents = joystick.optJSONArray("lockEvents")
                    if (lockEvents == null || lockEvents.length() == 0) {
                        joystick.put(
                            "lockEvents",
                            org.json.JSONArray().put(
                                org.json.JSONObject()
                                    .put("type", "key")
                                    .put("key", "GLFW_KEY_LEFT_CONTROL")
                            )
                        )
                    }
                    if (kotlin.math.abs(joystick.optDouble("lockThreshold", 0.85) - 0.85) < 0.001) {
                        joystick.put("lockThreshold", 0.3)
                    }
                }
            }

            info.put("versionCode", 11)
            info.put("versionName", "11.0")
            pocketLayoutFile.writeText(layout.toString(2))
        } catch (error: Exception) {
            Log.w(TAG, "Failed to migrate Pocket Edition sprint controls: ${error.message}")
        }
    }

    private fun attachImmediateNativeSplash() {
        // No-op: Do not invoke addContentView() on NativeActivity, as adding a View hierarchy over
        // NativeActivity destroys the native ANativeWindow surface handle required by WGPU/winit.
    }

    private fun removeImmediateNativeSplash() {
        val v = nativeSplashView ?: return
        nativeSplashView = null
        runCatching { (v.parent as? ViewGroup)?.removeView(v) }
    }

    fun hideSystemUI() {
        try {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            )
        } catch (_: Throwable) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        com.movtery.zalithlauncher.social.DiscordRpcManager.setPlayingHorizon(this)
        val nativeLibDir = File(filesDir, "app_data/lib")
        nativeLibDir.mkdirs()
        injectNativeLibraryPath(nativeLibDir)

        try {
            window.setFormat(PixelFormat.TRANSPARENT)
        } catch (_: Throwable) {}

        try {
            val existingLd = android.system.Os.getenv("LD_LIBRARY_PATH") ?: ""
            android.system.Os.setenv("LD_LIBRARY_PATH", "${nativeLibDir.absolutePath}:$existingLd", true)

            val angleGles = File(nativeLibDir, "libGLESv2.so")
            val angleEgl = File(nativeLibDir, "libEGL.so")
            if (angleGles.exists()) runCatching { System.load(angleGles.absolutePath) }
            if (angleEgl.exists()) runCatching { System.load(angleEgl.absolutePath) }
        } catch (_: Throwable) {}

        try {
            val clientDir = com.movtery.zalithlauncher.game.horizon.HorizonManager.getHorizonClientDir(this)
            val gfx = File(clientDir, "horizon-graphics.txt")
            val api = if (gfx.exists()) {
                Regex("""(?m)^graphicsApi:\s*(\S+)""").find(gfx.readText())?.groupValues?.getOrNull(1)
            } else null
            if (api == "gl" || api == "gles") {
                android.system.Os.setenv("WGPU_BACKEND", "gl", true)
            } else if (api == "vulkan") {
                android.system.Os.setenv("WGPU_BACKEND", "vulkan", true)
            } else {
                android.system.Os.unsetenv("WGPU_BACKEND")
            }
            android.system.Os.setenv("WGPU_GL_FENCE_BEHAVIOR", "ignore", true)
        } catch (_: Throwable) {}

        unsealHiddenApis()
        ensurePresetLayoutsSync()

        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(savedInstanceState)
        super.onCreate(savedInstanceState)
        attachImmediateNativeSplash()
        com.movtery.zalithlauncher.utils.device.PhysicalMouseChecker.initChecker(this)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        window.decorView.setViewTreeLifecycleOwner(this)
        window.decorView.setViewTreeViewModelStoreOwner(this)
        window.decorView.setViewTreeSavedStateRegistryOwner(this)
        window.decorView.setViewTreeOnBackPressedDispatcherOwner(this)
        window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener(gameEditorFocusListener)
        window.decorView.viewTreeObserver.addOnGlobalLayoutListener(gameImeLayoutListener)
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { view, insets ->
            updateGameImeVisibility(insets)
            ViewCompat.onApplyWindowInsets(view, insets)
        }

        title = "Minecraft Cubiq Edition"
        com.movtery.zalithlauncher.utils.device.DeviceAutoProfiler.applyGameWindowPolicy(this, window)

        // Configure Window for edge-to-edge fullscreen and display cutout (notch/punch-hole)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemUI()
        window.decorView.setOnSystemUiVisibilityChangeListener { visibility ->
            if ((visibility and View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) {
                hideSystemUI()
            }
        }

        window.addFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                or WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        window.clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val params = window.attributes
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            runCatching {
                val modes = display?.supportedModes ?: emptyArray()
                val maxMode = modes.maxByOrNull { it.refreshRate }
                if (maxMode != null) {
                    params.preferredDisplayModeId = maxMode.modeId
                    Log.i(TAG, "Requesting high refresh rate mode: ${maxMode.refreshRate}Hz")
                }
            }
            window.attributes = params
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val params = window.attributes
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = params
        }

        updateScaleFactor()

        net.kdt.pojavlaunch.Tools.updateWindowSize(this)
        ControlManager.checkDefaultAndRefresh(this)
        ZLBridgeStates.changeCursorMode(CURSOR_ENABLED)
        isVirtualMouseActive = true

        setupInputBridge()

        window.decorView.post {
            attachOverlayIfNeeded()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateScaleFactor()
        net.kdt.pojavlaunch.Tools.updateWindowSize(this)
        attachOverlayIfNeeded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUI()
            updateScaleFactor()
            net.kdt.pojavlaunch.Tools.updateWindowSize(this)
            attachOverlayIfNeeded()
        }
    }

    private fun attachOverlayIfNeeded() {
        if (isOverlayAttached || isFinishing || isDestroyed) return
        val decor = window?.decorView ?: return
        val token = decor.windowToken ?: return

        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            windowManagerRef = wm

            val container = PassthroughOverlayLayout(this).apply {
                setViewTreeLifecycleOwner(this@HorizonActivity)
                setViewTreeViewModelStoreOwner(this@HorizonActivity)
                setViewTreeSavedStateRegistryOwner(this@HorizonActivity)
                setViewTreeOnBackPressedDispatcherOwner(this@HorizonActivity)
            }

            val composeView = ComposeView(this).apply {
                setViewTreeLifecycleOwner(this@HorizonActivity)
                setViewTreeViewModelStoreOwner(this@HorizonActivity)
                setViewTreeSavedStateRegistryOwner(this@HorizonActivity)
                setViewTreeOnBackPressedDispatcherOwner(this@HorizonActivity)
                setContent {
                    CompositionLocalProvider(
                        LocalActivityResultRegistryOwner provides this@HorizonActivity
                    ) {
                        ZalithLauncherTheme {
                            HorizonInGameScreen()
                        }
                    }
                }
            }

            container.addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )

            val magnifier = ComposeView(this).apply {
                setContent {
                    ZalithLauncherTheme { HorizonInputMagnifier() }
                }
            }
            container.addView(
                magnifier,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            composeView.visibility = if (gameImeVisible) View.INVISIBLE else View.VISIBLE
            magnifier.visibility = if (gameImeVisible) View.VISIBLE else View.GONE

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                this.token = token
                gravity = Gravity.FILL
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setFitInsetsTypes(0)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            }

            wm.addView(container, params)
            overlayContainer = container
            gameOverlayContent = composeView
            magnifierOverlayContent = magnifier
            overlayLayoutParams = params
            isOverlayAttached = true
            applyOverlayInputFlags()
            Log.i(TAG, "Successfully attached Compose overlay via WindowManager TYPE_APPLICATION_PANEL")
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to attach overlay: ${e.message}", e)
        }
    }

    @Composable
    private fun HorizonInputMagnifier() {
        val state = inputMagnifierState
        var frame by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
        var frameVersion by remember { mutableLongStateOf(0L) }
        var menuExpanded by remember { mutableStateOf(false) }

        LaunchedEffect(gameImeVisible, state.isVisible) {
            if (!gameImeVisible || !state.isVisible) return@LaunchedEffect
            val (width, height) = getGameSurfaceSize() ?: (1280 to 720)
            val scale = minOf(1f, 1600f / maxOf(width, height))
            val bitmap = Bitmap.createBitmap(
                (width * scale).toInt().coerceAtLeast(1),
                (height * scale).toInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888
            )
            var frameAssigned = false
            var copying = false
            while (isActive) {
                val surface = getGameSurface()
                if (surface != null && !copying) {
                    copying = true
                    runCatching {
                        PixelCopy.request(surface, bitmap, { result ->
                            copying = false
                            if (result == PixelCopy.SUCCESS && isActive) {
                                if (!frameAssigned) {
                                    frame = bitmap.asImageBitmap()
                                    frameAssigned = true
                                }
                                frameVersion++
                            }
                        }, mainHandler)
                    }.onFailure { copying = false }
                }
                delay(66L)
            }
        }

        val editorFocusCenter = remember(gameImeVisible) {
            val editor = (window.currentFocus as? EditText) ?: findGameEditText(window.decorView)
            val bounds = Rect()
            val winW = window.decorView.width
            val winH = window.decorView.height
            when {
                editor != null && winW > 0 && winH > 0 && editor.getGlobalVisibleRect(bounds) &&
                    bounds.width() > 4 && bounds.height() > 4 -> {
                    Offset(
                        x = (bounds.exactCenterX() / winW).coerceIn(0f, 1f),
                        y = (bounds.exactCenterY() / winH).coerceIn(0f, 1f)
                    )
                }
                lastGameTapNormalized != null -> lastGameTapNormalized
                isEnginePointerCaptured -> Offset(0.5f, 0.96f)
                else -> Offset(0.5f, 0.45f)
            }
        }

        InputMagnifier(
            inputEnabled = gameImeVisible,
            state = state,
            frame = { frame },
            frameVersion = { frameVersion },
            imeOcclusionPx = gameImeBottom,
            focusCenter = editorFocusCenter,
            floatingContent = {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(all = 4.dp),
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
                                    properties = androidx.compose.ui.window.PopupProperties(focusable = false)
                                ) {
                                    DropdownMenuItem(
                                        modifier = Modifier.focusProperties { canFocus = false },
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(text = stringResource(R.string.game_menu_option_ime_magnifier_auto_show))
                                                Checkbox(
                                                    modifier = Modifier.focusProperties { canFocus = false },
                                                    checked = AllSettings.imeMagnifierAutoShow.state,
                                                    onCheckedChange = {
                                                        AllSettings.imeMagnifierAutoShow.save(!AllSettings.imeMagnifierAutoShow.state)
                                                    }
                                                )
                                            }
                                        },
                                        onClick = {
                                            AllSettings.imeMagnifierAutoShow.save(!AllSettings.imeMagnifierAutoShow.state)
                                        }
                                    )
                                }
                            }
                            IconButton(
                                modifier = Modifier
                                    .size(36.dp)
                                    .focusProperties { canFocus = false },
                                onClick = { state.close() }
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
        )
    }

    private var lastCursorX = 500f
    private var lastCursorY = 500f
    private var activeMetaState = 0
    private var currentMouseButtonState = 0

    private fun updateMetaState(androidKeycode: Int, pressed: Boolean) {
        val bit = when (androidKeycode) {
            KeyEvent.KEYCODE_SHIFT_LEFT -> KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
            KeyEvent.KEYCODE_SHIFT_RIGHT -> KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_RIGHT_ON
            KeyEvent.KEYCODE_CTRL_LEFT -> KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
            KeyEvent.KEYCODE_CTRL_RIGHT -> KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_RIGHT_ON
            KeyEvent.KEYCODE_ALT_LEFT -> KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
            KeyEvent.KEYCODE_ALT_RIGHT -> KeyEvent.META_ALT_ON or KeyEvent.META_ALT_RIGHT_ON
            else -> 0
        }
        if (bit == 0) return
        activeMetaState = if (pressed) {
            activeMetaState or bit
        } else {
            val remaining = activeMetaState and bit.inv()
            when {
                androidKeycode == KeyEvent.KEYCODE_SHIFT_LEFT || androidKeycode == KeyEvent.KEYCODE_SHIFT_RIGHT -> {
                    val hasOther = (remaining and (KeyEvent.META_SHIFT_LEFT_ON or KeyEvent.META_SHIFT_RIGHT_ON)) != 0
                    if (hasOther) remaining or KeyEvent.META_SHIFT_ON else remaining and KeyEvent.META_SHIFT_ON.inv()
                }
                androidKeycode == KeyEvent.KEYCODE_CTRL_LEFT || androidKeycode == KeyEvent.KEYCODE_CTRL_RIGHT -> {
                    val hasOther = (remaining and (KeyEvent.META_CTRL_LEFT_ON or KeyEvent.META_CTRL_RIGHT_ON)) != 0
                    if (hasOther) remaining or KeyEvent.META_CTRL_ON else remaining and KeyEvent.META_CTRL_ON.inv()
                }
                else -> {
                    val hasOther = (remaining and (KeyEvent.META_ALT_LEFT_ON or KeyEvent.META_ALT_RIGHT_ON)) != 0
                    if (hasOther) remaining or KeyEvent.META_ALT_ON else remaining and KeyEvent.META_ALT_ON.inv()
                }
            }
        }
    }

    private fun glfwToAndroidKeycode(glfwCode: Int): Int {
        val converted = EfficientAndroidLWJGLKeycode.getSdlAndroidKeycode(glfwCode)
        if (converted != KeyEvent.KEYCODE_UNKNOWN) {
            return converted
        }
        val fallback = EfficientAndroidLWJGLKeycode.getAndroidKeycode(glfwCode)
        if (fallback != KeyEvent.KEYCODE_UNKNOWN) {
            return fallback
        }
        return KeyEvent.KEYCODE_UNKNOWN
    }

    fun dispatchAndroidKey(androidKeycode: Int, pressed: Boolean) {
        if (androidKeycode <= KeyEvent.KEYCODE_UNKNOWN || androidKeycode > KeyEvent.getMaxKeyCode()) return
        updateMetaState(androidKeycode, pressed)
        val now = SystemClock.uptimeMillis()
        val keyEvent = KeyEvent(
            now,
            now,
            if (pressed) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP,
            androidKeycode,
            0,
            activeMetaState
        )
        dispatchInputEventToNative(keyEvent)
    }

    fun dispatchGlfwKey(glfwKey: Int, pressed: Boolean) {
        if (nativeBridgeAvailable) {
            try {
                nativeSendKey(glfwKey, pressed)
                return
            } catch (_: UnsatisfiedLinkError) {
                nativeBridgeAvailable = false
            }
        }
        val androidKeycode = glfwToAndroidKeycode(glfwKey)
        if (androidKeycode != KeyEvent.KEYCODE_UNKNOWN) {
            dispatchAndroidKey(androidKeycode, pressed)
        }
    }

    private fun dispatchSprintAwareKey(glfwKey: Int, pressed: Boolean) {
        when (glfwKey) {
            87 -> sprintForwardKeyHeld = pressed
            341 -> sprintModifierHeld = pressed
        }
        CallbackBridge.setModifiers(glfwKey, pressed)
        dispatchGlfwKey(glfwKey, pressed)

        if (!pressed && (glfwKey == 87 || glfwKey == 341)) {
            sprintPulseToken++
            sprintPulsePending = false
        } else if (sprintForwardKeyHeld && sprintModifierHeld && !sprintPulsePending) {
            val pulseToken = ++sprintPulseToken
            sprintPulsePending = true
            mainHandler.postDelayed({
                if (pulseToken == sprintPulseToken && sprintForwardKeyHeld && sprintModifierHeld) {
                    dispatchGlfwKey(87, false)
                    mainHandler.postDelayed({
                        if (pulseToken == sprintPulseToken && sprintForwardKeyHeld && sprintModifierHeld) {
                            dispatchGlfwKey(87, true)
                        }
                        if (pulseToken == sprintPulseToken) sprintPulsePending = false
                    }, 75L)
                } else if (pulseToken == sprintPulseToken) {
                    sprintPulsePending = false
                }
            }, 75L)
        }
    }

    fun dispatchGlfwKeyTap(glfwKey: Int) {
        dispatchGlfwKey(glfwKey, true)
        dispatchGlfwKey(glfwKey, false)
    }

    fun dispatchTextString(text: String) {
        if (text.isEmpty()) return
        if (nativeBridgeAvailable) {
            try {
                nativeSendText(text)
                return
            } catch (_: UnsatisfiedLinkError) {
                nativeBridgeAvailable = false
            }
        }
        val kcm = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD)
        val events = kcm.getEvents(text.toCharArray())
        if (events != null) {
            for (ev in events) {
                dispatchInputEventToNative(ev)
            }
        }
    }

    private var cursorMoveSequence = 0
    private var mouseDownTime = 0L
    private val nativeButtonsDown = mutableSetOf<Int>()
    private var pendingTapRelease: Runnable? = null

    // The menu uses Android window events. Keep an entire press on the same route,
    // even when clicking Play changes the engine grab state before ACTION_UP.
    private fun useAndroidMouse(): Boolean {
        if (nativeButtonsDown.isNotEmpty()) return false
        if (currentMouseButtonState != 0 || !nativeBridgeAvailable) return true
        if (isEnginePointerCaptured || nativeInputQueue == null) return false
        ensureInputReflectionInitialized()
        return iqSendEventMethod != null && iqFinishedCallbackProxy != null
    }

    fun dispatchCursorMove(x: Float, y: Float) {
        cursorMoveSequence++
        val w = overlayContainer?.width?.takeIf { it > 0 } ?: CallbackBridge.windowWidth
        val h = overlayContainer?.height?.takeIf { it > 0 } ?: CallbackBridge.windowHeight
        val cx = x.coerceIn(0f, (w - 1).coerceAtLeast(0).toFloat())
        val cy = y.coerceIn(0f, (h - 1).coerceAtLeast(0).toFloat())
        lastCursorX = cx
        lastCursorY = cy
        CallbackBridge.mouseX = cx
        CallbackBridge.mouseY = cy

        if (!useAndroidMouse()) {
            try {
                val (sx, sy) = mapToSurfaceCoords(cx, cy)
                nativeSendCursorPos(sx, sy)
                return
            } catch (_: UnsatisfiedLinkError) {
                nativeBridgeAvailable = false
            }
        }
        sendMouseMotion(if (currentMouseButtonState == 0) MotionEvent.ACTION_HOVER_MOVE else MotionEvent.ACTION_MOVE)
    }

    fun dispatchDirectClickAt(x: Float, y: Float) {
        pendingTapRelease?.let {
            mainHandler.removeCallbacks(it)
            it.run()
        }
        dispatchCursorMove(x, y)
        dispatchGlfwMouseButton(0, true)
        val release = Runnable {
            pendingTapRelease = null
            dispatchGlfwMouseButton(0, false)
        }
        pendingTapRelease = release
        mainHandler.postDelayed(release, 40L)
    }

    fun dispatchDirectTap(x: Float, y: Float) {
        dispatchDirectClickAt(x, y)
    }

    private var openMenuCallback: (() -> Unit)? = null
    private var nativeDeltaSupported = true

    fun dispatchRelativeMotion(dx: Float, dy: Float) {
        if (dx == 0f && dy == 0f) return
        val maxW = (CallbackBridge.windowWidth - 1).coerceAtLeast(1).toFloat()
        val maxH = (CallbackBridge.windowHeight - 1).coerceAtLeast(1).toFloat()
        lastCursorX = (lastCursorX + dx).coerceIn(0f, maxW)
        lastCursorY = (lastCursorY + dy).coerceIn(0f, maxH)

        if (nativeBridgeAvailable && nativeDeltaSupported) {
            try {
                nativeSendCursorDelta(dx, dy)
                return
            } catch (_: UnsatisfiedLinkError) {
                nativeDeltaSupported = false
            }
        }

        val now = SystemClock.uptimeMillis()
        val pp = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        })
        val pc = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = dx
            this.y = dy
            setAxisValue(MotionEvent.AXIS_RELATIVE_X, dx)
            setAxisValue(MotionEvent.AXIS_RELATIVE_Y, dy)
        })
        val action = MotionEvent.ACTION_MOVE
        val ev = MotionEvent.obtain(
            now, now, action, 1, pp, pc, activeMetaState, 0,
            1.0f, 1.0f, 0, 0, InputDevice.SOURCE_MOUSE_RELATIVE, 0
        )
        dispatchInputEventToNative(ev)
        ev.recycle()
    }

    private fun sendMouseMotion(action: Int) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) mouseDownTime = now
        val (sx, sy) = mapToSurfaceCoords(lastCursorX, lastCursorY)
        val pointer = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        }
        val coords = MotionEvent.PointerCoords().apply {
            x = sx
            y = sy
            pressure = if (currentMouseButtonState == 0) 0f else 1f
        }
        val event = MotionEvent.obtain(
            if (action == MotionEvent.ACTION_HOVER_MOVE) now else mouseDownTime,
            now, action, 1, arrayOf(pointer), arrayOf(coords), activeMetaState, currentMouseButtonState,
            1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0
        )
        try {
            dispatchInputEventToNative(event)
        } finally {
            event.recycle()
        }
    }

    fun dispatchGlfwMouseButton(glfwButton: Int, pressed: Boolean) {
        if (!useAndroidMouse()) {
            try {
                nativeSendMouseButton(glfwButton, pressed)
                if (pressed) nativeButtonsDown.add(glfwButton) else nativeButtonsDown.remove(glfwButton)
                return
            } catch (_: UnsatisfiedLinkError) {
                nativeBridgeAvailable = false
            }
        }
        val androidButton = when (glfwButton) {
            0 -> MotionEvent.BUTTON_PRIMARY
            1 -> MotionEvent.BUTTON_SECONDARY
            2 -> MotionEvent.BUTTON_TERTIARY
            3 -> MotionEvent.BUTTON_BACK
            4 -> MotionEvent.BUTTON_FORWARD
            else -> MotionEvent.BUTTON_PRIMARY
        }
        val previous = currentMouseButtonState
        currentMouseButtonState = if (pressed) previous or androidButton else previous and androidButton.inv()
        if (previous == currentMouseButtonState) return
        sendMouseMotion(when {
            previous == 0 -> MotionEvent.ACTION_DOWN
            currentMouseButtonState == 0 -> MotionEvent.ACTION_UP
            else -> MotionEvent.ACTION_MOVE
        })
    }

    fun dispatchGlfwMouseClick(glfwButton: Int) {
        dispatchGlfwMouseButton(glfwButton, true)
        mainHandler.postDelayed({
            dispatchGlfwMouseButton(glfwButton, false)
        }, 33L)
    }

    fun dispatchScroll(xoffset: Double, yoffset: Double) {
        if (!useAndroidMouse()) {
            try {
                nativeSendScroll(xoffset, yoffset)
                return
            } catch (_: UnsatisfiedLinkError) {
                nativeBridgeAvailable = false
            }
        }
        val (sx, sy) = mapToSurfaceCoords(lastCursorX, lastCursorY)
        val now = SystemClock.uptimeMillis()
        val pp = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        })
        val pc = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = sx
            this.y = sy
            setAxisValue(MotionEvent.AXIS_HSCROLL, xoffset.toFloat())
            setAxisValue(MotionEvent.AXIS_VSCROLL, yoffset.toFloat())
        })
        val ev = MotionEvent.obtain(
            now, now, MotionEvent.ACTION_SCROLL, 1, pp, pc, activeMetaState, currentMouseButtonState,
            1.0f, 1.0f, 0, 0, InputDevice.SOURCE_MOUSE, 0
        )
        dispatchInputEventToNative(ev)
        ev.recycle()
    }

    private fun setupInputBridge() {
        CallbackBridge.setNativeInputListener(object : CallbackBridge.NativeInputListener {
            override fun onKey(key: Int, keyChar: Char, scancode: Int, modifiers: Int, status: Boolean) {
                dispatchSprintAwareKey(key, status)
            }

            override fun onCursor(x: Float, y: Float) {
                if (kotlin.math.abs(lastCursorX - x) > 0.5f || kotlin.math.abs(lastCursorY - y) > 0.5f) {
                    dispatchCursorMove(x, y)
                    if (isVirtualMouseActive) {
                        activeTouchpadRef?.setMousePositionSilently(x, y)
                    }
                }
            }

            override fun onCursorDelta(dx: Float, dy: Float) {
                if (!isVirtualMouseActive) {
                    dispatchRelativeMotion(dx, dy)
                }
            }

            override fun onMouseButton(button: Int, status: Boolean) {
                dispatchGlfwMouseButton(button, status)
            }

            override fun onScroll(xoffset: Double, yoffset: Double) {
                dispatchScroll(xoffset, yoffset)
            }
        })
    }

    @Composable
    private fun HorizonInGameScreen() {
        var showSplash by remember { mutableStateOf(true) }
        var splashStatusText by remember { mutableStateOf("Initializing game engine...") }
        val firstGameFrameReady = firstGameFrameState.value
        val splashStartedAt = remember { System.currentTimeMillis() }
        var isMenuOpen by remember { mutableStateOf(false) }
        androidx.compose.runtime.DisposableEffect(Unit) {
            openMenuCallback = { isMenuOpen = true }
            onDispose { openMenuCallback = null }
        }

        LaunchedEffect(firstGameFrameReady, isEnginePointerCaptured) {
            if (firstGameFrameReady || isEnginePointerCaptured) {
                removeImmediateNativeSplash()
                showSplash = false
            }
        }

        LaunchedEffect(Unit) {
            // libhorizon_android.so does not invoke firstFrame(), so dismiss quickly once running.
            val deadline = splashStartedAt + 4_000L
            var step = 0
            while (isActive && showSplash) {
                delay(400L)
                step++
                when (step) {
                    2 -> splashStatusText = "Loading core resources..."
                    5 -> splashStatusText = "Preparing graphics renderer..."
                    8 -> splashStatusText = "Starting title screen..."
                }
                if (firstGameFrameState.value || isEnginePointerCaptured || System.currentTimeMillis() >= deadline) {
                    removeImmediateNativeSplash()
                    showSplash = false
                    break
                }
            }
        }

        LaunchedEffect(showSplash) {
            if (showSplash) return@LaunchedEffect
            while (isActive) {
                if (nativeBridgeAvailable) {
                    val grabbed = try {
                        nativeIsCursorGrabbed()
                    } catch (_: UnsatisfiedLinkError) {
                        // Older bundled ABIs expose only NativeActivity input.
                        nativeBridgeAvailable = false
                        Log.i(TAG, "Using Android input queue for this Horizon build")
                        null
                    }
                    if (grabbed != null && grabbed != isEnginePointerCaptured) {
                        isEnginePointerCaptured = grabbed
                        CallbackBridge.setGrabbed(grabbed)
                        isVirtualMouseActive = !grabbed
                        ZLBridgeStates.changeCursorMode(if (grabbed) CURSOR_DISABLED else CURSOR_ENABLED)
                    }
                }
                delay(80L)
            }
        }
        var isEditingControls by remember { mutableStateOf(false) }
        var showLogs by remember { mutableStateOf(false) }
        var showRadialWheel by remember { mutableStateOf(false) }
        var showExitEditorPrompt by remember { mutableStateOf(false) }
        var controlMenuTabIndex by remember { mutableIntStateOf(0) }
        var forceCloseState by remember { mutableStateOf<ForceCloseOperation>(ForceCloseOperation.None) }
        var replacementControlState by remember { mutableStateOf<ReplacementControlState>(ReplacementControlState.None) }
        var sendKeycodeState by remember { mutableStateOf<SendKeycodeState>(SendKeycodeState.None) }
        var layoutReloadVersion by remember { mutableIntStateOf(0) }

        val coroutineScope = rememberCoroutineScope()
        val localView = androidx.compose.ui.platform.LocalView.current
        val gamepadViewModel = remember {
            ViewModelProvider(this@HorizonActivity)[GamepadViewModel::class.java]
        }
        val editorViewModel = remember {
            ViewModelProvider(this@HorizonActivity)[EditorViewModel::class.java]
        }

        var activeLayoutName by remember {
            val initial = intent.getStringExtra("EXTRA_CONTROL_LAYOUT_NAME")
                ?: runCatching { AllSettings.controlLayout.getValue() }.getOrNull()
                ?: "zalith_1_layout.json"
            mutableStateOf(if (initial.isNotBlank()) initial else "zalith_1_layout.json")
        }

        val controlsOpacity = (AllSettings.controlsOpacity.state.toFloat() / 100f).coerceIn(0.1f, 1f)

        val layoutFile = remember(activeLayoutName, layoutReloadVersion) {
            File(PathManager.DIR_CONTROL_LAYOUTS, activeLayoutName).also { target ->
                if (!target.exists() || target.length() == 0L) {
                    runCatching {
                        assets.open(activeLayoutName).use { input ->
                            target.parentFile?.mkdirs()
                            target.outputStream().use { out -> input.copyTo(out) }
                        }
                    }
                }
            }
        }

        val isPocket = activeLayoutName.contains("pocket", ignoreCase = true)

        val bridgeCursorMode by ZLBridgeStates.cursorMode.collectAsStateWithLifecycle()
        val horizonMouseMode = AllSettings.horizonMouseControlMode.state
        val hideMouseSetting = AllSettings.hideMouse.state && horizonMouseMode == MouseControlMode.CLICK
        // Hiding the pointer in direct-touch mode must not turn taps into camera input.
        val isVirtualMouseMode = bridgeCursorMode == CURSOR_ENABLED

        LaunchedEffect(isEditingControls, isVirtualMouseMode) {
            isEditingControlsActive = isEditingControls
            isVirtualMouseActive = isVirtualMouseMode
        }

        // Real-time frame rate meter (continuous VSYNC Choreographer sampling)
        val showFpsSetting = AllSettings.showFPS.state
        var liveFps by remember { mutableStateOf<Int?>(null) }
        DisposableEffect(showFpsSetting, showSplash) {
            if (!showFpsSetting || showSplash) {
                liveFps = null
                onDispose {}
            } else {
                var frameCount = 0
                var lastSampleNs = 0L
                var isRunning = true
                val choreographer = Choreographer.getInstance()
                val callback = object : Choreographer.FrameCallback {
                    override fun doFrame(frameTimeNanos: Long) {
                        if (!isRunning) return
                        if (lastSampleNs == 0L) {
                            lastSampleNs = frameTimeNanos
                        } else {
                            frameCount++
                            val elapsedNs = frameTimeNanos - lastSampleNs
                            if (elapsedNs >= 500_000_000L) {
                                val fps = ((frameCount * 1_000_000_000.0) / elapsedNs).roundToInt().coerceAtLeast(1)
                                liveFps = fps
                                frameCount = 0
                                lastSampleNs = frameTimeNanos
                            }
                        }
                        choreographer.postFrameCallback(this)
                    }
                }
                choreographer.postFrameCallback(callback)
                onDispose {
                    isRunning = false
                    choreographer.removeFrameCallback(callback)
                }
            }
        }
        val gameFps: Int? = if (showFpsSetting) liveFps else null

        val showThermalHud = AllSettings.showThermalHud.state
        var thermalSnapshot by remember { mutableStateOf<com.movtery.zalithlauncher.utils.device.ThermalSnapshot?>(null) }
        LaunchedEffect(showThermalHud, showSplash) {
            if (!showThermalHud || showSplash) {
                thermalSnapshot = null
            } else {
                while (isActive) {
                    thermalSnapshot = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.movtery.zalithlauncher.utils.device.ThermalMonitor.read(this@HorizonActivity)
                    }
                    delay(5000L)
                }
            }
        }

        val moveOnlyPointers = remember { mutableSetOf<PointerId>() }
        val occupiedPointers = remember { mutableSetOf<PointerId>() }
        val ballPosSetting = if (isPocket) AllSettings.menuBallPosPocket else AllSettings.menuBallPos

        val isModalOpen = isMenuOpen ||
                showRadialWheel ||
                showExitEditorPrompt ||
                forceCloseState == ForceCloseOperation.Show ||
                replacementControlState == ReplacementControlState.Show ||
                sendKeycodeState == SendKeycodeState.ShowDialog ||
                showLogs
        val isUiGameplayGrabbing = !showSplash && !isModalOpen && !isEditingControls
        val isGrabbingNow = isUiGameplayGrabbing && (isEnginePointerCaptured || (CallbackBridge.isGrabbing() && !isVirtualMouseActive))

        androidx.activity.compose.BackHandler(enabled = isMenuOpen) {
            isMenuOpen = false
            hideSystemUI()
        }

        // Keep overlay focusability & modal touch blocking in sync (enables EditText typing in editors/dialogs)
        val needsKeyboardFocus = isEditingControls || showLogs || sendKeycodeState == SendKeycodeState.ShowDialog
        LaunchedEffect(isModalOpen, needsKeyboardFocus) {
            overlayContainer?.setModalState(isModalOpen)
            updateOverlayFocusable(needsKeyboardFocus)
            updateOverlayBlur(false)
            if (isMenuOpen) {
                hideSystemUI()
            }
        }

        // Continuous scroll jobs for hold-to-scroll control buttons
        var scrollUpJob by remember { mutableStateOf<Job?>(null) }
        var scrollDownJob by remember { mutableStateOf<Job?>(null) }
        DisposableEffect(Unit) {
            onDispose {
                scrollUpJob?.cancel()
                scrollDownJob?.cancel()
            }
        }

        val handleClickEvent: (ClickEvent, Boolean) -> Unit = remember {
            { event: ClickEvent, pressed: Boolean ->
                when (event.type) {
                    ClickEvent.Type.Key -> {
                        val keycode = ControlEventKeycode.getKeycodeFromEvent(event.key)?.toInt()
                        if (keycode != null) {
                            if (event.key.startsWith("GLFW_MOUSE_", false)) {
                                dispatchGlfwMouseButton(keycode, pressed)
                            } else {
                                dispatchSprintAwareKey(keycode, pressed)
                            }
                        }
                    }
                    ClickEvent.Type.LauncherEvent -> {
                        if (event.key.startsWith("GLFW_MOUSE_", false)) {
                            val keycode = ControlEventKeycode.getKeycodeFromEvent(event.key)?.toInt()
                            if (keycode != null) {
                                dispatchGlfwMouseButton(keycode, pressed)
                            }
                        } else {
                            when (event.key) {
                                LAUNCHER_EVENT_SWITCH_IME -> if (pressed) {
                                    toggleGameKeyboard()
                                }
                                LAUNCHER_EVENT_SWITCH_MENU -> if (pressed) {
                                    isMenuOpen = !isMenuOpen
                                }
                                LAUNCHER_EVENT_SWITCH_MOUSE -> if (pressed) {
                                    val nextMode = if (isVirtualMouseMode) CURSOR_DISABLED else CURSOR_ENABLED
                                    isVirtualMouseActive = (nextMode == CURSOR_ENABLED)
                                    CallbackBridge.setGrabbed(nextMode == CURSOR_DISABLED)
                                    ZLBridgeStates.changeCursorMode(nextMode)
                                }
                                LAUNCHER_EVENT_SCROLL_UP_SINGLE -> if (pressed) {
                                    dispatchScroll(0.0, 1.0)
                                }
                                LAUNCHER_EVENT_SCROLL_DOWN_SINGLE -> if (pressed) {
                                    dispatchScroll(0.0, -1.0)
                                }
                                LAUNCHER_EVENT_SCROLL_UP -> {
                                    if (pressed) {
                                        if (scrollUpJob?.isActive != true) {
                                            scrollUpJob = coroutineScope.launch {
                                                while (isActive) {
                                                    dispatchScroll(0.0, 1.0)
                                                    delay(120)
                                                }
                                            }
                                        }
                                    } else {
                                        scrollUpJob?.cancel()
                                        scrollUpJob = null
                                    }
                                }
                                LAUNCHER_EVENT_SCROLL_DOWN -> {
                                    if (pressed) {
                                        if (scrollDownJob?.isActive != true) {
                                            scrollDownJob = coroutineScope.launch {
                                                while (isActive) {
                                                    dispatchScroll(0.0, -1.0)
                                                    delay(120)
                                                }
                                            }
                                        }
                                    } else {
                                        scrollDownJob?.cancel()
                                        scrollDownJob = null
                                    }
                                }
                            }
                        }
                    }
                    ClickEvent.Type.SendText -> {
                        if (pressed) {
                            dispatchTextString(event.key)
                        }
                    }
                    else -> {}
                }
            }
        }
        val eventHandler = remember {
            EventHandler { event, pressed ->
                if (pressed && AllSettings.touchControlsHaptics.state) {
                    runCatching {
                        localView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                }
                handleClickEvent(event, pressed)
            }
        }

        // Gamepad listeners (identical to Java Edition)
        GamepadOnActionListener(gamepadViewModel = gamepadViewModel) { }
        GamepadKeyListener(
            gamepadViewModel = gamepadViewModel,
            isGrabbing = isGrabbingNow,
            onKeyEvent = { targets, pressed ->
                targets.forEach { target -> handleClickEvent(target, pressed) }
            }
        )
        GamepadStickMovementListener(
            gamepadViewModel = gamepadViewModel,
            isGrabbing = isGrabbingNow,
            onKeyEvent = { event, pressed ->
                handleClickEvent(event, pressed)
            }
        )

        // ZL1 Gyroscope controller for Horizon Rust Edition
        val gyroAvailable = remember {
            Zl1GyroControl.isAnyGyroSupported(this@HorizonActivity) || isGyroscopeAvailable(this@HorizonActivity)
        }
        val gyroActive = AllSettings.gyroscopeControl.state
        DisposableEffect(
            gyroAvailable,
            gyroActive,
            showSplash,
            AllSettings.gyroscopeSampleRate.state,
            AllSettings.gyroscopeSmoothing.state,
            AllSettings.gyroscopeSmoothingWindow.state,
            AllSettings.gyroscopeSensitivity.state,
            AllSettings.gyroscopeInvertX.state,
            AllSettings.gyroscopeInvertY.state
        ) {
            val gyro = if (gyroAvailable && gyroActive && !showSplash) {
                Zl1GyroControl(this@HorizonActivity).apply {
                    onDeltaListener = { dx, dy ->
                        // Only rotate camera during active gameplay when pointer is grabbed, never in menus or virtual mouse
                        if (!isModalOpen && !isVirtualMouseMode && !isVirtualMouseActive &&
                            isUiGameplayGrabbing && (isEnginePointerCaptured || CallbackBridge.isGrabbing())
                        ) {
                            dispatchRelativeMotion(dx, dy)
                        }
                    }
                    enable(alwaysHandle = true)
                }
            } else null
            onDispose {
                gyro?.disable()
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val screenSize = rememberBoxSize()
            var lastAppliedRenderSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

            // Avoid double-scaling: in PERCENTAGE mode Horizon's native engine scales internally via
            // horizon-graphics.txt (resolutionScale). Only apply SurfaceHolder.setFixedSize for CUSTOM rules.
            LaunchedEffect(
                AllSettings.resolutionRatio.state,
                AllSettings.resolutionRule.state,
                AllSettings.customResolutionWidth.state,
                AllSettings.customResolutionHeight.state,
                screenSize
            ) {
                if (screenSize.width > 0 && screenSize.height > 0) {
                    val rule = AllSettings.resolutionRule.state
                    if (rule == com.movtery.zalithlauncher.setting.enums.ResolutionRule.PERCENTAGE) {
                        if (lastAppliedRenderSize != screenSize) {
                            lastAppliedRenderSize = screenSize
                            applyGameResolution(-1, -1)
                        }
                    } else {
                        val renderSize = computeGameRenderSize(screenSize)
                        if (renderSize.width > 0 && renderSize.height > 0 && renderSize != lastAppliedRenderSize) {
                            lastAppliedRenderSize = renderSize
                            applyGameResolution(renderSize.width, renderSize.height)
                        }
                    }
                }
            }

            LaunchedEffect(
                AllSettings.resolutionRatio.state,
                AllSettings.resolutionRule.state
            ) {
                if (AllSettings.resolutionRule.state != com.movtery.zalithlauncher.setting.enums.ResolutionRule.PERCENTAGE) {
                    return@LaunchedEffect
                }
                val scale = AllSettings.resolutionRatio.state.coerceIn(25, 200)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.movtery.zalithlauncher.game.horizon.HorizonManager.syncResolutionScale(
                        this@HorizonActivity,
                        scale
                    )
                }
            }

            // Sync CallbackBridge dimensions and center initial cursor once measured
            var cursorInitialized by remember { mutableStateOf(false) }
            LaunchedEffect(screenSize) {
                updateScaleFactor()
                if (screenSize.width > 0 && screenSize.height > 0) {
                    CallbackBridge.windowWidth = screenSize.width
                    CallbackBridge.windowHeight = screenSize.height
                    CallbackBridge.physicalWidth = screenSize.width
                    CallbackBridge.physicalHeight = screenSize.height
                    if (!cursorInitialized) {
                        val cx = screenSize.width / 2f
                        val cy = screenSize.height / 2f
                        lastCursorX = cx
                        lastCursorY = cy
                        CallbackBridge.mouseX = cx
                        CallbackBridge.mouseY = cy
                        activeTouchpadRef?.setMousePositionSilently(cx, cy)
                        cursorInitialized = true
                    }
                }
            }

            // Mouse / Direct Touch Input Surface (handles both Virtual Mouse and In-Game Look-around)
            val mouseOrTouchLayer: @Composable () -> Unit = {
                val capturedMouseSpeed = (runCatching { AllSettings.mouseCaptureSensitivity.state / 100f }.getOrDefault(1f)).coerceIn(0.2f, 3.5f) * 1.4f
                val longPressTimeoutMs = if (isVirtualMouseMode) {
                    AllSettings.mouseLongPressDelay.state.toLong()
                } else {
                    AllSettings.gestureLongPressDelay.state.toLong()
                }
                SwitchableMouseLayout(
                    modifier = Modifier.fillMaxSize(),
                    screenSize = screenSize,
                    cursorMode = if (isVirtualMouseMode) CURSOR_ENABLED else CURSOR_DISABLED,
                    controlMode = horizonMouseMode,
                    enableMouseClick = AllSettings.enableMouseClick.state,
                    longPressTimeoutMillis = longPressTimeoutMs,
                    requestPointerCapture = false,
                    hideMouseInClickMode = hideMouseSetting,
                    mouseSize = AllSettings.mouseSize.state.dp,
                    cursorSensitivity = AllSettings.cursorSensitivity.state,
                    gamepadCursorSensitivity = AllSettings.gamepadCursorSensitivity.state,
                    gamepadCameraSensitivity = AllSettings.gamepadCameraSensitivity.state,
                    gamepadViewModel = if (AllSettings.gamepadControl.state) gamepadViewModel else null,
                        onTap = { pos ->
                            dispatchDirectClickAt(pos.x, pos.y)
                        },
                        onCapturedTap = { fingerPos ->
                            val isGameplay = isEnginePointerCaptured || (CallbackBridge.isGrabbing() && !isVirtualMouseActive)
                            if (isGameplay) {
                                val tapBtn = if (AllSettings.gestureControl.state) {
                                    AllSettings.gestureTapMouseAction.state.toAction()
                                } else 0
                                dispatchGlfwMouseButton(tapBtn, true)
                                mainHandler.postDelayed({ dispatchGlfwMouseButton(tapBtn, false) }, 40L)
                            } else {
                                dispatchDirectClickAt(fingerPos.x, fingerPos.y)
                            }
                        },
                        onLongPress = {
                            if (isVirtualMouseMode) {
                                dispatchGlfwMouseButton(0, true)
                            } else if (AllSettings.gestureControl.state) {
                                val action = AllSettings.gestureLongPressMouseAction.state.toAction()
                                dispatchGlfwMouseButton(action, true)
                            } else {
                                dispatchGlfwMouseButton(0, true)
                            }
                        },
                        onLongPressEnd = {
                            if (isVirtualMouseMode) {
                                dispatchGlfwMouseButton(0, false)
                            } else if (AllSettings.gestureControl.state) {
                                val action = AllSettings.gestureLongPressMouseAction.state.toAction()
                                dispatchGlfwMouseButton(action, false)
                            } else {
                                dispatchGlfwMouseButton(0, false)
                            }
                        },
                        onCapturedLongPress = {
                            if (AllSettings.gestureControl.state) {
                                val action = AllSettings.gestureLongPressMouseAction.state.toAction()
                                dispatchGlfwMouseButton(action, true)
                            }
                        },
                        onCapturedLongPressEnd = {
                            if (AllSettings.gestureControl.state) {
                                val action = AllSettings.gestureLongPressMouseAction.state.toAction()
                                dispatchGlfwMouseButton(action, false)
                            }
                        },
                        onPointerMove = { pos ->
                            dispatchCursorMove(pos.x, pos.y)
                        },
                        onCapturedMove = { delta ->
                            val isGameplay = isEnginePointerCaptured || (CallbackBridge.isGrabbing() && !isVirtualMouseActive)
                            if (isGameplay) {
                                val dx = delta.x * capturedMouseSpeed
                                val dy = delta.y * capturedMouseSpeed
                                dispatchRelativeMotion(dx, dy)
                            } else {
                                val maxW = (CallbackBridge.windowWidth - 1).coerceAtLeast(1).toFloat()
                                val maxH = (CallbackBridge.windowHeight - 1).coerceAtLeast(1).toFloat()
                                val newX = (lastCursorX + delta.x).coerceIn(0f, maxW)
                                val newY = (lastCursorY + delta.y).coerceIn(0f, maxH)
                                dispatchCursorMove(newX, newY)
                            }
                        },
                        onMouseScroll = { scroll ->
                            dispatchScroll(scroll.x.toDouble(), scroll.y.toDouble())
                        },
                        onMouseButton = { button, pressed ->
                            // TouchInput reports Android button masks, unlike the ZL1 router.
                            val glfw = when (button) {
                                MotionEvent.BUTTON_PRIMARY -> 0
                                MotionEvent.BUTTON_SECONDARY -> 1
                                MotionEvent.BUTTON_TERTIARY -> 2
                                MotionEvent.BUTTON_BACK -> 3
                                MotionEvent.BUTTON_FORWARD -> 4
                                else -> null
                            }
                            if (glfw != null) dispatchGlfwMouseButton(glfw, pressed)
                        },
                        isMoveOnlyPointer = { moveOnlyPointers.contains(it) },
                        onOccupiedPointer = { occupiedPointers.add(it) },
                        onReleasePointer = {
                            occupiedPointers.remove(it)
                            moveOnlyPointers.remove(it)
                        },
                        enableScrollGesture = AllSettings.gestureControl.state,
                        onScrollGesture = { scroll ->
                            dispatchScroll(scroll.x.toDouble(), scroll.y.toDouble())
                        }
                    )
            }

            val isZl1Layout = remember(activeLayoutName, layoutReloadVersion) {
                activeLayoutName.contains("zalith_1", ignoreCase = true) ||
                activeLayoutName.contains("zl1", ignoreCase = true) ||
                activeLayoutName.equals("default.json", ignoreCase = true) ||
                ControlManager.isZl1LayoutFile(layoutFile)
            }

            var zl1LayoutRef by remember { mutableStateOf<net.kdt.pojavlaunch.customcontrols.ControlLayout?>(null) }
            var zl1TouchpadRef by remember { mutableStateOf<Touchpad?>(null) }

            // 1. Controls layer: ZL1 ControlLayout OR Pocket Edition / Zalith 2 ControlBoxLayout / ControlEditor layer
            if (isZl1Layout) {
                var zl1VirtualCursorPos by remember {
                    mutableStateOf(
                        if (screenSize.width > 0 && screenSize.height > 0) {
                            Offset(screenSize.width / 2f, screenSize.height / 2f)
                        } else {
                            Offset.Zero
                        }
                    )
                }
                LaunchedEffect(isVirtualMouseMode, screenSize) {
                    if (zl1VirtualCursorPos == Offset.Zero && screenSize.width > 0 && screenSize.height > 0) {
                        zl1VirtualCursorPos = Offset(screenSize.width / 2f, screenSize.height / 2f)
                    }
                    if (isVirtualMouseMode && screenSize.width > 0 && screenSize.height > 0) {
                        dispatchCursorMove(zl1VirtualCursorPos.x, zl1VirtualCursorPos.y)
                    }
                }
                val cursorShape by ZLBridgeStates.cursorShape.collectAsStateWithLifecycle()
                val mouseSize = AllSettings.mouseSize.state.dp
                val zl1MouseSpeed = (runCatching { AllSettings.mouseCaptureSensitivity.state / 100f }.getOrDefault(1f)).coerceIn(0.2f, 3.5f) * 1.4f
                val zl1CursorSensitivity = (AllSettings.cursorSensitivity.state / 100f).coerceIn(0.1f, 3.0f)
                val zl1ButtonScale = AllSettings.controlsButtonScale.state
                val zl1EnableMouseClick = AllSettings.enableMouseClick.state
                val zl1LongPressMs = if (isVirtualMouseMode) {
                    AllSettings.mouseLongPressDelay.state.toLong()
                } else {
                    AllSettings.gestureLongPressDelay.state.toLong()
                }
                val zl1LayoutSig = "$activeLayoutName:$layoutReloadVersion"

                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val contentFrame = HorizonTouchRouterFrameLayout(ctx).apply {
                                fitsSystemWindows = false
                                setPadding(0, 0, 0, 0)
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                getVirtualCursorPos = { zl1VirtualCursorPos }
                                onVirtualCursorUpdate = { zl1VirtualCursorPos = it }
                                onCursorMove = { x, y -> dispatchCursorMove(x, y) }
                                onDirectClickAt = { x, y -> dispatchDirectClickAt(x, y) }
                                onRelativeMotion = { dx, dy -> dispatchRelativeMotion(dx, dy) }
                                onMouseButton = { btn, pressed -> dispatchGlfwMouseButton(btn, pressed) }
                                onMouseScroll = { dx, dy -> dispatchScroll(dx, dy) }
                            }

                            val zl1Layout = net.kdt.pojavlaunch.customcontrols.ControlLayout(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                AllSettings.getButtonScale().save(zl1ButtonScale)
                                runCatching {
                                    if (layoutFile.exists()) {
                                        loadLayout(layoutFile.absolutePath)
                                    } else {
                                        val defFile = File(PathManager.DIR_CONTROL_LAYOUTS, "zalith_1_layout.json")
                                        if (!defFile.exists()) {
                                            ctx.copyAssetFile("zalith_1_layout.json", defFile, false)
                                        }
                                        if (defFile.exists()) {
                                            loadLayout(defFile.absolutePath)
                                        }
                                    }
                                }
                                setTag(zl1LayoutSig)
                                setMenuListener {
                                    isMenuOpen = true
                                    hideSystemUI()
                                }
                                post {
                                    onGrabState(isGrabbingNow)
                                    setControlVisible(true)
                                }
                            }
                            zl1LayoutRef = zl1Layout
                            contentFrame.addView(zl1Layout)

                            val hotbarView = HotbarView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                                )
                            }
                            contentFrame.addView(hotbarView)

                            contentFrame
                        },
                        update = { frame ->
                            val router = frame as? HorizonTouchRouterFrameLayout
                            if (router != null) {
                                router.editingMode = isEditingControls
                                router.virtualMouseMode = isVirtualMouseMode
                                router.isGameplayMode = isGrabbingNow
                                router.controlMode = horizonMouseMode
                                router.enableMouseClick = zl1EnableMouseClick
                                router.mouseSpeed = zl1MouseSpeed
                                router.cursorSensitivity = zl1CursorSensitivity
                                router.longPressDelayMs = zl1LongPressMs
                                router.gestureControl = AllSettings.gestureControl.state
                                router.gestureTapAction = AllSettings.gestureTapMouseAction.state.toAction()
                                router.gestureLongPressAction = AllSettings.gestureLongPressMouseAction.state.toAction()
                            }
                            val zl1Layout = frame.getChildAt(0) as? net.kdt.pojavlaunch.customcontrols.ControlLayout
                            zl1LayoutRef = zl1Layout
                            if (zl1Layout != null) {
                                val prevSig = zl1Layout.tag as? String
                                val scaleChanged = AllSettings.getButtonScale().getValue() != zl1ButtonScale
                                if (scaleChanged) {
                                    AllSettings.getButtonScale().save(zl1ButtonScale)
                                }
                                if (prevSig != zl1LayoutSig) {
                                    zl1Layout.tag = zl1LayoutSig
                                    runCatching {
                                        if (layoutFile.exists()) zl1Layout.loadLayout(layoutFile.absolutePath)
                                    }
                                } else if (scaleChanged) {
                                    runCatching {
                                        if (layoutFile.exists()) zl1Layout.loadLayout(layoutFile.absolutePath)
                                        else zl1Layout.refreshControlButtonPositions()
                                    }
                                }
                                val hideTouchZl1 = false
                                zl1Layout.alpha = if (hideTouchZl1) 0f else controlsOpacity
                                zl1Layout.onGrabState(isGrabbingNow)
                                zl1Layout.setControlVisible(!hideTouchZl1)
                                zl1Layout.setModifiable(isEditingControls)
                            }
                        }
                    )

                    if (isVirtualMouseMode && !hideMouseSetting) {
                        MousePointer(
                            modifier = Modifier.mouseFixedPosition(
                                mouseSize = mouseSize,
                                cursorShape = cursorShape,
                                pointerPosition = zl1VirtualCursorPos
                            ),
                            cursorShape = cursorShape,
                            mouseSize = mouseSize,
                            mouseFile = getMouseFile(cursorShape).ifExists()
                        )
                    }

                    // Authentic ZL1 Floating Draggable Gear Icon with FPS and Memory (Centered horizontally at top by default)
                    if (AllSettings.showMenuBall.state && zl1LayoutRef?.hasMenuButton() != true) {
                        val rawZl1Pos = AllSettings.zl1GameMenuPos.getValue()
                        var zl1MenuPos by remember(screenSize) {
                            val px = rawZl1Pos.substringBefore(",", "-1").toFloatOrNull() ?: -1f
                            val py = rawZl1Pos.substringAfter(",", "-1").toFloatOrNull() ?: -1f
                            val defaultX = ((screenSize.width - 120).coerceAtLeast(0) / 2).toFloat()
                            val isNearEdge = px <= 25f && py <= 25f
                            val initOffset = if (px >= 0f && py >= 0f && !isNearEdge) Offset(px, py) else Offset(defaultX, 16f)
                            mutableStateOf(initOffset)
                        }

                        FloatingBall(
                            position = zl1MenuPos,
                            onPositionChanged = { zl1MenuPos = it },
                            onSavePos = {
                                AllSettings.zl1GameMenuPos.save("${zl1MenuPos.x},${zl1MenuPos.y}")
                            },
                            onClick = {
                                isMenuOpen = !isMenuOpen
                                hideSystemUI()
                            },
                            onLongClick = {
                                showRadialWheel = true
                            },
                            alpha = (AllSettings.menuBallOpacity.state.toFloat() / 100f).coerceIn(0.2f, 1f),
                            color = Color(0x99000000),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_menu_settings),
                                    contentDescription = "Game Menu",
                                    modifier = Modifier.size(22.dp)
                                )
                                if (showFpsSetting) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "FPS: ${liveFps ?: 60}",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontFamily = MinecraftFontFamily
                                    )
                                }
                                if (AllSettings.showMemory.state) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    val usedMem = android.text.format.Formatter.formatShortFileSize(this@HorizonActivity, com.movtery.zalithlauncher.utils.platform.getUsedMemory(this@HorizonActivity))
                                    val totalMem = android.text.format.Formatter.formatShortFileSize(this@HorizonActivity, com.movtery.zalithlauncher.utils.platform.getTotalMemory(this@HorizonActivity))
                                    Text(
                                        text = "M: $usedMem/$totalMem",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontFamily = MinecraftFontFamily
                                    )
                                }
                                thermalSnapshot?.let { snap ->
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = snap.formatHudText(),
                                        color = Color(0xFFFBBF24),
                                        fontSize = 11.sp,
                                        fontFamily = MinecraftFontFamily
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val parsedLayout: ControlLayout? = remember(activeLayoutName, layoutReloadVersion) {
                    runCatching {
                        if (layoutFile.exists()) loadLayoutFromFile(layoutFile)
                        else null
                    }.getOrNull() ?: runCatching {
                        val assetName = if (isPocket) "pocket_edition_layout.json" else "zalith_2_layout.json"
                        assets.open(assetName).use { input ->
                            loadLayoutFromString(input.bufferedReader().use { it.readText() })
                        }
                    }.getOrNull() ?: runCatching {
                        assets.open("zalith_2_layout.json").use { input ->
                            loadLayoutFromString(input.bufferedReader().use { it.readText() })
                        }
                    }.getOrNull()
                }

                if (isEditingControls && parsedLayout != null) {
                    remember(parsedLayout, isEditingControls) {
                        editorViewModel.initLayout(parsedLayout, forceReset = true)
                        true
                    }
                    ControlEditor(
                        viewModel = editorViewModel,
                        targetFile = layoutFile,
                        exit = {
                            isEditingControls = false
                            showExitEditorPrompt = false
                            layoutReloadVersion++
                        },
                        menuExit = {
                            coroutineScope.launch {
                                val dirty = runCatching { editorViewModel.observableLayout.isModified() }.getOrDefault(true)
                                if (dirty) {
                                    showExitEditorPrompt = true
                                } else {
                                    isEditingControls = false
                                    layoutReloadVersion++
                                }
                            }
                        }
                    )
                } else {
                    val hideTouchForExternalInput = false
                    if (parsedLayout != null) {
                        val observable = remember(parsedLayout) { ObservableControlLayout(parsedLayout) }
                        ControlBoxLayout(
                            modifier = Modifier.fillMaxSize(),
                            observedLayout = observable,
                            eventHandler = eventHandler,
                            checkOccupiedPointers = { occupiedPointers.contains(it) },
                            opacity = if (hideTouchForExternalInput) 0f else controlsOpacity,
                            buttonScale = (runCatching { AllSettings.controlsButtonScale.state.toFloat() / 100f }.getOrDefault(1f)).coerceIn(0.5f, 2.0f),
                            markPointerAsMoveOnly = { moveOnlyPointers.add(it) },
                            onOccupiedPointer = { occupiedPointers.add(it) },
                            onReleasePointer = { occupiedPointers.remove(it) },
                            isCursorGrabbing = isGrabbingNow,
                            hideLayerWhen = HideLayerWhen.None,
                            isDark = true
                        ) {
                            mouseOrTouchLayer()
                        }
                    } else {
                        mouseOrTouchLayer()
                    }

                    // Authentic ZL2 & Pocket Edition Floating Menu Button (Centered horizontally at top by default)
                    if (AllSettings.showMenuBall.state) {
                        var zl2MenuPos by remember(screenSize, ballPosSetting) {
                            val saved = ballPosSetting.state
                            val defaultX = ((screenSize.width - 120).coerceAtLeast(0) / 2).toFloat()
                            val init = if (saved != Offset.Zero && saved.x >= 0f && saved.y >= 0f) saved else Offset(defaultX, 16f)
                            mutableStateOf(init)
                        }

                        DraggableGameBall(
                            position = zl2MenuPos,
                            onPositionChanged = {
                                zl2MenuPos = it
                                ballPosSetting.updateState(it)
                            },
                            onSavePos = {
                                ballPosSetting.save()
                            },
                            gameFps = if (showFpsSetting) (liveFps ?: 60) else null,
                            showMemory = AllSettings.showMemory.state,
                            thermalSnapshot = thermalSnapshot,
                            opened = isMenuOpen,
                            isPocketEdition = isPocket,
                            alpha = AllSettings.menuBallOpacity.state / 100f,
                            onClick = {
                                isMenuOpen = !isMenuOpen
                                hideSystemUI()
                            },
                            onLongClick = {
                                showRadialWheel = true
                            }
                        )
                    }
                }
            }

            // Minecraft Hotbar trigger box (enabled in ZL2 / Pocket Edition when in gameplay)
            if (!isZl1Layout && !isEditingControls) {
                val gameDisplayLayout = currentGameDisplayLayout(screenSize)
                MinecraftHotbar(
                    screenSize = screenSize,
                    rule = AllSettings.hotbarRule.state,
                    widthPercentage = AllSettings.hotbarWidth.state.hotbarPercentage(),
                    heightPercentage = AllSettings.hotbarHeight.state.hotbarPercentage(),
                    sendKeycode = { keycode -> dispatchGlfwKeyTap(keycode) },
                    isGrabbing = isGrabbingNow,
                    displayOffset = gameDisplayLayout.offset,
                    onOccupiedPointer = { occupiedPointers.add(it) },
                    onReleasePointer = { occupiedPointers.remove(it) }
                )
            }

            // Screen Capture / Recording Tools HUD on the same layer as game controls (below drawers/menus)
            if (AllSettings.hudScreenCaptureTools.state && !isModalOpen && !isEditingControls) {
                com.movtery.zalithlauncher.ui.screens.game.elements.InGameCaptureHud(
                    modifier = Modifier.fillMaxSize(),
                    alpha = controlsOpacity
                )
            }

            // Authentic In-Game Drawers: LegacyInGameDrawer for ZL1, GameMenuSubscreen for ZL2 / Pocket
            if (isZl1Layout) {
                LegacyInGameDrawer(
                    visible = isMenuOpen,
                    isInEditor = isEditingControls,
                    onDismiss = {
                        isMenuOpen = false
                        hideSystemUI()
                    },
                    onForceClose = {
                        forceCloseState = ForceCloseOperation.Show
                    },
                    onViewLogs = {
                        showLogs = !showLogs
                    },
                    onSendKeycode = {
                        sendKeycodeState = SendKeycodeState.ShowDialog
                    },
                    onStartEditControls = {
                        zl1LayoutRef?.setModifiable(true)
                        isEditingControls = true
                        isMenuOpen = false
                        hideSystemUI()
                    },
                    onAddButton = {
                        zl1LayoutRef?.let { layout ->
                            val newBtn = net.kdt.pojavlaunch.customcontrols.ControlData()
                            layout.addControlButton(newBtn)
                            layout.refreshControlButtonPositions()
                            layout.getButtonChildren().lastOrNull()?.let { layout.editControlButton(it) }
                        }
                    },
                    onAddDrawer = {
                        zl1LayoutRef?.let { layout ->
                            val newDrawer = net.kdt.pojavlaunch.customcontrols.ControlDrawerData()
                            layout.addDrawer(newDrawer)
                            layout.refreshControlButtonPositions()
                            layout.getButtonChildren().lastOrNull()?.let { layout.editControlButton(it) }
                        }
                    },
                    onAddJoystick = {
                        zl1LayoutRef?.let { layout ->
                            val newJoystick = net.kdt.pojavlaunch.customcontrols.ControlJoystickData()
                            layout.addJoystickButton(newJoystick)
                            layout.refreshControlButtonPositions()
                            layout.getButtonChildren().lastOrNull()?.let { layout.editControlButton(it) }
                        }
                    },
                    onLoadLayout = {
                        SelectControlsDialog(this@HorizonActivity) { file ->
                            activeLayoutName = file.name
                            runCatching { AllSettings.controlLayout.save(file.name) }
                            layoutReloadVersion++
                            isMenuOpen = false
                            hideSystemUI()
                        }.apply {
                            setTitleText(R.string.replacement_customcontrol)
                            show()
                        }
                    },
                    onSaveLayout = {
                        zl1LayoutRef?.openSaveDialog()
                    },
                    onSaveAndExit = {
                        val exitAction = net.kdt.pojavlaunch.customcontrols.EditorExitable {
                            zl1LayoutRef?.setModifiable(false)
                            isEditingControls = false
                            layoutReloadVersion++
                            hideSystemUI()
                        }
                        val layout = zl1LayoutRef
                        if (layout != null) {
                            layout.openSaveAndExitDialog(exitAction)
                        } else {
                            exitAction.exitEditor()
                        }
                    },
                    onSelectDefaultLayout = {
                        zl1LayoutRef?.openSetDefaultDialog()
                    },
                    onLeaveEditor = {
                        val exitAction = net.kdt.pojavlaunch.customcontrols.EditorExitable {
                            zl1LayoutRef?.setModifiable(false)
                            isEditingControls = false
                            hideSystemUI()
                        }
                        val layout = zl1LayoutRef
                        if (layout != null) {
                            layout.askToExit(exitAction)
                        } else {
                            exitAction.exitEditor()
                        }
                    },
                    onReplaceControl = {
                        SelectControlsDialog(this@HorizonActivity) { file ->
                            activeLayoutName = file.name
                            runCatching { AllSettings.controlLayout.save(file.name) }
                            layoutReloadVersion++
                            isMenuOpen = false
                            hideSystemUI()
                        }.apply {
                            setTitleText(R.string.replacement_customcontrol)
                            show()
                        }
                    },
                    onSelectCustomMouse = {
                        SelectMouseDialog(this@HorizonActivity) {
                            zl1TouchpadRef?.updateMouseDrawable()
                            isMenuOpen = false
                            hideSystemUI()
                        }.show()
                    },
                    onRefreshWindowSize = {
                        refreshGameResolution()
                    }
                )
            } else {
                if (isMenuOpen) {
                    GameMenuSubscreen(
                        state = MenuState.SHOW,
                        controlMenuTabIndex = controlMenuTabIndex,
                        onControlMenuTabChange = { controlMenuTabIndex = it },
                        gamepadViewModel = gamepadViewModel,
                        closeScreen = {
                            isMenuOpen = false
                            hideSystemUI()
                        },
                        onForceClose = {
                            forceCloseState = ForceCloseOperation.Show
                        },
                        onSwitchLog = {
                            showLogs = !showLogs
                        },
                        enableTerracotta = false,
                        onOpenTerracottaMenu = {},
                        onRefreshWindowSize = { refreshGameResolution() },
                        onInputMethod = { toggleGameKeyboard() },
                        onSendKeycode = {
                            sendKeycodeState = SendKeycodeState.ShowDialog
                        },
                        onOpenRadialWheel = {
                            showRadialWheel = true
                        },
                        onReplacementControl = {
                            replacementControlState = ReplacementControlState.Show
                        },
                        onEditLayout = {
                            isEditingControls = true
                            isMenuOpen = false
                            hideSystemUI()
                        },
                        onShowToast = { text, duration ->
                            Toast.makeText(this@HorizonActivity, text.toAndroidString(this@HorizonActivity), duration).show()
                        }
                    )
                }
            }

            // Gamepad hardware capture + mode selection prompt
            if (AllSettings.gamepadControl.state) {
                SimpleGamepadCapture(gamepadViewModel = gamepadViewModel)
            }
            GamepadModePromptDialog(
                visible = gamepadViewModel.modePromptVisible,
                onConfirm = { mode -> gamepadViewModel.confirmModePrompt(mode) }
            )

            // Quick Action Wheel
            com.movtery.zalithlauncher.ui.screens.game.elements.RadialActionWheelOverlay(
                visible = showRadialWheel && !isEditingControls,
                onDismiss = { showRadialWheel = false },
                onShowToast = { msg ->
                    Toast.makeText(this@HorizonActivity, msg, Toast.LENGTH_SHORT).show()
                }
            )

            if (showExitEditorPrompt) {
                com.movtery.zalithlauncher.ui.components.SimpleAlertDialog(
                    title = stringResource(R.string.generic_warning),
                    text = { Text(stringResource(R.string.control_editor_exit_message)) },
                    confirmText = stringResource(R.string.control_editor_menu_save_and_exit),
                    dismissText = stringResource(R.string.control_editor_exit_confirm),
                    onConfirm = {
                        showExitEditorPrompt = false
                        editorViewModel.save(layoutFile) {
                            isEditingControls = false
                            layoutReloadVersion++
                        }
                    },
                    onCancel = {
                        showExitEditorPrompt = false
                        isEditingControls = false
                        layoutReloadVersion++
                    },
                    onDismissRequest = {
                        showExitEditorPrompt = false
                    }
                )
            }

            // Force close confirmation dialog
            ForceCloseOperation(
                operation = forceCloseState,
                onChange = { forceCloseState = it },
                onForceClose = {
                    isMenuOpen = false
                    finishAffinity()
                    android.os.Process.killProcess(android.os.Process.myPid())
                },
                text = stringResource(R.string.game_dialog_force_close_message)
            )

            // Layout switcher dialog
            ReplacementControlOperation(
                operation = replacementControlState,
                onChange = { replacementControlState = it },
                currentLayout = layoutFile,
                replacementControl = { file ->
                    activeLayoutName = file.name
                    runCatching { AllSettings.controlLayout.save(file.name) }
                    layoutReloadVersion++
                    replacementControlState = ReplacementControlState.None
                }
            )

            // Send Keycode Operation Dialog routed straight to native GLFW -> Android key pipeline
            if (sendKeycodeState == SendKeycodeState.ShowDialog) {
                val pressedKeys = remember { mutableStateListOf<String>() }
                Keyboard(
                    onDismissRequest = { sendKeycodeState = SendKeycodeState.None },
                    onSwitch = { keyString, pressed ->
                        if (pressed) pressedKeys.add(keyString) else pressedKeys.remove(keyString)
                        ControlEventKeycode.getKeycodeFromEvent(keyString)?.toInt()?.let { glfw ->
                            if (keyString.startsWith("GLFW_MOUSE_", false)) {
                                dispatchGlfwMouseButton(glfw, pressed)
                            } else {
                                dispatchSprintAwareKey(glfw, pressed)
                            }
                        }
                    }
                )
                DisposableEffect(Unit) {
                    onDispose {
                        pressedKeys.forEach { keyString ->
                            ControlEventKeycode.getKeycodeFromEvent(keyString)?.toInt()?.let { glfw ->
                                if (keyString.startsWith("GLFW_MOUSE_", false)) {
                                    dispatchGlfwMouseButton(glfw, false)
                                } else {
                                    dispatchSprintAwareKey(glfw, false)
                                }
                            }
                        }
                    }
                }
            }

            // Real-Time Log Viewer
            if (showLogs) {
                LogBox(
                    enableLog = true,
                    onClose = { showLogs = false },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Fullscreen Launch Splash Overlay with Hero Card Artwork background
            if (showSplash) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {},
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.art_mounts_of_mayhem),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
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
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp
                        )

                        Text(
                            text = "Minecraft Cubiq Edition",
                            color = Color(0xFFD0D0D0),
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 18.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        MinecraftPixelDonutSpinner(
                            size = 38.dp
                        )

                        Text(
                            text = splashStatusText,
                            color = Color(0xFFA0A0A0),
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    }

    override fun onResume() {
        super.onResume()
        hideSystemUI()
        net.kdt.pojavlaunch.Tools.updateWindowSize(this)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        attachOverlayIfNeeded()
        if (resumeNeedsRedraw) {
            resumeNeedsRedraw = false
            window.decorView.post {
                nativeSurfaceHolder?.takeIf { it.surface.isValid }?.let(::surfaceRedrawNeeded)
            }
        }
    }

    override fun onPause() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        super.onPause()
    }

    override fun onStop() {
        resumeNeedsRedraw = true
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onStop()
    }

    override fun onDestroy() {
        window.decorView.viewTreeObserver.removeOnGlobalFocusChangeListener(gameEditorFocusListener)
        window.decorView.viewTreeObserver.removeOnGlobalLayoutListener(gameImeLayoutListener)
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView, null)
        com.movtery.zalithlauncher.social.DiscordRpcManager.setInLauncher(this)
        if (isOverlayAttached && overlayContainer != null) {
            try {
                windowManagerRef?.removeViewImmediate(overlayContainer)
            } catch (_: Throwable) {}
            overlayContainer = null
            gameOverlayContent = null
            magnifierOverlayContent = null
            isOverlayAttached = false
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        appViewModelStore.clear()
        pendingTapRelease?.let { mainHandler.removeCallbacks(it) }
        CallbackBridge.setNativeInputListener(null)
        activeTouchpadRef = null
        if (CubiqScreenRecorder.isRecording || CubiqScreenRecorder.isProjectionActive) {
            runCatching { CubiqScreenRecorder.release(this) }
        }
        super.onDestroy()
        Process.killProcess(Process.myPid())
        kotlin.system.exitProcess(0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        savedStateRegistryController.performSave(outState)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (backDispatcher.hasEnabledCallbacks()) {
            backDispatcher.onBackPressed()
            return
        }
        if (!AllSettings.showMenuBall.getValue()) {
            openMenuCallback?.invoke()
            return
        }
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE, 0)
        val up = KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE, 0)
        dispatchInputEventToNative(down)
        dispatchInputEventToNative(up)
    }

    @Deprecated("Deprecated in Java")
    @android.annotation.SuppressLint("WrongConstant")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        if (!activityResultRegistryImpl.dispatchResult(request, result, data)) {
            super.onActivityResult(request, result, data)
        }
        if (request == 4101 || request == 4102 || request == 4103) {
            val uri = data?.data
            if (result == RESULT_OK && uri != null && request == 4102) {
                runCatching {
                    val takeFlags = (data.flags) and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    contentResolver.takePersistableUriPermission(
                        uri,
                        if (takeFlags != 0) takeFlags else Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            runCatching { nativeDocumentResult(request, result, uri?.toString()) }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        val data = Intent()
            .putExtra("androidx.activity.result.contract.extra.PERMISSIONS", permissions)
            .putExtra("androidx.activity.result.contract.extra.PERMISSION_GRANT_RESULTS", grantResults)
        if (!activityResultRegistryImpl.dispatchResult(requestCode, android.app.Activity.RESULT_OK, data)) {
            super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        }
    }
}

/**
 * Multi-touch router for ZL1 ControlLayout + HotbarView + Virtual Mouse / Look-around.
 * Routes each pointer ID independently so holding movement buttons with one hand while
 * looking around or sliding the virtual cursor with the other hand works in any order.
 */
private class HorizonTouchRouterFrameLayout(context: Context) : FrameLayout(context) {
    var editingMode: Boolean = false
    var virtualMouseMode: Boolean = true
    var isGameplayMode: Boolean = false
    var controlMode: MouseControlMode = MouseControlMode.SLIDE
    var enableMouseClick: Boolean = true
    var mouseSpeed: Float = 1.4f
    var cursorSensitivity: Float = 1.0f
    var longPressDelayMs: Long = 300L
    var gestureControl: Boolean = true
    var gestureTapAction: Int = 0
    var gestureLongPressAction: Int = 0

    var getVirtualCursorPos: () -> Offset = { Offset.Zero }
    var onVirtualCursorUpdate: (Offset) -> Unit = {}
    var onCursorMove: (Float, Float) -> Unit = { _, _ -> }
    var onDirectClickAt: (Float, Float) -> Unit = { _, _ -> }
    var onRelativeMotion: (Float, Float) -> Unit = { _, _ -> }
    var onMouseButton: (Int, Boolean) -> Unit = { _, _ -> }
    var onMouseScroll: (Double, Double) -> Unit = { _, _ -> }
    private var lastPhysicalMouseButtons = 0
    private var lastPhysicalMouseX = Float.NaN
    private var lastPhysicalMouseY = Float.NaN
    private var lastMouseGameplayMode = false

    private data class BgPointerState(
        val downX: Float,
        val downY: Float,
        var lastX: Float,
        var lastY: Float,
        val downTime: Long,
        var isDragging: Boolean = false,
        var longPressTriggered: Boolean = false,
        var pressedMouseButton: Int = 0
    )

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val pointerTargets = mutableMapOf<Int, View?>()
    private val pointerDownTimes = mutableMapOf<Int, Long>()
    private val pointerLastPositions = mutableMapOf<Int, Offset>()
    private val bgPointers = mutableMapOf<Int, BgPointerState>()
    private var activeBgPointerId: Int? = null
    private val hitRect = Rect()

    private val longPressRunnable = Runnable {
        val id = activeBgPointerId ?: return@Runnable
        val state = bgPointers[id] ?: return@Runnable
        if (!state.isDragging && !state.longPressTriggered) {
            state.longPressTriggered = true
            state.pressedMouseButton = if (virtualMouseMode) {
                0
            } else if (gestureControl) {
                gestureLongPressAction
            } else {
                0
            }
            onMouseButton(state.pressedMouseButton, true)
        }
    }

    private fun hitTestTarget(x: Float, y: Float): View? {
        val hotbar = if (childCount > 1) getChildAt(1) else null
        if (hotbar != null && hotbar.visibility == View.VISIBLE && CallbackBridge.isGrabbing()) {
            hotbar.getHitRect(hitRect)
            if (hitRect.contains(x.toInt(), y.toInt())) {
                return hotbar
            }
        }
        val zl1Layout = (if (childCount > 0) getChildAt(0) else null) as? ViewGroup ?: return null
        val lx = x - zl1Layout.x
        val ly = y - zl1Layout.y
        for (i in zl1Layout.childCount - 1 downTo 0) {
            val child = zl1Layout.getChildAt(i)
            if (child is net.kdt.pojavlaunch.customcontrols.buttons.ControlInterface &&
                child.visibility == View.VISIBLE && child.isEnabled
            ) {
                child.getHitRect(hitRect)
                if (hitRect.contains(lx.toInt(), ly.toInt())) {
                    return child
                }
            }
        }
        return null
    }

    private fun dispatchToTarget(target: View, action: Int, downTime: Long, eventTime: Long, rootX: Float, rootY: Float) {
        val parent = target.parent as? View
        val parentX = if (parent != null && parent !== this) parent.x else 0f
        val parentY = if (parent != null && parent !== this) parent.y else 0f
        val localX = rootX - parentX - target.x
        val localY = rootY - parentY - target.y
        val synth = MotionEvent.obtain(downTime, eventTime, action, localX, localY, 0)
        target.dispatchTouchEvent(synth)
        synth.recycle()
    }

    private fun resetAll() {
        removeCallbacks(longPressRunnable)
        pointerTargets.clear()
        pointerDownTimes.clear()
        pointerLastPositions.clear()
        bgPointers.clear()
        activeBgPointerId = null
    }

    private fun handlePhysicalMouseEvent(ev: MotionEvent): Boolean {
        val x = ev.x.coerceIn(0f, width.toFloat().coerceAtLeast(1f))
        val y = ev.y.coerceIn(0f, height.toFloat().coerceAtLeast(1f))
        val modeChanged = lastMouseGameplayMode != isGameplayMode
        lastMouseGameplayMode = isGameplayMode
        val resetOrigin = modeChanged || ev.actionMasked == MotionEvent.ACTION_HOVER_ENTER ||
            ev.actionMasked == MotionEvent.ACTION_DOWN
        val hasPrev = !resetOrigin && !lastPhysicalMouseX.isNaN() && !lastPhysicalMouseY.isNaN()
        val dx = if (hasPrev) x - lastPhysicalMouseX else 0f
        val dy = if (hasPrev) y - lastPhysicalMouseY else 0f
        lastPhysicalMouseX = x
        lastPhysicalMouseY = y

        if (isGameplayMode) {
            if (ev.source == InputDevice.SOURCE_MOUSE_RELATIVE) {
                val relX = ev.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
                val relY = ev.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)
                if (relX != 0f || relY != 0f) onRelativeMotion(relX * mouseSpeed, relY * mouseSpeed)
            } else if (dx != 0f || dy != 0f) {
                onRelativeMotion(dx * mouseSpeed, dy * mouseSpeed)
            }
        } else {
            val pos = Offset(x, y)
            onVirtualCursorUpdate(pos)
            onCursorMove(x, y)
        }

        val buttons = ev.buttonState
        val changed = buttons xor lastPhysicalMouseButtons
        if ((changed and MotionEvent.BUTTON_PRIMARY) != 0) {
            onMouseButton(0, (buttons and MotionEvent.BUTTON_PRIMARY) != 0)
        }
        if ((changed and MotionEvent.BUTTON_SECONDARY) != 0) {
            onMouseButton(1, (buttons and MotionEvent.BUTTON_SECONDARY) != 0)
        }
        if ((changed and MotionEvent.BUTTON_TERTIARY) != 0) {
            onMouseButton(2, (buttons and MotionEvent.BUTTON_TERTIARY) != 0)
        }
        lastPhysicalMouseButtons = buttons

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (changed == 0 && buttons == 0) onMouseButton(0, true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (changed == 0 && buttons == 0) {
                    onMouseButton(0, false)
                }
            }
            MotionEvent.ACTION_SCROLL -> {
                onMouseScroll(
                    ev.getAxisValue(MotionEvent.AXIS_HSCROLL).toDouble(),
                    ev.getAxisValue(MotionEvent.AXIS_VSCROLL).toDouble()
                )
            }
        }
        return true
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (!editingMode && ev.isFromSource(InputDevice.SOURCE_CLASS_POINTER)) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_HOVER_MOVE,
                MotionEvent.ACTION_HOVER_ENTER,
                MotionEvent.ACTION_MOVE,
                MotionEvent.ACTION_SCROLL -> return handlePhysicalMouseEvent(ev)
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (editingMode) {
            resetAll()
            return super.dispatchTouchEvent(ev)
        }
        if (ev.pointerCount > 0 && ev.getToolType(0) == MotionEvent.TOOL_TYPE_MOUSE) {
            return handlePhysicalMouseEvent(ev)
        }

        val action = ev.actionMasked
        val actionIndex = ev.actionIndex

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val pointerId = ev.getPointerId(actionIndex)
                val x = ev.getX(actionIndex)
                val y = ev.getY(actionIndex)
                val target = hitTestTarget(x, y)
                pointerTargets[pointerId] = target
                pointerLastPositions[pointerId] = Offset(x, y)
                if (target != null) {
                    pointerDownTimes[pointerId] = ev.eventTime
                    dispatchToTarget(target, MotionEvent.ACTION_DOWN, ev.eventTime, ev.eventTime, x, y)
                } else {
                    val state = BgPointerState(downX = x, downY = y, lastX = x, lastY = y, downTime = ev.eventTime)
                    bgPointers[pointerId] = state
                    if (activeBgPointerId == null) {
                        activeBgPointerId = pointerId
                        if (virtualMouseMode && controlMode == MouseControlMode.CLICK) {
                            val clamped = Offset(x.coerceIn(0f, width.toFloat()), y.coerceIn(0f, height.toFloat()))
                            onVirtualCursorUpdate(clamped)
                            onCursorMove(clamped.x, clamped.y)
                        } else if (!virtualMouseMode || enableMouseClick) {
                            removeCallbacks(longPressRunnable)
                            postDelayed(longPressRunnable, longPressDelayMs.coerceAtLeast(100L))
                        }
                    }
                }
            }

            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until ev.pointerCount) {
                    val pointerId = ev.getPointerId(i)
                    val x = ev.getX(i)
                    val y = ev.getY(i)
                    val target = pointerTargets[pointerId]
                    if (target != null) {
                        val downTime = pointerDownTimes[pointerId] ?: ev.downTime
                        val lastPosition = pointerLastPositions[pointerId]
                        if (lastPosition == null || lastPosition.x != x || lastPosition.y != y) {
                            dispatchToTarget(target, MotionEvent.ACTION_MOVE, downTime, ev.eventTime, x, y)
                            pointerLastPositions[pointerId] = Offset(x, y)
                        }
                    } else {
                        val state = bgPointers[pointerId] ?: continue
                        val dx = x - state.lastX
                        val dy = y - state.lastY
                        state.lastX = x
                        state.lastY = y
                        if (pointerId == activeBgPointerId) {
                            val dist = kotlin.math.hypot((x - state.downX).toDouble(), (y - state.downY).toDouble()).toFloat()
                            if (virtualMouseMode) {
                                if (controlMode == MouseControlMode.SLIDE) {
                                    if (dist > touchSlop && !state.isDragging) {
                                        state.isDragging = true
                                        removeCallbacks(longPressRunnable)
                                    }
                                    if (state.isDragging || state.longPressTriggered) {
                                        val cur = getVirtualCursorPos()
                                        val next = Offset(
                                            (cur.x + dx * cursorSensitivity).coerceIn(0f, width.toFloat().coerceAtLeast(1f)),
                                            (cur.y + dy * cursorSensitivity).coerceIn(0f, height.toFloat().coerceAtLeast(1f))
                                        )
                                        onVirtualCursorUpdate(next)
                                        onCursorMove(next.x, next.y)
                                    }
                                } else {
                                    if (dist > touchSlop && !state.longPressTriggered) {
                                        state.longPressTriggered = true
                                        state.pressedMouseButton = 0
                                        onMouseButton(0, true)
                                    }
                                    val next = Offset(
                                        x.coerceIn(0f, width.toFloat().coerceAtLeast(1f)),
                                        y.coerceIn(0f, height.toFloat().coerceAtLeast(1f))
                                    )
                                    onVirtualCursorUpdate(next)
                                    onCursorMove(next.x, next.y)
                                }
                            } else {
                                if (dist > touchSlop && !state.isDragging) {
                                    state.isDragging = true
                                    if (!state.longPressTriggered) {
                                        removeCallbacks(longPressRunnable)
                                    }
                                }
                                if (isGameplayMode) {
                                    onRelativeMotion(dx * mouseSpeed, dy * mouseSpeed)
                                } else {
                                    val nextX = x.coerceIn(0f, width.toFloat().coerceAtLeast(1f))
                                    val nextY = y.coerceIn(0f, height.toFloat().coerceAtLeast(1f))
                                    onCursorMove(nextX, nextY)
                                }
                            }
                        }
                    }
                }
            }

            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                val pointerId = ev.getPointerId(actionIndex)
                val x = ev.getX(actionIndex)
                val y = ev.getY(actionIndex)
                val target = pointerTargets.remove(pointerId)
                val downTime = pointerDownTimes.remove(pointerId) ?: ev.downTime
                pointerLastPositions.remove(pointerId)
                if (target != null) {
                    dispatchToTarget(target, MotionEvent.ACTION_UP, downTime, ev.eventTime, x, y)
                } else {
                    val state = bgPointers.remove(pointerId)
                    if (pointerId == activeBgPointerId) {
                        removeCallbacks(longPressRunnable)
                        activeBgPointerId = bgPointers.keys.firstOrNull()
                        if (state != null) {
                            if (state.longPressTriggered) {
                                onMouseButton(state.pressedMouseButton, false)
                            } else if (!state.isDragging) {
                                if (virtualMouseMode) {
                                    if (controlMode == MouseControlMode.SLIDE) {
                                        if (enableMouseClick) {
                                            val cur = getVirtualCursorPos()
                                            onDirectClickAt(cur.x, cur.y)
                                        }
                                    } else {
                                        onDirectClickAt(x, y)
                                    }
                                } else {
                                    if (isGameplayMode) {
                                        val tapBtn = if (gestureControl) gestureTapAction else 0
                                        onMouseButton(tapBtn, true)
                                        postDelayed({ onMouseButton(tapBtn, false) }, 40L)
                                    } else {
                                        onDirectClickAt(x, y)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressRunnable)
                for ((pointerId, target) in pointerTargets) {
                    if (target != null) {
                        val downTime = pointerDownTimes[pointerId] ?: ev.downTime
                        dispatchToTarget(target, MotionEvent.ACTION_CANCEL, downTime, ev.eventTime, 0f, 0f)
                    }
                }
                for ((_, state) in bgPointers) {
                    if (state.longPressTriggered) {
                        onMouseButton(state.pressedMouseButton, false)
                    }
                }
                resetAll()
            }
        }
        return true
    }
}
