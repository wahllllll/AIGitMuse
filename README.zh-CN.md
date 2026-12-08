<div align="center">
  <img src="./docs/assets/promo-01-hero-dragon.png" alt="AIGitMuse 宣传横幅" width="880" />
  <h1>AIGitMuse</h1>
  <p><strong>面向 IntelliJ IDEA 与 VS Code 的轻量原生 AI Git Commit 助手</strong></p>
  <p>
    <a href="./README.md">English</a> &nbsp;|&nbsp;
    <strong>简体中文</strong> &nbsp;|&nbsp;
    <a href="./README.ja.md">日本語</a>
  </p>
  <p>
    <img src="https://img.shields.io/badge/version-0.1.1-3574f0?style=flat-square" alt="版本 0.1.1" />
    <img src="https://img.shields.io/badge/IDEA-2024.1%20--%202026.2%2B-orange?style=flat-square" alt="IntelliJ IDEA" />
    <img src="https://img.shields.io/badge/VS%20Code-1.85%2B-007acc?style=flat-square" alt="VS Code" />
    <img src="https://img.shields.io/badge/license-MIT-57965c?style=flat-square" alt="MIT License" />
  </p>
</div>

---

## ✨ 实时操作演示

<div align="center">
  <img src="./docs/assets/demo-commit-flow.gif" alt="AIGitMuse 操作演示动图" width="840" />
</div>

## 🌟 核心特性

| 特性 | 说明 |
| :--- | :--- |
| **双端原生 · 极低内存** | IDEA 端纯 Kotlin（`< 1.5 MB`），VS Code 端纯 TypeScript（`< 300 KB`），无常驻后台子进程，启动零感知。 |
| **三大主流 AI 协议** | 原生支持 `OpenAI Chat Completions`、`OpenAI Responses`、`Anthropic Messages`，切换协议自动更新占位示例与最终请求地址预览。 |
| **一键拉取模型 & 实测** | 根据站点配置拉取可用模型目录（支持搜索过滤与多选导入）；支持思考等级（`off / low / medium / high / xhigh / max`）与真实对话测速。 |
| **智能 Diff 分类** | 精准识别 `ADDED / MODIFIED / DELETED / RENAMED` 变更，新增文件走 `git diff --cached HEAD`，自动跳过锁文件与二进制并保护 Token 预算。 |
| **全局 + 项目双层提示词** | 预设 Conventional Commits 中文规范（标题 + 要点列表），当前项目提示词自动组合生效。 |
| **命名代理路由** | 支持 HTTP / HTTPS / SOCKS5 / SOCKS5h 命名代理（默认模板 `127.0.0.1:7890`），代理不可达直接提示，绝不静默降级直连。 |
| **JSON 配置选择性导入导出** | 自由勾选导出/导入「模型配置 / 全局提示词 / 代理 / 当前项目提示词 / 是否包含密钥」，**IDEA 与 VS Code 100% 互通**，换电脑一键恢复。 |
| **中英切换 & 离线就绪** | 设置页支持 `EN / 中文` 实时切换（默认英文）；API Key 存入系统钥匙串（`PasswordSafe` / `SecretStorage`）；支持完全离线导入与内网私有大模型。 |

<div align="center">
  <img src="./docs/assets/promo-02-multi-protocol.png" alt="多协议引擎" width="420" />
  <img src="./docs/assets/promo-03-dual-prompt.png" alt="智能 Diff 与双层提示词" width="420" />
  <br />
  <img src="./docs/assets/promo-04-offline-dual-ide.png" alt="双端原生与离线支持" width="846" />
</div>

---

## 📦 安装方式（支持在线市场 & 离线导入）

### IntelliJ IDEA（2024.1 – 2026.2+ 及全系 JetBrains IDE）
* **离线导入**：下载 `dist/AIGitMuse-0.1.1-intellij.zip`（或前往 [Releases](https://github.com/wahllllll/AIGitMuse/releases)）→ `Settings → Plugins → ⚙ → Install Plugin from Disk...` 选择压缩包即可。
* **在线安装**：在 JetBrains Marketplace 搜索 `AIGitMuse` 安装。

### VS Code / Cursor / Trae / Windsurf
* **离线导入**：下载 `dist/aigitmuse-0.1.1-vscode.vsix` → Extensions 面板 `⋯ → Install from VSIX...`，或执行：
  ```bash
  code --install-extension aigitmuse-0.1.1-vscode.vsix
  ```
* **在线安装**：在 VS Code Marketplace 或 Open VSX 搜索 `AIGitMuse`。

---

## 🔄 跨电脑 / 跨 IDE 配置导入导出

在设置页顶部点击 **导出配置 / 导入配置 (JSON)**，可按需全选或勾选任意组合：
- **模型配置**（服务商站点、协议、API 地址、模型列表、思考等级）
- **全局提示词**
- **代理配置**
- **当前项目提示词**
- **包含 API Key 与代理密码**（换机迁移勾选一步带走，分享团队模板取消勾选自动脱敏）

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
