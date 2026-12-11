package com.aigitmuse.settings

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.project.Project
import com.intellij.util.xmlb.XmlSerializerUtil

@State(name = "AIGitMuseProjectSettings", storages = [Storage("aigitmuse-project.xml")])
@Service(Service.Level.PROJECT)
class ProjectSettingsState : PersistentStateComponent<ProjectSettingsState> {
    var enabled: Boolean = false
    var content: String = ""
    var learnCommitStyle: Boolean = true
    var commitHistoryCount: Int = 10
    var onlyMyCommits: Boolean = false
    var promptSupplementalInfo: Boolean = false
    var preCommitCheck: Boolean = true
    var recentSupplementalInfos: MutableList<String> = mutableListOf()

    override fun getState(): ProjectSettingsState = this

    override fun loadState(state: ProjectSettingsState) {
        XmlSerializerUtil.copyBean(state, this)
        commitHistoryCount = if (commitHistoryCount <= 0) 10 else commitHistoryCount.coerceIn(1, 50)
        if (recentSupplementalInfos.size > MAX_RECENT_SUPPLEMENTAL) {
            recentSupplementalInfos = recentSupplementalInfos.take(MAX_RECENT_SUPPLEMENTAL).toMutableList()
        }
    }

    /** Prepends non-blank supplemental info into MRU history (deduplicated, max 5 entries). */
    fun recordSupplementalInfo(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        recentSupplementalInfos.removeAll { it == clean }
        recentSupplementalInfos.add(0, clean)
        while (recentSupplementalInfos.size > MAX_RECENT_SUPPLEMENTAL) {
            recentSupplementalInfos.removeAt(recentSupplementalInfos.lastIndex)
        }
    }

    companion object {
        const val MAX_RECENT_SUPPLEMENTAL = 5
        fun getInstance(project: Project): ProjectSettingsState =
            project.getService(ProjectSettingsState::class.java)
    }
}
