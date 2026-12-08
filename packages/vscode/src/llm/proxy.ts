import { ProxyAgent } from "undici";
import * as net from "node:net";
import type { ProxyConfig } from "../types";

export function formatProxyUrl(proxy: ProxyConfig): string {
  const scheme = proxy.type === "HTTPS" ? "https" : proxy.type === "HTTP" ? "http" : proxy.type.toLowerCase();
  const auth = proxy.username
    ? `${encodeURIComponent(proxy.username)}:${encodeURIComponent(proxy.password || "")}@`
    : "";
  return `${scheme}://${auth}${proxy.host}:${proxy.port}`;
}

export function createDispatcher(proxyId: string, proxies: ProxyConfig[]): any | undefined {
  if (!proxyId || proxyId === "direct") return undefined;
  if (proxyId === "system") {
    const envUrl = process.env.HTTPS_PROXY || process.env.https_proxy || process.env.HTTP_PROXY || process.env.http_proxy;
    return envUrl ? new ProxyAgent(envUrl) : undefined;
  }
  const found = proxies.find((p) => p.id === proxyId);
  if (!found) {
    throw new Error(`未找到绑定的代理配置 (${proxyId})，已拒绝静默回退直连，请检查代理设置。`);
  }
  if (found.type === "HTTP" || found.type === "HTTPS") {
    return new ProxyAgent(formatProxyUrl(found));
  }
  // Undici 7 supports Socks5ProxyAgent if present; otherwise fail explicitly with clear guidance
  const undiciMod: any = require("undici");
  if (typeof undiciMod.Socks5ProxyAgent === "function") {
    return new undiciMod.Socks5ProxyAgent(formatProxyUrl(found));
  }
  throw new Error(`当前运行环境未启用 SOCKS5 Agent，请将代理「${found.name}」切换为 HTTP 端口（如 Clash 7890）或升级 Node/undici。`);
}

export function testProxyTcp(host: string, port: number, timeoutMs = 4000): Promise<{ ok: boolean; ms: number; error?: string }> {
  return new Promise((resolve) => {
    const t0 = Date.now();
    const sock = net.connect({ host, port });
    sock.setTimeout(timeoutMs);
    sock.once("connect", () => {
      const ms = Date.now() - t0;
      sock.destroy();
      resolve({ ok: true, ms });
    });
    sock.once("timeout", () => {
      sock.destroy();
      resolve({ ok: false, ms: Date.now() - t0, error: `连接超时 (${timeoutMs}ms)` });
    });
    sock.once("error", (err) => {
      sock.destroy();
      resolve({ ok: false, ms: Date.now() - t0, error: err.message });
    });
  });
}
