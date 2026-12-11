import * as vscode from "vscode";
import { VsCodeConfigStore } from "./config/store";
import { applyImportPayload, buildExportPayload, parseImportPayload } from "./config/transfer";
import { collectGitDiff, collectRecentCommitMessages, scanPreCommitRisks } from "./git/diffCollector";
import { streamCommitGeneration } from "./llm/client";
import { composePrompt, PROMPT_STYLE_PRESETS } from "./llm/protocols";
import type { CommitStylePresetId } from "./types";
import { SettingsPanel } from "./ui/settingsPanel";

let activeAbort: AbortController | null = null;

function getGitRepository(): any | null {
  const gitExt = vscode.extensions.getExtension("vscode.git");
  const api = gitExt?.isActive ? gitExt.exports?.getAPI(1) : null;
  return api?.repositories?.[0] ?? null;
}

/** Shows a quick input/history picker: type anything (or leave blank) and press Enter, or select one of the last 5 entries. */
async function askSupplementalInfo(recentHistory: string[], title: string): Promise<string | undefined> {
  if (recentHistory.length === 0) {
    return vscode.window.showInputBox({
      title,
      prompt: "可选：输入本次提交的补充信息（如 Bug 编码、需求单号、背景或润色要求）。非必填，留空按 Enter 直接生成。",
      placeHolder: "例如：TS202609140017 修复导出空指针问题（可留空）",
      ignoreFocusOut: true
    });
  }

  return new Promise<string | undefined>((resolve) => {
    const qp = vscode.window.createQuickPick<vscode.QuickPickItem & { rawValue?: string }>();
    qp.title = title;
    qp.placeholder = "直接输入补充信息（或留空按 Enter 直接生成），也可方向键选择最近 5 条历史";
    qp.ignoreFocusOut = true;

    const rebuild = (val: string) => {
      const trimmed = val.trim();
      const topItem: vscode.QuickPickItem & { rawValue?: string } = trimmed
        ? { label: `$(edit) 使用当前输入：${trimmed}`, description: "回车确认", rawValue: trimmed, alwaysShow: true }
        : { label: "$(sparkle) 留空直接生成", description: "不附加补充信息", rawValue: "", alwaysShow: true };
      const histItems = recentHistory.map((h, i) => ({
        label: `$(history) ${h}`,
        description: `最近第 ${i + 1} 条`,
        rawValue: h
      }));
      qp.items = [topItem, ...histItems];
      qp.activeItems = [topItem];
    };

    let resolved = false;
    rebuild("");
    qp.onDidChangeValue((val) => rebuild(val));
    qp.onDidAccept(() => {
      if (resolved) return;
      resolved = true;
      const chosen = qp.selectedItems[0] || qp.activeItems[0];
      const val = chosen && typeof chosen.rawValue === "string" ? chosen.rawValue : qp.value.trim();
      qp.hide();
      resolve(val);
    });
    qp.onDidHide(() => {
      if (!resolved) {
        resolved = true;
        resolve(undefined);
      }
      qp.dispose();
    });
    qp.show();
  });
}

