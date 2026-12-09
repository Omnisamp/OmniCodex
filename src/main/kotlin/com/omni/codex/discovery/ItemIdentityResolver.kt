package com.omni.codex.discovery

import com.omni.codex.api.EntryKey
import org.bukkit.inventory.ItemStack

class ItemIdentityResolver {
    fun resolve(item: ItemStack): EntryKey? {
        if (item.type.isAir) return null
        resolveMmo(item)?.let { return it }
        return EntryKey.itemVanilla(item.type.name)
    }

    private fun resolveMmo(item: ItemStack): EntryKey? = runCatching {
        if (!org.bukkit.Bukkit.getPluginManager().isPluginEnabled("MMOItems")) return null
        val clazz = Class.forName("net.Indyuce.mmoitems.MMOItems")
        val type = clazz.getMethod("getTypeName", ItemStack::class.java).invoke(null, item) as? String
        val id = clazz.getMethod("getID", ItemStack::class.java).invoke(null, item) as? String
        if (type.isNullOrBlank() || id.isNullOrBlank()) null else EntryKey.itemMmo(type, id)
    }.getOrNull()
}
