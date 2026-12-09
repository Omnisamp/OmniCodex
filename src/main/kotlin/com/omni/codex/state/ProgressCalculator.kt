package com.omni.codex.state

import com.omni.codex.api.CatalogEntry
import com.omni.codex.api.CodexEntryKind
import com.omni.codex.api.ProgressScope
import com.omni.codex.api.ProgressSnapshot
import com.omni.codex.catalog.BundleCompletion
import com.omni.codex.catalog.BundleDefinition
import com.omni.codex.catalog.CatalogRegistry

class ProgressCalculator(private val registryProvider: () -> CatalogRegistry) {
    fun snapshot(discoveries: Set<String>): ProgressSnapshot {
        val entries = registryProvider().entries.values
        fun count(kind: CodexEntryKind) = entries.count { it.key.kind == kind && it.key.value in discoveries }
        val items = count(CodexEntryKind.ITEM)
        val mobs = count(CodexEntryKind.MOB)
        val content = count(CodexEntryKind.CONTENT)
        return ProgressSnapshot(items + mobs + content, items, mobs, content)
    }

    fun countScope(discoveries: Set<String>, scope: ProgressScope, category: String? = null): Int =
        registryProvider().entries.values.count { entry ->
            entry.key.value in discoveries &&
                (scope == ProgressScope.ALL || entry.key.kind.name == scope.name) &&
                (category == null || entry.category.equals(category, ignoreCase = true))
        }

    fun bundleProgress(discoveries: Set<String>, bundle: BundleDefinition): Pair<Int, Int> {
        val found = bundle.resolvedEntryIds.count { id -> registryProvider().entries[id]?.key?.value in discoveries }
        return found to bundle.resolvedEntryIds.size
    }

    fun bundleComplete(discoveries: Set<String>, bundle: BundleDefinition): Boolean {
        val (found, total) = bundleProgress(discoveries, bundle)
        return when (bundle.completion) {
            BundleCompletion.ALL -> total > 0 && found == total
            BundleCompletion.THRESHOLD -> bundle.threshold != null && found >= bundle.threshold
        }
    }

    fun matches(entry: CatalogEntry, kind: CodexEntryKind?, category: String?): Boolean =
        (kind == null || entry.key.kind == kind) && (category == null || entry.category.equals(category, true))
}
