package com.omni.codex.api

import org.bukkit.Material

data class CatalogEntry(
    val id: String,
    val key: EntryKey,
    val displayName: String,
    val icon: Material,
    val category: String,
    val type: String?,
    val tier: String?,
    val tags: Set<String>,
    val description: List<String>
)
