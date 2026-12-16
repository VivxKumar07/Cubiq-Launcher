/*
 * Zalith Launcher 2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.renderer.renderers

import com.movtery.zalithlauncher.game.renderer.RendererInterface

object GL4ESRenderer : RendererInterface {
    override fun getRendererId(): String = "opengles2"

    override fun getUniqueIdentifier(): String = "8b52d82d-8f6d-4d3a-a767-dc93f8b72fc7"

    override fun getRendererName(): String = "GL4ES"

    override fun getRendererSummary(): String = "Select for MC <= 1.16.5 (1.7.10, 1.8.9, 1.12.2, 1.16.5). Fast & battery efficient."

    override fun getMinMCVersion(): String? = null

    override fun getCompatibilityDescription(): String = "MC <= 1.16.5"

    override fun getMaxMCVersion(): String = "1.16.5"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        buildMap {
            put("LIBGL_USE_MC_COLOR", "1")
            put("LIBGL_ES", "2")
            put("LIBGL_MIPMAP", "3")
            put("LIBGL_NOERROR", "1")
            put("LIBGL_NOINTOVLHACK", "1")
            put("LIBGL_NORMALIZE", "1")
            put("LIBGL_USEVBO", "1")
            put("LIBGL_BATCH", "1")
            put("LIBGL_DEFAULT_VAO", "1")
            put("LIBGL_NOTEXRECT", "1")
            put("LIBGL_NOBANNER", "1")
            put("LIBGL_STREAM_MERGE", "1")
        }
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libgl4es_114.so"
}