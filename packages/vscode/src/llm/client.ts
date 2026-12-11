import { fetch as undiciFetch } from "undici";
import type { ApiProtocol, ProviderConfig, ProxyConfig, ThinkingEffort } from "../types";
import {
  buildChatRequest,
  buildDiscoveryHeaders,
  cleanCommitMessage,
  computeModelsEndpoint,
  extractNonStreamText,
  extractSseDelta,
  isLocalBaseUrl
} from "./protocols";
import { createDispatcher } from "./proxy";

export interface DiscoveredModel {
  id: string;
  name: string;
}

export async function discoverModels(
  protocol: ApiProtocol,
  baseUrl: string,
  apiKey: string,
  proxyId: string,
  proxies: ProxyConfig[]
): Promise<{ ok: boolean; models: DiscoveredModel[]; ms: number; error?: string }> {
  if (!apiKey.trim() && !isLocalBaseUrl(baseUrl)) return { ok: false, models: [], ms: 0, error: "缺少 API Key，无法拉取模型列表" };
  const t0 = Date.now();
  try {
    const dispatcher = createDispatcher(proxyId, proxies);
    const url = computeModelsEndpoint(protocol, baseUrl);
    const res = await undiciFetch(url, {
      method: "GET",
      headers: buildDiscoveryHeaders(protocol, apiKey.trim()),
      dispatcher,
      signal: AbortSignal.timeout(20000)
    });
    const text = await res.text();
    const ms = Date.now() - t0;
    if (!res.ok) {
      return { ok: false, models: [], ms, error: `HTTP ${res.status}: ${text.slice(0, 180)}` };
    }
    const j: any = JSON.parse(text);
    const rawList = Array.isArray(j) ? j : Array.isArray(j.data) ? j.data : Array.isArray(j.models) ? j.models : [];
    const models: DiscoveredModel[] = rawList
      .map((item: any) => {
        const id = String(item?.id ?? item?.model ?? item?.name ?? "").trim();
        if (!id) return null;
        return { id, name: String(item?.display_name ?? item?.displayName ?? item?.name ?? id) };
      })
      .filter(Boolean);
    return { ok: true, models, ms };
  } catch (e: any) {
    return { ok: false, models: [], ms: Date.now() - t0, error: e?.cause?.message || e?.message || String(e) };
  }
}

export async function testModelChat(
  provider: ProviderConfig,
  modelId: string,
  effort: ThinkingEffort,
  proxies: ProxyConfig[]
): Promise<{ ok: boolean; ms: number; reply?: string; error?: string }> {
  if (!provider.apiKey?.trim() && !isLocalBaseUrl(provider.baseUrl)) return { ok: false, ms: 0, error: "缺少 API Key" };
  const t0 = Date.now();
  try {
    const dispatcher = createDispatcher(provider.proxyId, proxies);
    const req = buildChatRequest({
      protocol: provider.protocol,
      baseUrl: provider.baseUrl,
      apiKey: (provider.apiKey || "").trim(),
      model: modelId,
      prompt: "Reply OK",
      effort,
      stream: false,
      maxTokens: 64
    });
    const res = await undiciFetch(req.url, {
      method: "POST",
      headers: req.headers,
      body: JSON.stringify(req.body),
      dispatcher,
      signal: AbortSignal.timeout(30000)
    });
    const text = await res.text();
    const ms = Date.now() - t0;
    if (!res.ok) {
      const hint = res.status === 401 || res.status === 403
        ? "API Key 无效或无该模型权限"
        : res.status === 404
          ? "接口 404，请检查 API 协议与 /v1 路径"
          : text.slice(0, 160);
      return { ok: false, ms, error: `HTTP ${res.status}：${hint}` };
    }
    const payload = JSON.parse(text);
    const reply = extractNonStreamText(provider.protocol, payload).trim() || "OK";
    return { ok: true, ms, reply: reply.slice(0, 80) };
  } catch (e: any) {
    return { ok: false, ms: Date.now() - t0, error: e?.cause?.message || e?.message || String(e) };
  }
}

export async function streamCommitGeneration(params: {
  provider: ProviderConfig;
  modelId: string;
  effort: ThinkingEffort;
  prompt: string;
  proxies: ProxyConfig[];
  signal: AbortSignal;
  onUpdate: (fullCleanText: string) => void;
}): Promise<string> {
  const { provider, modelId, effort, prompt, proxies, signal, onUpdate } = params;
  if (!provider.apiKey?.trim() && !isLocalBaseUrl(provider.baseUrl)) {
    throw new Error(`站点「${provider.name}」未配置 API Key，请先在 AIGitMuse 设置中填写。`);
  }
  const dispatcher = createDispatcher(provider.proxyId, proxies);
  const req = buildChatRequest({
    protocol: provider.protocol,
    baseUrl: provider.baseUrl,
    apiKey: (provider.apiKey || "").trim(),
    model: modelId,
    prompt,
    effort,
    stream: true,
    maxTokens: 1024
  });
  const res = await undiciFetch(req.url, {
    method: "POST",
    headers: req.headers,
    body: JSON.stringify(req.body),
    dispatcher,
    signal
  });
  if (!res.ok) {
    const errText = await res.text();
    throw new Error(`模型请求失败 HTTP ${res.status}: ${errText.slice(0, 200)}`);
  }
  const contentType = res.headers.get("content-type") || "";
  if (!contentType.includes("text/event-stream") || !res.body) {
    const payload = await res.json();
    const final = cleanCommitMessage(extractNonStreamText(provider.protocol, payload));
    onUpdate(final);
    return final;
  }

  const reader = res.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  let accumulated = "";
  let lastEmit = 0;

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const lines = buffer.split(/\r?\n/);
    buffer = lines.pop() ?? "";
    for (const line of lines) {
      const trimmed = line.trim();
      if (!trimmed.startsWith("data:")) continue;
      const data = trimmed.slice(5).trim();
      if (!data || data === "[DONE]") continue;
      try {
        const delta = extractSseDelta(provider.protocol, JSON.parse(data));
        if (delta) {
          accumulated += delta;
          const now = Date.now();
          if (now - lastEmit >= 50) {
            lastEmit = now;
            onUpdate(cleanCommitMessage(accumulated));
          }
        }
      } catch {
        // ignore partial/non-JSON keepalive comments
      }
    }
  }
  const final = cleanCommitMessage(accumulated);
  onUpdate(final);
  return final;
}
