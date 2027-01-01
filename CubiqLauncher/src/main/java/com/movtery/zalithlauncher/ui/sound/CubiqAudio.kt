package com.movtery.zalithlauncher.ui.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.theme.ClickSoundPack
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.MusicStation
import com.movtery.zalithlauncher.ui.theme.UiSoundMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class MojangMusicTrack(
    val key: String,
    val title: String,
    val hash: String,
    val size: Long,
) {
    val downloadUrl: String
        get() = "https://resources.download.minecraft.net/${hash.take(2)}/$hash"
}

object MojangMusicClient {
    private const val MANIFEST_V2 = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    private val UI_SOUND_KEYS = mapOf(
        "xylobone" to "minecraft/sounds/note/xylobone.ogg",
        "bit" to "minecraft/sounds/note/bit.ogg",
        "pop" to "minecraft/sounds/random/pop.ogg",
        "pling" to "minecraft/sounds/note/pling.ogg",
    )
    @Volatile
    private var cachedUiSoundHashes: Map<String, String> = emptyMap()

    suspend fun fetchTrackIndex(maxTracks: Int = 48): List<MojangMusicTrack> = withContext(Dispatchers.IO) {
        runCatching {
            val manifest = JSONObject(readUrl(MANIFEST_V2))
            val latest = manifest.optJSONObject("latest")?.optString("release").orEmpty()
            val versions = manifest.optJSONArray("versions") ?: return@runCatching emptyList()
            var verUrl = ""
            for (i in 0 until versions.length()) {
                val obj = versions.optJSONObject(i) ?: continue
                if (obj.optString("id") == latest || (verUrl.isEmpty() && obj.optString("type") == "release")) {
                    verUrl = obj.optString("url")
                    if (obj.optString("id") == latest) break
                }
            }
            if (verUrl.isBlank()) return@runCatching emptyList()
            val verJson = JSONObject(readUrl(verUrl))
            val assetUrl = verJson.optJSONObject("assetIndex")?.optString("url").orEmpty()
            if (assetUrl.isBlank()) return@runCatching emptyList()
            val objects = JSONObject(readUrl(assetUrl)).optJSONObject("objects") ?: return@runCatching emptyList()
            val uiFound = HashMap<String, String>()
            for ((tag, assetKey) in UI_SOUND_KEYS) {
                val hash = objects.optJSONObject(assetKey)?.optString("hash").orEmpty()
                if (hash.length == 40) uiFound[tag] = hash
            }
            if (uiFound.isNotEmpty()) cachedUiSoundHashes = uiFound

            val tracks = ArrayList<MojangMusicTrack>()
            val keys = objects.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k.startsWith("minecraft/sounds/music/") && k.endsWith(".ogg")) {
                    val item = objects.optJSONObject(k) ?: continue
                    val hash = item.optString("hash")
                    val size = item.optLong("size", 0L)
                    if (hash.length == 40) {
                        val title = k.substringAfterLast('/').removeSuffix(".ogg")
                            .split('_', '-').filter { it.isNotBlank() }
                            .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                        tracks += MojangMusicTrack(k, title, hash, size)
                    }
                }
            }
            val preferred = tracks.filter {
                it.key.contains("menu/") || it.key.contains("game/sweden") ||
                    it.key.contains("game/wet_hands") || it.key.contains("game/living_mice") ||
                    it.key.contains("game/subwoofer") || it.key.contains("game/creative") ||
                    it.key.contains("game/clark") || it.key.contains("game/danny") ||
                    it.key.contains("game/dry_hands") || it.key.contains("game/haggstrom") ||
                    it.key.contains("game/mice_on_venus") || it.key.contains("game/nether") ||
                    it.key.contains("game/water")
            }
            (preferred + tracks.filterNot { it in preferred }).distinctBy { it.key }.take(maxTracks)
        }.getOrDefault(emptyList())
    }

    suspend fun ensureUiSoundFiles(cacheDir: File): Map<String, File> = withContext(Dispatchers.IO) {
        val dir = File(cacheDir, "mojang_ui_sounds").apply { mkdirs() }
        val result = HashMap<String, File>()
        for (tag in UI_SOUND_KEYS.keys) {
            val existing = File(dir, "$tag.ogg")
            if (existing.exists() && existing.length() > 512L) {
                result[tag] = existing
            }
        }
        if (result.size == UI_SOUND_KEYS.size) return@withContext result

        if (cachedUiSoundHashes.isEmpty()) {
            fetchTrackIndex(48)
        }
        for ((tag, hash) in cachedUiSoundHashes) {
            val target = File(dir, "$tag.ogg")
            if (target.exists() && target.length() > 512L) {
                result[tag] = target
                continue
            }
            val url = "https://resources.download.minecraft.net/${hash.take(2)}/$hash"
            val tmp = File(dir, "$tag.tmp")
            val ok = runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 9000
                    readTimeout = 15000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "CubiqLauncher/1.2.1")
                }
                if (conn.responseCode in 200..299) {
                    conn.inputStream.use { inp ->
                        FileOutputStream(tmp).use { out -> inp.copyTo(out) }
                    }
                    tmp.renameTo(target)
                } else {
                    false
                }
            }.getOrDefault(false)
            if (ok && target.exists()) result[tag] = target else tmp.delete()
        }
        result
    }

    suspend fun ensureCachedFile(cacheDir: File, track: MojangMusicTrack): File? = withContext(Dispatchers.IO) {
        val dir = File(cacheDir, "mojang_music").apply { mkdirs() }
        val target = File(dir, "${track.hash}.ogg")
        if (target.exists() && target.length() > 4096L) return@withContext target
        val tmp = File(dir, "${track.hash}.tmp")
        val ok = runCatching {
            val conn = (URL(track.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 20000
            }
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { out -> input.copyTo(out) }
            }
            tmp.exists() && tmp.length() > 4096L
        }.getOrDefault(false)
        if (ok) {
            tmp.renameTo(target)
            target
        } else {
            runCatching { tmp.delete() }
            null
        }
    }

    private fun readUrl(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("User-Agent", "CubiqLauncher/1.2.1")
        }
        return conn.inputStream.bufferedReader().use { it.readText() }
    }
}

