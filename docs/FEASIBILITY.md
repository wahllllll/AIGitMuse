# AIGitMuse 实现可行性与架构设计文档

> **项目名称**：`AIGitMuse`  
> **项目定位**：面向 IntelliJ IDEA 与 VS Code 的轻量级开源 AI Git Commit 助手（双端原生、极低内存、BYOK 自带密钥、支持离线安装）  
> **设计阶段**：架构、品牌图标与交互设计（原型详见 [ui-prototype.html](./ui-prototype.html)，图标与宣传图位于 [assets/](./assets/)）

---

## 1. 可行性总结论

**结论：完全可行，技术路径成熟、无阻塞性风险，可零成本开源并同时支持在线市场安装与完全离线导入。**

| 评估维度 | 结论 | 核心依据 |
| :--- | :--- | :--- |
| **双端同仓开发** | 可行（方案 A：Monorepo） | 单一 Git 仓库维护 `shared/`（规范/Prompt/测试样例）+ `packages/intellij/`（Kotlin）+ `packages/vscode/`（TypeScript） |
| **轻量与低内存** | 可行且显著优于 Sidecar | 不打包任何 Node/Rust/Go 后台子进程，完全按需懒加载：IDEA 包 `< 2 MB`、常驻内存增量 `< 15 MB`；VS Code 包 `< 500 KB`、启动 `< 30 ms` |
| **IDEA Git 集成** | 官方公开 API 全支持 | 依赖内置 `Git4Idea` 插件，直接挂载 Commit 工具栏图标，精准读取用户勾选文件并流式回填输入框 |
| **VS Code Git 集成** | 官方公开 API 全支持 | 依赖内置 `vscode.git` 扩展，挂载 SCM 输入框顶部图标，读取暂存/变更 Diff 并流式回填 |
| **三协议与思考等级** | 已验证成熟 | `OpenAI Chat Completions` / `OpenAI Responses` / `Anthropic Messages` 均走标准 HTTP/SSE，无需引入笨重官方 SDK |
| **代理与密钥安全** | 完全可控 | 支持多命名代理（HTTP/HTTPS/SOCKS5/SOCKS5h）按服务商绑定；API Key 走 IDE 原生安全凭据库，绝不明文落盘 |
| **离线导入支持** | 原生全支持 | IDEA 产出全依赖自包含 `.zip`（`Install Plugin from Disk...`）；VS Code 产出单文件 `.vsix`（`Install from VSIX...`）；支持纯内网大模型 |
| **市场发布成本** | 免费（0 元） | JetBrains Marketplace、VS Code Marketplace、Open VSX 均免费发布，且可配 GitHub Actions 自动发版与上传离线包 |

---

## 2. 总体架构设计（方案 A：单仓双端原生）

### 2.1 为什么坚持“两端各自原生”而不是塞进后台进程？

AI Commit 的本质是 **「精准获取 IDE 选中的 Diff → 裁剪拼装 Prompt → 流式 HTTP 请求模型 → 写回原生 Commit 框」**，属于纯 I/O + 轻量文本处理场景：

1. **避免体积与内存膨胀**：如果为复用代码而内嵌 Node/Rust/Go 二进制，安装包会从 `< 2 MB` 涨到 `15~40 MB`，且需要交叉编译 Windows / macOS (x64 & arm64) / Linux 多个产物。
2. **避免企业终端拦截**：企业环境常配备透明加密或安全软件，插件自带未签名 `.exe` 子进程容易被拦截或误杀；纯 JVM（Kotlin）+ 纯 Extension Host（TS）完全运行在 IDE 自身可信进程内。
3. **IDE 原生体验无法被 CLI 替代**：IDEA 用户习惯在 Commit 树中**只勾选部分文件甚至部分代码块（Changelist）**，原生接入 `Git4Idea` 可以做到“勾哪几个文件就只分析哪几个文件”，比纯命令行 `git diff` 体验高一个量级。

### 2.2 推荐开源仓库结构

本目录 `AIGitMuse/` 后续可直接初始化为 Git 仓库并推送至 GitHub：

