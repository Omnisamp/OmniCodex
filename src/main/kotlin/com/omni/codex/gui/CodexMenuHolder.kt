package com.omni.codex.gui

import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import java.util.UUID

class CodexMenuHolder(
    val menu: String,
    val playerUuid: UUID,
    val page: Int = 0,
    val category: String? = null,
    val bundleId: String? = null
) : InventoryHolder {
    private lateinit var menuInventory: Inventory
    val actions: MutableMap<Int, String> = linkedMapOf()
    fun setInventory(inventory: Inventory) { menuInventory = inventory }
    override fun getInventory(): Inventory = menuInventory
}
