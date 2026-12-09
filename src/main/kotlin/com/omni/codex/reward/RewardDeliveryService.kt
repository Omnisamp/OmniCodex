package com.omni.codex.reward

import com.omni.codex.api.ClaimResult
import com.omni.codex.api.RewardState
import com.omni.codex.api.RewardType
import com.omni.codex.storage.CodexDatabase
import com.omni.codex.storage.PlayerStateCache
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class RewardDeliveryService(
    private val plugin: JavaPlugin,
    private val database: CodexDatabase,
    private val cache: PlayerStateCache
) {
    private val claimLocks = ConcurrentHashMap.newKeySet<String>()

    fun claim(player: Player, rewardKey: String): ClaimResult {
        val state = cache.get(player.uniqueId) ?: return ClaimResult(false, "Your library is still loading.")
        val reward = state.rewards[rewardKey] ?: return ClaimResult(false, "Reward not found.")
        if (reward.state == RewardState.DELIVERED) return ClaimResult(false, "Reward has already been claimed.")
        val lockKey = "${player.uniqueId}:$rewardKey"
        if (!claimLocks.add(lockKey)) return ClaimResult(false, "Reward is already being claimed.")
        return try {
            reward.state = RewardState.DELIVERING
            database.updateRewardState(player.uniqueId, rewardKey, RewardState.DELIVERING.name, null, null)
            val result = deliver(player, reward.rewardKey, reward.type, RewardPayload.decode(reward.payload))
            if (result.success) {
                reward.state = RewardState.DELIVERED
                reward.claimedAt = System.currentTimeMillis()
                reward.lastError = null
                database.updateRewardState(player.uniqueId, rewardKey, RewardState.DELIVERED.name, reward.claimedAt, null)
            } else {
                reward.state = RewardState.RETRYABLE
                reward.lastError = result.message
                database.updateRewardState(player.uniqueId, rewardKey, RewardState.RETRYABLE.name, null, result.message)
            }
            result
        } finally {
            claimLocks.remove(lockKey)
        }
    }

    private fun deliver(player: Player, rewardKey: String, type: RewardType, payload: DecodedRewardPayload): ClaimResult = when (type) {
        RewardType.COMMAND -> {
            val command = replacePlaceholders(payload.value, player, rewardKey)
            val success = runCatching { Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command) }.getOrDefault(false)
            if (success) ClaimResult(true, "Reward claimed.") else ClaimResult(false, "Configured command failed.")
        }
        RewardType.PERMISSION -> deliverPermission(player, payload.value)
        RewardType.VANILLA_ITEM -> deliverVanillaItem(player, payload)
        RewardType.MMOITEM -> deliverMmoItem(player, payload)
        RewardType.SOUND -> {
            val sound = runCatching { Sound.valueOf(payload.value.uppercase()) }.getOrNull()
            if (sound == null) ClaimResult(false, "Unknown sound '${payload.value}'.")
            else { player.playSound(player.location, sound, 1f, 1f); ClaimResult(true, "Reward claimed.") }
        }
        RewardType.MESSAGE -> {
            player.sendMessage(payload.value.replace('&', '§'))
            ClaimResult(true, "Reward claimed.")
        }
    }

    private fun deliverVanillaItem(player: Player, payload: DecodedRewardPayload): ClaimResult {
        val material = runCatching { Material.valueOf((payload.material ?: payload.value).uppercase()) }.getOrNull()
            ?: return ClaimResult(false, "Unknown item material.")
        val amount = payload.amount
        if (!canFit(player.inventory, material, amount)) return ClaimResult(false, "Inventory is full.")
        player.inventory.addItem(ItemStack(material, amount))
        return ClaimResult(true, "Reward claimed.")
    }

    private fun deliverPermission(player: Player, permission: String): ClaimResult {
        return runCatching {
            val permissionClass = Class.forName("net.milkbowl.vault.permission.Permission")
            val registration = Bukkit.getServicesManager().getRegistration(permissionClass)
                ?: return ClaimResult(false, "Vault permission provider is unavailable.")
            val provider = registration.provider
            val method = provider.javaClass.methods.firstOrNull {
                it.name == "playerAdd" && it.parameterTypes.size == 3
            } ?: return ClaimResult(false, "Vault permission provider does not support grants.")
            val result = method.invoke(provider, player.world.name, player, permission)
            if (result is Boolean && !result) ClaimResult(false, "Permission provider rejected the grant.")
            else ClaimResult(true, "Reward claimed.")
        }.getOrElse { ClaimResult(false, "Vault permission provider is unavailable.") }
    }

    private fun deliverMmoItem(player: Player, payload: DecodedRewardPayload): ClaimResult {
        val parts = payload.value.split(':', limit = 2)
        if (parts.size != 2) return ClaimResult(false, "MMOITEM reward must use TYPE:ID.")
        val stack = runCatching {
            val clazz = Class.forName("net.Indyuce.mmoitems.MMOItems")
            val instance = clazz.getField("plugin").get(null)
            instance.javaClass.getMethod("getItem", String::class.java, String::class.java)
                .invoke(instance, parts[0], parts[1]) as? ItemStack
        }.getOrNull() ?: return ClaimResult(false, "MMOItems is unavailable or the item does not exist.")
        stack.amount = payload.amount
        if (!canFit(player.inventory, stack.type, payload.amount)) return ClaimResult(false, "Inventory is full.")
        player.inventory.addItem(stack)
        return ClaimResult(true, "Reward claimed.")
    }

    private fun canFit(inventory: Inventory, material: Material, amount: Int): Boolean {
        var remaining = amount
        inventory.storageContents.forEach { stack ->
            if (stack != null && stack.type == material) remaining -= stack.maxStackSize - stack.amount
        }
        inventory.storageContents.forEach { stack ->
            if (stack == null || stack.type.isAir) remaining -= material.maxStackSize
        }
        return remaining <= 0
    }

    private fun replacePlaceholders(command: String, player: Player, rewardKey: String): String = command
        .replace("{player}", player.name)
        .replace("{uuid}", player.uniqueId.toString())
        .replace("{bundle}", rewardKey.substringAfter("bundle:", "").substringBefore(':'))
        .replace("{milestone}", rewardKey.substringAfter("milestone:", "").substringBefore(':'))

    fun pending(playerUuid: UUID) = cache.get(playerUuid)?.rewards?.values
        ?.filter { it.state != RewardState.DELIVERED }
        ?.toList().orEmpty()
}