```text
AIGitMuse/
├── docs/
│   ├── FEASIBILITY.md                # 本文档：可行性与架构设计
│   ├── ui-prototype.html             # 可交互 UI 原型（5大视图：提交流程/5-Tab设置/VS Code/6款Icon/市场页）
│   └── assets/
│       ├── promo-overview-banner.png # Marketplace Overview 宣传横幅图
│       └── icons/                    # 6 款候选用插件图标（1024×1024 高清原图）
├── shared/
│   ├── prompts/
│   │   └── default-global-prompt.md  # 双端共用的默认全局提示词模板
│   ├── schemas/
│   │   └── config-schema.json        # 双端统一的配置语义与字段规范
│   └── fixtures/
│       └── diff-cases/               # 跨端一致的 Diff 裁剪与格式化测试用例（新增/修改/删除/大文件）
├── packages/
│   ├── intellij/                     # IntelliJ IDEA 插件（Kotlin + Gradle IntelliJ Platform Plugin 2.x）
│   │   ├── build.gradle.kts
│   │   └── src/main/
│   │       ├── kotlin/com/aigitmuse/
│   │       │   ├── action/           # Commit 工具栏图标 Action
│   │       │   ├── git/              # 变更识别（新增/删除/修改/重命名）与 Diff 构造
│   │       │   ├── llm/              # 三协议适配器、SSE 流式解析、模型拉取、对话测试
│   │       │   ├── net/              # 代理路由（Direct / System / HTTP / SOCKS5h）
│   │       │   ├── settings/         # 全局配置、项目配置、PasswordSafe 密钥管理、5-Tab Kotlin UI DSL
│   │       │   └── prompt/           # 全局 + 项目提示词合并与输出清洗
│   │       └── resources/
│   │           ├── META-INF/
│   │           │   ├── plugin.xml           # Overview 描述、What's New、Vendor、依赖声明
│   │           │   ├── pluginIcon.svg       # 40×40 亮色市场图标
│   │           │   └── pluginIcon_dark.svg  # 40×40 暗色市场图标
│   │           └── icons/
│   │               ├── aigitmuse.svg        # 16×16 Commit 工具栏图标（亮色）
│   │               └── aigitmuse_dark.svg   # 16×16 Commit 工具栏图标（暗色）
│   └── vscode/                       # VS Code / Cursor / Trae 插件（TypeScript + esbuild）
│       ├── package.json
│       ├── media/icon.png            # 128×128 / 256×256 市场图标
│       └── src/
│           ├── extension.ts          # SCM 按钮注册与生命周期
│           ├── git/                  # vscode.git 变更读取与 Diff 构造
│           ├── llm/                  # 同等三协议适配器与 SSE 流式解析
│           ├── net/                  # undici ProxyAgent / Socks5ProxyAgent
│           └── settings/             # SecretStorage 密钥管理 + 5-Tab Webview 设置页
├── .github/workflows/                # CI 校验 + Tag 触发三市场发布 + GitHub Release 离线包上传
├── LICENSE                           # MIT License
└── README.md
```

---

## 3. 核心功能实现可行性拆解

### 3.1 Git Commit 入口与核心交互（以 IDEA 为主，双端对齐）

