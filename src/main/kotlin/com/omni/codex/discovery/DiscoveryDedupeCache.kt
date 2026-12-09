package com.omni.codex.discovery

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DiscoveryDedupeCache(private val ttlMillis: Long) {
    private val seen = ConcurrentHashMap<UUID, Long>()

    fun shouldProcess(entityUuid: UUID): Boolean {
        val now = System.currentTimeMillis()
        val previous = seen.put(entityUuid, now)
        return previous == null || now - previous > ttlMillis
    }
}
