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
