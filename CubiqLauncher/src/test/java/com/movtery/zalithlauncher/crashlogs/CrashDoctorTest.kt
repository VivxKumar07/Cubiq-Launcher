package com.movtery.zalithlauncher.crashlogs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashDoctorTest {

    @Test
    fun `detects wrong java version`() {
        val log = "java.lang.UnsupportedClassVersionError: net/minecraft/client/main/Main has been compiled by a more recent version"
        val result = CrashDoctor.diagnoseText(log)
        assertNotNull(result)
        assertEquals("Wrong Java Version", result?.title)
        assertNotNull(result?.onApplyFix)
    }

    @Test
    fun `detects out of memory`() {
        val log = "java.lang.OutOfMemoryError: Java heap space"
        val result = CrashDoctor.diagnoseText(log)
        assertNotNull(result)
        assertEquals("Out of Memory", result?.title)
        assertNotNull(result?.onApplyFix)
    }

    @Test
    fun `detects missing mod dependency with name`() {
        val log = "net.fabricmc.loader.impl.FormattedException: ModResolutionException: Requires mod 'fabric-api'"
        val result = CrashDoctor.diagnoseText(log)
        assertNotNull(result)
        assertEquals("Missing or Incompatible Mod", result?.title)
        assertTrue(result?.advice?.contains("fabric-api") == true)
    }

    @Test
    fun `detects duplicate mod`() {
        val log = "net.minecraftforge.fml.loading.DuplicateModsFoundException: duplicate mod found"
        val result = CrashDoctor.diagnoseText(log)
        assertNotNull(result)
        assertEquals("Duplicate Mod Installed", result?.title)
    }

    @Test
    fun `detects mixin conflict`() {
        val log = "org.spongepowered.asm.mixin.transformer.throwables.MixinTransformerError: An unexpected critical error was encountered"
        val result = CrashDoctor.diagnoseText(log)
        assertNotNull(result)
        assertEquals("Mod Mixin Conflict", result?.title)
    }

    @Test
    fun `detects shader error without vulkan`() {
        val log = "net.irisshaders.iris.shaderpack.ShaderException: GL_INVALID_OPERATION during shader compile"
        val result = CrashDoctor.diagnoseText(log, context = null)
        assertNotNull(result)
        assertEquals("Shader Pack Not Supported", result?.title)
    }

    @Test
    fun `returns null for blank log`() {
        assertNull(CrashDoctor.diagnoseText("   "))
    }
}
