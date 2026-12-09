package com.omni.codex.storage

import com.omni.codex.api.RewardEntitlement
import com.omni.codex.api.RewardState
import com.omni.codex.api.RewardType
import com.omni.codex.api.SourceContext
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SqliteCodexDatabase(private val file: File) : CodexDatabase {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "OmniCodex-SQLite").apply { isDaemon = true }
    }
    private lateinit var connection: Connection

    fun open() {
        file.parentFile?.mkdirs()
        Class.forName("org.sqlite.JDBC")
        connection = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")
        connection.createStatement().use { statement ->
            statement.execute("PRAGMA journal_mode=WAL")
            statement.execute("PRAGMA synchronous=NORMAL")
            statement.execute("PRAGMA busy_timeout=5000")
        }
        SchemaMigrator().migrate(connection)
    }

    override fun loadPlayer(playerUuid: UUID): CompletableFuture<PlayerDatabaseSnapshot> = enqueue {
        val discoveries = linkedSetOf<String>()
        connection.prepareStatement("SELECT entry_key FROM discoveries WHERE player_uuid = ?").use { statement ->
            statement.setString(1, playerUuid.toString())
            statement.executeQuery().use { result ->
                while (result.next()) discoveries += result.getString("entry_key")
            }
        }
        val rewards = mutableListOf<RewardEntitlement>()
        connection.prepareStatement(
            "SELECT reward_key, reward_type, payload, state, created_at, claimed_at, last_error " +
                "FROM reward_entitlements WHERE player_uuid = ? ORDER BY created_at ASC"
        ).use { statement ->
            statement.setString(1, playerUuid.toString())
            statement.executeQuery().use { result ->
                while (result.next()) {
                    val state = runCatching { RewardState.valueOf(result.getString("state")) }.getOrDefault(RewardState.RETRYABLE)
                    val type = runCatching { RewardType.valueOf(result.getString("reward_type")) }.getOrDefault(RewardType.MESSAGE)
                    rewards += RewardEntitlement(
                        playerUuid = playerUuid,
                        rewardKey = result.getString("reward_key"),
                        type = type,
                        payload = result.getString("payload"),
                        state = state,
                        createdAt = result.getLong("created_at"),
                        claimedAt = result.getLong("claimed_at").takeIf { !result.wasNull() },
                        lastError = result.getString("last_error")
                    )
                }
            }
        }
        PlayerDatabaseSnapshot(discoveries, rewards)
    }

    override fun insertDiscovery(playerUuid: UUID, entryKey: String, sourceContext: SourceContext): CompletableFuture<Boolean> = enqueue {
        connection.prepareStatement(
            "INSERT OR IGNORE INTO discoveries(player_uuid, entry_key, first_discovered_at, source, source_ref) VALUES (?, ?, ?, ?, ?)"
        ).use { statement ->
            statement.setString(1, playerUuid.toString())
            statement.setString(2, entryKey)
            statement.setLong(3, sourceContext.timestamp)
            statement.setString(4, sourceContext.source)
            statement.setString(5, sourceContext.reference)
            statement.executeUpdate() == 1
        }
    }

    override fun insertReward(entitlement: RewardEntitlement): CompletableFuture<Boolean> = enqueue {
        connection.prepareStatement(
            "INSERT OR IGNORE INTO reward_entitlements(player_uuid, reward_key, reward_type, payload, state, created_at, claimed_at, last_error) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
        ).use { statement ->
            statement.setString(1, entitlement.playerUuid.toString())
            statement.setString(2, entitlement.rewardKey)
            statement.setString(3, entitlement.type.name)
            statement.setString(4, entitlement.payload)
            statement.setString(5, entitlement.state.name)
            statement.setLong(6, entitlement.createdAt)
            if (entitlement.claimedAt == null) statement.setObject(7, null) else statement.setLong(7, entitlement.claimedAt!!)
            statement.setString(8, entitlement.lastError)
            statement.executeUpdate() == 1
        }
    }

    override fun updateRewardState(
        playerUuid: UUID,
        rewardKey: String,
        state: String,
        claimedAt: Long?,
        error: String?
    ): CompletableFuture<Boolean> = enqueue {
        connection.prepareStatement(
            "UPDATE reward_entitlements SET state = ?, claimed_at = ?, last_error = ? WHERE player_uuid = ? AND reward_key = ?"
        ).use { statement ->
            statement.setString(1, state)
            if (claimedAt == null) statement.setObject(2, null) else statement.setLong(2, claimedAt)
            statement.setString(3, error)
            statement.setString(4, playerUuid.toString())
            statement.setString(5, rewardKey)
            statement.executeUpdate() == 1
        }
    }

    override fun deleteDiscovery(playerUuid: UUID, entryKey: String): CompletableFuture<Boolean> = enqueue {
        connection.prepareStatement("DELETE FROM discoveries WHERE player_uuid = ? AND entry_key = ?").use { statement ->
            statement.setString(1, playerUuid.toString())
            statement.setString(2, entryKey)
            statement.executeUpdate() == 1
        }
    }

    private fun <T> enqueue(operation: () -> T): CompletableFuture<T> =
        CompletableFuture.supplyAsync(operation, executor)

    override fun shutdown(timeoutSeconds: Long) {
        executor.shutdown()
        runCatching { executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS) }
        runCatching { connection.close() }
    }
}
