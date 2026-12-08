package com.aigitmuse.settings

import com.aigitmuse.model.ConfigExportV1
import com.aigitmuse.model.ExportSelection
import com.aigitmuse.model.ImportMode
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import java.awt.GridLayout
import javax.swing.JComponent
import javax.swing.JPanel

class ExportConfigDialog(project: Project?, private val lang: String) : DialogWrapper(project) {
    private fun tr(en: String, zh: String) = I18n.t(en, zh, lang)

    private val cbAll = JBCheckBox(tr("Select All Exportable Sections", "全选可导出项"), true)
    private val cbModels = JBCheckBox(tr("Models (Providers, protocols, models, thinking levels)", "模型配置（服务商站点、协议、模型列表、思考等级）"), true)
    private val cbGlobal = JBCheckBox(tr("Global Prompt", "全局提示词"), true)
    private val cbProxies = JBCheckBox(tr("Proxy Settings", "代理配置"), true)
    private val cbProject = JBCheckBox(tr("Current Project Prompt", "当前项目提示词"), false)
    private val cbSecrets = JBCheckBox(tr("Include API Keys & Proxy Passwords (for machine migration)", "包含 API Key 与代理密码（方便换机直接迁移）"), true)

    init {
        title = tr("Export AIGitMuse Config (JSON)", "导出 AIGitMuse 配置 (JSON)")
        cbAll.addActionListener {
            val sel = cbAll.isSelected
            cbModels.isSelected = sel
            cbGlobal.isSelected = sel
            cbProxies.isSelected = sel
            cbProject.isSelected = sel
        }
        init()
    }

    override fun createCenterPanel(): JComponent {
        val p = JPanel(GridLayout(0, 1, 0, 6))
        p.add(JBLabel(tr("Choose sections to export (JSON is compatible with IDEA & VS Code):", "选择要导出的配置模块（导出 JSON 同时兼容 IDEA 与 VS Code）：")))
        p.add(cbAll)
        p.add(cbModels)
        p.add(cbGlobal)
        p.add(cbProxies)
        p.add(cbProject)
        p.add(cbSecrets)
        return p
    }

    fun getSelection(): ExportSelection = ExportSelection(
        models = cbModels.isSelected,
        globalPrompt = cbGlobal.isSelected,
        proxies = cbProxies.isSelected,
        projectPrompt = cbProject.isSelected,
        includeSecrets = cbSecrets.isSelected
    )
}

class ImportConfigDialog(project: Project?, payload: ConfigExportV1, private val lang: String) : DialogWrapper(project) {
    private fun tr(en: String, zh: String) = I18n.t(en, zh, lang)
    private val s = payload.sections

    private val cbModels = JBCheckBox(
        tr("Models (${s.models?.providers?.size ?: 0} providers)", "模型配置（${s.models?.providers?.size ?: 0} 个站点）"),
        s.models != null
    ).apply { isEnabled = s.models != null }

    private val cbGlobal = JBCheckBox(
        tr("Global Prompt (${s.globalPrompt?.length ?: 0} chars)", "全局提示词（${s.globalPrompt?.length ?: 0} 字符）"),
        s.globalPrompt != null
    ).apply { isEnabled = s.globalPrompt != null }

    private val cbProxies = JBCheckBox(
        tr("Proxies (${s.proxies?.size ?: 0} entries)", "代理配置（${s.proxies?.size ?: 0} 条）"),
        s.proxies != null
    ).apply { isEnabled = s.proxies != null }

    private val cbProject = JBCheckBox(
        tr("Current Project Prompt", "当前项目提示词"),
        s.projectPrompt != null
    ).apply { isEnabled = s.projectPrompt != null }

    private val modeBox = ComboBox(arrayOf(
        tr("Merge (keep existing providers)", "合并（保留现有不同站点）"),
        tr("Replace selected sections", "覆盖所选项")
    ))

    init {
        title = tr("Import AIGitMuse Config (JSON)", "导入 AIGitMuse 配置 (JSON)")
        init()
    }

    override fun createCenterPanel(): JComponent {
        val p = JPanel(GridLayout(0, 1, 0, 6))
        p.add(JBLabel(tr("Detected sections in JSON file. Select what to import:", "检测到配置文件中的以下模块，勾选需要恢复的项目：")))
        p.add(cbModels)
        p.add(cbGlobal)
        p.add(cbProxies)
        p.add(cbProject)
        p.add(modeBox)
        return p
    }

    fun getSelection(): ExportSelection = ExportSelection(
        models = cbModels.isEnabled && cbModels.isSelected,
        globalPrompt = cbGlobal.isEnabled && cbGlobal.isSelected,
        proxies = cbProxies.isEnabled && cbProxies.isSelected,
        projectPrompt = cbProject.isEnabled && cbProject.isSelected,
        includeSecrets = true
    )

    fun getMode(): ImportMode = if (modeBox.selectedIndex == 1) ImportMode.REPLACE else ImportMode.MERGE
}
