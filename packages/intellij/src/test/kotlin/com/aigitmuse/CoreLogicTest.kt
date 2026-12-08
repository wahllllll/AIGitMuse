package com.aigitmuse

import com.aigitmuse.llm.ProtocolEndpoints
import com.aigitmuse.model.*
import com.aigitmuse.settings.ConfigTransferService
import com.aigitmuse.settings.GlobalSettingsState
import com.aigitmuse.settings.ProjectSettingsState
import org.junit.Assert.*
import org.junit.Test

class CoreLogicTest {
    @Test
    fun testProtocolEndpointsAndEffortPayloads() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            ProtocolEndpoints.computeChatEndpoint(ApiProtocol.OPENAI_COMPLETIONS, "https://api.deepseek.com/v1/")
        )
        assertEquals(
            "https://api.openai.com/v1/responses",
            ProtocolEndpoints.computeChatEndpoint(ApiProtocol.OPENAI_RESPONSES, "https://api.openai.com/v1")
        )
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            ProtocolEndpoints.computeChatEndpoint(ApiProtocol.ANTHROPIC_MESSAGES, "https://api.anthropic.com")
        )
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            ProtocolEndpoints.computeChatEndpoint(ApiProtocol.ANTHROPIC_MESSAGES, "https://api.anthropic.com/v1")
        )

        val b1 = ProtocolEndpoints.buildChatBody(ApiProtocol.OPENAI_COMPLETIONS, "m", "hi", ThinkingEffort.HIGH, true)
        assertEquals("high", b1.get("reasoning_effort").asString)

        val b2 = ProtocolEndpoints.buildChatBody(ApiProtocol.OPENAI_RESPONSES, "m", "hi", ThinkingEffort.LOW, true)
        assertEquals("low", b2.getAsJsonObject("reasoning").get("effort").asString)

        val b3 = ProtocolEndpoints.buildChatBody(ApiProtocol.ANTHROPIC_MESSAGES, "m", "hi", ThinkingEffort.MEDIUM, false, 1024)
        assertEquals(4096, b3.getAsJsonObject("thinking").get("budget_tokens").asInt)
        assertTrue(b3.get("max_tokens").asInt >= 5120)
    }

    @Test
    fun testCleanCommitMessage() {
        val raw = "以下是生成的 Commit Message：\n```text\nfeat(commit): 支持配置导入导出\n\n- 支持勾选模块导出 JSON\n```"
        assertEquals("feat(commit): 支持配置导入导出\n\n- 支持勾选模块导出 JSON", ProtocolEndpoints.cleanCommitMessage(raw))
    }

    @Test
    fun testSelectiveJsonConfigExportAndImport() {
        val providers = listOf(
            ProviderConfig(
                id = "p1", name = "DeepSeek", protocol = "openai-completions",
                baseUrl = "https://api.deepseek.com/v1", proxyId = "px1",
                models = mutableListOf(ModelEntry("deepseek-chat", "DeepSeek-V3.2", "off"))
            )
        )
        val proxies = listOf(ProxyConfig("px1", "Clash", "HTTP", "127.0.0.1", 7890, ""))

        // 1. Export models + proxies WITHOUT secrets
        val partialJson = ConfigTransferService.buildExportJson(
            activeProviderId = "p1", activeModelId = "deepseek-chat",
            providers = providers, globalPrompt = "CUSTOM_GLOBAL",
            proxies = proxies, projectPrompt = ProjectPromptConfig(true, "PROJ_RULE"),
            selection = ExportSelection(models = true, globalPrompt = false, proxies = true, projectPrompt = false, includeSecrets = false),
            apiKeyResolver = { "sk-secret" }, proxyPassResolver = { "pw" }
        )
        val partial = ConfigTransferService.parseImportJson(partialJson)
        assertNotNull(partial.sections.models)
        assertNull(partial.sections.models?.providers?.first()?.apiKey)
        assertNull(partial.sections.globalPrompt)
        assertNotNull(partial.sections.proxies)

        // 2. Export FULL WITH secrets & import into clean state
        val fullJson = ConfigTransferService.buildExportJson(
            activeProviderId = "p1", activeModelId = "deepseek-chat",
            providers = providers, globalPrompt = "CUSTOM_GLOBAL",
            proxies = proxies, projectPrompt = ProjectPromptConfig(true, "PROJ_RULE"),
            selection = ExportSelection(models = true, globalPrompt = true, proxies = true, projectPrompt = true, includeSecrets = true),
            apiKeyResolver = { "sk-secret" }, proxyPassResolver = { "pw" }
        )
        val parsed = ConfigTransferService.parseImportJson(fullJson)
        val targetG = GlobalSettingsState().apply { this.providers.clear(); this.proxies.clear(); globalPrompt = "OLD" }
        val targetP = ProjectSettingsState()
        val savedKeys = mutableMapOf<String, String>()
        val savedPws = mutableMapOf<String, String>()

        val imported = ConfigTransferService.applyImport(
            payload = parsed,
            selection = ExportSelection(models = true, globalPrompt = true, proxies = true, projectPrompt = true),
            mode = ImportMode.REPLACE,
            targetGlobal = targetG,
            targetProject = targetP,
            apiKeySaver = { k, v -> savedKeys[k] = v },
            proxyPassSaver = { k, v -> savedPws[k] = v }
        )
        assertEquals(4, imported.size)
        assertEquals("sk-secret", savedKeys["p1"])
        assertEquals("pw", savedPws["px1"])
        assertEquals("CUSTOM_GLOBAL", targetG.globalPrompt)
        assertTrue(targetP.enabled)
        assertEquals("PROJ_RULE", targetP.content)
    }
}