class LobbyAudioEngine(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val app = context.applicationContext
    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var player: MediaPlayer? = null
    private var fadeJob: Job? = null
    private var loadJob: Job? = null
    private var resumed = true
    private var musicOn = true
    private var station = MusicStation.NEW_YEAR
    private var volumePercent = 45
    private var currentKey: String = ""
    private var mojangTracks: List<MojangMusicTrack> = emptyList()
    private var trackCursor = 0
    private var stationSubTrack = 0

    var isPlayingState by mutableStateOf(false)
        private set
    var nowPlayingTitle by mutableStateOf("Ready")
        private set

    init {
        CubiqUiAudio.prepareUiSounds(app, scope)
    }

    fun syncConfig(
        enabled: Boolean,
        selectedStation: MusicStation,
        volumePct: Int,
        isResumed: Boolean,
    ) {
        val stationChanged = station != selectedStation
        musicOn = enabled
        station = selectedStation
        volumePercent = volumePct.coerceIn(0, 100)
        resumed = isResumed

        if (!musicOn || !resumed || volumePercent <= 0) {
            fadeOutAndPause()
            return
        }
        // NOTE: Do NOT gate on audioManager.isMusicActive here — WallpaperVideoLayer's muted
        // MediaPlayer and the opening intro AudioTrack both make isMusicActive return true on
        // Android, which previously blocked LobbyAudioEngine from ever starting playback.
        if (stationChanged) {
            stationSubTrack = 0
            trackCursor = 0
            release()
        }
        ensurePlaying()
    }

    fun skipNext() {
        if (!musicOn) return
        stationSubTrack++
        if (mojangTracks.isNotEmpty() && (
                station == MusicStation.MOJANG ||
                    station == MusicStation.NETHER_CAVE ||
                    station == MusicStation.CREATIVE_MENU ||
                    station == MusicStation.SHUFFLE_ALL
                )
        ) {
            trackCursor = (trackCursor + 1) % filteredTracksFor(station).size.coerceAtLeast(1)
        }
        release()
        ensurePlaying()
    }

    fun updateVolume(volumePct: Int) {
        volumePercent = volumePct.coerceIn(0, 100)
        player?.let { applyVolume(it, volumePercent) }
    }

    private fun filteredTracksFor(st: MusicStation): List<MojangMusicTrack> {
        return when (st) {
            MusicStation.NETHER_CAVE -> mojangTracks.filter {
                it.key.contains("nether") || it.key.contains("water") || it.key.contains("cave") ||
                    it.key.contains("ancestry") || it.key.contains("deep") || it.key.contains("rubedo") ||
                    it.key.contains("chrysopoeia") || it.key.contains("so_below")
            }.ifEmpty { mojangTracks }
            MusicStation.CREATIVE_MENU -> mojangTracks.filter {
                it.key.contains("creative") || it.key.contains("menu") || it.key.contains("sweden") ||
                    it.key.contains("wet_hands") || it.key.contains("living_mice") ||
                    it.key.contains("clark") || it.key.contains("danny") || it.key.contains("mice_on_venus")
            }.ifEmpty { mojangTracks }
            MusicStation.SHUFFLE_ALL -> mojangTracks.shuffled()
            else -> mojangTracks
        }
    }

    private fun ensurePlaying() {
        when (station) {
            MusicStation.NEW_YEAR -> {
                if (stationSubTrack % 2 == 0) {
                    playRaw(R.raw.new_year_2027, "New Year 2027 Chimes", loop = true)
                } else {
                    ensureMojangTrack()
                }
            }
            MusicStation.FESTIVE -> {
                if (stationSubTrack % 2 == 0) {
                    playRaw(R.raw.festive_chip, "Christmas Chiptune", loop = true)
                } else {
                    ensureMojangTrack()
                }
            }
            MusicStation.AMBIENT -> {
                if (stationSubTrack % 2 == 0) {
                    playRaw(R.raw.lobby_ambient, "Evening Chill", loop = true)
                } else {
                    ensureMojangTrack()
                }
            }
            MusicStation.MOJANG, MusicStation.NETHER_CAVE, MusicStation.CREATIVE_MENU -> ensureMojangTrack()
            MusicStation.SHUFFLE_ALL -> {
                when (stationSubTrack % 3) {
                    0 -> ensureMojangTrack()
                    1 -> playRaw(R.raw.new_year_2027, "New Year 2027 Chimes", loop = false)
                    else -> playRaw(R.raw.lobby_ambient, "Evening Chill", loop = false)
                }
            }
        }
    }

    private fun ensureMojangTrack() {
        val pool = filteredTracksFor(station)
        if (pool.isNotEmpty()) {
            val track = pool[trackCursor % pool.size]
            val key = "mojang:${track.hash}"
            val existing = player
            if (existing != null && currentKey == key) {
                if (!existing.isPlaying) {
                    applyVolume(existing, 0)
                    runCatching { existing.start() }
                    isPlayingState = true
                    nowPlayingTitle = track.title
                    fadeIn(existing)
                }
                return
            }
            loadMojangTrack(track)
            return
        }

        if (loadJob?.isActive == true) return
        nowPlayingTitle = "Loading Minecraft OST..."
        loadJob = scope.launch {
            val tracks = MojangMusicClient.fetchTrackIndex(42)
            if (tracks.isNotEmpty()) {
                mojangTracks = tracks
                trackCursor = 0
                val freshPool = filteredTracksFor(station)
                if (musicOn && resumed && freshPool.isNotEmpty()) {
                    loadMojangTrack(freshPool.first())
                }
            } else if (musicOn && resumed) {
                playRaw(R.raw.lobby_ambient, "Evening Chill (Offline)", loop = true)
            }
        }
    }

    private fun loadMojangTrack(track: MojangMusicTrack) {
        loadJob?.cancel()
        loadJob = scope.launch {
            nowPlayingTitle = "Tuning: ${track.title}..."
            val file = MojangMusicClient.ensureCachedFile(app.cacheDir, track)
            if (file != null && file.exists() && musicOn && resumed) {
                playFile(file, track.title, "mojang:${track.hash}")
            } else if (musicOn && resumed) {
                playRaw(R.raw.lobby_ambient, "Evening Chill (Offline)", loop = true)
            }
        }
    }

    private fun playFile(file: File, title: String, key: String, loop: Boolean = false) {
        release()
        val created = MediaPlayer()
        runCatching {
            created.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            created.setDataSource(file.absolutePath)
            created.isLooping = loop
            created.setOnPreparedListener { mp ->
                if (player === mp && musicOn && resumed) {
                    applyVolume(mp, 0)
                    runCatching { mp.start() }
                    isPlayingState = true
                    nowPlayingTitle = title
                    fadeIn(mp)
                }
            }
            created.setOnCompletionListener {
                if (!loop && musicOn && resumed) {
                    val pool = filteredTracksFor(station)
                    if (pool.isNotEmpty()) {
                        trackCursor = (trackCursor + 1) % pool.size
                        loadMojangTrack(pool[trackCursor])
                    } else {
                        skipNext()
                    }
                }
            }
            created.setOnErrorListener { _, what, extra ->
                Log.w("LobbyAudioEngine", "MediaPlayer file error what=$what extra=$extra key=$key")
                release()
                if (musicOn && resumed) {
                    playRaw(R.raw.lobby_ambient, "Evening Chill", loop = true)
                }
                true
            }
            player = created
            currentKey = key
            created.prepareAsync()
        }.onFailure { err ->
            Log.w("LobbyAudioEngine", "Failed to start file track $key", err)
            runCatching { created.release() }
        }
    }

    private fun playRaw(resId: Int, title: String, loop: Boolean) {
        val key = "raw:$resId"
        val existing = player
        if (existing != null && currentKey == key) {
            val playing = runCatching { existing.isPlaying }.getOrDefault(false)
            if (!playing) {
                applyVolume(existing, 0)
                runCatching { existing.start() }
                isPlayingState = true
                nowPlayingTitle = title
                fadeIn(existing)
            } else {
                applyVolume(existing, volumePercent)
            }
            return
        }
        release()
        val created = MediaPlayer()
        val ok = runCatching {
            created.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            app.resources.openRawResourceFd(resId).use { afd ->
                created.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            created.isLooping = loop
            created.setOnErrorListener { _, what, extra ->
                Log.w("LobbyAudioEngine", "MediaPlayer raw error what=$what extra=$extra resId=$resId")
                release()
                if (resId != R.raw.lobby_ambient && musicOn && resumed) {
                    playRaw(R.raw.lobby_ambient, "Evening Chill", loop = true)
                }
                true
            }
            created.prepare()
            true
        }.getOrElse { err ->
            Log.w("LobbyAudioEngine", "Failed to prepare raw track $title (resId=$resId)", err)
            runCatching { created.release() }
            false
        }
        if (!ok) {
            if (resId != R.raw.lobby_ambient && musicOn && resumed) {
                playRaw(R.raw.lobby_ambient, "Evening Chill", loop = true)
            }
            return
        }
        player = created
        currentKey = key
        applyVolume(created, 0)
        runCatching { created.start() }
            .onFailure { err -> Log.w("LobbyAudioEngine", "Failed to start raw track $title", err) }
        isPlayingState = true
        nowPlayingTitle = title
        fadeIn(created)
    }

    private fun fadeIn(mp: MediaPlayer) {
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val steps = 12
            for (step in 1..steps) {
                if (player !== mp) return@launch
                applyVolume(mp, (volumePercent * step) / steps)
                delay(45L)
            }
        }
    }

    private fun fadeOutAndPause() {
        val current = player
        isPlayingState = false
        if (current == null) return
        fadeJob?.cancel()
        fadeJob = scope.launch {
            runCatching {
                if (current.isPlaying) current.pause()
            }
        }
    }

    private fun applyVolume(mp: MediaPlayer, pct: Int) {
        val v = (pct.coerceIn(0, 100) / 100f) * 0.72f
        runCatching { mp.setVolume(v, v) }
    }

    fun release() {
        fadeJob?.cancel()
        loadJob?.cancel()
        isPlayingState = false
        currentKey = ""
        val old = player
        player = null
        if (old != null) {
            runCatching {
                if (old.isPlaying) old.stop()
                old.release()
            }
        }
    }
}

