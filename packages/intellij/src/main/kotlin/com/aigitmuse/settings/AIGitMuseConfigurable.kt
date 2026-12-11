package com.aigitmuse.settings

import com.aigitmuse.llm.LlmClient
import com.aigitmuse.llm.ProtocolEndpoints
import com.aigitmuse.model.*
import com.aigitmuse.net.ProxyHttpClientFactory
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.SearchableConfigurable
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.ui.OnePixelSplitter
import com.intellij.ui.components.*
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.AsyncProcessIcon
import com.intellij.util.ui.JBUI
import java.awt.*
import java.io.File
import java.nio.charset.StandardCharsets
import javax.swing.*
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.event.TableModelEvent
import javax.swing.table.DefaultTableModel

class AIGitMuseConfigurable(private val project: Project) : SearchableConfigurable {
    private val global = GlobalSettingsState.getInstance()
    private val projectState = ProjectSettingsState.getInstance(project)

    // Working copies
    private var uiLang: String = "en"
    private val providers = mutableListOf<ProviderConfig>()
    private val apiKeys = mutableMapOf<String, String>()
    private val dirtyApiKeys = mutableSetOf<String>()
    private val proxies = mutableListOf<ProxyConfig>()
    private val proxyPasswords = mutableMapOf<String, String>()
    private val dirtyProxyPasswords = mutableSetOf<String>()
    private var activeProviderId = ""
    private var activeModelId = ""
    private var learnCommitStyleWorking = true
    private var commitHistoryCountWorking = 10
    private var onlyMyCommitsWorking = false
    private var promptSupplementalInfoWorking = false
    private var preCommitCheckWorking = true
    private var globalPromptWorking = ""
    private var projectEnabledWorking = false
    private var projectPromptWorking = ""
    private var lastSelectedProviderIndex = 0
    private var modifiedFlag = false

    // Root & Header
    private var rootContainer: JPanel? = null
    private var tabs: JBTabbedPane? = null
    private val lbActiveSummary = JBLabel("")
    private var btnLangToggle = JButton()
    private var btnExport = JButton()
    private var btnImport = JButton()

    // Tab 1 UI
    private val providerListModel = DefaultListModel<String>()
    private val providerList = JBList(providerListModel)
    private val tfProvName = JBTextField()
    private val cbProtocol = ComboBox(ApiProtocol.entries.toTypedArray())
    private val tfBaseUrl = JBTextField()
    private val lbEndpointPreview = JBLabel("")
    private val pfApiKey = JBPasswordField()
    private var defaultEchoChar: Char = '•'
    private var keyVisible = false
    private val btnToggleKey = JButton()
    private val cbProxy = ComboBox<String>()
    private val cbDefaultProvider = JBCheckBox()
    private val btnFetchModels = JButton()
    private val btnAddModel = JButton()
    private val btnTestModel = JButton()
    private val btnDelModel = JButton()
    private val loadingIcon = AsyncProcessIcon("AIGitMuseModelLoading").apply { isVisible = false }
    private val lbLoadingText = JBLabel("").apply { isVisible = false }
    private val modelTableModel = object : DefaultTableModel(arrayOf("Default", "Model ID", "Display Name", "Thinking"), 0) {
        override fun getColumnClass(columnIndex: Int): Class<*> = if (columnIndex == 0) java.lang.Boolean::class.java else String::class.java
    }
    private val modelTable = JBTable(modelTableModel)

    // Tab 2 & 3 UI
    private val cbLearnCommitStyle = JBCheckBox()
    private val spCommitHistoryCount = JSpinner(SpinnerNumberModel(10, 1, 50, 1))
    private val cbOnlyMyCommits = JBCheckBox()
    private val cbPromptSupplementalInfo = JBCheckBox()
    private val cbPreCommitCheck = JBCheckBox()
    private val taGlobalPrompt = JBTextArea()
    private val cbProjEnabled = JBCheckBox()
    private val taProjPrompt = JBTextArea()

    // Tab 4 UI
    private val proxyTableModel = DefaultTableModel(arrayOf("Name", "Type", "Host", "Port", "User"), 0)
    private val proxyTable = JBTable(proxyTableModel)
    private val proxyLoadingIcon = AsyncProcessIcon("AIGitMuseProxyLoading").apply { isVisible = false }
    private val lbProxyStatus = JBLabel(" ")

    private var updatingUi = false

    private fun tr(en: String, zh: String): String = I18n.t(en, zh, uiLang)

    override fun getId(): String = "com.aigitmuse.settings.AIGitMuseConfigurable"
    override fun getDisplayName(): String = "AIGitMuse"

    override fun createComponent(): JComponent {
        defaultEchoChar = pfApiKey.echoChar.takeIf { it != 0.toChar() } ?: '•'
        reset()
        val container = JPanel(BorderLayout())
        rootContainer = container
        rebuildContent()
        // Preload credentials off-EDT so Settings opens instantaneously
        SecretStore.preloadAsync(providers.map { it.id }, proxies.map { it.id }) {
            SwingUtilities.invokeLater {
                providers.forEach { p ->
                    if (!dirtyApiKeys.contains(p.id)) {
                        SecretStore.getApiKeyCached(p.id)?.let { apiKeys[p.id] = it }
                    }
                }
                loadSelectedProviderToForm()
            }
        }
        return container
    }

    private fun rebuildContent() {
        val container = rootContainer ?: return
        val prevTab = tabs?.selectedIndex ?: 0
        container.removeAll()

        val root = JPanel(BorderLayout(0, 6)).apply {
            border = JBUI.Borders.empty(2)
            // Keep preferred size compact so narrow Settings dialogs never clip right-side buttons!
            preferredSize = Dimension(680, 500)
            minimumSize = Dimension(480, 380)
        }

        // Top Bar (Adaptive: left title + right compact buttons)
        val topBar = JPanel(BorderLayout(8, 4))
        val titlePanel = JPanel(FlowLayout(FlowLayout.LEFT, 0, 2)).apply {
            add(JBLabel("<html><b>AIGitMuse</b> <span style='color:gray'>v0.1.5</span></html>"))
        }
        btnLangToggle = JButton(if (I18n.isZh(uiLang)) "EN / 中文" else "EN / 中文").apply {
            toolTipText = tr("Switch UI Language (English / Chinese)", "切换界面语言（英文 / 中文）")
            margin = JBUI.insets(2, 8)
            addActionListener {
                syncCurrentProviderFromForm()
                syncProxiesFromTable()
                syncPromptOptionsFromUi()
                uiLang = if (I18n.isZh(uiLang)) "en" else "zh"
                modifiedFlag = true
                rebuildContent()
            }
        }
        btnExport = JButton(tr("Export JSON", "导出配置")).apply {
            margin = JBUI.insets(2, 8)
            addActionListener { doExportJson() }
        }
        btnImport = JButton(tr("Import JSON", "导入配置")).apply {
            margin = JBUI.insets(2, 8)
            addActionListener { doImportJson() }
        }
        val rightBtns = JPanel(FlowLayout(FlowLayout.RIGHT, 4, 0)).apply {
            add(btnLangToggle)
            add(btnExport)
            add(btnImport)
        }
        topBar.add(titlePanel, BorderLayout.WEST)
        topBar.add(rightBtns, BorderLayout.EAST)

        // Active Default Summary Strip
        val headerStack = JPanel(BorderLayout(0, 4)).apply {
            add(topBar, BorderLayout.NORTH)
            add(lbActiveSummary.apply { border = JBUI.Borders.empty(2, 2) }, BorderLayout.SOUTH)
        }
        root.add(headerStack, BorderLayout.NORTH)

        val tabPane = JBTabbedPane()
        tabPane.addTab(tr("Models", "模型配置"), buildModelsTab())
        tabPane.addTab(tr("Global Prompt", "全局提示词"), buildGlobalPromptTab())
        tabPane.addTab(tr("Project Prompt", "当前项目提示词"), buildProjectPromptTab())
        tabPane.addTab(tr("Proxy", "代理"), buildProxyTab())
        tabPane.addTab(tr("About", "开源介绍"), buildAboutTab())
        tabPane.selectedIndex = prevTab.coerceIn(0, tabPane.tabCount - 1)
        tabs = tabPane
        root.add(tabPane, BorderLayout.CENTER)

        container.add(root, BorderLayout.CENTER)
        refreshAllUi()
        container.revalidate()
        container.repaint()
    }

