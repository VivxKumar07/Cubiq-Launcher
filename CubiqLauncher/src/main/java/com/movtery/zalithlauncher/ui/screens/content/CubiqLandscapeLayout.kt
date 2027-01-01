package com.movtery.zalithlauncher.ui.screens.content

import com.movtery.zalithlauncher.setting.AllSettings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.IconButton
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.social.CubiqSessionStore
import com.movtery.zalithlauncher.ui.theme.CardStyleMode
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.SidebarSide
import com.movtery.zalithlauncher.ui.theme.StageBackdrop

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.drawWithContent








import android.content.Context



import android.content.Intent



import android.widget.Toast



import androidx.compose.foundation.BorderStroke



import androidx.compose.foundation.Image

import kotlinx.coroutines.launch

import androidx.compose.runtime.rememberCoroutineScope

import androidx.compose.runtime.LaunchedEffect



import androidx.compose.foundation.background



import androidx.compose.foundation.border



import androidx.compose.foundation.clickable



import androidx.compose.foundation.layout.Arrangement



import androidx.compose.foundation.layout.Box



import androidx.compose.foundation.layout.Column



import androidx.compose.foundation.layout.Row



import androidx.compose.foundation.layout.Spacer



import androidx.compose.foundation.layout.fillMaxHeight



import androidx.compose.foundation.layout.fillMaxSize



import androidx.compose.foundation.layout.fillMaxWidth



import androidx.compose.foundation.layout.height



import androidx.compose.foundation.layout.padding



import androidx.compose.foundation.layout.size



import androidx.compose.foundation.layout.width



import androidx.compose.foundation.layout.widthIn



import androidx.compose.foundation.lazy.grid.GridCells



import androidx.compose.foundation.lazy.grid.LazyVerticalGrid



import androidx.compose.foundation.lazy.grid.items



import androidx.compose.foundation.rememberScrollState



import androidx.compose.foundation.shape.RoundedCornerShape



import androidx.compose.foundation.verticalScroll



import androidx.compose.material3.AlertDialog



import androidx.compose.material3.Checkbox



import androidx.compose.material3.CheckboxDefaults



import androidx.compose.material3.DropdownMenu



import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuDefaults



import androidx.compose.material3.Icon



import androidx.compose.material3.OutlinedTextField



import androidx.compose.material3.OutlinedTextFieldDefaults



import androidx.compose.material3.Text



import androidx.compose.runtime.Composable



import androidx.compose.runtime.getValue



import androidx.compose.runtime.mutableStateOf



import androidx.compose.runtime.remember



import androidx.compose.runtime.setValue



import androidx.compose.ui.Alignment



import androidx.compose.ui.Modifier



import androidx.compose.ui.draw.clip



import androidx.compose.ui.graphics.Brush



import androidx.compose.ui.graphics.Color



import androidx.compose.ui.layout.ContentScale



import androidx.compose.ui.platform.LocalContext



import androidx.compose.ui.res.painterResource



import androidx.compose.ui.text.font.FontWeight



import androidx.compose.ui.text.style.TextOverflow



import androidx.compose.ui.unit.dp



import androidx.compose.ui.unit.sp



import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar



import com.movtery.zalithlauncher.R



import com.movtery.zalithlauncher.game.account.Account



import com.movtery.zalithlauncher.game.account.AccountsManager



import com.movtery.zalithlauncher.game.account.getAccountTypeName



import com.movtery.zalithlauncher.game.version.installed.Version



import com.movtery.zalithlauncher.game.version.installed.VersionsManager



import com.movtery.zalithlauncher.path.PathManager



import com.movtery.zalithlauncher.ui.components.MinecraftButton



import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle



import com.movtery.zalithlauncher.ui.screens.NormalNavKey



import com.movtery.zalithlauncher.ui.screens.content.elements.CommonVersionInfoLayout



import com.movtery.zalithlauncher.ui.screens.content.elements.PlayerFace



import com.movtery.zalithlauncher.ui.screens.content.minecraft.InstallationDownloadManager



import com.movtery.zalithlauncher.ui.screens.content.minecraft.MinecraftInstallationsScreen



import com.movtery.zalithlauncher.ui.screens.content.minecraft.MinecraftModsScreen



import com.movtery.zalithlauncher.ui.screens.content.minecraft.MinecraftNewsScreen



import com.movtery.zalithlauncher.ui.screens.content.minecraft.MinecraftProfileScreen



import com.movtery.zalithlauncher.ui.screens.content.minecraft.MinecraftSkinsScreen



import com.movtery.zalithlauncher.ui.screens.content.minecraft.MinecraftPatchNotesScreen



import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily



import androidx.lifecycle.compose.collectAsStateWithLifecycle



import com.movtery.zalithlauncher.game.versioninfo.MinecraftOfficialContentManager



import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel
import com.movtery.zalithlauncher.ui.screens.content.horizon.HorizonHomeBanner
import com.movtery.zalithlauncher.ui.screens.content.horizon.HorizonSetupDialog







/**



 * Landscape Mode Layout strictly matching Image 2 collage:



 * - Left vertical sidebar: Avatar, Username, Status, Play, Installations, Skins, Patch Notes, News, Versions, Mods, Settings



 * - Top-right: FILES & MULTIPLAYER buttons



 * - Main content: Play screen hero banner + floating bottom dock, or the respective sub-screen



 */



@Composable