| 交互步骤 | IntelliJ IDEA 实现方案（Kotlin + `Git4Idea`） | VS Code 实现方案（TypeScript + `vscode.git`） |
| :--- | :--- | :--- |
| **挂载小图标** | 在 `plugin.xml` 注册 `AnAction` 到 `Vcs.MessageActionGroup`（Commit 输入框上方工具栏），提供 `16×16` 亮/暗两套 SVG 图标 | 在 `package.json` 的 `contributes.menus["scm/title"]` 声明按钮与亮/暗 SVG 图标 |
| **悬停提示** | `templatePresentation.text = "AIGitMuse"`，`description = "使用 AIGitMuse 生成提交信息"`，悬停自动显示 | `command.title = "AIGitMuse: 生成提交信息"` |
| **依赖官方 Git 插件** | `plugin.xml` 中声明 `<depends>Git4Idea</depends>`（IDEA 官方内置 Git 插件，无需用户额外安装） | 在代码中获取内置扩展 `vscode.extensions.getExtension('vscode.git')` |
| **检查是否有选中内容** | 通过 `e.getData(VcsDataKeys.COMMIT_WORKFLOW_UI)`（兼容 `Refreshable.PANEL_KEY`）读取 `getIncludedChanges()` 与 `getIncludedUnversionedFiles()`。若均为空，弹出轻量气球提示（`NotificationType.WARNING`）并中止 | 读取当前仓库 `repo.state.indexChanges`（暂存区）；若为空则按配置决定提示用户暂存，或回退读取 `workingTreeChanges` |
| **分类获取 Diff** | 区分 **新增 / 修改 / 删除 / 重命名** 四类文件，分别采取最准确且省 Token 的策略（见 3.2） | 同等四类变更分类处理，与 IDEA 共享 diff 裁剪规则 |
| **AI 流式生成与回填** | 在后台协程/任务中请求模型；每收到 SSE 增量文本，通过 `ApplicationManager.getApplication().invokeLater` 节流（50ms）调用 `commitMessageI.setCommitMessage(text)` 实时回填 | 使用 `vscode.window.withProgress` 支持取消，实时将增量文本写入 `repo.inputBox.value` |
| **运行中取消** | 同一图标在生成中切换为「停止」图标，点击取消当前 HTTP 请求并保留已生成文本或恢复原内容 | 点击进度条取消按钮或再次点击工具栏图标触发 `AbortController.abort()` |

> **IDEA 兼容性**：`since-build="241"`，不锁死 `until-build`（覆盖 IDEA 2024.1 ~ 2026.2+ 及 WebStorm / PyCharm / GoLand 等全系 JetBrains IDE），并通过 `intellij-plugin-verifier` 自动校验无废弃/内部 API 违规。

### 3.2 Diff 获取与 Token 保护策略

针对不同 Git 变更状态，采用差异化 Diff 提取与日志记录：

1. **文件变更类型识别**：将每个选中文件明确标注为 `[ADDED]` / `[MODIFIED]` / `[DELETED]` / `[RENAMED]`。
2. **新增文件（ADDED / Unversioned）**：
   - 已暂存新文件：执行 `git diff --cached HEAD -- <path>`（或直接读取 `afterRevision.content` 构造标准 `new file mode` unified diff）。
   - 未跟踪（Unversioned）新文件：直接安全读取工作区 UTF-8 文本（跳过二进制文件并标注 `[binary file]`）。
3. **删除文件（DELETED）**：
   - 执行专门的删除文件 diff 策略（`git diff HEAD -- <path>` / `beforeRevision`），对大文件删除自动压缩为“文件路径 + 删除总行数 + 关键类/函数头部片段”，避免把上千行删掉的旧代码全量塞进上下文。
4. **修改与重命名（MODIFIED / RENAMED）**：
   - 优先获取标准 unified diff（上下文 `-U3`）；纯重命名（`R100`）只传 `old -> new` 路径，极大节省 Token。
5. **噪音过滤与预算裁剪**：
   - 默认忽略无语义大文件：`package-lock.json`、`pnpm-lock.yaml`、`yarn.lock`、`*.min.js`、`*.map`、二进制图片/压缩包（可配置）。
   - 设定默认 Diff 字符上限（如 `24,000` 字符，可调）：始终先保留**完整的文件变更清单**，再按文件均匀/优先级分配 Diff 预算，超出部分显式标注 `... (truncated N chars)`。
   - **诊断日志**：在 IDEA 日志中输出清晰摘要（文件总数、新增/修改/删除计数、最终 Diff 字符数、耗时与 Token 用量）。

---

## 4. Settings 配置窗口（5 大 Tab）详细可行性设计

在 IDEA 中注册 `Configurable` 到 `Settings -> Tools -> AIGitMuse`（使用官方 **Kotlin UI DSL v2** 编写，100% 原生贴合 Islands Dark / Light / Darcula 主题，**零 WebView 内存开销**）；在 VS Code 中提供同结构 5-Tab 设置面板。

