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
