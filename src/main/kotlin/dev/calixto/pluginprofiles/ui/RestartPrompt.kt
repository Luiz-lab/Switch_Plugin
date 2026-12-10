package dev.calixto.pluginprofiles.ui

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import dev.calixto.pluginprofiles.state.ProfilesService

/** Pergunta se a IDE deve reiniciar (Restart now / Later). Usado após troca e após rollback. */
object RestartPrompt {
    fun ask(project: Project?, headline: String) {
        val gateway = ApplicationManager.getApplication().getService(ProfilesService::class.java).gateway
        if (!gateway.isRestartCapable()) {
            Messages.showInfoMessage(project, "$headline Reinicie a IDE manualmente para concluir.", "Plugin Profiles")
            return
        }
        val choice = Messages.showDialog(
            project, "$headline É necessário reiniciar a IDE.", "Plugin Profiles",
            arrayOf("Restart now", "Later"), 0, Messages.getQuestionIcon(),
        )
        if (choice == 0) gateway.restart()
        else NotificationGroupManager.getInstance().getNotificationGroup("Plugin Profiles")
            .createNotification("Reinicie a IDE para concluir a alteração de plugins.", NotificationType.INFORMATION)
            .notify(project)
    }
}
