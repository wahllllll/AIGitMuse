import * as vscode from "vscode";
import type { GlobalConfigState, ProjectPromptConfig } from "../types";
import { DEFAULT_GLOBAL_PROMPT } from "../llm/protocols";
import type { ConfigStoreLike } from "./transfer";

const GLOBAL_KEY = "aigitmuse.globalState.v1";
const PROJECT_KEY = "aigitmuse.projectPrompt.v1";
const SECRET_API_PREFIX = "aigitmuse.apiKey.";
const SECRET_PROXY_PREFIX = "aigitmuse.proxyPass.";

function defaultUiLanguage(): "en" | "zh" {
  return vscode.env.language?.toLowerCase().startsWith("zh") ? "zh" : "en";
}

function defaultGlobalState(): GlobalConfigState {
  return {
    language: defaultUiLanguage(),
    activeProviderId: "prov-openai",
    activeModelId: "gpt-4o-mini",
    providers: [
      {
        id: "prov-openai",
        name: "OpenAI / 兼容站点",
        protocol: "openai-completions",
        baseUrl: "https://api.openai.com/v1",
        proxyId: "direct",
        models: [{ id: "gpt-4o-mini", name: "GPT-4o mini", effort: "off" }]
      }
    ],
    globalPrompt: DEFAULT_GLOBAL_PROMPT,
    proxies: [
      { id: "px-clash", name: "本地 Clash", type: "HTTP", host: "127.0.0.1", port: 7890, username: "" }
    ],
    maxDiffChars: 24000
  };
}

export class VsCodeConfigStore implements ConfigStoreLike {
  constructor(private readonly context: vscode.ExtensionContext) {}

  async getGlobalState(includeSecrets = true): Promise<GlobalConfigState> {
    const stored = this.context.globalState.get<GlobalConfigState>(GLOBAL_KEY);
    const state: GlobalConfigState = stored ? JSON.parse(JSON.stringify(stored)) : defaultGlobalState();
    if (state.language !== "en" && state.language !== "zh") state.language = defaultUiLanguage();
    if (includeSecrets) {
      for (const p of state.providers) {
        p.apiKey = (await this.context.secrets.get(SECRET_API_PREFIX + p.id)) || "";
      }
      for (const px of state.proxies) {
        px.password = (await this.context.secrets.get(SECRET_PROXY_PREFIX + px.id)) || "";
      }
    }
    return state;
  }

  async saveGlobalState(state: GlobalConfigState): Promise<void> {
    const clean: GlobalConfigState = {
      language: state.language === "en" || state.language === "zh" ? state.language : defaultUiLanguage(),
      activeProviderId: state.activeProviderId,
      activeModelId: state.activeModelId,
      lastUsedProviderId: state.lastUsedProviderId || "",
      lastUsedModelId: state.lastUsedModelId || "",
      globalPrompt: state.globalPrompt,
      maxDiffChars: state.maxDiffChars || 24000,
      providers: [],
      proxies: []
    };
    for (const p of state.providers) {
      if (typeof p.apiKey === "string") {
        if (p.apiKey) await this.context.secrets.store(SECRET_API_PREFIX + p.id, p.apiKey);
        else await this.context.secrets.delete(SECRET_API_PREFIX + p.id);
      }
      const { apiKey: _ignore, ...rest } = p;
      clean.providers.push(rest);
    }
    for (const px of state.proxies) {
      if (typeof px.password === "string") {
        if (px.password) await this.context.secrets.store(SECRET_PROXY_PREFIX + px.id, px.password);
        else await this.context.secrets.delete(SECRET_PROXY_PREFIX + px.id);
      }
      const { password: _ignore, ...rest } = px;
      clean.proxies.push(rest);
    }
    await this.context.globalState.update(GLOBAL_KEY, clean);
  }

  getProjectPrompt(): ProjectPromptConfig {
    const raw = this.context.workspaceState.get<ProjectPromptConfig>(PROJECT_KEY);
    const history = Array.isArray(raw?.recentSupplementalInfos)
      ? raw.recentSupplementalInfos.map((x) => String(x || "").trim()).filter(Boolean).slice(0, 5)
      : [];
    return {
      enabled: Boolean(raw?.enabled),
      content: String(raw?.content ?? ""),
      learnCommitStyle: typeof raw?.learnCommitStyle === "boolean" ? raw.learnCommitStyle : true,
      commitHistoryCount: typeof raw?.commitHistoryCount === "number" && raw.commitHistoryCount >= 1
        ? Math.min(50, Math.floor(raw.commitHistoryCount))
        : 10,
      onlyMyCommits: Boolean(raw?.onlyMyCommits),
      promptSupplementalInfo: Boolean(raw?.promptSupplementalInfo),
      preCommitCheck: typeof raw?.preCommitCheck === "boolean" ? raw.preCommitCheck : true,
      recentSupplementalInfos: history
    };
  }

  async saveProjectPrompt(prompt: ProjectPromptConfig): Promise<void> {
    const prev = this.getProjectPrompt();
    const history = Array.isArray(prompt.recentSupplementalInfos)
      ? prompt.recentSupplementalInfos.map((x) => String(x || "").trim()).filter(Boolean).slice(0, 5)
      : (prev.recentSupplementalInfos || []);
    await this.context.workspaceState.update(PROJECT_KEY, {
      enabled: Boolean(prompt.enabled),
      content: String(prompt.content ?? ""),
      learnCommitStyle: typeof prompt.learnCommitStyle === "boolean" ? prompt.learnCommitStyle : true,
      commitHistoryCount: typeof prompt.commitHistoryCount === "number" && prompt.commitHistoryCount >= 1
        ? Math.min(50, Math.floor(prompt.commitHistoryCount))
        : 10,
      onlyMyCommits: Boolean(prompt.onlyMyCommits),
      promptSupplementalInfo: Boolean(prompt.promptSupplementalInfo),
      preCommitCheck: typeof prompt.preCommitCheck === "boolean" ? prompt.preCommitCheck : true,
      recentSupplementalInfos: history
    });
  }

  async recordSupplementalInfo(text: string): Promise<void> {
    const clean = text.trim();
    if (!clean) return;
    const prev = this.getProjectPrompt();
    const next = [clean, ...(prev.recentSupplementalInfos || []).filter((x) => x !== clean)].slice(0, 5);
    await this.saveProjectPrompt({ ...prev, recentSupplementalInfos: next });
  }
}
