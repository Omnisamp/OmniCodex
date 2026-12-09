package com.omni.codex.api

import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import java.util.UUID

class CodexDiscoveryEvent(
    val playerUuid: UUID,
    val entryKey: EntryKey,
    val sourceContext: SourceContext,
    val firstDiscovery: Boolean
) : Event() {
    companion object {
        @JvmStatic
        private val HANDLERS = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = HANDLERS
    }

    override fun getHandlers(): HandlerList = HANDLERS
}

class CodexBundleCompletedEvent(
    val playerUuid: UUID,
    val bundleId: String,
    val definitionRevision: Long,
    val newlyGeneratedRewardKeys: List<String>
) : Event() {
    companion object {
        @JvmStatic
        private val HANDLERS = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = HANDLERS
    }

    override fun getHandlers(): HandlerList = HANDLERS
}

class CodexMilestoneCompletedEvent(
    val playerUuid: UUID,
    val milestoneId: String,
    val threshold: Int,
    val newlyGeneratedRewardKeys: List<String>
) : Event() {
    companion object {
        @JvmStatic
        private val HANDLERS = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList = HANDLERS
    }

    override fun getHandlers(): HandlerList = HANDLERS
}
