package com.movtery.zalithlauncher.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class LauncherUiStylePreset(val id: String, val label: String, val subtitle: String) {
    CUBIQ_PC("cubiq_pc", "Cubiq PC Classic", "Classic emerald cards & traditional Cubiq layout"),
    CUBIQ_REIMAGINED("cubiq_reimagined", "Cubiq Reimagined", "Compressed rail + centered 3D avatar stage & cards"),
    MILLIDA("millida", "Cubiq Obsidian Glass", "Translucent glass cards, ambient stage & minimalist rail");

    companion object {
        fun fromId(id: String): LauncherUiStylePreset = entries.find { it.id == id } ?: CUBIQ_REIMAGINED
    }
}

enum class StageBackdrop(
    val id: String,
    val label: String,
    val kind: String,
    val assetKey: String,
) {
    NONE("none", "Default Launcher Wallpaper", "Default", ""),
    SCENE("pixels", "Animated Stage Scene", "Scene", ""),
    CHERRY_VIDEO("bg1", "Cherry Grove (Live Video)", "Video", "bg1"),
    CAVE_VIDEO("bg2", "Cozy Cave (Live Video)", "Video", "bg2"),
    TOWN_VIDEO("bg3", "Sunny Town (Live Video)", "Video", "bg3"),
    FIREPLACE_VIDEO("bg4", "By the Fireplace (Live Video)", "Video", "bg4"),
    GOLDEN_STILL("still_golden", "Golden Hour Ridge", "Still", "bg2"),
    CAVE_STILL("still_cave", "Lush Cave Vista", "Still", "bg3"),
    TOWN_STILL("still_town", "Minecraft Townscape", "Still", "bg4"),
    FIREPLACE_STILL("still_fire", "Hearth & Lanterns", "Still", "bg5"),
    CUSTOM_IMAGE("custom", "Custom Phone Image", "Custom", "");

    companion object {
        fun fromId(id: String): StageBackdrop = entries.find { it.id == id } ?: FIREPLACE_VIDEO
    }
}

enum class FestiveScene(val id: String, val label: String) {
    OFF("off", "Off"),
    NEW_YEAR("new_year", "New Year 2027 Fireworks & Confetti"),
    WINTER("winter", "Christmas Garland & Snow");

    companion object {
        fun fromId(id: String): FestiveScene = entries.find { it.id == id } ?: NEW_YEAR
    }
}

enum class MusicStation(val id: String, val label: String, val subtitle: String) {
    NEW_YEAR("new_year", "New Year 2027 Chimes", "Auld Lang Syne note-block & sparkling midnight chimes"),
    FESTIVE("festive", "Christmas Chiptune", "Cozy holiday chiptune medley (legacy)"),
    MOJANG("mojang", "Minecraft OST", "C418 & Lena Raine Overworld & Menu tracks"),
    AMBIENT("ambient", "Evening Chill", "Warm calm lobby ambience & gentle piano"),
    NETHER_CAVE("nether_cave", "Deep Caves & Nether", "Minecraft Nether, Ocean & Deep Dark OST"),
    CREATIVE_MENU("creative_menu", "Creative & Updates", "Minecraft Creative Mode & Wild/Trails OST"),
    SHUFFLE_ALL("shuffle_all", "All Minecraft Mix", "Rotates across Minecraft OST & New Year 2027");

    companion object {
        fun fromId(id: String): MusicStation = entries.find { it.id == id } ?: NEW_YEAR
    }
}

enum class UiSoundMode(val id: String, val label: String) {
    OFF("off", "Off"),
    IMPORTANT("important", "Important Only"),
    ALL("all", "All Interactions");

    companion object {
        fun fromId(id: String): UiSoundMode = entries.find { it.id == id } ?: ALL
    }
}

enum class ClickSoundPack(val id: String, val label: String) {
    MINECRAFT("minecraft", "Natural Minecraft Click"),
    MELIDA_XYLOBONE("melida_xylobone", "Xylobone Chime Scale"),
    MELIDA_BIT("melida_bit", "Crisp 8-Bit UI Nav"),
    MELIDA_POP("melida_pop", "Minecraft UI Pop & Pling");

    companion object {
        fun fromId(id: String): ClickSoundPack = entries.find { it.id == id } ?: when (id) {
            "crisp_pop" -> MELIDA_XYLOBONE
            "retro_chip" -> MELIDA_BIT
            "soft_tap" -> MELIDA_POP
            else -> MINECRAFT
        }
    }
}

enum class CardStyleMode(val id: String, val label: String) {
    SOLID("solid", "Solid Slate"),
    GLASS("glass", "Translucent Glass"),
    OUTLINED("outlined", "Neon Outlined"),
    PIXEL("pixel", "Minecraft Stepped");

    companion object {
        fun fromId(id: String): CardStyleMode = entries.find { it.id == id } ?: SOLID
    }
}

enum class SidebarSide(val id: String, val label: String) {
    LEFT("left", "Left Side"),
    RIGHT("right", "Right Side");

    companion object {
        fun fromId(id: String): SidebarSide = entries.find { it.id == id } ?: LEFT
    }
}

