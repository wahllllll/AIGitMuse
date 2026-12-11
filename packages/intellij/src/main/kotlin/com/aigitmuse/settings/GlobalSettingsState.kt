package com.aigitmuse.settings

import com.aigitmuse.llm.ProtocolEndpoints
import com.aigitmuse.model.*
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.util.xmlb.XmlSerializerUtil

@State(name = "AIGitMuseGlobalSettings", storages = [Storage("aigitmuse.xml")])
@Service(Service.Level.APP)
class GlobalSettingsState : PersistentStateComponent<GlobalSettingsState> {
    var language: String = "en" // Default English, switchable to "zh"
    var activeProviderId: String = "prov-openai"
    var activeModelId: String = "gpt-4o-mini"
    var lastUsedProviderId: String = ""
    var lastUsedModelId: String = ""
    var globalPrompt: String = ProtocolEndpoints.DEFAULT_GLOBAL_PROMPT
    var maxDiffChars: Int = 24000

    var providers: MutableList<ProviderConfig> = mutableListOf(
        ProviderConfig(
            id = "prov-openai",
            name = "OpenAI / Compatible",
            protocol = ApiProtocol.OPENAI_COMPLETIONS.wireValue,
            baseUrl = "https://api.openai.com/v1",
            proxyId = "direct",
            models = mutableListOf(ModelEntry("gpt-4o-mini", "GPT-4o mini", ThinkingEffort.OFF.wireValue))
        )
    )

    var proxies: MutableList<ProxyConfig> = mutableListOf(
        ProxyConfig(
            id = "px-clash",
            name = "Local Clash",
            type = ProxyType.HTTP.wireValue,
            host = "127.0.0.1",
            port = 7890,
            username = ""
        )
    )

    override fun getState(): GlobalSettingsState = this

    override fun loadState(state: GlobalSettingsState) {
        XmlSerializerUtil.copyBean(state, this)
        if (globalPrompt.isBlank()) globalPrompt = ProtocolEndpoints.DEFAULT_GLOBAL_PROMPT
        if (language.isBlank()) language = "en"
    }

    /** Returns explicitly configured default (provider, model) pair, or null if either is unset/invalid. */
    fun resolveExplicitDefault(): Pair<ProviderConfig, ModelEntry>? {
        if (activeProviderId.isBlank() || activeModelId.isBlank()) return null
        val prov = providers.firstOrNull { it.id == activeProviderId } ?: return null
        val model = prov.models.firstOrNull { it.id == activeModelId } ?: return null
        return prov to model
    }

    /** Returns all available (provider, model) pairs across all configured providers. */
    fun allAvailablePairs(): List<Pair<ProviderConfig, ModelEntry>> =
        providers.flatMap { p -> p.models.map { m -> p to m } }

    companion object {
        fun getInstance(): GlobalSettingsState =
            ApplicationManager.getApplication().getService(GlobalSettingsState::class.java)
    }
}
