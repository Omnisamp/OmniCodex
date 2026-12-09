package com.omni.codex

import com.omni.codex.api.EntryKey
import com.omni.codex.api.RewardEntitlement
import com.omni.codex.api.RewardState
import com.omni.codex.api.RewardType
import com.omni.codex.api.SourceContext
import com.omni.codex.storage.SqliteCodexDatabase
import java.nio.file.Files
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SqliteCodexDatabaseTest {
    @Test
    fun `discoveries and rewards survive reload and remain unique`() {
        val file = Files.createTempFile("omnicodex", ".db").toFile()
        val uuid = UUID.randomUUID()
        val database = SqliteCodexDatabase(file)
        database.open()
        val key = EntryKey.itemVanilla("DIAMOND").value
        assertTrue(database.insertDiscovery(uuid, key, SourceContext("test")).join())
        assertEquals(false, database.insertDiscovery(uuid, key, SourceContext("duplicate")).join())
        val reward = RewardEntitlement(uuid, "milestone:test:reward", RewardType.MESSAGE, "", RewardState.PENDING, System.currentTimeMillis())
        assertTrue(database.insertReward(reward).join())
        database.shutdown(5)

        val reopened = SqliteCodexDatabase(file)
        reopened.open()
        val snapshot = reopened.loadPlayer(uuid).join()
        assertEquals(setOf(key), snapshot.discoveries)
        assertEquals(listOf(reward.rewardKey), snapshot.rewards.map { it.rewardKey })
        reopened.shutdown(5)
        file.delete()
    }
}
