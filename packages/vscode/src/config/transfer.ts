import type {
  AIGitMuseConfigExportV1,
  ExportSelection,
  GlobalConfigState,
  ImportMode,
  ProjectPromptConfig,
  ProviderConfig,
  ProxyConfig
} from "../types";

export interface ConfigStoreLike {
  getGlobalState(includeSecrets?: boolean): Promise<GlobalConfigState>;
  saveGlobalState(state: GlobalConfigState): Promise<void>;
  getProjectPrompt(): ProjectPromptConfig;
  saveProjectPrompt(prompt: ProjectPromptConfig): Promise<void>;
}

export async function buildExportPayload(
  store: ConfigStoreLike,
  selection: ExportSelection,
  sourceIde: "intellij" | "vscode" = "vscode"
): Promise<AIGitMuseConfigExportV1> {
  const globalState = await store.getGlobalState(selection.includeSecrets);
  const sections: AIGitMuseConfigExportV1["sections"] = {};

  if (selection.models) {
    sections.models = {
      activeProviderId: globalState.activeProviderId,
      activeModelId: globalState.activeModelId,
      providers: globalState.providers.map((p) => {
        const copy: ProviderConfig = {
          id: p.id,
          name: p.name,
          protocol: p.protocol,
          baseUrl: p.baseUrl,
          proxyId: p.proxyId,
          models: p.models.map((m) => ({ ...m }))
        };
        if (selection.includeSecrets && p.apiKey) copy.apiKey = p.apiKey;
        return copy;
      })
    };
  }

  if (selection.globalPrompt) {
    sections.globalPrompt = globalState.globalPrompt;
  }

  if (selection.proxies) {
    sections.proxies = globalState.proxies.map((px) => {
      const copy: ProxyConfig = {
        id: px.id,
        name: px.name,
        type: px.type,
        host: px.host,
        port: px.port,
        username: px.username
      };
      if (selection.includeSecrets && px.password) copy.password = px.password;
      return copy;
    });
  }

  if (selection.projectPrompt) {
    sections.projectPrompt = { ...store.getProjectPrompt() };
  }

  return {
    schema: "aigitmuse-config",
    version: 1,
    exportedAt: new Date().toISOString(),
    sourceIde,
    includesSecrets: selection.includeSecrets,
    sections
  };
}

export function parseImportPayload(jsonText: string): AIGitMuseConfigExportV1 {
  const parsed = JSON.parse(jsonText);
  if (!parsed || typeof parsed !== "object" || parsed.schema !== "aigitmuse-config" || parsed.version !== 1) {
    throw new Error('无效的 AIGitMuse 配置文件（需要 schema="aigitmuse-config" 且 version=1）');
  }
  if (!parsed.sections || typeof parsed.sections !== "object") {
    throw new Error("配置文件缺少 sections 字段");
  }
  return parsed as AIGitMuseConfigExportV1;
}

export async function applyImportPayload(
  store: ConfigStoreLike,
  payload: AIGitMuseConfigExportV1,
  selection: Omit<ExportSelection, "includeSecrets">,
  mode: ImportMode = "merge"
): Promise<{ importedSections: string[] }> {
  const current = await store.getGlobalState(true);
  const importedSections: string[] = [];

  if (selection.proxies && Array.isArray(payload.sections.proxies)) {
    if (mode === "replace") {
      current.proxies = payload.sections.proxies.map((p) => ({ ...p }));
    } else {
      const byId = new Map(current.proxies.map((p) => [p.id, p]));
      for (const incoming of payload.sections.proxies) {
        const existing = byId.get(incoming.id);
        byId.set(incoming.id, { ...incoming, password: incoming.password ?? existing?.password });
      }
      current.proxies = Array.from(byId.values());
    }
    importedSections.push("代理配置");
  }

  if (selection.models && payload.sections.models) {
    const incomingModels = payload.sections.models;
    if (mode === "replace") {
      current.providers = (incomingModels.providers || []).map((p) => ({
        ...p,
        models: (p.models || []).map((m) => ({ ...m }))
      }));
    } else {
      const byId = new Map(current.providers.map((p) => [p.id, p]));
      for (const incoming of incomingModels.providers || []) {
        const existing = byId.get(incoming.id);
        byId.set(incoming.id, {
          ...incoming,
          models: (incoming.models || []).map((m) => ({ ...m })),
          apiKey: incoming.apiKey ?? existing?.apiKey
        });
      }
      current.providers = Array.from(byId.values());
    }
    if (incomingModels.activeProviderId) current.activeProviderId = incomingModels.activeProviderId;
    if (incomingModels.activeModelId) current.activeModelId = incomingModels.activeModelId;
    importedSections.push("模型配置");
  }

  if (selection.globalPrompt && typeof payload.sections.globalPrompt === "string") {
    current.globalPrompt = payload.sections.globalPrompt;
    importedSections.push("全局提示词");
  }

  await store.saveGlobalState(current);

  if (selection.projectPrompt && payload.sections.projectPrompt) {
    const incoming = payload.sections.projectPrompt;
    const prev = store.getProjectPrompt();
    await store.saveProjectPrompt({
      enabled: Boolean(incoming.enabled),
      content: String(incoming.content ?? ""),
      learnCommitStyle: typeof incoming.learnCommitStyle === "boolean" ? incoming.learnCommitStyle : (prev.learnCommitStyle ?? true),
      commitHistoryCount: typeof incoming.commitHistoryCount === "number" && incoming.commitHistoryCount >= 1
        ? Math.min(50, Math.floor(incoming.commitHistoryCount))
        : (prev.commitHistoryCount ?? 10),
      onlyMyCommits: typeof incoming.onlyMyCommits === "boolean" ? incoming.onlyMyCommits : Boolean(prev.onlyMyCommits),
      promptSupplementalInfo: typeof incoming.promptSupplementalInfo === "boolean" ? incoming.promptSupplementalInfo : Boolean(prev.promptSupplementalInfo),
      preCommitCheck: typeof incoming.preCommitCheck === "boolean" ? incoming.preCommitCheck : (prev.preCommitCheck ?? true),
      recentSupplementalInfos: prev.recentSupplementalInfos || []
    });
    importedSections.push("当前项目提示词");
  }

  return { importedSections };
}
