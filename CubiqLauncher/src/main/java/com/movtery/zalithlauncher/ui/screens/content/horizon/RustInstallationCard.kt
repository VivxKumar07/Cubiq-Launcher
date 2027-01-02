package com.movtery.zalithlauncher.ui.screens.content.horizon

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.horizon.CubiqEditionRelease
import com.movtery.zalithlauncher.game.horizon.HorizonManager
import com.movtery.zalithlauncher.ui.components.MinecraftButton
import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily

/**
 * Java / Rust Engine Selector Header (Panel F)
 * Uses official Oracle Java logo and official Rust gear/R logo instead of emojis.
 */
@Composable
fun JavaRustEngineSelector(
    selectedEngine: String, // "Java" or "Rust"
    onSelectEngine: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val customColors = com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager.state.resolveColors()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Java Button with official Oracle Java logo
        val isJava = selectedEngine == "Java"
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(4.dp))
                .background(if (isJava) customColors.accentSoft else Color(0xFF181A20))
                .border(
                    BorderStroke(
                        1.5.dp,
                        if (isJava) customColors.accent else Color(0xFF2C303B)
                    ),
                    RoundedCornerShape(4.dp)
                )
                .clickable {
                    com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                    onSelectEngine("Java")
                }
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_java),
                    contentDescription = "Java Logo",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Java",
                    color = if (isJava) customColors.accentText else Color.White,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        // Cubiq Edition Button
        val isRust = selectedEngine == "Rust"
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(4.dp))
                .background(if (isRust) customColors.accentSoft else Color(0xFF181A20))
                .border(
                    BorderStroke(
                        1.5.dp,
                        if (isRust) customColors.accent else Color(0xFF2C303B)
                    ),
                    RoundedCornerShape(4.dp)
                )
                .clickable {
                    com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                    onSelectEngine("Rust")
                }
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_cubiq_edition_logo),
                    contentDescription = "Cubiq Edition Logo",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Cubiq Edition",
                    color = if (isRust) customColors.accentText else Color.White,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

/**
 * Multi-version Cubiq Edition (Horizon Rust Rewrite) Installations Manager.
 * Lets users manage, install, configure, and launch both 26.3 (Stable) and 26.4 (Latest).
 */
