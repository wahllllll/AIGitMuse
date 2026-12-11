<div align="center">
  <img src="./docs/assets/promo-01-hero-dragon.png" alt="AIGitMuse Hero Banner" width="880" />
  <h1>AIGitMuse</h1>
  <p><strong>Lightweight, Native AI Git Commit Assistant for JetBrains IDEs, VS Code, Cursor, Windsurf &amp; Trae</strong></p>
  <p>
    <strong>English</strong> &nbsp;|&nbsp;
    <a href="./README.zh-CN.md">简体中文</a> &nbsp;|&nbsp;
    <a href="./README.ja.md">日本語</a>
  </p>
  <p>
    <a href="https://github.com/wahllllll/AIGitMuse/releases"><img src="https://img.shields.io/badge/release-v0.1.5-3574f0?style=flat-square" alt="Release v0.1.5" /></a>
    <a href="https://plugins.jetbrains.com/plugin/37162-aigitmuse"><img src="https://img.shields.io/badge/IDEA-2024.1%20--%202026.3%2B-orange?style=flat-square" alt="IntelliJ IDEA" /></a>
    <a href="https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse"><img src="https://img.shields.io/badge/VS%20Code%20Marketplace-wahl.aigitmuse-007acc?style=flat-square" alt="VS Code Marketplace" /></a>
    <a href="https://open-vsx.org/extension/wahl/aigitmuse"><img src="https://img.shields.io/badge/Open%20VSX-wahl.aigitmuse-a60ee5?style=flat-square" alt="Open VSX" /></a>
    <a href="https://github.com/wahllllll/AIGitMuse/actions/workflows/ci.yml"><img src="https://github.com/wahllllll/AIGitMuse/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
    <img src="https://img.shields.io/badge/license-MIT-57965c?style=flat-square" alt="MIT License" />
    <a href="https://linux.do"><img src="https://img.shields.io/badge/Community-LINUX%20DO-1e293b?style=flat-square" alt="LINUX DO Community" /></a>
  </p>
  <p>
    📖 <strong>Step-by-Step User Guide:</strong>
    <a href="./docs/USER_GUIDE.md">English</a> ·
    <a href="./docs/USER_GUIDE.zh-CN.md">简体中文</a> ·
    <a href="./docs/USER_GUIDE.ja.md">日本語</a>
    &nbsp;|&nbsp;
    📦 <a href="https://github.com/wahllllll/AIGitMuse/releases"><strong>Download Offline Packages (v0.1.5)</strong></a>
  </p>
</div>

---

## ✨ Live Commit Flow Demo

<div align="center">
  <img src="./docs/assets/demo-commit-flow.gif" alt="AIGitMuse Commit Flow Demo" width="840" />
</div>

## 🆕 What's New in v0.1.5

- **Project Commit Style Learning**: Auto-learns from recent clean Git commits per project (filters `wip`/`tmp` noise, optional *Only my commits*).
- **Supplemental Info & Draft Polish**: Optional popup remembering last 5 Bug/Ticket IDs, one-off style switcher, and draft polishing (`Alt+Shift+G` generate · `Alt+Shift+R` polish/re-style).
- **5 Style Presets & 8 Provider Presets**: One-click Chinese Detailed, Chinese One-Line, English Conventional, Gitmoji, Enterprise Ticket; quick setup for OpenAI / Anthropic / DeepSeek / Qwen / Zhipu / SiliconFlow / local Ollama & LM Studio (no API key needed for localhost).
- **Smart Model Picker, Pre-Commit Heads-Up & Bilingual UI**: Fuzzy-searchable model popup with recent-used pinning (never overwrites unset defaults), non-blocking secret/debug-log risk check, status-bar latency feedback, and EN / 中文 UI in both IDEs.

## 🏆 Why AIGitMuse? (Key Advantages)

Most AI Commit plugins either bundle heavy background runtimes, lock you into a single OpenAI endpoint, leak full lockfiles into tokens, or freeze your IDE when saving settings. **AIGitMuse** is engineered from the ground up for speed, control, and privacy:

| Advantage | What Makes AIGitMuse Different |
| :--- | :--- |
| **⚡ Ultra-Light & 100% Native** | Pure **Kotlin** for IntelliJ IDEA (`< 1.5 MB`) and pure **TypeScript** for VS Code (`< 300 KB`). Zero Node/Rust/Go sidecar processes, zero idle RAM overhead, instant IDE startup. |
| **🎯 Analyzes Only Checked Changes** | Deeply integrated with official `Git4Idea` & `vscode.git`. Reads only the files you checked, accurately classifies `ADDED / MODIFIED / DELETED / RENAMED`, runs `git diff --cached HEAD` for new files, skips lockfiles & binaries, and protects token budgets. |
| **🔌 3 Major LLM Protocols Out of the Box** | Native support for **OpenAI Chat Completions**, **OpenAI Responses**, and **Anthropic Messages** — with dynamic URL placeholders, live final-endpoint preview (never guess `/v1`), one-click searchable **Model Discovery**, per-model **Thinking Effort** (`off / low / medium / high / xhigh / max`), and real chat latency testing. |
| **🧩 Global + Project Dual-Layer Prompts** | Keep your personal/team Conventional Commits standard globally while layering per-project rules (`.idea/aigitmuse-project.xml` / VS Code workspace) for scopes, ticket IDs, or language overrides. |
| **🛡️ Strict Named Proxy Routing** | Manage multiple HTTP / HTTPS / SOCKS5 / SOCKS5h proxies (preset `127.0.0.1:7890`) and bind per provider. If a bound proxy is down, AIGitMuse alerts you immediately instead of silently falling back to direct traffic. |
| **🔄 Selective JSON Config Sync (IDEA ↔ VS Code)** | Export or import any combination of **Models / Global Prompt / Proxies / Project Prompt** (plus optional secrets toggle) in one portable JSON format — migrate across PCs or between IDEA and VS Code in seconds. |
| **🚀 Zero-Lag Async Secret Storage** | API keys and proxy passwords are stored in JetBrains `PasswordSafe` / VS Code `SecretStorage` asynchronously off the UI thread — clicking **Apply** is instantaneous. |
| **🔒 Privacy-First & Offline Ready** | 100% BYOK with zero telemetry or relay servers. Self-contained `.zip` and `.vsix` work completely offline with local/intranet LLMs (Ollama, vLLM, OneAPI, corporate gateways). |
| **🌐 Bilingual UI & Smart Picker** | Built-in instant `EN / 中文` switch in Settings; if no default model is set, clicking the Commit icon pops up a sleek quick-picker right next to the toolbar. |