    private fun buildModelsTab(): JComponent {
        // Left: Provider List
        val left = JPanel(BorderLayout(0, 6)).apply {
            border = JBUI.Borders.emptyRight(6)
            minimumSize = Dimension(135, 200)
        }
        val leftBtns = JPanel(FlowLayout(FlowLayout.LEFT, 4, 0))
        leftBtns.add(JButton(tr("+ Add", "+ 新增")).apply {
            margin = JBUI.insets(2, 6)
            addActionListener {
                syncCurrentProviderFromForm()
                val id = "prov-${System.currentTimeMillis()}"
                providers.add(ProviderConfig(id, tr("New Provider", "新建站点"), ApiProtocol.OPENAI_COMPLETIONS.wireValue, "", "direct", mutableListOf()))
                modifiedFlag = true
                refreshProviderList(providers.lastIndex)
            }
        })
        leftBtns.add(JButton(tr("- Del", "- 删除")).apply {
            margin = JBUI.insets(2, 6)
            addActionListener {
                val idx = providerList.selectedIndex
                if (idx >= 0 && providers.size > 1) {
                    val removed = providers.removeAt(idx)
                    if (activeProviderId == removed.id) {
                        activeProviderId = ""
                        activeModelId = ""
                    }
                    modifiedFlag = true
                    refreshProviderList(0)
                }
            }
        })
        left.add(leftBtns, BorderLayout.NORTH)

        // Reset listeners cleanly on rebuild
        providerList.listSelectionListeners.forEach { providerList.removeListSelectionListener(it) }
        providerList.selectionMode = ListSelectionModel.SINGLE_SELECTION
        providerList.addListSelectionListener { e ->
            if (!e.valueIsAdjusting && !updatingUi) {
                if (lastSelectedProviderIndex in providers.indices && lastSelectedProviderIndex != providerList.selectedIndex) {
                    syncProviderAtIndex(lastSelectedProviderIndex)
                }
                lastSelectedProviderIndex = providerList.selectedIndex
                loadSelectedProviderToForm()
            }
        }
        left.add(JBScrollPane(providerList), BorderLayout.CENTER)

        // Right: Provider Form + Model Table
        val form = JPanel(GridBagLayout())
        val gbc = GridBagConstraints().apply {
            fill = GridBagConstraints.HORIZONTAL
            insets = JBUI.insets(3, 4)
            anchor = GridBagConstraints.WEST
        }
        fun compactInput(c: JComponent): JComponent = c.apply {
            minimumSize = Dimension(80, 28)
            preferredSize = Dimension(140, 28)
        }
        fun addRow(row: Int, label: String, comp: JComponent) {
            gbc.gridx = 0; gbc.gridy = row; gbc.weightx = 0.0; form.add(JBLabel(label), gbc)
            gbc.gridx = 1; gbc.gridy = row; gbc.weightx = 1.0; form.add(comp, gbc)
        }

        // Provider Name + Default Provider toggle on same row
        cbDefaultProvider.text = tr("Default Provider", "设为默认站点")
        cbDefaultProvider.actionListeners.forEach { cbDefaultProvider.removeActionListener(it) }
        cbDefaultProvider.addActionListener {
            if (updatingUi) return@addActionListener
            val p = currentProvider() ?: return@addActionListener
            if (cbDefaultProvider.isSelected) {
                activeProviderId = p.id
                if (p.models.none { it.id == activeModelId }) {
                    activeModelId = p.models.firstOrNull()?.id.orEmpty()
                }
            } else if (activeProviderId == p.id) {
                activeProviderId = ""
                activeModelId = ""
            }
            modifiedFlag = true
            refreshProviderListLabelsOnly()
            refreshModelTable(p)
            updateActiveSummary()
        }
        val nameRow = JPanel(BorderLayout(6, 0)).apply {
            add(compactInput(tfProvName), BorderLayout.CENTER)
            add(cbDefaultProvider, BorderLayout.EAST)
        }

        // API Key + Show/Hide Toggle Button
        btnToggleKey.text = if (keyVisible) tr("Hide", "隐藏") else tr("Show", "显示")
        btnToggleKey.margin = JBUI.insets(2, 8)
        btnToggleKey.actionListeners.forEach { btnToggleKey.removeActionListener(it) }
        btnToggleKey.addActionListener {
            keyVisible = !keyVisible
            pfApiKey.echoChar = if (keyVisible) 0.toChar() else defaultEchoChar
            btnToggleKey.text = if (keyVisible) tr("Hide", "隐藏") else tr("Show", "显示")
        }
        val keyRow = JPanel(BorderLayout(4, 0)).apply {
            add(compactInput(pfApiKey), BorderLayout.CENTER)
            add(btnToggleKey, BorderLayout.EAST)
        }

        lbEndpointPreview.foreground = JBUI.CurrentTheme.ContextHelp.FOREGROUND
        lbEndpointPreview.minimumSize = Dimension(60, 18)
        lbEndpointPreview.preferredSize = Dimension(120, 18)

        // Quick provider preset bar (optional — users can still freely edit every field manually)
        val presetLabels = buildList {
            add(tr("-- Choose preset or enter manually --", "-- 快速套用常用站点（也可手动自由输入）--"))
            ProviderPreset.entries.forEach { add(tr(it.enLabel, it.zhLabel)) }
        }
        val cbProviderPreset = ComboBox(presetLabels.toTypedArray())
        fun applySelectedProviderPreset() {
            val idx = cbProviderPreset.selectedIndex
            if (idx !in 1..ProviderPreset.entries.size) return
            val preset = ProviderPreset.entries[idx - 1]
            val p = currentProvider() ?: return
            updatingUi = true
            p.name = preset.providerName
            p.protocol = preset.protocol.wireValue
            p.baseUrl = preset.baseUrl
            tfProvName.text = p.name
            cbProtocol.selectedItem = preset.protocol
            tfBaseUrl.text = p.baseUrl
            updatingUi = false
            modifiedFlag = true
            updateEndpointPreview()
            refreshProviderListLabelsOnly()
            updateActiveSummary()
        }
        cbProviderPreset.addActionListener {
            if (!updatingUi && cbProviderPreset.selectedIndex > 0) {
                applySelectedProviderPreset()
            }
        }
        val btnApplyProviderPreset = JButton(tr("Fill", "填入")).apply {
            margin = JBUI.insets(2, 8)
            addActionListener { applySelectedProviderPreset() }
        }
        val presetRow = JPanel(BorderLayout(4, 0)).apply {
            add(compactInput(cbProviderPreset), BorderLayout.CENTER)
            add(btnApplyProviderPreset, BorderLayout.EAST)
        }

        addRow(0, tr("Preset:", "快速模板："), presetRow)
        addRow(1, tr("* Name:", "* 显示名称："), nameRow)
        addRow(2, tr("Protocol:", "API 协议："), compactInput(cbProtocol))
        addRow(3, tr("* Base URL:", "* API 地址："), compactInput(tfBaseUrl))
        addRow(4, tr("Endpoint:", "请求预览："), lbEndpointPreview)
        addRow(5, tr("API Key:", "API Key："), keyRow)
        addRow(6, tr("Proxy:", "网络代理："), compactInput(cbProxy))

        // Live sync provider name into left list immediately!
        attachDocListener(tfProvName) {
            if (!updatingUi) {
                val idx = providerList.selectedIndex
                if (idx in providers.indices) {
                    providers[idx].name = tfProvName.text.trim()
                    modifiedFlag = true
                    refreshProviderListLabelsOnly()
                    updateActiveSummary()
                }
            }
        }
        attachDocListener(tfBaseUrl) {
            if (!updatingUi) {
                currentProvider()?.baseUrl = tfBaseUrl.text.trim()
                modifiedFlag = true
                updateEndpointPreview()
            }
        }
        attachDocListener(pfApiKey) {
            if (!updatingUi) {
                currentProvider()?.let { p ->
                    apiKeys[p.id] = String(pfApiKey.password)
                    dirtyApiKeys.add(p.id)
                    modifiedFlag = true
                }
            }
        }
        cbProtocol.actionListeners.forEach { cbProtocol.removeActionListener(it) }
        cbProtocol.addActionListener {
            if (!updatingUi) {
                currentProvider()?.protocol = (cbProtocol.selectedItem as? ApiProtocol ?: ApiProtocol.OPENAI_COMPLETIONS).wireValue
                modifiedFlag = true
                updateEndpointPreview()
            }
        }
        cbProxy.actionListeners.forEach { cbProxy.removeActionListener(it) }
        cbProxy.addActionListener {
            if (!updatingUi) {
                currentProvider()?.proxyId = selectedProxyId()
                modifiedFlag = true
            }
        }

        // Model Toolbar + Loading Indicator
        btnFetchModels.text = tr("Fetch Models", "获取可用模型")
        btnAddModel.text = tr("+ Add", "+ 添加")
        btnTestModel.text = tr("Test Model", "测试选中模型")
        btnDelModel.text = tr("Delete", "删除")
        listOf(btnFetchModels, btnAddModel, btnTestModel, btnDelModel).forEach { b ->
            b.margin = JBUI.insets(2, 7)
            b.actionListeners.forEach { b.removeActionListener(it) }
        }
        btnFetchModels.addActionListener { doDiscoverModels() }
        btnAddModel.addActionListener {
            if (!validateProviderRequiredFields()) return@addActionListener
            val p = currentProvider() ?: return@addActionListener
            p.models.add(ModelEntry("custom-model", "Custom Model", ThinkingEffort.OFF.wireValue))
            modifiedFlag = true
            refreshModelTable(p)
        }
        btnTestModel.addActionListener { doTestSelectedModel() }
        btnDelModel.addActionListener {
            val p = currentProvider() ?: return@addActionListener
            val row = modelTable.selectedRow
            if (row in p.models.indices) {
                val removed = p.models.removeAt(row)
                if (activeProviderId == p.id && activeModelId == removed.id) activeModelId = ""
                modifiedFlag = true
                refreshModelTable(p)
                updateActiveSummary()
            }
        }

        val modelToolbar = JPanel(FlowLayout(FlowLayout.LEFT, 4, 2)).apply {
            add(btnFetchModels)
            add(btnAddModel)
            add(btnTestModel)
            add(btnDelModel)
            add(loadingIcon)
            add(lbLoadingText)
        }

        // Update localized column headers & enforce single-select default radio behavior
        modelTableModel.setColumnIdentifiers(arrayOf(
            tr("Default", "默认"),
            tr("Model ID", "模型 ID"),
            tr("Display Name", "显示名称"),
            tr("Thinking", "思考等级")
        ))
        modelTable.autoResizeMode = JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS
        modelTable.columnModel.getColumn(0).apply { preferredWidth = 52; maxWidth = 60 }
        modelTable.columnModel.getColumn(3).apply {
            preferredWidth = 90
            cellEditor = DefaultCellEditor(ComboBox(ThinkingEffort.entries.map { it.wireValue }.toTypedArray()))
        }
        modelTableModel.tableModelListeners.forEach { modelTableModel.removeTableModelListener(it) }
        modelTableModel.addTableModelListener { ev ->
            if (updatingUi || ev.type != TableModelEvent.UPDATE) return@addTableModelListener
            val p = currentProvider() ?: return@addTableModelListener
            val r = ev.firstRow
            if (r !in 0 until modelTableModel.rowCount) return@addTableModelListener
            if (ev.column == 0) {
                val checked = modelTableModel.getValueAt(r, 0) as? Boolean ?: false
                val mid = modelTableModel.getValueAt(r, 1)?.toString()?.trim().orEmpty()
                if (checked && mid.isNotEmpty()) {
                    activeProviderId = p.id
                    activeModelId = mid
                    updatingUi = true
                    for (other in 0 until modelTableModel.rowCount) {
                        if (other != r) modelTableModel.setValueAt(false, other, 0)
                    }
                    cbDefaultProvider.isSelected = true
                    updatingUi = false
                } else if (!checked && activeProviderId == p.id && activeModelId == mid) {
                    activeModelId = ""
                }
                modifiedFlag = true
                refreshProviderListLabelsOnly()
                updateActiveSummary()
            } else {
                syncModelsFromTable(p)
                modifiedFlag = true
                updateActiveSummary()
            }
        }

        val right = JPanel(BorderLayout(0, 6)).apply {
            border = JBUI.Borders.emptyLeft(8)
            minimumSize = Dimension(300, 200)
        }
        right.add(form, BorderLayout.NORTH)
        val tablePanel = JPanel(BorderLayout(0, 4)).apply {
            add(modelToolbar, BorderLayout.NORTH)
            add(JBScrollPane(modelTable), BorderLayout.CENTER)
        }
        right.add(tablePanel, BorderLayout.CENTER)

        // Native JetBrains 1px theme-aware splitter (eliminates the thick white Swing JSplitPane bar!)
        return OnePixelSplitter(false, 0.27f).apply {
            firstComponent = left
            secondComponent = right
            setHonorComponentsMinimumSize(true)
        }
    }

