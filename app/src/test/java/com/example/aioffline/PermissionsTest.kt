package com.example.aioffline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionsTest {
    @Test fun defaultsGrantNothingAndConfirmEverything() {
        val s = PermissionSettings()
        assertTrue(AiPermission.entries.none { s.allows(it) })
        assertTrue(ConfirmAction.entries.all { s.mustConfirm(it) })
    }

    @Test fun pauseOverridesGrantsAndConfirmations() {
        val s = PermissionSettings(AiPermission.entries.toSet(), emptySet(), paused = true)
        assertFalse(s.allows(AiPermission.READ_FILES))
        assertTrue(s.mustConfirm(ConfirmAction.PAID_API))
        assertTrue(s.copy(paused = false).allows(AiPermission.READ_FILES))
        assertFalse(s.copy(paused = false).mustConfirm(ConfirmAction.PAID_API))
    }

    @Test fun codingPresetKeepsTerminalAndDriveOff() {
        assertFalse(AiPermission.RUN_TERMUX in PermissionSettings.CODING_PRESET)
        assertFalse(AiPermission.DRIVE in PermissionSettings.CODING_PRESET)
    }

    @Test fun encodingRoundTripsAndIgnoresUnknownNames() {
        val set = setOf(AiPermission.GITHUB, AiPermission.WRITE_CODE)
        assertEquals(set, PermissionSettings.decodePermissions(PermissionSettings.encode(set) + ",BOGUS"))
        assertEquals(ConfirmAction.entries.toSet(), PermissionSettings.decodeConfirm(null))
        assertEquals(emptySet<ConfirmAction>(), PermissionSettings.decodeConfirm(""))
    }
}
