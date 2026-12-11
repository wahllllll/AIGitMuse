# Changelog

## [0.1.5] - 2026-12-11

### Added
- **Project-Level Commit Style Learning**: Automatically reads recent Git commits from the current repository (enabled by default, configurable 1–50, default 10) with smart noise filtering (`wip`, `tmp`, `update`, `Merge`, duplicates) and an optional **Only my commits** toggle.
- **Supplemental Info & Draft Polish Dialog**: Optional per-project popup (disabled by default, remembers last 5 entries) to attach Bug/Requirement IDs (e.g. `TS202609140017`), switch output style for a single commit, or polish an existing draft in the Commit input box.
- **5 Built-in Style Presets & Shortcuts**: One-click prompt presets (**Chinese Detailed**, **Chinese One-Line**, **English Conventional**, **Gitmoji**, **Enterprise Ticket**) plus keyboard shortcuts (`Alt+Shift+G` generate, `Alt+Shift+R` polish / switch style).
- **8 Quick Provider Presets & Local No-Key Support**: One-click fill for OpenAI, Anthropic, DeepSeek, SiliconFlow, Qwen (DashScope), Zhipu GLM, Ollama, and LM Studio (while remaining 100% editable); localhost / `127.0.0.1` endpoints no longer require an API Key.
- **Lightweight Pre-Commit Risk Heads-Up**: Non-blocking scan on selected changes warning about sensitive files (`.env`, `*.pem`, `*.key`), suspected hardcoded secrets, and added debug logs (`console.log` / `System.out.print`).
- **Status-Bar Completion Feedback**: Displays `model · latency · file count` quietly in the IDE status bar after generation.
- **VS Code Bilingual UI (EN / 中文)**: Added instant one-click English/Chinese switching in VS Code Settings Panel to match IntelliJ IDEA.
- **GitHub Actions CI**: Automated typecheck, compile, and unit tests for both VS Code and IntelliJ packages.

### Fixed
- **Quick Model Picker Respects Unset Defaults**: Picking a model from the popup (when no default model is set) now pins it to the top as `[Recent]` with live fuzzy search, without overwriting your unset default model configuration.

## [0.1.4] - 2026-12-09

### Changed
- **Zero-Warning Full Compatibility (IDEA 2024.1 – 2026.3+)**: Replaced `FileSaverDescriptor` in JSON config export with the standard JDK native `java.awt.FileDialog` save dialog, eliminating the last deprecated API warning on 2025.1 – 2026.3 while preserving full 2024.x compatibility.

## [0.1.3] - 2026-12-09

### Fixed
- **IntelliJ IDEA 2024.1 – 2024.3 Full Compatibility**: Switched `FileSaverDescriptor(title, desc, "json")` (2025.1+ overload) to `FileSaverDescriptor(title, desc, *arrayOf("json"))` (universal varargs constructor), resolving the last JetBrains Plugin Verifier error on 2024.x builds.

## [0.1.2] - 2026-12-09

### Fixed
- **IntelliJ IDEA 2024.1 – 2024.3 Compatibility**: Replaced the 2025.1+ single-argument `FileSaverDialog.save(String)` call with `FileSaverDialog.save(VirtualFile?, String?)` so JetBrains Plugin Verifier passes cleanly across the entire 2024.1 – 2026.3+ range.

## [0.1.1] - 2026-12-08

### Added
- **Bilingual UI (EN / 中文)**: Default English UI with instant one-click language switch in Settings.
- **Show / Hide API Key**: Added eye/toggle button next to the API Key input on both IDEA and VS Code.
- **Smart Popup Model Picker**: When no default provider or default model is configured, clicking the Commit toolbar icon opens a quick selector popup right next to the icon.
- **Loading Animation & Popup Feedback**: Added native JetBrains `AsyncProcessIcon` spinner and modal result dialogs for model discovery (with live search filter), model chat testing, and proxy connectivity checks.
- **Marketplace Overview Media**: Embedded hero banner and live mouse-operated Commit demo GIF into `plugin.xml` Overview.
- **Trilingual Documentation**: Added English (`README.md`), Simplified Chinese (`README.zh-CN.md`), and Japanese (`README.ja.md`) READMEs.

### Fixed
- **Required Provider Field Validation**: Display Name, Base URL, and API Key are now validated before fetching models, adding models, or running model tests.
- **Adaptive Settings Width & 1px Splitter**: Replaced Swing `JSplitPane` with native `OnePixelSplitter` and compact adaptive sizing so right-side Export/Import buttons are never clipped.
- **Instant Non-Blocking Apply**: Moved `PasswordSafe` writes off-EDT with an in-memory cache and dirty-key tracking, eliminating UI freeze on Apply.
- **Live Provider Name Sync**: Editing Display Name immediately updates the left provider list.

## [0.1.0] - 2026-12-08

### Added
- **IntelliJ IDEA Plugin (`packages/intellij`)**: Native Kotlin plugin (`since-build="241"`) integrated with official `Git4Idea`.
  - Commit toolbar icon (`AIGitMuse`) with hover tooltip, empty selection check, streaming backfill, and click-to-cancel.
  - Smart Git Diff classifier supporting `ADDED`, `MODIFIED`, `DELETED`, and `RENAMED` files with lockfile/binary filtering and token budget truncation.
  - 5-Tab native Settings UI: Models, Global Prompt, Project Prompt, Proxy, and About.
  - Full support for `OpenAI Chat Completions`, `OpenAI Responses`, and `Anthropic Messages` protocols with dynamic base URL placeholders, live endpoint preview, one-click model discovery modal, thinking/reasoning effort levels, and real chat test.
  - Named HTTP / HTTPS / SOCKS5 / SOCKS5h proxy routing per provider (strict routing, no silent direct fallback).
  - Secure API key and proxy password storage via JetBrains `PasswordSafe`.
- **VS Code Extension (`packages/vscode`)**: Native TypeScript extension bundled with `esbuild` (compatible with VS Code, Cursor, Trae, Windsurf).
  - Source Control (`scm/title`) icon, streaming backfill into SCM input box, `SecretStorage`, `undici` proxy routing, and 5-Tab Webview Settings panel.
- **Selective JSON Config Export / Import**:
  - Cross-IDE compatible JSON format (`aigitmuse-config`, v1) supporting selective export/import of Models, Global Prompt, Proxies, and Project Prompt (with optional API key inclusion for machine migration).
- **Offline Distribution**:
  - Self-contained `AIGitMuse-0.1.0-intellij.zip` and `aigitmuse-0.1.0-vscode.vsix` with zero runtime internet dependencies.
