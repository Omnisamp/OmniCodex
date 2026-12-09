package com.omni.codex.catalog

import com.omni.codex.api.RewardType

object CatalogValidator {
    fun validate(
        entries: Map<String, com.omni.codex.api.CatalogEntry>,
        bundles: Map<String, BundleDefinition>,
        milestones: Map<String, MilestoneDefinition>,
        issues: MutableList<CatalogIssue>
    ) {
        val duplicateKeys = entries.values.groupBy { it.key.value }.filterValues { it.size > 1 }
        duplicateKeys.keys.forEach { issues += CatalogIssue("entries", true, "Duplicate canonical key $it") }

        bundles.values.forEach { bundle ->
            bundle.explicitEntryIds.filterNot { entries.containsKey(it) }.forEach { missing ->
                issues += CatalogIssue("bundles.${bundle.id}.entries", true, "Unknown entry '$missing'")
            }
            bundle.selectors.filterNot { BundleMatcher.isSupportedField(it.field) }.forEach {
                issues += CatalogIssue("bundles.${bundle.id}.selector", true, "Unknown selector field '${it.field}'")
            }
            if (bundle.resolvedEntryIds.isEmpty()) {
                issues += CatalogIssue("bundles.${bundle.id}", true, "Bundle resolves to zero entries")
            }
            if (bundle.completion == BundleCompletion.THRESHOLD &&
                (bundle.threshold == null || bundle.threshold <= 0 || bundle.threshold > bundle.resolvedEntryIds.size)
            ) {
                issues += CatalogIssue("bundles.${bundle.id}.threshold", true, "Threshold must be between 1 and resolved entry count")
            }
            validateRewards("bundles.${bundle.id}.rewards", bundle.rewards, issues)
        }

        milestones.values.forEach { milestone ->
            if (milestone.threshold <= 0) issues += CatalogIssue("milestones.${milestone.id}.threshold", true, "Threshold must be positive")
            validateRewards("milestones.${milestone.id}.rewards", milestone.rewards, issues)
        }
    }

    private fun validateRewards(path: String, rewards: List<com.omni.codex.api.RewardDefinition>, issues: MutableList<CatalogIssue>) {
        rewards.forEach { reward ->
            if (reward.id.isBlank()) issues += CatalogIssue(path, true, "Reward ID cannot be blank")
            if (reward.type == RewardType.COMMAND) {
                Regex("\\{([^}]+)}").findAll(reward.value).map { it.groupValues[1] }
                    .filterNot { it in setOf("player", "uuid", "bundle", "milestone") }
                    .forEach { issues += CatalogIssue("$path.${reward.id}", true, "Unsupported command placeholder '{$it}'") }
            }
        }
    }
}
