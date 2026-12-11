package com.aigitmuse.git

import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.vcs.changes.Change
import com.intellij.openapi.vfs.VirtualFile
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler
import git4idea.repo.GitRepositoryManager
import java.nio.charset.StandardCharsets

enum class ChangeKind { ADDED, MODIFIED, DELETED, RENAMED }

data class CollectedDiff(
    val branch: String,
    val fileSummary: String,
    val diffText: String,
    val fileCount: Int,
    val added: Int,
    val modified: Int,
    val deleted: Int,
    val renamed: Int
)

object GitDiffCollector {
    private val LOG = Logger.getInstance(GitDiffCollector::class.java)
    private val IGNORED_REGEX = Regex(
        "(^|/)(package-lock\\.json|yarn\\.lock|pnpm-lock\\.yaml)$|\\.(min\\.js|min\\.css|map|png|jpg|jpeg|gif|webp|ico|pdf|zip|jar|vsix|exe|dll|woff2?)$",
        RegexOption.IGNORE_CASE
    )

    fun collect(
        project: Project,
        changes: Collection<Change>,
        unversioned: Collection<VirtualFile>,
        maxDiffChars: Int
    ): CollectedDiff? {
        if (changes.isEmpty() && unversioned.isEmpty()) return null

        val repo = GitRepositoryManager.getInstance(project).repositories.firstOrNull()
        val root = repo?.root
        val branch = repo?.currentBranchName ?: "HEAD"

        data class Item(val kind: ChangeKind, val path: String, val change: Change?, val vf: VirtualFile?)

        val items = mutableListOf<Item>()
        var added = 0; var modified = 0; var deleted = 0; var renamed = 0

        for (c in changes) {
            val path = c.afterRevision?.file?.path ?: c.beforeRevision?.file?.path ?: continue
            val rel = root?.path?.let { path.removePrefix(it).trimStart('/', '\\') } ?: path
            val kind = when (c.type) {
                Change.Type.NEW -> { added++; ChangeKind.ADDED }
                Change.Type.DELETED -> { deleted++; ChangeKind.DELETED }
                Change.Type.MOVED -> { renamed++; ChangeKind.RENAMED }
                else -> { modified++; ChangeKind.MODIFIED }
            }
            items.add(Item(kind, rel, c, null))
        }
        for (vf in unversioned) {
            if (vf.isDirectory) continue
            val rel = root?.path?.let { vf.path.removePrefix(it).trimStart('/', '\\') } ?: vf.path
            added++
            items.add(Item(ChangeKind.ADDED, rel, null, vf))
        }
        if (items.isEmpty()) return null

        val summary = items.joinToString("\n") { "[${it.kind}] ${it.path}" }
        val budgetPerFile = maxOf(1200, maxDiffChars / maxOf(1, items.size))
        val sb = StringBuilder()

        for (item in items) {
            if (IGNORED_REGEX.containsMatchIn(item.path)) {
                sb.append("### [${item.kind}] ${item.path} (binary/lockfile skipped)\n\n")
                continue
            }
            var chunk = when (item.kind) {
                ChangeKind.ADDED -> {
                    val cached = if (root != null) runGitDiff(project, root, listOf("--cached", "HEAD", "--", item.path)) else ""
                    if (cached.isNotBlank()) cached
                    else {
                        val content = item.vf?.let {
                            runCatching { String(it.contentsToByteArray(), StandardCharsets.UTF_8) }.getOrNull()
                        } ?: item.change?.afterRevision?.content.orEmpty()
                        "--- /dev/null\n+++ b/${item.path}\n" + content.lines().take(120).joinToString("\n") { "+$it" }
                    }
                }
                ChangeKind.DELETED -> {
                    val del = if (root != null) runGitDiff(project, root, listOf("HEAD", "--", item.path)) else ""
                    val raw = del.ifBlank { item.change?.beforeRevision?.content.orEmpty() }
                    if (raw.length > 2000) raw.take(1800) + "\n... (deleted file truncated, total ${raw.length} chars)" else raw
                }
                else -> {
                    val std = if (root != null) runGitDiff(project, root, listOf("-U3", "--", item.path)) else ""
                    if (std.isNotBlank()) std
                    else {
                        val before = item.change?.beforeRevision?.content.orEmpty().take(800)
                        val after = item.change?.afterRevision?.content.orEmpty().take(800)
                        "--- a/${item.path}\n$before\n+++ b/${item.path}\n$after"
                    }
                }
            }
            if (chunk.length > budgetPerFile) {
                chunk = chunk.take(budgetPerFile) + "\n... (truncated ${chunk.length - budgetPerFile} chars)"
            }
            if (sb.length + chunk.length > maxDiffChars) {
                val remain = maxDiffChars - sb.length
                if (remain > 200) sb.append("### [${item.kind}] ${item.path}\n").append(chunk.take(remain)).append("\n... (budget reached)\n")
                break
            }
            sb.append("### [${item.kind}] ${item.path}\n").append(chunk).append("\n\n")
        }

        val diffText = sb.toString().trim()
        LOG.info("AIGitMuse collected ${items.size} files (+$added ~$modified -$deleted R$renamed), diffChars=${diffText.length}")
        return CollectedDiff(branch, summary, diffText, items.size, added, modified, deleted, renamed)
    }

