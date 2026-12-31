/*
 * Cubiq Launcher
 * Minecraft PC Launcher Initial Unpack & Dependencies Screen
 */

package com.movtery.zalithlauncher.ui.screens.splash

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.components.InstallableItem
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.FestiveLayer
import com.movtery.zalithlauncher.ui.components.MinecraftBlockCard
import com.movtery.zalithlauncher.ui.components.MinecraftButton
import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle
import com.movtery.zalithlauncher.ui.components.MinecraftPixelDonutSpinner
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.theme.CubiqColors
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.FestiveScene
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import com.movtery.zalithlauncher.viewmodel.SplashBackStackViewModel

@Composable
fun UnpackScreen(
    items: List<InstallableItem>,
    screenViewModel: SplashBackStackViewModel,
    onAgreeClick: () -> Unit = {}
) {
    BaseScreen(
        screenKey = NormalNavKey.UnpackDeps,
        currentKey = screenViewModel.splashScreen.currentKey
    ) { _ ->
        var installing by remember { mutableStateOf(false) }
        val customState = CubiqCustomizationManager.state
        val customColors = remember(customState.themePackId, customState.accentId, customState.customAccentHex) {
            customState.resolveColors()
        }
        val isNewYear = customState.isNewYearThemeActive
        val isSanta = !isNewYear && customState.isSantaThemeActive
        val isFestive = isNewYear || isSanta || customState.isSeasonalEnabled

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    when {
                        isNewYear -> Brush.verticalGradient(
                            colors = listOf(Color(0xFF0A132B), Color(0xFF070C1D), Color(0xFF040712))
                        )
                        isSanta -> Brush.verticalGradient(
                            colors = listOf(Color(0xFF1E0B0F), Color(0xFF13080B), Color(0xFF0E0608))
                        )
                        else -> Brush.verticalGradient(
                            colors = listOf(customColors.bg, customColors.inset)
                        )
                    }
                )
        ) {
            if (isFestive) {
                FestiveLayer(
                    scene = if (customState.festiveScene != FestiveScene.OFF) customState.festiveScene else FestiveScene.NEW_YEAR,
                    snow = true,
                    motionOn = true,
                    santaPalette = isSanta,
                    modifier = Modifier.fillMaxSize()
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 26.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isNewYear) {
                    item {
                        com.movtery.zalithlauncher.ui.components.HappyNewYear2027Badge(
                            accentColor = customColors.accent
                        )
                    }
                    item {
                        com.movtery.zalithlauncher.ui.components.Minecraft2027Balloons(
                            digitPixelSize = 4.5.dp,
                            stringLength = 14.dp,
                            showStrings = true,
                            showCaption = false,
                            motionOn = true,
                            interactive = true,
                        )
                    }
                } else if (isSanta) {
                    item {
                        MerryChristmasHeaderBadge(accentColor = customColors.accent)
                    }
                }

                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_mc_java_logo),
                            contentDescription = "Minecraft",
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(54.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                item {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(customColors.accentSoft)
                            .border(BorderStroke(1.dp, customColors.accent.copy(alpha = 0.7f)), RoundedCornerShape(3.dp))
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "CUBIQ SETUP",
                            color = Color.White,
                            fontFamily = MinecraftFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            textAlign = TextAlign.Center,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = customColors.accent,
                                    offset = Offset(1.5f, 1.5f),
                                    blurRadius = 0f
                                )
                            )
                        )
                    }
                }

                item {
                    MinecraftBlockCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = when {
                            isNewYear -> Color(0xCC111A30)
                            isSanta -> Color(0xCC211116)
                            else -> Color(0xFF1C1C1E)
                        },
                        borderColor = if (isNewYear || isSanta) customColors.accent.copy(alpha = 0.55f) else Color(0xFF383838)
                    ) {
                        Text(
                            modifier = Modifier.padding(10.dp),
                            text = if (installing) {
                                "Preparing Cubiq Launcher components, LWJGL libraries, and native files..."
                            } else {
                                "Cubiq prepares essential LWJGL libraries and launcher components for Minecraft: Java Edition. Java runtimes download automatically when needed."
                            },
                            color = Color(0xFFE0DADA),
                            fontFamily = MinecraftFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                items(items) { item ->
                    MinecraftTaskItem(item = item, customColors = customColors)
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    MinecraftButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        style = MinecraftButtonStyle.GREEN,
                        enabled = !installing,
                        isLoading = installing,
                        text = if (installing) "PREPARING..." else "INSTALL & PLAY",
                        onClick = {
                            installing = true
                            onAgreeClick()
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun MerryChristmasHeaderBadge(accentColor: Color) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xCC2A1014))
                .border(BorderStroke(1.dp, accentColor), RoundedCornerShape(4.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SantaToqueIcon(modifier = Modifier.size(22.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "MERRY CHRISTMAS!",
                    color = Color(0xFFFFF8F3),
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color(0xFFB71C1C),
                            offset = Offset(1.5f, 1.5f),
                            blurRadius = 0f
                        )
                    )
                )
                Text(
                    text = "CHRISTMAS MONTH EDITION",
                    color = Color(0xFFFFD54F),
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center
                )
            }
            SantaToqueIcon(modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun SantaToqueIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Red Santa hat cone body
        val hatPath = Path().apply {
            moveTo(w * 0.14f, h * 0.68f)
            quadraticTo(w * 0.36f, h * 0.12f, w * 0.78f, h * 0.20f)
            quadraticTo(w * 0.88f, h * 0.24f, w * 0.84f, h * 0.44f)
            lineTo(w * 0.68f, h * 0.36f)
            lineTo(w * 0.74f, h * 0.68f)
            close()
        }
        drawPath(hatPath, Color(0xFFD92B2B))
        // Subtle darker fold
        val shadePath = Path().apply {
            moveTo(w * 0.46f, h * 0.24f)
            lineTo(w * 0.76f, h * 0.22f)
            lineTo(w * 0.68f, h * 0.36f)
            close()
        }
        drawPath(shadePath, Color(0xFFA81818))
        // White fluffy fur cuff
        drawRoundRect(
            color = Color(0xFFFFF8F3),
            topLeft = Offset(w * 0.08f, h * 0.63f),
            size = Size(w * 0.72f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )
        // White pom-pom
        drawCircle(
            color = Color(0xFFFFF8F3),
            radius = w * 0.13f,
            center = Offset(w * 0.84f, h * 0.42f)
        )
    }
}

@Composable
private fun MinecraftTaskItem(
    item: InstallableItem,
    customColors: CubiqColors,
    modifier: Modifier = Modifier
) {
    val state by item.state.collectAsStateWithLifecycle()
    val message by item.task.taskMessage.collectAsStateWithLifecycle()

    val borderColor = when (state) {
        InstallableItem.State.FINISHED -> customColors.accent
        InstallableItem.State.RUNNING -> customColors.accentText
        else -> customColors.borderStrong
    }

    val itemNameLower = item.name.lowercase()
    val iconRes = when {
        itemNameLower.contains("internal") || itemNameLower.contains("java") || itemNameLower.contains("jre") -> R.drawable.ic_java
        itemNameLower.contains("authlib") -> R.drawable.ic_shield_auth
        itemNameLower.contains("cacio") -> R.drawable.ic_display_gui
        itemNameLower.contains("jna") || itemNameLower.contains("native") -> R.drawable.ic_chip_native
        else -> R.drawable.img_minecraft
    }

    MinecraftBlockCard(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = customColors.surface.copy(alpha = 0.92f),
        borderColor = borderColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = item.name,
                modifier = Modifier.size(28.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .animateContentSize()
            ) {
                Text(
                    text = item.name,
                    color = Color.White,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                item.summary?.let {
                    Text(
                        text = it,
                        color = Color(0xFFB5B0B0),
                        fontFamily = MinecraftFontFamily,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                if (state == InstallableItem.State.RUNNING) {
                    message?.let { taskMsg ->
                        Text(
                            text = taskMsg,
                            color = customColors.accentText,
                            fontFamily = MinecraftFontFamily,
                            fontSize = 10.5.sp,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = customColors.accent,
                        trackColor = customColors.accentSoft
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            when (state) {
                InstallableItem.State.NOT_STARTED -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_folder_zip_outlined),
                        contentDescription = null,
                        tint = Color(0xFF9E9496),
                        modifier = Modifier.size(20.dp)
                    )
                }
                InstallableItem.State.PENDING -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_update),
                        contentDescription = null,
                        tint = customColors.warning,
                        modifier = Modifier.size(20.dp)
                    )
                }
                InstallableItem.State.RUNNING -> {
                    MinecraftPixelDonutSpinner(
                        size = 20.dp,
                        baseColor = customColors.accent
                    )
                }
                InstallableItem.State.FINISHED -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = customColors.accentText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                else -> {}
            }
        }
    }
}
