package com.movtery.zalithlauncher.ui.screens.content

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.ui.screens.content.elements.PlayerFace
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.ui.components.Cubiq3DSkinStage
import com.movtery.zalithlauncher.ui.components.CubiqCosmeticBox
import com.movtery.zalithlauncher.ui.components.SkinPose
import com.movtery.zalithlauncher.ui.sound.CubiqUiAudio
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shared runtime state for active 3D animated cape frames and Cubiq 3D cosmetic boxes
 * so both Skins screen and Home Screen dancing stage show equipped items live.
 */
object CubiqStageWardrobeState {
    var activeAnimatedCapeId by mutableStateOf<String?>(null)
    var animatedCapeFrames by mutableStateOf<List<Bitmap>?>(null)
    var equippedCosmeticIds by mutableStateOf<Set<String>>(emptySet())
    var activeCosmeticBoxes by mutableStateOf<List<CubiqCosmeticBox>>(emptyList())
    var activeMaskBitmaps by mutableStateOf<List<Bitmap>>(emptyList())
    var guestSkinBitmap by mutableStateOf<Bitmap?>(null)
    var guestSlim by mutableStateOf(false)
    var guestCapeBitmap by mutableStateOf<Bitmap?>(null)
    var wardrobeRevision by mutableIntStateOf(0)

    fun notifyChanged() {
        wardrobeRevision++
    }
}

@Composable
fun rememberAccountStageBitmaps(account: Account?): Pair<Bitmap?, Bitmap?> {
    val context = LocalContext.current
    val refreshWardrobe by AccountsManager.refreshWardrobe.collectAsStateWithLifecycle()
    val rev = CubiqStageWardrobeState.wardrobeRevision
    val skinPath = account?.getSkinFile()?.takeIf { it.exists() }?.absolutePath
    val skinStamp = account?.getSkinFile()?.takeIf { it.exists() }?.lastModified() ?: 0L
    val capePath = account?.getCapeFile()?.takeIf { it.exists() }?.absolutePath
    val capeStamp = account?.getCapeFile()?.takeIf { it.exists() }?.lastModified() ?: 0L

    val skinBitmap by produceState<Bitmap?>(initialValue = null, skinPath, skinStamp, refreshWardrobe, rev) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                when {
                    skinPath != null -> BitmapFactory.decodeFile(skinPath)
                    CubiqStageWardrobeState.guestSkinBitmap != null -> CubiqStageWardrobeState.guestSkinBitmap
                    else -> context.assets.open("steve.png").use { BitmapFactory.decodeStream(it) }
                }
            }.getOrNull()
        }
    }

    val capeBitmap by produceState<Bitmap?>(initialValue = null, capePath, capeStamp, refreshWardrobe, rev) {
        value = withContext(Dispatchers.IO) {
            when {
                capePath != null -> runCatching { BitmapFactory.decodeFile(capePath) }.getOrNull()
                else -> CubiqStageWardrobeState.guestCapeBitmap
            }
        }
    }

    return skinBitmap to capeBitmap
}

@Composable
fun CubiqStageAvatarPanel(
    account: Account?,
    collapsedPoseId: String,
    accentColor: Color,
    surfaceColor: Color,
    cornerDp: Int,
    onOpenSkins: () -> Unit,
    heroZoom: Float = 1.08f,
    modifier: Modifier = Modifier,
) {
    val (skinBitmap, capeBitmap) = rememberAccountStageBitmaps(account)
    val themeColors = remember(
        CubiqCustomizationManager.state.themePackId,
        CubiqCustomizationManager.state.accentId,
        CubiqCustomizationManager.state.customAccentHex,
    ) {
        CubiqCustomizationManager.state.resolveColors()
    }
    val musicPlaying = CubiqUiAudio.lobbyEngine?.isPlayingState == true
    val pose = rememberResolvedPose(collapsedPoseId, musicPlaying)
    val isSlim = if (account != null) account.skinModelType == SkinModelType.ALEX else CubiqStageWardrobeState.guestSlim

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Floating top badge (placed cleanly ABOVE head, never under legs)
        Surface(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onOpenSkins),
            shape = RoundedCornerShape(50),
            color = surfaceColor.copy(alpha = 0.86f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val skinExists = account?.getSkinFile()?.exists() == true
                if (account != null && skinExists) {
                    PlayerFace(
                        account = account,
                        avatarSize = 18.dp,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_cubiq_player_head),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                val sessionUsername = com.movtery.zalithlauncher.social.CubiqSessionStore.session.value?.username
                Text(
                    text = account?.username ?: sessionUsername ?: "Player",
                    color = themeColors.fg,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 116.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Pedestal radial glow behind feet
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .width(128.dp)
                    .height(22.dp)
                    .background(
                        Brush.radialGradient(
                            0f to accentColor.copy(alpha = 0.45f),
                            0.7f to accentColor.copy(alpha = 0.14f),
                            1f to Color.Transparent,
                        )
                    )
            )

            Cubiq3DSkinStage(
                skinBitmap = skinBitmap,
                capeBitmap = capeBitmap,
                slim = isSlim,
                pose = pose,
                interactive = true,
                heroZoom = heroZoom.coerceIn(0.9f, 1.45f),
                animatedCapeFrames = CubiqStageWardrobeState.animatedCapeFrames,
                cosmeticBoxes = CubiqStageWardrobeState.activeCosmeticBoxes,
                modifier = Modifier.fillMaxSize().padding(bottom = 4.dp),
            )
        }

        Spacer(Modifier.height(4.dp))

        CubiqCompactMusicPill(
            accentColor = accentColor,
            surfaceColor = surfaceColor,
            cornerDp = cornerDp,
        )
    }
}