fun LandscapeLauncherLayout(



    account: Account?,



    accountsList: List<Account>,



    currentVersion: Version?,



    allVersions: List<Version>,



    isRefreshingVersions: Boolean,



    selectedBottomNav: Int,



    activeTab: Int,



    onSelectTab: (bottomNav: Int, tab: Int) -> Unit,



    handlePlayClick: () -> Unit,



    handlePlayVersion: (Version) -> Unit,



    backStackViewModel: ScreenBackStackViewModel,



    navigateToVersions: (Version) -> Unit,



    onLaunchGame: (Version?) -> Unit,



    onOpenLink: (String) -> Unit



) {



    val context = LocalContext.current



    var showVersionMenu by remember { mutableStateOf(false) }
    var showHorizonSetup by remember { mutableStateOf(false) }







    // Map the active view:



    // 0: Play



    // 1: Installations



    // 2: Skins



    // 3: Patch Notes



    // 4: News



    // 5: Mods



    // 6: Settings



    val activeLandscapeIndex = when {



        selectedBottomNav == 0 -> 4 // News



        selectedBottomNav == 2 -> 5 // Mods



        selectedBottomNav == 3 -> 6 // Settings



        selectedBottomNav == 1 && activeTab == 0 -> 1 // Installations



        selectedBottomNav == 1 && activeTab == 1 -> 2 // Skins



        selectedBottomNav == 1 && activeTab == 2 -> 3 // Patch Notes



        else -> 0 // Play



    }







    val onOpenFiles: () -> Unit = {



        com.movtery.zalithlauncher.filemanager.FileManagerLauncher.launch(



            context = context,



            rootPath = PathManager.DIR_FILES_EXTERNAL.absolutePath,



            currentPath = null,



            logsDir = PathManager.DIR_LAUNCHER_LOGS.absolutePath



        )



    }







    val onOpenMultiplayer: () -> Unit = {



        backStackViewModel.mainScreen.removeAndNavigateTo(



            removes = backStackViewModel.clearBeforeNavKeys,



            screenKey = NormalNavKey.Multiplayer



        )



    }







    val customState = CubiqCustomizationManager.state
    val customColors = remember(customState.themePackId, customState.accentId, customState.customAccentHex) {
        customState.resolveColors()
    }
    val sidebarWidth by animateDpAsState(
        targetValue = if (customState.sidebarCollapsed) 58.dp else 198.dp,
        animationSpec = tween(durationMillis = 180, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "sidebarWidth"
    )
    val surfaceAlpha = (customState.cardOpacityPct.coerceIn(40, 100) / 100f)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (customState.backdrop != StageBackdrop.NONE || customState.isSeasonalEnabled)
                    Color.Transparent
                else customColors.bg
            )
    ) {
        // 1. Vertical Navigation Sidebar (Floating rounded dock when collapsed, full panel when expanded)
        val collapsedShape = RoundedCornerShape(16.dp)
        val sidebarContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .then(
                    if (customState.sidebarCollapsed) {
                        Modifier
                            .padding(
                                start = if (customState.sidebarSide == SidebarSide.LEFT) 8.dp else 4.dp,
                                end = if (customState.sidebarSide == SidebarSide.RIGHT) 8.dp else 4.dp,
                                top = 8.dp,
                                bottom = 8.dp,
                            )
                            .width(sidebarWidth)
                            .fillMaxHeight()
                            .clip(collapsedShape)
                            .background(customColors.surface.copy(alpha = surfaceAlpha.coerceAtLeast(0.88f)), collapsedShape)
                            .border(BorderStroke(1.dp, customColors.borderStrong), collapsedShape)
                            .padding(vertical = 8.dp, horizontal = 6.dp)
                    } else {
                        Modifier
                            .width(sidebarWidth)
                            .fillMaxHeight()
                            .background(customColors.surface.copy(alpha = surfaceAlpha))
                            .border(BorderStroke(1.dp, customColors.borderStrong))
                            .padding(vertical = 8.dp, horizontal = 8.dp)
                    }
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // User Header Profile Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSelectTab(3, -1) }
                    .padding(horizontal = if (customState.sidebarCollapsed) 2.dp else 8.dp, vertical = if (customState.sidebarCollapsed) 2.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (customState.sidebarCollapsed) Arrangement.Center else Arrangement.spacedBy(10.dp)
            ) {
                val cubiqSess = CubiqSessionStore.session.value
                if (account != null) {
                    PlayerFace(account = account, avatarSize = 28.dp)
                } else if (cubiqSess != null && cubiqSess.username.isNotBlank()) {
                    coil3.compose.AsyncImage(
                        model = "https://mc-heads.net/avatar/${cubiqSess.username}/64",
                        contentDescription = cubiqSess.username,
                        error = painterResource(R.drawable.ic_cubiq_player_head),
                        placeholder = painterResource(R.drawable.ic_cubiq_player_head),
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.ic_cubiq_player_head),
                        contentDescription = "Player Profile",
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }

                if (!customState.sidebarCollapsed) {
                    val activeAccountTitle = account?.username ?: CubiqSessionStore.session.value?.username ?: "Player"
                    val activeAccountSub = account?.let { "(${getAccountTypeName(it)})" }
                        ?: CubiqSessionStore.session.value?.let { "(Cubiq ID)" }
                        ?: "(No Active Account)"
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeAccountTitle,
                            color = customColors.fg,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeAccountSub,
                            color = customColors.fgMuted,
                            fontFamily = MinecraftFontFamily,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                            CubiqCustomizationManager.update { it.copy(sidebarCollapsed = true) }
                        },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            painter = painterResource(
                                if (customState.sidebarSide == SidebarSide.RIGHT) R.drawable.ic_arrow_right_rounded
                                else R.drawable.ic_arrow_left_rounded
                            ),
                            contentDescription = "Compress Sidebar",
                            tint = customColors.fgMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (customState.sidebarCollapsed) 8.dp else 6.dp))

            // Navigation rail — all 7 items stay visible at once without scrolling
            val railAccentRight = customState.sidebarSide == SidebarSide.LEFT

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val navCount = 7
                val railGap = if (maxHeight < 250.dp) 2.dp else 4.dp
                val railTile = ((maxHeight - railGap * (navCount - 1)) / navCount)
                    .coerceIn(26.dp, 42.dp)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(railGap, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                LandscapeNavButton(
                    label = "Play",
                    iconRes = R.drawable.ic_play_arrow_filled,
                    iconTint = Color(0xFF34D399),
                    isActive = activeLandscapeIndex == 0,
                    collapsed = customState.sidebarCollapsed,
                    collapsedTile = railTile,
                    expandedHeight = railTile,
                    railAccentRight = railAccentRight,
                    accentColor = customColors.accent,
                    onClick = { onSelectTab(1, -1) }
                )

                LandscapeNavButton(
                    label = "Installations",
                    iconRes = R.drawable.ic_dashboard_filled,
                    iconTint = Color(0xFF38BDF8),
                    isActive = activeLandscapeIndex == 1,
                    collapsed = customState.sidebarCollapsed,
                    collapsedTile = railTile,
                    expandedHeight = railTile,
                    railAccentRight = railAccentRight,
                    accentColor = customColors.accent,
                    onClick = { onSelectTab(1, 0) }
                )

                LandscapeNavButton(
                    label = "Skins",
                    iconRes = R.drawable.ic_checkroom,
                    iconTint = Color(0xFFC084FC),
                    isActive = activeLandscapeIndex == 2,
                    collapsed = customState.sidebarCollapsed,
                    collapsedTile = railTile,
                    expandedHeight = railTile,
                    railAccentRight = railAccentRight,
                    accentColor = customColors.accent,
                    onClick = { onSelectTab(1, 1) }
                )

                LandscapeNavButton(
                    label = "Patch Notes",
                    iconRes = R.drawable.ic_list_alt_check_outlined,
                    iconTint = Color(0xFFFBBF24),
                    isActive = activeLandscapeIndex == 3,
                    collapsed = customState.sidebarCollapsed,
                    collapsedTile = railTile,
                    expandedHeight = railTile,
                    railAccentRight = railAccentRight,
                    accentColor = customColors.accent,
                    onClick = { onSelectTab(1, 2) }
                )

                LandscapeNavButton(
                    label = "News",
                    iconRes = R.drawable.ic_article_outlined,
                    iconTint = Color(0xFFFB7185),
                    isActive = activeLandscapeIndex == 4,
                    collapsed = customState.sidebarCollapsed,
                    collapsedTile = railTile,
                    expandedHeight = railTile,
                    railAccentRight = railAccentRight,
                    accentColor = customColors.accent,
                    onClick = { onSelectTab(0, -1) }
                )

                LandscapeNavButton(
                    label = "Mods",
                    iconRes = R.drawable.ic_extension_outlined,
                    iconTint = Color(0xFF2DD4BF),
                    isActive = activeLandscapeIndex == 5,
                    collapsed = customState.sidebarCollapsed,
                    collapsedTile = railTile,
                    expandedHeight = railTile,
                    railAccentRight = railAccentRight,
                    accentColor = customColors.accent,
                    onClick = { onSelectTab(2, -1) }
                )

                LandscapeNavButton(
                    label = "Settings",
                    iconRes = R.drawable.ic_settings_filled,
                    iconTint = Color(0xFF93C5FD),
                    isActive = activeLandscapeIndex == 6,
                    collapsed = customState.sidebarCollapsed,
                    collapsedTile = railTile,
                    expandedHeight = railTile,
                    railAccentRight = railAccentRight,
                    accentColor = customColors.accent,
                    onClick = { onSelectTab(3, -1) }
                )
                }
            }

            if (customState.sidebarCollapsed) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .width(46.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(customColors.accent.copy(alpha = 0.14f))
                        .border(BorderStroke(1.dp, customColors.accent.copy(alpha = 0.55f)), RoundedCornerShape(7.dp))
                        .clickable {
                            com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                            CubiqCustomizationManager.update { it.copy(sidebarCollapsed = false) }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(
                            if (customState.sidebarSide == SidebarSide.RIGHT) R.drawable.ic_arrow_left_rounded
                            else R.drawable.ic_arrow_right_rounded
                        ),
                        contentDescription = "Expand Sidebar",
                        tint = customColors.accentText,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }



        }
        }

        if (customState.sidebarSide == SidebarSide.LEFT) {
            sidebarContent()
        }







        // 2. Main Content Area



        Box(



            modifier = Modifier



                .weight(1f)



                .fillMaxHeight()



        ) {



            when (activeLandscapeIndex) {



                // 0: Play Screen (Full Hero banner + Centered Logo + Floating Bottom Dock)



                0 -> {



                    LandscapePlayScreen(



                        currentVersion = currentVersion,



                        allVersions = allVersions,



                        account = account,



                        isRefreshingVersions = isRefreshingVersions,



                        showVersionMenu = showVersionMenu,



                        onShowVersionMenuChange = { showVersionMenu = it },



                        onPlayClick = handlePlayClick,



                        onManageInstallations = { onSelectTab(1, 0) },



                        onOpenFiles = onOpenFiles,



                        onOpenMultiplayer = onOpenMultiplayer,



                        onSelectTab = onSelectTab,
                    onOpenHorizonSetup = { showHorizonSetup = true }
                    )



                }







                // 1: Installations



                1 -> {



                    MinecraftInstallationsScreen(



                        currentVersion = currentVersion,



                        backStackViewModel = backStackViewModel,



                        navigateToVersions = navigateToVersions,



                        onLaunchGame = onLaunchGame,



                        onBackClick = { onSelectTab(1, -1) }



                    )



                }







                // 2: Skins



                2 -> {



                    MinecraftSkinsScreen(



                        account = account,



                        onBackClick = { onSelectTab(1, -1) }



                    )



                }







                // 3: Patch Notes



                3 -> {



                    MinecraftPatchNotesScreen(



                        onOpenLink = onOpenLink,



                        onBackClick = { onSelectTab(1, -1) }



                    )



                }







                // 4: News



                4 -> {



                    MinecraftNewsScreen(



                        onOpenLink = onOpenLink,



                        onBackClick = { onSelectTab(1, -1) }



                    )



                }







                // 5: Mods



                5 -> {



                    MinecraftModsScreen(



                        currentVersion = currentVersion,



                        backStackViewModel = backStackViewModel,



                        navigateToVersions = navigateToVersions,



                        onBackClick = { onSelectTab(1, -1) }



                    )



                }







                // 6: Settings



                6 -> {



                    MinecraftProfileScreen(
                        account = account,
                        backStackViewModel = backStackViewModel,
                        onBackClick = { onSelectTab(1, -1) },
                        requestedTabIndex = activeTab
                    )



                }



            }







            if (activeLandscapeIndex != 0) {



                Box(



                    modifier = Modifier



                        .align(Alignment.BottomCenter)



                        .fillMaxWidth()



                        .padding(horizontal = 16.dp, vertical = 8.dp)



                ) {



                    CompactBackgroundDownloadBar(
                        onExpand = {
                            val hState = com.movtery.zalithlauncher.game.horizon.HorizonManager.installState.value
                            if (hState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Preparing ||
                                hState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Downloading ||
                                hState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Configuring ||
                                hState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Finalizing
                            ) {
                                HorizonSetupNavState.showDialog = true
                            } else {
                                InstallationDownloadManager.showDialog()
                            }
                        }
                    )



                }



            }



        }

        if (customState.sidebarSide == SidebarSide.RIGHT) {
            sidebarContent()
        }



    }





    if (showHorizonSetup) {
        HorizonSetupDialog(
            onDismiss = { showHorizonSetup = false },
            onSetupComplete = {
                onSelectTab(1, 0)
            }
        )
    }
}







