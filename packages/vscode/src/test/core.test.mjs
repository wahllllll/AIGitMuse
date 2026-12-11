import { createRequire } from "node:module";
const require = createRequire(import.meta.url);
import test from "node:test";
import assert from "node:assert/strict";
import esbuild from "esbuild";

async function loadTs(entry) {
  const res = await esbuild.build({ entryPoints: [entry], bundle: true, write: false, format: "cjs", platform: "node" });
  const mod = { exports: {} };
  new Function("exports", "require", "module", res.outputFiles[0].text)(mod.exports, require, mod);
  return mod.exports;
}

test("3 API protocol endpoints & reasoning effort payloads", async () => {
  const proto = await loadTs("src/llm/protocols.ts");
  assert.equal(proto.computeChatEndpoint("openai-completions", "https://api.deepseek.com/v1/"), "https://api.deepseek.com/v1/chat/completions");
  assert.equal(proto.computeChatEndpoint("openai-responses", "https://api.openai.com/v1"), "https://api.openai.com/v1/responses");
  assert.equal(proto.computeChatEndpoint("anthropic-messages", "https://api.anthropic.com"), "https://api.anthropic.com/v1/messages");
  assert.equal(proto.computeChatEndpoint("anthropic-messages", "https://api.anthropic.com/v1"), "https://api.anthropic.com/v1/messages");

  const r1 = proto.buildChatRequest({ protocol: "openai-completions", baseUrl: "https://api.openai.com/v1", apiKey: "k", model: "m", prompt: "hi", effort: "high", stream: true });
  assert.equal(r1.body.reasoning_effort, "high");

  const r2 = proto.buildChatRequest({ protocol: "openai-responses", baseUrl: "https://api.openai.com/v1", apiKey: "k", model: "m", prompt: "hi", effort: "low", stream: true });
  assert.deepEqual(r2.body.reasoning, { effort: "low" });

  const r3 = proto.buildChatRequest({ protocol: "anthropic-messages", baseUrl: "https://api.anthropic.com", apiKey: "k", model: "m", prompt: "hi", effort: "medium", stream: false });
  assert.deepEqual(r3.body.thinking, { type: "enabled", budget_tokens: 4096 });
  assert.ok(r3.body.max_tokens >= 5120);
});

test("commit output cleaner strips markdown fences and preambles", async () => {
  const proto = await loadTs("src/llm/protocols.ts");
  const raw = "以下是生成的 Commit Message：\n```text\nfeat(commit): 支持配置导入导出\n\n- 支持勾选模块导出 JSON\n```";
  assert.equal(proto.cleanCommitMessage(raw), "feat(commit): 支持配置导入导出\n\n- 支持勾选模块导出 JSON");
});

test("selective JSON config export & import (models-only, models+prompt, full with secrets)", async () => {
  const transfer = await loadTs("src/config/transfer.ts");
  let memGlobal = {
    activeProviderId: "p1",
    activeModelId: "deepseek-chat",
    providers: [{ id: "p1", name: "DeepSeek", protocol: "openai-completions", baseUrl: "https://api.deepseek.com/v1", proxyId: "px1", apiKey: "sk-secret", models: [{ id: "deepseek-chat", name: "V3.2", effort: "off" }] }],
    globalPrompt: "GLOBAL_PROMPT_CUSTOM",
    proxies: [{ id: "px1", name: "Clash", type: "HTTP", host: "127.0.0.1", port: 7890, password: "pw" }],
    maxDiffChars: 24000
  };
  let memProj = { enabled: true, content: "PROJ_RULE", learnCommitStyle: true, commitHistoryCount: 20, onlyMyCommits: true, promptSupplementalInfo: true, preCommitCheck: false };
  const storeA = {
    getGlobalState: async (sec) => JSON.parse(JSON.stringify(sec ? memGlobal : {
      ...memGlobal,
      providers: memGlobal.providers.map(({ apiKey, ...r }) => r),
      proxies: memGlobal.proxies.map(({ password, ...r }) => r)
    })),
    saveGlobalState: async (s) => { memGlobal = s; },
    getProjectPrompt: () => memProj,
    saveProjectPrompt: async (p) => { memProj = p; }
  };

  const partial = await transfer.buildExportPayload(storeA, { models: true, globalPrompt: false, proxies: true, projectPrompt: false, includeSecrets: false }, "vscode");
  assert.ok(partial.sections.models);
  assert.equal(partial.sections.models.providers[0].apiKey, undefined);
  assert.equal(partial.sections.globalPrompt, undefined);
  assert.ok(partial.sections.proxies);
  assert.equal(partial.sections.proxies[0].password, undefined);

  const full = await transfer.buildExportPayload(storeA, { models: true, globalPrompt: true, proxies: true, projectPrompt: true, includeSecrets: true }, "vscode");
  const parsed = transfer.parseImportPayload(JSON.stringify(full));

  let memB = { activeProviderId: "", activeModelId: "", providers: [], globalPrompt: "OLD", proxies: [], maxDiffChars: 24000 };
  let projB = { enabled: false, content: "" };
  const storeB = {
    getGlobalState: async () => JSON.parse(JSON.stringify(memB)),
    saveGlobalState: async (s) => { memB = s; },
    getProjectPrompt: () => projB,
    saveProjectPrompt: async (p) => { projB = p; }
  };
  const res = await transfer.applyImportPayload(storeB, parsed, { models: true, globalPrompt: true, proxies: true, projectPrompt: true }, "replace");
  assert.equal(res.importedSections.length, 4);
  assert.equal(memB.providers[0].apiKey, "sk-secret");
  assert.equal(memB.globalPrompt, "GLOBAL_PROMPT_CUSTOM");
  assert.equal(memB.proxies[0].password, "pw");
  assert.equal(projB.content, "PROJ_RULE");
  assert.equal(projB.learnCommitStyle, true);
  assert.equal(projB.commitHistoryCount, 20);
  assert.equal(projB.onlyMyCommits, true);
  assert.equal(projB.promptSupplementalInfo, true);
  assert.equal(projB.preCommitCheck, false);
});

