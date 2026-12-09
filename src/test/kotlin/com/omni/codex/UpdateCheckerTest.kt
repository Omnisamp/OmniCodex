package com.omni.codex

import com.omni.codex.update.UpdateChecker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateCheckerTest {
    @Test
    fun `compares semantic versions accurately`() {
        assertTrue(UpdateChecker.isNewer("1.0.1", "1.0.0"))
        assertTrue(UpdateChecker.isNewer("v1.2.0", "1.1.9"))
        assertTrue(UpdateChecker.isNewer("1.0.0", "1.0.0-SNAPSHOT"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.0.1"))
    }

    @Test
    fun `extracts first Modrinth version from json response`() {
        val json = """[{"id":"abc","version_number":"1.1.0"},{"version_number":"1.0.0"}]"""
        assertEquals("1.1.0", UpdateChecker.parseFirstModrinthVersion(json))
        assertEquals(null, UpdateChecker.parseFirstModrinthVersion("[]"))
    }

    @Test
    fun `evaluates update status cleanly`() {
        val update = UpdateChecker.evaluate("1.0.0", "1.1.0", "https://modrinth.com/plugin/omnicodex")
        assertEquals(UpdateChecker.Status.UPDATE_AVAILABLE, update.status)
        assertEquals("1.1.0", update.latestVersion)

        val current = UpdateChecker.evaluate("1.0.0", "1.0.0", "https://modrinth.com/plugin/omnicodex")
        assertEquals(UpdateChecker.Status.UP_TO_DATE, current.status)
    }
}
