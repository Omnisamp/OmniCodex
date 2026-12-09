package com.omni.codex.storage

import com.omni.codex.api.RewardEntitlement
import com.omni.codex.api.SourceContext
import java.util.UUID
import java.util.concurrent.CompletableFuture

data class PlayerDatabaseSnapshot(
    val discoveries: Set<String>,
    val rewards: List<RewardEntitlement>
)

interface CodexDatabase {
    fun loadPlayer(playerUuid: UUID): CompletableFuture<PlayerDatabaseSnapshot>
    fun insertDiscovery(playerUuid: UUID, entryKey: String, sourceContext: SourceContext): CompletableFuture<Boolean>
    fun insertReward(entitlement: RewardEntitlement): CompletableFuture<Boolean>
    fun updateRewardState(playerUuid: UUID, rewardKey: String, state: String, claimedAt: Long?, error: String?): CompletableFuture<Boolean>
    fun deleteDiscovery(playerUuid: UUID, entryKey: String): CompletableFuture<Boolean>
    fun shutdown(timeoutSeconds: Long)
}
