package dev.calixto.pluginprofiles.platform

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class StateChangeTest {
    @Test
    fun `raw false but state changed is success`() {
        val disabled = mutableSetOf<String>()
        val r = StateChange.applyAndVerify(setOf("a", "b"), true, { disabled += setOf("a", "b"); false }, { it in disabled })
        assertTrue(r.ok)
        assertTrue(r.failedIds.isEmpty())
    }

    @Test
    fun `raw true but state unchanged is failure`() {
        val r = StateChange.applyAndVerify(setOf("a"), true, { true }, { false })
        assertFalse(r.ok)
        assertEquals(setOf("a"), r.failedIds)
    }

    @Test
    fun `operation throwing is failure`() {
        val boom = IllegalStateException("boom")
        val r = StateChange.applyAndVerify(setOf("a"), false, { throw boom }, { true })
        assertFalse(r.ok)
        assertSame(boom, r.error)
    }

    @Test
    fun `partial change reports only failed ids`() {
        val disabled = mutableSetOf("a", "b")
        val r = StateChange.applyAndVerify(setOf("a", "b"), false, { disabled.remove("a"); true }, { it in disabled })
        assertFalse(r.ok)
        assertEquals(setOf("b"), r.failedIds)
    }

    @Test
    fun `empty ids is trivially ok`() {
        assertTrue(StateChange.applyAndVerify(emptySet(), true, { error("no") }, { true }).ok)
    }
}
