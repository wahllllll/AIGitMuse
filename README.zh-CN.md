<div align="center">
  <img src="./docs/assets/promo-01-hero-dragon.png" alt="AIGitMuse 宣传横幅" width="880" />
  <h1>AIGitMuse</h1>
  <p><strong>面向 JetBrains 全家桶、VS Code、Cursor、Windsurf、Trae 的轻量原生 AI Git Commit 助手</strong></p>
  <p>
    <a href="./README.md">English</a> &nbsp;|&nbsp;
    <strong>简体中文</strong> &nbsp;|&nbsp;
    <a href="./README.ja.md">日本語</a>
  </p>
  <p>
    <a href="https://github.com/wahllllll/AIGitMuse/releases"><img src="https://img.shields.io/badge/release-v0.1.5-3574f0?style=flat-square" alt="版本 v0.1.5" /></a>
    <a href="https://plugins.jetbrains.com/plugin/37162-aigitmuse"><img src="https://img.shields.io/badge/IDEA-2024.1%20--%202026.3%2B-orange?style=flat-square" alt="IntelliJ IDEA" /></a>
    <a href="https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse"><img src="https://img.shields.io/badge/VS%20Code%20Marketplace-wahl.aigitmuse-007acc?style=flat-square" alt="VS Code Marketplace" /></a>
    <a href="https://open-vsx.org/extension/wahl/aigitmuse"><img src="https://img.shields.io/badge/Open%20VSX-wahl.aigitmuse-a60ee5?style=flat-square" alt="Open VSX" /></a>
    <a href="https://github.com/wahllllll/AIGitMuse/actions/workflows/ci.yml"><img src="https://github.com/wahllllll/AIGitMuse/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
    <img src="https://img.shields.io/badge/license-MIT-57965c?style=flat-square" alt="MIT License" />
    <a href="https://linux.do"><img src="https://img.shields.io/badge/Community-LINUX%20DO-1e293b?style=flat-square" alt="LINUX DO Community" /></a>
  </p>
  <p>
    📖 <strong>分步使用手册：</strong>
    <a href="./docs/USER_GUIDE.zh-CN.md">简体中文</a> ·
    <a href="./docs/USER_GUIDE.md">English</a> ·
    <a href="./docs/USER_GUIDE.ja.md">日本語</a>
    &nbsp;|&nbsp;
    📦 <a href="https://github.com/wahllllll/AIGitMuse/releases"><strong>前往 Releases 下载离线安装包 (v0.1.5)</strong></a>
  </p>
</div>

---

## ✨ 实时操作演示

<div align="center">
  <img src="./docs/assets/demo-commit-flow.gif" alt="AIGitMuse 操作演示动图" width="840" />
</div>

## 🆕 v0.1.5 新特性亮点

- **项目级历史提交规范学习**：默认读取当前项目最近 10 条有效提交（自动过滤 `wip`/`tmp`/重复噪音，可选「仅参考我的提交」），让 AI 严格对齐团队提交格式。
- **补充信息弹窗与草稿润色**：项目级可选开关，记住最近 5 条 Bug/需求单号一键复用，支持临时切换 5 种风格与已有草稿润色（快捷键 `Alt+Shift+G` 生成 · `Alt+Shift+R` 润色/切风格）。
- **5 套风格预设 + 8 套常用服务商模板**：一键套用中文详版/中文单行/英文规范/Gitmoji 表情风/企业单号风；内置 OpenAI / Anthropic / DeepSeek / 硅基流动 / 通义千问 / 智谱 / 本地 Ollama 与 LM Studio 模板（本地地址免填 API Key）。
- **模型弹窗搜索置顶 + 提交前防泄漏预检 + 双端双语**：未设默认模型时弹窗支持模糊搜索与上次置顶（绝不覆盖默认设置）；非阻断检测敏感文件/疑似密钥/调试日志；状态栏微反馈耗时；VS Code 与 IDEA 均支持 EN / 中文切换。

## 🏆 为什么选择 AIGitMuse？（核心优势）

市面上不少 AI Commit 插件体积臃肿、强绑单一接口、把大段 lock 文件直接塞给模型浪费 Token，或在保存密钥时卡死 IDE。**AIGitMuse** 专为轻量、高效、安全与多环境开发打造：

