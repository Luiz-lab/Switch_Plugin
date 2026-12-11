package dev.calixto.pluginprofiles.ui

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.Configurable
import com.intellij.openapi.ui.InputValidatorEx
import com.intellij.openapi.ui.Messages
import com.intellij.ui.CollectionListModel
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.SearchTextField
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBList
import com.intellij.util.ui.JBUI
import dev.calixto.pluginprofiles.domain.MAX_PROFILES
import dev.calixto.pluginprofiles.domain.Outcome
import dev.calixto.pluginprofiles.domain.PluginNode
import dev.calixto.pluginprofiles.domain.Profile
import dev.calixto.pluginprofiles.domain.ProfileError
import dev.calixto.pluginprofiles.domain.ProfileRules
import dev.calixto.pluginprofiles.i18n.ProfilesBundle
import dev.calixto.pluginprofiles.i18n.toMessage
import dev.calixto.pluginprofiles.state.ProfilesService
import java.awt.BorderLayout
import java.awt.Component
import java.awt.FlowLayout
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.util.UUID
import javax.swing.DefaultListCellRenderer
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComponent
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.ListCellRenderer
import javax.swing.ListSelectionModel
import javax.swing.event.DocumentEvent

class ProfilesConfigurable : Configurable {

    private val service get() = ApplicationManager.getApplication().getService(ProfilesService::class.java)

    private var working: MutableList<Profile> = mutableListOf()
    private var plugins: List<PluginNode> = emptyList()

    private val profileModel = CollectionListModel<Profile>()
    private val profileList = JBList(profileModel)
    private val pluginModel = CollectionListModel<PluginNode>()
    private val pluginList = object : JBList<PluginNode>(pluginModel) {
        // sempre acompanha a largura do viewport: sem scroll horizontal, linhas longas são truncadas com "..."
        override fun getScrollableTracksViewportWidth(): Boolean = true

        override fun getToolTipText(event: MouseEvent): String? {
            val i = locationToIndex(event.point)
            if (i < 0 || getCellBounds(i, i)?.contains(event.point) != true) return null
            val n = model.getElementAt(i)
            return "${n.name} [${n.id}]"
        }
    }
    private val search = SearchTextField()
    private val addButton = JButton(ProfilesBundle.message("settings.button.add"))
    private val renameButton = JButton(ProfilesBundle.message("settings.button.rename"))
    private val deleteButton = JButton(ProfilesBundle.message("settings.button.delete"))
    private var root: JPanel? = null

    override fun getDisplayName(): String = ProfilesBundle.message("configurable.name")

