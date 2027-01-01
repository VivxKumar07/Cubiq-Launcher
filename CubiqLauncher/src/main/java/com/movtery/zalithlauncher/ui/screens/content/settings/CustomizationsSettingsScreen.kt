package com.movtery.zalithlauncher.ui.screens.content.settings

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.context.copyLocalFile
import com.movtery.zalithlauncher.contract.MediaPickerContract
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.AnimatedColumn
import com.movtery.zalithlauncher.ui.components.MinecraftButton
import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle
import com.movtery.zalithlauncher.ui.components.SkinPose
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.control.mouse.CursorStylePreset
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.sound.CubiqUiAudio
import com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper
import com.movtery.zalithlauncher.ui.theme.CardStyleMode
import com.movtery.zalithlauncher.ui.theme.ClickSoundPack
import com.movtery.zalithlauncher.ui.theme.CubiqAccents
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.CubiqThemePacks
import com.movtery.zalithlauncher.ui.theme.FestiveScene
import com.movtery.zalithlauncher.ui.theme.FontManager
import com.movtery.zalithlauncher.ui.theme.LauncherUiStylePreset
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import com.movtery.zalithlauncher.ui.theme.MusicStation
import com.movtery.zalithlauncher.ui.theme.SidebarSide
import com.movtery.zalithlauncher.ui.theme.StageBackdrop
import com.movtery.zalithlauncher.ui.theme.UiSoundMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun CustomizationsSettingsScreen(
    key: NestedNavKey.Settings,
    settingsScreenKey: TitledNavKey?,
    mainScreenKey: TitledNavKey?,
) {
    BaseScreen(
        Triple(key, mainScreenKey, false),
        Triple(NormalNavKey.Settings.Customizations, settingsScreenKey, false),
    ) { isVisible ->
        AnimatedColumn(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScrollWithBar(state = rememberScrollState())
                .padding(all = 12.dp),
            isVisible = isVisible,
        ) { scope ->
            AnimatedItem(scope) { yOffset ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, yOffset.roundToPx()) }
                ) {
                    CustomizationSettingsColumn()
                }
            }
        }
    }
}

