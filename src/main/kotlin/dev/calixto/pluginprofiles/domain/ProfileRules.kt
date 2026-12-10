package dev.calixto.pluginprofiles.domain

/** Resultado simples para operações que podem falhar com uma mensagem ao usuário. */
sealed interface Outcome<out T> {
    data class Ok<T>(val value: T) : Outcome<T>
    data class Failure(val message: String) : Outcome<Nothing>
}

/**
 * Regras puras de coleção de profiles: limite de [MAX_PROFILES] e validação de nomes.
 * Nomes são livres (definidos pelo usuário); nada é pré-cadastrado.
 */
object ProfileRules {
    const val LIMIT_MESSAGE = "Limite de 5 profiles atingido"

    fun normalizeName(raw: String): String = raw.trim()

    /** Retorna mensagem de erro ou null se o nome for válido. [excludeId] ignora o próprio profile ao renomear. */
    fun validateName(raw: String, existing: Collection<Profile>, excludeId: String? = null): String? {
        val name = normalizeName(raw)
        if (name.isEmpty()) return "O nome do profile não pode ser vazio"
        if (name.length > MAX_NAME_LENGTH) return "O nome do profile deve ter no máximo $MAX_NAME_LENGTH caracteres"
        val clash = existing.any { it.id != excludeId && it.name.equals(name, ignoreCase = true) }
        if (clash) return "Já existe um profile com este nome"
        return null
    }

    fun canAdd(count: Int): Boolean = count < MAX_PROFILES

    fun add(profiles: List<Profile>, id: String, rawName: String): Outcome<List<Profile>> {
        if (!canAdd(profiles.size)) return Outcome.Failure(LIMIT_MESSAGE)
        validateName(rawName, profiles)?.let { return Outcome.Failure(it) }
        return Outcome.Ok(profiles + Profile(id, normalizeName(rawName), emptySet()))
    }

    fun rename(profiles: List<Profile>, id: String, rawName: String): Outcome<List<Profile>> {
        if (profiles.none { it.id == id }) return Outcome.Failure("Profile não encontrado")
        validateName(rawName, profiles, id)?.let { return Outcome.Failure(it) }
        return Outcome.Ok(profiles.map { if (it.id == id) it.copy(name = normalizeName(rawName)) else it })
    }

    fun delete(profiles: List<Profile>, id: String): List<Profile> = profiles.filterNot { it.id == id }
}
