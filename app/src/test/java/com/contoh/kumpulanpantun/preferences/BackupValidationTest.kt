package com.contoh.kumpulanpantun.preferences

import com.contoh.kumpulanpantun.model.CategoryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidationTest {

    @Test
    fun `parseStrictCategory accepts exact enum names and rejects unknown or blank values`() {
        CategoryType.entries.forEach { category ->
            assertEquals(category, BackupManager.parseStrictCategory(category.name))
        }
        assertNull(BackupManager.parseStrictCategory(null))
        assertNull(BackupManager.parseStrictCategory(""))
        assertNull(BackupManager.parseStrictCategory("   "))
        assertNull(BackupManager.parseStrictCategory("pantun"))
        assertNull(BackupManager.parseStrictCategory("UNKNOWN_CATEGORY"))
    }

    @Test
    fun `isSupportedBackupVersion accepts current version and rejects unsupported versions`() {
        assertTrue(BackupManager.isSupportedBackupVersion(1))
        assertFalse(BackupManager.isSupportedBackupVersion(0))
        assertFalse(BackupManager.isSupportedBackupVersion(-1))
        assertFalse(BackupManager.isSupportedBackupVersion(2))
    }
}
