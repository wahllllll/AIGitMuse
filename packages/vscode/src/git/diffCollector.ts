import { execFile } from "node:child_process";
import { promisify } from "node:util";
import * as fs from "node:fs";
import * as path from "node:path";

const execFileAsync = promisify(execFile);

const IGNORED_PATTERNS = [
  /(^|\/)package-lock\.json$/i,
  /(^|\/)yarn\.lock$/i,
  /(^|\/)pnpm-lock\.yaml$/i,
  /\.min\.(js|css)$/i,
  /\.map$/i,
  /\.(png|jpg|jpeg|gif|webp|ico|pdf|zip|jar|vsix|exe|dll|woff2?)$/i
];

export interface CollectedDiff {
  branch: string;
  fileSummary: string;
  diffText: string;
  counts: { added: number; modified: number; deleted: number; renamed: number };
}

async function runGit(cwd: string, args: string[]): Promise<string> {
  try {
    const { stdout } = await execFileAsync("git", args, { cwd, maxBuffer: 10 * 1024 * 1024, encoding: "utf8" });
    return stdout;
  } catch {
    return "";
  }
}

const NOISY_COMMIT_RE = /^(wip|tmp|temp|test|testing|fix|fixed|bugfix|update|updated|modify|modified|commit|init|initial commit|misc|save|backup|draft|asdf|123+|aaa+|merge\b.*|revert\b.*)\s*\.?$/i;
const SENSITIVE_FILE_RE = /(^|\/)(\.env(\.(?!example$|sample$|template$)[^\/]+)?|id_rsa|id_ed25519|credentials\.json|secrets?\.(json|ya?ml|properties|txt)|.*\.(pem|key|p12|pfx))$/i;
const SECRET_VALUE_RE = /(sk-ant-[A-Za-z0-9_-]{16,}|sk-[A-Za-z0-9_-]{20,}|ghp_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,}|AKIA[0-9A-Z]{16}|ovsxat_[A-Za-z0-9_-]{16,}|-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----)/;
const DEBUG_LOG_RE = /(System\.out\.print(?:ln|f)?\s*\(|console\.log\s*\(|\bdebugger\s*;|\.printStackTrace\s*\(\s*\))/;

export function isNoisyCommitSubject(subject: string): boolean {
  const t = subject.trim();
  if (t.length < 6) return true;
  return NOISY_COMMIT_RE.test(t);
}

export function filterCommitSubjects(rawLines: string[], limit = 10): string[] {
  const safeLimit = Math.max(1, Math.min(50, Math.floor(limit || 10)));
  const seen = new Set<string>();
  const out: string[] = [];
  for (const line of rawLines) {
    const clean = line.trim();
    if (!clean || isNoisyCommitSubject(clean)) continue;
    const norm = clean.length > 200 ? clean.slice(0, 200) + "..." : clean;
    if (!seen.has(norm)) {
      seen.add(norm);
      out.push(norm);
      if (out.length >= safeLimit) break;
    }
  }
  return out;
}

export function scanPreCommitRisks(fileSummary: string, diffText: string): string[] {
  const warnings: string[] = [];

  const sensitiveFiles: string[] = [];
  for (const line of fileSummary.split(/\r?\n/)) {
    const t = line.trim();
    if (!t || t.startsWith("[DELETED]")) continue;
    const idx = t.indexOf("] ");
    const fp = idx >= 0 ? t.slice(idx + 2).trim() : "";
    if (fp && SENSITIVE_FILE_RE.test(fp)) sensitiveFiles.push(fp);
  }
  if (sensitiveFiles.length > 0) {
    const sample = sensitiveFiles.slice(0, 3).join(", ") + (sensitiveFiles.length > 3 ? "..." : "");
    warnings.push(`敏感文件（${sample}）`);
  }

  let secretHits = 0;
  let debugHits = 0;
  let currentIsTest = false;
  for (const line of diffText.split(/\r?\n/)) {
    if (line.startsWith("### [")) {
      const lower = line.toLowerCase();
      currentIsTest = lower.includes("/test/") || lower.includes("\\test\\") ||
        lower.includes(".test.") || lower.includes(".spec.") || lower.endsWith("test.kt") || lower.endsWith("test.java");
      continue;
    }
    if (!line.startsWith("+") || line.startsWith("+++")) continue;
    const added = line.slice(1);
    if (SECRET_VALUE_RE.test(added)) secretHits++;
    if (!currentIsTest && DEBUG_LOG_RE.test(added)) debugHits++;
  }
  if (secretHits > 0) warnings.push(`疑似硬编码密钥/Token（${secretHits} 处）`);
  if (debugHits > 0) warnings.push(`调试输出残留 console.log / System.out（${debugHits} 处）`);
  return warnings;
}

export async function collectRecentCommitMessages(repoRoot: string, limit = 10, onlyMyCommits = false): Promise<string[]> {
  const safeLimit = Math.max(1, Math.min(50, Math.floor(limit || 10)));
  const fetchCount = Math.min(safeLimit * 3, 120);
  let authorFilter = "";
  if (onlyMyCommits) {
    authorFilter = (await runGit(repoRoot, ["config", "--get", "user.email"])).trim()
      || (await runGit(repoRoot, ["config", "--get", "user.name"])).trim();
  }
  const baseArgs = ["-n", String(fetchCount), "--pretty=format:%s"];
  if (authorFilter) baseArgs.push(`--author=${authorFilter}`);

  const noMerge = (await runGit(repoRoot, ["log", "--no-merges", ...baseArgs])).trim();
  const raw = noMerge || (await runGit(repoRoot, ["log", ...baseArgs])).trim();
  if (!raw) return [];
  return filterCommitSubjects(raw.split(/\r?\n/), safeLimit);
}

export async function collectGitDiff(repoRoot: string, maxChars = 24000): Promise<CollectedDiff | null> {
  const branch = (await runGit(repoRoot, ["rev-parse", "--abbrev-ref", "HEAD"])).trim() || "HEAD";
  // Prefer staged changes; if nothing staged, check working tree so user is prompted cleanly or assisted
  const stagedRaw = (await runGit(repoRoot, ["diff", "--cached", "--name-status"])).trim();
  const useStaged = stagedRaw.length > 0;
  const statusRaw = useStaged
    ? stagedRaw
    : (await runGit(repoRoot, ["status", "--porcelain"])).trim();

  if (!statusRaw) return null;

  const entries: Array<{ kind: "ADDED" | "MODIFIED" | "DELETED" | "RENAMED"; filePath: string }> = [];
  const counts = { added: 0, modified: 0, deleted: 0, renamed: 0 };

  for (const line of statusRaw.split(/\r?\n/).filter(Boolean)) {
    if (useStaged) {
      const parts = line.split(/\t+/);
      const code = parts[0] || "";
      const filePath = parts[parts.length - 1] || "";
      if (!filePath) continue;
      if (code.startsWith("A")) { entries.push({ kind: "ADDED", filePath }); counts.added++; }
      else if (code.startsWith("D")) { entries.push({ kind: "DELETED", filePath }); counts.deleted++; }
      else if (code.startsWith("R")) { entries.push({ kind: "RENAMED", filePath }); counts.renamed++; }
      else { entries.push({ kind: "MODIFIED", filePath }); counts.modified++; }
    } else {
      const code = line.slice(0, 2);
      const filePath = line.slice(3).trim().replace(/^"|"$/g, "");
      if (!filePath) continue;
      if (code.includes("?") || code.includes("A")) { entries.push({ kind: "ADDED", filePath }); counts.added++; }
      else if (code.includes("D")) { entries.push({ kind: "DELETED", filePath }); counts.deleted++; }
      else if (code.includes("R")) { entries.push({ kind: "RENAMED", filePath }); counts.renamed++; }
      else { entries.push({ kind: "MODIFIED", filePath }); counts.modified++; }
    }
  }

  if (entries.length === 0) return null;

  const fileSummary = entries.map((e) => `[${e.kind}] ${e.filePath}`).join("\n");
  const budgetPerFile = Math.max(1200, Math.floor(maxChars / Math.max(1, entries.length)));
  const sections: string[] = [];
  let totalLen = 0;

  for (const entry of entries) {
    if (IGNORED_PATTERNS.some((re) => re.test(entry.filePath))) {
      sections.push(`### [${entry.kind}] ${entry.filePath} (binary/lockfile skipped)`);
      continue;
    }
    let chunk = "";
    if (entry.kind === "ADDED") {
      chunk = useStaged
        ? await runGit(repoRoot, ["diff", "--cached", "HEAD", "--", entry.filePath])
        : "";
      if (!chunk) {
        try {
          const content = fs.readFileSync(path.join(repoRoot, entry.filePath), "utf8");
          chunk = `--- /dev/null\n+++ b/${entry.filePath}\n` + content.split(/\r?\n/).slice(0, 120).map((l) => `+${l}`).join("\n");
        } catch {
          chunk = "(new file content unreadable)";
        }
      }
    } else if (entry.kind === "DELETED") {
      chunk = await runGit(repoRoot, useStaged ? ["diff", "--cached", "HEAD", "--", entry.filePath] : ["diff", "HEAD", "--", entry.filePath]);
      if (chunk.length > 2000) {
        chunk = chunk.slice(0, 1800) + `\n... (deleted file truncated, total ${chunk.length} chars)`;
      }
    } else {
      chunk = await runGit(repoRoot, useStaged ? ["diff", "--cached", "-U3", "--", entry.filePath] : ["diff", "-U3", "--", entry.filePath]);
    }

    if (chunk.length > budgetPerFile) {
      chunk = chunk.slice(0, budgetPerFile) + `\n... (truncated ${chunk.length - budgetPerFile} chars)`;
    }
    if (totalLen + chunk.length > maxChars) {
      const remain = Math.max(0, maxChars - totalLen);
      if (remain > 200) sections.push(`### [${entry.kind}] ${entry.filePath}\n${chunk.slice(0, remain)}\n... (budget reached)`);
      break;
    }
    totalLen += chunk.length;
    sections.push(`### [${entry.kind}] ${entry.filePath}\n${chunk}`);
  }

  return { branch, fileSummary, diffText: sections.join("\n\n"), counts };
}
