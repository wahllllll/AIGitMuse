package com.aigitmuse.settings

import com.aigitmuse.model.*
import com.google.gson.GsonBuilder
import java.time.Instant

/**
 * Pure, testable JSON config exporter/importer (schema = "aigitmuse-config", version = 1).
 * 100% interoperable with AIGitMuse for VS Code.
 */
object ConfigTransferService {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun buildExportJson(
        activeProviderId: String,
        activeModelId: String,
        providers: List<ProviderConfig>,
        globalPrompt: String,
        proxies: List<ProxyConfig>,
        projectPrompt: ProjectPromptConfig?,
        selection: ExportSelection,
        apiKeyResolver: (String) -> String,
        proxyPassResolver: (String) -> String
    ): String {
        val modelsSection = if (selection.models) {
            ExportModelsSection(
                activeProviderId = activeProviderId,
                activeModelId = activeModelId,
                providers = providers.map { p ->
                    ExportProviderDto(
                        id = p.id,
                        name = p.name,
                        protocol = p.protocol,
                        baseUrl = p.baseUrl,
                        proxyId = p.proxyId,
                        models = p.models.map { it.copy() },
                        apiKey = if (selection.includeSecrets) apiKeyResolver(p.id).ifBlank { null } else null
                    )
                }
            )
        } else null

        val proxiesSection = if (selection.proxies) {
            proxies.map { px ->
                ExportProxyDto(
                    id = px.id,
                    name = px.name,
                    type = px.type,
                    host = px.host,
                    port = px.port,
                    username = px.username,
                    password = if (selection.includeSecrets) proxyPassResolver(px.id).ifBlank { null } else null
                )
            }
        } else null

        val export = ConfigExportV1(
            schema = "aigitmuse-config",
            version = 1,
            exportedAt = Instant.now().toString(),
            sourceIde = "intellij",
            includesSecrets = selection.includeSecrets,
            sections = ExportSections(
                models = modelsSection,
                globalPrompt = if (selection.globalPrompt) globalPrompt else null,
                proxies = proxiesSection,
                projectPrompt = if (selection.projectPrompt && projectPrompt != null) projectPrompt.copy() else null
            )
        )
        return gson.toJson(export)
    }

    fun parseImportJson(jsonText: String): ConfigExportV1 {
        val parsed = gson.fromJson(jsonText, ConfigExportV1::class.java)
            ?: throw IllegalArgumentException("配置文件为空或不是有效 JSON")
        require(parsed.schema == "aigitmuse-config" && parsed.version == 1) {
            "无效的 AIGitMuse 配置文件（需要 schema=\"aigitmuse-config\" 且 version=1）"
        }
        return parsed
    }

    fun applyImport(
        payload: ConfigExportV1,
        selection: ExportSelection,
        mode: ImportMode,
        targetGlobal: GlobalSettingsState,
        targetProject: ProjectSettingsState?,
        apiKeySaver: (String, String) -> Unit,
        proxyPassSaver: (String, String) -> Unit
    ): List<String> {
        val imported = mutableListOf<String>()
        val s = payload.sections

        if (selection.proxies && s.proxies != null) {
            if (mode == ImportMode.REPLACE) targetGlobal.proxies.clear()
            val byId = targetGlobal.proxies.associateBy { it.id }.toMutableMap()
            for (dto in s.proxies) {
                byId[dto.id] = ProxyConfig(dto.id, dto.name, dto.type, dto.host, dto.port, dto.username)
                if (!dto.password.isNullOrBlank()) proxyPassSaver(dto.id, dto.password)
            }
            targetGlobal.proxies = byId.values.toMutableList()
            imported.add("代理配置")
        }

        if (selection.models && s.models != null) {
            if (mode == ImportMode.REPLACE) targetGlobal.providers.clear()
            val byId = targetGlobal.providers.associateBy { it.id }.toMutableMap()
            for (dto in s.models.providers) {
                byId[dto.id] = ProviderConfig(
                    id = dto.id,
                    name = dto.name,
                    protocol = dto.protocol,
                    baseUrl = dto.baseUrl,
                    proxyId = dto.proxyId,
                    models = dto.models.map { it.copy() }.toMutableList()
                )
                if (!dto.apiKey.isNullOrBlank()) apiKeySaver(dto.id, dto.apiKey)
            }
            targetGlobal.providers = byId.values.toMutableList()
            if (s.models.activeProviderId.isNotBlank()) targetGlobal.activeProviderId = s.models.activeProviderId
            if (s.models.activeModelId.isNotBlank()) targetGlobal.activeModelId = s.models.activeModelId
            imported.add("模型配置")
        }

        if (selection.globalPrompt && s.globalPrompt != null) {
            targetGlobal.globalPrompt = s.globalPrompt
            imported.add("全局提示词")
        }

        if (selection.projectPrompt && s.projectPrompt != null && targetProject != null) {
            targetProject.enabled = s.projectPrompt.enabled
            targetProject.content = s.projectPrompt.content
            s.projectPrompt.learnCommitStyle?.let { targetProject.learnCommitStyle = it }
            s.projectPrompt.commitHistoryCount?.let { targetProject.commitHistoryCount = it.coerceIn(1, 50) }
            s.projectPrompt.onlyMyCommits?.let { targetProject.onlyMyCommits = it }
            s.projectPrompt.promptSupplementalInfo?.let { targetProject.promptSupplementalInfo = it }
            s.projectPrompt.preCommitCheck?.let { targetProject.preCommitCheck = it }
            imported.add("当前项目提示词")
        }

        return imported
    }
}
