import type { ApiProtocol, ThinkingEffort } from "../types";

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
    "user-agent": "AIGitMuse/0.1.3"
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
      headers: { ...headers, "x-api-key": apiKey, "anthropic-version": ANTHROPIC_VERSION },
      body
    };
  }

  if (protocol === "openai-responses") {
    const body: Record<string, unknown> = { model, input: prompt, stream };
    if (effort !== "off") body.reasoning = { effort };
    return {
      url: computeChatEndpoint(protocol, baseUrl),
      headers: { ...headers, authorization: `Bearer ${apiKey}` },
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
    headers: { ...headers, authorization: `Bearer ${apiKey}` },
    body
  };
}

export function buildDiscoveryHeaders(protocol: ApiProtocol, apiKey: string): Record<string, string> {
  if (protocol === "anthropic-messages") {
    return {
      "x-api-key": apiKey,
      "anthropic-version": ANTHROPIC_VERSION,
      "user-agent": "AIGitMuse/0.1.3"
    };
  }
  return {
    authorization: `Bearer ${apiKey}`,
    "user-agent": "AIGitMuse/0.1.3"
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
  vars: { branch: string; files: string; diff: string }
): string {
  const projBlock = projectPrompt.enabled && projectPrompt.content.trim()
    ? `## 当前项目附加约束（优先级高于全局默认偏好）\n${projectPrompt.content.trim()}`
    : "";
  let out = globalPrompt
    .replace(/\{\{branch\}\}/g, vars.branch)
    .replace(/\{\{files\}\}/g, vars.files)
    .replace(/\{\{diff\}\}/g, vars.diff);
  if (out.includes("{{project_prompt}}")) {
    out = out.replace(/\{\{project_prompt\}\}/g, projBlock);
  } else if (projBlock) {
    out = `${out.trim()}\n\n${projBlock}`;
  }
  return out.trim();
}