@Immutable
data class CubiqColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val raised: Color,
    val inset: Color,
    val fg: Color,
    val fgMuted: Color,
    val fgSubtle: Color,
    val fgFaint: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val accentText: Color,
    val border: Color,
    val borderStrong: Color,
    val danger: Color,
    val warning: Color,
    val info: Color,
    val dark: Boolean,
    val pedestalTop: Color,
    val pedestalSide: Color,
    val pedestalAccent: Color,
)

@Immutable
data class CubiqThemePack(
    val id: String,
    val name: String,
    val subtitle: String,
    val defaultAccentId: String,
    val baseColors: CubiqColors,
)

@Immutable
data class CubiqAccent(val id: String, val label: String, val color: Color)

val CubiqAccents: List<CubiqAccent> = listOf(
    CubiqAccent("new_year_gold", "Champagne Gold", Color(0xFFFFCA28)),
    CubiqAccent("new_year_cyan", "Midnight Cyan", Color(0xFF29D3F5)),
    CubiqAccent("emerald", "Creeper Green", Color(0xFF5EC64D)),
    CubiqAccent("christmas_red", "Holly Crimson", Color(0xFFE53935)),
    CubiqAccent("christmas_gold", "Starlight Gold", Color(0xFFF5C93B)),
    CubiqAccent("pine_green", "Winter Pine", Color(0xFF2E9F5E)),
    CubiqAccent("lime", "Slime Lime", Color(0xFF9BD628)),
    CubiqAccent("teal", "Prismarine", Color(0xFF22C7A9)),
    CubiqAccent("cyan", "Diamond Cyan", Color(0xFF2CB6E8)),
    CubiqAccent("blue", "Lapis Blue", Color(0xFF4C8DFF)),
    CubiqAccent("indigo", "Sculk Indigo", Color(0xFF6C6BFF)),
    CubiqAccent("purple", "Amethyst", Color(0xFF9B6BFF)),
    CubiqAccent("pink", "Cherry Pink", Color(0xFFFF6BAA)),
    CubiqAccent("red", "Redstone", Color(0xFFFF5A52)),
    CubiqAccent("orange", "Blaze Orange", Color(0xFFF5923B)),
    CubiqAccent("mint", "Oxidized Copper", Color(0xFF5FE0B0)),
    CubiqAccent("sky", "Allay Sky", Color(0xFF6FC3FF)),
    CubiqAccent("silver", "Iron Silver", Color(0xFFBFC7CF)),
)

