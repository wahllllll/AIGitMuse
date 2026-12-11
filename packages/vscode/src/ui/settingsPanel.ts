import * as vscode from "vscode";
import type { VsCodeConfigStore } from "../config/store";
import { applyImportPayload, buildExportPayload, parseImportPayload } from "../config/transfer";
import { discoverModels, testModelChat } from "../llm/client";
import { DEFAULT_GLOBAL_PROMPT, PROMPT_STYLE_PRESETS, PROVIDER_PRESETS } from "../llm/protocols";
import { testProxyTcp } from "../llm/proxy";

export class SettingsPanel {
  private static current: SettingsPanel | undefined;
  private readonly panel: vscode.WebviewPanel;

  static open(context: vscode.ExtensionContext, store: VsCodeConfigStore): void {
    if (SettingsPanel.current) {
      SettingsPanel.current.panel.reveal(vscode.ViewColumn.One);
      return;
    }
    const panel = vscode.window.createWebviewPanel(
      "aigitmuseSettings",
      "AIGitMuse Settings",
      vscode.ViewColumn.One,
      { enableScripts: true, retainContextWhenHidden: true }
    );
    SettingsPanel.current = new SettingsPanel(panel, store);
  }

  private constructor(panel: vscode.WebviewPanel, private readonly store: VsCodeConfigStore) {
    this.panel = panel;
    this.panel.onDidDispose(() => { SettingsPanel.current = undefined; });
    this.panel.webview.html = this.getHtml();

    this.panel.webview.onDidReceiveMessage(async (msg) => {
      try {
        if (msg.type === "load") {
          const globalState = await this.store.getGlobalState(true);
          const projectPrompt = this.store.getProjectPrompt();
          this.panel.webview.postMessage({
            type: "state",
            globalState,
            projectPrompt,
            defaultGlobalPrompt: DEFAULT_GLOBAL_PROMPT,
            stylePresets: PROMPT_STYLE_PRESETS,
            providerPresets: PROVIDER_PRESETS
          });
        } else if (msg.type === "save") {
          await this.store.saveGlobalState(msg.globalState);
          await this.store.saveProjectPrompt(msg.projectPrompt);
          const isEn = msg.globalState?.language === "en";
          vscode.window.showInformationMessage(isEn ? "AIGitMuse settings saved." : "AIGitMuse 配置已保存");
        } else if (msg.type === "discover") {
          const res = await discoverModels(msg.protocol, msg.baseUrl, msg.apiKey, msg.proxyId, msg.proxies);
          this.panel.webview.postMessage({ type: "discoverResult", ...res });
        } else if (msg.type === "testModel") {
          const res = await testModelChat(msg.provider, msg.modelId, msg.effort, msg.proxies);
          this.panel.webview.postMessage({ type: "testModelResult", ...res, modelId: msg.modelId });
        } else if (msg.type === "testProxy") {
          const res = await testProxyTcp(msg.host, Number(msg.port));
          this.panel.webview.postMessage({ type: "testProxyResult", ...res });
        } else if (msg.type === "exportJson") {
          const payload = await buildExportPayload(this.store, msg.selection, "vscode");
          const uri = await vscode.window.showSaveDialog({
            defaultUri: vscode.Uri.file("aigitmuse-config.json"),
            filters: { JSON: ["json"] },
            saveLabel: "Export AIGitMuse Config"
          });
          if (uri) {
            await vscode.workspace.fs.writeFile(uri, Buffer.from(JSON.stringify(payload, null, 2), "utf8"));
            vscode.window.showInformationMessage(`Exported: ${uri.fsPath}`);
          }
        } else if (msg.type === "pickImportJson") {
          const uris = await vscode.window.showOpenDialog({
            canSelectMany: false,
            filters: { JSON: ["json"] },
            openLabel: "Select AIGitMuse Config JSON"
          });
          if (!uris || !uris.length) return;
          const bytes = await vscode.workspace.fs.readFile(uris[0]);
          const parsed = parseImportPayload(Buffer.from(bytes).toString("utf8"));
          this.panel.webview.postMessage({ type: "importFileParsed", fileName: uris[0].fsPath, payload: parsed });
        } else if (msg.type === "confirmImport") {
          const res = await applyImportPayload(this.store, msg.payload, msg.selection, msg.mode);
          const globalState = await this.store.getGlobalState(true);
          const projectPrompt = this.store.getProjectPrompt();
          this.panel.webview.postMessage({
            type: "state",
            globalState,
            projectPrompt,
            defaultGlobalPrompt: DEFAULT_GLOBAL_PROMPT,
            stylePresets: PROMPT_STYLE_PRESETS,
            providerPresets: PROVIDER_PRESETS
          });
          vscode.window.showInformationMessage(`Imported: ${res.importedSections.join(", ")}`);
        }
      } catch (err: any) {
        vscode.window.showErrorMessage(`AIGitMuse Error: ${err?.message || err}`);
      }
    });
  }

