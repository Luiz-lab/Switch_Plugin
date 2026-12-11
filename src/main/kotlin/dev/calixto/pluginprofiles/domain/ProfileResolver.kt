package dev.calixto.pluginprofiles.domain

/** Nó do grafo de plugins (snapshot independente da plataforma). */
data class PluginNode(
    val id: String,
    val name: String = id,
    val enabled: Boolean,
    val bundled: Boolean = false,
    val essential: Boolean = false,
    val implementationDetail: Boolean = false,
    val isSelf: Boolean = false,
    /** IDs de dependências NÃO opcionais. */
    val dependencies: Set<String> = emptySet(),
) {
    val untouchable: Boolean get() = essential || isSelf || implementationDetail
}

class PluginGraph(nodes: Collection<PluginNode>) {
    val nodes: Map<String, PluginNode> = nodes.associateBy { it.id }
    operator fun get(id: String): PluginNode? = nodes[id]
}

/** [pluginId] cannot be enabled because its required dependency [missingDependency] is not installed. */
data class Blocked(val pluginId: String, val missingDependency: String)

/** Plugin que seria desabilitado mas é mantido porque [requiredBy] (que permanece ativo) depende dele. */
data class Kept(val pluginId: String, val requiredBy: Set<String>)

data class SwitchPlan(
    val toEnable: Set<String>,
    val toDisable: Set<String>,
    val blocked: List<Blocked>,
    val keptBecauseDependency: List<Kept>,
    /** IDs listados no profile mas não instalados (ignorados). */
    val missingFromProfile: Set<String> = emptySet(),
) {
    val canApply: Boolean get() = blocked.isEmpty()
    val isNoOp: Boolean get() = toEnable.isEmpty() && toDisable.isEmpty()
}

object ProfileResolver {

    fun resolve(target: Profile, allProfiles: Collection<Profile>, graph: PluginGraph): SwitchPlan {
        val blocked = mutableListOf<Blocked>()

        // 1. enable = profile ∪ dependências transitivas não opcionais
        val missing = target.pluginIds.filter { graph[it] == null }.toSet()
        val enableSet = linkedSetOf<String>()
        val queue = ArrayDeque(target.pluginIds.filter { graph[it] != null })
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (!enableSet.add(id)) continue
            val node = graph[id] ?: continue
            for (dep in node.dependencies) {
                if (graph[dep] == null) {
                    blocked += Blocked(id, dep)
                } else {
                    queue.addLast(dep)
                }
            }
        }

        // 2. escopo gerenciado = união de todos os profiles (incluindo o alvo)
        val managed = (allProfiles.flatMap { it.pluginIds } + target.pluginIds).filter { graph[it] != null }.toSet()

        // 3. candidatos a desabilitar: gerenciados fora do enable, tocáveis e atualmente ativos
        val candidates = managed.filter { id ->
            val n = graph[id]!!
            id !in enableSet && !n.untouchable && n.enabled
        }.toMutableSet()

        // 4. grafo reverso (ponto fixo): quem permanece ativo e depende de um candidato o mantém
        val kept = linkedMapOf<String, Set<String>>()
        var changed = true
        while (changed) {
            changed = false
            val remaining = graph.nodes.values.filter { n ->
                (n.enabled && n.id !in candidates) || n.id in enableSet
            }
            for (c in candidates.toList()) {
                val dependents = remaining.filter { c in it.dependencies && it.id != c }.map { it.id }.toSet()
                if (dependents.isNotEmpty()) {
                    kept[c] = dependents
                    candidates.remove(c)
                    changed = true
                }
            }
        }

        val toEnable = enableSet.filter { !graph[it]!!.enabled }.toSet()
        return SwitchPlan(
            toEnable = toEnable,
            toDisable = candidates,
            blocked = blocked.distinct(),
            keptBecauseDependency = kept.map { Kept(it.key, it.value) },
            missingFromProfile = missing,
        )
    }
}
