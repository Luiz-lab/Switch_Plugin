package dev.calixto.pluginprofiles.platform

import dev.calixto.pluginprofiles.domain.PluginGraph

/** Fronteira entre o domínio puro e a plataforma IntelliJ. */
interface PluginStateGateway {
    /** Foto atual dos plugins instalados e seus estados/dependências. */
    fun snapshot(): PluginGraph

    /** Habilita os plugins (persiste em disabled_plugins.txt). Retorna true se aplicado com sucesso. */
    fun enable(ids: Set<String>): Boolean

    /** Desabilita os plugins. Retorna true se aplicado com sucesso. */
    fun disable(ids: Set<String>): Boolean

    /** Se a IDE atual suporta reinício programático. */
    fun isRestartCapable(): Boolean

    /** Reinicia a IDE (só chamar se [isRestartCapable]). */
    fun restart()
}
