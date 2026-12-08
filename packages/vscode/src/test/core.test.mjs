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
  let memProj = { enabled: true, content: "PROJ_RULE" };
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
});
