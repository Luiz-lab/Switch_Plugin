package dev.calixto.pluginprofiles.ui

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.application.ApplicationManager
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
import dev.calixto.pluginprofiles.i18n.ProfilesBundle
import dev.calixto.pluginprofiles.state.ProfilesService
import javax.swing.JComponent

class SwitchProfileAction : AnAction(), DumbAware {

    override fun actionPerformed(e: AnActionEvent) {
        val service = ApplicationManager.getApplication().getService(ProfilesService::class.java)
        val profiles = service.profiles()
        if (profiles.isEmpty()) {
            if (Messages.showYesNoDialog(
                    e.project, ProfilesBundle.message("switch.no.profiles"),
                    ProfilesBundle.message("dialog.title"), Messages.getQuestionIcon(),
                ) == Messages.YES
            ) {
                ShowSettingsUtil.getInstance().showSettingsDialog(e.project, ProfilesConfigurable::class.java)
            }
            return
        }
        val group = DefaultActionGroup()
        for (profile in profiles) {
            val label = profile.name + if (profile.id == service.activeProfileId) ProfilesBundle.message("settings.active.suffix") else ""
            group.add(object : DumbAwareAction(label) {
                override fun actionPerformed(ev: AnActionEvent) = preview(e, service, profile)
            })
        }
        group.addSeparator()
        group.add(object : DumbAwareAction(ProfilesBundle.message("switch.popup.manage")) {
            override fun actionPerformed(ev: AnActionEvent) {
                ShowSettingsUtil.getInstance().showSettingsDialog(e.project, ProfilesConfigurable::class.java)
            }
        })
        JBPopupFactory.getInstance()
            .createActionGroupPopup(ProfilesBundle.message("switch.popup.title"), group, e.dataContext, JBPopupFactory.ActionSelectionAid.NUMBERING, true)
            .showInBestPositionFor(e.dataContext)
    }

    private fun preview(e: AnActionEvent, service: ProfilesService, target: Profile) {
        val graph = service.gateway.snapshot()
        val plan = ProfileResolver.resolve(target, service.profiles(), graph)
        val names = { id: String -> graph[id]?.let { "${it.name} [$id]" } ?: id }
        val dialog = PreviewDialog(e.project, target, plan, names)
        if (!dialog.showAndGet()) return
        if (plan.isNoOp) return
        val result = service.applySwitch(target, plan)
        if (!result.ok) {
            val detail = if (result.failedIds.isEmpty()) "" else "\n" + ProfilesBundle.message("switch.failed.plugins", result.failedIds.joinToString { names(it) })
            Messages.showErrorDialog(
                e.project,
                ProfilesBundle.message("switch.failed") + detail + "\n" + ProfilesBundle.message("switch.failed.log"),
                ProfilesBundle.message("dialog.title"),
            )
            return
        }
        RestartPrompt.ask(e.project, ProfilesBundle.message("switch.applied", target.name))
    }

    private class PreviewDialog(
        project: com.intellij.openapi.project.Project?,
        private val target: Profile,
        private val plan: SwitchPlan,
        private val label: (String) -> String,
    ) : DialogWrapper(project) {
        init {
            title = ProfilesBundle.message("preview.title", target.name)
            setOKButtonText(if (plan.canApply) ProfilesBundle.message("preview.button.apply") else ProfilesBundle.message("preview.button.ok"))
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
            section(ProfilesBundle.message("preview.section.enable"), plan.toEnable.map(label))
            section(ProfilesBundle.message("preview.section.disable"), plan.toDisable.map(label))
            section(ProfilesBundle.message("preview.section.kept"), plan.keptBecauseDependency.map { k ->
                label(k.pluginId) + ProfilesBundle.message("preview.required.by", k.requiredBy.joinToString { label(it) })
            })
            section(ProfilesBundle.message("preview.section.missing"), plan.missingFromProfile.toList())
            section(ProfilesBundle.message("preview.section.blocked"), plan.blocked.map {
                label(it.pluginId) + ": " + ProfilesBundle.message("preview.blocked.missing.dependency", it.missingDependency)
            })
            if (plan.isNoOp && plan.blocked.isEmpty()) sb.append(ProfilesBundle.message("preview.noop") + "\n")
            else if (plan.canApply) sb.append(ProfilesBundle.message("preview.restart.needed") + "\n")
            val area = JBTextArea(sb.toString()).apply { isEditable = false; rows = 20; columns = 70 }
            return JBScrollPane(area).apply { border = JBUI.Borders.empty() }
        }
    }
}
