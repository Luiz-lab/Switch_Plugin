package dev.calixto.pluginprofiles.state

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.util.xmlb.annotations.XCollection
import dev.calixto.pluginprofiles.domain.Outcome
import dev.calixto.pluginprofiles.domain.Profile
import dev.calixto.pluginprofiles.domain.ProfileRules
import dev.calixto.pluginprofiles.domain.SwitchPlan
import dev.calixto.pluginprofiles.platform.IdePluginStateGateway
import dev.calixto.pluginprofiles.platform.PluginStateGateway
import java.util.UUID

@Service(Service.Level.APP)
@State(name = "PluginProfiles", storages = [Storage("pluginProfiles.xml")])
class ProfilesService : PersistentStateComponent<ProfilesService.StateBean> {

    class ProfileBean {
        var id: String = ""
        var name: String = ""

        @XCollection(style = XCollection.Style.v2)
        var pluginIds: MutableList<String> = mutableListOf()
    }

    class PendingBean {
        var targetProfileId: String = ""
        var previousActiveProfileId: String? = null

        @XCollection(style = XCollection.Style.v2)
        var previousEnabled: MutableList<String> = mutableListOf()

        @XCollection(style = XCollection.Style.v2)
        var toEnable: MutableList<String> = mutableListOf()

        @XCollection(style = XCollection.Style.v2)
        var toDisable: MutableList<String> = mutableListOf()
    }

    class StateBean {
        @XCollection(style = XCollection.Style.v2)
        var profiles: MutableList<ProfileBean> = mutableListOf()
        var activeProfileId: String? = null
        var pendingSwitch: PendingBean? = null
    }

    private var bean = StateBean()

    /** Substituível em testes. */
    var gateway: PluginStateGateway = IdePluginStateGateway()

    override fun getState(): StateBean = bean
    override fun loadState(state: StateBean) {
        bean = state
    }

    // ---- leitura ----
    fun profiles(): List<Profile> = bean.profiles.map { Profile(it.id, it.name, it.pluginIds.toSet()) }
    fun profile(id: String): Profile? = profiles().firstOrNull { it.id == id }
    val activeProfileId: String? get() = bean.activeProfileId
    val pendingSwitch: PendingBean? get() = bean.pendingSwitch
    fun canAddProfile(): Boolean = ProfileRules.canAdd(bean.profiles.size)

    // ---- edição (aplica regras de limite/nome) ----
    fun addProfile(name: String): Outcome<Profile> =
        when (val r = ProfileRules.add(profiles(), UUID.randomUUID().toString(), name)) {
            is Outcome.Failure -> r
            is Outcome.Ok -> {
                replaceAll(r.value)
                Outcome.Ok(r.value.last())
            }
        }

    fun renameProfile(id: String, name: String): Outcome<Unit> =
        when (val r = ProfileRules.rename(profiles(), id, name)) {
            is Outcome.Failure -> r
            is Outcome.Ok -> {
                replaceAll(r.value)
                Outcome.Ok(Unit)
            }
        }

    fun deleteProfile(id: String) {
        replaceAll(ProfileRules.delete(profiles(), id))
        if (bean.activeProfileId == id) bean.activeProfileId = null
    }

    fun setPlugins(id: String, pluginIds: Set<String>) {
        bean.profiles.firstOrNull { it.id == id }?.pluginIds = pluginIds.sorted().toMutableList()
    }

    /** Substitui toda a lista (usado pelo Settings ao aplicar a cópia de trabalho). Não aplica o limite: preserva estado carregado. */
    fun replaceAll(list: List<Profile>) {
        bean.profiles = list.map { p ->
            ProfileBean().also { b ->
                b.id = p.id
                b.name = p.name
                b.pluginIds = p.pluginIds.sorted().toMutableList()
            }
        }.toMutableList()
        if (bean.activeProfileId != null && list.none { it.id == bean.activeProfileId }) bean.activeProfileId = null
    }

    // ---- troca ----
    /**
     * Aplica o plano via gateway. Registra pendingSwitch antes; limpa só após sucesso.
     * Em falha, tenta reverter imediatamente; se não conseguir, o pending permanece para oferta de rollback no próximo start.
     */
    fun applySwitch(target: Profile, plan: SwitchPlan): Boolean {
        val previouslyEnabled = gateway.snapshot().nodes.values.filter { it.enabled }.map { it.id }
        bean.pendingSwitch = PendingBean().also {
            it.targetProfileId = target.id
            it.previousActiveProfileId = bean.activeProfileId
            it.previousEnabled = previouslyEnabled.toMutableList()
            it.toEnable = plan.toEnable.toMutableList()
            it.toDisable = plan.toDisable.toMutableList()
        }
        saveNow()
        val ok = gateway.enable(plan.toEnable) && gateway.disable(plan.toDisable)
        if (ok) {
            bean.pendingSwitch = null
            bean.activeProfileId = target.id
        } else {
            rollback()
        }
        saveNow()
        return ok
    }

    /** Desfaz o pendingSwitch: reabilita o que foi desabilitado e desabilita o que foi habilitado. */
    fun rollback(): Boolean {
        val p = bean.pendingSwitch ?: return true
        val ok = gateway.enable(p.toDisable.toSet()) && gateway.disable(p.toEnable.toSet())
        if (ok) {
            bean.activeProfileId = p.previousActiveProfileId
            bean.pendingSwitch = null
        }
        saveNow()
        return ok
    }

    private fun saveNow() {
        ApplicationManager.getApplication()?.saveSettings()
    }
}