val CubiqThemePacks: List<CubiqThemePack> = listOf(
    CubiqThemePack(
        id = "new_year_2027",
        name = "New Year 2027 Gold",
        subtitle = "Obsidian champagne gold + warm lantern glow, 2027 balloons & fireworks",
        defaultAccentId = "new_year_gold",
        baseColors = CubiqColors(
            bg = Color(0xFF120E06),
            surface = Color(0xFF1C1509),
            surface2 = Color(0xFF271E0D),
            raised = Color(0xFF342812),
            inset = Color(0xFF0A0803),
            fg = Color(0xFFFFFBF0),
            fgMuted = Color(0xD8FFFBF0),
            fgSubtle = Color(0xB3F5E6C4),
            fgFaint = Color(0x8CD9C498),
            accent = Color(0xFFFFCA28),
            accentSoft = Color(0x36FFCA28),
            onAccent = Color(0xFF1C1200),
            accentText = Color(0xFFFFE066),
            border = Color(0x38FFD54F),
            borderStrong = Color(0x78FFD54F),
            danger = Color(0xFFFF6B5E),
            warning = Color(0xFFFFD54F),
            info = Color(0xFF8BE8FF),
            dark = true,
            pedestalTop = Color(0xFFC89B2E),
            pedestalSide = Color(0xFF594112),
            pedestalAccent = Color(0xFFFFE066),
        ),
    ),
    CubiqThemePack(
        id = "christmas_eve",
        name = "Santa Claus Holiday",
        subtitle = "Warm Santa crimson suit + snow fur trim & golden lantern glow",
        defaultAccentId = "christmas_red",
        baseColors = CubiqColors(
            bg = Color(0xFF160B0E),
            surface = Color(0xFF211116),
            surface2 = Color(0xFF2D171E),
            raised = Color(0xFF3A1F28),
            inset = Color(0xFF0E0709),
            fg = Color(0xFFFFF8F3),
            fgMuted = Color(0xD4FFF8F3),
            fgSubtle = Color(0xABFFF8F3),
            fgFaint = Color(0x82FFF8F3),
            accent = Color(0xFFD92B2B),
            accentSoft = Color(0x33D92B2B),
            onAccent = Color(0xFFFFFFFF),
            accentText = Color(0xFFFF7A75),
            border = Color(0x30FFD56B),
            borderStrong = Color(0x5CEEC15A),
            danger = Color(0xFFFF6B5E),
            warning = Color(0xFFFFD54F),
            info = Color(0xFF8BE8FF),
            dark = true,
            pedestalTop = Color(0xFFFFF9F5),
            pedestalSide = Color(0xFF9E1A1A),
            pedestalAccent = Color(0xFFFFD54F),
        ),
    ),
    CubiqThemePack(
        id = "cubiq_classic",
        name = "Cubiq Emerald",
        subtitle = "Obsidian charcoal + classic emerald green glow",
        defaultAccentId = "emerald",
        baseColors = CubiqColors(
            bg = Color(0xFF121417),
            surface = Color(0xFF191C21),
            surface2 = Color(0xFF22262C),
            raised = Color(0xFF2A2E36),
            inset = Color(0xFF0D0F12),
            fg = Color(0xFFEDEFEE),
            fgMuted = Color(0xCCEDEFEE),
            fgSubtle = Color(0xA8EDEFEE),
            fgFaint = Color(0x85EDEFEE),
            accent = Color(0xFF22C55E),
            accentSoft = Color(0x2222C55E),
            onAccent = Color(0xFF06200E),
            accentText = Color(0xFF4ADE80),
            border = Color(0x18FFFFFF),
            borderStrong = Color(0x2EFFFFFF),
            danger = Color(0xFFFF6B5E),
            warning = Color(0xFFF5AA38),
            info = Color(0xFF6AA9E9),
            dark = true,
            pedestalTop = Color(0xFF4CA83B),
            pedestalSide = Color(0xFF5B3F2B),
            pedestalAccent = Color(0xFF7BE868),
        ),
    ),
    CubiqThemePack(
        id = "obsidian_cobalt",
        name = "Obsidian Cobalt",
        subtitle = "Midnight obsidian slate + electric sapphire glow",
        defaultAccentId = "blue",
        baseColors = CubiqColors(
            bg = Color(0xFF0E131D),
            surface = Color(0xFF161E2E),
            surface2 = Color(0xFF1F2A3E),
            raised = Color(0xFF283650),
            inset = Color(0xFF0A0E16),
            fg = Color(0xFFEEF3FC),
            fgMuted = Color(0xCCEEF3FC),
            fgSubtle = Color(0xA6EEF3FC),
            fgFaint = Color(0x80EEF3FC),
            accent = Color(0xFF4C8DFF),
            accentSoft = Color(0x264C8DFF),
            onAccent = Color(0xFFFFFFFF),
            accentText = Color(0xFF75A9FF),
            border = Color(0x18D8E6FF),
            borderStrong = Color(0x33D8E6FF),
            danger = Color(0xFFFF6B5E),
            warning = Color(0xFFF5AA38),
            info = Color(0xFF2CB6E8),
            dark = true,
            pedestalTop = Color(0xFF2B4C7E),
            pedestalSide = Color(0xFF182742),
            pedestalAccent = Color(0xFF5CE1FF),
        ),
    ),
    CubiqThemePack(
        id = "nether_forge",
        name = "Nether Forge",
        subtitle = "Basalt ember dark + crimson glow",
        defaultAccentId = "red",
        baseColors = CubiqColors(
            bg = Color(0xFF171112),
            surface = Color(0xFF211819),
            surface2 = Color(0xFF2B2022),
            raised = Color(0xFF342628),
            inset = Color(0xFF110C0D),
            fg = Color(0xFFF7ECEB),
            fgMuted = Color(0xCCF7ECEB),
            fgSubtle = Color(0xA6F7ECEB),
            fgFaint = Color(0x80F7ECEB),
            accent = Color(0xFFFF5A52),
            accentSoft = Color(0x26FF5A52),
            onAccent = Color(0xFF260505),
            accentText = Color(0xFFFF7A6B),
            border = Color(0x18FFD4C8),
            borderStrong = Color(0x33FFD4C8),
            danger = Color(0xFFFF6B5E),
            warning = Color(0xFFFFB020),
            info = Color(0xFF6AA9E9),
            dark = true,
            pedestalTop = Color(0xFF9C2926),
            pedestalSide = Color(0xFF4C1C1B),
            pedestalAccent = Color(0xFFFF8F3D),
        ),
    ),
    CubiqThemePack(
        id = "end_void",
        name = "End Void",
        subtitle = "Deep obsidian + amethyst chorus rays",
        defaultAccentId = "purple",
        baseColors = CubiqColors(
            bg = Color(0xFF12101A),
            surface = Color(0xFF1B1826),
            surface2 = Color(0xFF252134),
            raised = Color(0xFF2F2A42),
            inset = Color(0xFF0C0A12),
            fg = Color(0xFFF2EEFC),
            fgMuted = Color(0xCCF2EEFC),
            fgSubtle = Color(0xA6F2EEFC),
            fgFaint = Color(0x80F2EEFC),
            accent = Color(0xFF9B6BFF),
            accentSoft = Color(0x269B6BFF),
            onAccent = Color(0xFF140826),
            accentText = Color(0xFFB591FF),
            border = Color(0x1AE2D4FF),
            borderStrong = Color(0x33E2D4FF),
            danger = Color(0xFFFF6B5E),
            warning = Color(0xFFF5C93B),
            info = Color(0xFF6FC3FF),
            dark = true,
            pedestalTop = Color(0xFFDBD098),
            pedestalSide = Color(0xFF4A3566),
            pedestalAccent = Color(0xFFC87CFF),
        ),
    ),
    CubiqThemePack(
        id = "cherry_grove",
        name = "Cherry Grove",
        subtitle = "Twilight slate + sakura blossom rays",
        defaultAccentId = "pink",
        baseColors = CubiqColors(
            bg = Color(0xFF18141A),
            surface = Color(0xFF221C24),
            surface2 = Color(0xFF2D2530),
            raised = Color(0xFF382D3B),
            inset = Color(0xFF120E14),
            fg = Color(0xFFFAF0F6),
            fgMuted = Color(0xCCFAF0F6),
            fgSubtle = Color(0xA6FAF0F6),
            fgFaint = Color(0x80FAF0F6),
            accent = Color(0xFFFF6BAA),
            accentSoft = Color(0x26FF6BAA),
            onAccent = Color(0xFF290616),
            accentText = Color(0xFFFF8BC0),
            border = Color(0x18FFE0F0),
            borderStrong = Color(0x33FFE0F0),
            danger = Color(0xFFFF6B5E),
            warning = Color(0xFFF5C93B),
            info = Color(0xFF6FC3FF),
            dark = true,
            pedestalTop = Color(0xFF5EB553),
            pedestalSide = Color(0xFF664538),
            pedestalAccent = Color(0xFFFF9BD0),
        ),
    ),
    CubiqThemePack(
        id = "deep_sculk",
        name = "Deep Dark Sculk",
        subtitle = "Ancient city slate + soul cyan pulse",
        defaultAccentId = "teal",
        baseColors = CubiqColors(
            bg = Color(0xFF0D1417),
            surface = Color(0xFF131E22),
            surface2 = Color(0xFF1A292E),
            raised = Color(0xFF22343B),
            inset = Color(0xFF090E10),
            fg = Color(0xFFE7F5F7),
            fgMuted = Color(0xCCE7F5F7),
            fgSubtle = Color(0xA6E7F5F7),
            fgFaint = Color(0x80E7F5F7),
            accent = Color(0xFF22C7A9),
            accentSoft = Color(0x2622C7A9),
            onAccent = Color(0xFF03211C),
            accentText = Color(0xFF42E5C7),
            border = Color(0x189CF2FF),
            borderStrong = Color(0x339CF2FF),
            danger = Color(0xFFFF6B5E),
            warning = Color(0xFFF5AA38),
            info = Color(0xFF2CB6E8),
            dark = true,
            pedestalTop = Color(0xFF144B53),
            pedestalSide = Color(0xFF0C222A),
            pedestalAccent = Color(0xFF4AF2DA),
        ),
    ),
    CubiqThemePack(
        id = "solaris_daylight",
        name = "Solaris Daylight",
        subtitle = "Clean warm stone + daylight sky",
        defaultAccentId = "blue",
        baseColors = CubiqColors(
            bg = Color(0xFFF0F2EE),
            surface = Color(0xFFFFFFFF),
            surface2 = Color(0xFFE7EAE4),
            raised = Color(0xFFFFFFFF),
            inset = Color(0xFFDDE2D9),
            fg = Color(0xFF171D19),
            fgMuted = Color(0xCC171D19),
            fgSubtle = Color(0x99171D19),
            fgFaint = Color(0x73171D19),
            accent = Color(0xFF3A82F6),
            accentSoft = Color(0x1E3A82F6),
            onAccent = Color(0xFFFFFFFF),
            accentText = Color(0xFF2563EB),
            border = Color(0x1A171D19),
            borderStrong = Color(0x33171D19),
            danger = Color(0xFFDC3E34),
            warning = Color(0xFFC47A12),
            info = Color(0xFF2563EB),
            dark = false,
            pedestalTop = Color(0xFF56BA47),
            pedestalSide = Color(0xFF7B573C),
            pedestalAccent = Color(0xFF83E86E),
        ),
    ),
)

