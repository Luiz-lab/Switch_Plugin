// ============================================================================================
// ARQUIVO ÚNICO COM USO DE API INTERNA DA PLATAFORMA.
//
// Não existe API pública equivalente para: (a) inventariar TODOS os plugins instalados
// (incluindo desabilitados) com suas dependências, e (b) habilitar/desabilitar plugins de forma
// persistente. Por isso usamos, exclusivamente aqui:
//   - PluginManagerCore.getPlugins()                     (@ApiStatus.Internal)
//   - IdeaPluginDescriptorImpl.getPluginAliases()        (@ApiStatus.Internal; resolve aliases de módulo)
//   - PluginEnabler.getInstance() / enable / disable     (@ApiStatus.Internal)
//   - ApplicationInfoEx.getEssentialPluginIds()          (@ApiStatus.Internal)
//   - ApplicationEx.isRestartCapable()                   (ApplicationEx; reinício programático)
// O restante do plugin depende apenas da interface PluginStateGateway. O JetBrains Plugin Verifier
// reportará estes usos como "internal API usages" (aviso, não erro de compatibilidade); se a
// JetBrains passar a bloqueá-los no Marketplace, apenas este arquivo precisa ser substituído.
// Não chamamos DynamicPlugins diretamente: a troca é aplicada via PluginEnabler e exige reinício.
// ============================================================================================
@file:Suppress("UnstableApiUsage", "DEPRECATION")

package dev.calixto.pluginprofiles.platform

import com.intellij.ide.plugins.IdeaPluginDescriptor
import com.intellij.ide.plugins.IdeaPluginDescriptorImpl
import com.intellij.ide.plugins.PluginEnabler
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ex.ApplicationEx
import com.intellij.openapi.application.ex.ApplicationInfoEx
import com.intellij.openapi.extensions.PluginId
import dev.calixto.pluginprofiles.domain.PluginGraph
import dev.calixto.pluginprofiles.domain.PluginNode

class IdePluginStateGateway : PluginStateGateway {

    override fun snapshot(): PluginGraph {
        val descriptors = PluginManagerCore.plugins.toList()
        val essential = ApplicationInfoEx.getInstanceEx().essentialPluginIds.map { it.idString }.toMutableSet()
        essential += PluginManagerCore.CORE_ID.idString
        val enabler = PluginEnabler.getInstance()
        val self = SELF_ID

        val installedIds = descriptors.map { it.pluginId.idString }.toSet()
        // alias (ex.: com.intellij.modules.java) -> plugin dono
        val aliasOwner = HashMap<String, String>()
        for (d in descriptors) {
            (d as? IdeaPluginDescriptorImpl)?.pluginAliases?.forEach { aliasOwner.putIfAbsent(it.idString, d.pluginId.idString) }
        }

        fun resolveDep(dep: String): String? = when {
            dep in installedIds -> dep
            dep in aliasOwner -> aliasOwner[dep]
            PluginManagerCore.looksLikePlatformPluginAlias(PluginId.getId(dep)) -> null // fornecido pelo core
            else -> dep // não resolvida: o resolver bloqueia
        }

        val nodes = descriptors.map { d -> toNode(d, essential, self, enabler, ::resolveDep) }
        return PluginGraph(nodes)
    }

    private fun toNode(
        d: IdeaPluginDescriptor,
        essential: Set<String>,
        self: String,
        enabler: PluginEnabler,
        resolveDep: (String) -> String?,
    ): PluginNode {
        val id = d.pluginId.idString
        val deps = d.dependencies.asSequence()
            .filter { !it.isOptional }
            .mapNotNull { resolveDep(it.pluginId.idString) }
            .filter { it != id }
            .toSet()
        return PluginNode(
            id = id,
            name = d.name ?: id,
            enabled = !enabler.isDisabled(d.pluginId),
            bundled = d.isBundled,
            essential = id in essential,
            implementationDetail = d.isImplementationDetail,
            isSelf = id == self,
            dependencies = deps,
        )
    }

    override fun enable(ids: Set<String>): Boolean = apply(ids) { PluginEnabler.getInstance().enable(it) }

    override fun disable(ids: Set<String>): Boolean = apply(ids) { PluginEnabler.getInstance().disable(it) }

    override fun isRestartCapable(): Boolean =
        (ApplicationManager.getApplication() as? ApplicationEx)?.isRestartCapable == true

    override fun restart() = ApplicationManager.getApplication().restart()

    private fun apply(ids: Set<String>, op: (List<IdeaPluginDescriptor>) -> Boolean): Boolean {
        if (ids.isEmpty()) return true
        val descriptors = ids.mapNotNull { PluginManagerCore.getPlugin(PluginId.getId(it)) }
        if (descriptors.size != ids.size) return false
        return op(descriptors)
    }

    companion object {
        const val SELF_ID = "dev.calixto.pluginprofiles"
    }
}