### 4.1 Tab 1：模型配置（Providers & Models）

#### ① 三种 API 协议对照与 URL 占位规范

为彻底解决“不同中转站/官方站点有的要写 `/v1`、有的不写 `/v1`”的痛点，切换协议时 **API 地址 Placeholder 自动切换**，并在输入框下方实时显示**最终拼接后的完整请求地址预览**：

| API 协议 | 下拉值 | API 地址占位示例（Placeholder） | 对话请求端点 | 模型拉取端点 | 鉴权请求头 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **OpenAI Chat Completions** | `openai-completions` | `https://api.openai.com/v1`（兼容 DeepSeek / OneAPI / Ollama） | `POST {baseURL}/chat/completions` | `GET {baseURL}/models` | `Authorization: Bearer <key>` |
| **OpenAI Responses** | `openai-responses` | `https://api.openai.com/v1` | `POST {baseURL}/responses` | `GET {baseURL}/models` | `Authorization: Bearer <key>` |
| **Anthropic Messages** | `anthropic-messages` | `https://api.anthropic.com/v1`（未填 `/v1` 时自动补齐预览） | `POST {baseURL}/messages` | `GET {origin}/v1/models?limit=1000`（失败回退 `{baseURL}/models`） | `x-api-key: <key>` + `anthropic-version: 2023-06-01` |

#### ② 思考等级（Thinking / Reasoning Effort）跨协议映射

每个模型行可独立配置思考等级（**AI Commit 默认推荐 `关闭 (off)` 或 `低 (low)`**，保证秒出且低消耗）：

| UI 选项 | OpenAI Chat Completions | OpenAI Responses | Anthropic Messages |
| :--- | :--- | :--- | :--- |
| `关闭 (off)` | 不传该字段 | 不传该字段 | 不传 `thinking` |
| `低 (low)` | `reasoning_effort: "low"` | `reasoning: { effort: "low" }` | `thinking: { type: "enabled", budget_tokens: 1024 }` |
| `中 (medium)` | `reasoning_effort: "medium"` | `reasoning: { effort: "medium" }` | `thinking: { type: "enabled", budget_tokens: 4096 }` |
| `高 (high)` | `reasoning_effort: "high"` | `reasoning: { effort: "high" }` | `thinking: { type: "enabled", budget_tokens: 8192 }` |
| `超高 (xhigh)` | `reasoning_effort: "xhigh"` | `reasoning: { effort: "xhigh" }` | `thinking: { type: "enabled", budget_tokens: 16384 }` |
| `最大 (max)` | `reasoning_effort: "max"` | `reasoning: { effort: "max" }` | `thinking: { type: "enabled", budget_tokens: 32768 }` |

> Anthropic 协议启用 `thinking` 时，客户端自动保证 `max_tokens >= budget_tokens + 1024`，避免接口 400 报错。

#### ③ 核心交互能力
* **获取可用模型**：点击按钮后，使用当前站点的 `API 地址 + API 协议 + API Key + 所选代理` 拉取模型列表，弹出原生模态框（IDEA `DialogWrapper` + 搜索过滤框 + 多选列表，标记“已添加”），勾完一键导入下方模型表格。
* **单模型真实测试**：点击模型行「测试」按钮发起一次真实极短对话（如 `Reply OK`），精准区分 `401/403`（Key 无效或无该模型权限）、`404`（协议或 `/v1` 路径错误）、代理连接失败与超时，并展示真实响应耗时（ms）。
* **密钥安全存储**：API Key **绝不明文写入 XML/JSON**。IDEA 端存入系统凭据管理器（`com.intellij.ide.passwordSafe.PasswordSafe`），VS Code 端存入 `context.secrets`（`SecretStorage`）。

### 4.2 Tab 2：全局提示词（Global Prompt）

* **存储范围**：应用级（全局），支持「恢复默认」与变量插入：`{{files}}`、`{{diff}}`、`{{branch}}`、`{{project_prompt}}`。
* **预设全局提示词（严格对齐目标输出格式）**：

