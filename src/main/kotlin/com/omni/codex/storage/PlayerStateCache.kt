package com.omni.codex.storage

import com.omni.codex.api.RewardEntitlement
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class CachedPlayerState(val playerUuid: UUID, val maxQueuedObservations: Int) {
    var loading: Boolean = true
    var loadRequested: Boolean = false
    val discoveries: MutableSet<String> = linkedSetOf()
    val rewards: MutableMap<String, RewardEntitlement> = linkedMapOf()
    val queuedObservations: ArrayDeque<QueuedObservation> = ArrayDeque()
}

data class QueuedObservation(val entryKey: String, val source: com.omni.codex.api.SourceContext)

class PlayerStateCache(private val maxQueuedObservations: Int) {
    private val states = ConcurrentHashMap<UUID, CachedPlayerState>()

    fun get(uuid: UUID): CachedPlayerState? = states[uuid]
    fun getOrCreate(uuid: UUID): CachedPlayerState = states.computeIfAbsent(uuid) { CachedPlayerState(it, maxQueuedObservations) }
    fun remove(uuid: UUID) { states.remove(uuid) }
    fun all(): Collection<CachedPlayerState> = states.values
}
