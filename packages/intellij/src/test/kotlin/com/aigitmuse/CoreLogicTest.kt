package com.aigitmuse

import com.aigitmuse.git.GitDiffCollector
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
            proxies = proxies, projectPrompt = ProjectPromptConfig(true, "PROJ_RULE", true, 20, true, true, false),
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
        assertTrue(targetP.learnCommitStyle)
        assertEquals(20, targetP.commitHistoryCount)
        assertTrue(targetP.onlyMyCommits)
        assertTrue(targetP.promptSupplementalInfo)
        assertFalse(targetP.preCommitCheck)
    }

    @Test
    fun testComposePromptWithRecentCommitsAndSupplementalInfo() {
        val prompt = ProtocolEndpoints.composePrompt(
            globalPrompt = ProtocolEndpoints.DEFAULT_GLOBAL_PROMPT,
            projectEnabled = false,
            projectContent = "",
            branch = "feat/order",
            files = "[MODIFIED] OrderService.kt",
            diff = "+val ok = true",
            recentCommits = listOf(
                "feat(order):[新增] [TS202609140017]MEGA 订单：支持批量导出",
                "fix(order):[修复] [TS202609140012]MEGA 订单：修复分页统计偏差"
            ),
            supplementalInfo = "TS202609140018 修复导出空指针问题"
        )
        assertTrue(prompt.contains("当前项目近期提交记录（共 2 条"))
        assertTrue(prompt.contains("1. feat(order):[新增] [TS202609140017]MEGA 订单：支持批量导出"))
        assertTrue(prompt.contains("2. fix(order):[修复] [TS202609140012]MEGA 订单：修复分页统计偏差"))
        assertTrue(prompt.contains("本次提交补充描述信息"))
        assertTrue(prompt.contains("TS202609140018 修复导出空指针问题"))

        val cleanPrompt = ProtocolEndpoints.composePrompt(
            globalPrompt = "Branch={{branch}}\n{{recent_commits}}\n{{supplemental_info}}",
            projectEnabled = false,
            projectContent = "",
            branch = "main",
            files = "",
            diff = ""
        )
        assertEquals("Branch=main", cleanPrompt)

        val polished = ProtocolEndpoints.composePrompt(
            globalPrompt = ProtocolEndpoints.DEFAULT_GLOBAL_PROMPT,
            projectEnabled = false,
            projectContent = "",
            branch = "fix/npe",
            files = "[MODIFIED] Export.kt",
            diff = "+if (x == null) return",
            supplementalInfo = "TS202609140099",
            existingDraft = "修复空指针",
            styleOverride = CommitStylePreset.GITMOJI
        )
        assertTrue(polished.contains("当前输入框已有草稿"))
        assertTrue(polished.contains("修复空指针"))
        assertTrue(polished.contains("Gitmoji 表情风"))
        assertEquals(5, CommitStylePreset.entries.size)
        CommitStylePreset.entries.forEach { preset ->
            assertTrue(ProtocolEndpoints.templateForPreset(preset).contains("{{diff}}"))
        }
    }

    @Test
    fun testNoiseFilterPreCommitScannerAndSupplementalHistory() {
        // 1. Commit history noise filtering & dedup
        val filtered = GitDiffCollector.filterCommitSubjects(
            sequenceOf(
                "wip",
                "123",
                "update",
                "Merge branch 'main' into dev",
                "feat(order):[新增] [TS202609140017]MEGA 订单：支持批量导出",
                "feat(order):[新增] [TS202609140017]MEGA 订单：支持批量导出",
                "fix(auth): 修复令牌刷新竞态问题"
            ),
            10
        )
        assertEquals(2, filtered.size)
        assertTrue(filtered[0].contains("TS202609140017"))
        assertTrue(filtered[1].contains("修复令牌刷新竞态问题"))

        // 2. Pre-commit risk scanner
        val fakeKey = "sk-" + "abcdefghijklmnopqrstuvwxyz1234"
        val risks = GitDiffCollector.scanPreCommitRisks(
            fileSummary = "[ADDED] .env.local\n[MODIFIED] src/App.kt\n[ADDED] .env.example",
            diffText = "### [MODIFIED] src/App.kt\n+val key = \"$fakeKey\"\n+System.out.println(\"debug\")\n-console.log(\"removed\")",
            zh = true
        )
        assertEquals(3, risks.size)
        assertTrue(risks[0].contains(".env.local") && !risks[0].contains(".env.example"))
        assertTrue(risks[1].contains("疑似硬编码密钥"))
        assertTrue(risks[2].contains("调试输出残留"))

        val cleanRisks = GitDiffCollector.scanPreCommitRisks(
            fileSummary = "[MODIFIED] src/Service.kt\n[DELETED] .env.local",
            diffText = "### [MODIFIED] src/Service.kt\n+val ok = true",
            zh = true
        )
        assertTrue(cleanRisks.isEmpty())

        // 3. Supplemental history MRU (max 5, deduplicated)
        val ps = ProjectSettingsState()
        listOf("A", "B", "C", "D", "E", "F", "B").forEach { ps.recordSupplementalInfo(it) }
        assertEquals(listOf("B", "F", "E", "D", "C"), ps.recentSupplementalInfos)

        // 4. Localhost detection & provider presets
        assertTrue(ProtocolEndpoints.isLocalBaseUrl("http://127.0.0.1:11434/v1"))
        assertTrue(ProtocolEndpoints.isLocalBaseUrl("http://localhost:1234/v1"))
        assertFalse(ProtocolEndpoints.isLocalBaseUrl("https://api.openai.com/v1"))
        assertTrue(ProviderPreset.entries.size >= 8)
    }
}
