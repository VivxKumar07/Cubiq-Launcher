/*
 * Cubiq Launcher
 * Minecraft Skins, Capes & Cubiq 3D Cosmetics Wardrobe
 */

package com.movtery.zalithlauncher.ui.screens.content.minecraft

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.ui.components.Cubiq3DSkinStage
import com.movtery.zalithlauncher.ui.components.MinecraftButton
import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle
import com.movtery.zalithlauncher.ui.components.ShimmerBox
import com.movtery.zalithlauncher.ui.components.SkinPose
import com.movtery.zalithlauncher.ui.screens.content.CubiqStageWardrobeState
import com.movtery.zalithlauncher.ui.sound.CubiqUiAudio
import com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.io.FileUtils
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private object CubiqSkinsNavStore {
    var selectedTab by mutableIntStateOf(0)
    var skinClassification by mutableStateOf("top")
    var capeClassification by mutableStateOf("all")
    var cosmeticCategory by mutableStateOf("All")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MinecraftSkinsScreen(
    account: Account?,
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customState = CubiqCustomizationManager.state
    val customColors = remember(customState.themePackId, customState.accentId, customState.customAccentHex) {
        customState.resolveColors()
    }
    val refreshWardrobe by AccountsManager.refreshWardrobe.collectAsStateWithLifecycle()

    // 0 = Skins, 1 = Cubiq Capes, 2 = 3D Cosmetics & Pets
    var selectedTab by remember { mutableIntStateOf(CubiqSkinsNavStore.selectedTab) }
    var skinClassification by remember { mutableStateOf(CubiqSkinsNavStore.skinClassification) }
    var capeClassification by remember { mutableStateOf(CubiqSkinsNavStore.capeClassification) }
    var cosmeticCategory by remember { mutableStateOf(CubiqSkinsNavStore.cosmeticCategory) }
    LaunchedEffect(selectedTab, skinClassification, capeClassification, cosmeticCategory) {
        CubiqSkinsNavStore.selectedTab = selectedTab
        CubiqSkinsNavStore.skinClassification = skinClassification
        CubiqSkinsNavStore.capeClassification = capeClassification
        CubiqSkinsNavStore.cosmeticCategory = cosmeticCategory
    }

    var isSlimModel by remember { mutableStateOf(account?.skinModelType == SkinModelType.ALEX) }
    var searchUsername by remember { mutableStateOf("") }
    var capeSearchQuery by remember { mutableStateOf("") }
    var isSearchingCapes by remember { mutableStateOf(false) }
    var lookedUpCapes by remember { mutableStateOf<List<MillidaCapeItem>>(emptyList()) }
    var previewSkinOverride by remember { mutableStateOf<MillidaSkinItem?>(null) }
    var previewPose by remember { mutableStateOf(SkinPose.DANCE) }
    var capeFlutterOn by remember { mutableStateOf(true) }

    // Seed instantly from in-memory cache so reopening the tab has zero wait
    var topSkins by remember { mutableStateOf<List<MillidaSkinItem>>(MillidaWardrobeCatalog.getCachedStoreSkins("top").orEmpty()) }
    var newSkins by remember { mutableStateOf<List<MillidaSkinItem>>(MillidaWardrobeCatalog.getCachedStoreSkins("new").orEmpty()) }
    var randomSkins by remember { mutableStateOf<List<MillidaSkinItem>>(MillidaWardrobeCatalog.getCachedStoreSkins("random").orEmpty()) }
    var communitySkins by remember { mutableStateOf<List<MillidaSkinItem>>(emptyList()) }
    var communityAfterCursor by remember { mutableStateOf<String?>(null) }
    var officialCapes by remember { mutableStateOf<List<MillidaCapeItem>>(MillidaWardrobeCatalog.getCachedOfficialCapes()) }
    var millidaCapes by remember { mutableStateOf<List<MillidaCapeItem>>(MillidaWardrobeCatalog.getCachedMillidaCapes().orEmpty()) }
    var communityCapes by remember { mutableStateOf<List<MillidaCapeItem>>(MillidaWardrobeCatalog.getCachedCommunityCapes().orEmpty()) }
    var communityCapeNextBatch by remember { mutableIntStateOf(if (MillidaWardrobeCatalog.getCachedCommunityCapes().isNullOrEmpty()) 0 else 1) }
    var isLoadingMoreCapes by remember { mutableStateOf(false) }
    var millidaCosmetics by remember { mutableStateOf<List<MillidaCosmeticItem>>(emptyList()) }
    var isLoadingSkins by remember { mutableStateOf(topSkins.isEmpty()) }
    var isLoadingCatalog by remember { mutableStateOf(millidaCapes.isEmpty()) }
    var isLoadingCommunityCapes by remember { mutableStateOf(communityCapes.isEmpty()) }
    var isLoadingMoreSkins by remember { mutableStateOf(false) }
    var hasMoreTop by remember { mutableStateOf(true) }
    var hasMoreNew by remember { mutableStateOf(true) }
    var equippedCosmeticsMap by remember { mutableStateOf<Map<String, MillidaCosmeticItem>>(emptyMap()) }

    LaunchedEffect(Unit) {
        MillidaWardrobeCatalog.init(context)

        // Load top skins independently so they appear immediately without waiting on the 1.75MB catalog
        launch {
            if (topSkins.isEmpty()) isLoadingSkins = true
            val fetched = MillidaWardrobeCatalog.fetchStoreSkins("top", limit = 36, offset = 0).distinctBy { it.id }
            if (fetched.isNotEmpty()) {
                topSkins = fetched
                hasMoreTop = fetched.size >= 24
            }
            isLoadingSkins = false
        }

        // Load live official Mojang capes (24+ from MineSkin v2 merged with Minecon capes)
        launch {
            officialCapes = MillidaWardrobeCatalog.fetchOfficialCapes()
        }

        // Load Millida 3D capes + cosmetics catalog (disk-cached for 24h)
        launch {
            if (millidaCapes.isEmpty()) isLoadingCatalog = true
            val (capes, cosmetics) = MillidaWardrobeCatalog.fetchCatalog()
            millidaCapes = capes
            millidaCosmetics = cosmetics
            if (CubiqStageWardrobeState.equippedCosmeticIds.isNotEmpty()) {
                equippedCosmeticsMap = cosmetics
                    .filter { it.id in CubiqStageWardrobeState.equippedCosmeticIds }
                    .associateBy { it.slot }
            }
            isLoadingCatalog = false
        }

        // Load secondary skin tabs & community archives in parallel without blocking primary view
        launch {
            newSkins = MillidaWardrobeCatalog.fetchStoreSkins("new", limit = 36, offset = 0)
                .distinctBy { it.id }
                .also { hasMoreNew = it.size >= 24 }
        }
        launch {
            randomSkins = MillidaWardrobeCatalog.fetchStoreSkins("random", limit = 36, offset = 0)
                .distinctBy { it.id }
        }
        launch {
            val (cSkins, nextCursor) = MillidaWardrobeCatalog.fetchCommunitySkins(size = 24)
            communitySkins = cSkins.distinctBy { it.id }
            communityAfterCursor = nextCursor
        }
        launch {
            if (communityCapes.isEmpty()) isLoadingCommunityCapes = true
            val batch0 = MillidaWardrobeCatalog.fetchCommunityCapes(batchIndex = 0)
            if (batch0.isNotEmpty()) {
                communityCapes = batch0
                communityCapeNextBatch = 1
            }
            isLoadingCommunityCapes = false
        }
    }

    fun loadMoreCommunityCapes() {
        if (isLoadingMoreCapes || communityCapeNextBatch >= MillidaWardrobeCatalog.totalCommunityCapeBatches) return
        isLoadingMoreCapes = true
        scope.launch {
            val next = MillidaWardrobeCatalog.fetchCommunityCapes(batchIndex = communityCapeNextBatch)
            val existingIds = communityCapes.mapTo(HashSet()) { it.id }
            communityCapes = communityCapes + next.filter { it.id !in existingIds }
            communityCapeNextBatch++
            isLoadingMoreCapes = false
        }
    }

    fun searchCapesForPlayer(player: String) {
        val clean = player.trim()
        if (clean.isBlank() || isSearchingCapes) return
        isSearchingCapes = true
        scope.launch {
            val found = MillidaWardrobeCatalog.lookupPlayerCapes(clean)
            if (found.isEmpty()) {
                Toast.makeText(context, "No capes found for $clean", Toast.LENGTH_SHORT).show()
            } else {
                val existingIds = lookedUpCapes.mapTo(HashSet()) { it.id }
                lookedUpCapes = found + lookedUpCapes.filter { it.id !in existingIds }
                Toast.makeText(context, "Found ${found.size} cape(s) for $clean!", Toast.LENGTH_SHORT).show()
            }
            isSearchingCapes = false
        }
    }

    fun loadMoreSkinsFor(kind: String) {
        if (isLoadingMoreSkins) return
        isLoadingMoreSkins = true
        scope.launch {
            if (kind == "community") {
                val (nextComm, nextCursor) = MillidaWardrobeCatalog.fetchCommunitySkins(after = communityAfterCursor, size = 24)
                val existingIds = communitySkins.mapTo(HashSet()) { it.id }
                communitySkins = communitySkins + nextComm.filter { it.id !in existingIds }
                communityAfterCursor = nextCursor
                isLoadingMoreSkins = false
                return@launch
            }
            val existing = when (kind) {
                "top" -> topSkins
                "new" -> newSkins
                else -> randomSkins
            }
            val nextBatch = MillidaWardrobeCatalog.fetchStoreSkins(kind, limit = 60, offset = existing.size)
            val existingIds = existing.mapTo(HashSet()) { it.id }
            val unique = nextBatch.filter { it.id !in existingIds }
            when (kind) {
                "top" -> {
                    topSkins = topSkins + unique
                    if (nextBatch.size < 40) hasMoreTop = false
                }
                "new" -> {
                    newSkins = newSkins + unique
                    if (nextBatch.size < 40) hasMoreNew = false
                }
                else -> randomSkins = randomSkins + unique
            }
            if (communityAfterCursor != null) {
                val (nextComm, nextCursor) = MillidaWardrobeCatalog.fetchCommunitySkins(after = communityAfterCursor, size = 24)
                val cIds = communitySkins.mapTo(HashSet()) { it.id }
                communitySkins = communitySkins + nextComm.filter { it.id !in cIds }
                communityAfterCursor = nextCursor
            }
            isLoadingMoreSkins = false
        }
    }

    val activeSkinFile = remember(account, refreshWardrobe) {
        account?.getSkinFile()?.takeIf { it.exists() }
    }
    val activeCapeFile = remember(account, refreshWardrobe) {
        account?.getCapeFile()?.takeIf { it.exists() }
    }

    val previewSkinBitmap by produceState<Bitmap?>(initialValue = null, previewSkinOverride, activeSkinFile, refreshWardrobe, CubiqStageWardrobeState.wardrobeRevision) {
        value = withContext(Dispatchers.IO) {
            val ov = previewSkinOverride
            if (ov != null) {
                MillidaWardrobeCatalog.loadBitmap(ov.textureUrl)
            } else if (activeSkinFile != null) {
                runCatching { BitmapFactory.decodeFile(activeSkinFile.absolutePath) }.getOrNull()
            } else if (CubiqStageWardrobeState.guestSkinBitmap != null) {
                CubiqStageWardrobeState.guestSkinBitmap
            } else {
                runCatching { context.assets.open("steve.png").use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
        }
    }

    val previewCapeBitmap by produceState<Bitmap?>(initialValue = null, activeCapeFile, refreshWardrobe, CubiqStageWardrobeState.wardrobeRevision) {
        value = withContext(Dispatchers.IO) {
            activeCapeFile?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
                ?: CubiqStageWardrobeState.guestCapeBitmap
        }
    }

    val skinPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val currentAcc = AccountsManager.currentAccountFlow.value
                if (currentAcc != null) {
                    val skinDir = PathManager.DIR_ACCOUNT_SKIN
                    if (!skinDir.exists()) skinDir.mkdirs()
                    val destFile = File(skinDir, "${currentAcc.uniqueUUID}.png")
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(destFile).use { output -> input.copyTo(output) }
                        }
                        currentAcc.skinModelType = if (isSlimModel) SkinModelType.ALEX else SkinModelType.STEVE
                        AccountsManager.saveAccount(currentAcc)
                        AccountsManager.refreshWardrobe()
                    }.onSuccess {
                        withContext(Dispatchers.Main) {
                            previewSkinOverride = null
                            Toast.makeText(context, "Custom skin applied!", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    val capePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val currentAcc = AccountsManager.currentAccountFlow.value ?: return@launch
                val capeDir = PathManager.DIR_ACCOUNT_CAPE
                if (!capeDir.exists()) capeDir.mkdirs()
                val destFile = currentAcc.getCapeFile()
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output) }
                    }
                    AccountsManager.refreshWardrobe()
                    val decoded = BitmapFactory.decodeFile(destFile.absolutePath)
                    CubiqStageWardrobeState.activeAnimatedCapeId = "custom"
                    CubiqStageWardrobeState.animatedCapeFrames = decoded?.let { MillidaWardrobeCatalog.sliceCapeFrames(it) }
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Custom cape applied!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    fun applySkinItem(item: MillidaSkinItem) {
        previewSkinOverride = item
        isSlimModel = item.slim
        scope.launch {
            MillidaWardrobeCatalog.saveGuestSkin(context, item.textureUrl, item.slim)
            val currentAcc = AccountsManager.currentAccountFlow.value
            if (currentAcc == null) {
                Toast.makeText(context, "Applied ${item.name} to 3D Lobby & Preview!", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val destFile = File(PathManager.DIR_ACCOUNT_SKIN, "${currentAcc.uniqueUUID}.png")
            val ok = MillidaWardrobeCatalog.downloadBitmapToFile(item.textureUrl, destFile)
            if (ok) {
                val modelType = if (item.slim) SkinModelType.ALEX else SkinModelType.STEVE
                currentAcc.skinModelType = modelType
                if (currentAcc.accountType == com.movtery.zalithlauncher.game.account.AccountType.LOCAL.tag) {
                    currentAcc.profileId = com.movtery.zalithlauncher.game.account.wardrobe.getLocalUUIDWithSkinModel(
                        currentAcc.username,
                        modelType,
                    )
                }
                AccountsManager.saveAccount(currentAcc)
                AccountsManager.refreshWardrobe()
                CubiqStageWardrobeState.notifyChanged()
                com.movtery.zalithlauncher.social.CubiqCloudSync.notifyChanged(context)
                Toast.makeText(context, "Equipped ${item.name} on ${currentAcc.username}!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Applied ${item.name} in preview!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun equipCapeItem(cape: MillidaCapeItem?) {
        scope.launch {
            val currentAcc = AccountsManager.currentAccountFlow.value
            if (cape == null) {
                if (currentAcc != null) {
                    withContext(Dispatchers.IO) { FileUtils.deleteQuietly(currentAcc.getCapeFile()) }
                    AccountsManager.refreshWardrobe()
                }
                MillidaWardrobeCatalog.saveAndRestoreWardrobe(
                    context = context,
                    animatedCape = null,
                    cosmetics = equippedCosmeticsMap.values.toList(),
                )
                com.movtery.zalithlauncher.social.CubiqCloudSync.notifyChanged(context)
                Toast.makeText(context, "Cape removed", Toast.LENGTH_SHORT).show()
                return@launch
            }

            if (currentAcc != null) {
                val targetFile = currentAcc.getCapeFile()
                targetFile.parentFile?.mkdirs()
                val copied = when {
                    cape.textureUrl != null -> MillidaWardrobeCatalog.downloadBitmapToFile(cape.textureUrl, targetFile)
                    cape.assetPath != null -> withContext(Dispatchers.IO) {
                        runCatching {
                            context.assets.open(cape.assetPath).use { input ->
                                FileOutputStream(targetFile).use { output -> input.copyTo(output) }
                            }
                            true
                        }.getOrDefault(false)
                    }
                    else -> false
                }
                if (copied) {
                    // Ensure animated vertical spritesheets (e.g. 64x512) are cropped to a valid 2:1 static frame (64x32) for Java/Rust worlds
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val bmp = android.graphics.BitmapFactory.decodeFile(targetFile.absolutePath)
                            if (bmp != null) {
                                if (bmp.height > bmp.width && bmp.width >= 22) {
                                    val frameH = (bmp.width / 2).coerceAtLeast(17).coerceAtMost(bmp.height)
                                    val cropped = android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, frameH)
                                    FileOutputStream(targetFile).use { out ->
                                        cropped.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                                    }
                                    cropped.recycle()
                                }
                                bmp.recycle()
                            }
                        }
                    }
                    AccountsManager.refreshWardrobe()
                }
            }

            MillidaWardrobeCatalog.saveAndRestoreWardrobe(
                context = context,
                animatedCape = cape,
                cosmetics = equippedCosmeticsMap.values.toList(),
            )
            com.movtery.zalithlauncher.social.CubiqCloudSync.notifyChanged(context)
            Toast.makeText(context, "${cape.name} equipped in 3D & world!", Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleCosmetic(item: MillidaCosmeticItem) {
        val next = equippedCosmeticsMap.toMutableMap()
        if (next[item.slot]?.id == item.id) {
            next.remove(item.slot)
        } else {
            next[item.slot] = item
        }
        equippedCosmeticsMap = next
        val activeCape = millidaCapes.find { it.id == CubiqStageWardrobeState.activeAnimatedCapeId }
            ?: officialCapes.find { it.id == CubiqStageWardrobeState.activeAnimatedCapeId }
            ?: lookedUpCapes.find { it.id == CubiqStageWardrobeState.activeAnimatedCapeId }
            ?: communityCapes.find { it.id == CubiqStageWardrobeState.activeAnimatedCapeId }
        CubiqStageWardrobeState.guestSlim = isSlimModel
        scope.launch {
            MillidaWardrobeCatalog.saveAndRestoreWardrobe(
                context = context,
                animatedCape = activeCape,
                cosmetics = next.values.toList(),
            )
            Toast.makeText(
                context,
                if (next[item.slot]?.id == item.id) "Equipped ${item.name} (${item.slot})" else "Removed ${item.name}",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    @Composable
    fun Stage3DCard(modifier: Modifier = Modifier) {
        val effectivePose = remember(previewPose, CubiqUiAudio.lobbyEngine?.isPlayingState) {
            if (previewPose == SkinPose.DANCE && CubiqUiAudio.lobbyEngine?.isPlayingState == false) {
                SkinPose.IDLE
            } else {
                previewPose
            }
        }
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(customState.cardCornerDp.coerceIn(6, 18).dp))
                .background(
                    Brush.verticalGradient(
                        listOf(customColors.surface2, customColors.surface, customColors.bg)
                    )
                )
                .border(
                    BorderStroke(1.dp, customColors.border),
                    RoundedCornerShape(customState.cardCornerDp.coerceIn(6, 18).dp),
                ),
        ) {
            Cubiq3DSkinStage(
                skinBitmap = previewSkinBitmap,
                capeBitmap = previewCapeBitmap,
                slim = previewSkinOverride?.slim ?: isSlimModel,
                pose = effectivePose,
                interactive = true,
                heroZoom = 0.98f,
                animatedCapeFrames = CubiqStageWardrobeState.animatedCapeFrames,
                capeFlutter = capeFlutterOn,
                cosmeticBoxes = CubiqStageWardrobeState.activeCosmeticBoxes,
                modifier = Modifier.fillMaxSize().padding(bottom = 42.dp),
            )

            // Bottom Pose & Label Controls
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val socialUser = com.movtery.zalithlauncher.social.CubiqSessionStore.session.value?.username
                Text(
                    text = "${previewSkinOverride?.name ?: account?.username ?: socialUser ?: "Steve"} • ${equippedCosmeticsMap.size} 3D Gear",
                    color = Color.White,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(SkinPose.DANCE, SkinPose.IDLE, SkinPose.WALKING, SkinPose.WAVING).forEach { p ->
                        val active = previewPose == p
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (active) customColors.accent.copy(alpha = 0.25f) else Color(0x44000000),
                            border = BorderStroke(1.dp, if (active) customColors.accent else Color(0x33FFFFFF)),
                            modifier = Modifier.clickable { previewPose = p },
                        ) {
                            Text(
                                text = p.label,
                                color = if (active) customColors.accent else Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun WardrobeRightGrid(modifier: Modifier = Modifier) {
        // MeliDa skins are prioritized on top; large Community archive always loads BELOW MeliDa.
        val visibleSkins = remember(skinClassification, topSkins, newSkins, randomSkins, communitySkins) {
            val primary = when (skinClassification) {
                "top" -> topSkins
                "new" -> newSkins
                "random" -> randomSkins
                "official" -> MillidaWardrobeCatalog.officialSkins
                "community" -> communitySkins
                else -> topSkins
            }
            when (skinClassification) {
                "official", "community" -> primary.ifEmpty { MillidaWardrobeCatalog.officialSkins }
                else -> (primary.ifEmpty { MillidaWardrobeCatalog.officialSkins }) + communitySkins
            }
        }

        // MeliDa capes & Official capes always lead; looked-up & Community Capes sit BELOW them.
        val allCapes = remember(millidaCapes, officialCapes, lookedUpCapes, communityCapes, capeClassification) {
            val base = when (capeClassification) {
                "cubiq", "millida" -> millidaCapes
                "official" -> officialCapes
                "community" -> lookedUpCapes + communityCapes
                else -> millidaCapes + officialCapes + lookedUpCapes + communityCapes
            }
            base.distinctBy { it.id }
        }

        val cosmeticCategories = remember {
            listOf("All", "Hats & Hair", "Face & Ears", "Wings & Back", "Outer 3D Suit", "3D Pets")
        }
        val visibleCosmetics = remember(millidaCosmetics, cosmeticCategory) {
            if (cosmeticCategory == "All") millidaCosmetics
            else millidaCosmetics.filter { it.category == cosmeticCategory }
        }

        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Top 4 Sub-Tabs with full two-line labels so "CUBIQ SKINS" & "CUBIQ CAPES" are never clipped
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("CUBIQ\nSKINS", "CUBIQ\nCAPES", "3D OUTER\nGEAR", "EMOTES").forEachIndexed { idx, title ->
                    val active = selectedTab == idx
                    val isComingSoonTab = idx >= 2
                    Box(modifier = Modifier.weight(1f)) {
                        MinecraftButton(
                            onClick = {
                                MinecraftSoundHelper.playClickSound()
                                selectedTab = idx
                            },
                            style = if (active) MinecraftButtonStyle.GREEN else MinecraftButtonStyle.STONE,
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                        ) {
                            Text(
                                text = title,
                                color = Color.White,
                                fontFamily = MinecraftFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                lineHeight = 10.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                style = TextStyle(
                                    shadow = Shadow(
                                        color = if (active) Color(0xFF0F2B09) else Color(0xFF141416),
                                        offset = Offset(1.5f, 1.5f),
                                        blurRadius = 0f,
                                    )
                                ),
                            )
                        }
                        if (isComingSoonTab) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-2).dp, y = (-5).dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFF59E0B))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "SOON",
                                    color = Color(0xFF111827),
                                    fontFamily = MinecraftFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 6.5.sp,
                                )
                            }
                        }
                    }
                }
            }

            // Vertically Scrollable Wardrobe Grid
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 20.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        // Header Controls for Skins
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Uniform 3x2 grid of equal-width filter controls
                                UniformChipGrid(
                                    items = listOf(
                                        Triple("Top (${topSkins.size})", skinClassification == "top") { skinClassification = "top" },
                                        Triple("New (${newSkins.size})", skinClassification == "new") { skinClassification = "new" },
                                        Triple("Discover (${randomSkins.size})", skinClassification == "random") { skinClassification = "random" },
                                        Triple("Official (${MillidaWardrobeCatalog.officialSkins.size})", skinClassification == "official") { skinClassification = "official" },
                                        Triple("Community (${communitySkins.size})", skinClassification == "community") { skinClassification = "community" },
                                        Triple(if (isSlimModel) "Arms: Alex (3px)" else "Arms: Steve (4px)", isSlimModel) { isSlimModel = !isSlimModel },
                                    ),
                                    accent = customColors.accent,
                                    columns = 3,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF14171D),
                                        border = BorderStroke(
                                            1.dp,
                                            if (searchUsername.isNotEmpty()) customColors.accent else Color(0xFF383C44),
                                        ),
                                        modifier = Modifier.weight(1f).height(40.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            if (searchUsername.isEmpty()) {
                                                Text(
                                                    text = "Player Name Lookup",
                                                    color = Color(0xFF7B8494),
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            BasicTextField(
                                                value = searchUsername,
                                                onValueChange = { searchUsername = it },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                                cursorBrush = SolidColor(customColors.accent),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                    MinecraftButton(
                                        onClick = {
                                            if (searchUsername.isNotBlank()) {
                                                applySkinItem(MillidaWardrobeCatalog.byNick(searchUsername.trim(), slim = isSlimModel))
                                            }
                                        },
                                        style = MinecraftButtonStyle.GREEN,
                                        text = "FIND",
                                        fontSize = 10.sp,
                                        modifier = Modifier.height(40.dp).width(68.dp),
                                    )
                                    MinecraftButton(
                                        onClick = { skinPickerLauncher.launch("image/png") },
                                        style = MinecraftButtonStyle.STONE,
                                        text = "+ .PNG",
                                        fontSize = 10.sp,
                                        modifier = Modifier.height(40.dp).width(74.dp),
                                    )
                                }

                                if (isLoadingSkins) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Text("Loading Cubiq Skins...", color = customColors.fgMuted, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        if (isLoadingSkins && topSkins.isEmpty() && skinClassification == "top") {
                            items(12, key = { "skin_skel_$it" }) {
                                SkinSkeletonCard(
                                    surfaceColor = customColors.surface,
                                    borderColor = customColors.border,
                                )
                            }
                        } else items(visibleSkins, key = { it.id }) { skin ->
                            val selected = previewSkinOverride?.id == skin.id
                            val cardSkinBmp by produceState<Bitmap?>(initialValue = null, skin.textureUrl) {
                                value = MillidaWardrobeCatalog.loadBitmap(skin.textureUrl)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) customColors.accent.copy(alpha = 0.2f) else customColors.surface,
                                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) customColors.accent else customColors.border),
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                    MinecraftSoundHelper.playClickSound()
                                    applySkinItem(skin)
                                },
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (cardSkinBmp == null) {
                                        ShimmerBox(
                                            color = Color(0xFF2D3139),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.size(width = 74.dp, height = 94.dp),
                                        )
                                    } else {
                                        Cubiq3DSkinStage(
                                            skinBitmap = cardSkinBmp,
                                            capeBitmap = null,
                                            slim = skin.slim,
                                            pose = SkinPose.STILL,
                                            interactive = false,
                                            heroZoom = 0.96f,
                                            snapshotKey = "grid:${skin.id}",
                                            modifier = Modifier.size(width = 74.dp, height = 94.dp),
                                        )
                                    }
                                    Text(
                                        text = skin.name,
                                        color = if (selected) customColors.accent else Color.White,
                                        fontFamily = MinecraftFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (skin.views > 0) "${skin.views} views" else if (skin.slim) "Alex Slim" else "Classic",
                                        color = customColors.fgSubtle,
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        if ((skinClassification == "top" && hasMoreTop) ||
                            (skinClassification == "new" && hasMoreNew) ||
                            skinClassification == "random" ||
                            (skinClassification == "community" && communityAfterCursor != null)
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                MinecraftButton(
                                    onClick = { loadMoreSkinsFor(skinClassification) },
                                    style = MinecraftButtonStyle.STONE,
                                    isLoading = isLoadingMoreSkins,
                                    text = if (isLoadingMoreSkins) "LOADING MORE SKINS..." else "LOAD MORE CUBIQ SKINS",
                                    fontSize = 10.sp,
                                    modifier = Modifier.fillMaxWidth().height(36.dp),
                                )
                            }
                        }
                    }

                    1 -> {
                        // Header Controls for Capes & 3D Moving Capes
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                UniformChipGrid(
                                    items = listOf(
                                        Triple("All (${millidaCapes.size + officialCapes.size + lookedUpCapes.size + communityCapes.size})", capeClassification == "all") { capeClassification = "all" },
                                        Triple("Cubiq 3D (${millidaCapes.size})", capeClassification == "cubiq") { capeClassification = "cubiq" },
                                        Triple("Official (${officialCapes.size})", capeClassification == "official") { capeClassification = "official" },
                                        Triple("Community (${lookedUpCapes.size + communityCapes.size})", capeClassification == "community") { capeClassification = "community" },
                                    ),
                                    accent = customColors.accent,
                                    columns = 2,
                                )
                                // Search ANY player's capes across 3.69M+ capes on capes.dev
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF14171D),
                                        border = BorderStroke(
                                            1.dp,
                                            if (capeSearchQuery.isNotEmpty()) customColors.accent else Color(0xFF383C44),
                                        ),
                                        modifier = Modifier.weight(1f).height(38.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            if (capeSearchQuery.isEmpty()) {
                                                Text(
                                                    text = "Search Player Capes (3.6M+ library)",
                                                    color = Color(0xFF7B8494),
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            BasicTextField(
                                                value = capeSearchQuery,
                                                onValueChange = { capeSearchQuery = it },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                                cursorBrush = SolidColor(customColors.accent),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                    MinecraftButton(
                                        onClick = { searchCapesForPlayer(capeSearchQuery) },
                                        style = MinecraftButtonStyle.GREEN,
                                        isLoading = isSearchingCapes,
                                        text = "FIND",
                                        fontSize = 10.sp,
                                        modifier = Modifier.height(38.dp).width(68.dp),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MinecraftButton(
                                        onClick = { capePickerLauncher.launch("image/png") },
                                        style = MinecraftButtonStyle.GREEN,
                                        text = "+ IMPORT .PNG",
                                        fontSize = 9.5.sp,
                                        modifier = Modifier.weight(1f).height(34.dp),
                                    )
                                    MinecraftButton(
                                        onClick = { capeFlutterOn = !capeFlutterOn },
                                        style = if (capeFlutterOn) MinecraftButtonStyle.GREEN else MinecraftButtonStyle.STONE,
                                        text = if (capeFlutterOn) "FLUTTER: ON" else "FLUTTER: OFF",
                                        fontSize = 9.5.sp,
                                        modifier = Modifier.weight(0.85f).height(34.dp),
                                    )
                                    MinecraftButton(
                                        onClick = { equipCapeItem(null) },
                                        style = MinecraftButtonStyle.STONE,
                                        text = "REMOVE",
                                        fontSize = 9.5.sp,
                                        modifier = Modifier.weight(0.7f).height(34.dp),
                                    )
                                }
                            }
                        }

                        if (isLoadingCatalog && capeClassification == "cubiq" && allCapes.isEmpty()) {
                            items(10, key = { "cape_skel_$it" }) {
                                CapeSkeletonCard(
                                    surfaceColor = customColors.surface,
                                    borderColor = customColors.border,
                                )
                            }
                        } else {
                            items(allCapes, key = { it.id }) { cape ->
                                val selected = CubiqStageWardrobeState.activeAnimatedCapeId == cape.id
                                val isPreviewOnly = cape.previewUrl != null && cape.assetPath == null
                                val capeState by produceState<Pair<Boolean, ImageBitmap?>>(
                                    initialValue = Pair(false, null),
                                    cape.id,
                                    cape.assetPath,
                                    cape.textureUrl,
                                    cape.previewUrl,
                                ) {
                                    value = withContext(Dispatchers.IO) {
                                        val bmp = when {
                                            cape.assetPath != null -> runCatching {
                                                context.assets.open(cape.assetPath).use { BitmapFactory.decodeStream(it)?.let(::getCapeFront2DLayer) }
                                            }.getOrNull()
                                            isPreviewOnly -> null
                                            cape.textureUrl != null -> MillidaWardrobeCatalog.loadBitmap(cape.textureUrl)?.let(::getCapeFront2DLayer)
                                            else -> null
                                        }
                                        Pair(true, bmp)
                                    }
                                }
                                val (capeResolved, frontCapeBmp) = capeState
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) customColors.accent.copy(alpha = 0.2f) else customColors.surface,
                                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) customColors.accent else customColors.border),
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                        MinecraftSoundHelper.playClickSound()
                                        equipCapeItem(cape)
                                    },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 50.dp, height = 74.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0xFF202226)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (frontCapeBmp != null) {
                                                Image(
                                                    bitmap = frontCapeBmp,
                                                    contentDescription = cape.name,
                                                    contentScale = ContentScale.Fit,
                                                    filterQuality = FilterQuality.None,
                                                    modifier = Modifier.fillMaxSize().padding(3.dp),
                                                )
                                            } else if (isPreviewOnly) {
                                                AsyncImage(
                                                    model = cape.previewUrl,
                                                    contentDescription = cape.name,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize().padding(2.dp),
                                                )
                                            } else if (!capeResolved) {
                                                ShimmerBox(
                                                    color = Color(0xFF2D3139),
                                                    shape = RoundedCornerShape(4.dp),
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                AsyncImage(
                                                    model = cape.textureUrl,
                                                    contentDescription = cape.name,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize().padding(3.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = cape.name,
                                            color = if (selected) customColors.accent else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (cape.category.contains("Cubiq") || cape.category.contains("3D")) "3D CAPE" else cape.rarity,
                                            color = if (cape.category.contains("Cubiq") || cape.category.contains("3D")) customColors.warning else customColors.fgSubtle,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        if (isLoadingCatalog || isLoadingCommunityCapes) {
                            items(6, key = { "cape_more_skel_$it" }) {
                                CapeSkeletonCard(
                                    surfaceColor = customColors.surface,
                                    borderColor = customColors.border,
                                )
                            }
                        }

                        if ((capeClassification == "all" || capeClassification == "community") &&
                            communityCapeNextBatch < MillidaWardrobeCatalog.totalCommunityCapeBatches
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                MinecraftButton(
                                    onClick = { loadMoreCommunityCapes() },
                                    style = MinecraftButtonStyle.STONE,
                                    isLoading = isLoadingMoreCapes,
                                    text = if (isLoadingMoreCapes) "LOADING MORE CAPES..." else "LOAD MORE COMMUNITY CAPES",
                                    fontSize = 10.sp,
                                    modifier = Modifier.fillMaxWidth().height(36.dp),
                                )
                            }
                        }
                    }

                    2 -> {
                        // Locked 3D Outer Gear & Pets (all buttons & items tagged COMING SOON)
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                UniformChipGrid(
                                    items = cosmeticCategories.map { cat ->
                                        Triple("$cat • SOON", cosmeticCategory == cat) {
                                            Toast.makeText(context, "3D Outer Gear is coming soon!", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    accent = Color(0xFFF59E0B),
                                    columns = 3,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "3D Outer Gear & Pets (${visibleCosmetics.size} items) • Coming Soon",
                                        color = Color(0xFFFBBF24),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box {
                                        MinecraftButton(
                                            onClick = {
                                                Toast.makeText(context, "Coming soon!", Toast.LENGTH_SHORT).show()
                                            },
                                            style = MinecraftButtonStyle.STONE,
                                            enabled = false,
                                            text = "COMING SOON",
                                            fontSize = 9.5.sp,
                                            modifier = Modifier.height(34.dp).widthIn(min = 124.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (isLoadingCatalog && visibleCosmetics.isEmpty()) {
                            items(12, key = { "cosm_skel_$it" }) {
                                CapeSkeletonCard(
                                    surfaceColor = customColors.surface,
                                    borderColor = customColors.border,
                                )
                            }
                        } else items(visibleCosmetics, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = customColors.surface.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        MinecraftSoundHelper.playClickSound()
                                        Toast.makeText(context, "${item.name}: Coming Soon!", Toast.LENGTH_SHORT).show()
                                    },
                            ) {
                                Box {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        AsyncImage(
                                            model = item.previewUrl,
                                            contentDescription = item.name,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF1F2227)),
                                            contentScale = ContentScale.Fit,
                                            alpha = 0.55f,
                                        )
                                        Text(
                                            text = item.name,
                                            color = Color.White.copy(alpha = 0.7f),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${item.slot} • ${item.rarity}",
                                            color = customColors.fgSubtle,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFF59E0B))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "COMING SOON",
                                            color = Color(0xFF111827),
                                            fontFamily = MinecraftFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 7.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val millidaEmotes = MillidaWardrobeCatalog.getCachedEmotes()
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Millida Emotes (${millidaEmotes.size} items) • Coming Soon",
                                    color = Color(0xFFFBBF24),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                MinecraftButton(
                                    onClick = { Toast.makeText(context, "Emotes coming soon!", Toast.LENGTH_SHORT).show() },
                                    style = MinecraftButtonStyle.STONE,
                                    enabled = false,
                                    text = "COMING SOON",
                                    fontSize = 9.5.sp,
                                    modifier = Modifier.height(34.dp).widthIn(min = 124.dp),
                                )
                            }
                        }
                        if (isLoadingCatalog && millidaEmotes.isEmpty()) {
                            items(12, key = { "emote_skel_$it" }) {
                                CapeSkeletonCard(
                                    surfaceColor = customColors.surface,
                                    borderColor = customColors.border,
                                )
                            }
                        } else items(millidaEmotes, key = { it.id }) { emote ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = customColors.surface.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        MinecraftSoundHelper.playClickSound()
                                        Toast.makeText(context, "${emote.name}: Coming Soon!", Toast.LENGTH_SHORT).show()
                                    },
                            ) {
                                Box {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        AsyncImage(
                                            model = emote.previewUrl,
                                            contentDescription = emote.name,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF1F2227)),
                                            contentScale = ContentScale.Fit,
                                            alpha = 0.55f,
                                        )
                                        Text(
                                            text = emote.name,
                                            color = Color.White.copy(alpha = 0.7f),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "EMOTE • ${emote.rarity}",
                                            color = customColors.fgSubtle,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFF59E0B))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "COMING SOON",
                                            color = Color(0xFF111827),
                                            fontFamily = MinecraftFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 7.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.width(248.dp).fillMaxHeight()) {
                    Text(
                        text = "SKINS, 3D CAPES & GEAR",
                        color = Color.White,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Stage3DCard(modifier = Modifier.fillMaxWidth().weight(1f))
                }
                WardrobeRightGrid(modifier = Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Stage3DCard(modifier = Modifier.fillMaxWidth().height(230.dp))
                WardrobeRightGrid(modifier = Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun UniformChipGrid(
    items: List<Triple<String, Boolean, () -> Unit>>,
    accent: Color,
    columns: Int = 3,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rowItems.forEach { (label, selected, onClick) ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF1E2025),
                        border = BorderStroke(1.dp, if (selected) accent else Color(0xFF383C44)),
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onClick),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) accent else Color(0xFFE0E4EC),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SkinSkeletonCard(
    surfaceColor: Color,
    borderColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShimmerBox(
                color = Color(0xFF2D3139),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.size(width = 74.dp, height = 94.dp),
            )
            ShimmerBox(
                color = Color(0xFF2D3139),
                shape = RoundedCornerShape(3.dp),
                modifier = Modifier.fillMaxWidth(0.75f).height(10.dp),
            )
            ShimmerBox(
                color = Color(0xFF252930),
                shape = RoundedCornerShape(3.dp),
                modifier = Modifier.fillMaxWidth(0.5f).height(8.dp),
            )
        }
    }
}

@Composable
private fun CapeSkeletonCard(
    surfaceColor: Color,
    borderColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShimmerBox(
                color = Color(0xFF2D3139),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.size(width = 50.dp, height = 74.dp),
            )
            ShimmerBox(
                color = Color(0xFF2D3139),
                shape = RoundedCornerShape(3.dp),
                modifier = Modifier.fillMaxWidth(0.78f).height(10.dp),
            )
            ShimmerBox(
                color = Color(0xFF252930),
                shape = RoundedCornerShape(3.dp),
                modifier = Modifier.fillMaxWidth(0.48f).height(8.dp),
            )
        }
    }
}

private fun getCapeFront2DLayer(cape: Bitmap): ImageBitmap {
    val safe = if (cape.config == Bitmap.Config.HARDWARE) cape.copy(Bitmap.Config.ARGB_8888, false) else cape
    val unit = MillidaWardrobeCatalog.capeUnitScale(safe.width, safe.height)
    val frameH = MillidaWardrobeCatalog.capeFrameHeight(safe.width, safe.height)
    val startX = unit.coerceIn(0, (safe.width - 1).coerceAtLeast(0))
    val startY = unit.coerceIn(0, (frameH - 1).coerceAtLeast(0))
    val capeWidth = (10 * unit).coerceIn(1, (safe.width - startX).coerceAtLeast(1))
    val capeHeight = (16 * unit).coerceIn(1, (frameH - startY).coerceAtLeast(1))
    return Bitmap.createBitmap(safe, startX, startY, capeWidth, capeHeight).asImageBitmap()
}