    private fun buildGlobalPromptTab(): JComponent {
        val p = JPanel(BorderLayout(0, 6)).apply { border = JBUI.Borders.emptyTop(6) }
        val varRow = JPanel(FlowLayout(FlowLayout.LEFT, 0, 2)).apply {
            add(JBLabel(tr(
                "Variables: {{branch}}  {{files}}  {{diff}}  {{project_prompt}}  {{recent_commits}}  {{supplemental_info}}",
                "支持变量：{{branch}}  {{files}}  {{diff}}  {{project_prompt}}  {{recent_commits}}  {{supplemental_info}}"
            )))
        }
        val presetCombo = ComboBox(CommitStylePreset.entries.map { tr(it.enLabel, it.zhLabel) }.toTypedArray())
        fun applySelectedStylePreset() {
            val idx = presetCombo.selectedIndex
            if (idx in CommitStylePreset.entries.indices) {
                val tpl = ProtocolEndpoints.templateForPreset(CommitStylePreset.entries[idx])
                taGlobalPrompt.text = tpl
                globalPromptWorking = tpl
                modifiedFlag = true
            }
        }
        presetCombo.addActionListener {
            if (!updatingUi) applySelectedStylePreset()
        }
        val presetBar = JPanel(BorderLayout(6, 0)).apply {
            val leftPreset = JPanel(FlowLayout(FlowLayout.LEFT, 6, 0)).apply {
                add(JBLabel(tr("Style Preset:", "风格模板：")))
                add(presetCombo)
                add(JButton(tr("Use This Template", "使用此模板")).apply {
                    margin = JBUI.insets(2, 8)
                    addActionListener { applySelectedStylePreset() }
                })
            }
            add(leftPreset, BorderLayout.WEST)
            add(JButton(tr("Reset Default", "恢复默认")).apply {
                margin = JBUI.insets(2, 8)
                addActionListener {
                    taGlobalPrompt.text = ProtocolEndpoints.DEFAULT_GLOBAL_PROMPT
                    globalPromptWorking = taGlobalPrompt.text
                    modifiedFlag = true
                }
            }, BorderLayout.EAST)
        }
        val topStack = JPanel(BorderLayout(0, 4)).apply {
            add(varRow, BorderLayout.NORTH)
            add(presetBar, BorderLayout.SOUTH)
        }
        taGlobalPrompt.lineWrap = true
        taGlobalPrompt.wrapStyleWord = true
        attachDocListener(taGlobalPrompt) {
            if (!updatingUi) {
                globalPromptWorking = taGlobalPrompt.text
                modifiedFlag = true
            }
        }
        p.add(topStack, BorderLayout.NORTH)
        p.add(JBScrollPane(taGlobalPrompt), BorderLayout.CENTER)
        return p
    }

