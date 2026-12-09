package com.omni.codex.gui

import com.omni.codex.OmniCodexPlugin
import com.omni.codex.api.CatalogEntry
import com.omni.codex.api.RewardEntitlement
import com.omni.codex.api.RewardState
import com.omni.codex.config.UnknownEntryMode
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack

class LibraryMenu(private val plugin: OmniCodexPlugin) : Listener {
    fun openMain(player: Player) {
        val holder = holder("main", player)
        val inventory = create(holder, 54, plugin.uiText("gui-title-main", "&5OmniCodex &8- &dLibrary"))
        val progress = plugin.discovery.getPlayerProgress(player.uniqueId)
        inventory.setItem(4, item(Material.BOOK, "§dYour Collection", listOf(
            "§7Total: §f${progress.total}/${plugin.catalog.entries.size}",
            "§7Items: §f${progress.items}",
            "§7Mobs: §f${progress.mobs}",
            "§7Content: §f${progress.content}"
        )))

        plugin.catalog.categories().take(7).forEachIndexed { index, category ->
            val slot = 10 + index
            val count = plugin.catalog.entries.values.count { it.category.equals(category, true) }
            inventory.setItem(slot, item(categoryIcon(category), "§e${category.replaceFirstChar { it.uppercase() }}", listOf(
                "§7Entries: §f$count",
                "§eClick to browse category"
            )))
            holder.actions[slot] = "category:$category"
        }
        plugin.catalog.bundles.values.take(7).forEachIndexed { index, bundle ->
            val slot = 28 + index
            val bundleProgress = plugin.discovery.getBundleProgress(player.uniqueId, bundle.id)
            inventory.setItem(slot, item(Material.ENDER_CHEST, "§6${bundle.displayName}", listOf(
                "§7Progress: §f${bundleProgress.first}/${bundleProgress.second}",
                "§7Rewards: §f${bundle.rewards.size}",
                "§eClick to inspect bundle"
            )))
            holder.actions[slot] = "bundle:${bundle.id}"
        }
        inventory.setItem(49, item(Material.CHEST, "§aReward Inbox", listOf("§7Pending: §f${plugin.discovery.getPendingRewards(player.uniqueId).size}")))
        holder.actions[49] = "rewards"
        if (player.hasPermission("omnicodex.admin")) {
            inventory.setItem(53, item(Material.COMPARATOR, "§cAdmin Panel", listOf("§7Manage catalog and sample entries")))
            holder.actions[53] = "admin"
        }
        player.openInventory(inventory)
    }

    fun openAdmin(player: Player) {
        if (!player.hasPermission("omnicodex.admin")) {
            player.sendMessage(plugin.message("no-permission"))
            return
        }
        val holder = holder("admin", player)
        val inventory = create(holder, 27, plugin.uiText("gui-title-admin", "&5OmniCodex &8- &cAdmin Panel"))
        inventory.setItem(10, item(Material.BOOK, "§dCatalog Overview", listOf(
            "§7Entries: §f${plugin.catalog.entries.size}",
            "§7Bundles: §f${plugin.catalog.bundles.size}",
            "§7Milestones: §f${plugin.catalog.milestones.size}",
            "§7Categories: §f${plugin.catalog.categories().joinToString(", ")}",
            "§7Validation issues: §f${plugin.lastCatalogIssues.size}"
        )))
        inventory.setItem(12, item(Material.NETHER_STAR, "§aUnlock Sample Entries", listOf(
            "§7Unlocks 1 sample entry per category",
            "§7for your player profile.",
            "§eClick to unlock samples"
        )))
        holder.actions[12] = "admin-sample"

        inventory.setItem(14, item(Material.WRITABLE_BOOK, "§bValidate Catalog", listOf(
            "§7Prints validation issues to chat.",
            "§eClick to inspect"
        )))
        holder.actions[14] = "admin-validate"

        inventory.setItem(16, item(Material.LIME_DYE, "§eReload Catalog", listOf(
            "§7Reloads config, messages, entries,",
            "§7bundles, and milestones.",
            "§eClick to reload"
        )))
        holder.actions[16] = "admin-reload"

        inventory.setItem(22, item(Material.ARROW, "§eBack to Library", emptyList()))
        holder.actions[22] = "main"
        player.openInventory(inventory)
    }

    fun openCategory(player: Player, category: String, page: Int = 0) {
        val holder = holder("category", player, page, category = category)
        val title = plugin.uiText("gui-title-category", "&5Codex &8- &f{category}", mapOf("category" to category))
        val inventory = create(holder, 54, title)
        val entries = plugin.catalog.entries.values.filter { it.category.equals(category, true) }.sortedBy { it.displayName }
        addEntryPage(inventory, holder, entries, player, page)
        navigation(inventory, holder, page, entries.size, "main")
        player.openInventory(inventory)
    }

