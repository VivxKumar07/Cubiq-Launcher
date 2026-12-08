package com.movtery.zalithlauncher.game.control

import com.movtery.layer_controller.layout.EmptyControlLayout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlPresetShareTest {

    @Test
    fun `encode produces CUBIQ-CTRL prefix`() {
        val sample = """{"info":{"name":{"en_us":"Test"}},"layers":[]}"""
        val code = ControlPresetShare.encode(sample)
        assertTrue(code.startsWith(ControlPresetShare.PREFIX))
    }

    @Test
    fun `decode rejects empty input`() {
        val result = ControlPresetShare.decodeToJson("   ")
        assertTrue(result.isFailure)
    }

    @Test
    fun `decode rejects invalid json`() {
        val badCode = ControlPresetShare.encode("not-json-at-all")
        val result = ControlPresetShare.decodeToJson(badCode)
        assertTrue(result.isFailure)
    }

    @Test
    fun `round-trip preserves valid minimal layout json`() {
        val minimalLayout = Json.encodeToString(EmptyControlLayout)
        val code = ControlPresetShare.encode(minimalLayout)
        val decoded = ControlPresetShare.decodeToJson(code)
        assertTrue(decoded.isSuccess)
        assertEquals(minimalLayout, decoded.getOrNull())
    }
}