    private fun buildProjectPromptTab(): JComponent {
        val p = JPanel(BorderLayout(0, 6)).apply { border = JBUI.Borders.emptyTop(6) }

        cbLearnCommitStyle.text = tr("Learn commit style from Git history", "学习当前项目历史提交规范")
        cbLearnCommitStyle.toolTipText = tr(
            "Reads recent clean Git commits from this project (filtering noise like wip/tmp) so AI matches your style",
            "生成前自动读取当前项目最近有效提交（自动过滤 wip/tmp 等噪音），让 AI 对齐团队提交规范"
        )
        cbLearnCommitStyle.actionListeners.forEach { cbLearnCommitStyle.removeActionListener(it) }
        cbLearnCommitStyle.addActionListener {
            if (!updatingUi) {
                learnCommitStyleWorking = cbLearnCommitStyle.isSelected
                spCommitHistoryCount.isEnabled = learnCommitStyleWorking
                cbOnlyMyCommits.isEnabled = learnCommitStyleWorking
                modifiedFlag = true
            }
        }

        spCommitHistoryCount.preferredSize = Dimension(60, 26)
        spCommitHistoryCount.changeListeners.forEach { spCommitHistoryCount.removeChangeListener(it) }
        spCommitHistoryCount.addChangeListener {
            if (!updatingUi) {
                commitHistoryCountWorking = ((spCommitHistoryCount.value as? Number)?.toInt() ?: 10).coerceIn(1, 50)
                modifiedFlag = true
            }
        }

        cbOnlyMyCommits.text = tr("Only my commits", "仅参考我的提交")
        cbOnlyMyCommits.toolTipText = tr(
            "Filter history by git user.email / user.name so AI learns only your own commit style",
            "勾选后仅参考当前 Git 账号（user.email / user.name）的历史提交记录"
        )
        cbOnlyMyCommits.actionListeners.forEach { cbOnlyMyCommits.removeActionListener(it) }
        cbOnlyMyCommits.addActionListener {
            if (!updatingUi) {
                onlyMyCommitsWorking = cbOnlyMyCommits.isSelected
                modifiedFlag = true
            }
        }

        cbPromptSupplementalInfo.text = tr(
            "Prompt for supplemental info & style before generating (optional, remembers last 5)",
            "提交时弹窗补充描述信息 / 风格（如 Bug/需求编码，非必填，记住最近 5 条）"
        )
        cbPromptSupplementalInfo.actionListeners.forEach { cbPromptSupplementalInfo.removeActionListener(it) }
        cbPromptSupplementalInfo.addActionListener {
            if (!updatingUi) {
                promptSupplementalInfoWorking = cbPromptSupplementalInfo.isSelected
                modifiedFlag = true
            }
        }

        cbPreCommitCheck.text = tr(
            "Lightweight pre-commit risk heads-up (sensitive files, secrets, debug logs — non-blocking)",
            "提交前轻量预检提醒（敏感文件 / 疑似密钥 / console.log 等调试日志，不阻断生成）"
        )
        cbPreCommitCheck.actionListeners.forEach { cbPreCommitCheck.removeActionListener(it) }
        cbPreCommitCheck.addActionListener {
            if (!updatingUi) {
                preCommitCheckWorking = cbPreCommitCheck.isSelected
                modifiedFlag = true
            }
        }

        val row1 = JPanel(FlowLayout(FlowLayout.LEFT, 6, 1)).apply {
            add(cbLearnCommitStyle)
            add(JBLabel(tr("Count:", "条数：")))
            add(spCommitHistoryCount)
            add(cbOnlyMyCommits)
        }
        val row2 = JPanel(FlowLayout(FlowLayout.LEFT, 6, 1)).apply {
            add(cbPromptSupplementalInfo)
        }
        val row3 = JPanel(FlowLayout(FlowLayout.LEFT, 6, 1)).apply {
            add(cbPreCommitCheck)
        }
        val optionsBox = JPanel(GridLayout(3, 1, 0, 1)).apply {
            border = BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, JBUI.CurrentTheme.CustomFrameDecorations.separatorForeground()),
                JBUI.Borders.empty(0, 0, 5, 0)
            )
            add(row1)
            add(row2)
            add(row3)
        }

        cbProjEnabled.text = tr("Enable project-specific prompt for ${project.name}", "为当前项目「${project.name}」启用项目级提示词")
        cbProjEnabled.actionListeners.forEach { cbProjEnabled.removeActionListener(it) }
        cbProjEnabled.addActionListener {
            if (!updatingUi) {
                projectEnabledWorking = cbProjEnabled.isSelected
                modifiedFlag = true
            }
        }
        val promptHeader = JPanel(GridLayout(2, 1, 0, 3)).apply {
            add(JBLabel(tr(
                "<html><b>Project Settings (${project.name}):</b> Saved in <code>.idea/aigitmuse-project.xml</code>. Shortcuts: <code>Alt+Shift+G</code> generate, <code>Alt+Shift+R</code> polish/style.</html>",
                "<html><b>当前项目配置（${project.name}）：</b>保存于 <code>.idea/aigitmuse-project.xml</code>。快捷键：<code>Alt+Shift+G</code> 生成，<code>Alt+Shift+R</code> 润色/切风格。</html>"
            )))
            add(cbProjEnabled)
        }

        val topStack = JPanel(BorderLayout(0, 5)).apply {
            add(optionsBox, BorderLayout.NORTH)
            add(promptHeader, BorderLayout.SOUTH)
        }

        taProjPrompt.lineWrap = true
        taProjPrompt.wrapStyleWord = true
        attachDocListener(taProjPrompt) {
            if (!updatingUi) {
                projectPromptWorking = taProjPrompt.text
                modifiedFlag = true
            }
        }
        p.add(topStack, BorderLayout.NORTH)
        p.add(JBScrollPane(taProjPrompt), BorderLayout.CENTER)
        return p
    }

    private fun buildProxyTab(): JComponent {
        val p = JPanel(BorderLayout(0, 6)).apply { border = JBUI.Borders.emptyTop(6) }
        val bar = JPanel(FlowLayout(FlowLayout.LEFT, 6, 0))
        bar.add(JButton(tr("+ Add Proxy", "+ 新增代理")).apply {
            addActionListener {
                syncProxiesFromTable()
                proxies.add(ProxyConfig("px-${System.currentTimeMillis()}", tr("Local Proxy", "本地代理"), ProxyType.HTTP.wireValue, "127.0.0.1", 7890, ""))
                modifiedFlag = true
                refreshProxyTable()
                refreshProxyCombo()
            }
        })
        bar.add(JButton(tr("Test Connection", "测试连通性")).apply {
            addActionListener {
                syncProxiesFromTable()
                val row = proxyTable.selectedRow.takeIf { it in proxies.indices } ?: 0
                if (row !in proxies.indices) return@addActionListener
                val px = proxies[row]
                proxyLoadingIcon.isVisible = true
                proxyLoadingIcon.resume()
                lbProxyStatus.text = tr("Testing ${px.host}:${px.port}...", "正在测试 ${px.host}:${px.port}...")
                ApplicationManager.getApplication().executeOnPooledThread {
                    val (ok, msg) = ProxyHttpClientFactory.testTcp(px.host, px.port)
                    SwingUtilities.invokeLater {
                        proxyLoadingIcon.suspend()
                        proxyLoadingIcon.isVisible = false
                        lbProxyStatus.text = (if (ok) "[OK] " else "[ERR] ") + msg
                        if (ok) Messages.showInfoMessage(project, "${px.name} (${px.host}:${px.port})\n$msg", "AIGitMuse Proxy")
                        else Messages.showErrorDialog(project, "${px.name} (${px.host}:${px.port})\n$msg", "AIGitMuse Proxy")
                    }
                }
            }
        })
        bar.add(JButton(tr("- Delete", "- 删除代理")).apply {
            addActionListener {
                syncProxiesFromTable()
                val row = proxyTable.selectedRow
                if (row in proxies.indices) {
                    proxies.removeAt(row)
                    modifiedFlag = true
                    refreshProxyTable()
                    refreshProxyCombo()
                }
            }
        })
        bar.add(proxyLoadingIcon)
        proxyTableModel.setColumnIdentifiers(arrayOf(
            tr("Name", "名称"), tr("Type", "协议"), tr("Host", "主机"), tr("Port", "端口"), tr("User", "用户名")
        ))
        proxyTable.columnModel.getColumn(1).cellEditor = DefaultCellEditor(ComboBox(ProxyType.entries.map { it.wireValue }.toTypedArray()))
        p.add(bar, BorderLayout.NORTH)
        p.add(JBScrollPane(proxyTable), BorderLayout.CENTER)
        p.add(lbProxyStatus, BorderLayout.SOUTH)
        return p
    }

    private fun buildAboutTab(): JComponent {
        val html = if (I18n.isZh(uiLang)) """
            <html><body style='padding:10px; font-family:sans-serif'>
            <h2>AIGitMuse v0.1.5</h2>
            <p>面向 IntelliJ IDEA 与 VS Code 的极轻量开源 AI Git Commit 助手（零后台进程、双端原生、BYOK 自带密钥）。</p>
            <ul>
              <li>支持 OpenAI Chat Completions / OpenAI Responses / Anthropic Messages 三协议</li>
              <li>支持一键拉取可用模型目录、单模型思考等级与真实对话测试</li>
              <li>支持自动学习当前项目历史提交规范（默认参考最近 10 条，可自定义）</li>
              <li>支持可选的提交补充信息弹窗（快速附加 Bug / 需求编码或背景说明）</li>
              <li>支持全局提示词 + 当前项目提示词自动组合</li>
              <li>支持 HTTP / HTTPS / SOCKS5 / SOCKS5h 命名代理</li>
              <li>支持 JSON 配置选择性导出与导入（IDEA 与 VS Code 互通）</li>
              <li>支持离线安装包与纯内网私有大模型</li>
            </ul>
            <p><b>License:</b> MIT &nbsp;|&nbsp; <b>GitHub:</b> https://github.com/wahllllll/AIGitMuse</p>
            </body></html>
        """.trimIndent() else """
            <html><body style='padding:10px; font-family:sans-serif'>
            <h2>AIGitMuse v0.1.5</h2>
            <p>Lightweight, native AI Git Commit assistant for IntelliJ IDEA &amp; VS Code (zero background daemon, BYOK, offline ready).</p>
            <ul>
              <li>Supports OpenAI Chat Completions, OpenAI Responses, and Anthropic Messages</li>
              <li>One-click model discovery, per-model thinking effort, and live chat testing</li>
              <li>Auto-learn commit style from current repo's recent Git history (default 10 commits, configurable)</li>
              <li>Optional supplemental info popup on commit (attach Bug/Requirement IDs or extra notes)</li>
              <li>Global Prompt + per-project Prompt composition</li>
              <li>Named HTTP / HTTPS / SOCKS5 / SOCKS5h proxy routing</li>
              <li>Selective JSON config export &amp; import (cross-IDE compatible with VS Code)</li>
              <li>Self-contained offline installation &amp; intranet LLM support</li>
            </ul>
            <p><b>License:</b> MIT &nbsp;|&nbsp; <b>GitHub:</b> https://github.com/wahllllll/AIGitMuse</p>
            </body></html>
        """.trimIndent()
        return JPanel(BorderLayout()).apply { add(JBLabel(html), BorderLayout.NORTH) }
    }

    private fun attachDocListener(comp: javax.swing.text.JTextComponent, onChange: () -> Unit) {
        val l = object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent?) = onChange()
            override fun removeUpdate(e: DocumentEvent?) = onChange()
            override fun changedUpdate(e: DocumentEvent?) = onChange()
        }
        comp.document.addDocumentListener(l)
    }

    private fun currentProvider(): ProviderConfig? {
        val idx = providerList.selectedIndex
        return if (idx in providers.indices) providers[idx] else providers.firstOrNull()
    }

    private fun formatProviderLabel(p: ProviderConfig): String {
        val name = p.name.ifBlank { p.id }
        return if (p.id == activeProviderId) "★ $name" else name
    }

    private fun refreshProviderListLabelsOnly() {
        updatingUi = true
        for (i in providers.indices) {
            if (i < providerListModel.size()) {
                val label = formatProviderLabel(providers[i])
                if (providerListModel.getElementAt(i) != label) providerListModel.setElementAt(label, i)
            }
        }
        updatingUi = false
    }

    private fun updateActiveSummary() {
        val p = providers.firstOrNull { it.id == activeProviderId }
        val m = p?.models?.firstOrNull { it.id == activeModelId }
        lbActiveSummary.text = when {
            p != null && m != null -> tr(
                "<html><span style='color:#57965c'>●</span> Default: <b>${p.name}</b> / <b>${m.name.ifBlank { m.id }}</b></html>",
                "<html><span style='color:#57965c'>●</span> 当前默认：<b>${p.name}</b> / <b>${m.name.ifBlank { m.id }}</b></html>"
            )
            p != null -> tr(
                "<html><span style='color:#d9a043'>●</span> Default Provider: <b>${p.name}</b> (no default model checked — will prompt on Commit click)</html>",
                "<html><span style='color:#d9a043'>●</span> 默认站点：<b>${p.name}</b>（未勾选默认模型 — 点击提交图标时将弹窗选择）</html>"
            )
            else -> tr(
                "<html><span style='color:#d9a043'>●</span> No default provider set (clicking Commit icon will pop up a quick selector)</html>",
                "<html><span style='color:#d9a043'>●</span> 未设置默认站点（点击 Commit 图标时将在上方弹出站点/模型选择菜单）</html>"
            )
        }
    }

    private fun updateEndpointPreview() {
        val proto = cbProtocol.selectedItem as? ApiProtocol ?: ApiProtocol.OPENAI_COMPLETIONS
        tfBaseUrl.emptyText.text = proto.placeholder
        val localHint = if (ProtocolEndpoints.isLocalBaseUrl(tfBaseUrl.text)) tr(" (Local · API Key optional)", "（本地地址 · 可免填 API Key）") else ""
        lbEndpointPreview.text = "POST " + ProtocolEndpoints.computeChatEndpoint(proto, tfBaseUrl.text) + localHint
    }

    private fun syncPromptOptionsFromUi() {
        learnCommitStyleWorking = cbLearnCommitStyle.isSelected
        commitHistoryCountWorking = ((spCommitHistoryCount.value as? Number)?.toInt() ?: 10).coerceIn(1, 50)
        onlyMyCommitsWorking = cbOnlyMyCommits.isSelected
        promptSupplementalInfoWorking = cbPromptSupplementalInfo.isSelected
        preCommitCheckWorking = cbPreCommitCheck.isSelected
        globalPromptWorking = taGlobalPrompt.text
        projectEnabledWorking = cbProjEnabled.isSelected
        projectPromptWorking = taProjPrompt.text
    }

    private fun refreshAllUi() {
        updatingUi = true
        refreshProxyTable()
        refreshProxyCombo()
        cbLearnCommitStyle.isSelected = learnCommitStyleWorking
        spCommitHistoryCount.value = commitHistoryCountWorking.coerceIn(1, 50)
        spCommitHistoryCount.isEnabled = learnCommitStyleWorking
        cbOnlyMyCommits.isSelected = onlyMyCommitsWorking
        cbOnlyMyCommits.isEnabled = learnCommitStyleWorking
        cbPromptSupplementalInfo.isSelected = promptSupplementalInfoWorking
        cbPreCommitCheck.isSelected = preCommitCheckWorking
        taGlobalPrompt.text = globalPromptWorking
        cbProjEnabled.isSelected = projectEnabledWorking
        taProjPrompt.text = projectPromptWorking
        updatingUi = false
        val initIdx = providers.indexOfFirst { it.id == activeProviderId }.coerceAtLeast(0)
        refreshProviderList(initIdx)
        updateActiveSummary()
    }

    private fun refreshProviderList(selectIdx: Int) {
        updatingUi = true
        providerListModel.clear()
        providers.forEach { providerListModel.addElement(formatProviderLabel(it)) }
        val idx = selectIdx.coerceIn(0, (providers.size - 1).coerceAtLeast(0))
        if (providers.isNotEmpty()) {
            providerList.selectedIndex = idx
            lastSelectedProviderIndex = idx
        }
        updatingUi = false
        loadSelectedProviderToForm()
        updateActiveSummary()
    }

    private fun loadSelectedProviderToForm() {
        val p = currentProvider() ?: return
        updatingUi = true
        tfProvName.text = p.name
        cbDefaultProvider.isSelected = (p.id == activeProviderId)
        cbProtocol.selectedItem = ApiProtocol.fromWire(p.protocol)
        tfBaseUrl.text = p.baseUrl
        pfApiKey.text = apiKeys[p.id].orEmpty()
        pfApiKey.echoChar = if (keyVisible) 0.toChar() else defaultEchoChar
        selectProxyComboById(p.proxyId)
        updateEndpointPreview()
        refreshModelTable(p)
        updatingUi = false
    }

    private fun syncCurrentProviderFromForm() {
        syncProviderAtIndex(providerList.selectedIndex)
    }

    private fun syncProviderAtIndex(idx: Int) {
        if (idx !in providers.indices) return
        val p = providers[idx]
        p.name = tfProvName.text.trim().ifEmpty { p.id }
        p.protocol = (cbProtocol.selectedItem as? ApiProtocol ?: ApiProtocol.OPENAI_COMPLETIONS).wireValue
        p.baseUrl = tfBaseUrl.text.trim()
        val keyVal = String(pfApiKey.password)
        if (apiKeys[p.id] != keyVal) {
            apiKeys[p.id] = keyVal
            dirtyApiKeys.add(p.id)
        }
        p.proxyId = selectedProxyId()
        syncModelsFromTable(p)
    }

    private fun syncModelsFromTable(p: ProviderConfig) {
        if (modelTable.isEditing) modelTable.cellEditor?.stopCellEditing()
        val updated = mutableListOf<ModelEntry>()
        for (r in 0 until modelTableModel.rowCount) {
            val isDef = modelTableModel.getValueAt(r, 0) as? Boolean ?: false
            val id = modelTableModel.getValueAt(r, 1)?.toString()?.trim().orEmpty()
            val name = modelTableModel.getValueAt(r, 2)?.toString()?.trim().orEmpty().ifEmpty { id }
            val eff = modelTableModel.getValueAt(r, 3)?.toString()?.trim().orEmpty().ifEmpty { ThinkingEffort.OFF.wireValue }
            if (id.isNotEmpty()) {
                updated.add(ModelEntry(id, name, eff))
                if (isDef) {
                    activeProviderId = p.id
                    activeModelId = id
                }
            }
        }
        p.models = updated
    }

    private fun refreshModelTable(p: ProviderConfig) {
        updatingUi = true
        modelTableModel.rowCount = 0
        for (m in p.models) {
            val isDef = activeProviderId == p.id && activeModelId == m.id
            modelTableModel.addRow(arrayOf<Any>(isDef, m.id, m.name, m.effort))
        }
        updatingUi = false
    }

    private fun refreshProxyTable() {
        proxyTableModel.rowCount = 0
        for (px in proxies) proxyTableModel.addRow(arrayOf(px.name, px.type, px.host, px.port.toString(), px.username))
    }

    private fun syncProxiesFromTable() {
        if (proxyTable.isEditing) proxyTable.cellEditor?.stopCellEditing()
        for (r in 0 until minOf(proxyTableModel.rowCount, proxies.size)) {
            proxies[r].name = proxyTableModel.getValueAt(r, 0)?.toString()?.trim().orEmpty()
            proxies[r].type = proxyTableModel.getValueAt(r, 1)?.toString()?.trim().orEmpty()
            proxies[r].host = proxyTableModel.getValueAt(r, 2)?.toString()?.trim().orEmpty().ifEmpty { "127.0.0.1" }
            proxies[r].port = proxyTableModel.getValueAt(r, 3)?.toString()?.trim()?.toIntOrNull() ?: 7890
            proxies[r].username = proxyTableModel.getValueAt(r, 4)?.toString()?.trim().orEmpty()
        }
    }

    private fun refreshProxyCombo() {
        val currentId = selectedProxyId()
        cbProxy.removeAllItems()
        cbProxy.addItem("direct | " + tr("Direct", "直连 (Direct)"))
        cbProxy.addItem("system | " + tr("IDE System Proxy", "跟随 IDE 系统代理"))
        for (px in proxies) cbProxy.addItem("${px.id} | ${px.name} (${px.type}://${px.host}:${px.port})")
        selectProxyComboById(currentId)
    }

    private fun selectedProxyId(): String =
        cbProxy.selectedItem?.toString()?.substringBefore(" | ")?.trim().orEmpty().ifEmpty { "direct" }

    private fun selectProxyComboById(id: String) {
        for (i in 0 until cbProxy.itemCount) {
            if (cbProxy.getItemAt(i).startsWith("$id | ")) {
                cbProxy.selectedIndex = i
                return
            }
        }
        if (cbProxy.itemCount > 0) cbProxy.selectedIndex = 0
    }

    /** Ensures Display Name, Base URL, and API Key are filled before model actions. */
    private fun validateProviderRequiredFields(): Boolean {
        syncCurrentProviderFromForm()
        val missing = mutableListOf<String>()
        var firstFocus: JComponent? = null
        if (tfProvName.text.trim().isEmpty()) {
            missing.add(tr("Display Name", "显示名称"))
            if (firstFocus == null) firstFocus = tfProvName
        }
        if (tfBaseUrl.text.trim().isEmpty()) {
            missing.add(tr("Base URL", "API 地址"))
            if (firstFocus == null) firstFocus = tfBaseUrl
        }
        if (String(pfApiKey.password).trim().isEmpty() && !ProtocolEndpoints.isLocalBaseUrl(tfBaseUrl.text)) {
            missing.add("API Key")
            if (firstFocus == null) firstFocus = pfApiKey
        }
        if (missing.isNotEmpty()) {
            val sep = if (I18n.isZh(uiLang)) "、" else ", "
            Messages.showWarningDialog(
                project,
                tr(
                    "Please fill in the required provider fields first: ${missing.joinToString(sep)}",
                    "请先填写站点必填项：${missing.joinToString(sep)}"
                ),
                "AIGitMuse"
            )
            firstFocus?.requestFocusInWindow()
            return false
        }
        return true
    }

    private fun setModelLoading(busy: Boolean, label: String = "") {
        btnFetchModels.isEnabled = !busy
        btnTestModel.isEnabled = !busy
        loadingIcon.isVisible = busy
        lbLoadingText.isVisible = busy
        lbLoadingText.text = label
        if (busy) loadingIcon.resume() else loadingIcon.suspend()
    }

    private fun doDiscoverModels() {
        if (!validateProviderRequiredFields()) return
        syncProxiesFromTable()
        val p = currentProvider() ?: return
        setModelLoading(true, tr("Fetching models...", "正在拉取模型列表..."))
        ApplicationManager.getApplication().executeOnPooledThread {
            val res = LlmClient.discoverModels(
                protocol = ApiProtocol.fromWire(p.protocol),
                baseUrl = p.baseUrl,
                apiKey = apiKeys[p.id].orEmpty(),
                proxyId = p.proxyId,
                proxies = proxies,
                proxyPassResolver = { proxyPasswords[it].orEmpty() }
            )
            SwingUtilities.invokeLater {
                setModelLoading(false)
                if (!res.ok) {
                    Messages.showErrorDialog(
                        project,
                        tr("Failed to fetch models (${res.ms}ms):\n${res.error}", "获取可用模型失败（${res.ms}ms）：\n${res.error}"),
                        "AIGitMuse"
                    )
                    return@invokeLater
                }
                if (res.models.isEmpty()) {
                    Messages.showInfoMessage(project, tr("Endpoint returned 0 models.", "接口返回 0 个模型。"), "AIGitMuse")
                    return@invokeLater
                }
                val existing = p.models.map { it.id }.toSet()
                val searchField = JBTextField().apply { emptyText.text = tr("Filter models...", "输入关键词过滤模型...") }
                val checkboxes = res.models.map { m ->
                    JBCheckBox("${m.id}" + if (m.name != m.id) "  (${m.name})" else "", existing.contains(m.id)).apply {
                        isEnabled = !existing.contains(m.id)
                    }
                }
                val listPanel = JPanel(GridLayout(0, 1, 0, 3))
                fun rebuildChecks(q: String) {
                    listPanel.removeAll()
                    val lower = q.trim().lowercase()
                    checkboxes.forEachIndexed { i, cb ->
                        val m = res.models[i]
                        if (lower.isEmpty() || m.id.lowercase().contains(lower) || m.name.lowercase().contains(lower)) {
                            listPanel.add(cb)
                        }
                    }
                    listPanel.revalidate()
                    listPanel.repaint()
                }
                rebuildChecks("")
                attachDocListener(searchField) { rebuildChecks(searchField.text) }

                val dlg = object : DialogWrapper(project) {
                    init {
                        title = tr("Select Models to Import (${res.models.size} found in ${res.ms}ms)", "选择要导入的模型（共 ${res.models.size} 个，${res.ms}ms）")
                        init()
                    }
                    override fun createCenterPanel(): JComponent {
                        val box = JPanel(BorderLayout(0, 6)).apply { preferredSize = Dimension(460, 340) }
                        box.add(searchField, BorderLayout.NORTH)
                        box.add(JBScrollPane(listPanel), BorderLayout.CENTER)
                        return box
                    }
                }
                if (dlg.showAndGet()) {
                    var addedCount = 0
                    res.models.forEachIndexed { i, m ->
                        if (checkboxes[i].isEnabled && checkboxes[i].isSelected) {
                            p.models.add(ModelEntry(m.id, m.name, ThinkingEffort.OFF.wireValue))
                            addedCount++
                        }
                    }
                    if (addedCount > 0) {
                        modifiedFlag = true
                        refreshModelTable(p)
                    }
                }
            }
        }
    }

    private fun doTestSelectedModel() {
        if (!validateProviderRequiredFields()) return
        syncProxiesFromTable()
        val p = currentProvider() ?: return
        val row = modelTable.selectedRow.takeIf { it in p.models.indices } ?: 0
        if (row !in p.models.indices) {
            Messages.showWarningDialog(project, tr("Please add at least one model first.", "请先添加至少一个模型。"), "AIGitMuse")
            return
        }
        val m = p.models[row]
        setModelLoading(true, tr("Testing ${m.id}...", "正在测试 ${m.id}..."))
        ApplicationManager.getApplication().executeOnPooledThread {
            val res = LlmClient.testModelChat(
                provider = p,
                apiKey = apiKeys[p.id].orEmpty(),
                modelId = m.id,
                effort = ThinkingEffort.fromWire(m.effort),
                proxies = proxies,
                proxyPassResolver = { proxyPasswords[it].orEmpty() }
            )
            SwingUtilities.invokeLater {
                setModelLoading(false)
                if (res.ok) {
                    Messages.showInfoMessage(
                        project,
                        tr(
                            "Provider: ${p.name}\nModel: ${m.id}\nLatency: ${res.ms}ms\nReply: ${res.reply}",
                            "站点：${p.name}\n模型：${m.id}\n耗时：${res.ms}ms\n响应：${res.reply}"
                        ),
                        tr("AIGitMuse — Model Test Passed", "AIGitMuse — 模型测试通过")
                    )
                } else {
                    Messages.showErrorDialog(
                        project,
                        tr(
                            "Provider: ${p.name}\nModel: ${m.id}\nLatency: ${res.ms}ms\nError: ${res.error}",
                            "站点：${p.name}\n模型：${m.id}\n耗时：${res.ms}ms\n错误：${res.error}"
                        ),
                        tr("AIGitMuse — Model Test Failed", "AIGitMuse — 模型测试失败")
                    )
                }
            }
        }
    }

    private fun doExportJson() {
        syncCurrentProviderFromForm()
        syncProxiesFromTable()
        val dlg = ExportConfigDialog(project, uiLang)
        if (!dlg.showAndGet()) return
        val json = ConfigTransferService.buildExportJson(
            activeProviderId = activeProviderId,
            activeModelId = activeModelId,
            providers = providers,
            globalPrompt = taGlobalPrompt.text,
            proxies = proxies,
            projectPrompt = ProjectPromptConfig(
                enabled = cbProjEnabled.isSelected,
                content = taProjPrompt.text,
                learnCommitStyle = cbLearnCommitStyle.isSelected,
                commitHistoryCount = ((spCommitHistoryCount.value as? Number)?.toInt() ?: 10).coerceIn(1, 50),
                onlyMyCommits = cbOnlyMyCommits.isSelected,
                promptSupplementalInfo = cbPromptSupplementalInfo.isSelected,
                preCommitCheck = cbPreCommitCheck.isSelected
            ),
            selection = dlg.getSelection(),
            apiKeyResolver = { apiKeys[it].orEmpty() },
            proxyPassResolver = { proxyPasswords[it].orEmpty() }
        )
        val title = tr("Export AIGitMuse Config", "导出 AIGitMuse 配置")
        val owner = SwingUtilities.getWindowAncestor(rootContainer)
        val fileDialog = when (owner) {
            is java.awt.Dialog -> java.awt.FileDialog(owner, title, java.awt.FileDialog.SAVE)
            is java.awt.Frame -> java.awt.FileDialog(owner, title, java.awt.FileDialog.SAVE)
            else -> java.awt.FileDialog(null as java.awt.Frame?, title, java.awt.FileDialog.SAVE)
        }
        fileDialog.file = "aigitmuse-config.json"
        fileDialog.setFilenameFilter { _, name -> name.endsWith(".json", ignoreCase = true) }
        fileDialog.isVisible = true
        val dir = fileDialog.directory ?: return
        val rawName = fileDialog.file ?: return
        val fileName = if (rawName.endsWith(".json", ignoreCase = true)) rawName else "$rawName.json"
        val targetFile = File(dir, fileName)
        targetFile.writeText(json, StandardCharsets.UTF_8)
        Messages.showInfoMessage(project, tr("Exported to:\n${targetFile.absolutePath}", "配置已导出至：\n${targetFile.absolutePath}"), "AIGitMuse")
    }

    private fun doImportJson() {
        val desc = FileChooserDescriptorFactory.createSingleFileDescriptor("json")
        val vf = FileChooser.chooseFile(desc, project, null) ?: return
        try {
            val text = File(vf.path).readText(StandardCharsets.UTF_8)
            val payload = ConfigTransferService.parseImportJson(text)
            val dlg = ImportConfigDialog(project, payload, uiLang)
            if (!dlg.showAndGet()) return
            apply()
            val imported = ConfigTransferService.applyImport(
                payload = payload,
                selection = dlg.getSelection(),
                mode = dlg.getMode(),
                targetGlobal = global,
                targetProject = projectState,
                apiKeySaver = SecretStore::setApiKeyAsync,
                proxyPassSaver = SecretStore::setProxyPasswordAsync
            )
            reset()
            refreshAllUi()
            Messages.showInfoMessage(
                project,
                tr("Imported successfully: ${imported.joinToString(", ")}", "已成功导入：${imported.joinToString("、")}"),
                "AIGitMuse"
            )
        } catch (ex: Exception) {
            Messages.showErrorDialog(project, tr("Import failed: ${ex.message}", "导入失败：${ex.message}"), "AIGitMuse")
        }
    }

    override fun isModified(): Boolean = modifiedFlag

    /** Instant non-blocking Apply: persists non-secret XML immediately and writes dirty keys asynchronously off-EDT! */
    override fun apply() {
        syncCurrentProviderFromForm()
        syncProxiesFromTable()
        global.language = uiLang
        global.activeProviderId = activeProviderId
        global.activeModelId = activeModelId
        global.providers = providers.map { p -> p.copy(models = p.models.map { it.copy() }.toMutableList()) }.toMutableList()
        global.proxies = proxies.map { it.copy() }.toMutableList()
        syncPromptOptionsFromUi()
        global.globalPrompt = globalPromptWorking.ifBlank { ProtocolEndpoints.DEFAULT_GLOBAL_PROMPT }

        // Only persist actually modified secrets, and always off-EDT so Apply NEVER lags!
        dirtyApiKeys.toList().forEach { id -> SecretStore.setApiKeyAsync(id, apiKeys[id].orEmpty()) }
        dirtyApiKeys.clear()
        dirtyProxyPasswords.toList().forEach { id -> SecretStore.setProxyPasswordAsync(id, proxyPasswords[id].orEmpty()) }
        dirtyProxyPasswords.clear()

        projectState.enabled = projectEnabledWorking
        projectState.content = projectPromptWorking
        projectState.learnCommitStyle = learnCommitStyleWorking
        projectState.commitHistoryCount = commitHistoryCountWorking.coerceIn(1, 50)
        projectState.onlyMyCommits = onlyMyCommitsWorking
        projectState.promptSupplementalInfo = promptSupplementalInfoWorking
        projectState.preCommitCheck = preCommitCheckWorking
        modifiedFlag = false
    }

    override fun reset() {
        uiLang = global.language.ifBlank { "en" }
        providers.clear()
        global.providers.forEach { p ->
            providers.add(p.copy(models = p.models.map { it.copy() }.toMutableList()))
            SecretStore.getApiKeyCached(p.id)?.let { apiKeys[p.id] = it }
        }
        proxies.clear()
        global.proxies.forEach { px -> proxies.add(px.copy()) }
        activeProviderId = global.activeProviderId
        activeModelId = global.activeModelId
        learnCommitStyleWorking = projectState.learnCommitStyle
        commitHistoryCountWorking = projectState.commitHistoryCount.coerceIn(1, 50)
        onlyMyCommitsWorking = projectState.onlyMyCommits
        promptSupplementalInfoWorking = projectState.promptSupplementalInfo
        preCommitCheckWorking = projectState.preCommitCheck
        globalPromptWorking = global.globalPrompt
        projectEnabledWorking = projectState.enabled
        projectPromptWorking = projectState.content
        dirtyApiKeys.clear()
        dirtyProxyPasswords.clear()
        modifiedFlag = false
    }
}
