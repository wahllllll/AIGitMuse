import * as vscode from "vscode";
import type { VsCodeConfigStore } from "../config/store";
import { applyImportPayload, buildExportPayload, parseImportPayload } from "../config/transfer";
import { discoverModels, testModelChat } from "../llm/client";
import { DEFAULT_GLOBAL_PROMPT } from "../llm/protocols";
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
          this.panel.webview.postMessage({ type: "state", globalState, projectPrompt, defaultGlobalPrompt: DEFAULT_GLOBAL_PROMPT });
        } else if (msg.type === "save") {
          await this.store.saveGlobalState(msg.globalState);
          await this.store.saveProjectPrompt(msg.projectPrompt);
          vscode.window.showInformationMessage("AIGitMuse 配置已保存");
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
            saveLabel: "导出 AIGitMuse 配置"
          });
          if (uri) {
            await vscode.workspace.fs.writeFile(uri, Buffer.from(JSON.stringify(payload, null, 2), "utf8"));
            vscode.window.showInformationMessage(`配置已导出至：${uri.fsPath}`);
          }
        } else if (msg.type === "pickImportJson") {
          const uris = await vscode.window.showOpenDialog({
            canSelectMany: false,
            filters: { JSON: ["json"] },
            openLabel: "选择 AIGitMuse 配置文件"
          });
          if (!uris || !uris.length) return;
          const bytes = await vscode.workspace.fs.readFile(uris[0]);
          const parsed = parseImportPayload(Buffer.from(bytes).toString("utf8"));
          this.panel.webview.postMessage({ type: "importFileParsed", fileName: uris[0].fsPath, payload: parsed });
        } else if (msg.type === "confirmImport") {
          const res = await applyImportPayload(this.store, msg.payload, msg.selection, msg.mode);
          const globalState = await this.store.getGlobalState(true);
          const projectPrompt = this.store.getProjectPrompt();
          this.panel.webview.postMessage({ type: "state", globalState, projectPrompt, defaultGlobalPrompt: DEFAULT_GLOBAL_PROMPT });
          vscode.window.showInformationMessage(`已成功导入：${res.importedSections.join("、")}`);
        }
      } catch (err: any) {
        vscode.window.showErrorMessage(`AIGitMuse 操作失败：${err?.message || err}`);
      }
    });
  }

  private getHtml(): string {
    return [
      "<!doctype html>",
      "<html lang=\"zh-CN\"><head><meta charset=\"utf-8\" />",
      "<style>",
      "  body { font-family: var(--vscode-font-family); color: var(--vscode-foreground); background: var(--vscode-editor-background); margin: 0; padding: 16px 20px; font-size: 13px; }",
      "  .header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; gap: 10px; flex-wrap: wrap; }",
      "  .tabs { display: flex; gap: 4px; border-bottom: 1px solid var(--vscode-panel-border); margin-bottom: 14px; }",
      "  .tab { background: transparent; border: 0; color: var(--vscode-descriptionForeground); padding: 7px 14px; cursor: pointer; border-bottom: 2px solid transparent; font-weight: 500; }",
      "  .tab.active { color: var(--vscode-foreground); border-bottom-color: var(--vscode-focusBorder); font-weight: 600; }",
      "  .pane { display: none; } .pane.active { display: block; }",
      "  .row { display: grid; grid-template-columns: 100px 1fr; gap: 8px 10px; align-items: center; margin-bottom: 8px; }",
      "  input, select, textarea { background: var(--vscode-input-background); color: var(--vscode-input-foreground); border: 1px solid var(--vscode-input-border, #555); border-radius: 4px; padding: 5px 8px; width: 100%; box-sizing: border-box; font-family: inherit; }",
      "  textarea { font-family: var(--vscode-editor-font-family); line-height: 1.5; }",
      "  button { background: var(--vscode-button-secondaryBackground); color: var(--vscode-button-secondaryForeground); border: 0; border-radius: 4px; padding: 5px 11px; cursor: pointer; }",
      "  button.primary { background: var(--vscode-button-background); color: var(--vscode-button-foreground); }",
      "  .split { display: grid; grid-template-columns: 200px 1fr; gap: 14px; }",
      "  .list { border: 1px solid var(--vscode-panel-border); border-radius: 6px; overflow: hidden; }",
      "  .list-item { padding: 8px 10px; border-bottom: 1px solid var(--vscode-panel-border); cursor: pointer; }",
      "  .list-item.active { background: var(--vscode-list-activeSelectionBackground); color: var(--vscode-list-activeSelectionForeground); }",
      "  table { width: 100%; border-collapse: collapse; margin-top: 8px; }",
      "  th, td { border-bottom: 1px solid var(--vscode-panel-border); padding: 6px; text-align: left; }",
      "  .hint { font-size: 11.5px; color: var(--vscode-descriptionForeground); }",
      "  .modal-bg { position: fixed; inset: 0; background: rgba(0,0,0,0.55); display: none; align-items: center; justify-content: center; }",
      "  .modal-bg.show { display: flex; }",
      "  .modal { width: 480px; max-width: 92vw; background: var(--vscode-editor-background); border: 1px solid var(--vscode-panel-border); border-radius: 8px; padding: 14px 16px; }",
      "</style></head><body>",
      "  <div class=\"header\">",
      "    <div><strong style=\"font-size:16px\">AIGitMuse Settings</strong> <span class=\"hint\">v0.1.4 · MIT Open Source</span></div>",
      "    <div style=\"display:flex; gap:8px\">",
      "      <button id=\"openExportBtn\">导出配置 (JSON)</button>",
      "      <button id=\"openImportBtn\">导入配置 (JSON)</button>",
      "      <button class=\"primary\" id=\"saveAllBtn\">保存配置</button>",
      "    </div>",
      "  </div>",
      "  <div class=\"tabs\">",
      "    <button class=\"tab active\" data-t=\"models\">模型配置</button>",
      "    <button class=\"tab\" data-t=\"global\">全局提示词</button>",
      "    <button class=\"tab\" data-t=\"project\">当前项目提示词</button>",
      "    <button class=\"tab\" data-t=\"proxy\">代理</button>",
      "    <button class=\"tab\" data-t=\"about\">开源介绍</button>",
      "  </div>",
      "  <div class=\"pane active\" id=\"p-models\"><div class=\"split\">",
      "    <div><div style=\"display:flex; justify-content:space-between; margin-bottom:6px\"><strong>服务商</strong><button id=\"addProvBtn\">+ 新增</button></div><div class=\"list\" id=\"provList\"></div></div>",
      "    <div>",
      "      <div class=\"row\"><label>* 显示名称</label><input id=\"pName\" /></div>",
      "      <div class=\"row\"><label>API 协议</label><select id=\"pProto\"><option value=\"openai-completions\">OpenAI Chat Completions</option><option value=\"openai-responses\">OpenAI Responses</option><option value=\"anthropic-messages\">Anthropic Messages</option></select></div>",
      "      <div class=\"row\"><label>* API 地址</label><input id=\"pUrl\" /></div>",
      "      <div class=\"row\"><span></span><div class=\"hint\" id=\"pEndpoint\"></div></div>",
      "      <div class=\"row\"><label>* API Key</label><div style=\"display:flex;gap:4px\"><input id=\"pKey\" type=\"password\" placeholder=\"存入系统 SecretStorage\" /><button id=\"toggleKeyBtn\" type=\"button\">显示</button></div></div>",
      "      <div class=\"row\"><label>网络代理</label><select id=\"pProxy\"></select></div>",
      "      <div style=\"display:flex; justify-content:space-between; align-items:center; margin-top:12px\">",
      "        <strong>模型列表</strong>",
      "        <div style=\"display:flex; gap:6px\"><button class=\"primary\" id=\"fetchModelsBtn\">获取可用模型</button><button id=\"addModelBtn\">+ 手动添加</button></div>",
      "      </div>",
      "      <table><thead><tr><th>默认</th><th>模型 ID</th><th>显示名</th><th>思考等级</th><th>操作</th></tr></thead><tbody id=\"mBody\"></tbody></table>",
      "      <div class=\"hint\" id=\"mTestOut\" style=\"margin-top:8px\"></div>",
      "    </div>",
      "  </div></div>",
      "  <div class=\"pane\" id=\"p-global\">",
      "    <div style=\"display:flex; justify-content:space-between; margin-bottom:8px\"><span class=\"hint\">支持变量：{{branch}} {{files}} {{diff}} {{project_prompt}}</span><button id=\"resetGlobalBtn\">恢复默认</button></div>",
      "    <textarea id=\"globalPrompt\" rows=\"16\"></textarea>",
      "  </div>",
      "  <div class=\"pane\" id=\"p-project\">",
      "    <p class=\"hint\">当前项目提示词仅对当前工作区生效，生成 Commit 时会与「全局提示词」自动组合使用。</p>",
      "    <label style=\"display:flex; align-items:center; gap:6px; margin-bottom:8px\"><input type=\"checkbox\" id=\"projEnabled\" style=\"width:auto\" /> 为当前项目启用项目提示词</label>",
      "    <textarea id=\"projPrompt\" rows=\"10\" placeholder=\"例如：限定 scope 模块名、携带需求单号等...\"></textarea>",
      "  </div>",
      "  <div class=\"pane\" id=\"p-proxy\">",
      "    <div style=\"display:flex; justify-content:space-between; margin-bottom:8px\"><span class=\"hint\">默认预设 127.0.0.1:7890，保存后在「模型配置」中可选用。</span><button id=\"addProxyBtn\">+ 新增代理</button></div>",
      "    <table><thead><tr><th>名称</th><th>协议</th><th>主机</th><th>端口</th><th>操作</th></tr></thead><tbody id=\"pxBody\"></tbody></table>",
      "    <div class=\"hint\" id=\"pxTestOut\" style=\"margin-top:8px\"></div>",
      "  </div>",
      "  <div class=\"pane\" id=\"p-about\">",
      "    <h3>AIGitMuse — 轻量原生 AI Git Commit 助手</h3>",
      "    <p>支持 IntelliJ IDEA 与 VS Code 双端原生安装、三协议、全局+项目双层提示词、命名代理、JSON 配置选择性导入导出与离线安装。</p>",
      "    <p class=\"hint\">License: MIT · GitHub: https://github.com/wahllllll/AIGitMuse</p>",
      "  </div>",
      "  <div class=\"modal-bg\" id=\"exportModal\"><div class=\"modal\">",
      "    <h4 style=\"margin:0 0 10px\">导出配置（JSON，支持 IDEA / VS Code 互通）</h4>",
      "    <label style=\"display:block; margin:6px 0\"><input type=\"checkbox\" id=\"exAll\" checked style=\"width:auto\" /> 全选所有可导出项</label>",
      "    <label style=\"display:block; margin:6px 0\"><input type=\"checkbox\" id=\"exModels\" checked style=\"width:auto\" /> 模型配置（站点、协议、模型列表、思考等级）</label>",
      "    <label style=\"display:block; margin:6px 0\"><input type=\"checkbox\" id=\"exGlobal\" checked style=\"width:auto\" /> 全局提示词</label>",
      "    <label style=\"display:block; margin:6px 0\"><input type=\"checkbox\" id=\"exProxies\" checked style=\"width:auto\" /> 代理配置</label>",
      "    <label style=\"display:block; margin:6px 0\"><input type=\"checkbox\" id=\"exProject\" style=\"width:auto\" /> 当前项目提示词</label>",
      "    <label style=\"display:block; margin:10px 0 12px\"><input type=\"checkbox\" id=\"exSecrets\" checked style=\"width:auto\" /> 包含 API Key 与代理密码（方便换机迁移）</label>",
      "    <div style=\"display:flex; justify-content:flex-end; gap:8px\"><button id=\"exCancel\">取消</button><button class=\"primary\" id=\"exConfirm\">导出 JSON</button></div>",
      "  </div></div>",
      "  <div class=\"modal-bg\" id=\"importModal\"><div class=\"modal\">",
      "    <h4 style=\"margin:0 0 8px\">导入配置（选择要恢复的项）</h4>",
      "    <div class=\"hint\" id=\"imSummary\" style=\"margin-bottom:8px\"></div>",
      "    <label style=\"display:block; margin:6px 0\"><input type=\"checkbox\" id=\"imModels\" style=\"width:auto\" /> 模型配置</label>",
      "    <label style=\"display:block; margin:6px 0\"><input type=\"checkbox\" id=\"imGlobal\" style=\"width:auto\" /> 全局提示词</label>",
      "    <label style=\"display:block; margin:6px 0\"><input type=\"checkbox\" id=\"imProxies\" style=\"width:auto\" /> 代理配置</label>",
      "    <label style=\"display:block; margin:6px 0\"><input type=\"checkbox\" id=\"imProject\" style=\"width:auto\" /> 当前项目提示词</label>",
      "    <div style=\"margin:10px 0\"><label>导入模式：<select id=\"imMode\" style=\"width:auto\"><option value=\"merge\">合并（保留现有不同站点）</option><option value=\"replace\">覆盖所选项</option></select></label></div>",
      "    <div style=\"display:flex; justify-content:flex-end; gap:8px\"><button id=\"imCancel\">取消</button><button class=\"primary\" id=\"imConfirm\">确认导入</button></div>",
      "  </div></div>",
      "  <div class=\"modal-bg\" id=\"discModal\"><div class=\"modal\">",
      "    <h4 style=\"margin:0 0 8px\">选择要导入的模型</h4>",
      "    <div id=\"discList\" style=\"max-height:260px; overflow:auto; margin-bottom:10px\"></div>",
      "    <div style=\"display:flex; justify-content:flex-end; gap:8px\"><button id=\"discCancel\">取消</button><button class=\"primary\" id=\"discImport\">导入所选</button></div>",
      "  </div></div>",
      "<script>",
      "  const vscode = acquireVsCodeApi();",
      "  let G = null, P = { enabled: false, content: \"\" }, DEFAULT_G = \"\", selProvId = \"\", pendingImport = null;",
      "  const $ = (s) => document.querySelector(s);",
      "  const $$ = (s) => Array.from(document.querySelectorAll(s));",
      "  const PH = { \"openai-completions\": \"https://api.openai.com/v1\", \"openai-responses\": \"https://api.openai.com/v1\", \"anthropic-messages\": \"https://api.anthropic.com\" };",
      "  $$(\".tab\").forEach(b => b.addEventListener(\"click\", () => {",
      "    $$(\".tab\").forEach(x => x.classList.remove(\"active\")); $$(\".pane\").forEach(x => x.classList.remove(\"active\"));",
      "    b.classList.add(\"active\"); $(\"#p-\" + b.dataset.t).classList.add(\"active\");",
      "  }));",
      "  function curProv() { return G.providers.find(p => p.id === selProvId) || G.providers[0]; }",
      "  function updateEndpoint() {",
      "    const p = curProv(); if (!p) return;",
      "    const base = (p.baseUrl || PH[p.protocol]).replace(/\\/+$/, \"\");",
      "    $(\"#pUrl\").placeholder = PH[p.protocol];",
      "    const ep = p.protocol === \"anthropic-messages\" ? (base.endsWith(\"/v1\") ? base + \"/messages\" : base + \"/v1/messages\")",
      "      : p.protocol === \"openai-responses\" ? base + \"/responses\" : base + \"/chat/completions\";",
      "    $(\"#pEndpoint\").textContent = \"最终请求地址：POST \" + ep;",
      "  }",
      "  function render() {",
      "    if (!G) return;",
      "    if (!G.providers.some(p => p.id === selProvId)) selProvId = G.providers[0]?.id || \"\";",
      "    $(\"#provList\").innerHTML = G.providers.map(p => \"<div class=\" + JSON.stringify(\"list-item \" + (p.id === selProvId ? \"active\" : \"\")) + \" data-pid=\" + JSON.stringify(p.id) + \">\" + p.name + \"</div>\").join(\"\");",
      "    $$(\"[data-pid]\").forEach(el => el.addEventListener(\"click\", () => { selProvId = el.dataset.pid; render(); }));",
      "    const p = curProv();",
      "    if (p) {",
      "      $(\"#pName\").value = p.name; $(\"#pProto\").value = p.protocol; $(\"#pUrl\").value = p.baseUrl; $(\"#pKey\").value = p.apiKey || \"\";",
      "      $(\"#pProxy\").innerHTML = \"<option value=\\\"direct\\\">直连</option><option value=\\\"system\\\">系统代理</option>\" + G.proxies.map(x => \"<option value=\" + JSON.stringify(x.id) + \">\" + x.name + \" (\" + x.type + \"://\" + x.host + \":\" + x.port + \")</option>\").join(\"\");",
      "      $(\"#pProxy\").value = p.proxyId || \"direct\";",
      "      updateEndpoint();",
      "      const effs = [\"off\",\"low\",\"medium\",\"high\",\"xhigh\",\"max\"];",
      "      $(\"#mBody\").innerHTML = p.models.map((m, i) => \"<tr><td><input type=\\\"radio\\\" name=\\\"defM\\\" \" + (G.activeProviderId===p.id && G.activeModelId===m.id ? \"checked\" : \"\") + \" data-def=\\\"\" + i + \"\\\" style=\\\"width:auto\\\" /></td><td><input data-mf=\\\"id\\\" data-mi=\\\"\" + i + \"\\\" value=\" + JSON.stringify(m.id) + \" /></td><td><input data-mf=\\\"name\\\" data-mi=\\\"\" + i + \"\\\" value=\" + JSON.stringify(m.name) + \" /></td><td><select data-mf=\\\"effort\\\" data-mi=\\\"\" + i + \"\\\">\" + effs.map(e => \"<option value=\\\"\" + e + \"\\\" \" + (m.effort===e?\"selected\":\"\") + \">\" + e + \"</option>\").join(\"\") + \"</select></td><td><button data-tm=\\\"\" + i + \"\\\">测试</button> <button data-dm=\\\"\" + i + \"\\\">删</button></td></tr>\").join(\"\");",
      "      $$(\"[data-def]\").forEach(r => r.addEventListener(\"change\", () => { G.activeProviderId = p.id; G.activeModelId = p.models[Number(r.dataset.def)].id; }));",
      "      $$(\"[data-mf]\").forEach(inp => inp.addEventListener(\"change\", () => { p.models[Number(inp.dataset.mi)][inp.dataset.mf] = inp.value; }));",
      "      $$(\"[data-tm]\").forEach(b => b.addEventListener(\"click\", () => { if (!checkProviderRequired()) return; const m = p.models[Number(b.dataset.tm)]; $(\"#mTestOut\").textContent = \"正在测试 \" + m.id + \"...\"; vscode.postMessage({ type: \"testModel\", provider: p, modelId: m.id, effort: m.effort, proxies: G.proxies }); }));",
      "      $$(\"[data-dm]\").forEach(b => b.addEventListener(\"click\", () => { p.models.splice(Number(b.dataset.dm), 1); render(); }));",
      "    }",
      "    $(\"#globalPrompt\").value = G.globalPrompt; $(\"#projEnabled\").checked = Boolean(P.enabled); $(\"#projPrompt\").value = P.content || \"\";",
      "    const pts = [\"HTTP\",\"HTTPS\",\"SOCKS5\",\"SOCKS5h\"];",
      "    $(\"#pxBody\").innerHTML = G.proxies.map((x, i) => \"<tr><td><input data-pf=\\\"name\\\" data-pi=\\\"\" + i + \"\\\" value=\" + JSON.stringify(x.name) + \" /></td><td><select data-pf=\\\"type\\\" data-pi=\\\"\" + i + \"\\\">\" + pts.map(t => \"<option value=\\\"\" + t + \"\\\" \" + (x.type===t?\"selected\":\"\") + \">\" + t + \"</option>\").join(\"\") + \"</select></td><td><input data-pf=\\\"host\\\" data-pi=\\\"\" + i + \"\\\" value=\" + JSON.stringify(x.host) + \" /></td><td><input data-pf=\\\"port\\\" data-pi=\\\"\" + i + \"\\\" type=\\\"number\\\" value=\\\"\" + x.port + \"\\\" /></td><td><button data-tp=\\\"\" + i + \"\\\">测速</button> <button data-dp=\\\"\" + i + \"\\\">删</button></td></tr>\").join(\"\");",
      "    $$(\"[data-pf]\").forEach(inp => inp.addEventListener(\"change\", () => { const f = inp.dataset.pf; G.proxies[Number(inp.dataset.pi)][f] = f === \"port\" ? Number(inp.value) : inp.value; }));",
      "    $$(\"[data-tp]\").forEach(b => b.addEventListener(\"click\", () => { const x = G.proxies[Number(b.dataset.tp)]; vscode.postMessage({ type: \"testProxy\", host: x.host, port: x.port }); }));",
      "    $$(\"[data-dp]\").forEach(b => b.addEventListener(\"click\", () => { G.proxies.splice(Number(b.dataset.dp), 1); render(); }));",
      "  }",
      "  $(\"#pName\").addEventListener(\"input\", e => { curProv().name = e.target.value; });",
      "  $(\"#pProto\").addEventListener(\"change\", e => { curProv().protocol = e.target.value; updateEndpoint(); });",
      "  $(\"#pUrl\").addEventListener(\"input\", e => { curProv().baseUrl = e.target.value; updateEndpoint(); });",
      "  $(\"#pKey\").addEventListener(\"input\", e => { curProv().apiKey = e.target.value; });",
      "  $(\"#pProxy\").addEventListener(\"change\", e => { curProv().proxyId = e.target.value; });",
      "  $(\"#globalPrompt\").addEventListener(\"input\", e => { G.globalPrompt = e.target.value; });",
      "  $(\"#resetGlobalBtn\").addEventListener(\"click\", () => { G.globalPrompt = DEFAULT_G; $(\"#globalPrompt\").value = DEFAULT_G; });",
      "  $(\"#projEnabled\").addEventListener(\"change\", e => { P.enabled = e.target.checked; });",
      "  $(\"#projPrompt\").addEventListener(\"input\", e => { P.content = e.target.value; });",
      "  $(\"#addProvBtn\").addEventListener(\"click\", () => { const id = \"prov-\" + Date.now(); G.providers.push({ id, name: \"新站点\", protocol: \"openai-completions\", baseUrl: \"\", proxyId: \"direct\", models: [] }); selProvId = id; render(); });",
      "  function checkProviderRequired() { const p = curProv(); const miss = []; if (!p.name || !p.name.trim()) miss.push(\"显示名称\"); if (!p.baseUrl || !p.baseUrl.trim()) miss.push(\"API 地址\"); if (!p.apiKey || !p.apiKey.trim()) miss.push(\"API Key\"); if (miss.length) { $(\"#mTestOut\").textContent = \"[请先填写必填项] \" + miss.join(\"、\"); return false; } return true; }",
      "  $(\"#toggleKeyBtn\").addEventListener(\"click\", () => { const k = $(\"#pKey\"); const pwd = k.type === \"password\"; k.type = pwd ? \"text\" : \"password\"; $(\"#toggleKeyBtn\").textContent = pwd ? \"隐藏\" : \"显示\"; });",
      "  $(\"#addModelBtn\").addEventListener(\"click\", () => { if (!checkProviderRequired()) return; curProv().models.push({ id: \"model-id\", name: \"新模型\", effort: \"off\" }); render(); });",
      "  $(\"#addProxyBtn\").addEventListener(\"click\", () => { G.proxies.push({ id: \"px-\" + Date.now(), name: \"本地代理\", type: \"HTTP\", host: \"127.0.0.1\", port: 7890 }); render(); });",
      "  $(\"#saveAllBtn\").addEventListener(\"click\", () => vscode.postMessage({ type: \"save\", globalState: G, projectPrompt: P }));",
      "  $(\"#fetchModelsBtn\").addEventListener(\"click\", () => { if (!checkProviderRequired()) return; const p = curProv(); vscode.postMessage({ type: \"discover\", protocol: p.protocol, baseUrl: p.baseUrl, apiKey: p.apiKey || \"\", proxyId: p.proxyId, proxies: G.proxies }); });",
      "  $(\"#openExportBtn\").addEventListener(\"click\", () => $(\"#exportModal\").classList.add(\"show\"));",
      "  $(\"#exCancel\").addEventListener(\"click\", () => $(\"#exportModal\").classList.remove(\"show\"));",
      "  $(\"#exAll\").addEventListener(\"change\", (e) => { [\"exModels\",\"exGlobal\",\"exProxies\",\"exProject\"].forEach(id => $(\"#\" + id).checked = e.target.checked); });",
      "  $(\"#exConfirm\").addEventListener(\"click\", () => { $(\"#exportModal\").classList.remove(\"show\"); vscode.postMessage({ type: \"save\", globalState: G, projectPrompt: P }); vscode.postMessage({ type: \"exportJson\", selection: { models: $(\"#exModels\").checked, globalPrompt: $(\"#exGlobal\").checked, proxies: $(\"#exProxies\").checked, projectPrompt: $(\"#exProject\").checked, includeSecrets: $(\"#exSecrets\").checked } }); });",
      "  $(\"#openImportBtn\").addEventListener(\"click\", () => vscode.postMessage({ type: \"pickImportJson\" }));",
      "  $(\"#imCancel\").addEventListener(\"click\", () => $(\"#importModal\").classList.remove(\"show\"));",
      "  $(\"#imConfirm\").addEventListener(\"click\", () => { if (!pendingImport) return; $(\"#importModal\").classList.remove(\"show\"); vscode.postMessage({ type: \"confirmImport\", payload: pendingImport, selection: { models: $(\"#imModels\").checked, globalPrompt: $(\"#imGlobal\").checked, proxies: $(\"#imProxies\").checked, projectPrompt: $(\"#imProject\").checked }, mode: $(\"#imMode\").value }); });",
      "  $(\"#discCancel\").addEventListener(\"click\", () => $(\"#discModal\").classList.remove(\"show\"));",
      "  $(\"#discImport\").addEventListener(\"click\", () => { const p = curProv(); const exists = new Set(p.models.map(m => m.id)); $$(\"[data-disc-id]:checked\").forEach(c => { if (!exists.has(c.dataset.discId)) p.models.push({ id: c.dataset.discId, name: c.dataset.discName, effort: \"off\" }); }); $(\"#discModal\").classList.remove(\"show\"); render(); });",
      "  window.addEventListener(\"message\", ({ data }) => {",
      "    if (data.type === \"state\") { G = data.globalState; P = data.projectPrompt; DEFAULT_G = data.defaultGlobalPrompt; render(); }",
      "    if (data.type === \"testModelResult\") $(\"#mTestOut\").textContent = data.ok ? (\"[OK] \" + data.modelId + \" 响应 \" + data.reply + \" (\" + data.ms + \"ms)\") : (\"[失败] \" + data.error);",
      "    if (data.type === \"testProxyResult\") $(\"#pxTestOut\").textContent = data.ok ? (\"[连通] TCP 握手成功 (\" + data.ms + \"ms)\") : (\"[不可达] \" + data.error);",
      "    if (data.type === \"discoverResult\") { if (!data.ok) { $(\"#mTestOut\").textContent = \"[拉取失败] \" + data.error; return; } $(\"#discList\").innerHTML = data.models.map(m => \"<label style=\\\"display:block;padding:4px 0\\\"><input type=\\\"checkbox\\\" data-disc-id=\" + JSON.stringify(m.id) + \" data-disc-name=\" + JSON.stringify(m.name) + \" style=\\\"width:auto\\\" /> \" + m.id + \"</label>\").join(\"\"); $(\"#discModal\").classList.add(\"show\"); }",
      "    if (data.type === \"importFileParsed\") { pendingImport = data.payload; const s = data.payload.sections || {}; $(\"#imSummary\").textContent = \"来源：\" + data.payload.sourceIde + \" · 导出时间：\" + data.payload.exportedAt; const setBox = (id, has) => { $(\"#\" + id).disabled = !has; $(\"#\" + id).checked = has; }; setBox(\"imModels\", Boolean(s.models)); setBox(\"imGlobal\", typeof s.globalPrompt === \"string\"); setBox(\"imProxies\", Array.isArray(s.proxies)); setBox(\"imProject\", Boolean(s.projectPrompt)); $(\"#importModal\").classList.add(\"show\"); }",
      "  });",
      "  vscode.postMessage({ type: \"load\" });",
      "</script></body></html>"
    ].join("\n");
  }
}