object CubiqUiAudio {
    @Volatile var lobbyEngine: LobbyAudioEngine? = null

    private val melidaScale = floatArrayOf(1f, 1.122f, 1.26f, 1.498f, 1.682f)
    private var uiSoundPool: SoundPool? = null
    private val uiSoundIds = HashMap<String, Int>()
    private var xyloboneStep = 0
    @Volatile private var prepared = false

    fun prepareUiSounds(context: Context, scope: CoroutineScope) {
        if (prepared) return
        prepared = true
        val pool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    // Mixed on the media stream so device volume (including mute) applies.
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        uiSoundPool = pool
        scope.launch(Dispatchers.IO) {
            val files = MojangMusicClient.ensureUiSoundFiles(context.cacheDir)
            files.forEach { (tag, file) ->
                runCatching {
                    val sid = pool.load(file.absolutePath, 1)
                    if (sid > 0) uiSoundIds[tag] = sid
                }
            }
        }
    }

    fun installClickHook() {
        MinecraftSoundHelper.customClickPlayer = {
            val cfg = CubiqCustomizationManager.state
            MinecraftSoundHelper.clickVolume = cfg.soundVolumePct / 100f
            if (cfg.soundMode == UiSoundMode.OFF || cfg.soundVolumePct <= 0) {
                true // handled silently
            } else if (cfg.clickSoundPack == ClickSoundPack.MINECRAFT) {
                false // fall through to bundled SoundPool minecraft_click (using debounced MinecraftSoundHelper)
            } else {
                playMelidaOrFallbackClick(cfg.clickSoundPack, cfg.soundVolumePct)
                true
            }
        }
    }

