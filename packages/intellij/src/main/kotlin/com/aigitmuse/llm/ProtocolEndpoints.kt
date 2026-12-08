package com.aigitmuse.llm

import com.aigitmuse.model.ApiProtocol
import com.aigitmuse.model.ThinkingEffort
import com.google.gson.JsonArray
import com.google.gson.JsonObject

object ProtocolEndpoints {
    const val ANTHROPIC_VERSION = "2023-06-01"

    val DEFAULT_GLOBAL_PROMPT: String = """
        你是一位资深软件工程师，请根据提供的 Git 变更信息生成清晰、准确、符合 Conventional Commits 规范的中文提交信息。

        ## 输出格式要求（严格遵守）
        1. 第一行标题格式：<type>(<scope>): <简明扼要的中文摘要>
           - type 仅限：feat / fix / refactor / perf / docs / style / test / chore / build / ci
           - scope 为受影响的模块或功能短名（英文小写，如 commit、auth、grid）
           - 标题尽量控制在 50 字以内，末尾不加句号
        2. 第二行空行。
        3. 第三行起使用 "- " 无序列表列出 2~5 条具体改动要点，直述改动事实与目的，不写空话。
        4. 只输出最终 Commit Message 纯文本，严禁包裹 Markdown 代码块，不要输出任何解释或前后缀。

        ## 输出示例
        feat(commit): 增强 git diff 获取逻辑以支持新文件和删除文件

        - 添加文件变更类型识别（新增/删除/修改）
        - 针对新文件使用 git diff --cached HEAD 命令
        - 针对删除文件使用专门的 diff 命令序列
        - 改进日志输出，显示文件类型和 diff 字符数

        ## 当前分支
        {{branch}}

        ## 变更文件清单
        {{files}}

        ## 代码变更 Diff
        {{diff}}

        {{project_prompt}}
    """.trimIndent()

    fun computeChatEndpoint(protocol: ApiProtocol, rawBaseUrl: String): String {
        val base = rawBaseUrl.trim().ifEmpty { protocol.defaultBaseUrl }.trimEnd('/')
        return when (protocol) {
            ApiProtocol.ANTHROPIC_MESSAGES -> if (base.endsWith("/v1")) "$base/messages" else "$base/v1/messages"
            ApiProtocol.OPENAI_RESPONSES -> "$base/responses"
            ApiProtocol.OPENAI_COMPLETIONS -> "$base/chat/completions"
        }
    }

    fun computeModelsEndpoint(protocol: ApiProtocol, rawBaseUrl: String): String {
        val base = rawBaseUrl.trim().ifEmpty { protocol.defaultBaseUrl }.trimEnd('/')
        return when (protocol) {
            ApiProtocol.ANTHROPIC_MESSAGES -> {
                val root = if (base.endsWith("/v1")) base.removeSuffix("/v1") else base
                "$root/v1/models?limit=1000"
            }
            else -> "$base/models"
        }
    }

    fun buildChatBody(
        protocol: ApiProtocol,
        modelId: String,
        prompt: String,
        effort: ThinkingEffort,
        stream: Boolean,
        maxTokens: Int = 1024
    ): JsonObject {
        val body = JsonObject()
        body.addProperty("model", modelId)
        body.addProperty("stream", stream)

        when (protocol) {
            ApiProtocol.ANTHROPIC_MESSAGES -> {
                var effectiveMax = if (maxTokens > 0) maxTokens else 1024
                val messages = JsonArray().apply {
                    add(JsonObject().apply {
                        addProperty("role", "user")
                        addProperty("content", prompt)
                    })
                }
                body.add("messages", messages)
                val budget = effort.anthropicBudget
                if (budget != null) {
                    body.add("thinking", JsonObject().apply {
                        addProperty("type", "enabled")
                        addProperty("budget_tokens", budget)
                    })
                    if (effectiveMax < budget + 1024) effectiveMax = budget + 1024
                }
                body.addProperty("max_tokens", effectiveMax)
            }
            ApiProtocol.OPENAI_RESPONSES -> {
                body.addProperty("input", prompt)
                if (effort != ThinkingEffort.OFF) {
                    body.add("reasoning", JsonObject().apply { addProperty("effort", effort.wireValue) })
                }
            }
            ApiProtocol.OPENAI_COMPLETIONS -> {
                val messages = JsonArray().apply {
                    add(JsonObject().apply {
                        addProperty("role", "user")
                        addProperty("content", prompt)
                    })
                }
                body.add("messages", messages)
                if (effort != ThinkingEffort.OFF) {
                    body.addProperty("reasoning_effort", effort.wireValue)
                }
            }
        }
        return body
    }

