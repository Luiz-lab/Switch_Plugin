package dev.calixto.pluginprofiles.ui

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import dev.calixto.pluginprofiles.i18n.ProfilesBundle
import dev.calixto.pluginprofiles.state.ProfilesService

/** Pergunta se a IDE deve reiniciar (Restart now / Later). Usado após troca e após rollback. */
object RestartPrompt {
    fun ask(project: Project?, headline: String) {
        val gateway = ApplicationManager.getApplication().getService(ProfilesService::class.java).gateway
        if (!gateway.isRestartCapable()) {
            Messages.showInfoMessage(project, ProfilesBundle.message("restart.manual", headline), ProfilesBundle.message("dialog.title"))
            return
        }
        val choice = Messages.showDialog(
            project, ProfilesBundle.message("restart.required", headline), ProfilesBundle.message("dialog.title"),
            arrayOf(ProfilesBundle.message("restart.now"), ProfilesBundle.message("restart.later")), 0, Messages.getQuestionIcon(),
        )
        if (choice == 0) gateway.restart()
        else NotificationGroupManager.getInstance().getNotificationGroup("Plugin Profiles")
            .createNotification(ProfilesBundle.message("restart.notification"), NotificationType.INFORMATION)
            .notify(project)
    }
}