  private getHtml(): string {
    return `<!doctype html>
<html lang="en"><head><meta charset="utf-8" />
<style>
  body { font-family: var(--vscode-font-family); color: var(--vscode-foreground); background: var(--vscode-editor-background); margin: 0; padding: 16px 20px; font-size: 13px; }
  .header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; gap: 10px; flex-wrap: wrap; }
  .tabs { display: flex; gap: 4px; border-bottom: 1px solid var(--vscode-panel-border); margin-bottom: 14px; }
  .tab { background: transparent; border: 0; color: var(--vscode-descriptionForeground); padding: 7px 14px; cursor: pointer; border-bottom: 2px solid transparent; font-weight: 500; }
  .tab.active { color: var(--vscode-foreground); border-bottom-color: var(--vscode-focusBorder); font-weight: 600; }
  .pane { display: none; } .pane.active { display: block; }
  .row { display: grid; grid-template-columns: 105px 1fr; gap: 8px 10px; align-items: center; margin-bottom: 8px; }
  input, select, textarea { background: var(--vscode-input-background); color: var(--vscode-input-foreground); border: 1px solid var(--vscode-input-border, #555); border-radius: 4px; padding: 5px 8px; width: 100%; box-sizing: border-box; font-family: inherit; }
  textarea { font-family: var(--vscode-editor-font-family); line-height: 1.5; }
  button { background: var(--vscode-button-secondaryBackground); color: var(--vscode-button-secondaryForeground); border: 0; border-radius: 4px; padding: 5px 11px; cursor: pointer; }
  button.primary { background: var(--vscode-button-background); color: var(--vscode-button-foreground); }
  .split { display: grid; grid-template-columns: 200px 1fr; gap: 14px; }
  .list { border: 1px solid var(--vscode-panel-border); border-radius: 6px; overflow: hidden; }
  .list-item { padding: 8px 10px; border-bottom: 1px solid var(--vscode-panel-border); cursor: pointer; }
  .list-item.active { background: var(--vscode-list-activeSelectionBackground); color: var(--vscode-list-activeSelectionForeground); }
  table { width: 100%; border-collapse: collapse; margin-top: 8px; }
  th, td { border-bottom: 1px solid var(--vscode-panel-border); padding: 6px; text-align: left; }
  .hint { font-size: 11.5px; color: var(--vscode-descriptionForeground); }
  .card { border: 1px solid var(--vscode-panel-border); border-radius: 6px; padding: 10px 12px; margin-bottom: 10px; display: flex; flex-direction: column; gap: 7px; }
  .modal-bg { position: fixed; inset: 0; background: rgba(0,0,0,0.55); display: none; align-items: center; justify-content: center; }
  .modal-bg.show { display: flex; }
  .modal { width: 480px; max-width: 92vw; background: var(--vscode-editor-background); border: 1px solid var(--vscode-panel-border); border-radius: 8px; padding: 14px 16px; }
</style></head><body>
  <div class="header">
    <div><strong style="font-size:16px">AIGitMuse Settings</strong> <span class="hint">v0.1.5 · MIT Open Source</span></div>
    <div style="display:flex; gap:8px; flex-wrap:wrap">
      <button id="langToggleBtn">EN / 中文</button>
      <button id="openExportBtn" data-i18n="exportBtn"></button>
      <button id="openImportBtn" data-i18n="importBtn"></button>
      <button class="primary" id="saveAllBtn" data-i18n="saveBtn"></button>
    </div>
  </div>
  <div class="tabs">
    <button class="tab active" data-t="models" data-i18n="tabModels"></button>
    <button class="tab" data-t="global" data-i18n="tabGlobal"></button>
    <button class="tab" data-t="project" data-i18n="tabProject"></button>
    <button class="tab" data-t="proxy" data-i18n="tabProxy"></button>
    <button class="tab" data-t="about" data-i18n="tabAbout"></button>
  </div>

  <div class="pane active" id="p-models"><div class="split">
    <div>
      <div style="display:flex; justify-content:space-between; margin-bottom:6px">
        <strong data-i18n="providersTitle"></strong>
        <button id="addProvBtn" data-i18n="addBtn"></button>
      </div>
      <div class="list" id="provList"></div>
    </div>
    <div>
      <div class="row">
        <label data-i18n="lblPreset"></label>
        <div style="display:flex; gap:4px"><select id="provPresetSel"></select><button id="applyProvPresetBtn" type="button" data-i18n="fillBtn"></button></div>
      </div>
      <div class="row"><label data-i18n="lblName"></label><input id="pName" /></div>
      <div class="row"><label data-i18n="lblProtocol"></label><select id="pProto"><option value="openai-completions">OpenAI Chat Completions</option><option value="openai-responses">OpenAI Responses</option><option value="anthropic-messages">Anthropic Messages</option></select></div>
      <div class="row"><label data-i18n="lblBaseUrl"></label><input id="pUrl" /></div>
      <div class="row"><span></span><div class="hint" id="pEndpoint"></div></div>
      <div class="row"><label>API Key</label><div style="display:flex;gap:4px"><input id="pKey" type="password" /><button id="toggleKeyBtn" type="button"></button></div></div>
      <div class="row"><label data-i18n="lblProxy"></label><select id="pProxy"></select></div>
      <div style="display:flex; justify-content:space-between; align-items:center; margin-top:12px">
        <strong data-i18n="modelsTitle"></strong>
        <div style="display:flex; gap:6px"><button class="primary" id="fetchModelsBtn" data-i18n="fetchModelsBtn"></button><button id="addModelBtn" data-i18n="addModelBtn"></button></div>
      </div>
      <table><thead><tr><th data-i18n="thDefault"></th><th data-i18n="thModelId"></th><th data-i18n="thDisplayName"></th><th data-i18n="thEffort"></th><th data-i18n="thActions"></th></tr></thead><tbody id="mBody"></tbody></table>
      <div class="hint" id="mTestOut" style="margin-top:8px"></div>
    </div>
  </div></div>

  <div class="pane" id="p-global">
    <div class="hint" style="margin-bottom:6px" data-i18n="varsHint"></div>
    <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; margin-bottom:8px; flex-wrap:wrap">
      <div style="display:flex; align-items:center; gap:6px"><span class="hint" data-i18n="lblStylePreset"></span><select id="stylePresetSel" style="width:auto"></select><button id="applyPresetBtn" data-i18n="applyPresetBtn"></button></div>
      <button id="resetGlobalBtn" data-i18n="resetDefaultBtn"></button>
    </div>
    <textarea id="globalPrompt" rows="16"></textarea>
  </div>

  <div class="pane" id="p-project">
    <div class="card">
      <div style="display:flex; align-items:center; gap:8px; flex-wrap:wrap">
        <label style="display:flex; align-items:center; gap:6px; cursor:pointer"><input type="checkbox" id="learnCommitStyle" style="width:auto" /> <span data-i18n="chkLearnStyle"></span></label>
        <span class="hint" data-i18n="lblCount"></span>
        <input type="number" id="commitHistoryCount" min="1" max="50" value="10" style="width:62px" />
        <label style="display:flex; align-items:center; gap:5px; cursor:pointer"><input type="checkbox" id="onlyMyCommits" style="width:auto" /> <span data-i18n="chkOnlyMine"></span></label>
      </div>
      <label style="display:flex; align-items:center; gap:6px; cursor:pointer"><input type="checkbox" id="promptSupplementalInfo" style="width:auto" /> <span data-i18n="chkSupplemental"></span></label>
      <label style="display:flex; align-items:center; gap:6px; cursor:pointer"><input type="checkbox" id="preCommitCheck" style="width:auto" /> <span data-i18n="chkPreCheck"></span></label>
    </div>
    <p class="hint" data-i18n="projScopeHint"></p>
    <label style="display:flex; align-items:center; gap:6px; margin-bottom:8px"><input type="checkbox" id="projEnabled" style="width:auto" /> <span data-i18n="chkProjEnabled"></span></label>
    <textarea id="projPrompt" rows="10"></textarea>
  </div>

  <div class="pane" id="p-proxy">
    <div style="display:flex; justify-content:space-between; margin-bottom:8px"><span class="hint" data-i18n="proxyHint"></span><button id="addProxyBtn" data-i18n="addProxyBtn"></button></div>
    <table><thead><tr><th data-i18n="thName"></th><th data-i18n="thType"></th><th data-i18n="thHost"></th><th data-i18n="thPort"></th><th data-i18n="thActions"></th></tr></thead><tbody id="pxBody"></tbody></table>
    <div class="hint" id="pxTestOut" style="margin-top:8px"></div>
  </div>

  <div class="pane" id="p-about" id="aboutPane">
    <h3 data-i18n="aboutTitle"></h3>
    <p data-i18n="aboutDesc"></p>
    <p class="hint" data-i18n="aboutShortcuts"></p>
    <p class="hint">License: MIT · GitHub: https://github.com/wahllllll/AIGitMuse</p>
  </div>

  <div class="modal-bg" id="exportModal"><div class="modal">
    <h4 style="margin:0 0 10px" data-i18n="exTitle"></h4>
    <label style="display:block; margin:6px 0"><input type="checkbox" id="exAll" checked style="width:auto" /> <span data-i18n="exAll"></span></label>
    <label style="display:block; margin:6px 0"><input type="checkbox" id="exModels" checked style="width:auto" /> <span data-i18n="exModels"></span></label>
    <label style="display:block; margin:6px 0"><input type="checkbox" id="exGlobal" checked style="width:auto" /> <span data-i18n="exGlobal"></span></label>
    <label style="display:block; margin:6px 0"><input type="checkbox" id="exProxies" checked style="width:auto" /> <span data-i18n="exProxies"></span></label>
    <label style="display:block; margin:6px 0"><input type="checkbox" id="exProject" style="width:auto" /> <span data-i18n="exProject"></span></label>
    <label style="display:block; margin:10px 0 12px"><input type="checkbox" id="exSecrets" checked style="width:auto" /> <span data-i18n="exSecrets"></span></label>
    <div style="display:flex; justify-content:flex-end; gap:8px"><button id="exCancel" data-i18n="cancelBtn"></button><button class="primary" id="exConfirm" data-i18n="exportBtn"></button></div>
  </div></div>

  <div class="modal-bg" id="importModal"><div class="modal">
    <h4 style="margin:0 0 8px" data-i18n="imTitle"></h4>
    <div class="hint" id="imSummary" style="margin-bottom:8px"></div>
    <label style="display:block; margin:6px 0"><input type="checkbox" id="imModels" style="width:auto" /> <span data-i18n="tabModels"></span></label>
    <label style="display:block; margin:6px 0"><input type="checkbox" id="imGlobal" style="width:auto" /> <span data-i18n="tabGlobal"></span></label>
    <label style="display:block; margin:6px 0"><input type="checkbox" id="imProxies" style="width:auto" /> <span data-i18n="tabProxy"></span></label>
    <label style="display:block; margin:6px 0"><input type="checkbox" id="imProject" style="width:auto" /> <span data-i18n="tabProject"></span></label>
    <div style="margin:10px 0"><label><span data-i18n="imModeLbl"></span> <select id="imMode" style="width:auto"><option value="merge" data-i18n="imMerge"></option><option value="replace" data-i18n="imReplace"></option></select></label></div>
    <div style="display:flex; justify-content:flex-end; gap:8px"><button id="imCancel" data-i18n="cancelBtn"></button><button class="primary" id="imConfirm" data-i18n="imConfirm"></button></div>
  </div></div>

  <div class="modal-bg" id="discModal"><div class="modal">
    <h4 style="margin:0 0 8px" data-i18n="discTitle"></h4>
    <div id="discList" style="max-height:260px; overflow:auto; margin-bottom:10px"></div>
    <div style="display:flex; justify-content:flex-end; gap:8px"><button id="discCancel" data-i18n="cancelBtn"></button><button class="primary" id="discImport" data-i18n="discImport"></button></div>
  </div></div>

<script>
  const vscode = acquireVsCodeApi();
  let G = null, P = { enabled: false, content: "" }, DEFAULT_G = "", PRESETS = [], PROV_PRESETS = [], selProvId = "", pendingImport = null;
  const $ = (s) => document.querySelector(s);
  const $$ = (s) => Array.from(document.querySelectorAll(s));
  const PH = { "openai-completions": "https://api.openai.com/v1", "openai-responses": "https://api.openai.com/v1", "anthropic-messages": "https://api.anthropic.com" };
  const LOCAL_RE = /^https?:\/\/(localhost|127\.0\.0\.1|\[::1\]|0\.0\.0\.0)(:\d+)?(\/|$)/i;

  const I18N = {
    en: {
      exportBtn: "Export JSON", importBtn: "Import JSON", saveBtn: "Save Settings", cancelBtn: "Cancel",
      tabModels: "Models", tabGlobal: "Global Prompt", tabProject: "Project Prompt", tabProxy: "Proxy", tabAbout: "About",
      providersTitle: "Providers", addBtn: "+ Add", fillBtn: "Fill", lblPreset: "Quick Preset",
      lblName: "* Name", lblProtocol: "Protocol", lblBaseUrl: "* Base URL", lblProxy: "Proxy",
      modelsTitle: "Models", fetchModelsBtn: "Fetch Models", addModelBtn: "+ Manual Add",
      thDefault: "Default", thModelId: "Model ID", thDisplayName: "Display Name", thEffort: "Thinking", thActions: "Actions",
      thName: "Name", thType: "Type", thHost: "Host", thPort: "Port",
      varsHint: "Variables: {{branch}} {{files}} {{diff}} {{project_prompt}} {{recent_commits}} {{supplemental_info}}",
      lblStylePreset: "Style Preset:", applyPresetBtn: "Use This Template", resetDefaultBtn: "Reset Default",
      chkLearnStyle: "Learn commit style from this repo's Git history", lblCount: "Count:", chkOnlyMine: "Only my commits",
      chkSupplemental: "Prompt for supplemental info before generating (optional, remembers last 5)",
      chkPreCheck: "Lightweight pre-commit risk heads-up (sensitive files, secrets, debug logs)",
      projScopeHint: "Workspace-scoped settings. Shortcuts: Alt+Shift+G generate, Alt+Shift+R polish / switch style.",
      chkProjEnabled: "Enable custom project prompt for this workspace",
      projPlaceholder: "e.g. enforce specific module scopes or ticket prefix...",
      proxyHint: "Default 127.0.0.1:7890 preset. Selectable per provider under Models.", addProxyBtn: "+ Add Proxy",
      aboutTitle: "AIGitMuse — Lightweight Native AI Git Commit Assistant",
      aboutDesc: "Native IntelliJ IDEA & VS Code extension with 3 protocols, project commit style learning, 5 style presets, draft polish, pre-commit risk heads-up, named proxies, and cross-IDE JSON sync.",
      aboutShortcuts: "Shortcuts: Alt+Shift+G (Generate Commit) · Alt+Shift+R (Polish / Switch Style)",
      exTitle: "Export Config (JSON — IDEA & VS Code compatible)", exAll: "Select all exportable sections",
      exModels: "Models (providers, protocols, models, thinking levels)", exGlobal: "Global Prompt", exProxies: "Proxies",
      exProject: "Current Project Prompt & Options", exSecrets: "Include API Keys & proxy passwords",
      imTitle: "Import Config (choose sections)", imModeLbl: "Mode:", imMerge: "Merge (keep existing providers)", imReplace: "Replace selected", imConfirm: "Confirm Import",
      discTitle: "Select Models to Import", discImport: "Import Selected",
      presetPlaceholder: "-- Choose preset or enter manually --",
      keyPlaceholder: "Stored in OS SecretStorage (optional for localhost)",
      show: "Show", hide: "Hide", direct: "Direct", systemProxy: "System Proxy",
      testBtn: "Test", pingBtn: "Ping", delBtn: "Del", defaultTip: "Uncheck to pick model per commit",
      endpointPrefix: "Endpoint: POST ", localHint: " (Local · API Key optional)",
      missingReq: "[Missing required fields] ", reqName: "Name", reqUrl: "Base URL", reqKey: "API Key",
      testingPrefix: "Testing ", newProv: "New Provider", newModel: "New Model", newProxy: "Local Proxy"
    },
    zh: {
      exportBtn: "导出配置 (JSON)", importBtn: "导入配置 (JSON)", saveBtn: "保存配置", cancelBtn: "取消",
      tabModels: "模型配置", tabGlobal: "全局提示词", tabProject: "当前项目提示词", tabProxy: "代理", tabAbout: "开源介绍",
      providersTitle: "服务商", addBtn: "+ 新增", fillBtn: "填入", lblPreset: "快速模板",
      lblName: "* 显示名称", lblProtocol: "API 协议", lblBaseUrl: "* API 地址", lblProxy: "网络代理",
      modelsTitle: "模型列表", fetchModelsBtn: "获取可用模型", addModelBtn: "+ 手动添加",
      thDefault: "默认", thModelId: "模型 ID", thDisplayName: "显示名", thEffort: "思考等级", thActions: "操作",
      thName: "名称", thType: "协议", thHost: "主机", thPort: "端口",
      varsHint: "支持变量：{{branch}} {{files}} {{diff}} {{project_prompt}} {{recent_commits}} {{supplemental_info}}",
      lblStylePreset: "风格模板：", applyPresetBtn: "使用此模板", resetDefaultBtn: "恢复默认",
      chkLearnStyle: "学习当前项目历史提交规范", lblCount: "条数：", chkOnlyMine: "仅参考我的提交",
      chkSupplemental: "提交时弹窗补充描述信息（如 Bug/需求编码，非必填，记住最近 5 条）",
      chkPreCheck: "提交前轻量预检提醒（敏感文件 / 疑似密钥 / 调试日志，不阻断生成）",
      projScopeHint: "以上开关与项目提示词均仅对当前工作区生效；快捷键：Alt+Shift+G 生成，Alt+Shift+R 润色/切风格。",
      chkProjEnabled: "为当前项目启用项目提示词",
      projPlaceholder: "例如：限定 scope 模块名、携带需求单号等...",
      proxyHint: "默认预设 127.0.0.1:7890，保存后在「模型配置」中可选用。", addProxyBtn: "+ 新增代理",
      aboutTitle: "AIGitMuse — 轻量原生 AI Git Commit 助手",
      aboutDesc: "支持 IntelliJ IDEA 与 VS Code 双端原生、三协议、项目提交规范学习、5 套风格模板与草稿润色、提交前防泄漏预检、命名代理及跨端 JSON 配置同步。",
      aboutShortcuts: "快捷键：Alt+Shift+G（生成 Commit）· Alt+Shift+R（润色 / 临时切换风格）",
      exTitle: "导出配置（JSON，支持 IDEA / VS Code 互通）", exAll: "全选所有可导出项",
      exModels: "模型配置（站点、协议、模型列表、思考等级）", exGlobal: "全局提示词", exProxies: "代理配置",
      exProject: "当前项目提示词与开关", exSecrets: "包含 API Key 与代理密码（方便换机迁移）",
      imTitle: "导入配置（选择要恢复的项）", imModeLbl: "导入模式：", imMerge: "合并（保留现有不同站点）", imReplace: "覆盖所选项", imConfirm: "确认导入",
      discTitle: "选择要导入的模型", discImport: "导入所选",
      presetPlaceholder: "-- 快速套用常用站点（也可手动自由输入）--",
      keyPlaceholder: "存入系统 SecretStorage（本地 Ollama 可留空）",
      show: "显示", hide: "隐藏", direct: "直连", systemProxy: "系统代理",
      testBtn: "测试", pingBtn: "测速", delBtn: "删", defaultTip: "取消勾选则每次提交时弹窗选择",
      endpointPrefix: "最终请求地址：POST ", localHint: "（本地地址 · 可免填 API Key）",
      missingReq: "[请先填写必填项] ", reqName: "显示名称", reqUrl: "API 地址", reqKey: "API Key",
      testingPrefix: "正在测试 ", newProv: "新站点", newModel: "新模型", newProxy: "本地代理"
    }
  };
  function L() { return (G && G.language === "en") ? I18N.en : I18N.zh; }
  function applyI18n() {
    const t = L();
    $$("[data-i18n]").forEach(el => { const k = el.dataset.i18n; if (t[k] !== undefined) el.textContent = t[k]; });
    $("#pKey").placeholder = t.keyPlaceholder;
    $("#projPrompt").placeholder = t.projPlaceholder;
    $("#toggleKeyBtn").textContent = $("#pKey").type === "password" ? t.show : t.hide;
    $("#provPresetSel").innerHTML = "<option value=\"\">" + t.presetPlaceholder + "</option>" +
      PROV_PRESETS.map(x => "<option value=" + JSON.stringify(x.id) + ">" + ((G && G.language === "en") ? x.enLabel : x.zhLabel) + "</option>").join("");
  }

  $$(".tab").forEach(b => b.addEventListener("click", () => {
    $$(".tab").forEach(x => x.classList.remove("active")); $$(".pane").forEach(x => x.classList.remove("active"));
    b.classList.add("active"); $("#p-" + b.dataset.t).classList.add("active");
  }));

  function curProv() { return G.providers.find(p => p.id === selProvId) || G.providers[0]; }
  function updateEndpoint() {
    const p = curProv(); if (!p) return;
    const t = L();
    const base = (p.baseUrl || PH[p.protocol]).replace(/\/+$/, "");
    $("#pUrl").placeholder = PH[p.protocol];
    const ep = p.protocol === "anthropic-messages" ? (base.endsWith("/v1") ? base + "/messages" : base + "/v1/messages")
      : p.protocol === "openai-responses" ? base + "/responses" : base + "/chat/completions";
    const lh = LOCAL_RE.test(p.baseUrl || "") ? t.localHint : "";
    $("#pEndpoint").textContent = t.endpointPrefix + ep + lh;
  }

  function render() {
    if (!G) return;
    applyI18n();
    const t = L();
    if (!G.providers.some(p => p.id === selProvId)) selProvId = G.providers[0]?.id || "";
    $("#provList").innerHTML = G.providers.map(p => "<div class=" + JSON.stringify("list-item " + (p.id === selProvId ? "active" : "")) + " data-pid=" + JSON.stringify(p.id) + ">" + p.name + "</div>").join("");
    $$("[data-pid]").forEach(el => el.addEventListener("click", () => { selProvId = el.dataset.pid; render(); }));
    const p = curProv();
    if (p) {
      $("#pName").value = p.name; $("#pProto").value = p.protocol; $("#pUrl").value = p.baseUrl; $("#pKey").value = p.apiKey || "";
      $("#pProxy").innerHTML = "<option value=\"direct\">" + t.direct + "</option><option value=\"system\">" + t.systemProxy + "</option>" +
        G.proxies.map(x => "<option value=" + JSON.stringify(x.id) + ">" + x.name + " (" + x.type + "://" + x.host + ":" + x.port + ")</option>").join("");
      $("#pProxy").value = p.proxyId || "direct";
      updateEndpoint();
      const effs = ["off","low","medium","high","xhigh","max"];
      $("#mBody").innerHTML = p.models.map((m, i) => "<tr><td><input type=\"checkbox\" " + (G.activeProviderId===p.id && G.activeModelId===m.id ? "checked" : "") + " data-def=\"" + i + "\" style=\"width:auto\" title=" + JSON.stringify(t.defaultTip) + " /></td><td><input data-mf=\"id\" data-mi=\"" + i + "\" value=" + JSON.stringify(m.id) + " /></td><td><input data-mf=\"name\" data-mi=\"" + i + "\" value=" + JSON.stringify(m.name) + " /></td><td><select data-mf=\"effort\" data-mi=\"" + i + "\">" + effs.map(e => "<option value=\"" + e + "\" " + (m.effort===e?"selected":"") + ">" + e + "</option>").join("") + "</select></td><td><button data-tm=\"" + i + "\">" + t.testBtn + "</button> <button data-dm=\"" + i + "\">" + t.delBtn + "</button></td></tr>").join("");
      $$("[data-def]").forEach(r => r.addEventListener("change", () => { if (r.checked) { G.activeProviderId = p.id; G.activeModelId = p.models[Number(r.dataset.def)].id; $$("[data-def]").forEach(o => { if (o !== r) o.checked = false; }); } else if (G.activeProviderId === p.id && G.activeModelId === p.models[Number(r.dataset.def)].id) { G.activeModelId = ""; } }));
      $$("[data-mf]").forEach(inp => inp.addEventListener("change", () => { p.models[Number(inp.dataset.mi)][inp.dataset.mf] = inp.value; }));
      $$("[data-tm]").forEach(b => b.addEventListener("click", () => { if (!checkProviderRequired()) return; const m = p.models[Number(b.dataset.tm)]; $("#mTestOut").textContent = t.testingPrefix + m.id + "..."; vscode.postMessage({ type: "testModel", provider: p, modelId: m.id, effort: m.effort, proxies: G.proxies }); }));
      $$("[data-dm]").forEach(b => b.addEventListener("click", () => { p.models.splice(Number(b.dataset.dm), 1); render(); }));
    }
    $("#learnCommitStyle").checked = P.learnCommitStyle !== false;
    $("#commitHistoryCount").value = String(P.commitHistoryCount || 10);
    $("#commitHistoryCount").disabled = !$("#learnCommitStyle").checked;
    $("#onlyMyCommits").checked = Boolean(P.onlyMyCommits);
    $("#onlyMyCommits").disabled = !$("#learnCommitStyle").checked;
    $("#promptSupplementalInfo").checked = Boolean(P.promptSupplementalInfo);
    $("#preCommitCheck").checked = P.preCommitCheck !== false;
    $("#globalPrompt").value = G.globalPrompt;
    $("#projEnabled").checked = Boolean(P.enabled);
    $("#projPrompt").value = P.content || "";
    const pts = ["HTTP","HTTPS","SOCKS5","SOCKS5h"];
    $("#pxBody").innerHTML = G.proxies.map((x, i) => "<tr><td><input data-pf=\"name\" data-pi=\"" + i + "\" value=" + JSON.stringify(x.name) + " /></td><td><select data-pf=\"type\" data-pi=\"" + i + "\">" + pts.map(pt => "<option value=\"" + pt + "\" " + (x.type===pt?"selected":"") + ">" + pt + "</option>").join("") + "</select></td><td><input data-pf=\"host\" data-pi=\"" + i + "\" value=" + JSON.stringify(x.host) + " /></td><td><input data-pf=\"port\" data-pi=\"" + i + "\" type=\"number\" value=\"" + x.port + "\" /></td><td><button data-tp=\"" + i + "\">" + t.pingBtn + "</button> <button data-dp=\"" + i + "\">" + t.delBtn + "</button></td></tr>").join("");
    $$("[data-pf]").forEach(inp => inp.addEventListener("change", () => { const f = inp.dataset.pf; G.proxies[Number(inp.dataset.pi)][f] = f === "port" ? Number(inp.value) : inp.value; }));
    $$("[data-tp]").forEach(b => b.addEventListener("click", () => { const x = G.proxies[Number(b.dataset.tp)]; vscode.postMessage({ type: "testProxy", host: x.host, port: x.port }); }));
    $$("[data-dp]").forEach(b => b.addEventListener("click", () => { G.proxies.splice(Number(b.dataset.dp), 1); render(); }));
  }

  $("#langToggleBtn").addEventListener("click", () => { if (!G) return; G.language = G.language === "en" ? "zh" : "en"; render(); });
  function applySelectedProviderPreset() {
    const id = $("#provPresetSel").value;
    const preset = PROV_PRESETS.find(x => x.id === id);
    const p = curProv();
    if (!preset || !p) return;
    p.name = preset.name; p.protocol = preset.protocol; p.baseUrl = preset.baseUrl;
    render();
    $("#provPresetSel").value = id;
  }
  $("#provPresetSel").addEventListener("change", () => { if ($("#provPresetSel").value) applySelectedProviderPreset(); });
  $("#applyProvPresetBtn").addEventListener("click", () => applySelectedProviderPreset());
  $("#pName").addEventListener("input", e => { curProv().name = e.target.value; });
  $("#pProto").addEventListener("change", e => { curProv().protocol = e.target.value; updateEndpoint(); });
  $("#pUrl").addEventListener("input", e => { curProv().baseUrl = e.target.value; updateEndpoint(); });
  $("#pKey").addEventListener("input", e => { curProv().apiKey = e.target.value; });
  $("#pProxy").addEventListener("change", e => { curProv().proxyId = e.target.value; });
  $("#learnCommitStyle").addEventListener("change", e => { P.learnCommitStyle = e.target.checked; $("#commitHistoryCount").disabled = !e.target.checked; $("#onlyMyCommits").disabled = !e.target.checked; });
  $("#commitHistoryCount").addEventListener("input", e => { const n = Number(e.target.value); if (Number.isFinite(n) && n >= 1) P.commitHistoryCount = Math.min(50, Math.floor(n)); });
  $("#onlyMyCommits").addEventListener("change", e => { P.onlyMyCommits = e.target.checked; });
  $("#promptSupplementalInfo").addEventListener("change", e => { P.promptSupplementalInfo = e.target.checked; });
  $("#preCommitCheck").addEventListener("change", e => { P.preCommitCheck = e.target.checked; });
  function applySelectedStylePreset() { const p = PRESETS.find(x => x.id === $("#stylePresetSel").value); if (p) { G.globalPrompt = p.template; $("#globalPrompt").value = p.template; } }
  $("#stylePresetSel").addEventListener("change", () => applySelectedStylePreset());
  $("#applyPresetBtn").addEventListener("click", () => applySelectedStylePreset());
  $("#globalPrompt").addEventListener("input", e => { G.globalPrompt = e.target.value; });
  $("#resetGlobalBtn").addEventListener("click", () => { G.globalPrompt = DEFAULT_G; $("#globalPrompt").value = DEFAULT_G; });
  $("#projEnabled").addEventListener("change", e => { P.enabled = e.target.checked; });
  $("#projPrompt").addEventListener("input", e => { P.content = e.target.value; });
  $("#addProvBtn").addEventListener("click", () => { const id = "prov-" + Date.now(); G.providers.push({ id, name: L().newProv, protocol: "openai-completions", baseUrl: "", proxyId: "direct", models: [] }); selProvId = id; render(); });
  function checkProviderRequired() {
    const p = curProv(), t = L(), miss = [];
    if (!p.name || !p.name.trim()) miss.push(t.reqName);
    if (!p.baseUrl || !p.baseUrl.trim()) miss.push(t.reqUrl);
    if ((!p.apiKey || !p.apiKey.trim()) && !LOCAL_RE.test(p.baseUrl || "")) miss.push(t.reqKey);
    if (miss.length) { $("#mTestOut").textContent = t.missingReq + miss.join(", "); return false; }
    return true;
  }
  $("#toggleKeyBtn").addEventListener("click", () => { const k = $("#pKey"); const pwd = k.type === "password"; k.type = pwd ? "text" : "password"; $("#toggleKeyBtn").textContent = pwd ? L().hide : L().show; });
  $("#addModelBtn").addEventListener("click", () => { if (!checkProviderRequired()) return; curProv().models.push({ id: "model-id", name: L().newModel, effort: "off" }); render(); });
  $("#addProxyBtn").addEventListener("click", () => { G.proxies.push({ id: "px-" + Date.now(), name: L().newProxy, type: "HTTP", host: "127.0.0.1", port: 7890 }); render(); });
  $("#saveAllBtn").addEventListener("click", () => vscode.postMessage({ type: "save", globalState: G, projectPrompt: P }));
  $("#fetchModelsBtn").addEventListener("click", () => { if (!checkProviderRequired()) return; const p = curProv(); vscode.postMessage({ type: "discover", protocol: p.protocol, baseUrl: p.baseUrl, apiKey: p.apiKey || "", proxyId: p.proxyId, proxies: G.proxies }); });
  $("#openExportBtn").addEventListener("click", () => $("#exportModal").classList.add("show"));
  $("#exCancel").addEventListener("click", () => $("#exportModal").classList.remove("show"));
  $("#exAll").addEventListener("change", (e) => { ["exModels","exGlobal","exProxies","exProject"].forEach(id => $("#" + id).checked = e.target.checked); });
  $("#exConfirm").addEventListener("click", () => { $("#exportModal").classList.remove("show"); vscode.postMessage({ type: "save", globalState: G, projectPrompt: P }); vscode.postMessage({ type: "exportJson", selection: { models: $("#exModels").checked, globalPrompt: $("#exGlobal").checked, proxies: $("#exProxies").checked, projectPrompt: $("#exProject").checked, includeSecrets: $("#exSecrets").checked } }); });
  $("#openImportBtn").addEventListener("click", () => vscode.postMessage({ type: "pickImportJson" }));
  $("#imCancel").addEventListener("click", () => $("#importModal").classList.remove("show"));
  $("#imConfirm").addEventListener("click", () => { if (!pendingImport) return; $("#importModal").classList.remove("show"); vscode.postMessage({ type: "confirmImport", payload: pendingImport, selection: { models: $("#imModels").checked, globalPrompt: $("#imGlobal").checked, proxies: $("#imProxies").checked, projectPrompt: $("#imProject").checked }, mode: $("#imMode").value }); });
  $("#discCancel").addEventListener("click", () => $("#discModal").classList.remove("show"));
  $("#discImport").addEventListener("click", () => { const p = curProv(); const exists = new Set(p.models.map(m => m.id)); $$("[data-disc-id]:checked").forEach(c => { if (!exists.has(c.dataset.discId)) p.models.push({ id: c.dataset.discId, name: c.dataset.discName, effort: "off" }); }); $("#discModal").classList.remove("show"); render(); });
  window.addEventListener("message", ({ data }) => {
    if (data.type === "state") {
      G = data.globalState; P = data.projectPrompt; DEFAULT_G = data.defaultGlobalPrompt;
      if (Array.isArray(data.stylePresets)) {
        PRESETS = data.stylePresets;
        $("#stylePresetSel").innerHTML = PRESETS.map(x => "<option value=" + JSON.stringify(x.id) + ">" + x.label + "</option>").join("");
      }
      if (Array.isArray(data.providerPresets)) PROV_PRESETS = data.providerPresets;
      render();
    }
    if (data.type === "testModelResult") $("#mTestOut").textContent = data.ok ? ("[OK] " + data.modelId + " -> " + data.reply + " (" + data.ms + "ms)") : ("[ERR] " + data.error);
    if (data.type === "testProxyResult") $("#pxTestOut").textContent = data.ok ? ("[OK] TCP (" + data.ms + "ms)") : ("[ERR] " + data.error);
    if (data.type === "discoverResult") { if (!data.ok) { $("#mTestOut").textContent = "[ERR] " + data.error; return; } $("#discList").innerHTML = data.models.map(m => "<label style=\"display:block;padding:4px 0\"><input type=\"checkbox\" data-disc-id=" + JSON.stringify(m.id) + " data-disc-name=" + JSON.stringify(m.name) + " style=\"width:auto\" /> " + m.id + "</label>").join(""); $("#discModal").classList.add("show"); }
    if (data.type === "importFileParsed") { pendingImport = data.payload; const s = data.payload.sections || {}; $("#imSummary").textContent = data.payload.sourceIde + " · " + data.payload.exportedAt; const setBox = (id, has) => { $("#" + id).disabled = !has; $("#" + id).checked = has; }; setBox("imModels", Boolean(s.models)); setBox("imGlobal", typeof s.globalPrompt === "string"); setBox("imProxies", Array.isArray(s.proxies)); setBox("imProject", Boolean(s.projectPrompt)); $("#importModal").classList.add("show"); }
  });
  vscode.postMessage({ type: "load" });
</script></body></html>`;
  }
}
