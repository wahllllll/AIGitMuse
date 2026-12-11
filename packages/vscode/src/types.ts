export type ApiProtocol = "openai-completions" | "openai-responses" | "anthropic-messages";
export type ThinkingEffort = "off" | "low" | "medium" | "high" | "xhigh" | "max";
export type ProxyType = "HTTP" | "HTTPS" | "SOCKS5" | "SOCKS5h";
export type CommitStylePresetId = "zh-detailed" | "zh-oneline" | "en-conventional" | "gitmoji" | "enterprise-ticket";

export interface ModelEntry {
  id: string;
  name: string;
  effort: ThinkingEffort;
}

export interface ProviderConfig {
  id: string;
  name: string;
  protocol: ApiProtocol;
  baseUrl: string;
  proxyId: string; // "direct" | "system" | ProxyConfig.id
  models: ModelEntry[];
  /** Only populated in runtime/export when secrets are explicitly included */
  apiKey?: string;
}

export interface ProxyConfig {
  id: string;
  name: string;
  type: ProxyType;
  host: string;
  port: number;
  username?: string;
  /** Only populated in runtime/export when secrets are explicitly included */
  password?: string;
}

export interface ProjectPromptConfig {
  enabled: boolean;
  content: string;
  learnCommitStyle?: boolean;
  commitHistoryCount?: number;
  onlyMyCommits?: boolean;
  promptSupplementalInfo?: boolean;
  preCommitCheck?: boolean;
  recentSupplementalInfos?: string[];
}

export interface GlobalConfigState {
  language?: "en" | "zh";
  activeProviderId: string;
  activeModelId: string;
  lastUsedProviderId?: string;
  lastUsedModelId?: string;
  providers: ProviderConfig[];
  globalPrompt: string;
  proxies: ProxyConfig[];
  maxDiffChars: number;
}

export interface ExportSelection {
  models: boolean;
  globalPrompt: boolean;
  proxies: boolean;
  projectPrompt: boolean;
  includeSecrets: boolean;
}

export type ImportMode = "replace" | "merge";

export interface AIGitMuseConfigExportV1 {
  schema: "aigitmuse-config";
  version: 1;
  exportedAt: string;
  sourceIde: "intellij" | "vscode";
  includesSecrets: boolean;
  sections: {
    models?: {
      activeProviderId: string;
      activeModelId: string;
      providers: ProviderConfig[];
    };
    globalPrompt?: string;
    proxies?: ProxyConfig[];
    projectPrompt?: ProjectPromptConfig;
  };
}
