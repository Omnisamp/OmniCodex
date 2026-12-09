package com.omni.codex

import com.omni.codex.api.CatalogEntry
import com.omni.codex.api.EntryKey
import com.omni.codex.catalog.BundleMatcher
import com.omni.codex.catalog.SelectorCondition
import org.bukkit.Material
import kotlin.test.Test
import kotlin.test.assertEquals

class BundleMatcherTest {
    private val entries = listOf(
        CatalogEntry("dragon", EntryKey.itemMmo("SWORD", "DRAGON"), "Dragon", Material.DIAMOND_SWORD, "weapons", "SWORD", "S", setOf("sword", "tier-s"), emptyList()),
        CatalogEntry("iron", EntryKey.itemVanilla("IRON_INGOT"), "Iron", Material.IRON_INGOT, "materials", "MINECRAFT", null, setOf("material"), emptyList())
    ).associateBy { it.id }

    @Test
    fun `selectors resolve only matching entries`() {
        val result = BundleMatcher.resolve(entries, emptyList(), listOf(
            SelectorCondition("kind", "equals", "ITEM"),
            SelectorCondition("type", "equals", "SWORD"),
            SelectorCondition("tags", "contains", "tier-s")
        ))
        assertEquals(listOf("dragon"), result)
    }

    @Test
    fun `explicit and selector entries are deduplicated`() {
        val result = BundleMatcher.resolve(entries, listOf("dragon"), listOf(SelectorCondition("category", "equals", "weapons")))
        assertEquals(listOf("dragon"), result)
    }
}