```markdown
你是一位资深软件工程师，请根据提供的 Git 变更信息生成清晰、准确、符合 Conventional Commits 规范的中文提交信息。

## 输出格式要求（严格遵守）
1. 第一行标题格式：`<type>(<scope>): <简明扼要的中文摘要>`
   - type 仅限：feat / fix / refactor / perf / docs / style / test / chore / build / ci
   - scope 为受影响的模块或功能短名（英文小写，如 commit、auth、grid）
   - 标题尽量控制在 50 字以内，末尾不加句号
2. 第二行空行。
3. 第三行起使用 `- ` 无序列表列出 2~5 条具体改动要点，直述改动事实与目的，不写空话。
4. 只输出最终 Commit Message 纯文本，严禁包裹 Markdown 代码块（```），不要输出任何解释或前后缀。

## 输出示例
feat(commit): 增强 git diff 获取逻辑以支持新文件和删除文件

- 添加文件变更类型识别（新增/删除/修改）
- 针对新文件使用 git diff --cached HEAD 命令
- 针对删除文件使用专门的 diff 命令序列
- 改进日志输出，显示文件类型和 diff 字符数

## 当前分支
{{branch}}

## 变更文件清单
{{files}}

## 代码变更 Diff
{{diff}}

{{project_prompt}}
```

### 4.3 Tab 3：当前项目提示词（Project Prompt）

* **存储范围**：项目级（IDEA `@Service(Service.Level.PROJECT)` 持久化在 `.idea/aigitmuse-project.xml`；VS Code 存于工作区设置），互不干扰且可按需提交到团队仓库共享。
* **组合机制**：顶部明确提示「与全局提示词组合使用」，启用且非空时自动拼入 `{{project_prompt}}` 段落，支持快捷插入项目模板与合并预览。

### 4.4 Tab 4：代理管理（Proxy）

* 维护多条命名代理配置，默认预设 `127.0.0.1:7890`，支持 `HTTP` / `HTTPS` / `SOCKS5` / `SOCKS5h（远程 DNS）`、可选认证与连通性测试，实时联动 Tab 1 代理下拉框。
* **严格路由不静默回退**：若站点显式绑定了代理且该代理不可达，直接报错提示，不静默降级直连。
* **技术实现**：IDEA 端采用轻量 `OkHttp` + 自定义 SOCKS5h `Dns`/`SocketFactory`；VS Code 端采用 `undici`（`ProxyAgent` + `Socks5ProxyAgent`）。

### 4.5 Tab 5：开源介绍（About / Open Source）

* 展示 **AIGitMuse** 品牌标志、版本号、设计理念、MIT License、GitHub 仓库/Issue 入口及快速上手指引。

---

## 5. 插件市场展示页（Marketplace Listing）与品牌视觉设计

参照 JetBrains 官方插件页规范（如 `GrepConsole`），插件在 IDEA 内置插件市场及官网页面包含 4 个标准标签页，**全部可通过代码工程与市场后台完整配置**：

### 5.1 IDEA 插件市场 4 大标签页数据来源

| 标签页 | 展示内容 | 数据来源与配置方式 |
| :--- | :--- | :--- |
| **Overview（概览）** | 顶部**宣传横幅图 / 功能截图轮播**、核心卖点介绍、支持协议与快速上手说明 | **宣传图与截图**：上传至 JetBrains Marketplace 后台（`Screenshots`），在 IDEA 插件详情页顶部自动轮播展示；**文字介绍**：来自 `plugin.xml` 的 `<description><![CDATA[...]]></description>`（支持标准 HTML 与图片） |
| **What's New（更新日志）** | 每个版本的变更说明（新增/优化/修复） | 自动读取 `plugin.xml` 的 `<change-notes><![CDATA[...]]></change-notes>`（Gradle 可直接从 `CHANGELOG.md` 自动注入，发版零手工维护） |
| **Reviews（用户评价）** | 星级评分、用户评论与开发者回复 | 由 JetBrains Marketplace 平台自动托管展示 |
| **Additional Info（附加信息）** | 开源仓库地址、Issue Tracker、文档主页、License、兼容构建号、插件 ID 与历史版本下载 | 来自 `plugin.xml`（`<vendor url="...">`、`<idea-version>`）与 Marketplace 后台（`Source Code` / `Bug Tracker` / `License`） |

### 5.2 品牌图标（6 款候选已生成）与多尺寸适配规范

本次已生成 **6 款风格迥异的 `AIGitMuse` 高清候选图标**（位于 [docs/assets/icons/](./assets/icons/)）以及 **1 张 Overview 宣传横幅图**（[docs/assets/promo-overview-banner.png](./assets/promo-overview-banner.png)），均可在 [ui-prototype.html](./ui-prototype.html) 的「视图 4 · 6款 Icon 选型画廊」和「视图 5 · IDEA 插件市场页」中实时预览并一键切换体验：

| 编号 | 文件名 | 视觉方向 | 特点与小尺寸表现 |
| :--- | :--- | :--- | :--- |
| **#1** | `icon-01-git-spark.png` | 极简几何 · Git 分支星芒 | 最贴近 JetBrains New UI 原生审美，16×16 工具栏依然极清晰 |
| **#2** | `icon-02-quill-branch.png` | 缪斯羽笔 · 代码灵感 | 羽笔尖融入 Git 节点轴，最精准诠释 `Muse` 写作灵感 |
| **#3** | `icon-03-m-monogram.png` | 极客徽章 · M 字分支融合 | 用两条 Git 分支构筑字母 `M`，大厂官方插件质感 |
| **#4** | `icon-04-glass-prism.png` | 液态玻璃 · 灵感棱镜 | 现代通透玻璃态 3D 质感，市场大图视觉冲击力最强 |
| **#5** | `icon-05-muse-cat.png` | 开源萌酷 · 灵感灵猫 | 极简霓虹灵猫 + 下巴 Git 分支，开源社区记忆点拉满 |
| **#6** | `icon-06-commit-bubble.png` | 高对比蓝白 · 提交气泡分支 | 亮蓝紫底 + 气泡包 Git 分支，在明暗双主题列表中都很醒目 |

**定版后的工程落地规范：**
* **IntelliJ IDEA 市场图标**：按选定方案精绘为纯矢量 `META-INF/pluginIcon.svg`（亮色）与 `META-INF/pluginIcon_dark.svg`（暗色），画布严格 **`40×40` px**（JetBrains 官方硬性要求）。
* **IntelliJ IDEA Commit 工具栏图标**：提炼最简几何线条为 `icons/aigitmuse.svg` 与 `icons/aigitmuse_dark.svg`，画布 **`16×16` px**（确保 100% / 125% / 150% 缩放下像素锐利）。
* **VS Code 市场与工具栏图标**：市场图标导出 `256×256` PNG（`package.json` 的 `"icon"`）；SCM 工具栏图标使用 `16×16` SVG（配置 `light` / `dark` 两套路径）。
* **Overview 宣传图与截图**：除主宣传横幅（`1536×864`，16:9）外，正式发版时再补 3 张真实运行截图（Commit 一键流式生成、模型配置与拉取弹窗、全局+项目双层提示词），组成类似 `GrepConsole` 的完整 Overview 展示。

---

## 6. 离线导入与内网分发可行性（Offline Installation）

很多企业开发者工作在**无外网或受限内网**环境，因此 `AIGitMuse` 从架构之初即确保 **100% 原生支持离线安装与纯内网运行**：

### 6.1 为什么可以完全离线运行？
1. **零运行时外部下载**：所有依赖都在构建阶段打入安装包，插件启动后不会从 CDN 拉取任何脚本、字体、模型列表或二进制文件。
2. **零强制登录与零遥测**：不连接任何官方授权服务器或统计接口。
3. **兼容内网大模型网关**：支持指向内网部署的 Ollama、vLLM、OneAPI、LiteLLM 或公司内部 AI 网关（HTTP / 自签 HTTPS 复用 IDE 信任库），全链路不出内网。

### 6.2 双端离线安装打包与导入方式

| 平台 | 构建命令与离线产物 | 用户离线导入步骤 |
| :--- | :--- | :--- |
| **IntelliJ IDEA**（及全系 JetBrains IDE） | `./gradlew buildPlugin` → 产出全依赖自包含 **`AIGitMuse-<version>.zip`**（内含 `AIGitMuse/lib/*.jar`） | 打开 `Settings -> Plugins -> 右上角齿轮 ⚙ -> Install Plugin from Disk...` → 选中本地 `.zip` 文件 → 按提示重启或动态加载生效 |
| **VS Code**（含 Cursor / Trae / Windsurf） | `npm run package`（`esbuild` + `vsce package`）→ 产出单文件 **`aigitmuse-<version>.vsix`** | 方式一：Extensions 面板右上角 `⋯ -> Install from VSIX...` 选 `.vsix`<br>方式二：命令行执行 `code --install-extension aigitmuse-<version>.vsix` |

### 6.3 GitHub Releases 自动化分发设计
配置 `.github/workflows/release.yml`：每次推送 `v*` 标签时，CI 自动完成：
1. 构建并跑通 `runPluginVerifier`（IDEA）与单测（双端）。
2. 自动发布到 **JetBrains Marketplace**、**VS Code Marketplace** 与 **Open VSX**（在线用户一键搜装）。
3. 同步创建 **GitHub Release**，自动挂载离线安装包 `AIGitMuse-intellij-<ver>.zip`、`aigitmuse-vscode-<ver>.vsix` 及 `SHA256SUMS.txt` 校验文件，供无法访问插件市场的用户直接下载离线导入。

---

## 7. 潜在风险与应对方案

| 风险点 | 影响 | 应对方案 |
| :--- | :--- | :--- |
| **大 Diff 超出上下文或费用过高** | 请求失败或响应慢 | 自动过滤 lock/编译产物/二进制；按字符预算分层裁剪并保留全量文件列表 |
| **模型输出多余包裹（如 ` ``` ` 或开场白）** | 直接回填 Commit 框需要手动删 | 增加轻量后处理清洗器：自动剥离首尾围栏代码块与常见废话前缀，保留正文 |
| **中转站 `/v1` 路径不一致** | 请求报 404 | 协议下拉切换占位符 + 实时展示最终请求 URL 预览 + 404 时精准提示检查 `/v1` |
| **企业内网自签证书或代理认证** | HTTPS 握手失败 | 复用 IDE 信任证书库（IDEA `CertificateManager`）并支持自定义代理认证 |
| **IDEA 市场首次审核被拒** | 上架延期 | 严格使用公开稳定 API，CI 集成 `runPluginVerifier`；提供完整英文为主（附中文）Overview 与零数据收集声明 |
| **弹窗误点背景丢失表单** | 编辑体验差 | 模态弹窗仅通过显式按钮（确定/取消/ESC）关闭，不在半填状态下误关 |

---

## 8. 分阶段实施路线图（供定版后启动）

1. **阶段一：图标定版 & 仓库初始化（`shared/`）**
   - 从 6 款候选图标中选定 1 款并精绘双端矢量 SVG/PNG；建立 Monorepo 结构、MIT License、默认全局提示词与跨端 Diff 测试样例。
2. **阶段二：IntelliJ IDEA 插件 MVP（`packages/intellij/`）**
   - 完成 5-Tab 原生 Kotlin UI DSL 配置页、`PasswordSafe`、代理层（HTTP + SOCKS5h）、三协议客户端 + 模型拉取 + 对话测试、Commit 图标流式生成与离线 `.zip` 打包，在 IDEA 2026.2 离线导入实测验收。
3. **阶段三：VS Code 插件对齐（`packages/vscode/`）**
   - 完成 SCM 按钮、同套三协议/代理/Diff 逻辑、`SecretStorage`、5-Tab 设置页与离线 `.vsix` 打包，实测 VS Code / Cursor / Trae。
4. **阶段四：市场包装与开源发布**
   - 补全中英文 `README.md`、Overview 宣传图与操作截图、`CHANGELOG.md`、GitHub Actions 自动化发布流，正式提交三大插件市场并发布 GitHub Release 离线包。
