package com.aigitmuse.action

import com.aigitmuse.git.GitDiffCollector
import com.aigitmuse.llm.LlmClient
import com.aigitmuse.llm.ProtocolEndpoints
import com.aigitmuse.model.CommitStylePreset
import com.aigitmuse.model.ModelEntry
import com.aigitmuse.model.ProviderConfig
import com.aigitmuse.model.ThinkingEffort
import com.aigitmuse.settings.GlobalSettingsState
import com.aigitmuse.settings.I18n
import com.aigitmuse.settings.ProjectSettingsState
import com.aigitmuse.settings.SecretStore
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.PopupStep
import com.intellij.openapi.ui.popup.util.BaseListPopupStep
import com.intellij.openapi.vcs.CheckinProjectPanel
import com.intellij.openapi.vcs.CommitMessageI
import com.intellij.openapi.vcs.VcsDataKeys
import com.intellij.openapi.vcs.changes.Change
import com.intellij.openapi.vcs.ui.Refreshable
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBUI
import com.intellij.openapi.wm.WindowManager
import com.intellij.vcs.commit.CommitMessageUi
import java.util.Locale
import okhttp3.Call
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.GridLayout
import java.awt.event.ActionEvent
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.util.concurrent.atomic.AtomicReference
import javax.swing.AbstractAction
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.KeyStroke

