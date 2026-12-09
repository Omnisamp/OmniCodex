package com.omni.codex

import com.omni.codex.api.RewardDefinition
import com.omni.codex.api.RewardType
import com.omni.codex.reward.RewardPayload
import kotlin.test.Test
import kotlin.test.assertEquals

class RewardPayloadTest {
    @Test
    fun `payload preserves command characters and metadata`() {
        val definition = RewardDefinition("reward", RewardType.COMMAND, "lp user {player} permission set test node|safe", 3, "DIAMOND")
        val decoded = RewardPayload.decode(RewardPayload.encode(definition))
        assertEquals(definition.value, decoded.value)
        assertEquals(definition.amount, decoded.amount)
        assertEquals(definition.material, decoded.material)
    }
}