@Immutable
data class CubiqCustomizationState(
    val uiStylePreset: LauncherUiStylePreset = LauncherUiStylePreset.CUBIQ_REIMAGINED,
    val themePackId: String = "new_year_2027",
    val accentId: String = "new_year_gold",
    val customAccentHex: String = "",
    val newYearAccentOverride: Boolean = false,
    val backdrop: StageBackdrop = StageBackdrop.FIREPLACE_VIDEO,
    val customWallpaperUri: String = "",
    val wallpaperMotionOn: Boolean = true,
    val wallpaperDimPct: Int = 35,
    val festiveScene: FestiveScene = FestiveScene.NEW_YEAR,
    val festiveSnowEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicStation: MusicStation = MusicStation.NEW_YEAR,
    val musicVolumePct: Int = 45,
    val soundMode: UiSoundMode = UiSoundMode.ALL,
    val clickSoundPack: ClickSoundPack = ClickSoundPack.MINECRAFT,
    val soundVolumePct: Int = 80,
    val hapticsEnabled: Boolean = true,
    val sidebarCollapsed: Boolean = false,
    val sidebarSide: SidebarSide = SidebarSide.LEFT,
    val collapsedSkinPose: String = "dance",
    val cardCornerDp: Int = 10,
    val cardOpacityPct: Int = 88,
    val cardStyle: CardStyleMode = CardStyleMode.GLASS,
    val heroBannerStyle: String = "hero", // "hero" | "compact" | "minimal"
    val showHeroCard: Boolean = true,
    val showNewsCard: Boolean = true,
    val showChangelogCard: Boolean = true,
    val showRustCard: Boolean = true,
    val showQuickPlayDock: Boolean = true,
    val showLobbyCards: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val homeSectionOrder: List<String> = listOf("hero", "rust", "news", "changelog"),
) {
    val isSeasonalEnabled: Boolean
        get() = festiveScene != FestiveScene.OFF || festiveSnowEnabled || themePackId == "new_year_2027" || themePackId == "christmas_eve"

    val isNewYearThemeActive: Boolean
        get() = themePackId == "new_year_2027" || festiveScene == FestiveScene.NEW_YEAR

    val useNewYearDefaultAccent: Boolean
        get() = isNewYearThemeActive && !newYearAccentOverride

    val visibleAccentId: String
        get() = if (useNewYearDefaultAccent) "new_year_gold" else accentId

    val visibleCustomAccentHex: String
        get() = if (useNewYearDefaultAccent) "" else customAccentHex

    val isSantaThemeActive: Boolean
        get() = themePackId == "christmas_eve" || (festiveScene == FestiveScene.WINTER && accentId == "christmas_red")
    fun resolveColors(): CubiqColors {
        val activePack = if (isNewYearThemeActive) "new_year_2027" else themePackId
        val pack = CubiqThemePacks.firstOrNull { it.id == activePack } ?: CubiqThemePacks.first()
        val parsedCustom = visibleCustomAccentHex.trim().takeIf { it.isNotEmpty() }?.let { hex ->
            runCatching {
                val clean = hex.removePrefix("#")
                if (clean.length == 6) Color(0xFF000000 or clean.toLong(16)) else null
            }.getOrNull()
        }
        val accentColor = parsedCustom
            ?: CubiqAccents.firstOrNull { it.id == visibleAccentId }?.color
            ?: pack.baseColors.accent
        val onAccent = if (accentColor.luminance() > 0.42f) Color(0xFF06200E) else Color.White
        val accentText = if (pack.baseColors.dark) accentColor else blendSrgb(accentColor, Color.Black, 0.72f)
        return pack.baseColors.copy(
            accent = accentColor,
            accentSoft = accentColor.copy(alpha = if (pack.baseColors.dark) 0.18f else 0.14f),
            onAccent = onAccent,
            accentText = accentText,
            pedestalAccent = accentColor,
        )
    }

    val effectiveCardCorner: Dp get() = (if (cardStyle == CardStyleMode.PIXEL) 2 else cardCornerDp.coerceIn(0, 26)).dp
    val effectiveCardAlpha: Float
        get() = when (cardStyle) {
            CardStyleMode.SOLID -> 0.96f
            CardStyleMode.GLASS -> (cardOpacityPct.coerceIn(30, 92) / 100f)
            CardStyleMode.OUTLINED -> (cardOpacityPct.coerceIn(30, 72) / 100f)
            CardStyleMode.PIXEL -> (cardOpacityPct.coerceIn(40, 100) / 100f)
        }

    fun resolveCardBorder(colors: CubiqColors): androidx.compose.foundation.BorderStroke {
        return when (cardStyle) {
            CardStyleMode.OUTLINED -> androidx.compose.foundation.BorderStroke(1.8.dp, colors.accent.copy(alpha = 0.85f))
            CardStyleMode.PIXEL -> androidx.compose.foundation.BorderStroke(2.dp, colors.borderStrong)
            CardStyleMode.GLASS -> androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            CardStyleMode.SOLID -> androidx.compose.foundation.BorderStroke(1.dp, colors.borderStrong)
        }
    }
}

