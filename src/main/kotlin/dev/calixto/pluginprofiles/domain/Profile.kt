package dev.calixto.pluginprofiles.domain

/** Limite rígido de profiles definido pelo usuário. */
const val MAX_PROFILES = 5

/** Tamanho máximo do nome de um profile. */
const val MAX_NAME_LENGTH = 40

data class Profile(
    val id: String,
    val name: String,
    val pluginIds: Set<String>,
)
