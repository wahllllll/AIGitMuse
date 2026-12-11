import type { ApiProtocol, CommitStylePresetId, ThinkingEffort } from "../types";

export const ANTHROPIC_VERSION = "2023-06-01";

export const DEFAULT_GLOBAL_PROMPT = `你是一位资深软件工程师，请根据提供的 Git 变更信息生成清晰、准确、符合 Conventional Commits 规范的中文提交信息。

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

{{project_prompt}}`;

export const PROMPT_STYLE_PRESETS: Array<{ id: CommitStylePresetId; label: string; template: string; overrideRule: string }> = [
  {
    id: "zh-detailed",
    label: "中文详版（默认）",
    template: DEFAULT_GLOBAL_PROMPT,
    overrideRule: "本次输出风格要求【中文详版】：第一行使用 <type>(<scope>): <中文摘要>，空一行后使用 \"- \" 列出 2~5 条改动要点。"
  },
  {
    id: "zh-oneline",
    label: "中文单行精简",
    template: `你是一位资深软件工程师，请根据提供的 Git 变更信息生成一行极其精炼、准确的中文 Conventional Commits 提交标题。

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

{{project_prompt}}`,
    overrideRule: "本次输出风格要求【中文单行精简】：只输出一行 <type>(<scope>): <50字内中文摘要>，不要任何正文列表或空行。"
  },
  {
    id: "en-conventional",
    label: "英文规范版 (English Conventional)",
    template: `You are a senior software engineer. Generate a clear, accurate Conventional Commits message in English based on the Git changes below.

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

{{project_prompt}}`,
    overrideRule: "Output Style Override [English Conventional]: Write the commit message in English (<type>(<scope>): <imperative summary>, blank line, 2-5 concise bullet points)."
  },
  {
    id: "gitmoji",
    label: "Gitmoji 表情风",
    template: `你是一位资深软件工程师，请根据提供的 Git 变更信息生成带 Gitmoji 表情前缀的中文提交信息。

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

{{project_prompt}}`,
    overrideRule: "本次输出风格要求【Gitmoji 表情风】：第一行以对应 Emoji 开头（如 ✨ feat / 🐛 fix / ♻️ refactor / ⚡ perf / 📝 docs / 🔧 chore），格式为 <emoji> <type>(<scope>): <中文摘要>，空一行后列 2~4 条要点。"
  },
  {
    id: "enterprise-ticket",
    label: "企业单号规范风",
    template: `你是一位资深软件工程师，请根据提供的 Git 变更信息生成符合企业研发单号规范的中文提交信息。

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

{{project_prompt}}`,
    overrideRule: "本次输出风格要求【企业单号规范风】：第一行格式为 <type>(<module>):[新增/修复/优化] [<单号>] <业务模块>：<中文摘要>（有单号时务必准确带入，并对齐项目历史格式），空一行后列 2~4 条要点。"
  }
];

