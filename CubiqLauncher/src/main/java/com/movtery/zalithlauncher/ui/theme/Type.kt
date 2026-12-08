/*
 * Cubiq Launcher
 * Dynamic Typography & Font Customizer
 */

package com.movtery.zalithlauncher.ui.theme

import android.graphics.Typeface
import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import java.io.File

private val defaultMinecraftFamily = FontFamily(
    Font(R.font.minecraft, FontWeight.Normal),
    Font(R.font.minecraft, FontWeight.Bold)
)

private val defaultManropeFamily = FontFamily(
    Font(R.font.manrope, weight = FontWeight.Normal),
    Font(R.font.manrope, weight = FontWeight.Medium),
    Font(R.font.manrope, weight = FontWeight.SemiBold),
    Font(R.font.manrope_bold, weight = FontWeight.Bold),
    Font(R.font.manrope_extrabold, weight = FontWeight.ExtraBold)
)

private val serifClassicalFamily = FontFamily(
    Font(R.font.serif_classical, weight = FontWeight.Normal),
    Font(R.font.serif_classical_semibold, weight = FontWeight.Medium),
    Font(R.font.serif_classical_semibold, weight = FontWeight.SemiBold),
    Font(R.font.serif_classical_bold, weight = FontWeight.Bold),
    Font(R.font.serif_classical_bold, weight = FontWeight.ExtraBold)
)

private val plusJakartaFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, weight = FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, weight = FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, weight = FontWeight.Bold)
)

private val outfitFamily = FontFamily(
    Font(R.font.outfit, weight = FontWeight.Normal),
    Font(R.font.outfit, weight = FontWeight.SemiBold),
    Font(R.font.outfit, weight = FontWeight.Bold)
)

private val spaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, weight = FontWeight.Normal),
    Font(R.font.space_grotesk, weight = FontWeight.SemiBold),
    Font(R.font.space_grotesk, weight = FontWeight.Bold)
)

private val jetbrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, weight = FontWeight.Medium),
    Font(R.font.jetbrains_mono, weight = FontWeight.Bold)
)

private val oneplusSansFamily = FontFamily(
    Font(R.font.oneplus_sans, weight = FontWeight.Normal),
    Font(R.font.oneplus_sans_semibold, weight = FontWeight.Medium),
    Font(R.font.oneplus_sans_semibold, weight = FontWeight.SemiBold),
    Font(R.font.oneplus_sans_bold, weight = FontWeight.Bold),
    Font(R.font.oneplus_sans_bold, weight = FontWeight.ExtraBold)
)

private fun findSystemOemFontFile(): File? {
    val patterns = listOf("OnePlusSans", "OPlusSans", "SysSans", "OPPOSans", "OnePlus", "MiSans", "SamsungOne")

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            for (font in android.graphics.fonts.SystemFonts.getAvailableFonts()) {
                val f = font.file ?: continue
                if (patterns.any { f.name.contains(it, ignoreCase = true) }) {
                    return f
                }
            }
        }
    }

    val fontDirs = listOf(
        File("/product/fonts"),
        File("/my_product/fonts"),
        File("/my_stock/fonts"),
        File("/system_ext/fonts"),
        File("/system/fonts"),
        File("/system/product/fonts"),
        File("/data/fonts/files")
    )
    for (dir in fontDirs) {
        if (dir.exists() && dir.isDirectory) {
            val files = dir.listFiles() ?: continue
            for (f in files) {
                if (f.isFile && (f.name.endsWith(".ttf", ignoreCase = true) || f.name.endsWith(".otf", ignoreCase = true))) {
                    if (patterns.any { f.name.contains(it, ignoreCase = true) }) {
                        return f
                    }
                }
            }
        }
    }
    return null
}