| 核心优势 | 解决的痛点与设计亮点 |
| :--- | :--- |
| **⚡ 极轻双端原生 · 零后台进程** | IDEA 端纯 **Kotlin**（`< 1.5 MB`），VS Code 端纯 **TypeScript**（`< 300 KB`）；不塞任何 Node/Rust/Go 子进程，不拖慢启动，不触发企业安全软件拦截。 |
| **🎯 只分析你勾选的文件 · 智能 Diff 分类** | 深度集成官方 `Git4Idea` 与 `vscode.git`；精准识别 `ADDED / MODIFIED / DELETED / RENAMED`，新增文件走 `git diff --cached HEAD`，自动跳过锁文件与二进制并按字符预算裁剪。 |
| **🔌 原生支持三大主流 AI 协议** | 同时支持 **OpenAI Chat Completions**、**OpenAI Responses** 与 **Anthropic Messages**；切换协议自动更新占位示例与最终请求 URL 预览（告别 `/v1` 踩坑）；支持一键拉取模型目录（带搜索过滤）、思考等级（`off ~ max`）与真实对话测速。 |
| **🧩 全局 + 项目双层提示词** | 全局沉淀团队 Conventional Commits 规范（标题 + 要点列表），当前项目提示词（`.idea/aigitmuse-project.xml`）按项目独立配置并自动组合生效，互不污染。 |
| **🛡️ 严格命名代理路由** | 内置多代理管理（HTTP / HTTPS / SOCKS5 / SOCKS5h，默认模板 `127.0.0.1:7890`），按站点自由绑定；代理不可达时明确报错，绝不静默降级直连。 |
| **🔄 JSON 配置选择性导入导出（跨机 & 跨 IDE 互通）** | 支持全选或按模块勾选导出/导入 **模型配置 / 全局提示词 / 代理 / 当前项目提示词**（可选是否包含密钥），**IDEA 与 VS Code 100% 互通**，换电脑几秒恢复全部环境。 |
| **🚀 异步密钥缓存 · Apply 零卡顿** | API Key 与代理密码存入系统钥匙串（`PasswordSafe` / `SecretStorage`），后台线程异步落盘 + 内存缓存，保存配置毫秒响应、绝不卡死 UI。 |
| **🔒 纯 BYOK · 零遥测 · 完全支持离线安装** | 代码 Diff 仅直连你配置的模型地址，无任何第三方统计或中转；自包含 `.zip` / `.vsix` 支持纯内网离线导入并直连 Ollama / vLLM / 公司私有网关。 |
| **🌐 中英一键切换 & 智能快捷选模型** | 设置页右上角一键切换 `EN / 中文`；未设默认模型时点击 Commit 图标直接就近弹出站点/模型选择菜单，随选随用。 |

<div align="center">
  <img src="./docs/assets/promo-02-multi-protocol.png" alt="多协议引擎" width="420" />
  <img src="./docs/assets/promo-03-dual-prompt.png" alt="智能 Diff 与双层提示词" width="420" />
  <br />
  <img src="./docs/assets/promo-04-offline-dual-ide.png" alt="双端原生与离线支持" width="846" />
</div>

---

## 🖥️ 支持平台与官方插件市场

全面支持 **Windows / macOS / Linux**，已覆盖主流 IDE 官方市场及全平台离线包：

| 平台生态 | 支持的 IDE | 官方商店 / 渠道 | 状态 | 安装方式 |
| :--- | :--- | :--- | :---: | :--- |
| **JetBrains 全家桶**（`2024.1 – 2026.3+`） | IntelliJ IDEA、PyCharm、WebStorm、GoLand、PhpStorm、CLion、Rider、DataGrip、Android Studio | **[JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37162-aigitmuse)** | ✅ 已上线 | 在 `Settings → Plugins → Marketplace` 搜索 `AIGitMuse` |
| **Visual Studio Code**（`1.85+`） | VS Code 官方版 | **[VS Code 插件市场](https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse)** | ✅ 已上线 | 按 `Ctrl+P` 输入 `ext install wahl.aigitmuse` |
| **Open VSX / AI 编辑器** | Cursor、Windsurf、Trae、Kiro、VSCodium、Eclipse Theia | **[Open VSX Registry](https://open-vsx.org/extension/wahl/aigitmuse)** | ✅ 已上线 | 在扩展商店直接搜索 `AIGitMuse`（`wahl.aigitmuse`） |
| **离线 / 内网环境** | 上述全部 JetBrains 与 VS Code 系 IDE | **[GitHub Releases](https://github.com/wahllllll/AIGitMuse/releases)** | ✅ 已上线 | 下载自包含 `.zip` / `.vsix` 离线导入（附 `SHA256SUMS.txt`） |

---

## 📦 快速安装

> 想要从下载、导入、配置站点到一键生成的完整分步说明？请查看 **[完整中文使用手册](./docs/USER_GUIDE.zh-CN.md)**。

### IntelliJ IDEA 与全系 JetBrains IDE（2024.1 – 2026.3+）
1. **在线安装（推荐）**：前往 **[JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37162-aigitmuse)**，或在 IDE 的 `Settings → Plugins → Marketplace` 搜索 **`AIGitMuse`** 直接安装。
2. **离线安装（内网适用）**：前往 **[GitHub Releases](https://github.com/wahllllll/AIGitMuse/releases)** 下载 `AIGitMuse-0.1.5-intellij.zip` → `Settings → Plugins → ⚙ → Install Plugin from Disk...` 选择导入。

### VS Code / Cursor / Windsurf / Trae / VSCodium
1. **在线安装（推荐）**：
   - **VS Code**：前往 **[VS Code 官方插件市场 (`wahl.aigitmuse`)](https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse)**，或按 `Ctrl+P` 输入 `ext install wahl.aigitmuse`
   - **Cursor / Windsurf / Trae / Kiro / VSCodium**：前往 **[Open VSX (`wahl.aigitmuse`)](https://open-vsx.org/extension/wahl/aigitmuse)**，或在扩展面板直接搜索 `AIGitMuse`
2. **离线安装（内网适用）**：前往 **[GitHub Releases](https://github.com/wahllllll/AIGitMuse/releases)** 下载 `aigitmuse-0.1.5-vscode.vsix` → Extensions `⋯ → Install from VSIX...`，或执行：
   ```bash
   code --install-extension aigitmuse-0.1.5-vscode.vsix
   ```

---

## 🛠 本地构建

```bash
# 构建并测试 VS Code 插件
cd packages/vscode && npm install && npm run typecheck && npm test && npm run build && npm run package

# 构建并测试 IntelliJ IDEA 插件
cd packages/intellij && ./gradlew test buildPlugin
```

## 📄 开源协议

[MIT License](./LICENSE)

---

## 🤝 社区与致谢

- 感谢 **[LINUX DO](https://linux.do)** 社区的交流支持与开源推广认可，欢迎社区佬友使用体验并提出改进建议。
