package com.movtery.zalithlauncher.utils.device

import com.movtery.zalithlauncher.setting.enums.PowerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerProfileAndThermalTest {

    @Test
    fun `classifyLevel maps battery temperatures accurately`() {
        assertEquals(ThermalLevel.NORMAL, ThermalMonitor.classifyLevel(35.0f, null))
        assertEquals(ThermalLevel.WARM, ThermalMonitor.classifyLevel(39.5f, null))
        assertEquals(ThermalLevel.HOT, ThermalMonitor.classifyLevel(43.0f, null))
        assertEquals(ThermalLevel.CRITICAL, ThermalMonitor.classifyLevel(46.0f, null))
    }

    @Test
    fun `snapshot formats hud text cleanly`() {
        val normal = ThermalSnapshot(36.5f, 80, false, ThermalLevel.NORMAL)
        assertNull(normal.level.badge)
        assertTrue(normal.formatHudText().contains("36.5"))
        assertTrue(normal.formatHudText().contains("80%"))

        val hot = ThermalSnapshot(43.2f, 45, false, ThermalLevel.HOT)
        assertTrue(hot.formatHudText().contains("HOT"))
    }

    @Test
    fun `power profiles step down resolution and fps cap`() {
        assertTrue(PowerProfile.BATTERY_SAVER.maxFps < PowerProfile.BALANCED.maxFps)
        assertTrue(PowerProfile.BALANCED.maxFps < PowerProfile.PERFORMANCE.maxFps)
        assertTrue(PowerProfile.BATTERY_SAVER.resolutionRatio < PowerProfile.PERFORMANCE.resolutionRatio)
    }
}