async function runGenerateFlow(context: vscode.ExtensionContext, store: VsCodeConfigStore, polishMode: boolean): Promise<void> {
  if (activeAbort) {
    activeAbort.abort();
    activeAbort = null;
    vscode.window.showInformationMessage("AIGitMuse：已取消本次生成");
    return;
  }
  const repo = getGitRepository();
  const repoRoot = repo?.rootUri?.fsPath || vscode.workspace.workspaceFolders?.[0]?.uri.fsPath;
  if (!repoRoot) { vscode.window.showWarningMessage("AIGitMuse：未检测到 Git 仓库"); return; }

  const globalState = await store.getGlobalState(true);
  const projectPrompt = store.getProjectPrompt();

  let provider = globalState.activeProviderId
    ? globalState.providers.find((p) => p.id === globalState.activeProviderId)
    : undefined;
  let model = provider && globalState.activeModelId
    ? provider.models.find((m) => m.id === globalState.activeModelId)
    : undefined;

  if (!provider || !model) {
    const allPairs = globalState.providers.flatMap((p) => p.models.map((m) => ({ provider: p, model: m })));
    if (allPairs.length === 0) {
      const pick = await vscode.window.showWarningMessage("AIGitMuse：请先配置模型与 API Key", "打开设置");
      if (pick === "打开设置") SettingsPanel.open(context, store);
      return;
    }
    const lastPid = globalState.lastUsedProviderId || "";
    const lastMid = globalState.lastUsedModelId || "";
    const ordered = [...allPairs].sort((a, b) => {
      const aRec = Number(a.provider.id === lastPid && a.model.id === lastMid);
      const bRec = Number(b.provider.id === lastPid && b.model.id === lastMid);
      if (bRec !== aRec) return bRec - aRec;
      const aDefP = Number(Boolean(globalState.activeProviderId) && a.provider.id === globalState.activeProviderId);
      const bDefP = Number(Boolean(globalState.activeProviderId) && b.provider.id === globalState.activeProviderId);
      return bDefP - aDefP;
    });
    const picked = await vscode.window.showQuickPick(
      ordered.map((pair) => {
        const isRec = pair.provider.id === lastPid && pair.model.id === lastMid && Boolean(lastMid);
        return {
          label: `[${pair.provider.name}] ${pair.model.name || pair.model.id}`,
          description: isRec ? `${pair.model.id} · 上次使用` : pair.model.id,
          pair
        };
      }),
      { title: "AIGitMuse：选择本次生成使用的站点与模型（支持直接输入搜索）" }
    );
    if (!picked) return;
    // Record MRU for sorting ONLY — never overwrite activeProviderId / activeModelId!
    provider = picked.pair.provider;
    model = picked.pair.model;
    globalState.lastUsedProviderId = provider.id;
    globalState.lastUsedModelId = model.id;
    await store.saveGlobalState(globalState);
  }

  const diff = await collectGitDiff(repoRoot, globalState.maxDiffChars);
  if (!diff) { vscode.window.showWarningMessage("AIGitMuse：当前未检测到已暂存或已修改的 Git 文件"); return; }

  const existingDraft = String(repo?.inputBox?.value || "").trim();
  let styleOverride: CommitStylePresetId | null = null;
  let supplementalInfo = "";
  let draftToPolish = "";

  if (polishMode) {
    const stylePick = await vscode.window.showQuickPick(
      [
        { label: "跟随当前配置（默认）", description: "使用设置中的全局/项目提示词", id: null as CommitStylePresetId | null },
        ...PROMPT_STYLE_PRESETS.map((p) => ({ label: p.label, description: p.id, id: p.id as CommitStylePresetId | null }))
      ],
      { title: existingDraft ? "AIGitMuse 润色：选择输出风格（将基于当前输入框草稿润色）" : "AIGitMuse：选择本次临时输出风格" }
    );
    if (!stylePick) return;
    styleOverride = stylePick.id;
    draftToPolish = existingDraft;
    const input = await askSupplementalInfo(projectPrompt.recentSupplementalInfos || [], "AIGitMuse — 润色补充信息（可选）");
    if (input === undefined) return;
    supplementalInfo = input.trim();
  } else if (projectPrompt.promptSupplementalInfo) {
    const input = await askSupplementalInfo(projectPrompt.recentSupplementalInfos || [], "AIGitMuse — 补充信息（可选）");
    if (input === undefined) return;
    supplementalInfo = input.trim();
  }

  if (supplementalInfo) {
    await store.recordSupplementalInfo(supplementalInfo);
  }

  // Non-blocking lightweight pre-commit risk heads-up
  if (projectPrompt.preCommitCheck !== false) {
    const risks = scanPreCommitRisks(diff.fileSummary, diff.diffText);
    if (risks.length > 0) {
      void vscode.window.showWarningMessage(`AIGitMuse 提交前预检提醒：检测到 ${risks.join("、")}，请在提交前确认。`);
    }
  }

  const recentCommits = projectPrompt.learnCommitStyle !== false
    ? await collectRecentCommitMessages(repoRoot, projectPrompt.commitHistoryCount ?? 10, Boolean(projectPrompt.onlyMyCommits))
    : [];

  const prompt = composePrompt(globalState.globalPrompt, projectPrompt, {
    branch: diff.branch,
    files: diff.fileSummary,
    diff: diff.diffText,
    recentCommits,
    supplementalInfo,
    existingDraft: draftToPolish,
    styleOverride
  });
  const controller = new AbortController();
  activeAbort = controller;

  await vscode.window.withProgress(
    { location: vscode.ProgressLocation.SourceControl, title: `AIGitMuse 正在使用 ${model.name} 生成 Commit...`, cancellable: true },
    async (_progress, token) => {
      token.onCancellationRequested(() => controller.abort());
      const startMs = Date.now();
      try {
        await streamCommitGeneration({
          provider: provider!,
          modelId: model!.id,
          effort: model!.effort,
          prompt,
          proxies: globalState.proxies,
          signal: controller.signal,
          onUpdate: (text) => { if (repo?.inputBox) repo.inputBox.value = text; }
        });
        if (!controller.signal.aborted) {
          const sec = ((Date.now() - startMs) / 1000).toFixed(1);
          const totalFiles = diff.counts.added + diff.counts.modified + diff.counts.deleted + diff.counts.renamed;
          const mLabel = model!.name || model!.id;
          vscode.window.setStatusBarMessage(`$(sparkle) AIGitMuse: ${mLabel} · ${sec}s · ${totalFiles} files`, 8000);
        }
      } catch (err: any) {
        if (!controller.signal.aborted) vscode.window.showErrorMessage(`AIGitMuse 生成失败：${err?.message || err}`);
      } finally {
        if (activeAbort === controller) activeAbort = null;
      }
    }
  );
}

