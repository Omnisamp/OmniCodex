package com.omni.codex.admin

import org.bukkit.command.CommandSender
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class AdminAuditLog(private val file: File) {
    private val writer: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "OmniCodex-Audit").apply { isDaemon = true }
    }

    fun record(executor: CommandSender, action: String, target: UUID, reference: String) {
        val line = listOf(Instant.now().toString(), clean(executor.name), clean(action), target.toString(), clean(reference)).joinToString(" | ") + "\n"
        writer.execute {
            file.parentFile?.mkdirs()
            Files.writeString(file.toPath(), line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND)
        }
    }

    fun shutdown(timeoutSeconds: Long) {
        writer.shutdown()
        runCatching { writer.awaitTermination(timeoutSeconds, TimeUnit.SECONDS) }
    }

    private fun clean(value: String): String = value.replace(Regex("[\\r\\n|]"), "_")
}