    fun openBundle(player: Player, bundleId: String) {
        val bundle = plugin.catalog.bundles[bundleId] ?: return
        val holder = holder("bundle", player, bundleId = bundleId)
        val title = plugin.uiText("gui-title-bundle", "&5Codex &8- &6{bundle}", mapOf("bundle" to bundle.displayName))
        val inventory = create(holder, 54, title)
        val progress = plugin.discovery.getBundleProgress(player.uniqueId, bundle.id)
        inventory.setItem(4, item(Material.ENDER_CHEST, "§6${bundle.displayName}", listOf(
            "§7Progress: §f${progress.first}/${progress.second}",
            "§7Completion: §f${bundle.completion.name}"
        )))
        val entries = bundle.resolvedEntryIds.mapNotNull { plugin.catalog.entries[it] }
        addEntryPage(inventory, holder, entries, player, 0, startSlot = 9, pageSize = 36)
        inventory.setItem(49, item(Material.CHEST, "§aReward Inbox", listOf("§7Claim completed rewards")))
        holder.actions[49] = "rewards"
        inventory.setItem(45, item(Material.ARROW, "§eBack", emptyList()))
        holder.actions[45] = "main"
        player.openInventory(inventory)
    }

    fun openEntry(player: Player, entryId: String, backAction: String = "main") {
        val entry = plugin.catalog.entries[entryId] ?: return
        val holder = holder("entry", player)
        val inventory = create(holder, 27, plugin.uiText("gui-title-entry", "&5Codex &8- &fEntry"))
        val discovered = plugin.discovery.isDiscovered(player.uniqueId, entry.key)
        val display = if (discovered || plugin.codexConfig.unknownEntryMode == UnknownEntryMode.NAME_ONLY) entry.displayName else "Unknown Discovery"
        val icon = if (discovered || plugin.codexConfig.unknownEntryMode == UnknownEntryMode.NAME_ONLY) entry.icon else Material.BLACK_STAINED_GLASS_PANE
        val lore = mutableListOf(
            if (discovered) "§aDiscovered" else "§8Not discovered",
            "§7Key: §8${if (discovered) entry.key.value else "???"}",
            "§7Category: §f${entry.category}"
        )
        entry.tier?.let { lore += "§7Tier: §f$it" }
        if (discovered) lore += entry.description.map { "§7$it" }
        inventory.setItem(13, item(icon, "§f$display", lore))
        inventory.setItem(18, item(Material.ARROW, "§eBack", emptyList()))
        holder.actions[18] = backAction
        player.openInventory(inventory)
    }