/**



 * Landscape Play Screen matching Image 2 top-left:



 * - Full hero art banner



 * - Centered Minecraft Java Edition logo



 * - Top-right FILES & MULTIPLAYER buttons



 * - Floating bottom dock with Selected Version card & Green PLAY button



 */



/**



 * Landscape Play Screen:



 * - Centered high-resolution Wilderness Bound hero art banner



 * - Centered Minecraft Java Edition logo



 * - Top-right Screen Rotation, FILES & MULTIPLAYER buttons



 * - Floating bottom dock with Selected Version card & textured Green PLAY button



 */



@Composable
fun LandscapePlayScreen(
    currentVersion: Version?,
    allVersions: List<Version>,
    account: Account?,
    isRefreshingVersions: Boolean,
    showVersionMenu: Boolean,
    onShowVersionMenuChange: (Boolean) -> Unit,
    onPlayClick: () -> Unit,
    onManageInstallations: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onSelectTab: (bottomNav: Int, tab: Int) -> Unit,
    onOpenHorizonSetup: () -> Unit = {}
) {
    val customState = CubiqCustomizationManager.state
    val customColors = remember(customState.themePackId, customState.accentId, customState.customAccentHex) {
        customState.resolveColors()
    }
    val hasMultipleVersions = allVersions.size > 1

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (customState.backdrop != StageBackdrop.NONE || customState.isSeasonalEnabled)
                    Color.Transparent
                else customColors.bg
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = 44.dp,
                    bottom = if (customState.showQuickPlayDock) 68.dp else 12.dp,
                    start = if (customState.sidebarCollapsed) 14.dp else 10.dp,
                    end = 14.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (customState.sidebarCollapsed && customState.sidebarSide == SidebarSide.LEFT && customState.showHeroCard) {
                CubiqStageAvatarPanel(
                    account = account,
                    collapsedPoseId = customState.collapsedSkinPose,
                    accentColor = customColors.accent,
                    surfaceColor = customColors.surface,
                    cornerDp = customState.cardCornerDp,
                    onOpenSkins = { onSelectTab(1, 1) },
                    heroZoom = 1.08f,
                    modifier = Modifier
                        .width(172.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                )
            }
            if (customState.showHeroCard) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
        if (!hasMultipleVersions) {
            val singleVersion = allVersions.firstOrNull() ?: currentVersion
            val pageArt = if (singleVersion != null) {
                com.movtery.zalithlauncher.game.versioninfo.VersionArtworkResolver.getArtworkForVersion(singleVersion)
            } else {
                R.drawable.art_wilderness_bound
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        when (customState.heroBannerStyle) {
                            "compact" -> Modifier.heightIn(max = 210.dp)
                            "minimal" -> Modifier.heightIn(max = 110.dp)
                            else -> Modifier.fillMaxSize()
                        }
                    )
                    .padding(top = 6.dp, bottom = 6.dp, start = 8.dp, end = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(customState.effectiveCardCorner),
                    color = customColors.surface.copy(alpha = customState.effectiveCardAlpha),
                    border = when {
                        customState.isNewYearThemeActive && customState.cardStyle != CardStyleMode.OUTLINED ->
                            BorderStroke(1.5.dp, Color(0x99FFD54F))
                        customState.isSantaThemeActive && customState.cardStyle != CardStyleMode.OUTLINED ->
                            BorderStroke(1.5.dp, Color(0x77FFD54F))
                        else -> customState.resolveCardBorder(customColors)
                    }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        coil3.compose.AsyncImage(
                            model = coil3.request.ImageRequest.Builder(LocalContext.current)
                                .data(pageArt)
                                .size(1920, 1080)
                                .build(),
                            contentDescription = "Minecraft Version Hero Artwork",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.Center
                        )

                        val isTrailsAndTales = pageArt == R.drawable.img_mc_hero_1_20 ||
                                singleVersion?.getVersionName()?.contains("1.20") == true
                        if (!isTrailsAndTales) {
                            Image(
                                painter = painterResource(R.drawable.img_mc_java_logo),
                                contentDescription = "Minecraft Java Edition",
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 16.dp)
                                    .height(64.dp)
                                    .widthIn(max = 320.dp),
                                contentScale = ContentScale.Fit
                            )
                        }

                        if (customState.isNewYearThemeActive) {
                            com.movtery.zalithlauncher.ui.components.NewYear2027CornerOrnaments(
                                modifier = Modifier.fillMaxSize()
                            )
                            com.movtery.zalithlauncher.ui.components.Minecraft2027Balloons(
                                digitPixelSize = 4.dp,
                                stringLength = 15.dp,
                                showStrings = true,
                                showCaption = false,
                                motionOn = customState.wallpaperMotionOn,
                                interactive = true,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 14.dp, top = 10.dp),
                            )
                        }

                        androidx.compose.material3.Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                                    CubiqCustomizationManager.update { it.copy(showHeroCard = false) }
                                },
                            shape = RoundedCornerShape(50),
                            color = Color(0x990E1014),
                            border = BorderStroke(1.dp, Color(0x38FFFFFF))
                        ) {
                            Text(
                                text = "Lobby Mode ✕",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        1.0f to Color(0xCC0B0C0E)
                                    )
                                )
                        )

                        if (customState.showRustCard) {
                            val heroBannerContext = androidx.compose.ui.platform.LocalContext.current
                            HorizonHomeBanner(
                                onClick = {
                                    if (com.movtery.zalithlauncher.game.horizon.HorizonManager.isInstalled(heroBannerContext)) {
                                        com.movtery.zalithlauncher.game.horizon.HorizonManager.launchHorizon(heroBannerContext)
                                    } else {
                                        onOpenHorizonSetup()
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 12.dp)
                                    .height(48.dp)
                            )
                        }
                    }
                }
            }
        } else {
            val initialVersionIndex = allVersions.indexOfFirst { it.getVersionName() == currentVersion?.getVersionName() }.takeIf { it >= 0 } ?: 0
            val landscapePagerState = rememberPagerState(
                initialPage = (5000 - (5000 % allVersions.size)) + initialVersionIndex
            ) { 10000 }

            val autoScroll = AllSettings.heroCardAutoScroll.state
            LaunchedEffect(landscapePagerState, allVersions.size, autoScroll) {
                if (!autoScroll) return@LaunchedEffect
                while (true) {
                    kotlinx.coroutines.delay(5000L)
                    if (!landscapePagerState.isScrollInProgress) {
                        landscapePagerState.animateScrollToPage(
                            page = landscapePagerState.currentPage + 1,
                            animationSpec = androidx.compose.animation.core.tween(
                                durationMillis = 750,
                                easing = androidx.compose.animation.core.FastOutSlowInEasing
                            )
                        )
                    }
                }
            }

            // Two-Way Sync: Carousel page settled -> Selected Version
            LaunchedEffect(landscapePagerState) {
                androidx.compose.runtime.snapshotFlow { landscapePagerState.settledPage }.collect { settledPage ->
                    if (allVersions.isNotEmpty()) {
                        val pageIndex = settledPage % allVersions.size
                        val pageVersion = allVersions.getOrNull(pageIndex)
                        if (pageVersion != null && pageVersion.getVersionName() != currentVersion?.getVersionName()) {
                            VersionsManager.saveVersion(pageVersion)
                        }
                    }
                }
            }

            // Two-Way Sync: Dropdown selection -> Carousel page
            LaunchedEffect(currentVersion?.getVersionName()) {
                if (currentVersion != null && allVersions.isNotEmpty()) {
                    val targetIndex = allVersions.indexOfFirst { it.getVersionName() == currentVersion.getVersionName() }
                    if (targetIndex >= 0) {
                        val currentMod = landscapePagerState.currentPage % allVersions.size
                        if (currentMod != targetIndex) {
                            var diff = (targetIndex - currentMod) % allVersions.size
                            if (diff > allVersions.size / 2) diff -= allVersions.size
                            if (diff < -allVersions.size / 2) diff += allVersions.size
                            val targetPage = landscapePagerState.currentPage + diff
                            if (targetPage != landscapePagerState.currentPage && !landscapePagerState.isScrollInProgress) {
                                landscapePagerState.animateScrollToPage(
                                    page = targetPage,
                                    animationSpec = androidx.compose.animation.core.tween(
                                        durationMillis = 600,
                                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                                    )
                                )
                            }
                        }
                    }
                }
            }


            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                HorizontalPager(
                    state = landscapePagerState,
                    contentPadding = PaddingValues(horizontal = 46.dp),
                    pageSpacing = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                ) { virtualPage ->
                    val pageIndex = virtualPage % allVersions.size
                    val pageVersion = allVersions[pageIndex]
                    val pageArt = com.movtery.zalithlauncher.game.versioninfo.VersionArtworkResolver.getArtworkForVersion(pageVersion)

                    val pageOffset = ((landscapePagerState.currentPage - virtualPage) + landscapePagerState.currentPageOffsetFraction).let { kotlin.math.abs(it) }
                    val fraction = (1f - pageOffset.coerceIn(0f, 1f))
                    val scale = 0.93f + 0.07f * fraction
                    val alpha = 0.65f + 0.35f * fraction

                    androidx.compose.material3.Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                this.alpha = alpha
                            },
                        shape = RoundedCornerShape(customState.effectiveCardCorner.coerceAtLeast(10.dp)),
                        color = customColors.surface.copy(alpha = customState.effectiveCardAlpha),
                        border = BorderStroke(
                            1.5.dp,
                            when {
                                customState.isNewYearThemeActive -> Color(0x99FFD54F)
                                customState.isSantaThemeActive -> Color(0x77FFD54F)
                                else -> customColors.borderStrong
                            }
                        )
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            coil3.compose.AsyncImage(
                                model = coil3.request.ImageRequest.Builder(LocalContext.current)
                                    .data(pageArt)
                                    .size(1920, 1080)
                                    .build(),
                                contentDescription = "Minecraft Version Hero Artwork",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center
                            )

                            val isTrailsAndTales = pageArt == R.drawable.img_mc_hero_1_20 ||
                                    pageVersion.getVersionName().contains("1.20")
                            if (!isTrailsAndTales) {
                                Image(
                                    painter = painterResource(R.drawable.img_mc_java_logo),
                                    contentDescription = "Minecraft Java Edition",
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 16.dp)
                                        .height(64.dp)
                                        .widthIn(max = 320.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }

                            if (customState.isNewYearThemeActive) {
                                com.movtery.zalithlauncher.ui.components.NewYear2027CornerOrnaments(
                                    modifier = Modifier.fillMaxSize()
                                )
                                com.movtery.zalithlauncher.ui.components.Minecraft2027Balloons(
                                    digitPixelSize = 4.dp,
                                    stringLength = 15.dp,
                                    showStrings = true,
                                    showCaption = false,
                                    motionOn = customState.wallpaperMotionOn,
                                    interactive = true,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 14.dp, top = 10.dp),
                                )
                            }

                            androidx.compose.material3.Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                                        CubiqCustomizationManager.update { it.copy(showHeroCard = false) }
                                    },
                                shape = RoundedCornerShape(50),
                                color = Color(0x990E1014),
                                border = BorderStroke(1.dp, Color(0x38FFFFFF))
                            ) {
                                Text(
                                    text = "Lobby Mode ✕",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Transparent,
                                            1.0f to Color(0xCC0B0C0E)
                                        )
                                    )
                            )

                            if (customState.showRustCard) {
                                val heroBannerContext = androidx.compose.ui.platform.LocalContext.current
                                HorizonHomeBanner(
                                    onClick = {
                                        if (com.movtery.zalithlauncher.game.horizon.HorizonManager.isInstalled(heroBannerContext)) {
                                            com.movtery.zalithlauncher.game.horizon.HorizonManager.launchHorizon(heroBannerContext)
                                        } else {
                                            onOpenHorizonSetup()
                                        }
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 12.dp)
                                        .height(48.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
            }
            } else {
                // Hero card hidden -> Show Cubiq Reimagined 3D Centered Lobby (Cards on Left & Right, 3D Character in Middle)
                CubiqLobbyCenteredStage(
                    account = account,
                    collapsedPoseId = customState.collapsedSkinPose,
                    onSelectTab = onSelectTab,
                    onOpenMultiplayer = onOpenMultiplayer,
                    onOpenCustomization = {
                        com.movtery.zalithlauncher.ui.screens.content.minecraft.CubiqSettingsNavStore.requestTabIndex(2)
                        onSelectTab(3, 2)
                    },
                    onShowHeroCard = { CubiqCustomizationManager.update { it.copy(showHeroCard = true) } },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
            if (customState.sidebarCollapsed && customState.sidebarSide == SidebarSide.RIGHT && customState.showHeroCard) {
                CubiqStageAvatarPanel(
                    account = account,
                    collapsedPoseId = customState.collapsedSkinPose,
                    accentColor = customColors.accent,
                    surfaceColor = customColors.surface,
                    cornerDp = customState.cardCornerDp,
                    onOpenSkins = { onSelectTab(1, 1) },
                    heroZoom = 1.08f,
                    modifier = Modifier
                        .width(172.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                )
            }
        }

        // Top Bar: New Year 2027 Countdown & Firework Trigger (left) + Actions (right)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 8.dp, start = 14.dp, end = 16.dp),
            horizontalArrangement = if (customState.isNewYearThemeActive) Arrangement.SpaceBetween else Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (customState.isNewYearThemeActive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    com.movtery.zalithlauncher.ui.components.NewYear2027CountdownPill(compact = true)
                    MinecraftButton(
                        onClick = {
                            com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                            com.movtery.zalithlauncher.ui.components.NewYearFireworkSalute.launch()
                        },
                        style = MinecraftButtonStyle.GREEN,
                        text = "FIREWORKS",
                        fontSize = 9.5.sp,
                        modifier = Modifier
                            .height(30.dp)
                            .widthIn(min = 84.dp),
                    )
                }
            }
            LandscapeTopRightActions(
                onOpenFiles = onOpenFiles,
                onOpenMultiplayer = onOpenMultiplayer,
            )
        }

        if (customState.showQuickPlayDock) {
        // Floating Bottom Dock (Selected Version on Left + Inline Download Bar in Middle + PLAY Button on Right)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            val dockRunningTasks by com.movtery.zalithlauncher.coroutine.TaskSystem.tasksFlow.collectAsStateWithLifecycle()
            val dockActiveInstaller by InstallationDownloadManager.activeInstaller.collectAsStateWithLifecycle()
            val dockIsPreparing by InstallationDownloadManager.isPreparing.collectAsStateWithLifecycle()
            val dockShowDialog by InstallationDownloadManager.showForegroundDialog.collectAsStateWithLifecycle()
            val dockHorizonState by com.movtery.zalithlauncher.game.horizon.HorizonManager.installState.collectAsStateWithLifecycle()
            val dockIsHorizonActive = dockHorizonState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Preparing ||
                dockHorizonState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Downloading ||
                dockHorizonState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Configuring ||
                dockHorizonState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Finalizing
            val dockHasActiveDownload = dockRunningTasks.any { it.id != com.movtery.zalithlauncher.game.account.MICROSOFT_LOGGING_TASK } ||
                ((dockActiveInstaller != null || dockIsPreparing) && !dockShowDialog) ||
                dockIsHorizonActive

            // Dock Container (shared by both Hero Card mode & Lobby mode)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntSize>(
                            dampingRatio = 0.85f,
                            stiffness = 360f
                        )
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                    // Left: Selected Version Card
                    val latestReleaseVersion by MinecraftOfficialContentManager.latestReleaseVersion.collectAsStateWithLifecycle()
                    val activeVer = currentVersion ?: allVersions.firstOrNull()
                    val mcVer = activeVer?.getVersionInfo()?.minecraftVersion
                    val verTitle = if (activeVer == null) "Latest Release" else "Selected Version"
                    val verDisplay = if (mcVer != null && activeVer != null) {
                        "${activeVer.getVersionName()} ($mcVer)"
                    } else {
                        activeVer?.getVersionName() ?: latestReleaseVersion
                    }
                    val verIconFile = activeVer?.let { com.movtery.zalithlauncher.game.version.installed.getVersionIconFile(it.getVersionPath()) }?.takeIf { it.exists() }

                    Box {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(customColors.surface.copy(alpha = 0.92f))
                                .border(BorderStroke(1.5.dp, customColors.borderStrong), RoundedCornerShape(8.dp))
                                .clickable {
                                    com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                                    onShowVersionMenuChange(true)
                                }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (verIconFile != null) {
                                coil3.compose.AsyncImage(
                                    model = verIconFile,
                                    contentDescription = "Version Icon",
                                    modifier = Modifier.size(24.dp)
                                )
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.img_minecraft),
                                    contentDescription = "Version Icon",
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Column {
                                Text(
                                    text = verTitle,
                                    color = customColors.fgMuted,
                                    fontFamily = MinecraftFontFamily,
                                    fontSize = 10.sp
                                )
                                Text(
                                    text = verDisplay,
                                    color = customColors.fg,
                                    fontFamily = MinecraftFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Icon(
                                painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                                contentDescription = null,
                                tint = customColors.fg,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Version Dropdown
                        DropdownMenu(
                            expanded = showVersionMenu,
                            onDismissRequest = { onShowVersionMenuChange(false) },
                            modifier = Modifier
                                .width(280.dp)
                                .background(Color(0xFF1C1C1E))
                                .border(BorderStroke(1.5.dp, Color(0xFF383838)), RoundedCornerShape(3.dp))
                        ) {
                            if (allVersions.isEmpty()) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Latest Release ($latestReleaseVersion)",
                                            color = Color.White,
                                            fontFamily = MinecraftFontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    onClick = {
                                        onShowVersionMenuChange(false)
                                        onManageInstallations()
                                    }
                                )
                            } else {
                                allVersions.forEach { ver ->
                                    DropdownMenuItem(
                                        colors = MenuDefaults.itemColors(textColor = Color.White, leadingIconColor = Color.White),
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                CommonVersionInfoLayout(
                                                    modifier = Modifier.weight(1f),
                                                    version = ver,
                                                    iconSize = 22.dp
                                                )
                                            }
                                        },
                                        onClick = {
                                            VersionsManager.saveVersion(ver)
                                            onShowVersionMenuChange(false)
                                        }
                                    )
                                }
                            }

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "+ Manage Installations",
                                        color = customColors.accentText,
                                        fontFamily = MinecraftFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                onClick = {
                                    onShowVersionMenuChange(false)
                                    onManageInstallations()
                                }
                            )
                        }
                    }

                    // Middle: Inline Background Download Progress Bar (both Hero Card & Lobby mode)
                    if (!dockHasActiveDownload) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = dockHasActiveDownload,
                        enter = androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.tween(300)) +
                            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(240)),
                        exit = androidx.compose.animation.shrinkHorizontally(androidx.compose.animation.core.tween(260)) +
                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)),
                        modifier = if (dockHasActiveDownload) Modifier.weight(1f) else Modifier
                    ) {
                        CompactBackgroundDownloadBar(
                            onExpand = {
                                val hState = com.movtery.zalithlauncher.game.horizon.HorizonManager.installState.value
                                if (hState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Preparing ||
                                    hState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Downloading ||
                                    hState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Configuring ||
                                    hState is com.movtery.zalithlauncher.game.horizon.HorizonManager.InstallState.Finalizing
                                ) {
                                    HorizonSetupNavState.showDialog = true
                                } else {
                                    onSelectTab(1, 0)
                                    InstallationDownloadManager.showDialog()
                                }
                            }
                        )
                    }

                    // Right: Textured Minecraft Green PLAY Button
                    MinecraftButton(
                        onClick = {
                            com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                            onPlayClick()
                        },
                        style = MinecraftButtonStyle.GREEN,
                        isLoading = isRefreshingVersions,
                        text = "PLAY",
                        fontSize = 18.sp,
                        modifier = Modifier
                            .width(200.dp)
                            .height(48.dp)
                    )
                }
        // Quick-Play Dock ends here
        }
        }
    }
}

