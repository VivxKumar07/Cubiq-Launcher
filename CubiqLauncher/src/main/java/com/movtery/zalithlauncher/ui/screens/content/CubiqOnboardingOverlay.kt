package com.movtery.zalithlauncher.ui.screens.content

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.localLogin
import com.movtery.zalithlauncher.game.account.microsoftLogin
import com.movtery.zalithlauncher.social.CubiqSessionStore
import com.movtery.zalithlauncher.ui.components.MinecraftButton
import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle
import com.movtery.zalithlauncher.ui.screens.content.elements.LocalLoginDialog
import com.movtery.zalithlauncher.ui.screens.content.minecraft.ElybyLoginDialog
import com.movtery.zalithlauncher.ui.screens.content.social.CubiqAccountAuthDialog
import com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.LauncherUiStylePreset
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import com.movtery.zalithlauncher.ui.theme.StageBackdrop
import com.movtery.zalithlauncher.ui.toAndroidString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * First-time interactive setup wizard styled in authentic Cubiq Launcher dark beveled blocks.
 * Shows live theme/wallpaper changes behind the dialog and lets users customize or skip.
 */
@Composable
fun CubiqOnboardingOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val customState = CubiqCustomizationManager.state
    val colors = remember(customState.themePackId, customState.accentId, customState.customAccentHex) {
        customState.resolveColors()
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    var showCubiqAuth by remember { mutableStateOf(false) }
    var showLocalDialog by remember { mutableStateOf(false) }
    var showElybyDialog by remember { mutableStateOf(false) }
    var isLoggingInMicrosoft by remember { mutableStateOf(false) }
    var msDeviceCodeText by remember { mutableStateOf<String?>(null) }
    val cubiqSession by CubiqSessionStore.session.collectAsState()
    val mcAccount by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()

    if (showCubiqAuth) {
        CubiqAccountAuthDialog(
            onDismiss = { showCubiqAuth = false },
            onSuccess = { showCubiqAuth = false },
        )
    }

    if (showElybyDialog) {
        ElybyLoginDialog(
            onDismiss = { showElybyDialog = false },
            onSuccess = { showElybyDialog = false },
        )
    }

    if (showLocalDialog) {
        LocalLoginDialog(
            onDismissRequest = { showLocalDialog = false },
            onConfirm = { _, userName, userUUID ->
                showLocalDialog = false
                scope.launch(Dispatchers.IO) {
                    localLogin(
                        userName = userName.trim().ifEmpty { "Player" },
                        userUUID = userUUID,
                    )
                }
            },
            openLink = { url ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    })
                }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xB808080A)),
        contentAlignment = Alignment.Center,
    ) {
        // Authentic Cubiq beveled dark dialog container (no Material Expressive rounded pills)
        Box(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(min = 310.dp, max = 560.dp)
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xF518181B))
                .border(BorderStroke(1.5.dp, colors.accent.copy(alpha = 0.65f)), RoundedCornerShape(4.dp))
                .drawWithContent {
                    drawContent()
                    drawRect(
                        color = colors.accent.copy(alpha = 0.35f),
                        topLeft = Offset(0f, 0f),
                        size = Size(size.width, 2.dp.toPx()),
                    )
                    drawRect(
                        color = Color(0x88000000),
                        topLeft = Offset(0f, size.height - 2.dp.toPx()),
                        size = Size(size.width, 2.dp.toPx()),
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_cubiq_emblem),
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                            contentScale = ContentScale.Fit,
                        )
                        Column {
                            Text(
                                text = "WELCOME TO CUBIQ v1.2.1",
                                color = Color.White,
                                fontFamily = MinecraftFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                            )
                            Text(
                                text = "STEP ${step + 1} OF 3 • QUICK SETUP",
                                color = colors.accentText,
                                fontFamily = MinecraftFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF242428))
                            .border(BorderStroke(1.dp, Color(0xFF3E3E44)), RoundedCornerShape(3.dp))
                            .clickable {
                                MinecraftSoundHelper.playClickSound()
                                onFinished()
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "SKIP",
                            color = Color(0xFFD0D0D5),
                            fontFamily = MinecraftFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Step Indicator Bars (Cubiq flat pixel blocks)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..2) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(if (i <= step) colors.accent else Color(0xFF34343A))
                        )
                    }
                }

                when (step) {
                    0 -> {
                        Text(
                            text = "CHOOSE YOUR LAUNCHER STYLE",
                            color = Color.White,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                        )
                        Text(
                            text = "Pick a layout now — you can switch anytime in Settings → Customization.",
                            color = Color(0xFFAAAAAA),
                            fontFamily = MinecraftFontFamily,
                            fontSize = 11.sp,
                        )

                        // Stacked uniform cards: Cubiq PC Classic, Cubiq Reimagined (default), Cubiq Obsidian Glass
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LauncherUiStylePreset.entries.forEach { preset ->
                                val selected = customState.uiStylePreset == preset
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (selected) colors.accent.copy(alpha = 0.22f) else Color(0xFF222226))
                                        .border(
                                            BorderStroke(1.2.dp, if (selected) colors.accent else Color(0xFF3A3A40)),
                                            RoundedCornerShape(3.dp),
                                        )
                                        .clickable {
                                            MinecraftSoundHelper.playClickSound()
                                            CubiqCustomizationManager.applyStylePreset(preset)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = preset.label,
                                                color = if (selected) colors.accentText else Color.White,
                                                fontFamily = MinecraftFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp,
                                            )
                                            Text(
                                                text = preset.subtitle,
                                                color = Color(0xFFA8A8AE),
                                                fontFamily = MinecraftFontFamily,
                                                fontSize = 10.sp,
                                            )
                                        }
                                        if (selected) {
                                            Text(
                                                text = "ACTIVE",
                                                color = colors.accentText,
                                                fontFamily = MinecraftFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.5.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        CubiqOnboardingToggleRow(
                            title = "New Year 2027 Midnight Theme & Fireworks",
                            subtitle = "Pixel 2027 balloons, fireworks, golden buttons & Auld Lang Syne chimes.",
                            checked = customState.isSeasonalEnabled,
                            accent = colors.accent,
                            onToggle = { CubiqCustomizationManager.setSeasonalEnabled(!customState.isSeasonalEnabled) },
                        )
                    }

                    1 -> {
                        Text(
                            text = "LIVE BACKDROP & LOBBY MODE",
                            color = Color.White,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                        )
                        Text(
                            text = "Preview animated world videos or enable Cubiq Reimagined 3D Centered Lobby.",
                            color = Color(0xFFAAAAAA),
                            fontFamily = MinecraftFontFamily,
                            fontSize = 11.sp,
                        )

                        // Uniform 3-options-per-row grid
                        val backdropRows = listOf(
                            StageBackdrop.FIREPLACE_VIDEO,
                            StageBackdrop.CHERRY_VIDEO,
                            StageBackdrop.CAVE_VIDEO,
                            StageBackdrop.TOWN_VIDEO,
                            StageBackdrop.SCENE,
                            StageBackdrop.NONE,
                        ).chunked(3)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            backdropRows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { bd ->
                                        val selected = customState.backdrop == bd
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(if (selected) colors.accent.copy(alpha = 0.24f) else Color(0xFF222226))
                                                .border(
                                                    BorderStroke(1.2.dp, if (selected) colors.accent else Color(0xFF3A3A40)),
                                                    RoundedCornerShape(3.dp),
                                                )
                                                .clickable {
                                                    MinecraftSoundHelper.playClickSound()
                                                    CubiqCustomizationManager.update { it.copy(backdrop = bd) }
                                                }
                                                .padding(horizontal = 6.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = bd.label,
                                                    color = if (selected) colors.accentText else Color.White,
                                                    fontFamily = MinecraftFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        CubiqOnboardingToggleRow(
                            title = "Cubiq Reimagined 3D Centered Lobby",
                            subtitle = "Places your 3D character in the center with quick cards on the left and right.",
                            checked = customState.sidebarCollapsed && !customState.showHeroCard,
                            accent = colors.accent,
                            onToggle = {
                                val turnOn = !(customState.sidebarCollapsed && !customState.showHeroCard)
                                CubiqCustomizationManager.update {
                                    it.copy(sidebarCollapsed = turnOn, showHeroCard = !turnOn)
                                }
                            },
                        )
                    }

                    else -> {
                        Text(
                            text = "ACCOUNTS & READY TO PLAY",
                            color = Color.White,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                        )
                        Text(
                            text = "Sign in with Microsoft, Ely.by, Offline, or Cubiq ID — or skip and click Play anytime.",
                            color = Color(0xFFAAAAAA),
                            fontFamily = MinecraftFontFamily,
                            fontSize = 11.sp,
                        )

                        // Minecraft Account Status & All Login Options
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF222226))
                                .border(BorderStroke(1.dp, Color(0xFF3E3E44)), RoundedCornerShape(3.dp))
                                .padding(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = mcAccount?.let { "Minecraft: ${it.username} (${it.accountType})" }
                                        ?: "Minecraft Account (Optional — auto-creates 'Player' on Play)",
                                    color = if (mcAccount != null) colors.accentText else Color.White,
                                    fontFamily = MinecraftFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                )
                                msDeviceCodeText?.let { code ->
                                    Text(
                                        text = "Microsoft Code: $code",
                                        color = Color(0xFFFACC15),
                                        fontFamily = MinecraftFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MinecraftButton(
                                        onClick = {
                                            if (isLoggingInMicrosoft) return@MinecraftButton
                                            isLoggingInMicrosoft = true
                                            microsoftLogin(
                                                context = context,
                                                toWeb = { url ->
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                        })
                                                    }
                                                },
                                                backToMain = {
                                                    isLoggingInMicrosoft = false
                                                    msDeviceCodeText = null
                                                },
                                                checkIfInWebScreen = { true },
                                                updateOperation = {},
                                                showToast = { text, _ ->
                                                    Toast.makeText(context, text.toAndroidString(context), Toast.LENGTH_SHORT).show()
                                                },
                                                submitError = { err ->
                                                    isLoggingInMicrosoft = false
                                                    msDeviceCodeText = null
                                                    Toast.makeText(context, "Microsoft Login Failed: ${err.message.toAndroidString(context)}", Toast.LENGTH_LONG).show()
                                                },
                                                onSuccess = {
                                                    isLoggingInMicrosoft = false
                                                    msDeviceCodeText = null
                                                    Toast.makeText(context, "Signed into Microsoft!", Toast.LENGTH_SHORT).show()
                                                },
                                                onDeviceCode = { dc ->
                                                    msDeviceCodeText = dc.userCode
                                                },
                                            )
                                        },
                                        style = MinecraftButtonStyle.GREEN,
                                        text = if (isLoggingInMicrosoft) "WAITING..." else "MICROSOFT",
                                        fontSize = 10.sp,
                                        modifier = Modifier.weight(1f).height(34.dp),
                                    )
                                    MinecraftButton(
                                        onClick = { showElybyDialog = true },
                                        style = MinecraftButtonStyle.STONE,
                                        text = "ELY.BY",
                                        fontSize = 10.sp,
                                        modifier = Modifier.weight(1f).height(34.dp),
                                    )
                                    MinecraftButton(
                                        onClick = { showLocalDialog = true },
                                        style = MinecraftButtonStyle.STONE,
                                        text = "OFFLINE",
                                        fontSize = 10.sp,
                                        modifier = Modifier.weight(1f).height(34.dp),
                                    )
                                }
                            }
                        }

                        // Cubiq Friends & Party ID
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF222226))
                                .border(BorderStroke(1.dp, Color(0xFF3E3E44)), RoundedCornerShape(3.dp))
                                .padding(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = cubiqSession?.let { "Cubiq ID: ${it.username}" } ?: "Cubiq Friends & Party ID",
                                        color = Color.White,
                                        fontFamily = MinecraftFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                    )
                                    Text(
                                        text = cubiqSession?.let { "Unique ID: #${it.shortId()}" }
                                            ?: "Optional: Party codes, friends list & live presence",
                                        color = Color(0xFF9E9EA4),
                                        fontFamily = MinecraftFontFamily,
                                        fontSize = 10.sp,
                                    )
                                }
                                if (cubiqSession == null) {
                                    MinecraftButton(
                                        onClick = { showCubiqAuth = true },
                                        style = MinecraftButtonStyle.STONE,
                                        text = "CUBIQ ID",
                                        fontSize = 10.sp,
                                        modifier = Modifier.height(34.dp).widthIn(min = 90.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step > 0) {
                        MinecraftButton(
                            onClick = { step-- },
                            style = MinecraftButtonStyle.STONE,
                            text = "< BACK",
                            fontSize = 11.sp,
                            modifier = Modifier.height(38.dp).width(96.dp),
                        )
                    } else {
                        Spacer(Modifier.width(96.dp))
                    }

                    MinecraftButton(
                        onClick = {
                            if (step < 2) step++ else onFinished()
                        },
                        style = MinecraftButtonStyle.GREEN,
                        text = if (step < 2) "NEXT STEP >" else "ENTER LAUNCHER",
                        fontSize = 11.sp,
                        modifier = Modifier.height(38.dp).widthIn(min = 148.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CubiqOnboardingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF222226))
            .border(BorderStroke(1.dp, if (checked) accent.copy(alpha = 0.6f) else Color(0xFF3A3A40)), RoundedCornerShape(3.dp))
            .clickable {
                MinecraftSoundHelper.playClickSound()
                onToggle()
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontFamily = MinecraftFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
            Text(
                text = subtitle,
                color = Color(0xFFA0A0A6),
                fontFamily = MinecraftFontFamily,
                fontSize = 10.sp,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(2.dp))
                .background(if (checked) accent else Color(0xFF323238))
                .border(BorderStroke(1.dp, if (checked) Color.White.copy(alpha = 0.5f) else Color(0xFF55555E)), RoundedCornerShape(2.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (checked) "ON" else "OFF",
                color = Color.White,
                fontFamily = MinecraftFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
            )
        }
    }
}