export const PROVIDER_PRESETS: Array<{
  id: string;
  enLabel: string;
  zhLabel: string;
  name: string;
  protocol: ApiProtocol;
  baseUrl: string;
  starterModelId: string;
  starterModelName: string;
  localNoKey?: boolean;
}> = [
  { id: "openai", enLabel: "OpenAI", zhLabel: "OpenAI 官方", name: "OpenAI", protocol: "openai-completions", baseUrl: "https://api.openai.com/v1", starterModelId: "gpt-4o-mini", starterModelName: "GPT-4o mini" },
  { id: "anthropic", enLabel: "Anthropic (Claude)", zhLabel: "Anthropic (Claude)", name: "Anthropic", protocol: "anthropic-messages", baseUrl: "https://api.anthropic.com", starterModelId: "claude-sonnet-4-5", starterModelName: "Claude Sonnet 4.5" },
  { id: "deepseek", enLabel: "DeepSeek", zhLabel: "DeepSeek 深度求索", name: "DeepSeek", protocol: "openai-completions", baseUrl: "https://api.deepseek.com/v1", starterModelId: "deepseek-chat", starterModelName: "DeepSeek Chat" },
  { id: "siliconflow", enLabel: "SiliconFlow", zhLabel: "硅基流动 (SiliconFlow)", name: "SiliconFlow", protocol: "openai-completions", baseUrl: "https://api.siliconflow.cn/v1", starterModelId: "Qwen/Qwen2.5-Coder-32B-Instruct", starterModelName: "Qwen2.5-Coder-32B" },
  { id: "qwen", enLabel: "Qwen (DashScope)", zhLabel: "通义千问 (DashScope)", name: "Qwen DashScope", protocol: "openai-completions", baseUrl: "https://dashscope.aliyuncs.com/compatible-mode/v1", starterModelId: "qwen-plus", starterModelName: "Qwen Plus" },
  { id: "zhipu", enLabel: "Zhipu GLM", zhLabel: "智谱 GLM", name: "Zhipu GLM", protocol: "openai-completions", baseUrl: "https://open.bigmodel.cn/api/paas/v4", starterModelId: "glm-4-flash", starterModelName: "GLM-4-Flash" },
  { id: "ollama", enLabel: "Ollama (Local · No Key)", zhLabel: "Ollama（本地免 Key）", name: "Ollama Local", protocol: "openai-completions", baseUrl: "http://127.0.0.1:11434/v1", starterModelId: "qwen2.5-coder:7b", starterModelName: "Qwen2.5-Coder 7B", localNoKey: true },
  { id: "lmstudio", enLabel: "LM Studio (Local · No Key)", zhLabel: "LM Studio（本地免 Key）", name: "LM Studio", protocol: "openai-completions", baseUrl: "http://127.0.0.1:1234/v1", starterModelId: "local-model", starterModelName: "Local Model", localNoKey: true }
];

export function isLocalBaseUrl(url: string): boolean {
  try {
    const h = new URL((url || "").trim()).hostname.toLowerCase();
    return h === "localhost" || h === "127.0.0.1" || h === "::1" || h === "[::1]" || h === "0.0.0.0";
  } catch {
    return false;
  }
}

export const PROTOCOL_META: Record<ApiProtocol, { label: string; placeholder: string; defaultBaseUrl: string }> = {
  "openai-completions": {
    label: "OpenAI Chat Completions",
    placeholder: "https://api.openai.com/v1（兼容 DeepSeek / OneAPI / Ollama）",
    defaultBaseUrl: "https://api.openai.com/v1"
  },
  "openai-responses": {
    label: "OpenAI Responses",
    placeholder: "https://api.openai.com/v1（新版 Responses 需含 /v1）",
    defaultBaseUrl: "https://api.openai.com/v1"
  },
  "anthropic-messages": {
    label: "Anthropic Messages",
    placeholder: "https://api.anthropic.com（或含 /v1，自动规范）",
    defaultBaseUrl: "https://api.anthropic.com"
  }
};

const ANTHROPIC_BUDGET: Record<Exclude<ThinkingEffort, "off">, number> = {
  low: 1024,
  medium: 4096,
  high: 8192,
  xhigh: 16384,
  max: 32768
};

function stripTrailingSlashes(url: string): string {
  return url.trim().replace(/\/+$/, "");
}

export function computeChatEndpoint(protocol: ApiProtocol, baseUrl: string): string {
  const base = stripTrailingSlashes(baseUrl || PROTOCOL_META[protocol].defaultBaseUrl);
  if (protocol === "anthropic-messages") {
    return base.endsWith("/v1") ? `${base}/messages` : `${base}/v1/messages`;
  }
  if (protocol === "openai-responses") {
    return `${base}/responses`;
  }
  return `${base}/chat/completions`;
}

export function computeModelsEndpoint(protocol: ApiProtocol, baseUrl: string): string {
  const base = stripTrailingSlashes(baseUrl || PROTOCOL_META[protocol].defaultBaseUrl);
  if (protocol === "anthropic-messages") {
    const clean = base.endsWith("/v1") ? base.slice(0, -3) : base;
    return `${clean}/v1/models?limit=1000`;
  }
  return `${base}/models`;
}

