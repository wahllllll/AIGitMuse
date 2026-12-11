# AIGitMuse User Guide (Step-by-Step)

> **English** | [简体中文](./USER_GUIDE.zh-CN.md) | [日本語](./USER_GUIDE.ja.md)
> Back to [README](../README.md)

This guide walks you through installing, configuring, and using **AIGitMuse** in **IntelliJ IDEA & JetBrains IDEs** as well as **VS Code / Cursor / Windsurf / Trae / VSCodium**.

---

## Part 1: IntelliJ IDEA (2024.1 – 2026.3+ & All JetBrains IDEs)

### Step 1: Download the Plugin
- **Option A — Offline Package (GitHub Releases, works in intranet/offline environments)**
  Open the [Releases page](https://github.com/wahllllll/AIGitMuse/releases) and download **`AIGitMuse-0.1.5-intellij.zip`**.
- **Option B — JetBrains Marketplace (Recommended)**
  Install directly from **[JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37162-aigitmuse)**, or search **`AIGitMuse`** inside `Settings → Plugins → Marketplace` and click **Install**.

### Step 2: Import the Offline ZIP into IDEA

![Install Plugin from Disk](./assets/guide/step-01-install-disk.png)

> **Callouts**: **①** Click the Gear icon → **②** Choose `Install Plugin from Disk...` → **③** Select `AIGitMuse-0.1.5-intellij.zip` → **④** Confirm AIGitMuse is enabled.
1. Open IntelliJ IDEA → **`Settings`** (Windows/Linux: `Ctrl+Alt+S`, macOS: `Cmd+,`) → **`Plugins`**.
2. Click the gear icon (**⚙**) at the top-right → **`Install Plugin from Disk...`**.
3. Select the downloaded **`AIGitMuse-0.1.5-intellij.zip`**, click **OK**, and restart IDEA if prompted.
4. Verify **`AIGitMuse`** appears under **Installed** with the twin-dragon icon enabled.

### Step 3: Open AIGitMuse Settings & Choose Language
1. Go to **`Settings → Tools → AIGitMuse`**.
2. The UI defaults to **English**. Click **`EN / 中文`** in the top-right header anytime to switch between English and Chinese instantaneously.

### Step 4: Configure Provider, Proxy & Models (Tab 1 & Tab 4)

![Configure Models and API Key](./assets/guide/step-02-settings-models.png)

> **Callouts**: **①** Instant `EN / 中文` switch & `Export / Import JSON` → **②** Provider list (`*` marks default) → **③** Show/Hide API Key → **④** `Fetch Models` & `Test Model` → **⑤** Check default model.
1. *(Optional — If your LLM endpoint requires a local proxy)* Switch to the **`Proxy`** tab:
   - A default template **`Local Clash (HTTP · 127.0.0.1:7890)`** is pre-configured.
   - Click **`+ Add Proxy`** to add HTTP / HTTPS / SOCKS5 / SOCKS5h proxies and click **`Test Connection`** to verify TCP reachability.
2. Return to the **`Models`** tab:
   - Select an existing provider or click **`+ Add`** on the left list.
   - Fill in the 3 required fields marked with `*`:
     - **`* Name`**: e.g. `DeepSeek`, `OpenAI`, or your company gateway name (updates the left list live).
     - **`Protocol`**: Choose **`OpenAI Chat Completions`**, **`OpenAI Responses`**, or **`Anthropic Messages`**.
     - **`* Base URL`**: Notice the placeholder & live **`Endpoint`** preview below so you never get `/v1` paths wrong.
     - **`* API Key`**: Paste your key (click **`Show`** to verify; saved asynchronously to JetBrains `PasswordSafe` with zero UI lag).
     - **`Proxy`**: Choose Direct, IDE System Proxy, or any proxy defined in Tab 4.
3. Click **`Fetch Models`**:
   - AIGitMuse fetches the live model catalog from your endpoint and opens a searchable multi-select dialog.
   - Check the models you want and click **OK** (or click **`+ Add`** to enter a model ID manually).
4. Set your **`Thinking`** level (`off` or `low` recommended for fast commit generation), select a model row, and click **`Test Model`** to verify a real round-trip reply and latency.
5. Check the **`Default`** column on your preferred model (or check **`Default Provider`**), then click **`Apply`** / **`OK`**.

### Step 5: Customize Global & Project Prompts (Tab 2 & Tab 3)

![Dual Prompts and Proxy Manager](./assets/guide/step-03-prompts-proxy.png)

> **Callouts**: **①** Global Prompt template with `{{project_prompt}}` → **②** Per-project rules in `.idea/aigitmuse-project.xml` → **③** Named Proxy table with strict routing & TCP test.
- **Global Prompt (Tab 2)**: Pre-configured for Conventional Commits (title + bullet summary). Supports `{{branch}}`, `{{files}}`, `{{diff}}`, and `{{project_prompt}}`. Click **`Reset Default`** anytime.
- **Project Prompt (Tab 3)**: Stored per project in `.idea/aigitmuse-project.xml`. Enable it to add project-specific scopes, ticket prefixes, or language overrides — it is automatically combined with your Global Prompt.

### Step 6: Generate Commit Messages in One Click

![Commit Toolbar and Smart Model Picker](./assets/guide/step-05-commit-picker.png)

**Live Streaming Demo:**

![AIGitMuse Live Commit Demo](./assets/demo-commit-flow.gif)
1. Open IDEA's **Commit** tool window (`Alt+0` / `Cmd+0`).
2. Check the files you want to commit (AIGitMuse analyzes **only the files you checked**).
3. Click the **AIGitMuse** twin-dragon icon in the Commit message toolbar:
   - If no files are checked → a friendly warning balloon reminds you to select files.
   - If no default provider/model is set → a quick selector popup appears right above/under the icon so you can pick a provider & model immediately.
   - AIGitMuse classifies `ADDED / MODIFIED / DELETED / RENAMED` changes and streams the Commit message live into the input box. Click the icon again anytime to cancel.

---

## Part 2: Selective JSON Export & Import (Migrate Across PCs & IDEs)

![Selective JSON Export and Import](./assets/guide/step-04-json-sync.png)

> **Callouts**: **①** Select All or specific sections → **②** Optional toggle to include API Keys & Proxy Passwords for machine migration → **③** Choose `Merge` or `Replace` when importing.

1. In **`Settings → Tools → AIGitMuse`**, click **`Export JSON`** at the top-right.
2. Select **`Select All`** or check only what you want: **Models**, **Global Prompt**, **Proxy Settings**, **Current Project Prompt**, and optionally **Include API Keys & Proxy Passwords**.
3. On another PC (or in **VS Code**!), click **`Import JSON`**, pick the `.json` file, check which sections to restore, choose **Merge** or **Replace**, and click **OK**.

---

## Part 3: VS Code / Cursor / Windsurf / Trae Quick Guide

![Dual-IDE Native Offline Ready](./assets/promo-04-offline-dual-ide.png)

1. **Online Install (Recommended)**:
   - **VS Code**: Install from **[Visual Studio Marketplace (`wahl.aigitmuse`)](https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse)** or press `Ctrl+P` → `ext install wahl.aigitmuse`.
   - **Cursor / Windsurf / Trae / Kiro / VSCodium**: Install from **[Open VSX Registry (`wahl.aigitmuse`)](https://open-vsx.org/extension/wahl/aigitmuse)** by searching **`AIGitMuse`** in Extensions.
2. **Offline Install**: Download **`aigitmuse-0.1.5-vscode.vsix`** from [Releases](https://github.com/wahllllll/AIGitMuse/releases) → Extensions **`⋯ → Install from VSIX...`** (or run `code --install-extension aigitmuse-0.1.5-vscode.vsix`).
3. Open Command Palette (`Ctrl+Shift+P` / `Cmd+Shift+P`) → run **`AIGitMuse: Open Settings`** (or import your IDEA JSON directly via **`AIGitMuse: Import Config (JSON)`**).
4. Stage your files in **Source Control** and click the **AIGitMuse** icon at the top of the SCM panel to stream your Commit message.
