package com.movtery.zalithlauncher.ui.screens.content.minecraft

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.movtery.zalithlauncher.path.createOkHttpClientBuilder
import com.movtery.zalithlauncher.ui.components.CubiqCosmeticBox
import com.movtery.zalithlauncher.ui.screens.content.CubiqStageWardrobeState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.min

data class MillidaSkinItem(
    val id: String,
    val name: String,
    val category: String,
    val nick: String,
    val textureUrl: String,
    val headUrl: String,
    val slim: Boolean,
    val views: Int = 0,
)

data class MillidaCapeItem(
    val id: String,
    val name: String,
    val category: String,
    val rarity: String,
    val textureUrl: String?,
    val assetPath: String?,
    val previewUrl: String?,
    val animatedHint: Boolean = false,
)

data class MillidaCosmeticItem(
    val id: String,
    val name: String,
    val slot: String,
    val category: String,
    val rarity: String,
    val textureUrl: String,
    val previewUrl: String,
    val free: Boolean,
    val steveMaskUrl: String = "",
    val alexMaskUrl: String = "",
)

data class MillidaEmoteItem(
    val id: String,
    val name: String,
    val rarity: String,
    val previewUrl: String,
    val free: Boolean,
)

object MillidaWardrobeCatalog {
    const val MILLIDA_API_BASE = "https://api.millida.net/v2"
    private const val PREFS_NAME = "cubiq_millida_wardrobe"
    private const val KEY_ANIM_CAPE_ID = "anim_cape_id"
    private const val KEY_ANIM_CAPE_URL = "anim_cape_url"
    private const val KEY_COSMETICS_JSON = "equipped_cosmetics_json"
    private const val KEY_GUEST_SKIN_URL = "guest_skin_url"
    private const val KEY_GUEST_SKIN_SLIM = "guest_skin_slim"

    private const val DISK_CACHE_DIR = "cubiq_wardrobe_cache"
    private const val BITMAP_CACHE_DIR = "cubiq_wardrobe_bitmaps"
    private const val CATALOG_TTL_MS = 24L * 60L * 60L * 1000L
    private const val SKINS_TTL_MS = 60L * 60L * 1000L
    private const val CAPES_TTL_MS = 24L * 60L * 60L * 1000L

    private val bitmapCache = ConcurrentHashMap<String, Bitmap>()
    private val inFlightMutex = Mutex()
    private val inFlightBitmaps = HashMap<String, CompletableDeferred<Bitmap?>>()
    private val downloadSemaphore = Semaphore(6)
    private val capesDevSemaphore = Semaphore(8)

    @Volatile
    private var cacheRootDir: File? = null
    @Volatile
    private var bitmapDiskDir: File? = null

