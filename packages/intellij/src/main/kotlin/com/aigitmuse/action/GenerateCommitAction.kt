package com.aigitmuse.action

import com.aigitmuse.git.GitDiffCollector
import com.aigitmuse.llm.LlmClient
import com.aigitmuse.llm.ProtocolEndpoints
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
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.PopupStep
import com.intellij.openapi.ui.popup.util.BaseListPopupStep
import com.intellij.openapi.vcs.CheckinProjectPanel
import com.intellij.openapi.vcs.CommitMessageI
import com.intellij.openapi.vcs.VcsDataKeys
import com.intellij.openapi.vcs.changes.Change
import com.intellij.openapi.vcs.ui.Refreshable
import com.intellij.openapi.vfs.VirtualFile
import okhttp3.Call
import java.util.concurrent.atomic.AtomicReference

class GenerateCommitAction : AnAction() {
    private val activeCall = AtomicReference<Call?>(null)

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val running = activeCall.get() != null
        val global = GlobalSettingsState.getInstance()
        val active = global.resolveExplicitDefault()
        if (running) {
            e.presentation.text = I18n.t("AIGitMuse (Click to Cancel)", "AIGitMuse（点击取消生成）")
            e.presentation.description = I18n.t("Cancel current AI commit generation", "点击取消当前 AI Commit 生成")
        } else if (active != null) {
            val (p, m) = active
            e.presentation.text = "AIGitMuse (${p.name} · ${m.name.ifBlank { m.id }})"
            e.presentation.description = I18n.t(
                "Generate commit message with ${p.name} / ${m.name.ifBlank { m.id }}",
                "使用 ${p.name} / ${m.name.ifBlank { m.id }} 生成提交信息"
            )
        } else {
            e.presentation.text = I18n.t("AIGitMuse (Select Provider / Model)", "AIGitMuse（选择站点与模型）")
            e.presentation.description = I18n.t(
                "No default model set — click to pick a provider & model",
                "未设置默认模型 — 点击选择站点与模型并生成"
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
            notify(project, I18n.t("Commit input box not found.", "未找到 Commit 输入框，请在 Git Commit 面板中点击 AIGitMuse 图标。"), NotificationType.WARNING)
            return
        }

        val (selectedChanges, selectedUnversioned) = getSelectedChanges(e)
        if (selectedChanges.isEmpty() && selectedUnversioned.isEmpty()) {
            notify(
                project,
                I18n.t("Please check at least one file in the Git changes list first.", "请先在 Git 变更列表中勾选至少一个文件，再点击 AIGitMuse 生成提交信息。"),
                NotificationType.WARNING
            )
            return
        }

        val global = GlobalSettingsState.getInstance()
        val explicitDefault = global.resolveExplicitDefault()
        if (explicitDefault != null) {
            runGeneration(project, commitMessageI, selectedChanges, selectedUnversioned, explicitDefault.first, explicitDefault.second)
            return
        }

        // No default provider or default model selected -> show sleek popup right near the Commit icon!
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

        val step = object : BaseListPopupStep<Pair<ProviderConfig, ModelEntry>>(
            I18n.t("Select Provider & Model (Sets as Default)", "未设默认模型 · 请选择站点与模型"),
            candidates
        ) {
            override fun getTextFor(value: Pair<ProviderConfig, ModelEntry>): String =
                "[${value.first.name}]  ${value.second.name.ifBlank { value.second.id }}  (${value.second.id})"

            override fun onChosen(selectedValue: Pair<ProviderConfig, ModelEntry>, finalChoice: Boolean): PopupStep<*>? {
                return doFinalStep {
                    global.activeProviderId = selectedValue.first.id
                    global.activeModelId = selectedValue.second.id
                    runGeneration(project, commitMessageI, selectedChanges, selectedUnversioned, selectedValue.first, selectedValue.second)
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
        model: ModelEntry
    ) {
        val global = GlobalSettingsState.getInstance()
        val projPrompt = ProjectSettingsState.getInstance(project)

        ProgressManager.getInstance().run(object : Task.Backgroundable(
            project,
            I18n.t("AIGitMuse: Generating commit message...", "AIGitMuse 正在生成提交信息..."),
            true
        ) {
            override fun run(indicator: ProgressIndicator) {
                indicator.isIndeterminate = true
                indicator.text = I18n.t("Reading API key & selected Git diff...", "正在读取密钥与选中的 Git 变更...")
                val apiKey = SecretStore.getApiKey(provider.id)
                if (apiKey.isBlank()) {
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

                val prompt = ProtocolEndpoints.composePrompt(
                    globalPrompt = global.globalPrompt,
                    projectEnabled = projPrompt.enabled,
                    projectContent = projPrompt.content,
                    branch = collected.branch,
                    files = collected.fileSummary,
                    diff = collected.diffText
                )

                indicator.text = I18n.t(
                    "Calling ${provider.name} / ${model.name.ifBlank { model.id }} (+${collected.added} ~${collected.modified} -${collected.deleted})...",
                    "正在调用 ${provider.name} / ${model.name.ifBlank { model.id }}（+${collected.added} ~${collected.modified} -${collected.deleted}）..."
                )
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
}