fun blendSrgb(a: Color, b: Color, shareA: Float): Color {
    val s = shareA.coerceIn(0f, 1f)
    val r = 1f - s
    return Color(
        red = a.red * s + b.red * r,
        green = a.green * s + b.green * r,
        blue = a.blue * s + b.blue * r,
        alpha = a.alpha * s + b.alpha * r,
    )
}

object CubiqCustomizationManager {
    private const val PREFS_NAME = "cubiq_customizations_v1"
    private var prefs: SharedPreferences? = null

    var state by mutableStateOf(CubiqCustomizationState())
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        val orderRaw = p.getString("home_order", "hero,rust,news,changelog").orEmpty()
        val parsedOrder = orderRaw.split(",").filter { it.isNotBlank() }.ifEmpty { listOf("hero", "rust", "news", "changelog") }
        val migrationVer = p.getInt("seasonal_migration_ver", 0)
        val rawThemePack = p.getString("theme_pack", "new_year_2027") ?: "new_year_2027"
        val rawAccentId = p.getString("accent_id", "new_year_gold") ?: "new_year_gold"
        val rawScene = FestiveScene.fromId(p.getString("festive_scene", FestiveScene.NEW_YEAR.id) ?: FestiveScene.NEW_YEAR.id)
        val rawStation = MusicStation.fromId(p.getString("music_station", MusicStation.NEW_YEAR.id) ?: MusicStation.NEW_YEAR.id)

        // Automatically upgrade users coming from the old Christmas season default to New Year 2027
        val shouldMigrateTo2027 = migrationVer < 2027
        val finalThemePack = if (shouldMigrateTo2027 && rawThemePack == "christmas_eve") "new_year_2027" else rawThemePack
        val finalAccentId = if (shouldMigrateTo2027 && (rawAccentId == "christmas_red" || rawAccentId == "christmas_gold")) "new_year_gold" else rawAccentId
        val finalScene = if (shouldMigrateTo2027 && rawScene == FestiveScene.WINTER) FestiveScene.NEW_YEAR else rawScene
        val finalStation = if (shouldMigrateTo2027 && rawStation == MusicStation.FESTIVE) MusicStation.NEW_YEAR else rawStation

