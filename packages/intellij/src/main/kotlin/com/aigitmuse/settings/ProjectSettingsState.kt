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

    override fun getState(): ProjectSettingsState = this

    override fun loadState(state: ProjectSettingsState) {
        XmlSerializerUtil.copyBean(state, this)
    }

    companion object {
        fun getInstance(project: Project): ProjectSettingsState =
            project.getService(ProjectSettingsState::class.java)
    }
}