    private var activeTrack: AudioTrack? = null

    private fun playMelidaOrFallbackClick(pack: ClickSoundPack, volumePct: Int) {
        if (MinecraftSoundHelper.isDeviceAudioMuted()) return
        val vol = (volumePct.coerceIn(0, 100) / 100f)
        val pool = uiSoundPool
        val key = when (pack) {
            ClickSoundPack.MELIDA_XYLOBONE -> "xylobone"
            ClickSoundPack.MELIDA_BIT -> "bit"
            ClickSoundPack.MELIDA_POP -> "pop"
            else -> "pop"
        }
        val sid = uiSoundIds[key] ?: uiSoundIds["pling"]
        if (pool != null && sid != null && sid > 0) {
            val rate = when (pack) {
                ClickSoundPack.MELIDA_XYLOBONE -> {
                    val r = melidaScale[xyloboneStep % melidaScale.size]
                    xyloboneStep++
                    r
                }
                ClickSoundPack.MELIDA_BIT -> 1.19f
                ClickSoundPack.MELIDA_POP -> 1.0f
                else -> 1.0f
            }
            pool.play(sid, vol, vol, 1, 0, rate)
            return
        }
        playSynthesizedFallbackClick(pack, volumePct)
    }

    private fun playSynthesizedFallbackClick(pack: ClickSoundPack, volumePct: Int) {
        val sampleRate = 22050
        val durMs = when (pack) {
            ClickSoundPack.MELIDA_XYLOBONE -> 32
            ClickSoundPack.MELIDA_BIT -> 40
            else -> 26
        }
        val samplesCount = (sampleRate * durMs) / 1000
        val pcm = ShortArray(samplesCount)
        val gain = (volumePct.coerceIn(0, 100) / 100.0) * 14000.0
        for (i in 0 until samplesCount) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * when (pack) {
                ClickSoundPack.MELIDA_XYLOBONE -> 110.0
                ClickSoundPack.MELIDA_BIT -> 90.0
                else -> 150.0
            })
            val freq = when (pack) {
                ClickSoundPack.MELIDA_XYLOBONE -> 980.0 * melidaScale[xyloboneStep % melidaScale.size]
                ClickSoundPack.MELIDA_BIT -> if (i < samplesCount / 2) 880.0 else 1320.0
                else -> 920.0 - 400.0 * (i.toDouble() / samplesCount)
            }
            val wave = if (pack == ClickSoundPack.MELIDA_BIT) {
                if (sin(2.0 * PI * freq * t) >= 0.0) 0.7 else -0.7
            } else {
                sin(2.0 * PI * freq * t)
            }
            pcm[i] = (wave * env * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        if (pack == ClickSoundPack.MELIDA_XYLOBONE) xyloboneStep++

        Thread {
            runCatching {
                runCatching { activeTrack?.stop(); activeTrack?.release() }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                activeTrack = track
                track.write(pcm, 0, pcm.size)
                track.play()
            }
        }.start()
    }
}