    fun openRewards(player: Player) {
        val holder = holder("rewards", player)
        val inventory = create(holder, 54, plugin.uiText("gui-title-rewards", "&5Codex &8- &aRewards"))
        val pending = plugin.discovery.getPendingRewards(player.uniqueId)
        if (pending.isEmpty()) inventory.setItem(22, item(Material.BARRIER, "§7No pending rewards", emptyList()))
        pending.take(45).forEachIndexed { index, reward ->
            inventory.setItem(index, rewardItem(reward))
            holder.actions[index] = "claim:${reward.rewardKey}"
        }
        inventory.setItem(49, item(Material.ARROW, "§eBack", emptyList()))
        holder.actions[49] = "main"
        player.openInventory(inventory)
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    fun onClick(event: InventoryClickEvent) {
        val holder = event.view.topInventory.holder as? CodexMenuHolder ?: return
        event.isCancelled = true
        val player = event.whoClicked as? Player ?: return
        if (holder.playerUuid != player.uniqueId) return
        val action = holder.actions[event.rawSlot] ?: return
        when {
            action == "main" -> openMain(player)
            action == "admin" -> openAdmin(player)
            action == "admin-sample" -> {
                if (!player.hasPermission("omnicodex.admin.grant") && !player.hasPermission("omnicodex.admin")) return
                val count = plugin.discovery.unlockSampleEntries(player.uniqueId, 1)
                plugin.auditLog.record(player, "admin-sample", player.uniqueId, "count=$count")
                player.sendMessage(plugin.message("sample-unlocked", mapOf("count" to count.toString(), "player" to player.name)))
                openAdmin(player)
            }
            action == "admin-validate" -> {
                if (!player.hasPermission("omnicodex.admin.validate") && !player.hasPermission("omnicodex.admin")) return
                player.sendMessage(plugin.message("validation-header"))
                val issues = plugin.lastCatalogIssues
                if (issues.isEmpty()) player.sendMessage(plugin.message("validation-ok"))
                issues.take(30).forEach { issue ->
                    val color = if (issue.error) "§c" else "§e"
                    player.sendMessage("$color${issue.path}: ${issue.message}")
                }
                openAdmin(player)
            }
            action == "admin-reload" -> {
                if (!player.hasPermission("omnicodex.admin.reload") && !player.hasPermission("omnicodex.admin")) return
                if (plugin.reloadCatalog()) {
                    player.sendMessage(plugin.message("reload-success", mapOf(
                        "entries" to plugin.catalog.entries.size.toString(),
                        "bundles" to plugin.catalog.bundles.size.toString(),
                        "milestones" to plugin.catalog.milestones.size.toString()
                    )))
                } else {
                    player.sendMessage(plugin.message("reload-failed"))
                }
                openAdmin(player)
            }
            action == "rewards" -> openRewards(player)
            action.startsWith("category:") -> openCategory(player, action.removePrefix("category:"))
            action.startsWith("bundle:") -> openBundle(player, action.removePrefix("bundle:"))
            action.startsWith("entry:") -> {
                val back = when (holder.menu) {
                    "category" -> "category:${holder.category}"
                    "bundle" -> "bundle:${holder.bundleId}"
                    else -> "main"
                }
                openEntry(player, action.removePrefix("entry:"), back)
            }
            action == "page-next" -> openCategory(player, holder.category ?: "general", holder.page + 1)
            action == "page-prev" -> openCategory(player, holder.category ?: "general", (holder.page - 1).coerceAtLeast(0))
            action.startsWith("claim:") -> {
                if (!player.hasPermission("omnicodex.claim")) return
                val key = action.removePrefix("claim:")
                val result = plugin.rewardDelivery.claim(player, key)
                player.sendMessage(if (result.success) "§a${result.message}" else "§e${result.message}")
                openRewards(player)
            }
        }
    }

    private fun categoryIcon(category: String): Material = when (category.lowercase()) {
        "monsters" -> Material.ZOMBIE_HEAD
        "weapons" -> Material.DIAMOND_SWORD
        "exploration" -> Material.COMPASS
        else -> Material.CHEST
    }

    private fun addEntryPage(
        inventory: Inventory,
        holder: CodexMenuHolder,
        entries: List<CatalogEntry>,
        player: Player,
        page: Int,
        startSlot: Int = 0,
        pageSize: Int = 45
    ) {
        val start = page.coerceAtLeast(0) * pageSize
        entries.drop(start).take(pageSize).forEachIndexed { index, entry ->
            val slot = startSlot + index
            val discovered = plugin.discovery.isDiscovered(player.uniqueId, entry.key)
            val icon = if (discovered || plugin.codexConfig.unknownEntryMode == UnknownEntryMode.NAME_ONLY) entry.icon else Material.BLACK_STAINED_GLASS_PANE
            val name = if (discovered || plugin.codexConfig.unknownEntryMode == UnknownEntryMode.NAME_ONLY) entry.displayName else "§8Unknown"
            inventory.setItem(slot, item(icon, "§f$name", listOf(if (discovered) "§aDiscovered" else "§8Not discovered")))
            holder.actions[slot] = "entry:${entry.id}"
        }
    }

    private fun navigation(inventory: Inventory, holder: CodexMenuHolder, page: Int, total: Int, back: String) {
        inventory.setItem(45, item(Material.ARROW, "§eBack", emptyList()))
        holder.actions[45] = back
        if (page > 0) {
            inventory.setItem(48, item(Material.SPECTRAL_ARROW, "§ePrevious", emptyList()))
            holder.actions[48] = "page-prev"
        }
        if ((page + 1) * 45 < total) {
            inventory.setItem(50, item(Material.SPECTRAL_ARROW, "§eNext", emptyList()))
            holder.actions[50] = "page-next"
        }
    }

    private fun rewardItem(reward: RewardEntitlement): ItemStack = item(
        if (reward.state == RewardState.RETRYABLE) Material.REDSTONE else Material.EMERALD,
        "§a${reward.rewardKey}",
        listOf("§7State: §f${reward.state.name}", "§eClick to claim")
    )

    private fun holder(menu: String, player: Player, page: Int = 0, category: String? = null, bundleId: String? = null) =
        CodexMenuHolder(menu, player.uniqueId, page, category, bundleId)

    private fun create(holder: CodexMenuHolder, size: Int, title: String): Inventory {
        val inventory = Bukkit.createInventory(holder, size, title)
        holder.setInventory(inventory)
        return inventory
    }

    private fun item(material: Material, name: String, lore: List<String>): ItemStack {
        val stack = ItemStack(material)
        stack.itemMeta = stack.itemMeta?.apply {
            setDisplayName(name)
            setLore(lore)
        }
        return stack
    }
}
