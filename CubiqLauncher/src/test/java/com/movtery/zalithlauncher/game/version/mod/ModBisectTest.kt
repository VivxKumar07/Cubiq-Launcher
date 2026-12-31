package com.movtery.zalithlauncher.game.version.mod

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ModBisectTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun findsAnyCulpritAmongTenModsViaBinarySearch() {
        val mods = (0 until 10).map { "mod_$it.jar" }
        for (badMod in mods) {
            var session = ModBisect.createSession(mods)
            var guard = 0
            while (!session.isComplete && guard < 10) {
                val crashed = badMod in session.activeTestBatch
                session = ModBisect.advance(session, crashed)
                guard++
            }
            assertTrue("Expected culprit $badMod to be found", session.isComplete)
            assertEquals(badMod, session.culprit)
            assertTrue("Expected <= 4 steps for 10 mods, got ${session.step}", session.step <= 4)
        }
    }

    @Test
    fun estimatesWorstCaseStepsCorrectly() {
        assertEquals(0, ModBisect.estimateSteps(0))
        assertEquals(0, ModBisect.estimateSteps(1))
        assertEquals(1, ModBisect.estimateSteps(2))
        assertEquals(2, ModBisect.estimateSteps(4))
        assertEquals(4, ModBisect.estimateSteps(10))
        assertEquals(7, ModBisect.estimateSteps(100))
    }

    @Test
    fun persistsStateAndNeverTouchesPreviouslyDisabledMods() {
        val modsDir = tempFolder.newFolder("mods")
        File(modsDir, "alpha.jar").writeText("a")
        File(modsDir, "beta.jar").writeText("b")
        File(modsDir, "gamma.jar").writeText("c")
        File(modsDir, "already_off.jar.disabled").writeText("d")

        val session = ModBisect.startInDirectory(modsDir)!!
        assertEquals(listOf("alpha.jar", "beta.jar", "gamma.jar"), session.initialEnabled)
        assertTrue(File(modsDir, "already_off.jar.disabled").exists())
        assertEquals(session, ModBisect.loadState(modsDir))

        // Simulate gamma.jar being the culprit
        var current = session
        while (!current.isComplete) {
            val crashed = File(modsDir, "gamma.jar").exists()
            current = ModBisect.recordResult(modsDir, current, crashed)
        }
        assertEquals("gamma.jar", current.culprit)
        // After completion: culprit disabled, other originally enabled mods re-enabled
        assertTrue(File(modsDir, "alpha.jar").exists())
        assertTrue(File(modsDir, "beta.jar").exists())
        assertTrue(File(modsDir, "gamma.jar.disabled").exists())
        assertTrue(File(modsDir, "already_off.jar.disabled").exists())

        // Restore resets everything back to original state and clears state file
        ModBisect.restoreAndClear(modsDir, current)
        assertTrue(File(modsDir, "alpha.jar").exists())
        assertTrue(File(modsDir, "beta.jar").exists())
        assertTrue(File(modsDir, "gamma.jar").exists())
        assertTrue(File(modsDir, "already_off.jar.disabled").exists())
        assertFalse(File(modsDir, ModBisect.STATE_FILE_NAME).exists())
        assertNull(ModBisect.loadState(modsDir))
    }
}
