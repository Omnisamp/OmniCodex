package com.omni.codex.api

import java.util.UUID

interface OmniCodexAPI {
    fun isDiscovered(playerUuid: UUID, entryKey: EntryKey): Boolean
    fun discover(playerUuid: UUID, entryKey: EntryKey, sourceContext: SourceContext): Boolean
    fun getPlayerProgress(playerUuid: UUID): ProgressSnapshot
    fun getBundleProgress(playerUuid: UUID, bundleId: String): Pair<Int, Int>
    fun getPendingRewards(playerUuid: UUID): List<RewardEntitlement>
}
