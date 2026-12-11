package dev.calixto.pluginprofiles.i18n

import dev.calixto.pluginprofiles.domain.MAX_NAME_LENGTH
import dev.calixto.pluginprofiles.domain.MAX_PROFILES
import dev.calixto.pluginprofiles.domain.ProfileError
import org.jetbrains.annotations.Nls

/** Maps a platform-free domain error code to the localized, user-visible message. */
@Nls
fun ProfileError.toMessage(): String = when (this) {
    ProfileError.LIMIT_REACHED -> ProfilesBundle.message("error.limit.reached", MAX_PROFILES)
    ProfileError.BLANK_NAME -> ProfilesBundle.message("error.name.blank")
    ProfileError.NAME_TOO_LONG -> ProfilesBundle.message("error.name.too.long", MAX_NAME_LENGTH)
    ProfileError.DUPLICATE_NAME -> ProfilesBundle.message("error.name.duplicate")
    ProfileError.NOT_FOUND -> ProfilesBundle.message("error.not.found")
}
