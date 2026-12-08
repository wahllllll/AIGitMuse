<div align="center">
  <img src="./docs/assets/promo-01-hero-dragon.png" alt="AIGitMuse Hero Banner" width="880" />
  <h1>AIGitMuse</h1>
  <p><strong>Lightweight, Native AI Git Commit Assistant for IntelliJ IDEA &amp; VS Code</strong></p>
  <p>
    <strong>English</strong> &nbsp;|&nbsp;
    <a href="./README.zh-CN.md">简体中文</a> &nbsp;|&nbsp;
    <a href="./README.ja.md">日本語</a>
  </p>
  <p>
    <img src="https://img.shields.io/badge/version-0.1.1-3574f0?style=flat-square" alt="Version 0.1.1" />
    <img src="https://img.shields.io/badge/IDEA-2024.1%20--%202026.2%2B-orange?style=flat-square" alt="IntelliJ IDEA" />
    <img src="https://img.shields.io/badge/VS%20Code-1.85%2B-007acc?style=flat-square" alt="VS Code" />
    <img src="https://img.shields.io/badge/license-MIT-57965c?style=flat-square" alt="MIT License" />
  </p>
</div>

---

## ✨ Live Commit Flow Demo

<div align="center">
  <img src="./docs/assets/demo-commit-flow.gif" alt="AIGitMuse Commit Flow Demo" width="840" />
</div>

## 🌟 Key Features

| Feature | Highlights |
| :--- | :--- |
| **Dual-IDE Native & Ultra-Light** | Pure Kotlin for IntelliJ IDEA (`< 1.5 MB`), pure TypeScript for VS Code (`< 300 KB`). Zero background daemon processes. |
| **3 Major LLM Protocols** | Native support for `OpenAI Chat Completions`, `OpenAI Responses`, and `Anthropic Messages` with dynamic placeholders and live endpoint preview. |
| **Model Discovery & Live Test** | One-click model catalog discovery with search filter, per-model thinking/reasoning effort (`off / low / medium / high / xhigh / max`), and real chat latency test. |
| **Smart Diff Classification** | Accurately classifies `ADDED / MODIFIED / DELETED / RENAMED` changes, runs `git diff --cached HEAD` for new files, skips lockfiles/binaries, and protects token budgets. |
| **Global + Project Dual Prompts** | Built-in Conventional Commits template combined automatically with per-project prompt rules (`.idea/aigitmuse-project.xml` / VS Code workspace). |
| **Named Proxy Routing** | Built-in HTTP / HTTPS / SOCKS5 / SOCKS5h proxy manager (default template `127.0.0.1:7890`), strict routing with zero silent direct fallback. |
| **Selective JSON Export / Import** | Export or import any combination of Models, Global Prompt, Proxies, and Project Prompt (with optional secrets) in a **cross-IDE JSON format** shared by IDEA and VS Code. |
| **Bilingual UI & Offline Ready** | Instant `EN / 中文` switch in Settings; API keys stored securely in `PasswordSafe` / `SecretStorage`; self-contained `.zip` / `.vsix` works completely offline. |

<div align="center">
  <img src="./docs/assets/promo-02-multi-protocol.png" alt="Multi-Protocol Engine" width="420" />
  <img src="./docs/assets/promo-03-dual-prompt.png" alt="Smart Diff and Dual Prompts" width="420" />
  <br />
  <img src="./docs/assets/promo-04-offline-dual-ide.png" alt="Dual-IDE Native Offline Ready" width="846" />
</div>

---

## 📦 Installation (Online & Offline)

### IntelliJ IDEA (2024.1 – 2026.2+ & JetBrains IDEs)
* **Offline Install**: Download `dist/AIGitMuse-0.1.1-intellij.zip` (or from [Releases](https://github.com/wahllllll/AIGitMuse/releases)) → `Settings → Plugins → ⚙ → Install Plugin from Disk...`
* **Online Install**: Search `AIGitMuse` in JetBrains Marketplace.

### VS Code / Cursor / Trae / Windsurf
* **Offline Install**: Download `dist/aigitmuse-0.1.1-vscode.vsix` → Extensions `⋯ → Install from VSIX...`, or run:
  ```bash
  code --install-extension aigitmuse-0.1.1-vscode.vsix
  ```
* **Online Install**: Search `AIGitMuse` in VS Code Marketplace or Open VSX.

---

## 🔄 Selective JSON Config Sync (Cross-Machine & Cross-IDE)

Click **Export JSON** / **Import JSON** in the Settings header bar to selectively migrate:
- **Models** (providers, protocols, base URLs, models, thinking levels)
- **Global Prompt**
- **Proxy Settings**
- **Current Project Prompt**
- **Include API Keys & Proxy Passwords** (optional checkbox for personal machine migration)

---

## 🔧 Monorepo Structure & Local Build

```text
AIGitMuse/
├── docs/                  # Feasibility doc, interactive prototype, brand icons, banners & demo GIF
├── shared/                # Shared default prompt, JSON export schema & diff fixtures
├── packages/
│   ├── intellij/          # IntelliJ IDEA plugin (Kotlin + Gradle)
│   └── vscode/            # VS Code extension (TypeScript + esbuild)
└── dist/                  # Ready-to-install offline packages (.zip / .vsix + SHA256SUMS.txt)
```

```bash
# VS Code extension
cd packages/vscode && npm install && npm run typecheck && npm test && npm run build && npm run package

# IntelliJ IDEA plugin
cd packages/intellij && ./gradlew test buildPlugin
```

## 📄 License

[MIT License](./LICENSE)