        state = CubiqCustomizationState(
            uiStylePreset = LauncherUiStylePreset.fromId(p.getString("ui_preset", LauncherUiStylePreset.CUBIQ_REIMAGINED.id) ?: LauncherUiStylePreset.CUBIQ_REIMAGINED.id),
            themePackId = finalThemePack,
            accentId = finalAccentId,
            customAccentHex = p.getString("custom_accent_hex", "") ?: "",
            newYearAccentOverride = p.getBoolean("new_year_accent_override", false),
            backdrop = StageBackdrop.fromId(p.getString("backdrop", StageBackdrop.FIREPLACE_VIDEO.id) ?: StageBackdrop.FIREPLACE_VIDEO.id),
            customWallpaperUri = p.getString("custom_wallpaper_uri", "") ?: "",
            wallpaperMotionOn = p.getBoolean("wallpaper_motion", true),
            wallpaperDimPct = p.getInt("wallpaper_dim", 35),
            festiveScene = finalScene,
            festiveSnowEnabled = p.getBoolean("festive_snow", true),
            musicEnabled = p.getBoolean("music_enabled", true),
            musicStation = finalStation,
            musicVolumePct = p.getInt("music_volume", 45),
            soundMode = UiSoundMode.fromId(p.getString("sound_mode", UiSoundMode.ALL.id) ?: UiSoundMode.ALL.id),
            clickSoundPack = ClickSoundPack.fromId(p.getString("click_pack", ClickSoundPack.MINECRAFT.id) ?: ClickSoundPack.MINECRAFT.id),
            soundVolumePct = p.getInt("sound_volume", 80),
            hapticsEnabled = p.getBoolean("haptics", true),
            sidebarCollapsed = p.getBoolean("sidebar_collapsed", false),
            sidebarSide = SidebarSide.fromId(p.getString("sidebar_side", SidebarSide.LEFT.id) ?: SidebarSide.LEFT.id),
            collapsedSkinPose = p.getString("collapsed_skin_pose", "dance") ?: "dance",
            cardCornerDp = p.getInt("card_corner_dp", 10),
            cardOpacityPct = p.getInt("card_opacity_pct", 88),
            cardStyle = CardStyleMode.fromId(p.getString("card_style", CardStyleMode.GLASS.id) ?: CardStyleMode.GLASS.id),
            heroBannerStyle = p.getString("hero_banner_style", "hero") ?: "hero",
            showHeroCard = p.getBoolean("show_hero", true),
            showNewsCard = p.getBoolean("show_news", true),
            showChangelogCard = p.getBoolean("show_changelog", true),
            showRustCard = p.getBoolean("show_rust", true),
            showQuickPlayDock = p.getBoolean("show_quick_play", true),
            showLobbyCards = p.getBoolean("show_lobby_cards", true),
            onboardingCompleted = p.getBoolean("onboarding_completed", false),
            homeSectionOrder = parsedOrder,
        )
        if (shouldMigrateTo2027) {
            p.edit()
                .putInt("seasonal_migration_ver", 2027)
                .putString("theme_pack", finalThemePack)
                .putString("accent_id", finalAccentId)
                .putString("festive_scene", finalScene.id)
                .putString("music_station", finalStation.id)
                .apply()
        }
    }

    fun update(transform: (CubiqCustomizationState) -> CubiqCustomizationState) {
        val next = transform(state)
        state = next
        persist(next)
    }

    fun applyStylePreset(preset: LauncherUiStylePreset) {
        update { cur ->
            when (preset) {
                LauncherUiStylePreset.CUBIQ_PC -> cur.copy(
                    uiStylePreset = preset,
                    themePackId = "cubiq_classic",
                    accentId = "emerald",
                    customAccentHex = "",
                    newYearAccentOverride = false,
                    festiveScene = FestiveScene.OFF,
                    festiveSnowEnabled = false,
                    backdrop = if (cur.backdrop == StageBackdrop.FIREPLACE_VIDEO) StageBackdrop.NONE else cur.backdrop,
                    musicStation = if (cur.musicStation == MusicStation.NEW_YEAR || cur.musicStation == MusicStation.FESTIVE) MusicStation.MOJANG else cur.musicStation,
                    sidebarCollapsed = false,
                    sidebarSide = SidebarSide.LEFT,
                    cardCornerDp = 4,
                    cardOpacityPct = 94,
                    cardStyle = CardStyleMode.SOLID,
                    heroBannerStyle = "hero",
                    showHeroCard = true,
                )
                LauncherUiStylePreset.CUBIQ_REIMAGINED -> cur.copy(
                    uiStylePreset = preset,
                    themePackId = "new_year_2027",
                    accentId = "new_year_gold",
                    customAccentHex = "",
                    newYearAccentOverride = false,
                    festiveScene = FestiveScene.NEW_YEAR,
                    festiveSnowEnabled = true,
                    musicStation = MusicStation.NEW_YEAR,
                    sidebarCollapsed = true,
                    sidebarSide = SidebarSide.LEFT,
                    cardCornerDp = 10,
                    cardOpacityPct = 88,
                    cardStyle = CardStyleMode.GLASS,
                    backdrop = StageBackdrop.FIREPLACE_VIDEO,
                    heroBannerStyle = "compact",
                    collapsedSkinPose = "dance",
                )
                LauncherUiStylePreset.MILLIDA -> cur.copy(
                    uiStylePreset = preset,
                    themePackId = "obsidian_cobalt",
                    accentId = "cyan",
                    customAccentHex = "",
                    newYearAccentOverride = false,
                    festiveScene = FestiveScene.OFF,
                    festiveSnowEnabled = false,
                    sidebarCollapsed = true,
                    sidebarSide = SidebarSide.LEFT,
                    cardCornerDp = 14,
                    cardOpacityPct = 76,
                    cardStyle = CardStyleMode.GLASS,
                    backdrop = StageBackdrop.SCENE,
                    heroBannerStyle = "minimal",
                    collapsedSkinPose = "dance",
                )
            }
        }
    }

    fun applyNewYearPreset() {
        update { cur ->
            cur.copy(
                themePackId = "new_year_2027",
                newYearAccentOverride = false,
                backdrop = StageBackdrop.FIREPLACE_VIDEO,
                festiveScene = FestiveScene.NEW_YEAR,
                festiveSnowEnabled = true,
                musicEnabled = true,
                musicStation = MusicStation.NEW_YEAR,
            )
        }
    }

    fun applyChristmasPreset() {
        update { cur ->
            cur.copy(
                themePackId = "christmas_eve",
                accentId = "christmas_red",
                customAccentHex = "",
                newYearAccentOverride = false,
                backdrop = StageBackdrop.FIREPLACE_VIDEO,
                festiveScene = FestiveScene.WINTER,
                festiveSnowEnabled = true,
                musicEnabled = true,
                musicStation = MusicStation.FESTIVE,
            )
        }
    }

    fun setSeasonalEnabled(enabled: Boolean) {
        if (enabled) {
            applyNewYearPreset()
        } else {
            update { cur ->
                cur.copy(
                    themePackId = if (cur.themePackId == "new_year_2027" || cur.themePackId == "christmas_eve") "cubiq_classic" else cur.themePackId,
                    accentId = if (cur.accentId in setOf("new_year_gold", "new_year_cyan", "christmas_red", "christmas_gold")) "emerald" else cur.accentId,
                    newYearAccentOverride = false,
                    backdrop = if (cur.backdrop == StageBackdrop.FIREPLACE_VIDEO) StageBackdrop.NONE else cur.backdrop,
                    festiveScene = FestiveScene.OFF,
                    festiveSnowEnabled = false,
                    musicStation = if (cur.musicStation == MusicStation.NEW_YEAR || cur.musicStation == MusicStation.FESTIVE) MusicStation.MOJANG else cur.musicStation,
                )
            }
        }
    }

    fun markOnboardingCompleted() {
        update { cur -> cur.copy(onboardingCompleted = true) }
    }

    fun moveHomeSection(id: String, delta: Int) {
        update { cur ->
            val list = cur.homeSectionOrder.toMutableList()
            val idx = list.indexOf(id)
            if (idx < 0) return@update cur
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (target == idx) return@update cur
            list.removeAt(idx)
            list.add(target, id)
            cur.copy(homeSectionOrder = list)
        }
    }

    fun resetAll() {
        val next = CubiqCustomizationState()
        state = next
        persist(next)
    }

    private fun persist(s: CubiqCustomizationState) {
        prefs?.edit()?.apply {
            putInt("seasonal_migration_ver", 2027)
            putString("ui_preset", s.uiStylePreset.id)
            putString("theme_pack", s.themePackId)
            putString("accent_id", s.accentId)
            putString("custom_accent_hex", s.customAccentHex)
            putBoolean("new_year_accent_override", s.newYearAccentOverride)
            putString("backdrop", s.backdrop.id)
            putString("custom_wallpaper_uri", s.customWallpaperUri)
            putBoolean("wallpaper_motion", s.wallpaperMotionOn)
            putInt("wallpaper_dim", s.wallpaperDimPct)
            putString("festive_scene", s.festiveScene.id)
            putBoolean("festive_snow", s.festiveSnowEnabled)
            putBoolean("music_enabled", s.musicEnabled)
            putString("music_station", s.musicStation.id)
            putInt("music_volume", s.musicVolumePct)
            putString("sound_mode", s.soundMode.id)
            putString("click_pack", s.clickSoundPack.id)
            putInt("sound_volume", s.soundVolumePct)
            putBoolean("haptics", s.hapticsEnabled)
            putBoolean("sidebar_collapsed", s.sidebarCollapsed)
            putString("sidebar_side", s.sidebarSide.id)
            putString("collapsed_skin_pose", s.collapsedSkinPose)
            putInt("card_corner_dp", s.cardCornerDp)
            putInt("card_opacity_pct", s.cardOpacityPct)
            putString("card_style", s.cardStyle.id)
            putString("hero_banner_style", s.heroBannerStyle)
            putBoolean("show_hero", s.showHeroCard)
            putBoolean("show_news", s.showNewsCard)
            putBoolean("show_changelog", s.showChangelogCard)
            putBoolean("show_rust", s.showRustCard)
            putBoolean("show_quick_play", s.showQuickPlayDock)
            putBoolean("show_lobby_cards", s.showLobbyCards)
            putBoolean("onboarding_completed", s.onboardingCompleted)
            putString("home_order", s.homeSectionOrder.joinToString(","))
            apply()
        }
        com.movtery.zalithlauncher.social.CubiqCloudSync.notifyChanged()
    }

    fun exportSyncJson(): org.json.JSONObject {
        val s = state
        return org.json.JSONObject().apply {
            put("ui_preset", s.uiStylePreset.id)
            put("theme_pack", s.themePackId)
            put("accent_id", s.accentId)
            put("custom_accent_hex", s.customAccentHex)
            put("new_year_accent_override", s.newYearAccentOverride)
            put("backdrop", s.backdrop.id)
            put("wallpaper_motion", s.wallpaperMotionOn)
            put("wallpaper_dim", s.wallpaperDimPct)
            put("festive_scene", s.festiveScene.id)
            put("festive_snow", s.festiveSnowEnabled)
            put("music_enabled", s.musicEnabled)
            put("music_station", s.musicStation.id)
            put("music_volume", s.musicVolumePct)
            put("sound_mode", s.soundMode.id)
            put("click_pack", s.clickSoundPack.id)
            put("sound_volume", s.soundVolumePct)
            put("haptics", s.hapticsEnabled)
            put("sidebar_collapsed", s.sidebarCollapsed)
            put("sidebar_side", s.sidebarSide.id)
            put("collapsed_skin_pose", s.collapsedSkinPose)
            put("card_corner_dp", s.cardCornerDp)
            put("card_opacity_pct", s.cardOpacityPct)
            put("card_style", s.cardStyle.id)
            put("hero_banner_style", s.heroBannerStyle)
            put("show_hero", s.showHeroCard)
            put("show_news", s.showNewsCard)
            put("show_changelog", s.showChangelogCard)
            put("show_rust", s.showRustCard)
            put("show_quick_play", s.showQuickPlayDock)
            put("show_lobby_cards", s.showLobbyCards)
            put("home_order", s.homeSectionOrder.joinToString(","))
        }
    }

    fun importSyncJson(j: org.json.JSONObject) {
        val orderRaw = j.optString("home_order", "")
        val parsedOrder = orderRaw.split(",").filter { it.isNotBlank() }.ifEmpty { state.homeSectionOrder }
        val next = state.copy(
            uiStylePreset = LauncherUiStylePreset.fromId(j.optString("ui_preset", state.uiStylePreset.id)),
            themePackId = j.optString("theme_pack", state.themePackId),
            accentId = j.optString("accent_id", state.accentId),
            customAccentHex = j.optString("custom_accent_hex", state.customAccentHex),
            newYearAccentOverride = j.optBoolean("new_year_accent_override", false),
            backdrop = StageBackdrop.fromId(j.optString("backdrop", state.backdrop.id)),
            wallpaperMotionOn = j.optBoolean("wallpaper_motion", state.wallpaperMotionOn),
            wallpaperDimPct = j.optInt("wallpaper_dim", state.wallpaperDimPct),
            festiveScene = FestiveScene.fromId(j.optString("festive_scene", state.festiveScene.id)),
            festiveSnowEnabled = j.optBoolean("festive_snow", state.festiveSnowEnabled),
            musicEnabled = j.optBoolean("music_enabled", state.musicEnabled),
            musicStation = MusicStation.fromId(j.optString("music_station", state.musicStation.id)),
            musicVolumePct = j.optInt("music_volume", state.musicVolumePct),
            soundMode = UiSoundMode.fromId(j.optString("sound_mode", state.soundMode.id)),
            clickSoundPack = ClickSoundPack.fromId(j.optString("click_pack", state.clickSoundPack.id)),
            soundVolumePct = j.optInt("sound_volume", state.soundVolumePct),
            hapticsEnabled = j.optBoolean("haptics", state.hapticsEnabled),
            sidebarCollapsed = j.optBoolean("sidebar_collapsed", state.sidebarCollapsed),
            sidebarSide = SidebarSide.fromId(j.optString("sidebar_side", state.sidebarSide.id)),
            collapsedSkinPose = j.optString("collapsed_skin_pose", state.collapsedSkinPose),
            cardCornerDp = j.optInt("card_corner_dp", state.cardCornerDp),
            cardOpacityPct = j.optInt("card_opacity_pct", state.cardOpacityPct),
            cardStyle = CardStyleMode.fromId(j.optString("card_style", state.cardStyle.id)),
            heroBannerStyle = j.optString("hero_banner_style", state.heroBannerStyle),
            showHeroCard = j.optBoolean("show_hero", state.showHeroCard),
            showNewsCard = j.optBoolean("show_news", state.showNewsCard),
            showChangelogCard = j.optBoolean("show_changelog", state.showChangelogCard),
            showRustCard = j.optBoolean("show_rust", state.showRustCard),
            showQuickPlayDock = j.optBoolean("show_quick_play", state.showQuickPlayDock),
            showLobbyCards = j.optBoolean("show_lobby_cards", state.showLobbyCards),
            homeSectionOrder = parsedOrder,
        )
        state = next
        persist(next)
    }
}
