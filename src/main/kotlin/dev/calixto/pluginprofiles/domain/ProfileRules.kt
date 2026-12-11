package dev.calixto.pluginprofiles.domain

/** Error codes for profile operations. Mapped to user-visible text in the UI layer (see ProfilesBundle). */
enum class ProfileError { LIMIT_REACHED, BLANK_NAME, NAME_TOO_LONG, DUPLICATE_NAME, NOT_FOUND }

/** Simple result for operations that may fail with a [ProfileError] code. */
sealed interface Outcome<out T> {
    data class Ok<T>(val value: T) : Outcome<T>
    data class Failure(val error: ProfileError) : Outcome<Nothing>
}

/**
 * Regras puras de coleção de profiles: limite de [MAX_PROFILES] e validação de nomes.
 * Nomes são livres (definidos pelo usuário); nada é pré-cadastrado.
 */
object ProfileRules {
    fun normalizeName(raw: String): String = raw.trim()

    /** Returns an error code or null se o nome for válido. [excludeId] skips the profile itself when renaming. */
    fun validateName(raw: String, existing: Collection<Profile>, excludeId: String? = null): ProfileError? {
        val name = normalizeName(raw)
        if (name.isEmpty()) return ProfileError.BLANK_NAME
        if (name.length > MAX_NAME_LENGTH) return ProfileError.NAME_TOO_LONG
        val clash = existing.any { it.id != excludeId && it.name.equals(name, ignoreCase = true) }
        if (clash) return ProfileError.DUPLICATE_NAME
        return null
    }

    fun canAdd(count: Int): Boolean = count < MAX_PROFILES

    fun add(profiles: List<Profile>, id: String, rawName: String): Outcome<List<Profile>> {
        if (!canAdd(profiles.size)) return Outcome.Failure(ProfileError.LIMIT_REACHED)
        validateName(rawName, profiles)?.let { return Outcome.Failure(it) }
        return Outcome.Ok(profiles + Profile(id, normalizeName(rawName), emptySet()))
    }

    fun rename(profiles: List<Profile>, id: String, rawName: String): Outcome<List<Profile>> {
        if (profiles.none { it.id == id }) return Outcome.Failure(ProfileError.NOT_FOUND)
        validateName(rawName, profiles, id)?.let { return Outcome.Failure(it) }
        return Outcome.Ok(profiles.map { if (it.id == id) it.copy(name = normalizeName(rawName)) else it })
    }

    fun delete(profiles: List<Profile>, id: String): List<Profile> = profiles.filterNot { it.id == id }
}