@Composable
fun CubiqEditionInstallationsManager(
    onLaunchVersion: (String) -> Unit,
    onInstallVersion: (String) -> Unit,
    onRecheckVersion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val customColors = com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager.state.resolveColors()
    val installState by HorizonManager.installState.collectAsState()
    val activeSetupVersion by HorizonManager.activeSetupVersion.collectAsState()
    var refreshTick by remember { mutableIntStateOf(0) }
    val editions = HorizonManager.availableEditions

    val revision by HorizonManager.installationRevision.collectAsState()
    val installedCount = remember(refreshTick, installState, revision) {
        editions.count { HorizonManager.isInstalled(context, it.id) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "CUBIQ EDITION INSTALLATIONS",
                color = Color.White,
                fontFamily = MinecraftFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(customColors.accentSoft)
                    .border(BorderStroke(1.dp, customColors.accent.copy(alpha = 0.5f)), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "$installedCount / ${editions.size} Installed",
                    color = customColors.accentText,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                )
            }
        }

        editions.forEach { release ->
            val installed = remember(release.id, refreshTick, installState, revision) {
                HorizonManager.isInstalled(context, release.id)
            }
            val engineReady = remember(release.id, refreshTick, installState, revision) {
                HorizonManager.isEngineDownloadableOrLocal(context, release.id)
            }
            val isInstallingThis = activeSetupVersion == release.id &&
                installState !is HorizonManager.InstallState.Idle &&
                installState !is HorizonManager.InstallState.Success &&
                installState !is HorizonManager.InstallState.Failed

            RustInstallationCard(
                release = release,
                isInstalled = installed,
                engineAvailable = engineReady,
                installState = if (isInstallingThis) installState else null,
                onLaunch = { onLaunchVersion(release.id) },
                onInstall = {
                    if (engineReady) {
                        onInstallVersion(release.id)
                    } else {
                        Toast.makeText(
                            context,
                            "Install the ARM64 build with the ${release.vanillaVersion} engine.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                },
                onRecheckFiles = { onRecheckVersion(release.id) },
                onDelete = {
                    val ok = HorizonManager.deleteInstallation(context, release.id)
                    refreshTick++
                    Toast.makeText(
                        context,
                        if (ok) "Removed Cubiq Edition ${release.id}" else "Could not remove ${release.id}",
                        Toast.LENGTH_SHORT,
                    ).show()
                },
            )
        }
    }
}

/**
 * Rust Installation Card (Panel F) — supports both 26.3 and 26.4 editions side-by-side.
 */
@Composable
fun RustInstallationCard(
    onLaunch: () -> Unit,
    onRecheckFiles: () -> Unit = {},
    modifier: Modifier = Modifier,
    release: CubiqEditionRelease = HorizonManager.getRelease(HorizonManager.VANILLA_VERSION),
    isInstalled: Boolean = true,
    engineAvailable: Boolean = true,
    installState: HorizonManager.InstallState? = null,
    onInstall: () -> Unit = onRecheckFiles,
    onDelete: (() -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val onOpenSettings: () -> Unit = {
        HorizonManager.setSelectedEditionId(context, release.id)
        HorizonSettingsOverlayState.isOpen = true
    }

    val badgeColor = when {
        isInstalled -> Color(0xFF22C55E)
        !engineAvailable -> Color(0xFFF59E0B)
        release.badge == "LATEST" -> Color(0xFF38BDF8)
        else -> Color(0xFF94A3B8)
    }
    val badgeText = when {
        isInstalled -> "INSTALLED"
        !engineAvailable -> "ENGINE SOON"
        else -> release.badge
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1E2024))
            .border(
                BorderStroke(1.dp, if (isInstalled) Color(0xFF2F5E3F) else Color(0xFF33363F)),
                RoundedCornerShape(4.dp),
            )
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Icon + Title + Badge
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_cubiq_installation),
                        contentDescription = "Cubiq Edition Icon",
                        modifier = Modifier.size(38.dp)
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = release.displayName,
                                color = Color.White,
                                fontFamily = MinecraftFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(badgeColor.copy(alpha = 0.2f))
                                    .border(BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f)), RoundedCornerShape(3.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = badgeText,
                                    color = badgeColor,
                                    fontFamily = MinecraftFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.sp,
                                    maxLines = 1,
                                )
                            }
                        }

                        Text(
                            text = if (!engineAvailable && !isInstalled) {
                                "Requires the ARM64 engine build"
                            } else {
                                release.subtitle
                            },
                            color = Color(0xFF9E9E9E),
                            fontFamily = MinecraftFontFamily,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Right: Play / Install Button, Settings Button & Overflow
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isInstalled) {
                        MinecraftButton(
                            onClick = onLaunch,
                            style = MinecraftButtonStyle.GREEN,
                            modifier = Modifier
                                .height(34.dp)
                                .width(64.dp)
                        ) {
                            Text(
                                text = "Play",
                                color = Color.White,
                                fontFamily = MinecraftFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        MinecraftButton(
                            onClick = onInstall,
                            style = if (engineAvailable) MinecraftButtonStyle.GREEN else MinecraftButtonStyle.STONE,
                            modifier = Modifier
                                .height(34.dp)
                                .width(78.dp)
                        ) {
                            Text(
                                text = if (engineAvailable) "Install" else "Soon",
                                color = if (engineAvailable) Color.White else Color(0xFFFBBF24),
                                fontFamily = MinecraftFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                            )
                        }
                    }

                    // Settings Button with Gear Icon
                    MinecraftButton(
                        onClick = onOpenSettings,
                        style = MinecraftButtonStyle.STONE,
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings_filled),
                                contentDescription = "Settings",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Settings",
                                color = Color.White,
                                fontFamily = MinecraftFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Options Menu Button
                    Box {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF2B2D33))
                                .border(BorderStroke(1.dp, Color(0xFF3E414A)), RoundedCornerShape(3.dp))
                                .clickable { menuExpanded = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = "Options",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.background(Color(0xFF222428))
                        ) {
                            if (isInstalled) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Add Shortcut to Home Screen",
                                            color = Color(0xFF77DDFF),
                                            fontFamily = MinecraftFontFamily,
                                            fontSize = 12.sp
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        com.movtery.zalithlauncher.utils.ShortcutHelper.createGameShortcut(
                                            context,
                                            "Minecraft Cubiq Edition ${release.id}",
                                            true,
                                        )
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isInstalled) "Re-check files" else "Prepare resources",
                                        color = Color.White,
                                        fontFamily = MinecraftFontFamily,
                                        fontSize = 12.sp
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onRecheckFiles()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Cubiq Edition Settings",
                                        color = Color.White,
                                        fontFamily = MinecraftFontFamily,
                                        fontSize = 12.sp
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenSettings()
                                }
                            )
                            if (isInstalled && onDelete != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Delete installation",
                                            color = Color(0xFFF87171),
                                            fontFamily = MinecraftFontFamily,
                                            fontSize = 12.sp
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (installState != null) {
                val (label, progress) = when (installState) {
                    is HorizonManager.InstallState.Preparing -> "Preparing..." to 0.08f
                    is HorizonManager.InstallState.Downloading -> installState.currentItem to installState.percent
                    is HorizonManager.InstallState.Configuring -> installState.currentStep to installState.percent
                    is HorizonManager.InstallState.Finalizing -> "Finalizing installation..." to 0.96f
                    else -> "" to 0f
                }
                if (label.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = label,
                            color = Color(0xFFCCCCCC),
                            fontFamily = MinecraftFontFamily,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = Color(0xFF22C55E),
                            trackColor = Color(0xFF2D3139),
                        )
                    }
                }
            }
        }
    }
}
