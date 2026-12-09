package com.omni.codex.storage

import java.sql.Connection

/** Applies small, numbered, transactional SQLite migrations. */
class SchemaMigrator {
    fun migrate(connection: Connection) {
        connection.autoCommit = false
        try {
            connection.createStatement().use { statement ->
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS schema_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            }
            val version = connection.prepareStatement("SELECT value FROM schema_meta WHERE key = 'schema_version'").use { statement ->
                statement.executeQuery().use { result -> if (result.next()) result.getString(1).toIntOrNull() ?: 0 else 0 }
            }
            if (version < 1) applyV1(connection)
            ensureIndexes(connection)
            connection.commit()
        } catch (error: Exception) {
            runCatching { connection.rollback() }
            throw error
        } finally {
            connection.autoCommit = true
        }
    }

    private fun applyV1(connection: Connection) {
        val statements = listOf(
            """
            CREATE TABLE IF NOT EXISTS discoveries (
                player_uuid TEXT NOT NULL,
                entry_key TEXT NOT NULL,
                first_discovered_at INTEGER NOT NULL,
                source TEXT NOT NULL,
                source_ref TEXT,
                PRIMARY KEY (player_uuid, entry_key)
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS reward_entitlements (
                player_uuid TEXT NOT NULL,
                reward_key TEXT NOT NULL,
                reward_type TEXT NOT NULL,
                payload TEXT NOT NULL,
                state TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                claimed_at INTEGER,
                last_error TEXT,
                PRIMARY KEY (player_uuid, reward_key)
            )
            """.trimIndent(),
            """
            CREATE TABLE IF NOT EXISTS definition_revisions (
                definition_type TEXT NOT NULL,
                definition_id TEXT NOT NULL,
                revision INTEGER NOT NULL,
                fingerprint TEXT NOT NULL,
                PRIMARY KEY (definition_type, definition_id)
            )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS idx_discoveries_player ON discoveries(player_uuid)",
            "CREATE INDEX IF NOT EXISTS idx_rewards_player_state ON reward_entitlements(player_uuid, state)"
        )
        connection.createStatement().use { statement -> statements.forEach(statement::executeUpdate) }
        connection.prepareStatement("INSERT OR REPLACE INTO schema_meta(key, value) VALUES ('schema_version', '1')").use { it.executeUpdate() }
    }

    private fun ensureIndexes(connection: Connection) {
        connection.createStatement().use { statement ->
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_discoveries_player ON discoveries(player_uuid)")
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_rewards_player_state ON reward_entitlements(player_uuid, state)")
        }
    }
}