open class GenerateCommitAction : AnAction() {
    protected open val forcePolishDialog: Boolean = false

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val running = activeCall.get() != null
        val global = GlobalSettingsState.getInstance()
        val active = global.resolveExplicitDefault()
        if (forcePolishDialog) {
            e.presentation.text = I18n.t("AIGitMuse: Polish / Switch Style", "AIGitMuse：润色 / 切换风格")
            e.presentation.description = I18n.t(
                "Polish current commit draft or generate with custom style & supplemental info (Alt+Shift+R)",
                "润色当前 Commit 草稿、临时切换风格并填写补充信息（快捷键 Alt+Shift+R）"
            )
            return
        }
        if (running) {
            e.presentation.text = I18n.t("AIGitMuse (Click to Cancel)", "AIGitMuse（点击取消生成）")
            e.presentation.description = I18n.t("Cancel current AI commit generation", "点击取消当前 AI Commit 生成")
        } else if (active != null) {
            val (p, m) = active
            e.presentation.text = "AIGitMuse (${p.name} · ${m.name.ifBlank { m.id }})"
            e.presentation.description = I18n.t(
                "Generate commit message with ${p.name} / ${m.name.ifBlank { m.id }} (Alt+Shift+G)",
                "使用 ${p.name} / ${m.name.ifBlank { m.id }} 生成提交信息（Alt+Shift+G）"
            )
        } else {
            e.presentation.text = I18n.t("AIGitMuse (Select Provider / Model)", "AIGitMuse（选择站点与模型）")
            e.presentation.description = I18n.t(
                "No default model set — click to pick a provider & model (Alt+Shift+G)",
                "未设置默认模型 — 点击选择本次使用的站点与模型（Alt+Shift+G）"
            )
        }
    }

    override fun actionPerformed(e: AnActionEvent) {
        val running = activeCall.getAndSet(null)
        if (running != null) {
            running.cancel()
            notify(e.project, I18n.t("Commit generation cancelled.", "已取消本次 Commit 生成。"), NotificationType.INFORMATION)
            return
        }

        val project = e.project ?: return
        val commitMessageI = getCommitMessageControl(e)
        if (commitMessageI == null) {
            notify(
                project,
                I18n.t(
                    "Commit input box not found. Please focus the Git Commit panel first.",
                    "未找到 Commit 输入框，请在 Git Commit 面板中点击 AIGitMuse 图标或按快捷键。"
                ),
                NotificationType.WARNING
            )
            return
        }

        val (selectedChanges, selectedUnversioned) = getSelectedChanges(e)
        if (selectedChanges.isEmpty() && selectedUnversioned.isEmpty()) {
            notify(
                project,
                I18n.t(
                    "Please check at least one file in the Git changes list first.",
                    "请先在 Git 变更列表中勾选至少一个文件，再点击 AIGitMuse 生成提交信息。"
                ),
                NotificationType.WARNING
            )
            return
        }

        val currentDraft = getCurrentCommitDraft(e, commitMessageI)
        val global = GlobalSettingsState.getInstance()
        val explicitDefault = global.resolveExplicitDefault()
        if (explicitDefault != null) {
            runGeneration(project, commitMessageI, selectedChanges, selectedUnversioned, explicitDefault.first, explicitDefault.second, currentDraft)
            return
        }

        // No default provider or model -> popup with SpeedSearch + last-used pinned first (never overwrites defaults!)
        val candidates = global.allAvailablePairs()
        if (candidates.isEmpty()) {
            notify(
                project,
                I18n.t("No AI provider or model configured. Opening AIGitMuse Settings...", "尚未配置模型或站点，正在打开 AIGitMuse 设置..."),
                NotificationType.WARNING
            )
            ShowSettingsUtil.getInstance().showSettingsDialog(project, "AIGitMuse")
            return
        }

        val lastProvId = global.lastUsedProviderId
        val lastModelId = global.lastUsedModelId
        val orderedCandidates = candidates.sortedWith(
            compareByDescending<Pair<ProviderConfig, ModelEntry>> { it.first.id == lastProvId && it.second.id == lastModelId }
                .thenByDescending { global.activeProviderId.isNotBlank() && it.first.id == global.activeProviderId }
        )

        val step = object : BaseListPopupStep<Pair<ProviderConfig, ModelEntry>>(
            I18n.t(
                "Select Provider & Model (Type to Filter)",
                "选择本次生成使用的站点与模型（可直接输入搜索）"
            ),
            orderedCandidates
        ) {
            override fun isSpeedSearchEnabled(): Boolean = true

            override fun getIndexedString(value: Pair<ProviderConfig, ModelEntry>): String =
                "${value.first.name} ${value.second.name} ${value.second.id}"

            override fun getTextFor(value: Pair<ProviderConfig, ModelEntry>): String {
                val isRecent = value.first.id == lastProvId && value.second.id == lastModelId && lastModelId.isNotBlank()
                val tag = if (isRecent) I18n.t(" [Recent]", " [上次使用]") else ""
                return "[${value.first.name}]  ${value.second.name.ifBlank { value.second.id }}  (${value.second.id})$tag"
            }

            override fun onChosen(selectedValue: Pair<ProviderConfig, ModelEntry>, finalChoice: Boolean): PopupStep<*>? {
                return doFinalStep {
                    // Record MRU for sorting ONLY — never overwrite activeProviderId / activeModelId!
                    global.lastUsedProviderId = selectedValue.first.id
                    global.lastUsedModelId = selectedValue.second.id
                    runGeneration(project, commitMessageI, selectedChanges, selectedUnversioned, selectedValue.first, selectedValue.second, currentDraft)
                }
            }
        }
        val popup = JBPopupFactory.getInstance().createListPopup(step)
        val comp = e.inputEvent?.component
        if (comp != null) popup.showUnderneathOf(comp)
        else popup.showInBestPositionFor(e.dataContext)
    }

    private fun runGeneration(
        project: Project,
        commitMessageI: CommitMessageI,
        selectedChanges: Collection<Change>,
        selectedUnversioned: Collection<VirtualFile>,
        provider: ProviderConfig,
        model: ModelEntry,
        currentDraft: String
    ) {
        val global = GlobalSettingsState.getInstance()
        val projPrompt = ProjectSettingsState.getInstance(project)

        var supplementalInfo = ""
        var styleOverride: CommitStylePreset? = null
        var draftToPolish = ""

        val shouldOpenDialog = forcePolishDialog || projPrompt.promptSupplementalInfo
        if (shouldOpenDialog) {
            val dlg = SupplementalInfoDialog(
                project = project,
                recentHistory = projPrompt.recentSupplementalInfos.toList(),
                existingDraft = currentDraft,
                polishMode = forcePolishDialog
            )
            if (!dlg.showAndGet()) return
            supplementalInfo = dlg.getSupplementalText()
            styleOverride = dlg.getSelectedStyleOverride()
            if (dlg.shouldPolishDraft()) draftToPolish = currentDraft
            if (supplementalInfo.isNotEmpty()) {
                projPrompt.recordSupplementalInfo(supplementalInfo)
            }
        }

        val preferredFiles = buildList {
            selectedUnversioned.forEach { add(it) }
            selectedChanges.forEach { ch -> ch.virtualFile?.let { add(it) } }
        }

        ProgressManager.getInstance().run(object : Task.Backgroundable(
            project,
            I18n.t("AIGitMuse: Generating commit message...", "AIGitMuse 正在生成提交信息..."),
            true
        ) {
            override fun run(indicator: ProgressIndicator) {
                indicator.isIndeterminate = true
                indicator.text = I18n.t("Reading API key & selected Git diff...", "正在读取密钥与选中的 Git 变更...")
                val apiKey = SecretStore.getApiKey(provider.id)
                if (apiKey.isBlank() && !ProtocolEndpoints.isLocalBaseUrl(provider.baseUrl)) {
                    notify(
                        project,
                        I18n.t(
                            "Provider '${provider.name}' has no API Key configured. Please set it in Settings -> Tools -> AIGitMuse.",
                            "站点「${provider.name}」尚未配置 API Key，请前往 Settings → Tools → AIGitMuse 填写。"
                        ),
                        NotificationType.WARNING
                    )
                    return
                }

                val collected = GitDiffCollector.collect(project, selectedChanges, selectedUnversioned, global.maxDiffChars)
                if (collected == null) {
                    notify(project, I18n.t("No valid Git diff content found.", "未读取到有效的 Git Diff 内容。"), NotificationType.WARNING)
                    return
                }

                // Non-blocking lightweight pre-commit risk check
                if (projPrompt.preCommitCheck) {
                    val risks = GitDiffCollector.scanPreCommitRisks(collected.fileSummary, collected.diffText, I18n.isZh())
                    if (risks.isNotEmpty()) {
                        val msg = I18n.t(
                            "Pre-commit heads-up: ${risks.joinToString("; ")}. Please review before committing.",
                            "提交前预检提醒：检测到 ${risks.joinToString("、")}，请在提交前确认。"
                        )
                        notify(project, msg, NotificationType.WARNING)
                    }
                }

                val recentCommits = if (projPrompt.learnCommitStyle) {
                    indicator.text = I18n.t(
                        "Learning commit style from recent ${projPrompt.commitHistoryCount} commits...",
                        "正在读取最近 ${projPrompt.commitHistoryCount} 条提交记录学习项目规范..."
                    )
                    GitDiffCollector.collectRecentCommitMessages(
                        project = project,
                        limit = projPrompt.commitHistoryCount,
                        preferredFiles = preferredFiles,
                        onlyMyCommits = projPrompt.onlyMyCommits
                    )
                } else emptyList()

                val prompt = ProtocolEndpoints.composePrompt(
                    globalPrompt = global.globalPrompt,
                    projectEnabled = projPrompt.enabled,
                    projectContent = projPrompt.content,
                    branch = collected.branch,
                    files = collected.fileSummary,
                    diff = collected.diffText,
                    recentCommits = recentCommits,
                    supplementalInfo = supplementalInfo,
                    existingDraft = draftToPolish,
                    styleOverride = styleOverride
                )

                indicator.text = I18n.t(
                    "Calling ${provider.name} / ${model.name.ifBlank { model.id }} (+${collected.added} ~${collected.modified} -${collected.deleted})...",
                    "正在调用 ${provider.name} / ${model.name.ifBlank { model.id }}（+${collected.added} ~${collected.modified} -${collected.deleted}）..."
                )
                val startMs = System.currentTimeMillis()
                try {
                    val (protocol, call) = LlmClient.createStreamCall(
                        provider = provider,
                        apiKey = apiKey,
                        modelId = model.id,
                        effort = ThinkingEffort.fromWire(model.effort),
                        prompt = prompt,
                        proxies = global.proxies,
                        proxyPassResolver = SecretStore::getProxyPassword
                    )
                    activeCall.set(call)
                    LlmClient.executeStream(protocol, call) { text ->
                        if (indicator.isCanceled) {
                            call.cancel()
                            return@executeStream
                        }
                        ApplicationManager.getApplication().invokeLater {
                            commitMessageI.setCommitMessage(text)
                        }
                    }
                    if (!indicator.isCanceled) {
                        val elapsed = String.format(Locale.US, "%.1fs", (System.currentTimeMillis() - startMs) / 1000.0)
                        val mLabel = model.name.ifBlank { model.id }
                        val statusText = I18n.t(
                            "AIGitMuse: $mLabel · $elapsed · ${collected.fileCount} files",
                            "AIGitMuse: $mLabel · $elapsed · ${collected.fileCount} 个文件"
                        )
                        ApplicationManager.getApplication().invokeLater {
                            WindowManager.getInstance().getStatusBar(project)?.info = statusText
                        }
                    }
                } catch (ex: Exception) {
                    if (!indicator.isCanceled) {
                        notify(project, I18n.t("Generation failed: ", "生成失败：") + (ex.message ?: ex.javaClass.simpleName), NotificationType.ERROR)
                    }
                } finally {
                    activeCall.set(null)
                }
            }
        })
    }

    private fun getCommitMessageControl(e: AnActionEvent): CommitMessageI? {
        e.getData(VcsDataKeys.COMMIT_MESSAGE_CONTROL)?.let { return it }
        return Refreshable.PANEL_KEY.getData(e.dataContext) as? CommitMessageI
    }

    private fun getCurrentCommitDraft(e: AnActionEvent, commitMessageI: CommitMessageI): String {
        (commitMessageI as? CommitMessageUi)?.text?.let { return it.trim() }
        e.getData(VcsDataKeys.COMMIT_WORKFLOW_UI)?.commitMessageUi?.text?.let { return it.trim() }
        (Refreshable.PANEL_KEY.getData(e.dataContext) as? CheckinProjectPanel)?.commitMessage?.let { return it.trim() }
        return ""
    }

    private fun getSelectedChanges(e: AnActionEvent): Pair<Collection<Change>, Collection<VirtualFile>> {
        val workflowUi = e.getData(VcsDataKeys.COMMIT_WORKFLOW_UI)
        if (workflowUi != null) {
            return workflowUi.getIncludedChanges() to workflowUi.getIncludedUnversionedFiles().mapNotNull { it.virtualFile }
        }
        val panel = Refreshable.PANEL_KEY.getData(e.dataContext) as? CheckinProjectPanel
        if (panel != null) return panel.selectedChanges to emptyList()
        return emptyList<Change>() to emptyList()
    }

    private fun notify(project: Project?, content: String, type: NotificationType) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup("AIGitMuse")
            .createNotification("AIGitMuse", content, type)
            .notify(project)
    }

    companion object {
        private val activeCall = AtomicReference<Call?>(null)
    }
}

