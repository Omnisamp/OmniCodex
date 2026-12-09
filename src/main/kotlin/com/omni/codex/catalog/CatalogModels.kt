package com.omni.codex.catalog

import com.omni.codex.api.CatalogEntry
import com.omni.codex.api.CodexEntryKind
import com.omni.codex.api.RewardDefinition

enum class BundleCompletion { ALL, THRESHOLD }

data class SelectorCondition(val field: String, val operator: String, val value: String)

data class BundleDefinition(
    val id: String,
    val displayName: String,
    val category: String,
    val explicitEntryIds: List<String>,
    val selectors: List<SelectorCondition>,
    val completion: BundleCompletion,
    val threshold: Int?,
    val rewards: List<RewardDefinition>,
    val resolvedEntryIds: List<String>
)

data class MilestoneDefinition(
    val id: String,
    val displayName: String,
    val scope: String,
    val kind: CodexEntryKind?,
    val category: String?,
    val threshold: Int,
    val rewards: List<RewardDefinition>
)

data class CatalogIssue(val path: String, val error: Boolean, val message: String)

class CatalogRegistry(
    val entries: Map<String, CatalogEntry>,
    val bundles: Map<String, BundleDefinition>,
    val milestones: Map<String, MilestoneDefinition>,
    val revision: Long
) {
    val entriesByKey: Map<String, CatalogEntry> = entries.values.associateBy { it.key.value }

    fun resolveEntry(reference: String): CatalogEntry? = entries[reference] ?: entriesByKey[reference.uppercase()]

    fun categories(): List<String> = entries.values.map { it.category }.distinct().sorted()
}

data class CatalogLoadResult(val registry: CatalogRegistry?, val issues: List<CatalogIssue>) {
    val valid: Boolean get() = registry != null && issues.none { it.error }
}

internal fun normalizeCatalogToken(value: String): String = value.trim().lowercase()