    private val httpClient: OkHttpClient by lazy {
        createOkHttpClientBuilder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
    @Volatile
    private var cachedCosmetics: List<MillidaCosmeticItem>? = null
    @Volatile
    private var cachedCapes: List<MillidaCapeItem>? = null
    @Volatile
    private var cachedOfficialCapes: List<MillidaCapeItem>? = null
    private val cachedStoreSkins = ConcurrentHashMap<String, List<MillidaSkinItem>>()
    private val cachedCommunitySkinsPair = ConcurrentHashMap<String, Pair<List<MillidaSkinItem>, String?>>()

    fun init(context: Context) {
        if (cacheRootDir != null) return
        val appCtx = context.applicationContext
        val root = File(appCtx.cacheDir, DISK_CACHE_DIR).apply { mkdirs() }
        val bmps = File(appCtx.cacheDir, BITMAP_CACHE_DIR).apply { mkdirs() }
        cacheRootDir = root
        bitmapDiskDir = bmps
    }

    private fun readDiskJson(key: String, maxAgeMs: Long): String? {
        val dir = cacheRootDir ?: return null
        val file = File(dir, "$key.json")
        if (!file.exists() || file.length() <= 2L) return null
        if (maxAgeMs > 0L && (System.currentTimeMillis() - file.lastModified()) > maxAgeMs) return null
        return runCatching { file.readText() }.getOrNull()
    }

    private fun writeDiskJson(key: String, body: String) {
        val dir = cacheRootDir ?: return
        runCatching {
            val file = File(dir, "$key.json")
            file.writeText(body)
        }
    }

    private fun urlCacheKey(url: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private fun normalizeHttps(url: String): String =
        if (url.startsWith("http://textures.minecraft.net/")) {
            "https://" + url.removePrefix("http://")
        } else {
            url
        }

    /**
     * Computes exact UV scale unit for standard 64x32+ capes, 46x22/92x44 OptiFine capes,
     * 22x17/44x34 LabyMod capes, and vertical animated spritesheets (e.g. 64x512, 64x1568).
     */
    fun capeUnitScale(width: Int, height: Int): Int {
        if (width >= 64 && width % 64 == 0) return width / 64
        if (width >= 46 && width % 46 == 0 && height * 46 == width * 22) return width / 46
        if (width >= 22 && width % 22 == 0 && height * 22 == width * 17) return width / 22
        return (width / 64).coerceAtLeast(1)
    }

    fun capeFrameHeight(width: Int, height: Int): Int {
        val u = capeUnitScale(width, height)
        if (width >= 64 && width % 64 == 0) {
            val fh = 32 * u
            return if (height >= fh) fh else height
        }
        return height
    }

    val officialSkins: List<MillidaSkinItem> = listOf(
        mojangSkin("off-steve", "Steve", "31f477eb1a7beee631c2ca64d06f8f68fa93a3386d04452ab27f43acdf1b60cb", slim = false),
        mojangSkin("off-alex", "Alex", "46acd06e8483b176e8ea39fc12fe105eb3a2a4970f5100057e9d84d4b60bdfa7", slim = true),
        mojangSkin("off-ari", "Ari", "6ac6ca262d67bcfb3dbc924ba8215a18195497c780058a5749de674217721892", slim = true),
        mojangSkin("off-efe", "Efe", "fece7017b1bb13926d1158864b283b8b930271f80a90482f174cca6a17e88236", slim = true),
        mojangSkin("off-makena", "Makena", "7cb3ba52ddd5cc82c0b050c3f920f87da36add80165846f479079663805433db", slim = true),
        mojangSkin("off-noor", "Noor", "6c160fbd16adbc4bff2409e70180d911002aebcfa811eb6ec3d1040761aea6dd", slim = false),
        mojangSkin("off-zuri", "Zuri", "eee522611005acf256dbd152e992c60c0bb7978cb0f3127807700e478ad97664", slim = false),
    )

    val mojangCapes: List<MillidaCapeItem> = listOf(
        MillidaCapeItem("off:migrator", "Migrator", "Official", "RARE", "https://textures.minecraft.net/texture/2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933", "capes/migrator.png", null),
        MillidaCapeItem("off:anniv15", "15th Anniversary", "Official", "EPIC", "https://textures.minecraft.net/texture/cd9d82ab17fd92022dbd4a86cde4c382a7540e117fae7b9a2853658505a80625", "capes/15th_anniversary.png", null),
        MillidaCapeItem("off:cherry", "Cherry Blossom", "Official", "RARE", "https://textures.minecraft.net/texture/afd553b39358a24edfe3b8a9a939fa5fa4faa4d9a9c3d6af8eafb377fa05c2bb", "capes/cherry.png", null),
        MillidaCapeItem("off:purple", "Purple Heart", "Official", "EPIC", "https://textures.minecraft.net/texture/cb40a92e32b57fd732a00fc325e7afb00a7ca74936ad50d8e860152e482cfbde", null, null),
        MillidaCapeItem("off:follower", "Follower's Cape", "Official", "UNCOMMON", "https://textures.minecraft.net/texture/569b7f2a1d00d26f30efe3f9ab9ac817b1e6d35f4f3cfb0324ef2d328223d350", null, null),
        MillidaCapeItem("off:mcc15", "MCC 15th Year", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/56c35628fe1c4d59dd52561a3d03bfa4e1a76d397c8b9c476c2f77cb6aebb1df", null, null),
        MillidaCapeItem("off:vanilla", "Vanilla", "Official", "RARE", "https://textures.minecraft.net/texture/f9a76537647989f9a0b6d001e320dac591c378e9e4577f809b3f83a9f3e7b6bb", "capes/vanilla.png", null),
        MillidaCapeItem("off:pancape", "PanCape", "Official", "MYTHIC", "https://textures.minecraft.net/texture/28de4a81688ad18b49e735a273e086c18f1e3966956123ccb574034c06f5d336", null, null),
        MillidaCapeItem("off:menace", "Menace", "Official", "EPIC", "https://textures.minecraft.net/texture/b1fc59bc3de3cda3ed4d99c3d65b721c57cec900ece350cbda6f451099e078e7", null, null),
        MillidaCapeItem("off:home", "Home", "Official", "RARE", "https://textures.minecraft.net/texture/4b5de481e1b41f51c678155ff965c7e9526c7c641aaaf97a501916c7cb101c4b", null, null),
        MillidaCapeItem("off:yearn", "Yearn", "Official", "RARE", "https://textures.minecraft.net/texture/308b32a9e303155a0b4262f9e5483ad4a22e3412e84fe8385a0bdd73dc41fa89", null, null),
        MillidaCapeItem("off:common", "Common", "Official", "UNCOMMON", "https://textures.minecraft.net/texture/5ec930cdd2629c8771655c60eebeb867b4b6559b0e6d3bc71c40c96347fa03f0", null, null),
        MillidaCapeItem("off:founders", "Founder's", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/99aba02ef05ec6aa4d42db8ee43796d6cd50e4b2954ab29f0caeb85f96bf52a1", null, null),
        MillidaCapeItem("off:copper", "Copper", "Official", "RARE", "https://textures.minecraft.net/texture/5e6f3193e74cd16cdd6637d9bae5484e3a37ff2a14c2d157c659a07810b1bdca", null, null),
        MillidaCapeItem("off:zombiehorse", "Zombie Horse", "Official", "EPIC", "https://textures.minecraft.net/texture/a3f6e4f14801f3ea55e3d95b9b4ef3b5e8802d947f669de93d6ec4b9354a436b", null, null),
        MillidaCapeItem("off:mojangoffice", "Mojang Office", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/5c29410057e32abec02d870ecb52ec25fb45ea81e785a7854ae8429d7236ca26", null, null),
        MillidaCapeItem("off:mcexp", "Minecraft Experience", "Official", "MYTHIC", "https://textures.minecraft.net/texture/7658c5025c77cfac7574aab3af94a46a8886e3b7722a895255fbf22ab8652434", null, null),
        MillidaCapeItem("off:builder", "Builder", "Official", "EPIC", "https://textures.minecraft.net/texture/2c579968c64c1719740fd8c2a451461879b238002574fce48f7d1a7c36a1c7d4", null, null),
        MillidaCapeItem("off:moonlight", "Moonlight Trail", "Official", "EPIC", "https://textures.minecraft.net/texture/fe8a02dfe9e390e44ff33d69feef9d3943f76d3901015bbd50f0b67722d288bd", null, null),
        MillidaCapeItem("off:aurora", "Aurora", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/7c418dfbd37412a55e9f1425c9807a591ad10cf71b1edb576a587be9114c277f", null, null),
        MillidaCapeItem("off:hero", "Hero", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/bb384a1079b9a6f2811520c7991b6e8150d02e5a96457e44509e30822f72f38e", null, null),
        MillidaCapeItem("off:twisted", "Twisted", "Official", "EPIC", "https://textures.minecraft.net/texture/24aafc451aa2cc34ddc7265211678585c0ef4da4d32edb75ecec1bd8b5408381", null, null),
        MillidaCapeItem("off:snowgolem", "Snow Golem", "Official", "RARE", "https://textures.minecraft.net/texture/8ceca07cadf7ab8ece2cb9506f440ea3c69c28f6e0aec1c01b7c0e995ab40295", null, null),
        MillidaCapeItem("off:minecon16", "Minecon 2016", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/e7dfea16dc83c97df01a12fabbd1216359c0cd0ea42f9999b6e97c584963e980", "capes/minecon_2016.png", null),
        MillidaCapeItem("off:minecon15", "Minecon 2015", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/b0cc08840700447322d953a02b965f1d65a13a603bf64b17c803c21446fe1635", "capes/minecon_2015.png", null),
        MillidaCapeItem("off:minecon13", "Minecon 2013", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/153b1a0dfcbae953cdeb6f2c2bf6bf79943239b1372780da44bcbb29273131da", "capes/minecon_2013.png", null),
        MillidaCapeItem("off:minecon12", "Minecon 2012", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/a2e8d97ec79100e90a75d369d1b3ba81273c4f82bc1b737e934eed4a854be1b6", "capes/minecon_2012.png", null),
        MillidaCapeItem("off:minecon11", "Minecon 2011", "Official", "LEGENDARY", "https://textures.minecraft.net/texture/953cac8b779fe41383e675ee2b86071a71658f2180f56fbce8aa315ea70e2ed6", "capes/minecon_2011.png", null),
    )

    fun getCachedOfficialCapes(): List<MillidaCapeItem> = cachedOfficialCapes ?: mojangCapes
    fun getCachedStoreSkins(kind: String): List<MillidaSkinItem>? = cachedStoreSkins["$kind:0"]
    fun getCachedMillidaCapes(): List<MillidaCapeItem>? = cachedCapes
    fun getCachedCommunityCapes(): List<MillidaCapeItem>? = cachedCommunityCapes

    fun byNick(nick: String, category: String = "Lookup", slim: Boolean = false): MillidaSkinItem {
        val clean = nick.trim().ifBlank { "Steve" }
        val encoded = URLEncoder.encode(clean, "UTF-8").replace("+", "%20")
        return MillidaSkinItem(
            id = "nick:${clean.lowercase()}",
            name = clean,
            category = category,
            nick = clean,
            textureUrl = "$MILLIDA_API_BASE/heads/skin/$encoded",
            headUrl = "$MILLIDA_API_BASE/heads/avatar/$encoded?size=96",
            slim = slim,
        )
    }

    /**
     * Fetches live Cubic Store skins with offset pagination (kind={top|new|random})
     * backed by in-memory + disk JSON cache for fast reloads.
     */
    suspend fun fetchStoreSkins(kind: String, limit: Int = 60, offset: Int = 0): List<MillidaSkinItem> = withContext(Dispatchers.IO) {
        val memKey = "$kind:$offset"
        if (offset == 0) {
            cachedStoreSkins[memKey]?.let { if (it.isNotEmpty()) return@withContext it }
        }
        val diskKey = "skins_${kind}_${offset}_$limit"
        val cachedBody = if (offset == 0) readDiskJson(diskKey, SKINS_TTL_MS) else null
        runCatching {
            val url = "$MILLIDA_API_BASE/players/showcase/list?kind=${URLEncoder.encode(kind, "UTF-8")}&limit=$limit&offset=$offset"
            val body = cachedBody ?: httpGet(url)?.also {
                if (offset == 0) writeDiskJson(diskKey, it)
            } ?: readDiskJson(diskKey, 0L) ?: return@runCatching emptyList()
            val arr = parseArrayEnvelope(body)
            val label = when (kind.lowercase()) {
                "top" -> "Cubiq Top"
                "new" -> "Cubiq New"
                "random" -> "Cubiq Discover"
                else -> kind.uppercase()
            }
            val list = ArrayList<MillidaSkinItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").ifBlank { o.optString("nick") }
                if (name.isBlank()) continue
                val texId = o.optString("textureId").ifBlank { o.optString("texture_id") }
                val model = o.optString("model", "classic").lowercase()
                val views = o.optInt("views", 0)
                val encName = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
                val texUrl = if (texId.isNotBlank() && texId != "null") {
                    "https://textures.minecraft.net/texture/${URLEncoder.encode(texId, "UTF-8")}"
                } else {
                    "https://mc-heads.net/skin/$encName"
                }
                list += MillidaSkinItem(
                    id = "millida:$kind:$name:$texId",
                    name = name,
                    category = label,
                    nick = name,
                    textureUrl = texUrl,
                    headUrl = "https://mc-heads.net/avatar/$encName/96",
                    slim = model == "slim" || model == "alex",
                    views = views,
                )
            }
            if (offset == 0 && list.isNotEmpty()) {
                cachedStoreSkins[memKey] = list
            }
            list
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches both real Millida 3D animated capes + cosmetics catalog from api.millida.net/v2/cosmetics/catalog
     * with a 24h disk cache (avoids re-downloading the 1.75MB JSON on every app launch).
     */
    suspend fun fetchCatalog(): Pair<List<MillidaCapeItem>, List<MillidaCosmeticItem>> = withContext(Dispatchers.IO) {
        val cCapes = cachedCapes
        val cCosm = cachedCosmetics
        if (cCapes != null && cCosm != null) return@withContext cCapes to cCosm

        val diskKey = "millida_cosmetics_catalog"
        val body = readDiskJson(diskKey, CATALOG_TTL_MS)
            ?: httpGet("$MILLIDA_API_BASE/cosmetics/catalog")?.also { writeDiskJson(diskKey, it) }
            ?: readDiskJson(diskKey, 0L)
        if (body.isNullOrBlank()) return@withContext emptyList<MillidaCapeItem>() to emptyList()

        val capes = ArrayList<MillidaCapeItem>()
        val cosmetics = ArrayList<MillidaCosmeticItem>()
        val emotes = ArrayList<MillidaEmoteItem>()
        val arr = parseArrayEnvelope(body)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val rawName = o.optString("name").ifBlank { id }
            val name = toEnglishCosmeticName(rawName, id)
            val slot = o.optString("slot")
            val texture = o.optString("texture")
            val preview = o.optString("preview").ifBlank { texture }
            val rarity = o.optString("rarity", "COMMON")
            val animation = o.optString("animation")
            val free = o.optString("access") == "FREE"
            if (id.isBlank() || slot.isBlank()) continue

            if (slot == "CAPE") {
                if (texture.isNotBlank()) {
                    capes += MillidaCapeItem(
                        id = "millida_cape:$id",
                        name = name,
                        category = "Cubiq 3D Capes",
                        rarity = rarity,
                        textureUrl = texture,
                        assetPath = null,
                        previewUrl = preview,
                        animatedHint = animation.isNotBlank() && animation != "null",
                    )
                }
            } else if (slot == "EMOTE") {
                emotes += MillidaEmoteItem(
                    id = id,
                    name = name,
                    rarity = rarity,
                    previewUrl = preview.ifBlank { texture },
                    free = free,
                )
            } else {
                if (preview.isNotBlank() || texture.isNotBlank()) {
                    val masksObj = o.optJSONObject("masks")
                    val steveMask = masksObj?.optString("steve").orEmpty().takeIf { it != "null" }.orEmpty()
                    val alexMask = masksObj?.optString("alex").orEmpty().takeIf { it != "null" }.orEmpty()
                    cosmetics += MillidaCosmeticItem(
                        id = id,
                        name = name,
                        slot = slot,
                        category = classifySlot(slot),
                        rarity = rarity,
                        textureUrl = texture.ifBlank { preview },
                        previewUrl = preview.ifBlank { texture },
                        free = free,
                        steveMaskUrl = steveMask,
                        alexMaskUrl = alexMask,
                    )
                }
            }
        }
        // Put FREE items first so users immediately see free 3D capes, objects, and e-pets.
        val sortedCapes = capes.sortedByDescending { it.animatedHint }
        val sortedCosmetics = cosmetics.sortedByDescending { it.free }
        cachedCapes = sortedCapes
        cachedCosmetics = sortedCosmetics
        cachedEmotes = emotes
        sortedCapes to sortedCosmetics
    }

    @Volatile
    private var cachedEmotes: List<MillidaEmoteItem>? = null

    fun getCachedEmotes(): List<MillidaEmoteItem> = cachedEmotes.orEmpty()

    private fun classifySlot(slot: String): String = when (slot) {
        "HAT", "HEAD" -> "Hats & Hair"
        "FACE", "EARS" -> "Face & Ears"
        "WINGS", "BACK", "BANNER" -> "Wings & Back"
        "PET" -> "3D Pets"
        "FULL_BODY", "TOP", "PANTS", "SHOES", "ARMS", "SKIRT", "WAIST", "SHOULDERS", "SHOULDER", "ACCESSORY", "EFFECT" -> "Outer 3D Suit"
        else -> "Other"
    }

    @Volatile
    private var cachedCommunityCapes: List<MillidaCapeItem>? = null

    /**
     * Fetches live official Mojang capes from MineSkin v2 merged with bundled Minecon capes,
     * backed by disk cache so the Official list stays complete and fast.
     */
    suspend fun fetchOfficialCapes(): List<MillidaCapeItem> = withContext(Dispatchers.IO) {
        cachedOfficialCapes?.let { return@withContext it }
        val diskKey = "mineskin_official_capes"
        val body = readDiskJson(diskKey, CAPES_TTL_MS)
            ?: httpGet("https://api.mineskin.org/v2/capes")?.also { writeDiskJson(diskKey, it) }
            ?: readDiskJson(diskKey, 0L)
        if (body.isNullOrBlank()) return@withContext mojangCapes
        val byHash = LinkedHashMap<String, MillidaCapeItem>()
        for (cape in mojangCapes) {
            val h = cape.textureUrl?.substringAfterLast("/")?.lowercase().orEmpty()
            if (h.isNotBlank()) byHash[h] = cape
        }
        runCatching {
            val root = JSONObject(body)
            val arr = root.optJSONArray("capes") ?: return@runCatching
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val alias = o.optString("alias").ifBlank { continue }
                val hash = o.optString("hash").lowercase()
                val rawUrl = o.optString("url").ifBlank {
                    if (hash.isNotBlank()) "https://textures.minecraft.net/texture/$hash" else continue
                }
                val url = normalizeHttps(rawUrl)
                val key = hash.ifBlank { url.substringAfterLast("/").lowercase() }
                if (key !in byHash) {
                    val support = o.optString("support", "public").uppercase()
                    byHash[key] = MillidaCapeItem(
                        id = "off_ms:${key.take(12)}",
                        name = alias,
                        category = "Official",
                        rarity = if (support == "PUBLIC") "RARE" else if (support == "OWNER") "EPIC" else "LEGENDARY",
                        textureUrl = url,
                        assetPath = null,
                        previewUrl = null,
                    )
                }
            }
        }
        val merged = byHash.values.toList()
        if (merged.isNotEmpty()) cachedOfficialCapes = merged
        merged.ifEmpty { mojangCapes }
    }

    /**
     * Fetches community skins from MineSkin v2 (NovaSkin removed because its endpoint returns 403).
     */
    suspend fun fetchCommunitySkins(after: String? = null, size: Int = 24): Pair<List<MillidaSkinItem>, String?> =
        withContext(Dispatchers.IO) {
            val memKey = "${after.orEmpty()}:$size"
            if (after == null) {
                cachedCommunitySkinsPair[memKey]?.let { if (it.first.isNotEmpty()) return@withContext it }
            }
            val diskKey = "community_skins_first_$size"
            val suffix = if (after.isNullOrBlank()) "" else "&after=${URLEncoder.encode(after, "UTF-8")}"
            val body = (if (after == null) readDiskJson(diskKey, SKINS_TTL_MS) else null)
                ?: httpGet("https://api.mineskin.org/v2/skins?size=$size$suffix")?.also {
                    if (after == null) writeDiskJson(diskKey, it)
                }
                ?: (if (after == null) readDiskJson(diskKey, 0L) else null)
                ?: return@withContext emptyList<MillidaSkinItem>() to null
            runCatching {
                val root = JSONObject(body)
                val arr = root.optJSONArray("skins") ?: return@runCatching emptyList<MillidaSkinItem>() to null
                val nextAfter = root.optJSONObject("pagination")
                    ?.optJSONObject("next")
                    ?.optString("after")
                    ?.takeIf { it.isNotBlank() && it != "null" }
                val list = ArrayList<MillidaSkinItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uuid = o.optString("uuid").ifBlank { continue }
                    val shortId = o.optString("shortId").ifBlank { uuid.take(8) }
                    val tex = o.optString("texture").ifBlank { continue }
                    val rawName = o.optString("name").takeIf { it.isNotBlank() && it != "null" }
                        ?: "Community #$shortId"
                    val slim = o.optString("variant").equals("slim", ignoreCase = true)
                    val texUrl = "https://textures.minecraft.net/texture/$tex"
                    list += MillidaSkinItem(
                        id = "comm_ms:$uuid",
                        name = rawName,
                        category = "Community",
                        nick = shortId,
                        textureUrl = texUrl,
                        headUrl = texUrl,
                        slim = slim,
                    )
                }
                val pair = list to nextAfter
                if (after == null && list.isNotEmpty()) {
                    cachedCommunitySkinsPair[memKey] = pair
                }
                pair
            }.getOrElse { emptyList<MillidaSkinItem>() to null }
        }

    private val communityCapePlayers: List<String> = listOf(
        // Batch 1 (iconic creators & legends)
        "Notch", "Technoblade", "Grian", "MumboJumbo", "Ph1LzA", "CaptainSparklez", "Jeb_", "Dinnerbone",
        "DanTDM", "TommyInnit", "Tubbo", "Ranboo", "Purpled", "Fruitberries", "Dream", "Sapnap",
        "GeorgeNotFound", "Illumina", "Feinberg", "Couriway", "hannahxxrose", "Seapeekay", "Smajor1995", "Smallishbeans",
        // Batch 2 (Hermitcraft, builders, technical)
        "Etho", "BdoubleO100", "Docm77", "GoodTimesWithScar", "Geminitay", "PearlescentMoon", "ImpulseSV", "Tango",
        "Wisp", "Punz", "Krinios", "Xisuma", "Zedaph", "Keralis", "VintageBeef", "Cubfan135",
        "FalseSymmetry", "Iskall85", "RenDog", "JoeHills", "ZombieCleo", "Skizzleman", "Fwhip", "Shubble",
        // Batch 3 (PvP, Bedwars, speedrun & SMP)
        "ClownPierce", "Rekrap2", "Branzy", "Spoke", "Parrot", "Wemmbu", "JumperWho", "FlameFrags",
        "Marlowww", "ItzRealMe", "Minemanner", "TapL", "Wallibear", "Gamerboy80", "Astelic", "Bombies",
        "BedlessNoob", "Mydoeza", "Doogile", "K4yfour", "Silverr", "Dimeax", "Korbanoes", "Cxlvxn",
        // Batch 4 (Community & content creators)
        "Stampylonghead", "iBallisticSquid", "LDShadowLady", "Aphmau", "PrestonPlayz", "Unspeakable", "SSundee", "BajanCanadian",
        "JeromeASF", "Vikkstar123", "HBomb94", "Antfrost", "BadBoyHalo", "Skeppy", "Quackity", "KarlJacobs",
        "WilburSoot", "Ponk", "Puffy", "Foolish", "Sam", "Nihachu", "Fundy", "Eret",
    )

    private val capesDevProviders: List<Pair<String, String>> = listOf(
        "optifine" to "OptiFine",
        "minecraftcapes" to "MC Capes",
        "labymod" to "LabyMod",
        "tlauncher" to "TLauncher",
        "skinmc" to "SkinMC",
        "5zig" to "5zig",
        "cloaksplus" to "Cloaks+",
        "minecraft" to "Community",
    )

    val totalCommunityCapeBatches: Int
        get() = (communityCapePlayers.size + 23) / 24

    /**
     * Looks up ALL capes for ANY Minecraft player across 8 providers on capes.dev (3.69M+ capes indexed).
     */
    suspend fun lookupPlayerCapes(player: String): List<MillidaCapeItem> = withContext(Dispatchers.IO) {
        val clean = player.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val body = httpGet("https://api.capes.dev/load/${URLEncoder.encode(clean, "UTF-8")}")
            ?: return@withContext emptyList()
        parseCapesDevResponse(clean, body, ConcurrentHashMap.newKeySet())
    }

    /**
     * Fetches community capes from capes.dev in paginated batches of 24 players across all 8 providers,
     * backed by disk cache so reopening the Capes tab is instant.
     */
    suspend fun fetchCommunityCapes(batchIndex: Int = 0): List<MillidaCapeItem> = withContext(Dispatchers.IO) {
        if (batchIndex == 0) {
            cachedCommunityCapes?.let { if (it.isNotEmpty()) return@withContext it }
        }
        val start = batchIndex * 24
        if (start >= communityCapePlayers.size) return@withContext emptyList()
        val end = min(start + 24, communityCapePlayers.size)
        val players = communityCapePlayers.subList(start, end)
        val diskKey = "community_capes_batch_$batchIndex"
        readDiskJson(diskKey, CAPES_TTL_MS)?.let { raw ->
            val parsed = decodeCapeListJson(raw)
            if (parsed.isNotEmpty()) {
                if (batchIndex == 0) cachedCommunityCapes = parsed
                return@withContext parsed
            }
        }

        val seenHashes = ConcurrentHashMap.newKeySet<String>()
        val result = ArrayList<MillidaCapeItem>()
        val fetched = coroutineScope {
            players.map { player ->
                async(Dispatchers.IO) {
                    capesDevSemaphore.withPermit {
                        val body = httpGet("https://api.capes.dev/load/${URLEncoder.encode(player, "UTF-8")}")
                            ?: return@withPermit emptyList()
                        parseCapesDevResponse(player, body, seenHashes)
                    }
                }
            }.awaitAll()
        }
        fetched.forEach { result.addAll(it) }
        if (result.isNotEmpty()) {
            writeDiskJson(diskKey, encodeCapeListJson(result))
            if (batchIndex == 0) cachedCommunityCapes = result
        }
        result
    }

    private fun parseCapesDevResponse(
        player: String,
        body: String,
        seenHashes: MutableSet<String>,
    ): List<MillidaCapeItem> = runCatching {
        val root = JSONObject(body)
        val perPlayer = ArrayList<MillidaCapeItem>()
        for ((key, tag) in capesDevProviders) {
            val obj = root.optJSONObject(key) ?: continue
            if (!obj.optBoolean("exists", false)) continue
            val url = obj.optString("imageUrl").takeIf { it.startsWith("http") } ?: continue
            val imgHash = obj.optString("imageHash").ifBlank { url }
            if (!seenHashes.add(imgHash)) continue
            perPlayer += MillidaCapeItem(
                id = "comm_cape:${key}_${imgHash.take(12)}",
                name = "$player ($tag)",
                category = "Community Capes",
                rarity = tag.uppercase(),
                textureUrl = normalizeHttps(url),
                assetPath = null,
                previewUrl = null,
                animatedHint = obj.optBoolean("animated", false),
            )
        }
        perPlayer
    }.getOrDefault(emptyList())

    private fun encodeCapeListJson(list: List<MillidaCapeItem>): String {
        val arr = JSONArray()
        for (c in list) {
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("category", c.category)
                put("rarity", c.rarity)
                put("textureUrl", c.textureUrl.orEmpty())
                put("animatedHint", c.animatedHint)
            })
        }
        return arr.toString()
    }

    private fun decodeCapeListJson(raw: String): List<MillidaCapeItem> = runCatching {
        val arr = JSONArray(raw)
        val out = ArrayList<MillidaCapeItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("textureUrl").takeIf { it.startsWith("http") } ?: continue
            out += MillidaCapeItem(
                id = o.optString("id"),
                name = o.optString("name"),
                category = o.optString("category", "Community Capes"),
                rarity = o.optString("rarity", "COMMUNITY"),
                textureUrl = normalizeHttps(url),
                assetPath = null,
                previewUrl = null,
                animatedHint = o.optBoolean("animatedHint", false),
            )
        }
        out
    }.getOrDefault(emptyList())

    suspend fun loadMaskBitmaps(items: List<MillidaCosmeticItem>, slim: Boolean): List<Bitmap> = withContext(Dispatchers.IO) {
        val urls = items.mapNotNull { item ->
            val picked = if (slim) {
                item.alexMaskUrl.ifBlank { item.steveMaskUrl }
            } else {
                item.steveMaskUrl.ifBlank { item.alexMaskUrl }
            }
            picked.takeIf { it.isNotBlank() }
        }.distinct()
        urls.mapNotNull { loadBitmap(it) }
    }

    /**
     * Splits a vertical cape spritesheet (e.g., 64x512 or 64x1568 from Millida CDN) into animation frames.
     * Standard 64x32, 46x22 OptiFine, or 22x17 LabyMod static capes return a single-element list.
     */
    fun sliceCapeFrames(source: Bitmap): List<Bitmap> {
        val w = source.width
        val h = source.height
        if (w < 22 || h < 17) return emptyList()
        val frameHeight = capeFrameHeight(w, h)
        if (frameHeight <= 0 || h < frameHeight * 2) return listOf(source)
        val count = (h / frameHeight).coerceIn(1, 64)
        return List(count) { idx ->
            Bitmap.createBitmap(source, 0, idx * frameHeight, w, frameHeight)
        }
    }

    suspend fun loadBitmap(url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        val normalized = normalizeHttps(url)
        bitmapCache[normalized]?.let { return it }

        val deferred: CompletableDeferred<Bitmap?>
        val shouldFetch: Boolean
        inFlightMutex.withLock {
            bitmapCache[normalized]?.let { return it }
            val existing = inFlightBitmaps[normalized]
            if (existing != null) {
                deferred = existing
                shouldFetch = false
            } else {
                deferred = CompletableDeferred()
                inFlightBitmaps[normalized] = deferred
                shouldFetch = true
            }
        }
        if (!shouldFetch) return deferred.await()

        return try {
            val loaded = withContext(Dispatchers.IO) {
                val key = urlCacheKey(normalized)
                val diskFile = bitmapDiskDir?.let { File(it, "$key.png") }
                if (diskFile != null && diskFile.exists() && diskFile.length() > 32L) {
                    val decoded = runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
                    if (decoded != null) return@withContext decoded
                }
                downloadSemaphore.withPermit {
                    fetchBitmapRaw(normalized, diskFile)
                }
            }
            if (loaded != null) {
                bitmapCache[normalized] = loaded
            }
            deferred.complete(loaded)
            loaded
        } catch (t: Throwable) {
            deferred.complete(null)
            null
        } finally {
            inFlightMutex.withLock { inFlightBitmaps.remove(normalized) }
        }
    }

    suspend fun downloadBitmapToFile(url: String, destFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = loadBitmap(url) ?: return@runCatching false
            destFile.parentFile?.mkdirs()
            FileOutputStream(destFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Converts Russian / Cyrillic API catalog titles cleanly into natural English
     * using word translation and English item ID formatting.
     */
    private fun toEnglishCosmeticName(rawName: String, id: String): String {
        val hasCyrillic = rawName.any { it in '\u0400'..'\u04FF' }
        if (!hasCyrillic) return rawName

        // Prefer translating meaningful words or falling back cleanly to formatted item id
        val formattedId = id
            .substringAfterLast(':')
            .replace(Regex("[-_]+"), " ")
            .trim()
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { w -> w.replaceFirstChar { ch -> ch.uppercaseChar() } }
        if (formattedId.isNotBlank() && formattedId.none { it in '\u0400'..'\u04FF' }) {
            return formattedId
        }

        val dict = mapOf(
            "плащ" to "Cape", "новогодний" to "Holiday", "рождественский" to "Christmas",
            "санта" to "Santa", "крылья" to "Wings", "ангела" to "Angel", "демона" to "Demon",
            "дракона" to "Dragon", "кот" to "Cat", "котик" to "Kitty", "котёнок" to "Kitten",
            "шапка" to "Hat", "шляпа" to "Hat", "ушки" to "Ears", "очки" to "Glasses",
            "корона" to "Crown", "рюкзак" to "Backpack", "меч" to "Sword", "сердце" to "Heart",
            "снежный" to "Snow", "огонь" to "Flame", "лёд" to "Ice", "звезда" to "Star",
            "синий" to "Blue", "красный" to "Red", "золотой" to "Golden", "чёрный" to "Black",
            "белый" to "White", "питомец" to "Pet", "призрак" to "Ghost", "лиса" to "Fox",
        )
        val translated = rawName.lowercase().split(Regex("\\s+")).mapNotNull { tok ->
            dict[tok] ?: tok.takeIf { it.all { ch -> ch.code < 128 } }
        }.joinToString(" ").trim()
        return translated.ifBlank { "Cubiq Gear" }.replaceFirstChar { it.uppercaseChar() }
    }

    /**
     * Builds slot-accurate, outer-layer 3D geometric meshes & independent 3D companion pets.
     * Every box sits cleanly OUTSIDE the skin's base + overlay layers to prevent z-fighting or clipping.
     */
    suspend fun buildCosmetic3DBoxes(items: List<MillidaCosmeticItem>): List<CubiqCosmeticBox> = withContext(Dispatchers.IO) {
        val result = ArrayList<CubiqCosmeticBox>(items.size * 8)
        for (item in items) {
            val previewRaw = loadBitmap(item.previewUrl)?.let { cropFirstSquareFrame(it) }
            val texRaw = loadBitmap(item.textureUrl)?.let { cropFirstSquareFrame(it) }
            // Millida textureUrl files are raw UV atlases for Bedrock geometry.* models, not front sprites.
            // Prefer previewRaw for 3D hats/glasses/ears/wings/backpacks/pets so they render cleanly instead of garbled UV slices.
            val isCutoutSlot = item.slot in setOf("HAT", "HEAD", "EARS", "FACE", "WINGS", "BACK", "BANNER", "PET", "EFFECT")
            val primaryRaw = (if (isCutoutSlot) previewRaw ?: texRaw else texRaw ?: previewRaw) ?: continue

            val croppedSprite = cropOpaqueBounds(primaryRaw)
            val clothSource = if (isCutoutSlot) primaryRaw else (texRaw ?: primaryRaw)
            val clothFaces = buildTexSwatchFaces(clothSource)
            val isSkinSheet = !isCutoutSlot && texRaw != null && (
                (texRaw.width == 64 && (texRaw.height == 64 || texRaw.height == 32)) ||
                    (texRaw.width == 128 && (texRaw.height == 128 || texRaw.height == 64))
                ) && looksLikeSkinSheet(texRaw)

            fun emitExtrudedCutout(
                sprite: Bitmap,
                bone: Int,
                x0: Float,
                y0: Float,
                z0: Float,
                x1: Float,
                y1: Float,
                z1: Float,
                slices: Int = 4,
                bobAmplitude: Float = 0f,
                bobSpeed: Float = 0f,
                flapAmplitude: Float = 0f,
                flapSpeed: Float = 0f,
                flapSign: Float = 1f,
            ) {
                val safeCount = slices.coerceIn(2, 6)
                val edgeSprite = tintSpritePreservingAlpha(sprite, 0.74f)
                for (i in 0 until safeCount) {
                    val t0 = i.toFloat() / safeCount
                    val t1 = (i + 1).toFloat() / safeCount
                    val sz0 = z0 + (z1 - z0) * t0
                    val sz1 = z0 + (z1 - z0) * t1
                    val bmp = if (i == 0 || i == safeCount - 1) sprite else edgeSprite
                    result += CubiqCosmeticBox(
                        bone = bone,
                        x0 = x0,
                        y0 = y0,
                        z0 = sz0,
                        x1 = x1,
                        y1 = y1,
                        z1 = sz1,
                        faces = arrayOf(null, null, null, bmp, null, bmp),
                        bobAmplitude = bobAmplitude,
                        bobSpeed = bobSpeed,
                        flapAmplitude = flapAmplitude,
                        flapSpeed = flapSpeed,
                        flapSign = flapSign,
                        cullBackface = false,
                    )
                }
            }

            fun sliceSkinOrOverlay(uBase: Int, vBase: Int, uOv: Int, vOv: Int, bw: Int, bh: Int, bd: Int): Array<Bitmap?>? {
                if (!isSkinSheet || texRaw == null) return null
                val ov = sliceSkinUvFaces(texRaw, uOv, vOv, bw, bh, bd)
                if (ov.any { it != null }) return ov
                val base = sliceSkinUvFaces(texRaw, uBase, vBase, bw, bh, bd)
                return base.takeIf { f -> f.any { it != null } }
            }

            when (item.slot) {
                "HAT", "HEAD" -> {
                    val hatBoxFaces = sliceSkinOrOverlay(0, 0, 32, 0, 8, 8, 8)
                    if (hatBoxFaces != null) {
                        result += CubiqCosmeticBox(
                            bone = CubiqCosmeticBox.Bone.HEAD,
                            x0 = -4.6f, y0 = -0.35f, z0 = -4.6f,
                            x1 = 4.6f, y1 = 8.85f, z1 = 4.6f,
                            faces = hatBoxFaces,
                            cullBackface = false,
                        )
                    } else {
                        emitExtrudedCutout(
                            sprite = croppedSprite,
                            bone = CubiqCosmeticBox.Bone.HEAD,
                            x0 = -5.5f, y0 = 1.8f, z0 = -2.2f,
                            x1 = 5.5f, y1 = 13.8f, z1 = 2.2f,
                            slices = 5,
                        )
                    }
                }
                "EARS" -> {
                    val (leftHalf, rightHalf) = splitLeftRight(croppedSprite)
                    emitExtrudedCutout(
                        sprite = leftHalf,
                        bone = CubiqCosmeticBox.Bone.HEAD,
                        x0 = -6.8f, y0 = 6.8f, z0 = -1.0f,
                        x1 = -3.4f, y1 = 12.0f, z1 = 1.0f,
                        slices = 3,
                    )
                    emitExtrudedCutout(
                        sprite = rightHalf,
                        bone = CubiqCosmeticBox.Bone.HEAD,
                        x0 = 3.4f, y0 = 6.8f, z0 = -1.0f,
                        x1 = 6.8f, y1 = 12.0f, z1 = 1.0f,
                        slices = 3,
                    )
                }
                "FACE" -> {
                    val faceBoxFaces = sliceSkinOrOverlay(0, 0, 32, 0, 8, 8, 8)
                    if (faceBoxFaces != null) {
                        result += CubiqCosmeticBox(
                            bone = CubiqCosmeticBox.Bone.HEAD,
                            x0 = -4.45f, y0 = -0.25f, z0 = -4.45f,
                            x1 = 4.45f, y1 = 8.55f, z1 = 4.45f,
                            faces = faceBoxFaces,
                            cullBackface = false,
                        )
                    } else {
                        emitExtrudedCutout(
                            sprite = croppedSprite,
                            bone = CubiqCosmeticBox.Bone.HEAD,
                            x0 = -4.75f, y0 = 1.6f, z0 = 4.55f,
                            x1 = 4.75f, y1 = 6.8f, z1 = 5.25f,
                            slices = 3,
                        )
                    }
                }
                "WINGS" -> {
                    val (leftHalf, rightHalf) = splitLeftRight(croppedSprite)
                    emitExtrudedCutout(
                        sprite = leftHalf,
                        bone = CubiqCosmeticBox.Bone.BODY,
                        x0 = -13.2f, y0 = -11.2f, z0 = -4.8f,
                        x1 = -1.2f, y1 = 1.2f, z1 = -3.4f,
                        slices = 3,
                        flapAmplitude = 0.28f,
                        flapSpeed = 3.4f,
                        flapSign = -1f,
                    )
                    emitExtrudedCutout(
                        sprite = rightHalf,
                        bone = CubiqCosmeticBox.Bone.BODY,
                        x0 = 1.2f, y0 = -11.2f, z0 = -4.8f,
                        x1 = 13.2f, y1 = 1.2f, z1 = -3.4f,
                        slices = 3,
                        flapAmplitude = 0.28f,
                        flapSpeed = 3.4f,
                        flapSign = 1f,
                    )
                }
                "BACK", "BANNER" -> {
                    // Alpha-preserving extruded 3D backpack / banner / back gear
                    emitExtrudedCutout(
                        sprite = croppedSprite,
                        bone = CubiqCosmeticBox.Bone.BODY,
                        x0 = -4.6f, y0 = -11.4f, z0 = -5.4f,
                        x1 = 4.6f, y1 = 1.8f, z1 = -2.5f,
                        slices = 4,
                    )
                }
                "EFFECT" -> {
                    emitExtrudedCutout(
                        sprite = croppedSprite,
                        bone = CubiqCosmeticBox.Bone.PET_ORBIT,
                        x0 = -3.8f, y0 = -3.8f, z0 = -1.2f,
                        x1 = 3.8f, y1 = 3.8f, z1 = 1.2f,
                        slices = 3,
                        bobAmplitude = 1.4f,
                        bobSpeed = 2.2f,
                    )
                }
                "TOP" -> {
                    val torsoFaces = sliceSkinOrOverlay(16, 16, 16, 32, 8, 12, 4) ?: clothFaces
                    val rArmFaces = sliceSkinOrOverlay(40, 16, 40, 32, 4, 12, 4) ?: clothFaces
                    val lArmFaces = sliceSkinOrOverlay(32, 48, 48, 48, 4, 12, 4) ?: rArmFaces
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.BODY, -4.6f, -12.2f, -2.6f, 4.6f, 0.35f, 2.6f, torsoFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.RIGHT_ARM, -3.55f, -10.25f, -2.55f, 1.55f, 2.35f, 2.55f, rArmFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.LEFT_ARM, -1.55f, -10.25f, -2.55f, 3.55f, 2.35f, 2.55f, lArmFaces, cullBackface = false)
                }
                "PANTS", "SKIRT", "WAIST" -> {
                    val rLegFaces = sliceSkinOrOverlay(0, 16, 0, 32, 4, 12, 4) ?: clothFaces
                    val lLegFaces = sliceSkinOrOverlay(16, 48, 0, 48, 4, 12, 4) ?: rLegFaces
                    if (item.slot == "SKIRT" || item.slot == "WAIST") {
                        val waistFaces = sliceSkinOrOverlay(16, 16, 16, 32, 8, 12, 4) ?: clothFaces
                        result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.BODY, -4.85f, -12.8f, -2.85f, 4.85f, -8.8f, 2.85f, waistFaces, cullBackface = false)
                    }
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.RIGHT_LEG, -2.55f, -11.8f, -2.55f, 2.55f, 0.3f, 2.55f, rLegFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.LEFT_LEG, -2.55f, -11.8f, -2.55f, 2.55f, 0.3f, 2.55f, lLegFaces, cullBackface = false)
                }
                "SHOES" -> {
                    val rShoeFaces = sliceSkinOrOverlay(0, 16, 0, 32, 4, 12, 4) ?: clothFaces
                    val lShoeFaces = sliceSkinOrOverlay(16, 48, 0, 48, 4, 12, 4) ?: rShoeFaces
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.RIGHT_LEG, -2.7f, -12.4f, -2.85f, 2.7f, -7.8f, 3.05f, rShoeFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.LEFT_LEG, -2.7f, -12.4f, -2.85f, 2.7f, -7.8f, 3.05f, lShoeFaces, cullBackface = false)
                }
                "FULL_BODY" -> {
                    val bodyFaces = sliceSkinOrOverlay(16, 16, 16, 32, 8, 12, 4) ?: clothFaces
                    val headFaces = sliceSkinOrOverlay(0, 0, 32, 0, 8, 8, 8) ?: clothFaces
                    val rArmFaces = sliceSkinOrOverlay(40, 16, 40, 32, 4, 12, 4) ?: clothFaces
                    val lArmFaces = sliceSkinOrOverlay(32, 48, 48, 48, 4, 12, 4) ?: rArmFaces
                    val rLegFaces = sliceSkinOrOverlay(0, 16, 0, 32, 4, 12, 4) ?: clothFaces
                    val lLegFaces = sliceSkinOrOverlay(16, 48, 0, 48, 4, 12, 4) ?: rLegFaces
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.BODY, -4.65f, -12.2f, -2.65f, 4.65f, 0.35f, 2.65f, bodyFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.HEAD, -4.65f, -0.25f, -4.65f, 4.65f, 8.65f, 4.65f, headFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.RIGHT_ARM, -3.55f, -10.25f, -2.55f, 1.55f, 2.35f, 2.55f, rArmFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.LEFT_ARM, -1.55f, -10.25f, -2.55f, 3.55f, 2.35f, 2.55f, lArmFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.RIGHT_LEG, -2.55f, -12.2f, -2.55f, 2.55f, 0.3f, 2.55f, rLegFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.LEFT_LEG, -2.55f, -12.2f, -2.55f, 2.55f, 0.3f, 2.55f, lLegFaces, cullBackface = false)
                }
                "ARMS", "SHOULDERS", "SHOULDER", "ACCESSORY" -> {
                    val rArmFaces = sliceSkinOrOverlay(40, 16, 40, 32, 4, 12, 4) ?: clothFaces
                    val lArmFaces = sliceSkinOrOverlay(32, 48, 48, 48, 4, 12, 4) ?: rArmFaces
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.RIGHT_ARM, -3.6f, -10.15f, -2.6f, 1.6f, 2.4f, 2.6f, rArmFaces, cullBackface = false)
                    result += CubiqCosmeticBox(CubiqCosmeticBox.Bone.LEFT_ARM, -1.6f, -10.15f, -2.6f, 3.6f, 2.4f, 2.6f, lArmFaces, cullBackface = false)
                }
                "PET" -> {
                    // Clean 5-slice alpha-preserving 3D voxel companion floating beside the player's hip
                    emitExtrudedCutout(
                        sprite = croppedSprite,
                        bone = CubiqCosmeticBox.Bone.PET_COMPANION,
                        x0 = -4.2f, y0 = -4.2f, z0 = -1.6f,
                        x1 = 4.2f, y1 = 4.2f, z1 = 1.6f,
                        slices = 5,
                        bobAmplitude = 1.15f,
                        bobSpeed = 2.4f,
                    )
                }
            }
        }
        result
    }

    private fun tintSpritePreservingAlpha(sprite: Bitmap, factor: Float): Bitmap {
        val w = sprite.width
        val h = sprite.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        sprite.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            if (a > 12) {
                val r = (((px ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
                val g = (((px ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
                val b = ((px and 0xFF) * factor).toInt().coerceIn(0, 255)
                pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            } else {
                pixels[i] = 0
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Extracts clean orthogonal 8x8 pixel-art swatches directly from the cosmetic's native texture atlas
     * (never stretching isometric preview thumbnails onto 3D suit limbs).
     */
    private fun buildTexSwatchFaces(texSource: Bitmap): Array<Bitmap?> {
        val safe = if (texSource.config == Bitmap.Config.HARDWARE) {
            texSource.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            texSource
        }
        val w = safe.width
        val h = safe.height
        val swatch = if (w >= 16 && h >= 16) {
            val cell = 8
            val cols = (w / cell).coerceAtLeast(1)
            val rows = (h / cell).coerceAtLeast(1)
            var bestX = 0
            var bestY = 0
            var bestScore = -1
            for (ry in 0 until rows) {
                for (rx in 0 until cols) {
                    val sx = rx * cell
                    val sy = ry * cell
                    val block = IntArray(cell * cell)
                    safe.getPixels(block, 0, cell, sx, sy, cell, cell)
                    val opaqueCount = block.count { (it ushr 24) > 160 }
                    if (opaqueCount > bestScore) {
                        bestScore = opaqueCount
                        bestX = sx
                        bestY = sy
                    }
                }
            }
            if (bestScore >= cell * cell / 2) {
                Bitmap.createBitmap(safe, bestX, bestY, cell, cell)
            } else {
                solidToneBitmap(safe, darken = 0.96f)
            }
        } else {
            solidToneBitmap(safe, darken = 0.96f)
        }
        val top = tintSpritePreservingAlpha(swatch, 1.06f)
        val side = tintSpritePreservingAlpha(swatch, 0.86f)
        val bottom = tintSpritePreservingAlpha(swatch, 0.72f)
        return arrayOf(top, bottom, side, swatch, side, side)
    }

    private fun sliceNormalizedRegion(src: Bitmap, x0f: Float, y0f: Float, x1f: Float, y1f: Float): Bitmap {
        val x0 = (src.width * x0f).toInt().coerceIn(0, (src.width - 1).coerceAtLeast(0))
        val y0 = (src.height * y0f).toInt().coerceIn(0, (src.height - 1).coerceAtLeast(0))
        val x1 = (src.width * x1f).toInt().coerceIn(x0 + 1, src.width.coerceAtLeast(1))
        val y1 = (src.height * y1f).toInt().coerceIn(y0 + 1, src.height.coerceAtLeast(1))
        return runCatching { Bitmap.createBitmap(src, x0, y0, (x1 - x0).coerceAtLeast(1), (y1 - y0).coerceAtLeast(1)) }.getOrDefault(src)
    }

    private fun solidToneBitmap(sprite: Bitmap, darken: Float = 0.88f): Bitmap {
        val w = sprite.width
        val h = sprite.height
        val pixels = IntArray(w * h)
        sprite.getPixels(pixels, 0, w, 0, 0, w, h)
        var r = 0L; var g = 0L; var b = 0L; var cnt = 0L
        for (px in pixels) {
            if ((px ushr 24) > 80) {
                r += (px shr 16) and 0xFF
                g += (px shr 8) and 0xFF
                b += px and 0xFF
                cnt++
            }
        }
        val argb = if (cnt > 0) {
            val dr = ((r / cnt) * darken).toInt().coerceIn(0, 255)
            val dg = ((g / cnt) * darken).toInt().coerceIn(0, 255)
            val db = ((b / cnt) * darken).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (dr shl 16) or (dg shl 8) or db
        } else {
            0x00000000
        }
        return Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(argb) }
    }

    private fun buildArmorFaces(region: Bitmap): Array<Bitmap?> {
        val top = solidToneBitmap(region, darken = 1.06f)
        val side = solidToneBitmap(region, darken = 0.82f)
        val bottom = solidToneBitmap(region, darken = 0.65f)
        return arrayOf(top, bottom, side, region, side, region)
    }

    private fun cropFirstSquareFrame(bmp: Bitmap): Bitmap {
        val safe = if (bmp.config == Bitmap.Config.HARDWARE) bmp.copy(Bitmap.Config.ARGB_8888, false) else bmp
        return if (safe.height > safe.width * 2) {
            Bitmap.createBitmap(safe, 0, 0, safe.width, safe.width.coerceAtMost(safe.height))
        } else {
            safe
        }
    }

    private fun cropOpaqueBounds(bmp: Bitmap): Bitmap {
        val safe = if (bmp.config == Bitmap.Config.HARDWARE) bmp.copy(Bitmap.Config.ARGB_8888, false) else bmp
        val w = safe.width
        val h = safe.height
        if (w <= 2 || h <= 2) return safe
        val pixels = IntArray(w * h)
        safe.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                if ((pixels[rowOff + x] ushr 24) > 20) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return safe
        val cw = (maxX - minX + 1).coerceAtLeast(1)
        val ch = (maxY - minY + 1).coerceAtLeast(1)
        return runCatching { Bitmap.createBitmap(safe, minX, minY, cw, ch) }.getOrDefault(safe)
    }

    private fun splitLeftRight(bmp: Bitmap): Pair<Bitmap, Bitmap> {
        val hw = (bmp.width / 2).coerceAtLeast(1)
        val left = runCatching { Bitmap.createBitmap(bmp, 0, 0, hw, bmp.height) }.getOrDefault(bmp)
        val right = runCatching { Bitmap.createBitmap(bmp, (bmp.width - hw).coerceAtLeast(0), 0, hw, bmp.height) }.getOrDefault(bmp)
        return cropOpaqueBounds(left) to cropOpaqueBounds(right)
    }

    private fun buildThinPanelFaces(sprite: Bitmap): Array<Bitmap?> {
        val edge = dominantEdgeBitmap(sprite)
        return arrayOf(edge, edge, edge, sprite, edge, sprite)
    }

    private fun buildSpriteFaces(sprite: Bitmap): Array<Bitmap?> = arrayOf(sprite, sprite, sprite, sprite, sprite, sprite)

    private fun dominantEdgeBitmap(sprite: Bitmap): Bitmap {
        val w = sprite.width
        val h = sprite.height
        val pixels = IntArray(w * h)
        sprite.getPixels(pixels, 0, w, 0, 0, w, h)
        var r = 0L; var g = 0L; var b = 0L; var cnt = 0L
        for (px in pixels) {
            if ((px ushr 24) > 80) {
                r += (px shr 16) and 0xFF
                g += (px shr 8) and 0xFF
                b += px and 0xFF
                cnt++
            }
        }
        val argb = if (cnt > 0) {
            val dr = ((r / cnt) * 0.72f).toInt().coerceIn(0, 255)
            val dg = ((g / cnt) * 0.72f).toInt().coerceIn(0, 255)
            val db = ((b / cnt) * 0.72f).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (dr shl 16) or (dg shl 8) or db
        } else {
            0x00000000
        }
        return Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(argb) }
    }

    private fun sliceSkinUvFaces(tex: Bitmap, u: Int, v: Int, bw: Int, bh: Int, bd: Int): Array<Bitmap?> {
        val unit = (tex.width / 64).coerceAtLeast(1)
        val safe = if (tex.config == Bitmap.Config.HARDWARE) tex.copy(Bitmap.Config.ARGB_8888, false) else tex
        fun region(rx: Int, ry: Int, rw: Int, rh: Int): Bitmap? =
            safeCrop(safe, rx * unit, ry * unit, rw * unit, rh * unit)
        val front = region(u + bd, v + bd, bw, bh)
        val back = region(u + bd + bw + bd, v + bd, bw, bh) ?: front
        val right = region(u, v + bd, bd, bh) ?: front
        val left = region(u + bd + bw, v + bd, bd, bh) ?: front
        val top = region(u + bd, v, bw, bd) ?: front
        val bottom = region(u + bd + bw, v, bw, bd) ?: top
        return arrayOf(top, bottom, right, front, left, back)
    }

    private fun safeCrop(src: Bitmap, x: Int, y: Int, w: Int, h: Int): Bitmap? {
        val cx = x.coerceIn(0, (src.width - 1).coerceAtLeast(0))
        val cy = y.coerceIn(0, (src.height - 1).coerceAtLeast(0))
        val cw = w.coerceIn(1, (src.width - cx).coerceAtLeast(1))
        val ch = h.coerceIn(1, (src.height - cy).coerceAtLeast(1))
        val sub = runCatching { Bitmap.createBitmap(src, cx, cy, cw, ch) }.getOrNull() ?: return null
        val pixels = IntArray(cw * ch)
        sub.getPixels(pixels, 0, cw, 0, 0, cw, ch)
        return if (pixels.any { (it ushr 24) > 20 }) sub else null
    }

    suspend fun saveGuestSkin(context: Context, textureUrl: String, slim: Boolean): Bitmap? = withContext(Dispatchers.IO) {
        val bmp = loadBitmap(textureUrl)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_GUEST_SKIN_URL, textureUrl)
            .putBoolean(KEY_GUEST_SKIN_SLIM, slim)
            .apply()
        CubiqStageWardrobeState.guestSkinBitmap = bmp
        CubiqStageWardrobeState.guestSlim = slim
        CubiqStageWardrobeState.notifyChanged()
        bmp
    }

    suspend fun saveAndRestoreWardrobe(
        context: Context,
        animatedCape: MillidaCapeItem?,
        cosmetics: List<MillidaCosmeticItem>,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        for (c in cosmetics) {
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("slot", c.slot)
                put("category", c.category)
                put("rarity", c.rarity)
                put("textureUrl", c.textureUrl)
                put("previewUrl", c.previewUrl)
                put("free", c.free)
                put("steveMaskUrl", c.steveMaskUrl)
                put("alexMaskUrl", c.alexMaskUrl)
            })
        }
        prefs.edit()
            .putString(KEY_ANIM_CAPE_ID, animatedCape?.id.orEmpty())
            .putString(KEY_ANIM_CAPE_URL, animatedCape?.textureUrl.orEmpty())
            .putString(KEY_COSMETICS_JSON, arr.toString())
            .apply()

        CubiqStageWardrobeState.activeAnimatedCapeId = animatedCape?.id
        CubiqStageWardrobeState.equippedCosmeticIds = cosmetics.map { it.id }.toSet()
        CubiqStageWardrobeState.animatedCapeFrames = animatedCape?.textureUrl?.let { url ->
            loadBitmap(url)?.let { sliceCapeFrames(it) }
        } ?: animatedCape?.assetPath?.let { asset ->
            runCatching { context.assets.open(asset).use { BitmapFactory.decodeStream(it) } }.getOrNull()?.let { sliceCapeFrames(it) }
        }
        CubiqStageWardrobeState.guestCapeBitmap = CubiqStageWardrobeState.animatedCapeFrames?.firstOrNull()
        CubiqStageWardrobeState.activeMaskBitmaps = loadMaskBitmaps(cosmetics, CubiqStageWardrobeState.guestSlim)
        CubiqStageWardrobeState.activeCosmeticBoxes = buildCosmetic3DBoxes(cosmetics)
        CubiqStageWardrobeState.notifyChanged()
    }

    suspend fun restoreSavedWardrobe(context: Context) {
        init(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val capeId = prefs.getString(KEY_ANIM_CAPE_ID, "").orEmpty()
        val capeUrl = prefs.getString(KEY_ANIM_CAPE_URL, "").orEmpty()
        val guestUrl = prefs.getString(KEY_GUEST_SKIN_URL, "").orEmpty()
        val guestSlim = prefs.getBoolean(KEY_GUEST_SKIN_SLIM, false)
        val cosmRaw = prefs.getString(KEY_COSMETICS_JSON, "").orEmpty()
        val items = ArrayList<MillidaCosmeticItem>()
        if (cosmRaw.isNotBlank()) {
            runCatching {
                val arr = JSONArray(cosmRaw)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    items += MillidaCosmeticItem(
                        id = o.optString("id"),
                        name = toEnglishCosmeticName(o.optString("name"), o.optString("id")),
                        slot = o.optString("slot"),
                        category = o.optString("category"),
                        rarity = o.optString("rarity"),
                        textureUrl = o.optString("textureUrl"),
                        previewUrl = o.optString("previewUrl"),
                        free = o.optBoolean("free", false),
                        steveMaskUrl = o.optString("steveMaskUrl"),
                        alexMaskUrl = o.optString("alexMaskUrl"),
                    )
                }
            }
        }
        CubiqStageWardrobeState.activeAnimatedCapeId = capeId.takeIf { it.isNotBlank() }
        CubiqStageWardrobeState.equippedCosmeticIds = items.map { it.id }.toSet()
        if (guestUrl.isNotBlank()) {
            CubiqStageWardrobeState.guestSkinBitmap = loadBitmap(guestUrl)
            CubiqStageWardrobeState.guestSlim = guestSlim
        }
        if (capeUrl.isNotBlank()) {
            CubiqStageWardrobeState.animatedCapeFrames = loadBitmap(capeUrl)?.let { sliceCapeFrames(it) }
            CubiqStageWardrobeState.guestCapeBitmap = CubiqStageWardrobeState.animatedCapeFrames?.firstOrNull()
        }
        if (items.isNotEmpty()) {
            CubiqStageWardrobeState.activeMaskBitmaps = loadMaskBitmaps(items, guestSlim)
            CubiqStageWardrobeState.activeCosmeticBoxes = buildCosmetic3DBoxes(items)
        }
        CubiqStageWardrobeState.notifyChanged()
    }

    private fun parseArrayEnvelope(body: String): JSONArray {
        val trimmed = body.trimStart()
        if (trimmed.startsWith("[")) return JSONArray(trimmed)
        val root = JSONObject(trimmed)
        return root.optJSONArray("items")
            ?: root.optJSONArray("value")
            ?: root.optJSONArray("players")
            ?: root.optJSONArray("data")
            ?: JSONArray()
    }

    private fun looksLikeSkinSheet(bmp: Bitmap): Boolean {
        val safe = if (bmp.config == Bitmap.Config.HARDWARE) bmp.copy(Bitmap.Config.ARGB_8888, false) else bmp
        val unit = (safe.width / 64).coerceAtLeast(1)
        val x0 = (20 * unit).coerceIn(0, safe.width - 1)
        val y0 = (20 * unit).coerceIn(0, safe.height - 1)
        val cw = (8 * unit).coerceIn(1, safe.width - x0)
        val ch = (12 * unit).coerceIn(1, safe.height - y0)
        val pixels = IntArray(cw * ch)
        safe.getPixels(pixels, 0, cw, x0, y0, cw, ch)
        val opaque = pixels.count { (it ushr 24) > 160 }
        return opaque >= (pixels.size * 0.7f)
    }

    private fun httpGet(urlString: String): String? {
        val candidates = buildFallbackUrls(urlString)
        for (candidate in candidates) {
            val body = runCatching {
                val req = Request.Builder()
                    .url(candidate)
                    .header("User-Agent", "CubiqLauncher/1.2.1")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    resp.body.string()
                }
            }.getOrNull()
            if (!body.isNullOrBlank()) return body
        }
        return null
    }

    private fun fetchBitmapRaw(url: String, diskFile: File? = null): Bitmap? {
        val candidates = buildFallbackUrls(url)
        for (candidate in candidates) {
            val bytes = runCatching {
                val req = Request.Builder()
                    .url(candidate)
                    .header("User-Agent", "CubiqLauncher/1.2.1")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    resp.body.bytes()
                }
            }.getOrNull() ?: continue
            val bmp = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
            if (bmp != null) {
                if (diskFile != null) {
                    runCatching {
                        diskFile.parentFile?.mkdirs()
                        diskFile.writeBytes(bytes)
                    }
                }
                return bmp
            }
        }
        return null
    }

    private fun buildFallbackUrls(url: String): List<String> {
        val out = ArrayList<String>(3)
        out += url
        if (url.contains("cdn.millida.trade")) {
            out += url.replace("cdn.millida.trade", "cdn.millida.net")
        } else if (url.contains("cdn.millida.net")) {
            out += url.replace("cdn.millida.net", "cdn.millida.trade")
        } else if (url.contains("api.millida.net/v2/heads/texture/")) {
            val hash = url.substringAfter("api.millida.net/v2/heads/texture/").substringBefore('?')
            if (hash.isNotBlank()) out += "https://textures.minecraft.net/texture/$hash"
        } else if (url.contains("api.millida.net/v2/heads/skin/")) {
            val nick = url.substringAfter("api.millida.net/v2/heads/skin/").substringBefore('?')
            if (nick.isNotBlank()) {
                out += "https://mc-heads.net/skin/$nick"
                out += "https://minotar.net/skin/$nick"
            }
        } else if (url.contains("api.millida.net/v2/heads/avatar/")) {
            val nick = url.substringAfter("api.millida.net/v2/heads/avatar/").substringBefore('?')
            if (nick.isNotBlank()) {
                out += "https://mc-heads.net/avatar/$nick/96"
                out += "https://minotar.net/helm/$nick/96.png"
            }
        }
        return out
    }

    private fun mojangSkin(id: String, name: String, hash: String, slim: Boolean): MillidaSkinItem =
        MillidaSkinItem(
            id = id,
            name = name,
            category = "Official",
            nick = name,
            textureUrl = "https://textures.minecraft.net/texture/$hash",
            headUrl = "https://minotar.net/helm/MHF_${name}/64.png",
            slim = slim,
        )
}