test("composePrompt injects recent commits and supplemental info when provided", async () => {
  const proto = await loadTs("src/llm/protocols.ts");
  const out = proto.composePrompt(
    proto.DEFAULT_GLOBAL_PROMPT,
    { enabled: false, content: "" },
    {
      branch: "feat/order",
      files: "[MODIFIED] order.ts",
      diff: "+const ok = true;",
      recentCommits: [
        "feat(order):[新增] [TS202609140017]MEGA 订单：支持批量导出",
        "fix(order):[修复] [TS202609140012]MEGA 订单：修复分页统计偏差"
      ],
      supplementalInfo: "TS202609140018 修复导出空指针问题"
    }
  );
  assert.ok(out.includes("当前项目近期提交记录（共 2 条"));
  assert.ok(out.includes("1. feat(order):[新增] [TS202609140017]MEGA 订单：支持批量导出"));
  assert.ok(out.includes("本次提交补充描述信息"));
  assert.ok(out.includes("TS202609140018 修复导出空指针问题"));

  const minimal = proto.composePrompt(
    "Branch={{branch}}\n{{recent_commits}}\n{{supplemental_info}}",
    { enabled: false, content: "" },
    { branch: "main", files: "", diff: "" }
  );
  assert.equal(minimal, "Branch=main");

  const polished = proto.composePrompt(
    proto.DEFAULT_GLOBAL_PROMPT,
    { enabled: false, content: "" },
    {
      branch: "fix/npe",
      files: "[MODIFIED] export.ts",
      diff: "+if (!x) return;",
      supplementalInfo: "TS202609140099",
      existingDraft: "修复空指针",
      styleOverride: "gitmoji"
    }
  );
  assert.ok(polished.includes("当前输入框已有草稿"));
  assert.ok(polished.includes("修复空指针"));
  assert.ok(polished.includes("Gitmoji 表情风"));
  assert.equal(proto.PROMPT_STYLE_PRESETS.length, 5);
});

test("commit history noise filter and pre-commit risk scanner", async () => {
  const dc = await loadTs("src/git/diffCollector.ts");
  const filtered = dc.filterCommitSubjects([
    "wip",
    "123",
    "update",
    "Merge branch 'main' into dev",
    "feat(order):[新增] [TS202609140017]MEGA 订单：支持批量导出",
    "feat(order):[新增] [TS202609140017]MEGA 订单：支持批量导出",
    "fix(auth): 修复令牌刷新竞态问题"
  ], 10);
  assert.equal(filtered.length, 2);
  assert.ok(filtered[0].includes("TS202609140017"));

  const fakeKey = "sk-" + "abcdefghijklmnopqrstuvwxyz1234";
  const risks = dc.scanPreCommitRisks(
    "[ADDED] .env.local\n[MODIFIED] src/app.ts\n[ADDED] .env.example",
    "### [MODIFIED] src/app.ts\n+const key = \"" + fakeKey + "\";\n+console.log(\"debug\");\n-System.out.println(\"old\");"
  );
  assert.equal(risks.length, 3);
  assert.ok(risks[0].includes(".env.local") && !risks[0].includes(".env.example"));
  assert.ok(risks[1].includes("疑似硬编码密钥"));
  assert.ok(risks[2].includes("调试输出残留"));

  const clean = dc.scanPreCommitRisks("[MODIFIED] src/ok.ts\n[DELETED] .env.local", "### [MODIFIED] src/ok.ts\n+const ok = true;");
  assert.equal(clean.length, 0);

  const proto = await loadTs("src/llm/protocols.ts");
  assert.equal(proto.isLocalBaseUrl("http://127.0.0.1:11434/v1"), true);
  assert.equal(proto.isLocalBaseUrl("http://localhost:1234/v1"), true);
  assert.equal(proto.isLocalBaseUrl("https://api.openai.com/v1"), false);
  assert.ok(proto.PROVIDER_PRESETS.length >= 8);
  const localReq = proto.buildChatRequest({ protocol: "openai-completions", baseUrl: "http://127.0.0.1:11434/v1", apiKey: "", model: "qwen2.5-coder:7b", prompt: "hi", effort: "off", stream: true });
  assert.equal(localReq.headers.authorization, undefined);
});
