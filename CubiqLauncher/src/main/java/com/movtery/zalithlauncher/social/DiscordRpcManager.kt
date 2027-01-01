package com.movtery.zalithlauncher.social

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Process
import androidx.core.content.ContextCompat
import com.movtery.zalithlauncher.path.createOkHttpClientBuilder
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

sealed class DiscordRpcStatus(val label: String) {
    data object Disabled : DiscordRpcStatus("Disabled")
    data object MissingToken : DiscordRpcStatus("Token required")
    data object Disconnected : DiscordRpcStatus("Disconnected")
    data object Connecting : DiscordRpcStatus("Connecting...")
    data object Connected : DiscordRpcStatus("Connected")
    data object InvalidToken : DiscordRpcStatus("Invalid Discord token")
    data class Error(val message: String) : DiscordRpcStatus("Error: $message")
}

private data class DiscordPresencePayload(
    val name: String = "Cubiq Launcher",
    val details: String = "In Launcher",
    val state: String? = "Browsing instances",
    val largeText: String = "Cubiq Launcher",
    val startedAtMs: Long = System.currentTimeMillis()
)

/**
 * Process-safe Discord Rich Presence manager using Discord Gateway v10 over OkHttp WebSocket.
 *
 * Only the main launcher process holds an active WebSocket connection. Child game processes
 * (`:game`, `:horizon`) publish presence updates via explicit package-scoped broadcasts.
 */
object DiscordRpcManager {
    private const val TAG = "DiscordRpcManager"
    private const val GATEWAY_URL = "wss://gateway.discord.gg/?v=10&encoding=json"

    private const val ACTION_UPDATE_PRESENCE = "com.cubiq.app.ACTION_DISCORD_RPC_UPDATE"
    private const val ACTION_REFRESH_CONFIG = "com.cubiq.app.ACTION_DISCORD_RPC_REFRESH"

    private const val EXTRA_NAME = "name"
    private const val EXTRA_DETAILS = "details"
    private const val EXTRA_STATE = "state"
    private const val EXTRA_LARGE_TEXT = "large_text"
    private const val EXTRA_STARTED_AT = "started_at"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initialized = AtomicBoolean(false)

    private val _status = MutableStateFlow<DiscordRpcStatus>(DiscordRpcStatus.Disabled)
    val status: StateFlow<DiscordRpcStatus> = _status.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var currentPresence: DiscordPresencePayload = DiscordPresencePayload()

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var identified: Boolean = false

    @Volatile
    private var lastSequence: Int? = null

    @Volatile
    private var reconnectAttempt: Int = 0

    @Volatile
    private var manualDisconnect: Boolean = false

    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null

    private val httpClient: OkHttpClient by lazy {
        createOkHttpClientBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(30, TimeUnit.SECONDS)
            .build()
    }