export function activate(context: vscode.ExtensionContext): void {
  const store = new VsCodeConfigStore(context);

  context.subscriptions.push(
    vscode.commands.registerCommand("aigitmuse.openSettings", () => SettingsPanel.open(context, store)),
    vscode.commands.registerCommand("aigitmuse.generateCommit", () => runGenerateFlow(context, store, false)),
    vscode.commands.registerCommand("aigitmuse.polishCommit", () => runGenerateFlow(context, store, true)),

    vscode.commands.registerCommand("aigitmuse.exportConfig", async () => {
      const picks = await vscode.window.showQuickPick(
        [
          { label: "模型配置", key: "models", picked: true },
          { label: "全局提示词", key: "globalPrompt", picked: true },
          { label: "代理配置", key: "proxies", picked: true },
          { label: "当前项目提示词", key: "projectPrompt", picked: false },
          { label: "包含 API Key 与代理密码（用于换机迁移）", key: "includeSecrets", picked: true }
        ],
        { canPickMany: true, title: "AIGitMuse：选择要导出的配置项（JSON）" }
      );
      if (!picks || !picks.length) return;
      const set = new Set(picks.map((p) => p.key));
      const payload = await buildExportPayload(store, {
        models: set.has("models"), globalPrompt: set.has("globalPrompt"), proxies: set.has("proxies"),
        projectPrompt: set.has("projectPrompt"), includeSecrets: set.has("includeSecrets")
      }, "vscode");
      const uri = await vscode.window.showSaveDialog({ defaultUri: vscode.Uri.file("aigitmuse-config.json"), filters: { JSON: ["json"] } });
      if (uri) {
        await vscode.workspace.fs.writeFile(uri, Buffer.from(JSON.stringify(payload, null, 2), "utf8"));
        vscode.window.showInformationMessage(`已导出配置：${uri.fsPath}`);
      }
    }),

    vscode.commands.registerCommand("aigitmuse.importConfig", async () => {
      const uris = await vscode.window.showOpenDialog({ canSelectMany: false, filters: { JSON: ["json"] } });
      if (!uris || !uris.length) return;
      try {
        const parsed = parseImportPayload(Buffer.from(await vscode.workspace.fs.readFile(uris[0])).toString("utf8"));
        const avail: Array<{ label: string; key: string; picked: boolean }> = [];
        if (parsed.sections.models) avail.push({ label: "模型配置", key: "models", picked: true });
        if (typeof parsed.sections.globalPrompt === "string") avail.push({ label: "全局提示词", key: "globalPrompt", picked: true });
        if (Array.isArray(parsed.sections.proxies)) avail.push({ label: "代理配置", key: "proxies", picked: true });
        if (parsed.sections.projectPrompt) avail.push({ label: "当前项目提示词", key: "projectPrompt", picked: true });
        const picks = await vscode.window.showQuickPick(avail, { canPickMany: true, title: "AIGitMuse：选择要导入的配置项" });
        if (!picks || !picks.length) return;
        const set = new Set(picks.map((p) => p.key));
        const res = await applyImportPayload(store, parsed, {
          models: set.has("models"), globalPrompt: set.has("globalPrompt"), proxies: set.has("proxies"), projectPrompt: set.has("projectPrompt")
        }, "merge");
        vscode.window.showInformationMessage(`已成功导入：${res.importedSections.join("、")}`);
      } catch (err: any) {
        vscode.window.showErrorMessage(`导入失败：${err?.message || err}`);
      }
    })
  );
}

export function deactivate(): void { activeAbort?.abort(); }
