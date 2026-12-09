package com.omni.codex

import com.omni.codex.catalog.CatalogConfigLoader
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CatalogConfigLoaderTest {
    @Test
    fun `authored entry overrides generated metadata with the same canonical key`() {
        val directory = Files.createTempDirectory("omnicodex-catalog").toFile()
        Files.writeString(File(directory, "generated-entries.yml").toPath(), """
            entries:
              generated-sword:
                key: ITEM:MMOITEMS:SWORD:DRAGON_BLADE
                icon: PAPER
                category: generated-items
                display-name: Generated Blade
        """.trimIndent())
        Files.writeString(File(directory, "entries.yml").toPath(), """
            entries:
              dragon-blade:
                key: ITEM:MMOITEMS:SWORD:DRAGON_BLADE
                icon: DIAMOND_SWORD
                category: weapons
                display-name: Dragon Blade
                tier: S
        """.trimIndent())
        Files.writeString(File(directory, "bundles.yml").toPath(), "bundles: {}")
        Files.writeString(File(directory, "milestones.yml").toPath(), "milestones: {}")

        val result = CatalogConfigLoader(directory).load()

        assertTrue(result.valid)
        assertEquals(1, result.registry!!.entries.size)
        assertEquals("dragon-blade", result.registry.entries.values.single().id)
        assertEquals("weapons", result.registry.entries.values.single().category)
        directory.deleteRecursively()
    }
}