@Composable
fun CustomizationSettingsColumn(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val customState = CubiqCustomizationManager.state
    val resolvedColors = remember(customState.themePackId, customState.accentId, customState.customAccentHex) {
        customState.resolveColors()
    }
    val accent = resolvedColors.accent
    var customHexInput by remember(customState.visibleCustomAccentHex) { mutableStateOf(customState.visibleCustomAccentHex) }
    var isFullScreen by remember { mutableStateOf(AllSettings.launcherFullScreen.state) }

    val customWallpaperPicker = rememberLauncherForActivityResult(
        contract = MediaPickerContract(
            allowImages = true,
            allowVideos = false,
            allowMultiple = false,
        )
    ) { result: List<Uri>? ->
        val uri = result?.firstOrNull() ?: return@rememberLauncherForActivityResult
        CoroutineScope(Dispatchers.IO).launch {
            val outFile = File(context.filesDir, "cubiq_custom_wallpaper_${System.currentTimeMillis()}.jpg")
            runCatching {
                context.filesDir.listFiles()?.filter { it.name.startsWith("cubiq_custom_wallpaper_") }?.forEach { it.delete() }
                context.copyLocalFile(uri, outFile)
            }.onSuccess {
                withContext(Dispatchers.Main) {
                    CubiqCustomizationManager.update {
                        it.copy(
                            backdrop = StageBackdrop.CUSTOM_IMAGE,
                            customWallpaperUri = outFile.absolutePath,
                        )
                    }
                }
            }
        }
    }

    val importFontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val fontDir = File(context.filesDir, "fonts").apply { mkdirs() }
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "custom_font.ttf"
            val target = File(fontDir, name)
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                FontManager.setFont(FontManager.FONT_CUSTOM, target.absolutePath)
                Toast.makeText(context, "Loaded custom font: $name", Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(context, "Failed to load font: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val gridCols = if (isLandscape) 3 else 2

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 0. Master Seasonal Theme & Effects Switch
        CubiqSettingsCard {
            CubiqSectionHeader(
                title = "NEW YEAR 2027 SEASONAL THEME & EFFECTS",
                subtitle = "Turn 2027 pixel balloons, fireworks, confetti & champagne-gold buttons ON or OFF anytime."
            )
            CubiqSwitchRow(
                title = "New Year 2027 Theme & Effects",
                summary = if (customState.isSeasonalEnabled) {
                    "ON: Obsidian-gold UI, 2027 balloons, golden lights, fireworks & New Year chimes active"
                } else {
                    "OFF: Restored classic Cubiq emerald theme without seasonal overlays"
                },
                checked = customState.isSeasonalEnabled,
                accent = accent,
                onCheckedChange = { enabled -> CubiqCustomizationManager.setSeasonalEnabled(enabled) }
            )
        }

        // 1. One-Tap Launcher Style Presets
        CubiqSettingsCard {
            CubiqSectionHeader(
                title = "ONE-TAP LAUNCHER LAYOUTS & PRESETS",
                subtitle = "Switch effortlessly between New Year 2027 Gold, Cubiq PC Classic, Reimagined, Obsidian Glass, or Santa Holiday."
            )
            val presetItems = buildList {
                add(
                    CubiqTileData(
                        title = "New Year 2027 Gold",
                        subtitle = "Obsidian gold, 2027 balloons & fireworks",
                        selected = customState.themePackId == "new_year_2027" && customState.festiveScene == FestiveScene.NEW_YEAR,
                        tileAccent = Color(0xFFFFCA28),
                        onClick = { CubiqCustomizationManager.applyNewYearPreset() }
                    )
                )
                LauncherUiStylePreset.entries.forEach { preset ->
                    add(
                        CubiqTileData(
                            title = preset.label,
                            subtitle = preset.subtitle,
                            selected = customState.uiStylePreset == preset && customState.themePackId != "new_year_2027" && customState.themePackId != "christmas_eve",
                            tileAccent = accent,
                            onClick = { CubiqCustomizationManager.applyStylePreset(preset) }
                        )
                    )
                }
                add(
                    CubiqTileData(
                        title = "Santa Claus Holiday (Retro)",
                        subtitle = "Santa crimson, garland & snow",
                        selected = customState.themePackId == "christmas_eve" && customState.festiveScene == FestiveScene.WINTER,
                        tileAccent = Color(0xFFE53935),
                        onClick = { CubiqCustomizationManager.applyChristmasPreset() }
                    )
                )
            }
            CubiqUniformTileGrid(items = presetItems, columns = 2)
        }

        // 2. Display & Typography (Consolidated from Launcher Settings)
        CubiqSettingsCard {
            CubiqSectionHeader(
                title = "DISPLAY & TYPOGRAPHY",
                subtitle = "Fullscreen display mode and custom launcher typography packs."
            )
            CubiqSwitchRow(
                title = "Launcher Fullscreen",
                summary = "Hide Android system status & navigation bars",
                checked = isFullScreen,
                accent = accent,
                onCheckedChange = { checked ->
                    isFullScreen = checked
                    AllSettings.launcherFullScreen.save(checked)
                }
            )
            CubiqDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Launcher Font Style",
                        color = Color.White,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                    Text(
                        text = "Select preset typography or browse a .ttf / .otf file",
                        color = Color(0xFF888888),
                        fontFamily = MinecraftFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(BorderStroke(1.dp, accent), RoundedCornerShape(3.dp))
                        .clickable {
                            MinecraftSoundHelper.playClickSound()
                            importFontLauncher.launch("*/*")
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "+ BROWSE FONT",
                        color = accent,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            val fontOptions = listOf(
                Triple(FontManager.FONT_MANROPE, "Manrope SemiBold (Default)", "Modern geometric, bold and clean typography"),
                Triple(FontManager.FONT_MINECRAFT, "Minecraft Pixel", "Authentic retro Minecraft pixel font"),
                Triple(FontManager.FONT_PLUS_JAKARTA, "Plus Jakarta Sans", "Punchy geometric display typography"),
                Triple(FontManager.FONT_OUTFIT, "Outfit Bold", "Contemporary bold grotesque curves"),
                Triple(FontManager.FONT_SPACE_GROTESK, "Space Grotesk", "Bold tech & modern display style"),
                Triple(FontManager.FONT_JETBRAINS_MONO, "JetBrains Mono", "Developer monospaced font with crisp glyphs"),
                Triple(FontManager.FONT_SANS, "Modern Sans", "Clean, high-legibility sans-serif"),
                Triple(FontManager.FONT_SERIF, "Serif Classical", "Book-style elegant serif typeface"),
                Triple(FontManager.FONT_ONEPLUS, "OnePlus Sans", "Clean OxygenOS & ColorOS typography"),
                Triple(FontManager.FONT_SYSTEM, "Device Default", "Native system font active on your device"),
                Triple(FontManager.FONT_CUSTOM, "Custom Font", FontManager.customFontPath.ifBlank { "Tap to choose .ttf or .otf from storage" })
            )
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                fontOptions.forEach { (type, name, desc) ->
                    val isFontSel = FontManager.currentFontType == type
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isFontSel) accent.copy(alpha = 0.14f) else Color(0xFF242426))
                            .border(
                                BorderStroke(1.dp, if (isFontSel) accent else Color(0xFF383838)),
                                RoundedCornerShape(3.dp)
                            )
                            .clickable {
                                MinecraftSoundHelper.playClickSound()
                                if (type == FontManager.FONT_CUSTOM) {
                                    importFontLauncher.launch("*/*")
                                } else {
                                    FontManager.setFont(type, "")
                                    Toast.makeText(context, "Switched font to $name", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = name,
                                color = if (isFontSel) accent else Color.White,
                                fontFamily = MinecraftFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = desc,
                                color = if (isFontSel) Color(0xFFCCCCCC) else Color(0xFF888888),
                                fontFamily = MinecraftFontFamily,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        RadioButton(
                            selected = isFontSel,
                            onClick = {
                                MinecraftSoundHelper.playClickSound()
                                if (type == FontManager.FONT_CUSTOM) {
                                    importFontLauncher.launch("*/*")
                                } else {
                                    FontManager.setFont(type, "")
                                    Toast.makeText(context, "Switched font to $name", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = accent,
                                unselectedColor = Color(0xFF666666)
                            ),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 3. Mouse Cursor Style Changer
        CubiqSettingsCard {
            CubiqSectionHeader(
                title = "IN-GAME MOUSE CURSOR STYLE",
                subtitle = "Choose your custom virtual mouse pointer style and adjust cursor size."
            )
            val activeCursorId = AllSettings.customCursorPack.state
            val cursorRows = CursorStylePreset.entries.chunked(gridCols)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cursorRows.forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            val selected = activeCursorId == preset.id
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (selected) accent.copy(alpha = 0.16f) else Color(0xFF242426))
                                    .border(
                                        BorderStroke(1.dp, if (selected) accent else Color(0xFF383838)),
                                        RoundedCornerShape(3.dp)
                                    )
                                    .clickable {
                                        MinecraftSoundHelper.playClickSound()
                                        AllSettings.customCursorPack.save(preset.id)
                                    }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(preset.arrowDrawableRes),
                                    contentDescription = preset.id,
                                    colorFilter = preset.toColorFilter(),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = preset.id,
                                    fontFamily = MinecraftFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) accent else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(gridCols - rowPresets.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            CubiqSliderRow(
                title = "Mouse Cursor Size",
                valueText = "${AllSettings.mouseSize.state} dp",
                value = AllSettings.mouseSize.state.toFloat(),
                range = 8f..48f,
                accent = accent,
                onChange = { v -> AllSettings.mouseSize.save(v.toInt()) }
            )
        }

        // 4. Theme Packs & Accent Colors
        CubiqSettingsCard {
            CubiqSectionHeader(
                title = "THEME PACKS & ACCENT COLORS",
                subtitle = "Pick a studio palette for Cubiq, then fine-tune your accent color or enter a hex code."
            )
            val packRows = CubiqThemePacks.chunked(gridCols)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                packRows.forEach { rowPacks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPacks.forEach { pack ->
                            val selected = customState.themePackId == pack.id
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(pack.baseColors.surface)
                                    .border(
                                        BorderStroke(
                                            if (selected) 1.5.dp else 1.dp,
                                            if (selected) pack.baseColors.accent else Color(0xFF383838)
                                        ),
                                        RoundedCornerShape(3.dp)
                                    )
                                    .clickable {
                                        MinecraftSoundHelper.playClickSound()
                                        CubiqCustomizationManager.update {
                                            it.copy(
                                                themePackId = pack.id,
                                                accentId = pack.defaultAccentId,
                                                customAccentHex = "",
                                                newYearAccentOverride = it.isNewYearThemeActive && pack.id != "new_year_2027",
                                            )
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(pack.baseColors.accent)
                                    )
                                    Text(
                                        text = pack.name,
                                        color = pack.baseColors.fg,
                                        fontFamily = MinecraftFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = pack.subtitle,
                                    color = pack.baseColors.fgSubtle,
                                    fontFamily = MinecraftFontFamily,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(gridCols - rowPacks.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "ACCENT SWATCHES",
                color = Color(0xFFAAAAAA),
                fontFamily = MinecraftFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
            val swatchRows = CubiqAccents.chunked(if (isLandscape) 8 else 5)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                swatchRows.forEach { rowAccents ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowAccents.forEach { swatch ->
                            val active = customState.visibleCustomAccentHex.isBlank() && customState.visibleAccentId == swatch.id
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatch.color)
                                    .border(
                                        width = if (active) 2.5.dp else 1.dp,
                                        color = if (active) Color.White else Color(0x55FFFFFF),
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        MinecraftSoundHelper.playClickSound()
                                        customHexInput = ""
                                        CubiqCustomizationManager.update {
                                            it.copy(
                                                accentId = swatch.id,
                                                customAccentHex = "",
                                                newYearAccentOverride = it.isNewYearThemeActive,
                                            )
                                        }
                                    }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF28282A))
                        .border(
                            BorderStroke(1.dp, if (customHexInput.isNotBlank()) accent else Color(0xFF3C3C3E)),
                            RoundedCornerShape(3.dp)
                        )
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BasicTextField(
                        value = customHexInput,
                        onValueChange = { raw ->
                            customHexInput = raw.take(9)
                            val trimmed = raw.trim()
                            if (trimmed.isEmpty() || trimmed.matches(Regex("^#?[0-9A-Fa-f]{6}$"))) {
                                CubiqCustomizationManager.update {
                                    it.copy(
                                        customAccentHex = trimmed,
                                        newYearAccentOverride = trimmed.isNotEmpty() && it.isNewYearThemeActive,
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(
                            color = Color.White,
                            fontFamily = MinecraftFontFamily,
                            fontSize = 11.5.sp
                        ),
                        cursorBrush = SolidColor(accent),
                        decorationBox = { inner ->
                            if (customHexInput.isEmpty()) {
                                Text(
                                    text = "Custom Accent Hex (#RRGGBB)",
                                    color = Color(0xFF777777),
                                    fontFamily = MinecraftFontFamily,
                                    fontSize = 11.sp
                                )
                            }
                            inner()
                        }
                    )
                }
                if (customHexInput.isNotBlank()) {
                    MinecraftButton(
                        onClick = {
                            customHexInput = ""
                            CubiqCustomizationManager.update { it.copy(customAccentHex = "", newYearAccentOverride = false) }
                        },
                        style = MinecraftButtonStyle.STONE,
                        text = "CLEAR",
                        fontSize = 10.sp,
                        modifier = Modifier.width(76.dp).height(38.dp)
                    )
                }
            }
        }

        // 5. Stage Wallpapers & New Year 2027 Festive Layer
        CubiqSettingsCard {
            CubiqSectionHeader(
                title = "STAGE BACKDROP & NEW YEAR 2027 UI",
                subtitle = "Live MP4 worlds, stills, custom gallery wallpapers, fireworks, midnight lights & pixel confetti."
            )
            CubiqUniformTileGrid(
                items = StageBackdrop.entries.map { backdrop ->
                    CubiqTileData(
                        title = backdrop.label,
                        subtitle = backdrop.kind,
                        selected = customState.backdrop == backdrop,
                        tileAccent = accent,
                        onClick = {
                            if (backdrop == StageBackdrop.CUSTOM_IMAGE) {
                                customWallpaperPicker.launch(Unit)
                            } else {
                                CubiqCustomizationManager.update { it.copy(backdrop = backdrop) }
                            }
                        }
                    )
                },
                columns = gridCols
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MinecraftButton(
                    onClick = { customWallpaperPicker.launch(Unit) },
                    style = MinecraftButtonStyle.STONE,
                    text = if (customState.customWallpaperUri.isBlank()) "PICK CUSTOM IMAGE" else "CHANGE CUSTOM IMAGE",
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f).height(36.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Motion",
                        color = Color.White,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                    Switch(
                        checked = customState.wallpaperMotionOn,
                        onCheckedChange = { on ->
                            MinecraftSoundHelper.playClickSound()
                            CubiqCustomizationManager.update { it.copy(wallpaperMotionOn = on) }
                        },
                        colors = cubiqSwitchColors(accent)
                    )
                }
            }

            CubiqSliderRow(
                title = "Wallpaper Dark Dimming",
                valueText = "${customState.wallpaperDimPct}%",
                value = customState.wallpaperDimPct.toFloat(),
                range = 0f..80f,
                accent = accent,
                onChange = { v -> CubiqCustomizationManager.update { it.copy(wallpaperDimPct = v.toInt()) } }
            )

            CubiqUniformTileGrid(
                items = FestiveScene.entries.map { scene ->
                    CubiqTileData(
                        title = scene.label,
                        subtitle = "Festive Overlay",
                        selected = customState.festiveScene == scene,
                        tileAccent = accent,
                        onClick = { CubiqCustomizationManager.update { it.copy(festiveScene = scene) } }
                    )
                },
                columns = gridCols
            )

            CubiqSwitchRow(
                title = "Confetti & Snowfall Particles",
                summary = "Pixel confetti (New Year 2027) or snowfall drifting over the launcher stage",
                checked = customState.festiveSnowEnabled,
                accent = accent,
                onCheckedChange = { on -> CubiqCustomizationManager.update { it.copy(festiveSnowEnabled = on) } }
            )
        }

        // 6. Lobby Music, Click Sounds & Haptics
        run {
            val engine = CubiqUiAudio.lobbyEngine
            CubiqSettingsCard {
                CubiqSectionHeader(
                    title = "LOBBY MUSIC, CLICK SOUNDS & HAPTICS",
                    subtitle = engine?.nowPlayingTitle?.takeIf { it.isNotBlank() }?.let { "Now playing: $it" }
                        ?: "New Year 2027 Chimes, Minecraft OST, Evening Chill & sound packs."
                )
                CubiqSwitchRow(
                    title = "Enable Launcher Music",
                    summary = "Automatically play lobby music and animate your 3D avatar to the beat",
                    checked = customState.musicEnabled,
                    accent = accent,
                    onCheckedChange = { on -> CubiqCustomizationManager.update { it.copy(musicEnabled = on) } }
                )

                CubiqUniformTileGrid(
                    items = MusicStation.entries.map { station ->
                        CubiqTileData(
                            title = station.label,
                            subtitle = station.subtitle,
                            selected = customState.musicStation == station,
                            tileAccent = accent,
                            onClick = { CubiqCustomizationManager.update { it.copy(musicStation = station, musicEnabled = true) } }
                        )
                    },
                    columns = gridCols
                )

                MinecraftButton(
                    onClick = {
                        MinecraftSoundHelper.playClickSound()
                        engine?.skipNext()
                    },
                    style = if (customState.musicEnabled) MinecraftButtonStyle.GREEN else MinecraftButtonStyle.DARK,
                    text = "NEXT TRACK ▶",
                    fontSize = 10.5.sp,
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                )

                CubiqSliderRow(
                    title = "Music Volume",
                    valueText = "${customState.musicVolumePct}%",
                    value = customState.musicVolumePct.toFloat(),
                    range = 0f..100f,
                    accent = accent,
                    onChange = { v -> CubiqCustomizationManager.update { it.copy(musicVolumePct = v.toInt()) } }
                )

                CubiqDivider()
                Text(
                    text = "UI CLICK SOUND MODE",
                    color = Color(0xFFAAAAAA),
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
                CubiqUniformTileGrid(
                    items = UiSoundMode.entries.map { mode ->
                        CubiqTileData(
                            title = "Sound: ${mode.label}",
                            subtitle = "UI Clicks",
                            selected = customState.soundMode == mode,
                            tileAccent = accent,
                            onClick = { CubiqCustomizationManager.update { it.copy(soundMode = mode) } }
                        )
                    },
                    columns = 3
                )

                Text(
                    text = "CLICK SOUND PACK",
                    color = Color(0xFFAAAAAA),
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
                CubiqUniformTileGrid(
                    items = ClickSoundPack.entries.map { pack ->
                        CubiqTileData(
                            title = pack.label,
                            subtitle = "Tap to preview",
                            selected = customState.clickSoundPack == pack,
                            tileAccent = accent,
                            onClick = {
                                CubiqCustomizationManager.update { it.copy(clickSoundPack = pack) }
                            }
                        )
                    },
                    columns = gridCols
                )

                CubiqSliderRow(
                    title = "Click Sound Volume",
                    valueText = "${customState.soundVolumePct}%",
                    value = customState.soundVolumePct.toFloat(),
                    range = 0f..100f,
                    accent = accent,
                    onChange = { v -> CubiqCustomizationManager.update { it.copy(soundVolumePct = v.toInt()) } }
                )

                CubiqSwitchRow(
                    title = "UI Haptic Feedback",
                    summary = "Crisp tactile vibration pulse when interacting with launcher controls",
                    checked = customState.hapticsEnabled,
                    accent = accent,
                    onCheckedChange = { on ->
                        CubiqCustomizationManager.update { it.copy(hapticsEnabled = on) }
                        if (on) MinecraftSoundHelper.performUiHaptic()
                    }
                )
            }
        }

        // 7. PC Sidebar, 3D Stage & Card Styling
        CubiqSettingsCard {
            CubiqSectionHeader(
                title = "PC SIDEBAR, DANCING AVATAR & CARD STYLING",
                subtitle = "Compress the PC sidebar to spotlight your 3D dancing character, move sidebar left/right, and style cards."
            )
            CubiqSwitchRow(
                title = "Compress PC Sidebar (Show Dancing 3D Skin)",
                summary = "Shrinks sidebar to icons and reveals your interactive 3D avatar dancing in the stage area",
                checked = customState.sidebarCollapsed,
                accent = accent,
                onCheckedChange = { on -> CubiqCustomizationManager.update { it.copy(sidebarCollapsed = on) } }
            )

            CubiqUniformTileGrid(
                items = SidebarSide.entries.map { side ->
                    CubiqTileData(
                        title = "Sidebar: ${side.label}",
                        subtitle = "Position",
                        selected = customState.sidebarSide == side,
                        tileAccent = accent,
                        onClick = { CubiqCustomizationManager.update { it.copy(sidebarSide = side) } }
                    )
                } + SkinPose.entries.map { pose ->
                    CubiqTileData(
                        title = "Pose: ${pose.label}",
                        subtitle = "Avatar Animation",
                        selected = customState.collapsedSkinPose == pose.id,
                        tileAccent = accent,
                        onClick = { CubiqCustomizationManager.update { it.copy(collapsedSkinPose = pose.id) } }
                    )
                },
                columns = gridCols
            )

            CubiqUniformTileGrid(
                items = CardStyleMode.entries.map { mode ->
                    CubiqTileData(
                        title = mode.label,
                        subtitle = "Card Surface",
                        selected = customState.cardStyle == mode,
                        tileAccent = accent,
                        onClick = { CubiqCustomizationManager.update { it.copy(cardStyle = mode) } }
                    )
                },
                columns = 3
            )

            CubiqSliderRow(
                title = "Card Corner Radius",
                valueText = "${customState.cardCornerDp} dp",
                value = customState.cardCornerDp.toFloat(),
                range = 0f..24f,
                accent = accent,
                onChange = { v -> CubiqCustomizationManager.update { it.copy(cardCornerDp = v.toInt()) } }
            )
            CubiqSliderRow(
                title = "Card Background Opacity",
                valueText = "${customState.cardOpacityPct}%",
                value = customState.cardOpacityPct.toFloat(),
                range = 40f..100f,
                accent = accent,
                onChange = { v -> CubiqCustomizationManager.update { it.copy(cardOpacityPct = v.toInt()) } }
            )

            CubiqUniformTileGrid(
                items = listOf("hero" to "Full Hero Banner", "compact" to "Compact Banner", "minimal" to "Minimal Bar").map { (id, label) ->
                    CubiqTileData(
                        title = label,
                        subtitle = "Hero Style",
                        selected = customState.heroBannerStyle == id,
                        tileAccent = accent,
                        onClick = { CubiqCustomizationManager.update { it.copy(heroBannerStyle = id) } }
                    )
                },
                columns = 3
            )
        }

        // 8. Home Screen Section Reordering & Visibility + Reset
        CubiqSettingsCard {
            CubiqSectionHeader(
                title = "HOME SCREEN CARDS & SECTION ORDER",
                subtitle = "Hide the Hero Card for Cubiq Reimagined 3D Centered Lobby + quick cards, or reorder sections."
            )
            CubiqSwitchRow(
                title = "Cubiq Reimagined 3D Centered Lobby Cards",
                summary = "Displays shortcut cards on left & right of your 3D character when Hero Banner is hidden",
                checked = customState.showLobbyCards,
                accent = accent,
                onCheckedChange = { on -> CubiqCustomizationManager.update { it.copy(showLobbyCards = on) } }
            )

            val labels = mapOf(
                "hero" to "Main Hero Play Card",
                "rust" to "Minecraft Cubiq Edition Card",
                "news" to "News & Highlights",
                "changelog" to "What's New / Changelogs",
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                customState.homeSectionOrder.forEachIndexed { idx, id ->
                    val visible = when (id) {
                        "hero" -> customState.showHeroCard
                        "rust" -> customState.showRustCard
                        "news" -> customState.showNewsCard
                        "changelog" -> customState.showChangelogCard
                        else -> true
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF242426))
                            .border(BorderStroke(1.dp, Color(0xFF383838)), RoundedCornerShape(3.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = labels[id] ?: id,
                            color = Color.White,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CubiqSmallOrderBtn(
                                label = "UP",
                                enabled = idx > 0,
                                onClick = {
                                    MinecraftSoundHelper.playClickSound()
                                    CubiqCustomizationManager.moveHomeSection(id, -1)
                                }
                            )
                            CubiqSmallOrderBtn(
                                label = "DOWN",
                                enabled = idx < customState.homeSectionOrder.lastIndex,
                                onClick = {
                                    MinecraftSoundHelper.playClickSound()
                                    CubiqCustomizationManager.moveHomeSection(id, +1)
                                }
                            )
                            Switch(
                                checked = visible,
                                onCheckedChange = { on ->
                                    MinecraftSoundHelper.playClickSound()
                                    CubiqCustomizationManager.update { cur ->
                                        when (id) {
                                            "hero" -> cur.copy(showHeroCard = on)
                                            "rust" -> cur.copy(showRustCard = on)
                                            "news" -> cur.copy(showNewsCard = on)
                                            "changelog" -> cur.copy(showChangelogCard = on)
                                            else -> cur
                                        }
                                    }
                                },
                                colors = cubiqSwitchColors(accent)
                            )
                        }
                    }
                }
            }

            CubiqSwitchRow(
                title = "Show Quick Play Bar",
                summary = "Bottom play bar & version selector on the Play tab",
                checked = customState.showQuickPlayDock,
                accent = accent,
                onCheckedChange = { on -> CubiqCustomizationManager.update { it.copy(showQuickPlayDock = on) } }
            )

            CubiqDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MinecraftButton(
                    onClick = {
                        MinecraftSoundHelper.playClickSound()
                        CubiqCustomizationManager.update { it.copy(onboardingCompleted = false) }
                    },
                    style = MinecraftButtonStyle.STONE,
                    text = "REPLAY SETUP WIZARD",
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f).height(38.dp)
                )
                MinecraftButton(
                    onClick = {
                        MinecraftSoundHelper.playClickSound()
                        CubiqCustomizationManager.resetAll()
                    },
                    style = MinecraftButtonStyle.DARK,
                    text = "RESET ALL DEFAULTS",
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f).height(38.dp)
                )
            }
        }
    }
}

private data class CubiqTileData(
    val title: String,
    val subtitle: String,
    val selected: Boolean,
    val tileAccent: Color,
    val onClick: () -> Unit,
)

@Composable
private fun CubiqSettingsCard(
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF1E1E20))
            .border(BorderStroke(1.dp, Color(0xFF333333)), RoundedCornerShape(3.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
private fun CubiqSectionHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            color = Color.White,
            fontFamily = MinecraftFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp
        )
        Text(
            text = subtitle,
            color = Color(0xFF888888),
            fontFamily = MinecraftFontFamily,
            fontSize = 10.sp,
            lineHeight = 14.sp
        )
    }
}

@Composable
private fun CubiqUniformTileGrid(
    items: List<CubiqTileData>,
    columns: Int,
) {
    val cols = columns.coerceAtLeast(1)
    val rows = items.chunked(cols)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { item ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .height(56.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (item.selected) item.tileAccent.copy(alpha = 0.16f) else Color(0xFF242426))
                            .border(
                                BorderStroke(1.dp, if (item.selected) item.tileAccent else Color(0xFF383838)),
                                RoundedCornerShape(3.dp)
                            )
                            .clickable {
                                item.onClick()
                                MinecraftSoundHelper.playClickSound()
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = item.title,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = if (item.selected) item.tileAccent else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.subtitle,
                            fontFamily = MinecraftFontFamily,
                            fontSize = 9.5.sp,
                            color = if (item.selected) Color(0xFFCCCCCC) else Color(0xFF888888),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(cols - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CubiqSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .clickable {
                MinecraftSoundHelper.playClickSound()
                onCheckedChange(!checked)
            }
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontFamily = MinecraftFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            Text(
                text = summary,
                color = Color(0xFF888888),
                fontFamily = MinecraftFontFamily,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { on ->
                MinecraftSoundHelper.playClickSound()
                onCheckedChange(on)
            },
            colors = cubiqSwitchColors(accent)
        )
    }
}

@Composable
private fun CubiqSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = Color.White,
                fontFamily = MinecraftFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            Text(
                text = valueText,
                color = accent,
                fontFamily = MinecraftFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent.copy(alpha = 0.85f),
                inactiveTrackColor = Color(0xFF333333)
            )
        )
    }
}

@Composable
private fun CubiqSmallOrderBtn(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(if (enabled) Color(0xFF2E2E32) else Color(0xFF1C1C1E))
            .border(BorderStroke(1.dp, if (enabled) Color(0xFF444448) else Color(0xFF2A2A2D)), RoundedCornerShape(2.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) Color.White else Color(0xFF555555),
            fontFamily = MinecraftFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp
        )
    }
}

@Composable
private fun CubiqDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(0xFF2E2E30))
    )
}

@Composable
private fun cubiqSwitchColors(accent: Color) = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = accent.copy(alpha = 0.85f),
    uncheckedThumbColor = Color(0xFF888888),
    uncheckedTrackColor = Color(0xFF333333)
)