private fun resolveSystemFontFamily(): FontFamily {
    val isOnePlusOrOppo = Build.MANUFACTURER.contains("oneplus", ignoreCase = true) ||
            Build.MANUFACTURER.contains("oppo", ignoreCase = true) ||
            Build.BRAND.contains("oneplus", ignoreCase = true) ||
            Build.BRAND.contains("oppo", ignoreCase = true) ||
            Build.BRAND.contains("realme", ignoreCase = true)

    // 1. Try to find actual OEM font file on device storage
    val oemFontFile = findSystemOemFontFile()
    if (oemFontFile != null && oemFontFile.exists()) {
        runCatching {
            return FontFamily(Typeface.createFromFile(oemFontFile))
        }
    }

    // 2. Try candidate system font family names
    val candidateFamilies = listOf(
        "OnePlusSans", "oneplus-sans", "OnePlus Sans",
        "OPlusSans", "oplus-sans", "OPPOSans", "opposans",
        "SysFont", "SysSans", "MiSans", "SamsungOne"
    )
    for (fam in candidateFamilies) {
        runCatching {
            val tf = Typeface.create(fam, Typeface.NORMAL)
            if (tf != null && tf != Typeface.DEFAULT) {
                return FontFamily(tf)
            }
        }
    }

    // 3. If on OnePlus/OPPO device, use the authentic OnePlus Sans typography
    if (isOnePlusOrOppo) {
        return oneplusSansFamily
    }

    // 4. Default: Standard dynamic system sans-serif (respects user-applied font overlay)
    return FontFamily.SansSerif
}

object FontManager {
    const val FONT_MANROPE = "manrope"
    const val FONT_MINECRAFT = "minecraft"
    const val FONT_PLUS_JAKARTA = "plus_jakarta"
    const val FONT_OUTFIT = "outfit"
    const val FONT_SPACE_GROTESK = "space_grotesk"
    const val FONT_JETBRAINS_MONO = "jetbrains_mono"
    const val FONT_ONEPLUS = "oneplus"
    const val FONT_SANS = "sans"
    const val FONT_MONOSPACE = "monospace"
    const val FONT_SERIF = "serif"
    const val FONT_SYSTEM = "system"
    const val FONT_CUSTOM = "custom"

    var currentFontType by mutableStateOf(AllSettings.launcherFont.getValue().ifBlank { FONT_MANROPE })
    var customFontPath by mutableStateOf(AllSettings.customFontPath.getValue())

    private fun resolveFontFamily(type: String, path: String): FontFamily {
        return when (type) {
            FONT_MANROPE -> defaultManropeFamily
            FONT_MINECRAFT -> defaultMinecraftFamily
            FONT_PLUS_JAKARTA -> plusJakartaFamily
            FONT_OUTFIT -> outfitFamily
            FONT_SPACE_GROTESK -> spaceGroteskFamily
            FONT_JETBRAINS_MONO -> jetbrainsMonoFamily
            FONT_ONEPLUS -> oneplusSansFamily
            FONT_SANS -> FontFamily.SansSerif
            FONT_MONOSPACE -> FontFamily.Monospace
            FONT_SERIF -> serifClassicalFamily
            FONT_SYSTEM -> resolveSystemFontFamily()
            FONT_CUSTOM -> {
                val f = File(path)
                if (f.exists() && f.isFile) {
                    runCatching {
                        FontFamily(Typeface.createFromFile(f))
                    }.getOrDefault(defaultManropeFamily)
                } else {
                    defaultManropeFamily
                }
            }
            else -> defaultManropeFamily
        }
    }

    var currentFontFamily by mutableStateOf(resolveFontFamily(currentFontType, customFontPath))
        private set

    fun setFont(type: String, customPath: String = "") {
        currentFontType = type
        customFontPath = customPath
        currentFontFamily = resolveFontFamily(type, customPath)
        AllSettings.launcherFont.save(type)
        AllSettings.customFontPath.save(customPath)
    }
}

val MinecraftFontFamily: FontFamily
    get() = FontManager.currentFontFamily

private val defaultTypography = Typography()

val AppTypography: Typography
    get() = Typography(
        displayLarge = defaultTypography.displayLarge.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.Bold),
        displayMedium = defaultTypography.displayMedium.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.Bold),
        displaySmall = defaultTypography.displaySmall.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.Bold),
        headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.Bold),
        headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.Bold),
        headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.Bold),
        titleLarge = defaultTypography.titleLarge.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.Bold),
        titleMedium = defaultTypography.titleMedium.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.SemiBold),
        titleSmall = defaultTypography.titleSmall.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.SemiBold),
        bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.SemiBold),
        bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.SemiBold),
        bodySmall = defaultTypography.bodySmall.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.SemiBold),
        labelLarge = defaultTypography.labelLarge.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.SemiBold),
        labelMedium = defaultTypography.labelMedium.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.SemiBold),
        labelSmall = defaultTypography.labelSmall.copy(fontFamily = MinecraftFontFamily, fontWeight = FontWeight.SemiBold)
    )
