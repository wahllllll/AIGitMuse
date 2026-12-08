import * as vscode from "vscode";
import type { GlobalConfigState, ProjectPromptConfig } from "../types";
import { DEFAULT_GLOBAL_PROMPT } from "../llm/protocols";
import type { ConfigStoreLike } from "./transfer";

const GLOBAL_KEY = "aigitmuse.globalState.v1";
const PROJECT_KEY = "aigitmuse.projectPrompt.v1";
const SECRET_API_PREFIX = "aigitmuse.apiKey.";
const SECRET_PROXY_PREFIX = "aigitmuse.proxyPass.";

function defaultGlobalState(): GlobalConfigState {
  return {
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
      activeProviderId: state.activeProviderId,
      activeModelId: state.activeModelId,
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
    return this.context.workspaceState.get<ProjectPromptConfig>(PROJECT_KEY) || { enabled: false, content: "" };
  }

  async saveProjectPrompt(prompt: ProjectPromptConfig): Promise<void> {
    await this.context.workspaceState.update(PROJECT_KEY, prompt);
  }
}
