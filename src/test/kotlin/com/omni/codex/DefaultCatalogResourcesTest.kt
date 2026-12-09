package com.omni.codex

import com.omni.codex.catalog.CatalogConfigLoader
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DefaultCatalogResourcesTest {
    @Test
    fun `bundled default RPG catalog loads cleanly with entries bundles and milestones`() {
        val dir = Files.createTempDirectory("omnicodex-default-catalog").toFile()
        try {
            listOf("entries.yml", "bundles.yml", "milestones.yml").forEach { name ->
                val content = requireNotNull(javaClass.classLoader.getResourceAsStream(name)) {
                    "Missing bundled resource $name"
                }.bufferedReader().use { it.readText() }
                Files.writeString(File(dir, name).toPath(), content)
            }

            val result = CatalogConfigLoader(dir).load()

            assertTrue(result.valid, "Expected valid default catalog, got issues: ${result.issues}")
            assertTrue(result.issues.isEmpty(), "Expected zero issues, got: ${result.issues}")
            val registry = requireNotNull(result.registry)
            assertEquals(18, registry.entries.size)
            assertEquals(3, registry.bundles.size)
            assertEquals(5, registry.milestones.size)
            assertEquals(listOf("exploration", "monsters", "weapons"), registry.categories())
            registry.bundles.values.forEach { bundle ->
                assertTrue(bundle.resolvedEntryIds.size >= 4, "Bundle ${bundle.id} should match at least 4 entries")
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
