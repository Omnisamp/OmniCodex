package com.omni.codex.reward

import com.omni.codex.api.RewardDefinition
import java.util.Base64

data class DecodedRewardPayload(val value: String, val amount: Int, val material: String?)

object RewardPayload {
    fun encode(definition: RewardDefinition): String {
        val value = Base64.getUrlEncoder().withoutPadding().encodeToString(definition.value.toByteArray(Charsets.UTF_8))
        return listOf(value, definition.amount, definition.material.orEmpty()).joinToString("|")
    }

    fun decode(payload: String): DecodedRewardPayload {
        val parts = payload.split('|', limit = 3)
        val value = runCatching { String(Base64.getUrlDecoder().decode(parts.getOrElse(0) { "" }), Charsets.UTF_8) }.getOrDefault("")
        return DecodedRewardPayload(value, parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1, parts.getOrNull(2).orEmpty().ifBlank { null })
    }
}