    private val NOISY_COMMIT_REGEX = Regex(
        "^(wip|tmp|temp|test|testing|fix|fixed|bugfix|update|updated|modify|modified|commit|init|initial commit|misc|save|backup|draft|asdf|123+|aaa+|merge\\b.*|revert\\b.*)\\s*\\.?$",
        RegexOption.IGNORE_CASE
    )

    private val SENSITIVE_FILE_REGEX = Regex(
        "(^|/)(\\.env(\\.(?!example$|sample$|template$)[^/]+)?|id_rsa|id_ed25519|credentials\\.json|secrets?\\.(json|ya?ml|properties|txt)|.*\\.(pem|key|p12|pfx))$",
        RegexOption.IGNORE_CASE
    )

    private val SECRET_VALUE_REGEX = Regex(
        "(sk-ant-[A-Za-z0-9_-]{16,}|sk-[A-Za-z0-9_-]{20,}|ghp_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,}|AKIA[0-9A-Z]{16}|ovsxat_[A-Za-z0-9_-]{16,}|-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----)"
    )

    private val DEBUG_LOG_REGEX = Regex(
        "(System\\.out\\.print(?:ln|f)?\\s*\\(|console\\.log\\s*\\(|\\bdebugger\\s*;|\\.printStackTrace\\s*\\(\\s*\\))"
    )

    fun isNoisyCommitSubject(subject: String): Boolean {
        val trimmed = subject.trim()
        if (trimmed.length < 6) return true
        return NOISY_COMMIT_REGEX.matches(trimmed)
    }

    fun filterCommitSubjects(rawLines: Sequence<String>, limit: Int): List<String> {
        val safeLimit = limit.coerceIn(1, 50)
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (line in rawLines) {
            val clean = line.trim()
            if (clean.isEmpty() || isNoisyCommitSubject(clean)) continue
            val normalized = if (clean.length > 200) clean.take(200) + "..." else clean
            if (seen.add(normalized)) {
                result.add(normalized)
                if (result.size >= safeLimit) break
            }
        }
        return result
    }

    /**
     * Lightweight, non-blocking pre-commit risk scan over selected files & added diff lines.
     * Detects sensitive files, suspected hardcoded secrets, and added debug logs.
     */
    fun scanPreCommitRisks(fileSummary: String, diffText: String, zh: Boolean = true): List<String> {
        val warnings = mutableListOf<String>()

        val sensitiveFiles = mutableListOf<String>()
        for (line in fileSummary.lineSequence()) {
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("[DELETED]")) continue
            val filePath = t.substringAfter("] ", "").trim()
            if (filePath.isNotEmpty() && SENSITIVE_FILE_REGEX.containsMatchIn(filePath)) {
                sensitiveFiles.add(filePath)
            }
        }
        if (sensitiveFiles.isNotEmpty()) {
            val sample = sensitiveFiles.take(3).joinToString(", ") + if (sensitiveFiles.size > 3) "..." else ""
            warnings.add(if (zh) "敏感文件（$sample）" else "Sensitive file(s): $sample")
        }