    private fun isMainProcess(context: Context): Boolean {
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            android.app.Application.getProcessName()
        } else {
            val pid = Process.myPid()
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
        }
        return processName == null || processName == context.packageName
    }

    fun initialize(context: Context) {
        if (!isMainProcess(context)) return
        if (!initialized.compareAndSet(false, true)) return

        val appCtx = context.applicationContext
        appContext = appCtx

        val filter = IntentFilter().apply {
            addAction(ACTION_UPDATE_PRESENCE)
            addAction(ACTION_REFRESH_CONFIG)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    ACTION_UPDATE_PRESENCE -> {
                        val payload = DiscordPresencePayload(
                            name = intent.getStringExtra(EXTRA_NAME).orEmpty().ifBlank { "Cubiq Launcher" },
                            details = intent.getStringExtra(EXTRA_DETAILS).orEmpty().ifBlank { "In Launcher" },
                            state = intent.getStringExtra(EXTRA_STATE)?.takeIf { it.isNotBlank() },
                            largeText = intent.getStringExtra(EXTRA_LARGE_TEXT).orEmpty().ifBlank { "Cubiq Launcher" },
                            startedAtMs = intent.getLongExtra(EXTRA_STARTED_AT, System.currentTimeMillis())
                        )
                        currentPresence = payload
                        if (identified) {
                            sendPresenceUpdate(payload)
                        } else {
                            syncConnectionState()
                        }
                    }
                    ACTION_REFRESH_CONFIG -> {
                        syncConnectionState()
                    }
                }
            }
        }
        ContextCompat.registerReceiver(appCtx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        currentPresence = DiscordPresencePayload(
            name = "Cubiq Launcher",
            details = "In Launcher",
            state = "Browsing instances",
            largeText = "Cubiq Launcher",
            startedAtMs = System.currentTimeMillis()
        )
        syncConnectionState()
    }

    fun notifySettingsChanged(context: Context) {
        if (isMainProcess(context) && initialized.get()) {
            syncConnectionState()
        } else {
            val intent = Intent(ACTION_REFRESH_CONFIG).setPackage(context.packageName)
            runCatching { context.sendBroadcast(intent) }
        }
    }

    fun setInLauncher(context: Context) {
        publishPresence(
            context = context,
            name = "Cubiq Launcher",
            details = "In Launcher",
            state = "Browsing instances",
            largeText = "Cubiq Launcher"
        )
    }

    fun setPlayingJava(context: Context, versionName: String, accountName: String?) {
        val showVersion = AllSettings.discordRpcShowVersion.getValue()
        val showAccount = AllSettings.discordRpcShowAccount.getValue()
        val cleanVersion = versionName.trim().ifBlank { "Minecraft" }
        val details = if (showVersion) "Playing $cleanVersion" else "Playing Minecraft: Java Edition"
        val state = if (showAccount && !accountName.isNullOrBlank()) {
            "User: $accountName"
        } else {
            "via Cubiq Launcher"
        }
        publishPresence(
            context = context,
            name = "Minecraft",
            details = details,
            state = state,
            largeText = "Cubiq Launcher • $cleanVersion"
        )
    }

    fun setPlayingHorizon(context: Context) {
        publishPresence(
            context = context,
            name = "Minecraft Cubiq Edition",
            details = "Playing Cubiq Edition",
            state = "via Cubiq Launcher",
            largeText = "Minecraft Cubiq Edition"
        )
    }

    private fun publishPresence(
        context: Context,
        name: String,
        details: String,
        state: String?,
        largeText: String,
        startedAtMs: Long = System.currentTimeMillis()
    ) {
        if (isMainProcess(context) && initialized.get()) {
            val payload = DiscordPresencePayload(
                name = name,
                details = details,
                state = state,
                largeText = largeText,
                startedAtMs = startedAtMs
            )
            currentPresence = payload
            if (identified) {
                sendPresenceUpdate(payload)
            } else {
                syncConnectionState()
            }
        } else {
            val intent = Intent(ACTION_UPDATE_PRESENCE).apply {
                setPackage(context.packageName)
                putExtra(EXTRA_NAME, name)
                putExtra(EXTRA_DETAILS, details)
                putExtra(EXTRA_STATE, state ?: "")
                putExtra(EXTRA_LARGE_TEXT, largeText)
                putExtra(EXTRA_STARTED_AT, startedAtMs)
            }
            runCatching { context.sendBroadcast(intent) }
        }
    }

    @Synchronized
    private fun syncConnectionState() {
        val enabled = AllSettings.discordRpcEnabled.getValue()
        val token = AllSettings.discordRpcToken.getValue().trim()

        if (!enabled) {
            disconnectInternal(DiscordRpcStatus.Disabled)
            return
        }
        if (token.isBlank()) {
            disconnectInternal(DiscordRpcStatus.MissingToken)
            return
        }

        if (webSocket != null && (_status.value is DiscordRpcStatus.Connecting || _status.value is DiscordRpcStatus.Connected)) {
            if (identified) {
                sendPresenceUpdate(currentPresence)
            }
            return
        }

        connectInternal(token)
    }

    @Synchronized
    private fun connectInternal(token: String) {
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        identified = false
        manualDisconnect = false
        lastSequence = null

        runCatching { webSocket?.close(1000, "Reconnect") }
        webSocket = null

        _status.value = DiscordRpcStatus.Connecting
        val request = Request.Builder().url(GATEWAY_URL).build()
        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Logger.info(TAG, "Discord Gateway WebSocket opened")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleGatewayMessage(webSocket, text, token)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Logger.info(TAG, "Discord Gateway closing: code=$code reason=$reason")
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDisconnect(webSocket, code, reason)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Logger.warning(TAG, "Discord Gateway failure: ${t.message}")
                handleDisconnect(webSocket, -1, t.message ?: "Connection failed")
            }
        })
    }

    @Synchronized
    private fun disconnectInternal(targetStatus: DiscordRpcStatus) {
        manualDisconnect = true
        reconnectAttempt = 0
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null

        val ws = webSocket
        if (ws != null && identified) {
            runCatching {
                val clear = JSONObject().apply {
                    put("op", 3)
                    put("d", JSONObject().apply {
                        put("since", JSONObject.NULL)
                        put("activities", JSONArray())
                        put("status", "online")
                        put("afk", false)
                    })
                }
                ws.send(clear.toString())
            }
        }
        identified = false
        webSocket = null
        runCatching { ws?.close(1000, "Disabled") }
        _status.value = targetStatus
    }

    private fun handleDisconnect(source: WebSocket, code: Int, reason: String) {
        synchronized(this) {
            if (source !== webSocket) return
            webSocket = null
            identified = false
            heartbeatJob?.cancel()
            heartbeatJob = null
        }

        if (manualDisconnect || !AllSettings.discordRpcEnabled.getValue()) {
            return
        }

        if (code == 4004) {
            _status.value = DiscordRpcStatus.InvalidToken
            return
        }

        _status.value = if (code > 0 && reason.isNotBlank()) {
            DiscordRpcStatus.Error("$reason ($code)")
        } else {
            DiscordRpcStatus.Disconnected
        }

        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        val delayMs = (3000L * (1 shl reconnectAttempt.coerceAtMost(4))).coerceAtMost(60_000L)
        reconnectAttempt++
        reconnectJob = scope.launch {
            delay(delayMs)
            if (!manualDisconnect && AllSettings.discordRpcEnabled.getValue()) {
                syncConnectionState()
            }
        }
    }

    private fun handleGatewayMessage(ws: WebSocket, text: String, token: String) {
        runCatching {
            val json = JSONObject(text)
            if (!json.isNull("s")) {
                lastSequence = json.optInt("s")
            }
            val op = json.optInt("op", -1)
            val eventType = json.optString("t", "")

            when (op) {
                10 -> { // HELLO
                    val interval = json.optJSONObject("d")?.optLong("heartbeat_interval", 41250L) ?: 41250L
                    startHeartbeat(ws, interval)
                    sendIdentify(ws, token)
                }
                1 -> { // Heartbeat request
                    sendHeartbeat(ws)
                }
                7 -> { // Reconnect requested by Discord
                    ws.close(4000, "Reconnect requested")
                }
                9 -> { // Invalid session
                    identified = false
                    scope.launch {
                        delay(2500L)
                        if (ws === webSocket && AllSettings.discordRpcEnabled.getValue()) {
                            sendIdentify(ws, token)
                        }
                    }
                }
                0 -> { // Dispatch
                    if (eventType == "READY") {
                        identified = true
                        reconnectAttempt = 0
                        _status.value = DiscordRpcStatus.Connected
                        sendPresenceUpdate(currentPresence)
                    }
                }
            }
        }.onFailure { e ->
            Logger.warning(TAG, "Failed to parse Discord Gateway message", e)
        }
    }

    private fun startHeartbeat(ws: WebSocket, intervalMs: Long) {
        heartbeatJob?.cancel()
        val safeInterval = intervalMs.coerceAtLeast(10_000L)
        heartbeatJob = scope.launch {
            delay((safeInterval * 0.2).toLong().coerceAtLeast(1000L))
            while (ws === webSocket) {
                sendHeartbeat(ws)
                delay(safeInterval)
            }
        }
    }

    private fun sendHeartbeat(ws: WebSocket) {
        val payload = JSONObject().apply {
            put("op", 1)
            put("d", lastSequence ?: JSONObject.NULL)
        }
        runCatching { ws.send(payload.toString()) }
    }

    private fun sendIdentify(ws: WebSocket, token: String) {
        val identify = JSONObject().apply {
            put("op", 2)
            put("d", JSONObject().apply {
                put("token", token)
                put("intents", 0)
                put("properties", JSONObject().apply {
                    put("os", "android")
                    put("browser", "Cubiq Launcher")
                    put("device", "Cubiq Launcher")
                })
                put("presence", buildPresenceObject(currentPresence))
            })
        }
        runCatching { ws.send(identify.toString()) }
    }

    private fun sendPresenceUpdate(presence: DiscordPresencePayload) {
        val ws = webSocket ?: return
        val update = JSONObject().apply {
            put("op", 3)
            put("d", buildPresenceObject(presence))
        }
        runCatching { ws.send(update.toString()) }
    }

    private fun buildPresenceObject(presence: DiscordPresencePayload): JSONObject {
        val appId = AllSettings.discordRpcAppId.getValue().trim()
        val activity = JSONObject().apply {
            put("name", presence.name)
            put("type", 0) // Playing
            if (appId.matches(Regex("^\\d{15,22}$"))) {
                put("application_id", appId)
            }
            put("details", presence.details)
            presence.state?.takeIf { it.isNotBlank() }?.let {
                put("state", it)
            }
            put("timestamps", JSONObject().apply {
                put("start", presence.startedAtMs)
            })
            put("assets", JSONObject().apply {
                put("large_text", presence.largeText)
            })
        }
        return JSONObject().apply {
            put("since", JSONObject.NULL)
            put("activities", JSONArray().put(activity))
            put("status", "online")
            put("afk", false)
        }
    }
}