<div align="center">
  <img src="./docs/assets/promo-02-multi-protocol.png" alt="Multi-Protocol Engine" width="420" />
  <img src="./docs/assets/promo-03-dual-prompt.png" alt="Smart Diff and Dual Prompts" width="420" />
  <br />
  <img src="./docs/assets/promo-04-offline-dual-ide.png" alt="Dual-IDE Native Offline Ready" width="846" />
</div>

---

## 🖥️ Supported Platforms & Marketplaces

Available on **Windows / macOS / Linux** across all major IDE ecosystems (online marketplaces + offline packages):

| Ecosystem | Supported IDEs | Official Marketplace | Status | Install |
| :--- | :--- | :--- | :---: | :--- |
| **JetBrains IDEs** (`2024.1 – 2026.3+`) | IntelliJ IDEA, PyCharm, WebStorm, GoLand, PhpStorm, CLion, Rider, DataGrip, Android Studio | **[JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37162-aigitmuse)** | ✅ Live | Search `AIGitMuse` in `Settings → Plugins → Marketplace` |
| **Visual Studio Code** (`1.85+`) | VS Code | **[Visual Studio Marketplace](https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse)** | ✅ Live | Quick Open (`Ctrl+P`) → `ext install wahl.aigitmuse` |
| **Open VSX / AI IDEs** | Cursor, Windsurf, Trae, Kiro, VSCodium, Eclipse Theia | **[Open VSX Registry](https://open-vsx.org/extension/wahl/aigitmuse)** | ✅ Live | Search `AIGitMuse` (`wahl.aigitmuse`) in Extensions |
| **Offline / Air-Gapped / Intranet** | All JetBrains IDEs & VS Code-compatible IDEs | **[GitHub Releases](https://github.com/wahllllll/AIGitMuse/releases)** | ✅ Live | Download `.zip` / `.vsix` + `SHA256SUMS.txt` |

---

## 📦 Quick Installation

> Need detailed screenshots & step-by-step configuration walkthrough? Read the **[Full User Guide](./docs/USER_GUIDE.md)**.

### IntelliJ IDEA & JetBrains IDEs (2024.1 – 2026.3+)
1. **Online Install (Recommended)**: Open `Settings → Plugins → Marketplace`, search **`AIGitMuse`**, or install directly from **[JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37162-aigitmuse)**.
2. **Offline Install**: Download `AIGitMuse-0.1.5-intellij.zip` from **[GitHub Releases](https://github.com/wahllllll/AIGitMuse/releases)** → `Settings → Plugins → ⚙ → Install Plugin from Disk...`.

### VS Code / Cursor / Windsurf / Trae / VSCodium
1. **Online Install (Recommended)**:
   - **VS Code**: **[Visual Studio Marketplace (`wahl.aigitmuse`)](https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse)** or Quick Open (`Ctrl+P`) → `ext install wahl.aigitmuse`
   - **Cursor / Windsurf / Trae / Kiro / VSCodium**: **[Open VSX Registry (`wahl.aigitmuse`)](https://open-vsx.org/extension/wahl/aigitmuse)** — search `AIGitMuse` in Extensions
2. **Offline Install**: Download `aigitmuse-0.1.5-vscode.vsix` from **[GitHub Releases](https://github.com/wahllllll/AIGitMuse/releases)** → Extensions `⋯ → Install from VSIX...`, or run:
   ```bash
   code --install-extension aigitmuse-0.1.5-vscode.vsix
   ```

---

## 🔧 Monorepo Structure & Local Build

```text
AIGitMuse/
├── docs/                  # User Guides (EN/中文/日本語), feasibility doc, prototype, icons & banners
├── shared/                # Shared default prompt, JSON export schema & diff fixtures
├── packages/
│   ├── intellij/          # IntelliJ IDEA plugin (Kotlin + Gradle)
│   └── vscode/            # VS Code extension (TypeScript + esbuild)
└── dist/                  # Offline packages (.zip / .vsix + SHA256SUMS.txt)
```

```bash
# VS Code extension
cd packages/vscode && npm install && npm run typecheck && npm test && npm run build && npm run package

# IntelliJ IDEA plugin
cd packages/intellij && ./gradlew test buildPlugin
```

## 📄 License

[MIT License](./LICENSE)

---

## 🤝 Community & Acknowledgments

- Thanks to the **[LINUX DO](https://linux.do)** community for feedback, discussions, and open-source support.