@Composable
fun CubiqLobbyCenteredStage(
    account: Account?,
    collapsedPoseId: String,
    onSelectTab: (bottomNav: Int, tab: Int) -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenCustomization: () -> Unit,
    onShowHeroCard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val customState = CubiqCustomizationManager.state
    val customColors = remember(customState.themePackId, customState.accentId, customState.customAccentHex) {
        customState.resolveColors()
    }
    val corner = customState.effectiveCardCorner
    val alpha = customState.effectiveCardAlpha
    val cardBorderColor = customState.resolveCardBorder(customColors).brush.let { null } // resolved below
    val resolvedBorderColor = when (customState.cardStyle) {
        com.movtery.zalithlauncher.ui.theme.CardStyleMode.OUTLINED -> customColors.accent.copy(alpha = 0.85f)
        com.movtery.zalithlauncher.ui.theme.CardStyleMode.GLASS -> Color.White.copy(alpha = 0.18f)
        else -> customColors.borderStrong
    }

    Column(modifier = modifier) {
        // Top bar of Lobby Mode: floating 2027 balloons + golden ribbon + Show Hero Banner button
        if (customState.showLobbyCards || customState.isNewYearThemeActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
            ) {
                if (customState.isNewYearThemeActive) {
                    com.movtery.zalithlauncher.ui.components.Minecraft2027Balloons(
                        digitPixelSize = 4.5.dp,
                        stringLength = 14.dp,
                        showStrings = true,
                        showCaption = false,
                        motionOn = customState.wallpaperMotionOn,
                        interactive = true,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                if (customState.showLobbyCards) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onShowHeroCard),
                        shape = RoundedCornerShape(6.dp),
                        color = customColors.surface2.copy(alpha = alpha),
                        border = BorderStroke(1.dp, customColors.accent.copy(alpha = 0.7f)),
                    ) {
                        Text(
                            text = "SHOW HERO BANNER",
                            color = customColors.accentText,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left 2 Uniform Quick Cards
            if (customState.showLobbyCards) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxSize().padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LobbyShortcutCard(
                        title = "Cubiq Skins & Gear",
                        subtitle = if (CubiqStageWardrobeState.equippedCosmeticIds.isNotEmpty())
                            "${CubiqStageWardrobeState.equippedCosmeticIds.size} 3D item(s) equipped"
                        else "Skins, Cubiq capes & 3D pets",
                        iconRes = R.drawable.ic_checkroom,
                        iconTint = Color(0xFFC084FC),
                        accentColor = customColors.accent,
                        surfaceColor = customColors.surface.copy(alpha = alpha),
                        borderColor = resolvedBorderColor,
                        cornerDp = corner,
                        onClick = { onSelectTab(1, 1) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                    LobbyShortcutCard(
                        title = "Installations",
                        subtitle = "Java & Cubiq Edition profiles",
                        iconRes = R.drawable.ic_dashboard_filled,
                        iconTint = Color(0xFF38BDF8),
                        accentColor = customColors.accent,
                        surfaceColor = customColors.surface.copy(alpha = alpha),
                        borderColor = resolvedBorderColor,
                        cornerDp = corner,
                        onClick = { onSelectTab(1, 0) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            // Center 3D Character Avatar Stage (larger in lobby mode without overlapping side cards)
            CubiqStageAvatarPanel(
                account = account,
                collapsedPoseId = collapsedPoseId,
                accentColor = customColors.accent,
                surfaceColor = customColors.surface.copy(alpha = alpha),
                cornerDp = corner.value.toInt(),
                onOpenSkins = { onSelectTab(1, 1) },
                heroZoom = 1.32f,
                modifier = Modifier
                    .width(244.dp)
                    .fillMaxSize()
                    .padding(vertical = 2.dp),
            )

            // Right 2 Uniform Quick Cards (exact same vertical space as Left 2)
            if (customState.showLobbyCards) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxSize().padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LobbyShortcutCard(
                        title = "Friends & Party",
                        subtitle = "Co-op P2P rooms, chat & invites",
                        iconRes = R.drawable.ic_group_filled,
                        iconTint = Color(0xFF34D399),
                        accentColor = customColors.accent,
                        surfaceColor = customColors.surface.copy(alpha = alpha),
                        borderColor = resolvedBorderColor,
                        cornerDp = corner,
                        onClick = onOpenMultiplayer,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                    LobbyShortcutCard(
                        title = "Lobby Customizer",
                subtitle = when {
                    customState.isNewYearThemeActive -> "New Year 2027 Gold active • Customize anytime"
                    customState.isSantaThemeActive -> "Santa theme active • Customize anytime"
                    else -> "Wallpapers, themes, cursors & snow"
                },
                        iconRes = R.drawable.ic_palette_outlined,
                        iconTint = Color(0xFFFBBF24),
                        accentColor = customColors.accent,
                        surfaceColor = customColors.surface.copy(alpha = alpha),
                        borderColor = resolvedBorderColor,
                        cornerDp = corner,
                        onClick = onOpenCustomization,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun CubiqLobbyCardsPanel(
    account: Account?,
    onSelectTab: (bottomNav: Int, tab: Int) -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenCustomization: () -> Unit,
    onShowHeroCard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val customState = CubiqCustomizationManager.state
    val customColors = remember(customState.themePackId, customState.accentId, customState.customAccentHex) {
        customState.resolveColors()
    }
    val corner = customState.effectiveCardCorner
    val alpha = customState.effectiveCardAlpha
    val cardBorderColor = customState.resolveCardBorder(customColors).brush.let { null } // resolved below
    val resolvedBorderColor = when (customState.cardStyle) {
        com.movtery.zalithlauncher.ui.theme.CardStyleMode.OUTLINED -> customColors.accent.copy(alpha = 0.85f)
        com.movtery.zalithlauncher.ui.theme.CardStyleMode.GLASS -> Color.White.copy(alpha = 0.18f)
        else -> customColors.borderStrong
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "CUBIQ LOBBY",
                    color = customColors.fg,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Text(
                    text = "Quick jump to skins, worlds, friends & launcher style",
                    color = customColors.fgSubtle,
                    fontSize = 11.sp,
                )
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onShowHeroCard),
                shape = RoundedCornerShape(8.dp),
                color = customColors.surface2.copy(alpha = alpha),
                border = BorderStroke(1.dp, customColors.borderStrong),
            ) {
                Text(
                    text = "SHOW HERO BANNER",
                    color = customColors.accentText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LobbyShortcutCard(
                title = "Cubiq Skins & Gear",
                subtitle = if (CubiqStageWardrobeState.equippedCosmeticIds.isNotEmpty())
                    "${CubiqStageWardrobeState.equippedCosmeticIds.size} 3D item(s) equipped"
                else "Skins, Cubiq capes & 3D pets",
                iconRes = R.drawable.ic_checkroom,
                iconTint = Color(0xFFC084FC),
                accentColor = customColors.accent,
                surfaceColor = customColors.surface.copy(alpha = alpha),
                borderColor = customColors.borderStrong,
                cornerDp = corner,
                onClick = { onSelectTab(1, 1) },
                modifier = Modifier.weight(1f).fillMaxSize(),
            )
            LobbyShortcutCard(
                title = "Friends & Party",
                subtitle = "Co-op P2P rooms, chat & invites",
                iconRes = R.drawable.ic_group_filled,
                iconTint = Color(0xFF34D399),
                accentColor = customColors.accent,
                surfaceColor = customColors.surface.copy(alpha = alpha),
                borderColor = customColors.borderStrong,
                cornerDp = corner,
                onClick = onOpenMultiplayer,
                modifier = Modifier.weight(1f).fillMaxSize(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LobbyShortcutCard(
                title = "Installations",
                subtitle = "Java & Cubiq Edition profiles",
                iconRes = R.drawable.ic_dashboard_filled,
                iconTint = Color(0xFF38BDF8),
                accentColor = customColors.accent,
                surfaceColor = customColors.surface.copy(alpha = alpha),
                borderColor = customColors.borderStrong,
                cornerDp = corner,
                onClick = { onSelectTab(1, 0) },
                modifier = Modifier.weight(1f).fillMaxSize(),
            )
            LobbyShortcutCard(
                title = "Lobby Customizer",
                subtitle = when {
                    customState.isNewYearThemeActive -> "New Year 2027 active • Customize or toggle off"
                    customState.isSantaThemeActive -> "Santa theme active • Customize or toggle off"
                    else -> "Wallpapers, themes, cursors & snow"
                },
                iconRes = R.drawable.ic_palette_outlined,
                iconTint = Color(0xFFFBBF24),
                accentColor = customColors.accent,
                surfaceColor = customColors.surface.copy(alpha = alpha),
                borderColor = customColors.borderStrong,
                cornerDp = corner,
                onClick = onOpenCustomization,
                modifier = Modifier.weight(1f).fillMaxSize(),
            )
        }
    }
}

@Composable
private fun LobbyShortcutCard(
    title: String,
    subtitle: String,
    iconRes: Int,
    iconTint: Color,
    accentColor: Color,
    surfaceColor: Color,
    borderColor: Color,
    cornerDp: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val themeColors = remember(
        CubiqCustomizationManager.state.themePackId,
        CubiqCustomizationManager.state.accentId,
        CubiqCustomizationManager.state.customAccentHex,
    ) {
        CubiqCustomizationManager.state.resolveColors()
    }
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(cornerDp))
            .clickable {
                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                onClick()
            },
        shape = RoundedCornerShape(cornerDp),
        color = surfaceColor,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Compact landscape cards use a horizontal layout so titles and subtitles never clip.
            val tiny = maxHeight < 72.dp
            val compact = maxHeight < 108.dp
            val cardPadding = when {
                tiny -> 8.dp
                compact -> 10.dp
                else -> 14.dp
            }
            val iconBox = when {
                tiny -> 26.dp
                compact -> 32.dp
                else -> 34.dp
            }

            if (compact) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = cardPadding, vertical = if (tiny) 4.dp else 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(iconBox)
                            .clip(RoundedCornerShape(8.dp))
                            .background(iconTint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(iconBox * 0.62f),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = title,
                            color = themeColors.fg,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (tiny) 11.sp else 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!tiny) {
                            Text(
                                text = subtitle,
                                color = themeColors.fgMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(cardPadding),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(iconBox)
                            .clip(RoundedCornerShape(8.dp))
                            .background(iconTint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(iconBox * 0.62f),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(
                            text = title,
                            color = themeColors.fg,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            color = themeColors.fgMuted,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberResolvedPose(poseId: String, musicPlaying: Boolean): SkinPose {
    val base = SkinPose.fromId(poseId)
    return if (base == SkinPose.DANCE && !musicPlaying) SkinPose.IDLE else base
}

@Composable
fun CubiqCompactMusicPill(
    accentColor: Color,
    surfaceColor: Color,
    cornerDp: Int = 10,
    modifier: Modifier = Modifier,
) {
    val customState = CubiqCustomizationManager.state
    val customColors = remember(
        customState.themePackId,
        customState.accentId,
        customState.customAccentHex,
    ) {
        customState.resolveColors()
    }
    val engine = CubiqUiAudio.lobbyEngine
    val trackTitle = engine?.nowPlayingTitle
        ?.takeIf { it.isNotBlank() && it != "Ready" }
        ?: customState.musicStation.label

    Surface(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .widthIn(min = 128.dp, max = 210.dp),
        shape = RoundedCornerShape(cornerDp.coerceIn(6, 18).dp),
        color = surfaceColor.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, customColors.borderStrong),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (customState.musicEnabled) "♫" else "♪",
                color = if (customState.musicEnabled) accentColor else Color(0xFF9E9E9E),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable {
                    CubiqCustomizationManager.update { it.copy(musicEnabled = !it.musicEnabled) }
                },
            )
            Text(
                text = if (customState.musicEnabled) trackTitle else "Music Off",
                color = customColors.fg,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clickable {
                        CubiqCustomizationManager.update { it.copy(musicEnabled = !it.musicEnabled) }
                    },
            )
            if (customState.musicEnabled) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_right_rounded),
                    contentDescription = "Next Track",
                    tint = accentColor,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { engine?.skipNext() },
                )
            }
        }
    }
}
