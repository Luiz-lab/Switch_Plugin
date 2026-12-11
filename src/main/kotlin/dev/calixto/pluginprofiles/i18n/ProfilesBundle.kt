package dev.calixto.pluginprofiles.i18n

import com.intellij.DynamicBundle
import org.jetbrains.annotations.Nls
import org.jetbrains.annotations.PropertyKey

private const val BUNDLE = "messages.ProfilesBundle"

/** Access to user-visible strings (English default, pt_BR translation). */
object ProfilesBundle : DynamicBundle(ProfilesBundle::class.java, BUNDLE) {
    @JvmStatic
    @Nls
    fun message(@PropertyKey(resourceBundle = BUNDLE) key: String, vararg params: Any): String = getMessage(key, *params)
}
