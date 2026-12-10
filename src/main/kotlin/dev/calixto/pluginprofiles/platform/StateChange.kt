package dev.calixto.pluginprofiles.platform

/**
 * Lógica pura (sem tipos da plataforma) de "aplicar e verificar".
 *
 * O Boolean devolvido por PluginEnabler.enable/disable NÃO significa sucesso: na implementação dinâmica
 * indica aproximadamente "aplicado sem reinício" (false = reinício necessário). Por isso o sucesso é
 * decidido pelo estado real, consultado com [isDisabled], e não pelo retorno da operação.
 */
object StateChange {
    data class Result(val ok: Boolean, val failedIds: Set<String>, val error: Throwable? = null)

    fun applyAndVerify(
        ids: Set<String>,
        expectDisabled: Boolean,
        operation: () -> Boolean,
        isDisabled: (String) -> Boolean,
    ): Result {
        if (ids.isEmpty()) return Result(true, emptySet())
        val error = try {
            operation().let { }
            null
        } catch (t: Throwable) {
            t
        }
        val failed = ids.filter { isDisabled(it) != expectDisabled }.toSet()
        return Result(error == null && failed.isEmpty(), failed, error)
    }
}