class PolishCommitAction : GenerateCommitAction() {
    override val forcePolishDialog: Boolean = true
}

private data class StyleOptionItem(val preset: CommitStylePreset?, val label: String) {
    override fun toString(): String = label
}

private class SupplementalInfoDialog(
    project: Project,
    private val recentHistory: List<String>,
    private val existingDraft: String,
    private val polishMode: Boolean
) : DialogWrapper(project, true) {
    private val styleItems = buildList {
        add(StyleOptionItem(null, I18n.t("Follow Settings (Default)", "跟随当前配置（默认）")))
        CommitStylePreset.entries.forEach { p ->
            add(StyleOptionItem(p, I18n.t(p.enLabel, p.zhLabel)))
        }
    }
    private val cbStyle = ComboBox(styleItems.toTypedArray())
    private val cbPolishDraft = JBCheckBox(
        I18n.t("Polish existing draft in commit box", "基于当前输入框草稿润色"),
        existingDraft.isNotBlank() && polishMode
    )
    private val cbHistory = ComboBox<String>()
    private val textArea = JBTextArea(4, 42).apply {
        lineWrap = true
        wrapStyleWord = true
        emptyText.text = I18n.t(
            "e.g. TS202609140017 / Fix export NPE / make it shorter (optional)",
            "例如：TS202609140017 修复导出空指针问题 / 再精简一点（可选，留空直接生成）"
        )
    }

    init {
        title = if (polishMode) {
            I18n.t("AIGitMuse — Polish / Switch Style", "AIGitMuse — 润色与风格切换")
        } else {
            I18n.t("AIGitMuse — Supplemental Info", "AIGitMuse — 补充信息")
        }
        setOKButtonText(if (polishMode) I18n.t("Polish & Generate", "开始润色生成") else I18n.t("Generate", "开始生成"))
        setCancelButtonText(I18n.t("Cancel", "取消"))

        if (recentHistory.isNotEmpty()) {
            cbHistory.addItem(I18n.t("-- Reuse recent input (${recentHistory.size}) --", "-- 选择最近输入（共 ${recentHistory.size} 条）--"))
            recentHistory.forEach { item ->
                val display = if (item.length > 56) item.take(56) + "..." else item
                cbHistory.addItem(display)
            }
            cbHistory.addActionListener {
                val idx = cbHistory.selectedIndex
                if (idx in 1..recentHistory.size) {
                    textArea.text = recentHistory[idx - 1]
                    textArea.requestFocusInWindow()
                    textArea.caretPosition = textArea.text.length
                }
            }
        }

        // Enter confirms immediately for fast workflow; Shift+Enter inserts a newline
        val inputMap = textArea.inputMap
        val actionMap = textArea.actionMap
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "aigitmuse-submit")
        actionMap.put("aigitmuse-submit", object : AbstractAction() {
            override fun actionPerformed(e: ActionEvent?) {
                doOKAction()
            }
        })
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK), "aigitmuse-newline")
        actionMap.put("aigitmuse-newline", object : AbstractAction() {
            override fun actionPerformed(e: ActionEvent?) {
                textArea.replaceSelection("\n")
            }
        })
        init()
    }

    override fun getPreferredFocusedComponent(): JComponent = textArea

    override fun createCenterPanel(): JComponent {
        val topRows = JPanel(GridLayout(0, 1, 0, 4))

        // Row 1: Style selector + optional Polish Draft checkbox
        val styleRow = JPanel(FlowLayout(FlowLayout.LEFT, 6, 0)).apply {
            add(JBLabel(I18n.t("Style:", "风格：")))
            add(cbStyle)
            if (existingDraft.isNotBlank()) {
                add(cbPolishDraft)
            }
        }
        topRows.add(styleRow)

        // Row 2: Recent 5 history picker (when available)
        if (recentHistory.isNotEmpty()) {
            val histRow = JPanel(BorderLayout(6, 0)).apply {
                add(JBLabel(I18n.t("Recent:", "最近历史：")), BorderLayout.WEST)
                add(cbHistory, BorderLayout.CENTER)
            }
            topRows.add(histRow)
        }

        topRows.add(JBLabel(I18n.t(
            "<html>Optional supplemental info (Bug/Ticket ID, background, or polish note). Press <b>Enter</b> to generate:</html>",
            "<html>可选：补充信息（如 Bug/需求单号、改动背景或润色要求），留空按 <b>Enter</b> 直接生成：</html>"
        )))

        val panel = JPanel(BorderLayout(0, 8)).apply {
            preferredSize = Dimension(500, if (recentHistory.isNotEmpty()) 210 else 180)
            border = JBUI.Borders.empty(4)
        }
        val hint = JBLabel(I18n.t(
            "Tip: Enter = Generate, Shift+Enter = New line, Esc = Cancel",
            "提示：Enter 快速生成，Shift+Enter 换行，Esc 取消"
        )).apply {
            foreground = JBUI.CurrentTheme.ContextHelp.FOREGROUND
        }
        panel.add(topRows, BorderLayout.NORTH)
        panel.add(JBScrollPane(textArea), BorderLayout.CENTER)
        panel.add(hint, BorderLayout.SOUTH)
        return panel
    }

    fun getSupplementalText(): String = textArea.text.trim()

    fun getSelectedStyleOverride(): CommitStylePreset? = (cbStyle.selectedItem as? StyleOptionItem)?.preset

    fun shouldPolishDraft(): Boolean = existingDraft.isNotBlank() && cbPolishDraft.isSelected
}
