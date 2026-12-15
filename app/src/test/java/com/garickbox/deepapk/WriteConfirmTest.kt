package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class WriteConfirmTest {

    @Test
    fun preview_patch_shows_path_old_and_new() {
        val ops = listOf(
            FsWriteOp.Patch("app/src/Main.kt", listOf("старый код" to "новый код"))
        )
        val p = buildWritePreview(ops)
        assertTrue(p.contains("app/src/Main.kt"))
        assertTrue(p.contains("patch"))
        assertTrue(p.contains("старый код"))
        assertTrue(p.contains("новый код"))
    }

    @Test
    fun preview_write_truncates_long_content() {
        val ops = listOf(FsWriteOp.Write("README.md", "x".repeat(2_000)))
        val p = buildWritePreview(ops)
        assertTrue(p.contains("README.md"))
        assertTrue(p.contains("2000 симв."))
        assertTrue(p.contains("обрезано"))
        assertTrue(p.length < 1_000)
    }

    @Test
    fun preview_empty_ops_is_empty() {
        assertEquals("", buildWritePreview(emptyList()))
    }
}
