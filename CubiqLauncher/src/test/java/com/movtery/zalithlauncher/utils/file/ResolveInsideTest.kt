package com.movtery.zalithlauncher.utils.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ResolveInsideTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun allowsNormalNestedPaths() {
        val root = tempFolder.newFolder("extract")
        val resolved = root.resolveInside("mods/example..mod.jar")
        assertEquals(File(root.canonicalFile, "mods/example..mod.jar"), resolved)
    }

    @Test
    fun allowsRootDirectoryEntries() {
        val root = tempFolder.newFolder("extract")
        assertEquals(root.canonicalFile, root.resolveInside(""))
        assertEquals(root.canonicalFile, root.resolveInside("."))
        assertEquals(root.canonicalFile, root.resolveInside("./"))
    }

    @Test
    fun allowsInternalRelativeNavigationWithinRoot() {
        val root = tempFolder.newFolder("extract")
        val resolved = root.resolveInside("a/b/../c.txt")
        assertEquals(File(root.canonicalFile, "a/c.txt"), resolved)
    }

    @Test
    fun rejectsParentTraversal() {
        val root = tempFolder.newFolder("extract")
        assertThrows(SecurityException::class.java) {
            root.resolveInside("../evil.jar")
        }
        assertThrows(SecurityException::class.java) {
            root.resolveInside("mods/../../evil.jar")
        }
        assertThrows(SecurityException::class.java) {
            root.resolveInside("..\\evil.jar")
        }
    }

    @Test
    fun rejectsSiblingPrefixConfusion() {
        val root = tempFolder.newFolder("extract")
        assertThrows(SecurityException::class.java) {
            root.resolveInside("../extract_evil/pwn.jar")
        }
    }

    @Test
    fun rejectsAbsoluteAndNullBytePaths() {
        val root = tempFolder.newFolder("extract")
        assertThrows(SecurityException::class.java) {
            root.resolveInside("/etc/passwd")
        }
        assertThrows(SecurityException::class.java) {
            root.resolveInside("C:\\Windows\\System32\\cmd.exe")
        }
        assertThrows(SecurityException::class.java) {
            root.resolveInside("mods/good.jar\u0000.txt")
        }
    }
}