@Composable
fun LandscapeTopRightActions(



    onOpenFiles: () -> Unit,



    onOpenMultiplayer: () -> Unit,



    modifier: Modifier = Modifier



) {



    val context = LocalContext.current



    val activity = context as? android.app.Activity







    Row(



        modifier = modifier,



        horizontalArrangement = Arrangement.spacedBy(8.dp),



        verticalAlignment = Alignment.CenterVertically



    ) {



        // AUTO SCROLL Toggle Button (Left of FILES)
        val autoScroll = AllSettings.heroCardAutoScroll.state
        MinecraftButton(
            onClick = {
                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                AllSettings.heroCardAutoScroll.save(!AllSettings.heroCardAutoScroll.getValue())
            },
            style = if (autoScroll) MinecraftButtonStyle.GREEN else MinecraftButtonStyle.STONE,
            text = if (autoScroll) "AUTO: ON" else "AUTO: OFF",
            fontSize = 11.sp,
            modifier = Modifier
                .height(32.dp)
                .widthIn(min = 72.dp)
        )



        // FILES Button



        MinecraftButton(



            onClick = {



                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()



                onOpenFiles()



            },



            style = MinecraftButtonStyle.STONE,



            text = "FILES",



            fontSize = 11.sp,



            modifier = Modifier



                .height(32.dp)



                .widthIn(min = 64.dp)



        )







        val customStateTop = CubiqCustomizationManager.state

        // Sidebar compress toggle right on Landscape Home screen
        MinecraftButton(
            onClick = {
                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                CubiqCustomizationManager.update { it.copy(sidebarCollapsed = !it.sidebarCollapsed) }
            },
            style = if (customStateTop.sidebarCollapsed) MinecraftButtonStyle.GREEN else MinecraftButtonStyle.STONE,
            text = if (customStateTop.sidebarCollapsed) "3D AVATAR: ON" else "COMPRESS BAR",
            fontSize = 10.sp,
            modifier = Modifier
                .height(32.dp)
                .widthIn(min = 84.dp)
        )

        // FRIENDS & PARTY Button
        MinecraftButton(
            onClick = {
                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                onOpenMultiplayer()
            },
            style = MinecraftButtonStyle.GREEN,
            text = "FRIENDS & PARTY",
            fontSize = 11.sp,
            modifier = Modifier
                .height(32.dp)
                .widthIn(min = 108.dp)
        )







        // Orientation Toggle Button (placed at far right edge)



        MinecraftButton(



            onClick = {



                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()



                val currentOrientation = activity?.resources?.configuration?.orientation



                if (currentOrientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {



                    activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE



                    com.movtery.zalithlauncher.setting.AllSettings.launcherOrientationLock.save("landscape")



                } else {



                    activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT



                    com.movtery.zalithlauncher.setting.AllSettings.launcherOrientationLock.save("portrait")



                }



            },



            style = MinecraftButtonStyle.STONE,



            modifier = Modifier



                .height(32.dp)



                .width(36.dp)



        ) {



            Icon(



                painter = painterResource(R.drawable.ic_screen_rotation),



                contentDescription = "Rotate Screen",



                tint = Color.White,



                modifier = Modifier.size(16.dp)



            )



        }



    }






}







/**



 * Navigation button in the left sidebar with authentic pixel icons



 */



@Composable
private fun LandscapeNavButton(
    label: String,
    iconRes: Int,
    iconTint: Color,
    isActive: Boolean,
    collapsed: Boolean = false,
    collapsedTile: Dp = 44.dp,
    expandedHeight: Dp = 38.dp,
    railAccentRight: Boolean = true,
    accentColor: Color = Color(0xFFE53935),
    onClick: () -> Unit
) {
    val themeColors = remember(
        CubiqCustomizationManager.state.themePackId,
        CubiqCustomizationManager.state.accentId,
        CubiqCustomizationManager.state.customAccentHex,
    ) {
        CubiqCustomizationManager.state.resolveColors()
    }
    val shape = RoundedCornerShape(if (collapsed) 10.dp else 8.dp)
    val iconSize = if (collapsed) 20.dp else if (expandedHeight < 33.dp) 17.dp else 19.dp

    Row(
        modifier = Modifier
            .then(
                if (collapsed) Modifier.size(collapsedTile.coerceIn(30.dp, 40.dp))
                else Modifier
                    .fillMaxWidth()
                    .height(expandedHeight.coerceIn(26.dp, 42.dp))
            )
            .clip(shape)
            .then(
                if (isActive) Modifier
                    .background(accentColor.copy(alpha = 0.24f), shape)
                    .border(
                        BorderStroke(1.5.dp, accentColor.copy(alpha = 0.85f)),
                        shape
                    )
                else Modifier
            )
            .clickable {
                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                onClick()
            }
            .padding(horizontal = if (collapsed) 0.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
        if (!collapsed) {
            Text(
                text = label,
                color = if (isActive) themeColors.fg else themeColors.fgMuted,
                fontFamily = MinecraftFontFamily,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                fontSize = if (expandedHeight < 33.dp) 11.5.sp else 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}







/**



 * Startup Unofficial Fork Notice Modal Dialog (Requirement #11)



 */



@Composable



fun ForkWarningDialog(



    onDismiss: () -> Unit,



    onDontShowAgain: () -> Unit



) {



    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {



        Box(



            modifier = Modifier



                .fillMaxWidth(0.92f)



                .clip(RoundedCornerShape(4.dp))



                .background(Color(0xFF1E1E20))



                .border(BorderStroke(1.5.dp, Color(0xFF383838)), RoundedCornerShape(4.dp))



                .padding(18.dp)



        ) {



            Column(



                modifier = Modifier.fillMaxWidth(),



                verticalArrangement = Arrangement.spacedBy(14.dp)



            ) {



                // Header with Warning Icon



                Row(



                    verticalAlignment = Alignment.CenterVertically,



                    horizontalArrangement = Arrangement.spacedBy(10.dp)



                ) {



                    Box(



                        modifier = Modifier



                            .size(32.dp)



                            .clip(RoundedCornerShape(3.dp))



                            .background(Color(0xFF3D3200))



                            .border(BorderStroke(1.dp, Color(0xFFFFCC00)), RoundedCornerShape(3.dp)),



                        contentAlignment = Alignment.Center



                    ) {



                        Icon(



                            painter = painterResource(id = R.drawable.ic_chat_info),



                            contentDescription = null,



                            tint = Color(0xFFFFCC00),



                            modifier = Modifier.size(20.dp)



                        )



                    }



                    Column {



                        Text(



                            text = "UNOFFICIAL FORK NOTICE",



                            color = Color.White,



                            fontFamily = MinecraftFontFamily,



                            fontWeight = FontWeight.Bold,



                            fontSize = 14.sp



                        )



                        Text(



                            text = "GPLv3 Open Source Attribution",



                            color = Color(0xFFAAAAAA),



                            fontFamily = MinecraftFontFamily,



                            fontSize = 10.sp



                        )



                    }



                }







                Box(



                    modifier = Modifier



                        .fillMaxWidth()



                        .height(1.dp)



                        .background(Color(0xFF333333))



                )







                // Body content



                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {



                    Text(



                        text = "Cubiq Launcher is an independent, unofficial fork of Zalith Launcher 2, licensed under the GNU General Public License v3.0 (GPLv3).",



                        color = Color(0xFFE2E2E2),



                        fontFamily = MinecraftFontFamily,



                        fontSize = 11.5.sp,



                        lineHeight = 16.sp



                    )







                    Box(



                        modifier = Modifier



                            .fillMaxWidth()



                            .clip(RoundedCornerShape(3.dp))



                            .background(Color(0xFF161618))



                            .border(BorderStroke(1.dp, Color(0xFF2E2E32)), RoundedCornerShape(3.dp))



                            .padding(10.dp)



                    ) {



                        Text(



                            text = "This launcher is NOT affiliated with, endorsed by, or supported by the original Zalith Launcher authors, Mojang Studios, or Microsoft Corporation.",



                            color = Color(0xFFFFAA00),



                            fontFamily = MinecraftFontFamily,



                            fontSize = 10.5.sp,



                            lineHeight = 15.sp



                        )



                    }







                    Text(



                        text = "All modifications and source code comply with GPLv3. For support or bug reports, please use the official Cubiq Launcher community.",



                        color = Color(0xFF888888),



                        fontFamily = MinecraftFontFamily,



                        fontSize = 10.sp,



                        lineHeight = 14.sp



                    )



                }







                Spacer(modifier = Modifier.height(2.dp))







                // Balanced Side-by-Side Action Buttons



                Row(



                    modifier = Modifier.fillMaxWidth(),



                    horizontalArrangement = Arrangement.spacedBy(10.dp)



                ) {



                    MinecraftButton(



                        onClick = onDontShowAgain,



                        text = "DON'T SHOW AGAIN",



                        style = MinecraftButtonStyle.STONE,



                        fontSize = 10.5.sp,



                        modifier = Modifier



                            .weight(1f)



                            .height(38.dp)



                    )







                    MinecraftButton(



                        onClick = onDismiss,



                        text = "I UNDERSTOOD",



                        style = MinecraftButtonStyle.GREEN,



                        fontSize = 11.sp,



                        modifier = Modifier



                            .weight(1f)



                            .height(38.dp)



                    )



                }



            }



        }



    }



}

