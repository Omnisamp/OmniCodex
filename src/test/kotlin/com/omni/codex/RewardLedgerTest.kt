package com.omni.codex

import com.omni.codex.api.CatalogEntry
import com.omni.codex.api.EntryKey
import com.omni.codex.api.RewardDefinition
import com.omni.codex.api.RewardType
import com.omni.codex.catalog.BundleCompletion
import com.omni.codex.catalog.BundleDefinition
import com.omni.codex.catalog.CatalogRegistry
import com.omni.codex.catalog.MilestoneDefinition
import com.omni.codex.reward.RewardLedger
import org.bukkit.Material
import kotlin.test.Test
import kotlin.test.assertEquals

class RewardLedgerTest {
    @Test
    fun `completed bundle and milestone generate idempotent rewards`() {
        val entry = CatalogEntry("dragon", EntryKey.itemMmo("SWORD", "DRAGON"), "Dragon", Material.DIAMOND_SWORD, "weapons", "SWORD", "S", setOf("tier-s"), emptyList())
        val bundleReward = RewardDefinition("bundle:dragons:title", RewardType.MESSAGE, "bundle complete")
        val milestoneReward = RewardDefinition("milestone:one:title", RewardType.MESSAGE, "milestone complete")
        val registry = CatalogRegistry(
            mapOf(entry.id to entry),
            mapOf("dragons" to BundleDefinition("dragons", "Dragons", "weapons", emptyList(), emptyList(), BundleCompletion.ALL, null, listOf(bundleReward), listOf(entry.id))),
            mapOf("one" to MilestoneDefinition("one", "One", "ITEM", null, null, 1, listOf(milestoneReward))),
            1L
        )
        val ledger = RewardLedger { registry }
        val first = ledger.reconcile(java.util.UUID.randomUUID(), setOf(entry.key.value), emptySet())
        assertEquals(setOf("bundle:dragons:title", "milestone:one:title"), first.rewards.map { it.rewardKey }.toSet())
        val second = ledger.reconcile(java.util.UUID.randomUUID(), setOf(entry.key.value), first.rewards.map { it.rewardKey }.toSet())
        assertEquals(0, second.rewards.size)
    }
}
