/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.game.control

import com.movtery.layer_controller.layout.loadLayoutFromString
import com.movtery.layer_controller.utils.newRandomFileName
import com.movtery.zalithlauncher.path.PathManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Encodes and decodes Cubiq/Zalith control layouts as compact, clipboard-friendly
 * `CUBIQ-CTRL:<base64-gzip>` share codes (or raw layout JSON).
 */
object ControlPresetShare {
    const val PREFIX = "CUBIQ-CTRL:"

    fun encode(jsonContent: String): String {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { gzip ->
            gzip.write(jsonContent.toByteArray(Charsets.UTF_8))
        }
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(bos.toByteArray())
        return "$PREFIX$b64"
    }

    fun encodeFile(file: File): Result<String> = runCatching {
        encode(file.readText(Charsets.UTF_8))
    }

    fun decodeToJson(codeOrJson: String): Result<String> = runCatching {
        val trimmed = codeOrJson.trim()
        require(trimmed.isNotEmpty()) { "Share code is empty" }
        val json = if (trimmed.startsWith(PREFIX)) {
            val payload = trimmed.removePrefix(PREFIX).trim()
            val bytes = Base64.getUrlDecoder().decode(payload)
            GZIPInputStream(ByteArrayInputStream(bytes)).use { gzip ->
                gzip.readBytes().toString(Charsets.UTF_8)
            }
        } else {
            trimmed
        }
        // Validate that the JSON parses as a ControlLayout
        loadLayoutFromString(json)
        json
    }

    fun importFromCode(codeOrJson: String): Result<File> = runCatching {
        val json = decodeToJson(codeOrJson).getOrThrow()
        val targetFile = File(PathManager.DIR_CONTROL_LAYOUTS, "${newRandomFileName()}.json")
        targetFile.parentFile?.mkdirs()
        targetFile.writeText(json, Charsets.UTF_8)
        ControlManager.refresh()
        targetFile
    }
}
