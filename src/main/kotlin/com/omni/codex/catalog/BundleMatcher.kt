package com.omni.codex.catalog

import com.omni.codex.api.CatalogEntry

object BundleMatcher {
    private val supportedFields = setOf("kind", "source", "type", "id", "category", "tier", "tags", "key")

    fun isSupportedField(field: String): Boolean = field.lowercase() in supportedFields

    fun resolve(entries: Map<String, CatalogEntry>, explicitIds: List<String>, selectors: List<SelectorCondition>): List<String> {
        val selected = linkedSetOf<String>()
        explicitIds.forEach { if (entries.containsKey(it)) selected += it }
        if (selectors.isNotEmpty()) {
            entries.values.filter { entry -> selectors.all { matches(entry, it) } }.forEach { selected += it.id }
        }
        return selected.toList().sorted()
    }

    fun matches(entry: CatalogEntry, condition: SelectorCondition): Boolean {
        val actual = when (condition.field.lowercase()) {
            "kind" -> entry.key.kind.name
            "source" -> entry.key.source
            "type" -> entry.type ?: entry.key.parts.firstOrNull().orEmpty()
            "id" -> entry.key.parts.lastOrNull().orEmpty()
            "category" -> entry.category
            "tier" -> entry.tier.orEmpty()
            "tags" -> entry.tags.joinToString(",")
            "key" -> entry.key.value
            else -> return false
        }
        return when (condition.operator.lowercase()) {
            "equals", "eq" -> actual.equals(condition.value, ignoreCase = true)
            "contains" -> actual.split(',').any { it.trim().equals(condition.value, ignoreCase = true) } ||
                actual.contains(condition.value, ignoreCase = true)
            else -> false
        }
    }
}
