import * as vscode from "vscode";
import { VsCodeConfigStore } from "./config/store";
import { applyImportPayload, buildExportPayload, parseImportPayload } from "./config/transfer";
import { collectGitDiff } from "./git/diffCollector";
import { streamCommitGeneration } from "./llm/client";
import { composePrompt } from "./llm/protocols";
import { SettingsPanel } from "./ui/settingsPanel";

let activeAbort: AbortController | null = null;

function getGitRepository(): any | null {
  const gitExt = vscode.extensions.getExtension("vscode.git");
  const api = gitExt?.isActive ? gitExt.exports?.getAPI(1) : null;
  return api?.repositories?.[0] ?? null;
}

export function activate(context: vscode.ExtensionContext): void {
  const store = new VsCodeConfigStore(context);

  context.subscriptions.push(
    vscode.commands.registerCommand("aigitmuse.openSettings", () => SettingsPanel.open(context, store)),

    vscode.commands.registerCommand("aigitmuse.generateCommit", async () => {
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
      const provider = globalState.providers.find((p) => p.id === globalState.activeProviderId) || globalState.providers[0];
      const model = provider?.models.find((m) => m.id === globalState.activeModelId) || provider?.models[0];
      if (!provider || !model) {
        const pick = await vscode.window.showWarningMessage("AIGitMuse：请先配置模型与 API Key", "打开设置");
        if (pick === "打开设置") SettingsPanel.open(context, store);
        return;
      }

      const diff = await collectGitDiff(repoRoot, globalState.maxDiffChars);
      if (!diff) { vscode.window.showWarningMessage("AIGitMuse：当前未检测到已暂存或已修改的 Git 文件"); return; }

      const prompt = composePrompt(globalState.globalPrompt, store.getProjectPrompt(), {
        branch: diff.branch, files: diff.fileSummary, diff: diff.diffText
      });
      const controller = new AbortController();
      activeAbort = controller;

      await vscode.window.withProgress(
        { location: vscode.ProgressLocation.SourceControl, title: `AIGitMuse 正在使用 ${model.name} 生成 Commit...`, cancellable: true },
        async (_progress, token) => {
          token.onCancellationRequested(() => controller.abort());
          try {
            await streamCommitGeneration({
              provider, modelId: model.id, effort: model.effort, prompt, proxies: globalState.proxies, signal: controller.signal,
              onUpdate: (text) => { if (repo?.inputBox) repo.inputBox.value = text; }
            });
          } catch (err: any) {
            if (!controller.signal.aborted) vscode.window.showErrorMessage(`AIGitMuse 生成失败：${err?.message || err}`);
          } finally {
            if (activeAbort === controller) activeAbort = null;
          }
        }
      );
    }),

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
