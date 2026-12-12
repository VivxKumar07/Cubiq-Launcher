package com.movtery.zalithlauncher.game.launch

import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertTrue
import org.junit.Test

class LwjglClasspathTest {
    @Test
    fun manifestSdlBindingTakesPrecedenceOverBundledSdlClasses() {
        assertFalse(shouldIncludeBundledLwjglJar("lwjgl-sdl.jar", isLwjgl2 = false, usesLwjglSdl = true))
        assertTrue(shouldIncludeBundledLwjglJar("lwjgl-sdl.jar", isLwjgl2 = false, usesLwjglSdl = false))
    }

    @Test
    fun otherBundledLwjglClassesAndLegacyBridgeKeepTheirExistingRules() {
        assertTrue(shouldIncludeBundledLwjglJar("lwjgl.jar", isLwjgl2 = false, usesLwjglSdl = true))
        assertFalse(shouldIncludeBundledLwjglJar("lwjgl-lwjglx.jar", isLwjgl2 = false, usesLwjglSdl = true))
        assertTrue(shouldIncludeBundledLwjglJar("lwjgl-lwjglx.jar", isLwjgl2 = true, usesLwjglSdl = false))
    }
}
