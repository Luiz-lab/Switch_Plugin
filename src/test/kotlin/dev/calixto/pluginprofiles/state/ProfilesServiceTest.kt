package dev.calixto.pluginprofiles.state

import dev.calixto.pluginprofiles.domain.PluginGraph
import dev.calixto.pluginprofiles.domain.PluginNode
import dev.calixto.pluginprofiles.domain.Profile
import dev.calixto.pluginprofiles.domain.ProfileResolver
import dev.calixto.pluginprofiles.platform.PluginStateGateway
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ProfilesServiceTest {

    private class FakeGateway(val applyWorks: Boolean) : PluginStateGateway {
        val enabled = mutableSetOf("old")
        val known = setOf("old", "new")
        val calls = mutableListOf<String>()
        override fun snapshot() = PluginGraph(known.map { PluginNode(it, enabled = it in enabled) })
        override fun enable(ids: Set<String>): Boolean {
            calls += "enable$ids"
            if (applyWorks) enabled += ids
            return applyWorks
        }
        override fun disable(ids: Set<String>): Boolean {
            calls += "disable$ids"
            if (applyWorks) enabled -= ids
            return applyWorks
        }
        override fun isRestartCapable() = false
        override fun restart() {}
    }

    private fun setup(gw: FakeGateway): Triple<ProfilesService, Profile, Profile> {
        val svc = ProfilesService().also { it.gateway = gw }
        val oldP = Profile("p-old", "Old", setOf("old"))
        val newP = Profile("p-new", "New", setOf("new"))
        svc.replaceAll(listOf(oldP, newP))
        return Triple(svc, oldP, newP)
    }

    @Test
    fun `successful apply clears pending and sets active`() {
        val gw = FakeGateway(applyWorks = true)
        val (svc, _, newP) = setup(gw)
        val plan = ProfileResolver.resolve(newP, svc.profiles(), gw.snapshot())
        val res = svc.applySwitch(newP, plan)
        assertTrue(res.ok)
        assertNull(svc.pendingSwitch)
        assertEquals("p-new", svc.activeProfileId)
        assertEquals(setOf("new"), gw.enabled)
    }

    @Test
    fun `failed apply reports failed ids and attempts rollback`() {
        val gw = FakeGateway(applyWorks = false)
        val (svc, _, newP) = setup(gw)
        val plan = ProfileResolver.resolve(newP, svc.profiles(), gw.snapshot())
        val res = svc.applySwitch(newP, plan)
        assertFalse(res.ok)
        assertEquals(setOf("new", "old"), res.failedIds)
        assertNull(svc.activeProfileId)
        // rollback tentado: reabilita 'old' e desabilita 'new'
        assertTrue(gw.calls.contains("enable[old]"))
        assertTrue(gw.calls.contains("disable[new]"))
    }
}