export function buildChatRequest(params: {
  protocol: ApiProtocol;
  baseUrl: string;
  apiKey: string;
  model: string;
  prompt: string;
  effort: ThinkingEffort;
  stream: boolean;
  maxTokens?: number;
}): { url: string; headers: Record<string, string>; body: Record<string, unknown> } {
  const { protocol, baseUrl, apiKey, model, prompt, effort, stream } = params;
  const headers: Record<string, string> = {
    "content-type": "application/json",
    accept: stream ? "text/event-stream" : "application/json",
    "user-agent": "AIGitMuse/0.1.5"
  };

  if (protocol === "anthropic-messages") {
    let maxTokens = params.maxTokens && params.maxTokens > 0 ? params.maxTokens : 1024;
    const body: Record<string, unknown> = {
      model,
      max_tokens: maxTokens,
      messages: [{ role: "user", content: prompt }],
      stream
    };
    if (effort !== "off") {
      const budget = ANTHROPIC_BUDGET[effort];
      body.thinking = { type: "enabled", budget_tokens: budget };
      body.max_tokens = Math.max(maxTokens, budget + 1024);
    }
    return {
      url: computeChatEndpoint(protocol, baseUrl),
      headers: { ...headers, ...(apiKey.trim() ? { "x-api-key": apiKey.trim() } : {}), "anthropic-version": ANTHROPIC_VERSION },
      body
    };
  }

  if (protocol === "openai-responses") {
    const body: Record<string, unknown> = { model, input: prompt, stream };
    if (effort !== "off") body.reasoning = { effort };
    return {
      url: computeChatEndpoint(protocol, baseUrl),
      headers: { ...headers, ...(apiKey.trim() ? { authorization: `Bearer ${apiKey.trim()}` } : {}) },
      body
    };
  }

  const body: Record<string, unknown> = {
    model,
    messages: [{ role: "user", content: prompt }],
    stream
  };
  if (effort !== "off") body.reasoning_effort = effort;
  return {
    url: computeChatEndpoint(protocol, baseUrl),
    headers: { ...headers, ...(apiKey.trim() ? { authorization: `Bearer ${apiKey.trim()}` } : {}) },
    body
  };
}

export function buildDiscoveryHeaders(protocol: ApiProtocol, apiKey: string): Record<string, string> {
  const key = (apiKey || "").trim();
  if (protocol === "anthropic-messages") {
    return {
      ...(key ? { "x-api-key": key } : {}),
      "anthropic-version": ANTHROPIC_VERSION,
      "user-agent": "AIGitMuse/0.1.5"
    };
  }
  return {
    ...(key ? { authorization: `Bearer ${key}` } : {}),
    "user-agent": "AIGitMuse/0.1.5"
  };
}

export function extractSseDelta(protocol: ApiProtocol, payload: any): string {
  if (!payload || typeof payload !== "object") return "";
  if (protocol === "anthropic-messages") {
    if (payload.type === "content_block_delta" && payload.delta?.type === "text_delta") {
      return typeof payload.delta.text === "string" ? payload.delta.text : "";
    }
    return "";
  }
  if (protocol === "openai-responses") {
    if (payload.type === "response.output_text.delta" && typeof payload.delta === "string") {
      return payload.delta;
    }
    return "";
  }
  const delta = payload.choices?.[0]?.delta?.content;
  return typeof delta === "string" ? delta : "";
}

export function extractNonStreamText(protocol: ApiProtocol, payload: any): string {
  if (!payload || typeof payload !== "object") return "";
  if (protocol === "anthropic-messages") {
    const blocks = Array.isArray(payload.content) ? payload.content : [];
    return blocks.filter((b: any) => b?.type === "text" && typeof b.text === "string").map((b: any) => b.text).join("");
  }
  if (protocol === "openai-responses") {
    if (typeof payload.output_text === "string") return payload.output_text;
    const output = Array.isArray(payload.output) ? payload.output : [];
    const parts: string[] = [];
    for (const item of output) {
      for (const c of Array.isArray(item?.content) ? item.content : []) {
        if (typeof c?.text === "string") parts.push(c.text);
      }
    }
    return parts.join("");
  }
  return typeof payload.choices?.[0]?.message?.content === "string" ? payload.choices[0].message.content : "";
}

