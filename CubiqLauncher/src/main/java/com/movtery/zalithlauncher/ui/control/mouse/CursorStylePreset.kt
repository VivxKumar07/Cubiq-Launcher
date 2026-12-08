/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.ui.control.mouse

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import com.movtery.zalithlauncher.R

enum class CursorStylePreset(
    val id: String,
    @DrawableRes val arrowDrawableRes: Int,
    val tintColor: Color? = null
) {
    DEFAULT_CLASSIC("Default Classic", R.drawable.img_mouse_pointer_arrow),
    BEDROCK_ARROW("Bedrock Arrow", R.drawable.ic_highlight_mouse_cursor),
    PRECISION_CROSSHAIR("Precision Crosshair", R.drawable.img_mouse_pointer_crosshair),
    DIAMOND_SWORD("Diamond Sword", R.drawable.ic_cursor_diamond_sword),
    NEON_RING("Neon Ring", R.drawable.ic_cursor_neon_ring),
    MINIMAL_DOT("Minimal Dot", R.drawable.ic_cursor_minimal_dot),
    RUBY_RETICLE("Ruby Reticle", R.drawable.ic_cursor_ruby_reticle),
    EMERALD_EDGE("Emerald Edge", R.drawable.ic_highlight_mouse_cursor, Color(0xFF34D399)),
    SOLAR_FLARE("Solar Flare", R.drawable.ic_cursor_neon_ring, Color(0xFFFBBF24)),
    ARCTIC_ICE("Arctic Ice", R.drawable.ic_cursor_ruby_reticle, Color(0xFF38BDF8)),
    AMETHYST_BLADE("Amethyst Blade", R.drawable.ic_cursor_diamond_sword, Color(0xFFC084FC)),
    CRIMSON_DOT("Crimson Dot", R.drawable.ic_cursor_minimal_dot, Color(0xFFEF4444)),
    FROST_WHITE("Frost White", R.drawable.ic_highlight_mouse_cursor, Color(0xFFE2E8F0));

    fun toColorFilter(): ColorFilter? = tintColor?.let { ColorFilter.tint(it, BlendMode.SrcAtop) }

    fun getTintArgbOrZero(): Int = tintColor?.toArgb() ?: 0

    companion object {
        fun fromId(id: String): CursorStylePreset {
            return entries.find { it.id == id } ?: DEFAULT_CLASSIC
        }
    }
}
