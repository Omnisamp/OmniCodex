package com.omni.codex.api

import java.util.Locale
import java.util.UUID

enum class CodexEntryKind { ITEM, MOB, CONTENT }

/** Stable identity. Display names, lore, random stats and amounts are deliberately excluded. */
data class EntryKey(
    val kind: CodexEntryKind,
    val source: String,
    val parts: List<String>
) {
    init {
        require(source.isNotBlank()) { "Entry source cannot be blank" }
        require(parts.isNotEmpty() && parts.all { it.isNotBlank() }) { "Entry key needs at least one non-blank part" }
    }

    val value: String = buildString {
        append(kind.name).append(':').append(source.uppercase(Locale.ROOT))
        parts.forEach { append(':').append(it.uppercase(Locale.ROOT)) }
    }

    override fun toString(): String = value
    override fun equals(other: Any?): Boolean = other is EntryKey && value == other.value
    override fun hashCode(): Int = value.hashCode()

    companion object {
        fun parse(raw: String): EntryKey {
            val tokens = raw.trim().split(':').filter { it.isNotBlank() }
            require(tokens.size >= 3) { "Invalid entry key '$raw'" }
            val kind = runCatching { CodexEntryKind.valueOf(tokens[0].uppercase(Locale.ROOT)) }
                .getOrElse { error("Unknown entry kind '${tokens[0]}'") }
            return EntryKey(kind, tokens[1], tokens.drop(2))
        }

        fun itemVanilla(material: String) = EntryKey(CodexEntryKind.ITEM, "VANILLA", listOf("MINECRAFT", material))
        fun itemMmo(type: String, id: String) = EntryKey(CodexEntryKind.ITEM, "MMOITEMS", listOf(type, id))
        fun mobVanilla(entityType: String) = EntryKey(CodexEntryKind.MOB, "VANILLA", listOf(entityType))
        fun mobMythic(id: String) = EntryKey(CodexEntryKind.MOB, "MYTHICMOBS", listOf(id))
        fun content(source: String, id: String, vararg qualifiers: String) =
            EntryKey(CodexEntryKind.CONTENT, source, listOf(id) + qualifiers.toList())
    }
}

data class SourceContext(
    val source: String,
    val reference: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

enum class ProgressScope { ALL, ITEM, MOB, CONTENT }

data class ProgressSnapshot(
    val total: Int,
    val items: Int,
    val mobs: Int,
    val content: Int
)

enum class RewardType { COMMAND, VANILLA_ITEM, MMOITEM, PERMISSION, SOUND, MESSAGE }

data class RewardDefinition(
    val id: String,
    val type: RewardType,
    val value: String,
    val amount: Int = 1,
    val material: String? = null
) {
    val rewardKey: String get() = id
}

enum class RewardState { PENDING, DELIVERING, DELIVERED, RETRYABLE }

data class RewardEntitlement(
    val playerUuid: UUID,
    val rewardKey: String,
    val type: RewardType,
    val payload: String,
    var state: RewardState,
    val createdAt: Long,
    var claimedAt: Long? = null,
    var lastError: String? = null
)

data class ClaimResult(val success: Boolean, val message: String)

data class ReadinessReport(
    val databaseReady: Boolean,
    val catalogReady: Boolean,
    val optionalAdapters: Map<String, Boolean>
)
