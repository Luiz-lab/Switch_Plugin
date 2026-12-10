package dev.calixto.pluginprofiles.ui

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ex.ApplicationEx
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBUI
import dev.calixto.pluginprofiles.domain.Profile
import dev.calixto.pluginprofiles.domain.ProfileResolver
import dev.calixto.pluginprofiles.domain.SwitchPlan
import dev.calixto.pluginprofiles.state.ProfilesService
import javax.swing.JComponent

class SwitchProfileAction : AnAction(), DumbAware {

    override fun actionPerformed(e: AnActionEvent) {
        val service = ApplicationManager.getApplication().getService(ProfilesService::class.java)
        val profiles = service.profiles()
        if (profiles.isEmpty()) {
            if (Messages.showYesNoDialog(
                    e.project, "Nenhum profile definido. Abrir as configurações para criar um?",
                    "Plugin Profiles", Messages.getQuestionIcon(),
                ) == Messages.YES
            ) {
                ShowSettingsUtil.getInstance().showSettingsDialog(e.project, ProfilesConfigurable::class.java)
            }
            return
        }
        JBPopupFactory.getInstance()
            .createPopupChooserBuilder(profiles)
            .setTitle("Switch Plugin Profile")
            .setRenderer(object : com.intellij.ui.SimpleListCellRenderer<Profile>() {
                override fun customize(list: javax.swing.JList<out Profile>, value: Profile, index: Int, selected: Boolean, hasFocus: Boolean) {
                    text = value.name + if (value.id == service.activeProfileId) "  (ativo)" else ""
                }
            })
            .setItemChosenCallback { chosen -> preview(e, service, chosen) }
            .createPopup()
            .showInBestPositionFor(e.dataContext)
    }

    private fun preview(e: AnActionEvent, service: ProfilesService, target: Profile) {
        val graph = service.gateway.snapshot()
        val plan = ProfileResolver.resolve(target, service.profiles(), graph)
        val names = { id: String -> graph[id]?.let { "${it.name} [$id]" } ?: id }
        val dialog = PreviewDialog(e.project, target, plan, names)
        if (!dialog.showAndGet()) return
        if (plan.isNoOp) return
        val ok = service.applySwitch(target, plan)
        if (!ok) {
            Messages.showErrorDialog(e.project, "Falha ao aplicar o profile. As alterações foram revertidas quando possível.", "Plugin Profiles")
            return
        }
        askRestart(e, target)
    }

    private fun askRestart(e: AnActionEvent, target: Profile) {
        val app = ApplicationManager.getApplication()
        val capable = (app as? ApplicationEx)?.isRestartCapable == true
        if (!capable) {
            Messages.showInfoMessage(e.project, "Profile '${target.name}' aplicado. Reinicie a IDE manualmente para concluir.", "Plugin Profiles")
            return
        }
        val choice = Messages.showDialog(
            e.project, "Profile '${target.name}' aplicado. É necessário reiniciar a IDE.", "Plugin Profiles",
            arrayOf("Restart now", "Later"), 0, Messages.getQuestionIcon(),
        )
        if (choice == 0) app.restart()
        else NotificationGroupManager.getInstance().getNotificationGroup("Plugin Profiles")
            .createNotification("Reinicie a IDE para concluir a troca para '${target.name}'.", NotificationType.INFORMATION)
            .notify(e.project)
    }

    private class PreviewDialog(
        project: com.intellij.openapi.project.Project?,
        private val target: Profile,
        private val plan: SwitchPlan,
        private val label: (String) -> String,
    ) : DialogWrapper(project) {
        init {
            title = "Trocar para '${target.name}'"
            setOKButtonText(if (plan.canApply) "Aplicar" else "OK")
            isOKActionEnabled = plan.canApply && !plan.isNoOp
            init()
        }

        override fun createCenterPanel(): JComponent {
            val sb = StringBuilder()
            fun section(title: String, lines: List<String>) {
                if (lines.isEmpty()) return
                sb.append(title).append(" (").append(lines.size).append(")\n")
                lines.sorted().forEach { sb.append("  - ").append(it).append('\n') }
                sb.append('\n')
            }
            section("Serão habilitados", plan.toEnable.map(label))
            section("Serão desabilitados", plan.toDisable.map(label))
            section("Mantidos por dependência", plan.keptBecauseDependency.map { k ->
                label(k.pluginId) + "  <- requerido por " + k.requiredBy.joinToString { label(it) }
            })
            section("Ignorados (não instalados)", plan.missingFromProfile.toList())
            section("BLOQUEADO", plan.blocked.map { label(it.pluginId) + ": " + it.reason })
            if (plan.isNoOp && plan.blocked.isEmpty()) sb.append("Nenhuma alteração necessária.\n")
            else if (plan.canApply) sb.append("É necessário reiniciar a IDE após aplicar.\n")
            val area = JBTextArea(sb.toString()).apply { isEditable = false; rows = 20; columns = 70 }
            return JBScrollPane(area).apply { border = JBUI.Borders.empty() }
        }
    }
}
