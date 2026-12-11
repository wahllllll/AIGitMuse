package com.aigitmuse.llm

import com.aigitmuse.model.ApiProtocol
import com.aigitmuse.model.CommitStylePreset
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

    val PROMPT_ZH_ONELINE: String = """
        你是一位资深软件工程师，请根据提供的 Git 变更信息生成一行极其精炼、准确的中文 Conventional Commits 提交标题。

        ## 输出格式要求（严格遵守）
        1. 仅输出单行标题：<type>(<scope>): <简明扼要的中文摘要>
           - type 仅限：feat / fix / refactor / perf / docs / style / test / chore / build / ci
           - scope 为模块短名（英文小写），标题控制在 50 字以内，末尾不加句号
        2. 不要输出正文列表、不要空行、不要包裹 Markdown 代码块，只输出这一行纯文本。

        ## 当前分支
        {{branch}}

        ## 变更文件清单
        {{files}}

        ## 代码变更 Diff
        {{diff}}

        {{project_prompt}}
    """.trimIndent()

    val PROMPT_EN_CONVENTIONAL: String = """
        You are a senior software engineer. Generate a clear, accurate Conventional Commits message in English based on the Git changes below.

        ## Output Rules (Strict)
        1. First line header: <type>(<scope>): <concise imperative summary>
           - Allowed types: feat / fix / refactor / perf / docs / style / test / chore / build / ci
           - Keep the header under 72 characters with no trailing period.
        2. Second line blank.
        3. Starting on line 3, list 2-5 concise bullet points ("- ") explaining concrete changes and intent.
        4. Output plain Commit Message text ONLY — no Markdown code fences, no preamble, no explanations.

        ## Branch
        {{branch}}

        ## Changed Files
        {{files}}

        ## Diff
        {{diff}}

        {{project_prompt}}
    """.trimIndent()

    val PROMPT_GITMOJI: String = """
        你是一位资深软件工程师，请根据提供的 Git 变更信息生成带 Gitmoji 表情前缀的中文提交信息。

        ## 输出格式要求（严格遵守）
        1. 第一行标题格式：<emoji> <type>(<scope>): <简明扼要的中文摘要>
           - 常用映射：✨ feat / 🐛 fix / ♻️ refactor / ⚡ perf / 📝 docs / 💄 style / ✅ test / 🔧 chore / 🏗️ build / 👷 ci
           - 标题控制在 55 字以内，末尾不加句号
        2. 第二行空行，第三行起使用 "- " 列出 2~4 条核心改动要点。
        3. 只输出最终 Commit Message 纯文本，严禁包裹 Markdown 代码块或输出多余解释。

        ## 当前分支
        {{branch}}

        ## 变更文件清单
        {{files}}

        ## 代码变更 Diff
        {{diff}}

        {{project_prompt}}
    """.trimIndent()

    val PROMPT_ENTERPRISE_TICKET: String = """
        你是一位资深软件工程师，请根据提供的 Git 变更信息生成符合企业研发单号规范的中文提交信息。

        ## 输出格式要求（严格遵守）
        1. 第一行标题格式：<type>(<module>):[<动作>] [<单号>] <业务模块>：<简明中文摘要>
           - 动作标签对应：feat->[新增]、fix->[修复]、refactor->[重构]、perf->[优化]、docs->[文档]、chore->[维护]
           - 若用户补充信息或分支中提供了 Bug/需求单号（如 TS202609140017、JIRA-123），务必填入 [<单号>]；若未提供单号，可省略 [<单号>] 段
           - 若当前项目近期历史提交有更具体的企业前缀格式，严格优先对齐历史记录格式
        2. 第二行空行，第三行起使用 "- " 列出 2~4 条具体改动要点。
        3. 只输出最终 Commit Message 纯文本，严禁包裹 Markdown 代码块或额外解释。

        ## 当前分支
        {{branch}}

        ## 变更文件清单
        {{files}}

        ## 代码变更 Diff
        {{diff}}

        {{project_prompt}}
    """.trimIndent()

    fun templateForPreset(preset: CommitStylePreset): String = when (preset) {
        CommitStylePreset.ZH_DETAILED -> DEFAULT_GLOBAL_PROMPT
        CommitStylePreset.ZH_ONELINE -> PROMPT_ZH_ONELINE
        CommitStylePreset.EN_CONVENTIONAL -> PROMPT_EN_CONVENTIONAL
        CommitStylePreset.GITMOJI -> PROMPT_GITMOJI
        CommitStylePreset.ENTERPRISE_TICKET -> PROMPT_ENTERPRISE_TICKET
    }

    private fun styleOverrideInstruction(preset: CommitStylePreset): String = when (preset) {
        CommitStylePreset.ZH_DETAILED ->
            "本次输出风格要求【中文详版】：第一行使用 <type>(<scope>): <中文摘要>，空一行后使用 \"- \" 列出 2~5 条改动要点。"
        CommitStylePreset.ZH_ONELINE ->
            "本次输出风格要求【中文单行精简】：只输出一行 <type>(<scope>): <50字内中文摘要>，不要任何正文列表或空行。"
        CommitStylePreset.EN_CONVENTIONAL ->
            "Output Style Override [English Conventional]: Write the commit message in English (<type>(<scope>): <imperative summary>, blank line, 2-5 concise bullet points)."
        CommitStylePreset.GITMOJI ->
            "本次输出风格要求【Gitmoji 表情风】：第一行以对应 Emoji 开头（如 ✨ feat / 🐛 fix / ♻️ refactor / ⚡ perf / 📝 docs / 🔧 chore），格式为 <emoji> <type>(<scope>): <中文摘要>，空一行后列 2~4 条要点。"
        CommitStylePreset.ENTERPRISE_TICKET ->
            "本次输出风格要求【企业单号规范风】：第一行格式为 <type>(<module>):[新增/修复/优化] [<单号>] <业务模块>：<中文摘要>（有单号时务必准确带入，并对齐项目历史格式），空一行后列 2~4 条要点。"
    }

    private val LOCAL_HOST_REGEX = Regex("^https?://(localhost|127\\.0\\.0\\.1|\\[::1\\]|0\\.0\\.0\\.0)(:\\d+)?(/|$)", RegexOption.IGNORE_CASE)

    /** Returns true for localhost / loopback URLs (e.g. Ollama, LM Studio) where API Key is optional. */
    fun isLocalBaseUrl(rawBaseUrl: String): Boolean = LOCAL_HOST_REGEX.containsMatchIn(rawBaseUrl.trim())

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
        diff: String,
        recentCommits: List<String> = emptyList(),
        supplementalInfo: String = "",
        existingDraft: String = "",
        styleOverride: CommitStylePreset? = null
    ): String {
        val projBlock = if (projectEnabled && projectContent.isNotBlank()) {
            "## 当前项目附加约束（优先级高于全局默认偏好）\n${projectContent.trim()}"
        } else ""

        val cleanedCommits = recentCommits.map { it.trim() }.filter { it.isNotEmpty() }
        val historyBlock = if (cleanedCommits.isNotEmpty()) {
            val listText = cleanedCommits.mapIndexed { idx, msg -> "${idx + 1}. $msg" }.joinToString("\n")
            "## 当前项目近期提交记录（共 ${cleanedCommits.size} 条，请学习并遵循该项目提交规范）\n" +
                "请仔细分析下方该项目最近提交的语言、前缀、scope、括号标签（如 [新增]/[修复]、需求/Bug 编号位置）、标点与风格，并严格保持一致（若与全局默认模板格式不同，优先遵循本项目既有提交规范）：\n" +
                listText
        } else ""

        val cleanDraft = existingDraft.trim()
        val draftBlock = if (cleanDraft.isNotEmpty()) {
            "## 当前输入框已有草稿（请在此基础上润色与规范化）\n" +
                "以下为当前 Commit 输入框中的草稿，请保留其中有效的业务意图，结合真实代码 Diff、项目规范与最新要求进行润色重构（若草稿与实际代码 Diff 有出入，以实际代码 Diff 为准）：\n" +
                cleanDraft
        } else ""

        val cleanExtra = supplementalInfo.trim()
        val extraBlock = if (cleanExtra.isNotEmpty()) {
            "## 本次提交补充描述信息（用户提供，请务必准确融入提交信息）\n" +
                "以下为用户针对本次提交补充的关键信息（如 Bug 编码、需求单号、背景或润色要求），请结合项目提交规范准确体现在生成的 Commit Message 中：\n" +
                cleanExtra
        } else ""

        val styleBlock = if (styleOverride != null) {
            "## 本次临时风格覆盖（最高格式优先级）\n${styleOverrideInstruction(styleOverride)}"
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
        out = if (out.contains("{{recent_commits}}")) {
            out.replace("{{recent_commits}}", historyBlock)
        } else if (historyBlock.isNotEmpty()) {
            "${out.trim()}\n\n$historyBlock"
        } else out
        out = if (out.contains("{{supplemental_info}}")) {
            out.replace("{{supplemental_info}}", extraBlock)
        } else if (extraBlock.isNotEmpty()) {
            "${out.trim()}\n\n$extraBlock"
        } else out
        if (draftBlock.isNotEmpty()) {
            out = "${out.trim()}\n\n$draftBlock"
        }
        if (styleBlock.isNotEmpty()) {
            out = "${out.trim()}\n\n$styleBlock"
        }
        return out.trim()
    }
}
