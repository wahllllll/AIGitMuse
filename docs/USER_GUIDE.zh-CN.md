# AIGitMuse 完整使用手册（分步教程）

> [English](./USER_GUIDE.md) | **简体中文** | [日本語](./USER_GUIDE.ja.md)
> 返回 [中文 README](../README.zh-CN.md)

本手册手把手带你完成 **IntelliJ IDEA** 与 **VS Code / Cursor / Trae** 的安装、模型配置、提示词定制、跨电脑 JSON 导入导出及一键生成 Commit 全流程。

---

## 一、IntelliJ IDEA 使用步骤（2024.1 – 2026.2+ 全系通用）

### 第一步：获取插件安装包
* **方式 A：下载离线安装包（推荐，内网/无市场环境也能装）**
  打开 GitHub [Releases 发布页](https://github.com/wahllllll/AIGitMuse/releases)，点击下载最新版本的 **`AIGitMuse-0.1.1-intellij.zip`**。
* **方式 B：插件市场在线搜索**
  上架 JetBrains Marketplace 后，可直接在 IDEA 的 `Plugins → Marketplace` 搜索 **`AIGitMuse`** 点击 **Install** 安装。

### 第二步：离线导入到 IDEA
1. 打开 IDEA，进入 **`Settings`**（Windows `Ctrl+Alt+S` / macOS `Cmd+,`）→ **`Plugins`**。
2. 点击顶部右侧的齿轮图标 **⚙** → 选择 **`Install Plugin from Disk...`**。
3. 选中刚才下载的 **`AIGitMuse-0.1.1-intellij.zip`**，点击 **OK**，按提示重启 IDEA。
4. 重启后在 **Installed** 列表中可以看到带有双龙护 M 图标的 **AIGitMuse** 已启用。

### 第三步：打开插件设置页（可切换中/英文）
1. 进入 **`Settings → Tools → AIGitMuse`**。
2. 默认界面为英文；点击右上角 **`EN / 中文`** 按钮即可实时切换为简体中文界面（自动记住你的选择）。

### 第四步：配置服务商站点、代理与模型
1. *（可选，若你的接口需要代理访问）* 先切到 **`代理`** Tab：
   * 已内置默认模板 **`Local Clash (HTTP · 127.0.0.1:7890)`**。
   * 点击 **`+ 新增代理`** 可添加 HTTP / HTTPS / SOCKS5 / SOCKS5h 代理，点 **`测试连通性`** 验证是否畅通。
2. 切回 **`模型配置`** Tab：
   * 选中左侧站点或点 **`+ 新增`** 新建一个站点。
   * 填写带 `*` 号的 3 个必填项：
     * **`* 显示名称`**：如 `DeepSeek`、`OpenAI` 或你的中转站名称（输入时左侧列表会实时同步更新）。
     * **`API 协议`**：下拉选择 **`OpenAI Chat Completions`**、**`OpenAI Responses`** 或 **`Anthropic Messages`**。
     * **`* API 地址`**：参考输入框占位示例与下方实时 **`请求预览`**（再也不用猜要不要加 `/v1`）。
     * **`* API Key`**：粘贴密钥，可点右侧 **`显示`** 按钮核对；密钥异步加密保存在系统 `PasswordSafe`，点击 Apply 零卡顿。
     * **`网络代理`**：选择直连、系统代理或刚才在代理页配置的节点。
3. 点击 **`获取可用模型`**：
   * 插件会显示原生 Loading 动画并拉取该站点可用模型，弹出支持**关键词搜索**的多选窗口，勾选需要的模型点 **OK** 导入（也可点 **`+ 添加`** 手动填写模型 ID）。
4. 按需调整每个模型的 **`思考等级`**（写 Commit 推荐 `off` 或 `low`，响应最快），选中一行点击 **`测试选中模型`** 验证真实连通与耗时。
5. 勾选目标模型前的 **`默认`** 单选框（或勾选 **`设为默认站点`**），点击底部 **`Apply`** / **`OK`** 保存。

### 第五步：自定义全局与当前项目提示词（可选）
* **全局提示词（Tab 2）**：已预置符合 Conventional Commits 的中文模板（标题 + `- ` 要点列表），支持 `{{branch}}`、`{{files}}`、`{{diff}}`、`{{project_prompt}}` 变量，随时可点 **`恢复默认`**。
* **当前项目提示词（Tab 3）**：按项目保存在 `.idea/aigitmuse-project.xml`，勾选启用后会自动与全局提示词组合生效（例如限定本项目 Scope、要求携带需求单号或改用英文提交）。

### 第六步：在 Git Commit 面板一键生成提交信息
1. 打开 IDEA 左侧 **Commit** 面板（`Alt+0` / `Cmd+0`）。
2. 勾选本次要提交的文件（AIGitMuse **只分析你勾选的文件**）。
3. 点击 Commit 输入框上方工具栏的 **AIGitMuse** 图标：
   * 未勾选任何文件 → 弹出提示提醒你先选文件。
   * 未设置默认站点或默认模型 → 在图标附近直接弹出快捷选择菜单，点选任意站点/模型即可立刻生成。
   * 插件自动识别新增/修改/删除/重命名 Diff 并**流式回填**到输入框；生成中再次点击图标可随时取消。

---

## 二、配置选择性导出与导入（换电脑 / IDEA ↔ VS Code 互通）

1. 在 **`Settings → Tools → AIGitMuse`** 右上角点击 **`导出配置`**。
2. 可点 **`全选`**，或只勾选 **模型配置** / **全局提示词** / **代理配置** / **当前项目提示词**；换机迁移时勾选 **包含 API Key 与代理密码**，保存为 `aigitmuse-config.json`。
3. 在另一台电脑（或 **VS Code**）中点击 **`导入配置`**，选择该 JSON 文件，勾选要恢复的项并选择 **合并** 或 **覆盖** 即可一键完成迁移。

---

## 三、VS Code / Cursor / Trae 快速使用步骤

1. 在 [Releases 发布页](https://github.com/wahllllll/AIGitMuse/releases) 下载 **`aigitmuse-0.1.1-vscode.vsix`**。
2. 打开 Extensions 面板右上角 **`⋯ → Install from VSIX...`** 选择导入（或命令行执行 `code --install-extension aigitmuse-0.1.1-vscode.vsix`）。
3. 按 `Ctrl+Shift+P` 搜索运行 **`AIGitMuse: Open Settings`** 配置模型，或运行 **`AIGitMuse: Import Config (JSON)`** 直接导入你在 IDEA 导出的 JSON 配置。
4. 在 **Source Control** 暂存文件后，点击面板顶部的 **AIGitMuse** 图标即可流式生成提交信息。
