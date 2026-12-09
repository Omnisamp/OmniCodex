package com.omni.codex

import com.omni.codex.api.CodexEntryKind
import com.omni.codex.api.EntryKey
import kotlin.test.Test
import kotlin.test.assertEquals

class EntryKeyTest {
    @Test
    fun `keys normalize source and parts`() {
        val key = EntryKey.parse("item:mmoitems:sword:dragon_blade")
        assertEquals(CodexEntryKind.ITEM, key.kind)
        assertEquals("ITEM:MMOITEMS:SWORD:DRAGON_BLADE", key.value)
        assertEquals(key, EntryKey.itemMmo("SWORD", "DRAGON_BLADE"))
    }

    @Test
    fun `vanilla keys include namespace`() {
        assertEquals("ITEM:VANILLA:MINECRAFT:DIAMOND", EntryKey.itemVanilla("diamond").value)
    }
}
