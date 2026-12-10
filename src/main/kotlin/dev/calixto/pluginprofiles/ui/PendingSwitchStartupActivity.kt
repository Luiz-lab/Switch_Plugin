package dev.calixto.pluginprofiles.ui

import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import dev.calixto.pluginprofiles.state.ProfilesService
import java.util.concurrent.atomic.AtomicBoolean

/** Se uma troca ficou pendente (falha/crash no meio), oferece reverter. Uma vez por execução da IDE. */
class PendingSwitchStartupActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        val service = ApplicationManager.getApplication().getService(ProfilesService::class.java)
        if (service.pendingSwitch == null || !shown.compareAndSet(false, true)) return
        val n = NotificationGroupManager.getInstance().getNotificationGroup("Plugin Profiles")
            .createNotification(
                "Plugin Profiles",
                "Uma troca de profile não foi concluída. Deseja reverter para o estado anterior?",
                NotificationType.WARNING,
            )
        n.addAction(NotificationAction.createSimpleExpiring("Reverter (requer reinício)") {
            if (service.rollback()) {
                RestartPrompt.ask(project, "Troca de profile revertida.")
            } else {
                NotificationGroupManager.getInstance().getNotificationGroup("Plugin Profiles")
                    .createNotification(
                        "Plugin Profiles",
                        "Falha ao reverter a troca de profile. Verifique manualmente em Settings > Plugins.",
                        NotificationType.ERROR,
                    ).notify(project)
            }
        })
        n.addAction(NotificationAction.createSimpleExpiring("Ignorar") { })
        n.notify(project)
    }

    private companion object {
        val shown = AtomicBoolean(false)
    }
}
