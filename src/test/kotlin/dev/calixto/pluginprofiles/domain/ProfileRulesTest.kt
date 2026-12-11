package dev.calixto.pluginprofiles.domain

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ProfileRulesTest {

    private fun fill(n: Int): List<Profile> = (1..n).map { Profile("id$it", "P$it", emptySet()) }

    @Test
    fun `add succeeds up to the limit and fails after`() {
        var list = emptyList<Profile>()
        repeat(MAX_PROFILES) {
            val r = ProfileRules.add(list, "id$it", "Nome $it")
            assertTrue(r is Outcome.Ok)
            list = (r as Outcome.Ok).value
        }
        assertEquals(5, list.size)
        val fail = ProfileRules.add(list, "x", "Sexto")
        assertEquals(Outcome.Failure(ProfileError.LIMIT_REACHED), fail)
    }

    @Test
    fun `oversized loaded state is kept but cannot grow`() {
        val list = fill(7)
        assertFalse(ProfileRules.canAdd(list.size))
        assertTrue(ProfileRules.add(list, "x", "Novo") is Outcome.Failure)
        assertEquals(6, ProfileRules.delete(list, "id1").size)
        assertFalse(ProfileRules.canAdd(6))
    }

    @Test
    fun `name is trimmed`() {
        val r = ProfileRules.add(emptyList(), "1", "  Meu Profile  ") as Outcome.Ok
        assertEquals("Meu Profile", r.value.single().name)
    }

    @Test
    fun `validation returns specific error codes`() {
        assertEquals(ProfileError.BLANK_NAME, ProfileRules.validateName(" ", emptyList()))
        assertEquals(ProfileError.NAME_TOO_LONG, ProfileRules.validateName("a".repeat(MAX_NAME_LENGTH + 1), emptyList()))
        assertEquals(ProfileError.DUPLICATE_NAME, ProfileRules.validateName("x", listOf(Profile("1", "X", emptySet()))))
        assertEquals(Outcome.Failure(ProfileError.NOT_FOUND), ProfileRules.rename(emptyList(), "9", "Zeta"))
    }

    @Test
    fun `blank name rejected`() {
        assertNotNull(ProfileRules.validateName("   ", emptyList()))
        assertNotNull(ProfileRules.validateName("", emptyList()))
    }

    @Test
    fun `name longer than max rejected and exactly max accepted`() {
        assertNotNull(ProfileRules.validateName("a".repeat(MAX_NAME_LENGTH + 1), emptyList()))
        assertNull(ProfileRules.validateName("a".repeat(MAX_NAME_LENGTH), emptyList()))
    }

    @Test
    fun `duplicate name is rejected case insensitively`() {
        val list = listOf(Profile("1", "Mobile", emptySet()))
        assertNotNull(ProfileRules.validateName("mOBILE ", list))
        assertTrue(ProfileRules.add(list, "2", "MOBILE") is Outcome.Failure)
    }

    @Test
    fun `rename may keep own name differing in case but not clash with others`() {
        val list = listOf(Profile("1", "Alpha", emptySet()), Profile("2", "Beta", emptySet()))
        val ok = ProfileRules.rename(list, "1", "ALPHA") as Outcome.Ok
        assertEquals("ALPHA", ok.value.first { it.id == "1" }.name)
        assertTrue(ProfileRules.rename(list, "1", "beta") is Outcome.Failure)
        assertTrue(ProfileRules.rename(list, "9", "Zeta") is Outcome.Failure)
    }
}