    fun extractSseDelta(protocol: ApiProtocol, payload: JsonObject): String {
        return when (protocol) {
            ApiProtocol.ANTHROPIC_MESSAGES -> {
                if (payload.get("type")?.asString == "content_block_delta") {
                    val delta = payload.getAsJsonObject("delta")
                    if (delta?.get("type")?.asString == "text_delta") delta.get("text")?.asString.orEmpty() else ""
                } else ""
            }
            ApiProtocol.OPENAI_RESPONSES -> {
                if (payload.get("type")?.asString == "response.output_text.delta") {
                    payload.get("delta")?.asString.orEmpty()
                } else ""
            }
            ApiProtocol.OPENAI_COMPLETIONS -> {
                val choices = payload.getAsJsonArray("choices")
                val first = if (choices != null && choices.size() > 0) choices[0].asJsonObject else null
                first?.getAsJsonObject("delta")?.get("content")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            }
        }
    }

    fun extractNonStreamText(protocol: ApiProtocol, payload: JsonObject): String {
        return when (protocol) {
            ApiProtocol.ANTHROPIC_MESSAGES -> {
                val arr = payload.getAsJsonArray("content") ?: return ""
                buildString {
                    for (el in arr) {
                        val obj = el.asJsonObject
                        if (obj.get("type")?.asString == "text") append(obj.get("text")?.asString.orEmpty())
                    }
                }
            }
            ApiProtocol.OPENAI_RESPONSES -> {
                payload.get("output_text")?.takeIf { !it.isJsonNull }?.asString?.let { return it }
                val out = payload.getAsJsonArray("output") ?: return ""
                buildString {
                    for (el in out) {
                        val content = el.asJsonObject.getAsJsonArray("content") ?: continue
                        for (c in content) {
                            c.asJsonObject.get("text")?.takeIf { !it.isJsonNull }?.asString?.let { append(it) }
                        }
                    }
                }
            }
            ApiProtocol.OPENAI_COMPLETIONS -> {
                val choices = payload.getAsJsonArray("choices") ?: return ""
                if (choices.size() == 0) return ""
                choices[0].asJsonObject.getAsJsonObject("message")?.get("content")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            }
        }
    }

    fun cleanCommitMessage(raw: String): String {
        var s = raw.trim()
        val preambleRegex = Regex("^(?:以下是生成的\\s*Commit\\s*Message[:：]?|Here is the commit message[:：]?)\\s*\\r?\\n+", RegexOption.IGNORE_CASE)
        s = s.replaceFirst(preambleRegex, "").trim()
        val fenceRegex = Regex("^\\x60{3}[a-zA-Z0-9_-]*\\r?\\n([\\s\\S]*?)\\r?\\n\\x60{3}$")
        fenceRegex.matchEntire(s)?.let { s = it.groupValues[1].trim() }
        return s.trim()
    }

    fun composePrompt(
        globalPrompt: String,
        projectEnabled: Boolean,
        projectContent: String,
        branch: String,
        files: String,
        diff: String
    ): String {
        val projBlock = if (projectEnabled && projectContent.isNotBlank()) {
            "## 当前项目附加约束（优先级高于全局默认偏好）\n${projectContent.trim()}"
        } else ""
        var out = globalPrompt
            .replace("{{branch}}", branch)
            .replace("{{files}}", files)
            .replace("{{diff}}", diff)
        out = if (out.contains("{{project_prompt}}")) {
            out.replace("{{project_prompt}}", projBlock)
        } else if (projBlock.isNotEmpty()) {
            "${out.trim()}\n\n$projBlock"
        } else out
        return out.trim()
    }
}
