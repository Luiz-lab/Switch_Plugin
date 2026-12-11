package dev.calixto.pluginprofiles.ui

import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import dev.calixto.pluginprofiles.i18n.ProfilesBundle
import dev.calixto.pluginprofiles.state.ProfilesService
import java.util.concurrent.atomic.AtomicBoolean

/** Se uma troca ficou pendente (falha/crash no meio), oferece reverter. Uma vez por execução da IDE. */
class PendingSwitchStartupActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        val service = ApplicationManager.getApplication().getService(ProfilesService::class.java)
        if (service.pendingSwitch == null || !shown.compareAndSet(false, true)) return
        val n = NotificationGroupManager.getInstance().getNotificationGroup("Plugin Profiles")
            .createNotification(
                ProfilesBundle.message("dialog.title"),
                ProfilesBundle.message("pending.message"),
                NotificationType.WARNING,
            )
        n.addAction(NotificationAction.createSimpleExpiring(ProfilesBundle.message("pending.revert")) {
            if (service.rollback()) {
                RestartPrompt.ask(project, ProfilesBundle.message("pending.rolled.back"))
            } else {
                NotificationGroupManager.getInstance().getNotificationGroup("Plugin Profiles")
                    .createNotification(
                        ProfilesBundle.message("dialog.title"),
                        ProfilesBundle.message("pending.rollback.failed"),
                        NotificationType.ERROR,
                    ).notify(project)
            }
        })
        n.addAction(NotificationAction.createSimpleExpiring(ProfilesBundle.message("pending.ignore")) { })
        n.notify(project)
    }

    private companion object {
        val shown = AtomicBoolean(false)
    }
}
