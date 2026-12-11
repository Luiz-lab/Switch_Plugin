package dev.calixto.pluginprofiles.domain

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ProfileResolverTest {

    private fun node(
        id: String, enabled: Boolean = true, bundled: Boolean = false, essential: Boolean = false,
        impl: Boolean = false, self: Boolean = false, deps: Set<String> = emptySet(),
    ) = PluginNode(id, id, enabled, bundled, essential, impl, self, deps)

    private fun p(id: String, vararg plugins: String) = Profile(id, id, plugins.toSet())

    @Test
    fun `basic switch enables target and disables other managed`() {
        val a = p("A", "a1"); val b = p("B", "b1")
        val g = PluginGraph(listOf(node("a1", enabled = false), node("b1", enabled = true)))
        val plan = ProfileResolver.resolve(a, listOf(a, b), g)
        assertEquals(setOf("a1"), plan.toEnable)
        assertEquals(setOf("b1"), plan.toDisable)
        assertTrue(plan.canApply)
    }

    @Test
    fun `transitive non optional dependencies are enabled`() {
        val a = p("A", "a1")
        val g = PluginGraph(listOf(
            node("a1", enabled = false, deps = setOf("d1")),
            node("d1", enabled = false, deps = setOf("d2")),
            node("d2", enabled = false),
        ))
        val plan = ProfileResolver.resolve(a, listOf(a), g)
        assertEquals(setOf("a1", "d1", "d2"), plan.toEnable)
    }

    @Test
    fun `essential self and implementation detail are never touched`() {
        val a = p("A", "x"); val b = p("B", "ess", "me", "impl", "y")
        val g = PluginGraph(listOf(
            node("x", enabled = false), node("y"),
            node("ess", essential = true, bundled = true),
            node("me", self = true), node("impl", impl = true),
        ))
        val plan = ProfileResolver.resolve(a, listOf(a, b), g)
        assertEquals(setOf("y"), plan.toDisable)
    }

    @Test
    fun `bundled non essential plugin may be disabled`() {
        val a = p("A", "x"); val b = p("B", "bund")
        val g = PluginGraph(listOf(node("x", enabled = false), node("bund", bundled = true)))
        val plan = ProfileResolver.resolve(a, listOf(a, b), g)
        assertEquals(setOf("bund"), plan.toDisable)
    }

    @Test
    fun `bundled plugin required by essential is kept`() {
        val a = p("A", "x"); val b = p("B", "bund")
        val g = PluginGraph(listOf(
            node("x", enabled = false),
            node("bund", bundled = true),
            node("ess", essential = true, bundled = true, deps = setOf("bund")),
        ))
        val plan = ProfileResolver.resolve(a, listOf(a, b), g)
        assertTrue(plan.toDisable.isEmpty())
        assertEquals(listOf(Kept("bund", setOf("ess"))), plan.keptBecauseDependency)
    }

    @Test
    fun `reverse dependency from unmanaged active plugin keeps candidate`() {
        val a = p("A", "x"); val b = p("B", "lib")
        val g = PluginGraph(listOf(
            node("x", enabled = false), node("lib"),
            node("unmanaged", deps = setOf("lib")),
        ))
        val plan = ProfileResolver.resolve(a, listOf(a, b), g)
        assertTrue(plan.toDisable.isEmpty())
        assertEquals(listOf(Kept("lib", setOf("unmanaged"))), plan.keptBecauseDependency)
    }

    @Test
    fun `reverse dependency is transitive through kept plugins`() {
        val a = p("A", "x"); val b = p("B", "m1", "m2")
        val g = PluginGraph(listOf(
            node("x", enabled = false),
            node("m1", deps = setOf("m2")),
            node("m2"),
            node("unmanaged", deps = setOf("m1")),
        ))
        val plan = ProfileResolver.resolve(a, listOf(a, b), g)
        assertTrue(plan.toDisable.isEmpty())
        assertEquals(setOf("m1", "m2"), plan.keptBecauseDependency.map { it.pluginId }.toSet())
    }

    @Test
    fun `unresolved dependency blocks the switch`() {
        val a = p("A", "a1")
        val g = PluginGraph(listOf(node("a1", enabled = false, deps = setOf("ghost"))))
        val plan = ProfileResolver.resolve(a, listOf(a), g)
        assertFalse(plan.canApply)
        assertEquals("a1", plan.blocked.single().pluginId)
        assertTrue(plan.blocked.single().missingDependency.contains("ghost"))
    }

    @Test
    fun `plugins outside managed scope are untouched`() {
        val a = p("A", "a1"); val b = p("B", "b1")
        val g = PluginGraph(listOf(node("a1", enabled = false), node("b1"), node("free"), node("free2", enabled = false)))
        val plan = ProfileResolver.resolve(a, listOf(a, b), g)
        assertFalse("free" in plan.toDisable)
        assertFalse("free2" in plan.toEnable)
    }

    @Test
    fun `profile plugin not installed is reported but ignored`() {
        val a = p("A", "a1", "gone")
        val g = PluginGraph(listOf(node("a1", enabled = false)))
        val plan = ProfileResolver.resolve(a, listOf(a), g)
        assertEquals(setOf("gone"), plan.missingFromProfile)
        assertTrue(plan.canApply)
    }
}