        var secretHits = 0
        var debugHits = 0
        var currentFileIsTest = false
        for (line in diffText.lineSequence()) {
            if (line.startsWith("### [")) {
                val lower = line.lowercase()
                currentFileIsTest = lower.contains("/test/") || lower.contains("\\test\\") ||
                    lower.contains(".test.") || lower.contains(".spec.") || lower.endsWith("test.kt") || lower.endsWith("test.java")
                continue
            }
            if (!line.startsWith("+") || line.startsWith("+++")) continue
            val added = line.substring(1)
            if (SECRET_VALUE_REGEX.containsMatchIn(added)) secretHits++
            if (!currentFileIsTest && DEBUG_LOG_REGEX.containsMatchIn(added)) debugHits++
        }
        if (secretHits > 0) {
            warnings.add(if (zh) "疑似硬编码密钥/Token（$secretHits 处）" else "Suspected hardcoded secret/token ($secretHits)")
        }
        if (debugHits > 0) {
            warnings.add(if (zh) "调试输出残留 console.log / System.out（$debugHits 处）" else "Debug log statements ($debugHits)")
        }
        return warnings
    }

    /**
     * Collects recent clean commit subject lines so AI can learn the project's commit style.
     * Supports filtering noisy/short commits and restricting to the current git user's commits.
     */
    fun collectRecentCommitMessages(
        project: Project,
        limit: Int,
        preferredFiles: Collection<VirtualFile> = emptyList(),
        onlyMyCommits: Boolean = false
    ): List<String> {
        val safeLimit = limit.coerceIn(1, 50)
        val fetchCount = minOf(safeLimit * 3, 120)
        val repoManager = GitRepositoryManager.getInstance(project)
        val repo = preferredFiles.firstNotNullOfOrNull { repoManager.getRepositoryForFileQuick(it) }
            ?: repoManager.repositories.firstOrNull()
            ?: return emptyList()
        val root = repo.root

        val authorFilter = if (onlyMyCommits) resolveGitAuthor(project, root) else ""
        val baseArgs = mutableListOf("-n", fetchCount.toString(), "--pretty=format:%s")
        if (authorFilter.isNotBlank()) baseArgs.add("--author=$authorFilter")

        val noMerge = runGitLog(project, root, listOf("--no-merges") + baseArgs)
        val raw = if (noMerge.isNotBlank()) noMerge else runGitLog(project, root, baseArgs)
        if (raw.isBlank()) return emptyList()
        return filterCommitSubjects(raw.lineSequence(), safeLimit)
    }

    private fun resolveGitAuthor(project: Project, root: VirtualFile): String {
        val email = runGitConfig(project, root, "user.email").trim()
        if (email.isNotEmpty()) return email
        return runGitConfig(project, root, "user.name").trim()
    }

    private fun runGitConfig(project: Project, root: VirtualFile, key: String): String {
        return try {
            val handler = GitLineHandler(project, root, GitCommand.CONFIG)
            handler.setSilent(true)
            handler.addParameters("--get", key)
            val result = Git.getInstance().runCommand(handler)
            if (result.success()) result.outputAsJoinedString else ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun runGitLog(project: Project, root: VirtualFile, args: List<String>): String {
        return try {
            val handler = GitLineHandler(project, root, GitCommand.LOG)
            handler.setSilent(true)
            handler.addParameters(args)
            val result = Git.getInstance().runCommand(handler)
            if (result.success()) result.outputAsJoinedString else ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun runGitDiff(project: Project, root: VirtualFile, args: List<String>): String {
        return try {
            val handler = GitLineHandler(project, root, GitCommand.DIFF)
            handler.setSilent(true)
            handler.addParameters(args)
            val result = Git.getInstance().runCommand(handler)
            if (result.success()) result.outputAsJoinedString else ""
        } catch (_: Exception) {
            ""
        }
    }
}
