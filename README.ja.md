<div align="center">
  <img src="./docs/assets/promo-01-hero-dragon.png" alt="AIGitMuse バナー" width="880" />
  <h1>AIGitMuse</h1>
  <p><strong>IntelliJ IDEA・VS Code 向け 軽量ネイティブ AI Git Commit アシスタント</strong></p>
  <p>
    <a href="./README.md">English</a> &nbsp;|&nbsp;
    <a href="./README.zh-CN.md">简体中文</a> &nbsp;|&nbsp;
    <strong>日本語</strong>
  </p>
  <p>
    <img src="https://img.shields.io/badge/version-0.1.1-3574f0?style=flat-square" alt="Version 0.1.1" />
    <img src="https://img.shields.io/badge/IDEA-2024.1%20--%202026.2%2B-orange?style=flat-square" alt="IntelliJ IDEA" />
    <img src="https://img.shields.io/badge/VS%20Code-1.85%2B-007acc?style=flat-square" alt="VS Code" />
    <img src="https://img.shields.io/badge/license-MIT-57965c?style=flat-square" alt="MIT License" />
  </p>
</div>

---

## ✨ ライブ動作デモ

<div align="center">
  <img src="./docs/assets/demo-commit-flow.gif" alt="AIGitMuse コミット生成デモ" width="840" />
</div>

## 🌟 主な機能

| 機能 | 概要 |
| :--- | :--- |
| **両 IDE ネイティブ・超軽量** | IntelliJ IDEA 版は純粋な Kotlin（`< 1.5 MB`）、VS Code 版は純粋な TypeScript（`< 300 KB`）。常駐バックグラウンドプロセス不要で高速起動。 |
| **3 大 LLM プロトコル対応** | `OpenAI Chat Completions`、`OpenAI Responses`、`Anthropic Messages` をネイティブサポート。エンドポイント URL をリアルタイムにプレビュー。 |
| **モデル一覧取得・実通信テスト** | ワンクリックでモデル一覧を取得し検索・複数選択インポートが可能。モデル別の思考レベル（`off / low / medium / high / xhigh / max`）や疎通テストにも対応。 |
| **スマート Diff 分類** | `ADDED / MODIFIED / DELETED / RENAMED` を正確に識別し、ロックファイルやバイナリを除外しながらトークン上限内で最適化。 |
| **グローバル＋プロジェクト二重プロンプト** | Conventional Commits 標準テンプレートを内蔵し、プロジェクト固有ルールと自動合成して生成。 |
| **名前付きプロキシ管理** | HTTP / HTTPS / SOCKS5 / SOCKS5h（初期テンプレート `127.0.0.1:7890`）に対応。プロキシ到達不可時は明示的に通知し、無断で直結フォールバックしません。 |
| **JSON 設定の選択的エクスポート／インポート** | モデル・グローバルプロンプト・プロキシ・プロジェクトプロンプトを自由に選択して JSON 保存／復元可能。**IDEA と VS Code 間で完全互換**。 |
| **日英中対応・オフライン導入** | API キーは `PasswordSafe` / `SecretStorage` に安全保管。完全自己完結の `.zip` / `.vsix` で閉域網・ローカル LLM 環境にも導入可能。 |

<div align="center">
  <img src="./docs/assets/promo-02-multi-protocol.png" alt="マルチプロトコルエンジン" width="420" />
  <img src="./docs/assets/promo-03-dual-prompt.png" alt="スマート Diff と二重プロンプト" width="420" />
  <br />
  <img src="./docs/assets/promo-04-offline-dual-ide.png" alt="両 IDE ネイティブ・オフライン対応" width="846" />
</div>

---

## 📦 インストール方法（オンライン／オフライン両対応）

### IntelliJ IDEA（2024.1 – 2026.2+ および JetBrains IDE 全般）
* **オフライン導入**：`dist/AIGitMuse-0.1.1-intellij.zip`（または [Releases](https://github.com/wahllllll/AIGitMuse/releases)）をダウンロード → `Settings → Plugins → ⚙ → Install Plugin from Disk...`
* **オンライン導入**：JetBrains Marketplace で `AIGitMuse` を検索してインストール。

### VS Code / Cursor / Trae / Windsurf
* **オフライン導入**：`dist/aigitmuse-0.1.1-vscode.vsix` をダウンロード → Extensions `⋯ → Install from VSIX...`、または以下を実行：
  ```bash
  code --install-extension aigitmuse-0.1.1-vscode.vsix
  ```
* **オンライン導入**：VS Code Marketplace または Open VSX で `AIGitMuse` を検索。

---

## 🔄 設定の選択的エクスポート／インポート（JSON）

設定画面上部の **Export JSON / Import JSON** から、移行したい項目を個別に選択できます：
- **モデル設定**（プロバイダー・プロトコル・エンドポイント・モデル一覧・思考レベル）
- **グローバルプロンプト**
- **プロキシ設定**
- **プロジェクトプロンプト**
- **API キー・プロキシパスワードを含める**（別 PC への移行時にオン／チーム共有時はオフ）

---

## 🛠 ローカルビルド

```bash
# VS Code 拡張機能
cd packages/vscode && npm install && npm run typecheck && npm test && npm run build && npm run package

# IntelliJ IDEA プラグイン
cd packages/intellij && ./gradlew test buildPlugin
```

## 📄 ライセンス

[MIT License](./LICENSE)
