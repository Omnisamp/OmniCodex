package com.omni.codex.update

import com.omni.codex.OmniCodexPlugin
import com.omni.codex.config.UpdateCheckerSettings
import org.bukkit.command.CommandSender
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicReference

class UpdateChecker(
    private val plugin: OmniCodexPlugin,
    initialSettings: UpdateCheckerSettings
) : Listener {
    enum class Status { DISABLED, CHECKING, UP_TO_DATE, UPDATE_AVAILABLE, FAILED }

    data class CheckState(
        val status: Status,
        val currentVersion: String,
        val latestVersion: String = "",
        val downloadUrl: String = ""
    )

    private val currentVersion: String = plugin.description.version
    private val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(REQUEST_TIMEOUT)
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()
    private val settings = AtomicReference(initialSettings)
    private val state = AtomicReference(
        if (initialSettings.enabled) CheckState(Status.CHECKING, currentVersion)
        else CheckState(Status.DISABLED, currentVersion)
    )

    fun updateSettings(next: UpdateCheckerSettings) {
        settings.set(next)
        if (!next.enabled) {
            state.set(CheckState(Status.DISABLED, currentVersion))
        }
    }

    fun checkAsync() {
        val active = settings.get()
        if (!active.enabled) {
            state.set(CheckState(Status.DISABLED, currentVersion))
            return
        }
        state.set(CheckState(Status.CHECKING, currentVersion))
        CompletableFuture.runAsync {
            val result = fetchLatest(active)
            state.set(result)
            if (result.status == Status.UPDATE_AVAILABLE) {
                plugin.logger.info(
                    "OmniCodex update available: v${result.latestVersion} " +
                        "(running v${result.currentVersion}). Download: ${result.downloadUrl}"
                )
            }
        }
    }

    fun currentState(): CheckState = state.get()

    fun sendVersionReport(sender: CommandSender) {
        val snapshot = state.get()
        sender.sendMessage(plugin.message("version-current", mapOf("version" to snapshot.currentVersion)))
        when (snapshot.status) {
            Status.DISABLED -> sender.sendMessage(plugin.message("version-disabled"))
            Status.CHECKING -> sender.sendMessage(plugin.message("version-checking"))
            Status.UP_TO_DATE -> sender.sendMessage(plugin.message("version-up-to-date", mapOf("version" to snapshot.currentVersion)))
            Status.UPDATE_AVAILABLE -> sender.sendMessage(
                plugin.message(
                    "version-update-available",
                    mapOf(
                        "current" to snapshot.currentVersion,
                        "latest" to snapshot.latestVersion,
                        "url" to snapshot.downloadUrl
                    )
                )
            )
            Status.FAILED -> sender.sendMessage(plugin.message("version-check-failed"))
        }
    }

    @EventHandler
    fun onAdminJoin(event: PlayerJoinEvent) {
        val player = event.player
        if (!player.isOp && !player.hasPermission("omnicodex.admin")) return
        val snapshot = state.get()
        if (snapshot.status != Status.UPDATE_AVAILABLE) return
        player.sendMessage(
            plugin.message(
                "version-update-available",
                mapOf(
                    "current" to snapshot.currentVersion,
                    "latest" to snapshot.latestVersion,
                    "url" to snapshot.downloadUrl
                )
            )
        )
    }

    private fun fetchLatest(active: UpdateCheckerSettings): CheckState {
        if (active.modrinthProjectId.isNotBlank()) {
            val latest = queryModrinth(active.modrinthProjectId)
            if (latest != null) {
                return evaluate(currentVersion, latest, "https://modrinth.com/plugin/${active.modrinthProjectId}")
            }
        }
        if (active.spigotResourceId > 0) {
            val latest = querySpigot(active.spigotResourceId)
            if (latest != null) {
                return evaluate(currentVersion, latest, "https://www.spigotmc.org/resources/${active.spigotResourceId}/")
            }
        }
        return CheckState(Status.FAILED, currentVersion)
    }

    private fun queryModrinth(projectId: String): String? = runCatching {
        val encoded = URLEncoder.encode(projectId, StandardCharsets.UTF_8)
        val request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.modrinth.com/v2/project/$encoded/version"))
            .timeout(REQUEST_TIMEOUT)
            .header("User-Agent", "SalyVn/OmniCodex/$currentVersion")
            .header("Accept", "application/json")
            .GET()
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != 200) null else parseFirstModrinthVersion(response.body())
    }.getOrNull()

    private fun querySpigot(resourceId: Int): String? = runCatching {
        val request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.spigotmc.org/legacy/update.php?resource=$resourceId"))
            .timeout(REQUEST_TIMEOUT)
            .header("User-Agent", "SalyVn/OmniCodex/$currentVersion")
            .GET()
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != 200) null else response.body()?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    companion object {
        private val REQUEST_TIMEOUT: Duration = Duration.ofSeconds(5)
        private val VERSION_NUMBER_REGEX = Regex("\"version_number\"\\s*:\\s*\"([^\"]+)\"")

        fun parseFirstModrinthVersion(jsonBody: String?): String? {
            if (jsonBody.isNullOrBlank()) return null
            return VERSION_NUMBER_REGEX.find(jsonBody)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        }

        fun evaluate(current: String, latest: String, downloadUrl: String): CheckState =
            if (isNewer(latest, current)) CheckState(Status.UPDATE_AVAILABLE, current, latest, downloadUrl)
            else CheckState(Status.UP_TO_DATE, current, latest, downloadUrl)

        fun isNewer(candidate: String, current: String): Boolean {
            val left = parseNumericParts(candidate)
            val right = parseNumericParts(current)
            val max = maxOf(left.size, right.size)
            for (i in 0 until max) {
                val l = left.getOrElse(i) { 0 }
                val r = right.getOrElse(i) { 0 }
                if (l != r) return l > r
            }
            return current.contains('-') && !candidate.contains('-')
        }

        private fun parseNumericParts(raw: String): IntArray {
            var cleaned = raw.trim().removePrefix("v").removePrefix("V")
            val dash = cleaned.indexOf('-')
            if (dash >= 0) cleaned = cleaned.substring(0, dash)
            val plus = cleaned.indexOf('+')
            if (plus >= 0) cleaned = cleaned.substring(0, plus)
            if (cleaned.isEmpty()) return intArrayOf(0)
            return cleaned.split('.').map { segment ->
                segment.filter(Char::isDigit).toIntOrNull() ?: 0
            }.toIntArray()
        }
    }
}
