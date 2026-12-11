package com.aigitmuse.model

enum class ApiProtocol(val wireValue: String, val displayName: String, val placeholder: String, val defaultBaseUrl: String) {
    OPENAI_COMPLETIONS(
        "openai-completions",
        "OpenAI Chat Completions",
        "https://api.openai.com/v1（兼容 DeepSeek / OneAPI / Ollama）",
        "https://api.openai.com/v1"
    ),
    OPENAI_RESPONSES(
        "openai-responses",
        "OpenAI Responses",
        "https://api.openai.com/v1（新版 Responses 需含 /v1）",
        "https://api.openai.com/v1"
    ),
    ANTHROPIC_MESSAGES(
        "anthropic-messages",
        "Anthropic Messages",
        "https://api.anthropic.com（或含 /v1，自动规范）",
        "https://api.anthropic.com"
    );

    override fun toString(): String = displayName

    companion object {
        fun fromWire(value: String?): ApiProtocol =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: OPENAI_COMPLETIONS
    }
}

enum class ThinkingEffort(val wireValue: String, val displayName: String, val anthropicBudget: Int?) {
    OFF("off", "关闭 (off)", null),
    LOW("low", "低 (low)", 1024),
    MEDIUM("medium", "中 (medium)", 4096),
    HIGH("high", "高 (high)", 8192),
    XHIGH("xhigh", "超高 (xhigh)", 16384),
    MAX("max", "最大 (max)", 32768);

    override fun toString(): String = displayName

    companion object {
        fun fromWire(value: String?): ThinkingEffort =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: OFF
    }
}

enum class ProxyType(val wireValue: String) {
    HTTP("HTTP"),
    HTTPS("HTTPS"),
    SOCKS5("SOCKS5"),
    SOCKS5h("SOCKS5h");

    companion object {
        fun fromWire(value: String?): ProxyType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: HTTP
    }
}

data class ModelEntry(
    var id: String = "",
    var name: String = "",
    var effort: String = ThinkingEffort.OFF.wireValue
)

data class ProviderConfig(
    var id: String = "",
    var name: String = "",
    var protocol: String = ApiProtocol.OPENAI_COMPLETIONS.wireValue,
    var baseUrl: String = "",
    var proxyId: String = "direct",
    var models: MutableList<ModelEntry> = mutableListOf()
)

data class ProxyConfig(
    var id: String = "",
    var name: String = "",
    var type: String = ProxyType.HTTP.wireValue,
    var host: String = "127.0.0.1",
    var port: Int = 7890,
    var username: String = ""
)

enum class ProviderPreset(
    val enLabel: String,
    val zhLabel: String,
    val providerName: String,
    val protocol: ApiProtocol,
    val baseUrl: String,
    val starterModelId: String,
    val starterModelName: String,
    val localNoKey: Boolean = false
) {
    OPENAI("OpenAI", "OpenAI 官方", "OpenAI", ApiProtocol.OPENAI_COMPLETIONS, "https://api.openai.com/v1", "gpt-4o-mini", "GPT-4o mini"),
    ANTHROPIC("Anthropic (Claude)", "Anthropic (Claude)", "Anthropic", ApiProtocol.ANTHROPIC_MESSAGES, "https://api.anthropic.com", "claude-sonnet-4-5", "Claude Sonnet 4.5"),
    DEEPSEEK("DeepSeek", "DeepSeek 深度求索", "DeepSeek", ApiProtocol.OPENAI_COMPLETIONS, "https://api.deepseek.com/v1", "deepseek-chat", "DeepSeek Chat"),
    SILICONFLOW("SiliconFlow", "硅基流动 (SiliconFlow)", "SiliconFlow", ApiProtocol.OPENAI_COMPLETIONS, "https://api.siliconflow.cn/v1", "Qwen/Qwen2.5-Coder-32B-Instruct", "Qwen2.5-Coder-32B"),
    QWEN("Qwen (DashScope)", "通义千问 (DashScope)", "Qwen DashScope", ApiProtocol.OPENAI_COMPLETIONS, "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus", "Qwen Plus"),
    ZHIPU("Zhipu GLM", "智谱 GLM", "Zhipu GLM", ApiProtocol.OPENAI_COMPLETIONS, "https://open.bigmodel.cn/api/paas/v4", "glm-4-flash", "GLM-4-Flash"),
    OLLAMA("Ollama (Local · No Key)", "Ollama（本地免 Key）", "Ollama Local", ApiProtocol.OPENAI_COMPLETIONS, "http://127.0.0.1:11434/v1", "qwen2.5-coder:7b", "Qwen2.5-Coder 7B", true),
    LM_STUDIO("LM Studio (Local · No Key)", "LM Studio（本地免 Key）", "LM Studio", ApiProtocol.OPENAI_COMPLETIONS, "http://127.0.0.1:1234/v1", "local-model", "Local Model", true);
}

enum class CommitStylePreset(val id: String, val enLabel: String, val zhLabel: String) {
    ZH_DETAILED("zh-detailed", "Chinese Detailed (Default)", "中文详版（默认）"),
    ZH_ONELINE("zh-oneline", "Chinese Concise One-Line", "中文单行精简"),
    EN_CONVENTIONAL("en-conventional", "English Conventional", "英文规范版"),
    GITMOJI("gitmoji", "Gitmoji Emoji Style", "Gitmoji 表情风"),
    ENTERPRISE_TICKET("enterprise-ticket", "Enterprise Ticket Style", "企业单号规范风");

    companion object {
        fun fromId(id: String?): CommitStylePreset? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

data class ProjectPromptConfig(
    var enabled: Boolean = false,
    var content: String = "",
    var learnCommitStyle: Boolean? = true,
    var commitHistoryCount: Int? = 10,
    var onlyMyCommits: Boolean? = false,
    var promptSupplementalInfo: Boolean? = false,
    var preCommitCheck: Boolean? = true
)

data class ExportSelection(
    val models: Boolean = true,
    val globalPrompt: Boolean = true,
    val proxies: Boolean = true,
    val projectPrompt: Boolean = false,
    val includeSecrets: Boolean = true
)

enum class ImportMode { MERGE, REPLACE }

/** Cross-IDE JSON Export Schema (v1, compatible with VS Code AIGitMuse) */
data class ExportProviderDto(
    val id: String,
    val name: String,
    val protocol: String,
    val baseUrl: String,
    val proxyId: String,
    val models: List<ModelEntry>,
    val apiKey: String? = null
)

data class ExportModelsSection(
    val activeProviderId: String,
    val activeModelId: String,
    val providers: List<ExportProviderDto>
)

data class ExportProxyDto(
    val id: String,
    val name: String,
    val type: String,
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String? = null
)

data class ExportSections(
    val models: ExportModelsSection? = null,
    val globalPrompt: String? = null,
    val proxies: List<ExportProxyDto>? = null,
    val projectPrompt: ProjectPromptConfig? = null
)

data class ConfigExportV1(
    val schema: String = "aigitmuse-config",
    val version: Int = 1,
    val exportedAt: String = "",
    val sourceIde: String = "intellij",
    val includesSecrets: Boolean = false,
    val sections: ExportSections = ExportSections()
)