    override fun createComponent(): JComponent {
        profileList.selectionMode = ListSelectionModel.SINGLE_SELECTION
        profileList.cellRenderer = object : DefaultListCellRenderer() {
            override fun getListCellRendererComponent(
                list: JList<*>?, value: Any?, index: Int, isSelected: Boolean, cellHasFocus: Boolean,
            ): Component {
                val p = value as Profile
                val active = service.activeProfileId == p.id
                return super.getListCellRendererComponent(list, p.name + if (active) ProfilesBundle.message("settings.active.suffix") else "", index, isSelected, cellHasFocus)
            }
        }
        profileList.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 2 && profileList.locationToIndex(e.point) >= 0 &&
                    profileList.getCellBounds(profileList.locationToIndex(e.point), profileList.locationToIndex(e.point))?.contains(e.point) == true
                ) onRename()
            }
        })
        profileList.addListSelectionListener { if (!it.valueIsAdjusting) { refreshPlugins(); updateButtons() } }

        pluginList.cellRenderer = PluginRenderer()
        javax.swing.ToolTipManager.sharedInstance().registerComponent(pluginList)
        pluginList.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                val i = pluginList.locationToIndex(e.point)
                if (i >= 0 && pluginList.getCellBounds(i, i)?.contains(e.point) == true) toggle(i)
            }
        })
        pluginList.addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                if (e.keyCode == KeyEvent.VK_SPACE) pluginList.selectedIndices.forEach { toggle(it) }
            }
        })
        search.addDocumentListener(object : DocumentAdapter() {
            override fun textChanged(e: DocumentEvent) = refreshPlugins()
        })

        addButton.addActionListener { onAdd() }
        renameButton.addActionListener { onRename() }
        deleteButton.addActionListener { onDelete() }

        val buttons = JPanel(FlowLayout(FlowLayout.LEFT, 4, 4)).apply { add(addButton); add(renameButton); add(deleteButton) }
        val left = JPanel(BorderLayout()).apply {
            add(JBLabel(ProfilesBundle.message("settings.profiles.label", MAX_PROFILES)), BorderLayout.NORTH)
            add(
                ScrollPaneFactory.createScrollPane(profileList, true).apply {
                    horizontalScrollBarPolicy = javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
                },
                BorderLayout.CENTER,
            )
            add(buttons, BorderLayout.SOUTH)
            preferredSize = JBUI.size(200, 300)
        }
        val right = JPanel(BorderLayout()).apply {
            add(search, BorderLayout.NORTH)
            add(
                ScrollPaneFactory.createScrollPane(pluginList, true).apply {
                    horizontalScrollBarPolicy = javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
                    preferredSize = JBUI.size(400, 300)
                },
                BorderLayout.CENTER,
            )
            add(JBLabel(ProfilesBundle.message("settings.untouchable.hint")), BorderLayout.SOUTH)
        }
        root = JPanel(BorderLayout(JBUI.scale(8), 0)).apply {
            add(left, BorderLayout.WEST)
            add(right, BorderLayout.CENTER)
        }
        reset()
        return root!!
    }

    private fun selected(): Profile? = profileList.selectedValue

    private fun updateButtons() {
        val can = ProfileRules.canAdd(working.size)
        addButton.isEnabled = can
        addButton.toolTipText = if (can) null else ProfileError.LIMIT_REACHED.toMessage()
        renameButton.isEnabled = selected() != null
        deleteButton.isEnabled = selected() != null
    }

    private fun validator(excludeId: String?) = object : InputValidatorEx {
        override fun getErrorText(inputString: String): String? = ProfileRules.validateName(inputString, working, excludeId)?.toMessage()
        override fun checkInput(inputString: String): Boolean = getErrorText(inputString) == null
        override fun canClose(inputString: String): Boolean = checkInput(inputString)
    }

    private fun onAdd() {
        val name = Messages.showInputDialog(
            root!!, ProfilesBundle.message("settings.add.prompt"), ProfilesBundle.message("settings.add.title"), null, "", validator(null),
        ) ?: return
        when (val r = ProfileRules.add(working, UUID.randomUUID().toString(), name)) {
            is Outcome.Failure -> Messages.showErrorDialog(root!!, r.error.toMessage(), ProfilesBundle.message("dialog.title"))
            is Outcome.Ok -> {
                working = r.value.toMutableList()
                reloadProfiles(working.last().id)
            }
        }
    }

    private fun onRename() {
        val p = selected() ?: return
        val name = Messages.showInputDialog(
            root!!, ProfilesBundle.message("settings.rename.prompt"), ProfilesBundle.message("settings.rename.title"), null, p.name, validator(p.id),
        ) ?: return
        when (val r = ProfileRules.rename(working, p.id, name)) {
            is Outcome.Failure -> Messages.showErrorDialog(root!!, r.error.toMessage(), ProfilesBundle.message("dialog.title"))
            is Outcome.Ok -> {
                working = r.value.toMutableList()
                reloadProfiles(p.id)
            }
        }
    }

    private fun onDelete() {
        val p = selected() ?: return
        if (Messages.showYesNoDialog(root!!, ProfilesBundle.message("settings.delete.confirm", p.name), ProfilesBundle.message("settings.delete.title"), Messages.getQuestionIcon()) != Messages.YES) return
        working = ProfileRules.delete(working, p.id).toMutableList()
        reloadProfiles(null)
    }

    private fun reloadProfiles(selectId: String?) {
        profileModel.replaceAll(working)
        val idx = working.indexOfFirst { it.id == selectId }.takeIf { it >= 0 } ?: if (working.isNotEmpty()) 0 else -1
        if (idx >= 0) profileList.selectedIndex = idx else profileList.clearSelection()
        refreshPlugins()
        updateButtons()
    }

    private fun refreshPlugins() {
        val q = search.text.trim().lowercase()
        val list = plugins.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.id.lowercase().contains(q) }
        pluginModel.replaceAll(list)
        pluginList.isEnabled = selected() != null
    }

    private fun toggle(index: Int) {
        val p = selected() ?: return
        val node = pluginModel.getElementAt(index)
        if (node.untouchable) return
        val ids = p.pluginIds.toMutableSet()
        if (!ids.add(node.id)) ids.remove(node.id)
        val updated = p.copy(pluginIds = ids)
        working = working.map { if (it.id == p.id) updated else it }.toMutableList()
        // atualiza só o elemento da lista de profiles, preservando a seleção
        val pi = profileModel.items.indexOfFirst { it.id == p.id }
        profileModel.setElementAt(updated, pi)
        pluginList.repaint()
    }

    private inner class PluginRenderer : ListCellRenderer<PluginNode> {
        private val box = JCheckBox().apply { isOpaque = true }
        override fun getListCellRendererComponent(
            list: JList<out PluginNode>, value: PluginNode, index: Int, isSelected: Boolean, cellHasFocus: Boolean,
        ): Component {
            val checked = selected()?.pluginIds?.contains(value.id) == true
            val tags = buildList {
                if (value.bundled) add(ProfilesBundle.message("settings.tag.bundled"))
                if (value.essential) add(ProfilesBundle.message("settings.tag.essential"))
                if (value.isSelf) add(ProfilesBundle.message("settings.tag.self"))
                if (value.implementationDetail) add(ProfilesBundle.message("settings.tag.internal"))
            }
            box.text = "${value.name}  [${value.id}]" + if (tags.isEmpty()) "" else "  (${tags.joinToString(", ")})"
            box.isSelected = checked
            box.isEnabled = !value.untouchable
            box.background = if (isSelected) list.selectionBackground else list.background
            box.foreground = if (isSelected) list.selectionForeground else list.foreground
            return box
        }
    }

    override fun isModified(): Boolean = working != service.profiles()

    override fun apply() {
        service.replaceAll(working)
    }

    override fun reset() {
        working = service.profiles().toMutableList()
        plugins = service.gateway.snapshot().nodes.values.sortedBy { it.name.lowercase() }
        reloadProfiles(selected()?.id)
    }

    override fun disposeUIResources() {
        root = null
    }
}
