package com.omni.codex.command

import com.omni.codex.OmniCodexPlugin
import com.omni.codex.gui.LibraryMenu
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player

class OmniCodexCommand(private val plugin: OmniCodexPlugin) : CommandExecutor, TabCompleter {
    private val menu = LibraryMenu(plugin)

    init {
        plugin.server.pluginManager.registerEvents(menu, plugin)
    }

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (args.isEmpty()) {
            val player = sender as? Player ?: return playerOnly(sender)
            if (!player.hasPermission("omnicodex.use")) return noPermission(sender)
            menu.openMain(player)
            return true
        }
        return when (args[0].lowercase()) {
            "library" -> library(sender, args)
            "bundle" -> bundle(sender, args)
            "stats" -> stats(sender)
            "rewards" -> rewards(sender)
            "version" -> version(sender)
            "admin" -> admin(sender, args)
            "reload" -> adminReload(sender)
            "validate" -> validate(sender)
            "grant" -> grant(sender, args)
            "reset" -> reset(sender, args)
            "debug" -> debug(sender, args)
            "sync" -> sync(sender, args)
            else -> help(sender)
        }
    }

    private fun version(sender: CommandSender): Boolean {
        if (!sender.hasPermission("omnicodex.use") && !sender.hasPermission("omnicodex.admin")) {
            return noPermission(sender)
        }
        plugin.updateChecker.sendVersionReport(sender)
        return true
    }

    private fun admin(sender: CommandSender, args: Array<out String>): Boolean {
        if (!sender.hasPermission("omnicodex.admin")) return noPermission(sender)
        val sub = args.getOrNull(1)?.lowercase()
        if (sub == null || sub == "gui") {
            val player = sender as? Player
            if (player != null) {
                menu.openAdmin(player)
                return true
            }
            return adminStats(sender, null)
        }
        return when (sub) {
            "sample", "unlock-sample" -> adminSample(sender, args.getOrNull(2))
            "stats" -> adminStats(sender, args.getOrNull(2))
            "reload" -> adminReload(sender)
            "validate" -> validate(sender)
            "version" -> version(sender)
            else -> {
                sender.sendMessage("§cUsage: /omnicodex admin [gui|sample [player]|stats [player]|reload|validate|version]")
                true
            }
        }
    }

    private fun adminSample(sender: CommandSender, targetName: String?): Boolean {
        if (!sender.hasPermission("omnicodex.admin.grant") && !sender.hasPermission("omnicodex.admin")) {
            return noPermission(sender)
        }
        val target = if (targetName != null) Bukkit.getPlayerExact(targetName) else (sender as? Player)
        if (target == null) {
            sender.sendMessage("§cTarget player must be online.")
            return true
        }
        val unlocked = plugin.discovery.unlockSampleEntries(target.uniqueId, 1)
        plugin.auditLog.record(sender, "admin-sample", target.uniqueId, "count=$unlocked")
        sender.sendMessage(plugin.message("sample-unlocked", mapOf("count" to unlocked.toString(), "player" to target.name)))
        return true
    }

    private fun adminStats(sender: CommandSender, targetName: String?): Boolean {
        sender.sendMessage("§5OmniCodex Admin §8- §7Entries: §f${plugin.catalog.entries.size} §7| Bundles: §f${plugin.catalog.bundles.size} §7| Milestones: §f${plugin.catalog.milestones.size} §7| Issues: §f${plugin.lastCatalogIssues.size}")
        if (targetName != null) {
            val target = Bukkit.getPlayerExact(targetName)
            if (target == null) {
                sender.sendMessage("§cTarget player must be online.")
                return true
            }
            val progress = plugin.discovery.getPlayerProgress(target.uniqueId)
            val pending = plugin.discovery.getPendingRewards(target.uniqueId).size
            sender.sendMessage("§7Player §f${target.name}§7: §f${progress.total}/${plugin.catalog.entries.size} §7discovered (§f${progress.items} items, ${progress.mobs} mobs, ${progress.content} content§7), pending rewards=§f$pending")
        }
        return true
    }

    private fun library(sender: CommandSender, args: Array<out String>): Boolean {
        val player = sender as? Player ?: return playerOnly(sender)
        val category = args.getOrNull(1)
        if (category == null) menu.openMain(player) else if (plugin.catalog.categories().contains(category.lowercase())) menu.openCategory(player, category.lowercase())
        else sender.sendMessage(plugin.message("unknown-entry", mapOf("entry" to category)))
        return true
    }

    private fun bundle(sender: CommandSender, args: Array<out String>): Boolean {
        val player = sender as? Player ?: return playerOnly(sender)
        val id = args.getOrNull(1) ?: return help(sender)
        if (plugin.catalog.bundles[id] == null) sender.sendMessage(plugin.message("unknown-entry", mapOf("entry" to id)))
        else menu.openBundle(player, id)
        return true
    }

    private fun stats(sender: CommandSender): Boolean {
        val player = sender as? Player ?: return playerOnly(sender)
        val progress = plugin.discovery.getPlayerProgress(player.uniqueId)
        sender.sendMessage("§8[§5OmniCodex§8] §f${progress.total}/${plugin.catalog.entries.size} §7unique discoveries (§f${progress.items} items, ${progress.mobs} mobs, ${progress.content} content§7)")
        return true
    }

    private fun rewards(sender: CommandSender): Boolean {
        val player = sender as? Player ?: return playerOnly(sender)
        menu.openRewards(player)
        return true
    }

    private fun adminReload(sender: CommandSender): Boolean {
        if (!sender.hasPermission("omnicodex.admin.reload") && !sender.hasPermission("omnicodex.admin")) return noPermission(sender)
        if (plugin.reloadCatalog()) sender.sendMessage(plugin.message("reload-success", mapOf(
            "entries" to plugin.catalog.entries.size.toString(),
            "bundles" to plugin.catalog.bundles.size.toString(),
            "milestones" to plugin.catalog.milestones.size.toString()
        ))) else sender.sendMessage(plugin.message("reload-failed"))
        return true
    }

    private fun validate(sender: CommandSender): Boolean {
        if (!sender.hasPermission("omnicodex.admin.validate") && !sender.hasPermission("omnicodex.admin")) return noPermission(sender)
        sender.sendMessage(plugin.message("validation-header"))
        val issues = plugin.lastCatalogIssues
        if (issues.isEmpty()) sender.sendMessage(plugin.message("validation-ok"))
        issues.take(30).forEach { issue ->
            val color = if (issue.error) "§c" else "§e"
            sender.sendMessage("$color${issue.path}: ${issue.message}")
        }
        sender.sendMessage("§7Active: §f${plugin.catalog.entries.size} entries, ${plugin.catalog.bundles.size} bundles, ${plugin.catalog.milestones.size} milestones")
        return true
    }

    private fun grant(sender: CommandSender, args: Array<out String>): Boolean {
        if (!sender.hasPermission("omnicodex.admin.grant")) return noPermission(sender)
        val targetName = args.getOrNull(1) ?: return help(sender)
        val reference = args.getOrNull(2) ?: return help(sender)
        val target = Bukkit.getPlayerExact(targetName) ?: run {
            sender.sendMessage("§cTarget player must be online.")
            return true
        }
        if (!plugin.discovery.grant(target.uniqueId, reference)) sender.sendMessage(plugin.message("unknown-entry", mapOf("entry" to reference)))
        else {
            plugin.auditLog.record(sender, "grant", target.uniqueId, reference)
            sender.sendMessage(plugin.message("grant-success", mapOf("entry" to reference, "player" to target.name)))
        }
        return true
    }

    private fun reset(sender: CommandSender, args: Array<out String>): Boolean {
        if (!sender.hasPermission("omnicodex.admin.reset")) return noPermission(sender)
        val targetName = args.getOrNull(1) ?: return help(sender)
        val reference = args.getOrNull(2) ?: return help(sender)
        if (args.getOrNull(3) != "confirm") {
            sender.sendMessage("§cThis removes one discovery. Add the exact word 'confirm' to continue.")
            return true
        }
        val target = Bukkit.getPlayerExact(targetName) ?: run {
            sender.sendMessage("§cTarget player must be online.")
            return true
        }
        if (!plugin.discovery.reset(target.uniqueId, reference)) sender.sendMessage(plugin.message("unknown-entry", mapOf("entry" to reference)))
        else {
            plugin.auditLog.record(sender, "reset-discovery", target.uniqueId, reference)
            sender.sendMessage(plugin.message("reset-success", mapOf("entry" to reference, "player" to target.name)))
        }
        return true
    }

    private fun debug(sender: CommandSender, args: Array<out String>): Boolean {
        if (!sender.hasPermission("omnicodex.admin.debug")) return noPermission(sender)
        val target = Bukkit.getPlayerExact(args.getOrNull(1) ?: "")
        if (target == null) {
            sender.sendMessage("§cTarget must be online.")
            return true
        }
        val state = plugin.discovery.state(target.uniqueId)
        sender.sendMessage("§7Player: §f${target.name} §7loaded=§f${state != null && !state.loading} §7discoveries=§f${state?.discoveries?.size ?: 0} §7pending=§f${plugin.discovery.getPendingRewards(target.uniqueId).size}")
        return true
    }

    private fun sync(sender: CommandSender, args: Array<out String>): Boolean {
        if (!sender.hasPermission("omnicodex.admin.sync")) return noPermission(sender)
        val result = when (args.getOrNull(1)?.lowercase()) {
            "items" -> plugin.catalogSync.syncItems()
            "mobs" -> plugin.catalogSync.syncMobs()
            else -> {
                sender.sendMessage("§eUsage: /oc sync <items|mobs>")
                return true
            }
        }
        sender.sendMessage(if (result.success) "§a${result.message}" else "§c${result.message}")
        return true
    }

    private fun help(sender: CommandSender): Boolean {
        sender.sendMessage("§d/oc §7| §f/oc library [category] §7| §f/oc bundle <id> §7| §f/oc stats §7| §f/oc rewards §7| §f/oc version")
        if (sender.hasPermission("omnicodex.admin")) {
            sender.sendMessage("§c/oc admin [gui|sample|stats|reload|validate|version] §7| §c/oc grant, reset, sync, debug")
        }
        return true
    }

    private fun playerOnly(sender: CommandSender): Boolean {
        sender.sendMessage(plugin.message("player-only"))
        return true
    }

    private fun noPermission(sender: CommandSender): Boolean {
        sender.sendMessage(plugin.message("no-permission"))
        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): MutableList<String> {
        if (args.size == 1) {
            val base = mutableListOf("library", "bundle", "stats", "rewards", "version")
            if (sender.hasPermission("omnicodex.admin")) {
                base += listOf("admin", "reload", "validate", "grant", "reset", "debug", "sync")
            }
            return base.filter { it.startsWith(args[0], true) }.toMutableList()
        }
        if (args.size == 2 && args[0].equals("admin", true)) {
            return listOf("gui", "sample", "stats", "reload", "validate", "version")
                .filter { it.startsWith(args[1], true) }.toMutableList()
        }
        if (args.size == 3 && args[0].equals("admin", true) &&
            (args[1].equals("sample", true) || args[1].equals("stats", true))
        ) {
            return Bukkit.getOnlinePlayers().map { it.name }.filter { it.startsWith(args[2], true) }.toMutableList()
        }
        if (args.size == 2 && args[0].equals("bundle", true)) return plugin.catalog.bundles.keys.filter { it.startsWith(args[1], true) }.toMutableList()
        if (args.size == 2 && args[0].equals("library", true)) return plugin.catalog.categories().filter { it.startsWith(args[1], true) }.toMutableList()
        if (args.size == 2 && args[0].equals("sync", true)) return mutableListOf("items", "mobs")
        if (args.size == 3 && (args[0].equals("grant", true) || args[0].equals("reset", true))) return plugin.catalog.entries.keys.filter { it.startsWith(args[2], true) }.toMutableList()
        return mutableListOf()
    }
}