export function cleanCommitMessage(raw: string): string {
  let s = raw.trim();
  s = s.replace(/^(?:以下是生成的\s*Commit\s*Message[:：]?|Here is the commit message[:：]?)\s*\r?\n+/i, "").trim();
  const fence = s.match(/^\x60{3}[a-zA-Z0-9_-]*\r?\n([\s\S]*?)\r?\n\x60{3}$/);
  if (fence) s = fence[1].trim();
  return s.trim();
}

export function composePrompt(
  globalPrompt: string,
  projectPrompt: { enabled: boolean; content: string },
  vars: {
    branch: string;
    files: string;
    diff: string;
    recentCommits?: string[];
    supplementalInfo?: string;
    existingDraft?: string;
    styleOverride?: CommitStylePresetId | null;
  }
): string {
  const projBlock = projectPrompt.enabled && projectPrompt.content.trim()
    ? `## 当前项目附加约束（优先级高于全局默认偏好）\n${projectPrompt.content.trim()}`
    : "";
  const cleanedCommits = (vars.recentCommits || []).map((c) => c.trim()).filter(Boolean);
  const historyBlock = cleanedCommits.length > 0
    ? `## 当前项目近期提交记录（共 ${cleanedCommits.length} 条，请学习并遵循该项目提交规范）\n请仔细分析下方该项目最近提交的语言、前缀、scope、括号标签（如 [新增]/[修复]、需求/Bug 编号位置）、标点与风格，并严格保持一致（若与全局默认模板格式不同，优先遵循本项目既有提交规范）：\n${cleanedCommits.map((msg, i) => `${i + 1}. ${msg}`).join("\n")}`
    : "";
  const cleanDraft = (vars.existingDraft || "").trim();
  const draftBlock = cleanDraft
    ? `## 当前输入框已有草稿（请在此基础上润色与规范化）\n以下为当前 Commit 输入框中的草稿，请保留其中有效的业务意图，结合真实代码 Diff、项目规范与最新要求进行润色重构（若草稿与实际代码 Diff 有出入，以实际代码 Diff 为准）：\n${cleanDraft}`
    : "";
  const cleanExtra = (vars.supplementalInfo || "").trim();
  const extraBlock = cleanExtra
    ? `## 本次提交补充描述信息（用户提供，请务必准确融入提交信息）\n以下为用户针对本次提交补充的关键信息（如 Bug 编码、需求单号、背景或润色要求），请结合项目提交规范准确体现在生成的 Commit Message 中：\n${cleanExtra}`
    : "";
  const preset = vars.styleOverride ? PROMPT_STYLE_PRESETS.find((p) => p.id === vars.styleOverride) : undefined;
  const styleBlock = preset ? `## 本次临时风格覆盖（最高格式优先级）\n${preset.overrideRule}` : "";

  let out = globalPrompt
    .replace(/\{\{branch\}\}/g, vars.branch)
    .replace(/\{\{files\}\}/g, vars.files)
    .replace(/\{\{diff\}\}/g, vars.diff);
  if (out.includes("{{project_prompt}}")) {
    out = out.replace(/\{\{project_prompt\}\}/g, projBlock);
  } else if (projBlock) {
    out = `${out.trim()}\n\n${projBlock}`;
  }
  if (out.includes("{{recent_commits}}")) {
    out = out.replace(/\{\{recent_commits\}\}/g, historyBlock);
  } else if (historyBlock) {
    out = `${out.trim()}\n\n${historyBlock}`;
  }
  if (out.includes("{{supplemental_info}}")) {
    out = out.replace(/\{\{supplemental_info\}\}/g, extraBlock);
  } else if (extraBlock) {
    out = `${out.trim()}\n\n${extraBlock}`;
  }
  if (draftBlock) out = `${out.trim()}\n\n${draftBlock}`;
  if (styleBlock) out = `${out.trim()}\n\n${styleBlock}`;
  return out.trim();
}
