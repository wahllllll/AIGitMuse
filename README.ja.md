<div align="center">
  <img src="./docs/assets/promo-01-hero-dragon.png" alt="AIGitMuse バナー" width="880" />
  <h1>AIGitMuse</h1>
  <p><strong>JetBrains IDE・VS Code・Cursor・Windsurf・Trae 向け 軽量ネイティブ AI Git Commit アシスタント</strong></p>
  <p>
    <a href="./README.md">English</a> &nbsp;|&nbsp;
    <a href="./README.zh-CN.md">简体中文</a> &nbsp;|&nbsp;
    <strong>日本語</strong>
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
    📖 <strong>ステップ別ユーザーガイド：</strong>
    <a href="./docs/USER_GUIDE.ja.md">日本語</a> ·
    <a href="./docs/USER_GUIDE.md">English</a> ·
    <a href="./docs/USER_GUIDE.zh-CN.md">简体中文</a>
    &nbsp;|&nbsp;
    📦 <a href="https://github.com/wahllllll/AIGitMuse/releases"><strong>オフライン版をダウンロード (v0.1.5)</strong></a>
  </p>
</div>

---

## ✨ ライブ動作デモ

<div align="center">
  <img src="./docs/assets/demo-commit-flow.gif" alt="AIGitMuse コミット生成デモ" width="840" />
</div>

## 🆕 v0.1.5 の主な新機能

- **プロジェクト別コミット規約学習**：現在のリポジトリの直近コミット履歴から自動で規約を学習（`wip`/`tmp` 等のノイズ除外・自分のコミットのみ参照に対応）。
- **補足情報・ドラフト推敲ダイアログ**：直近 5 件のチケット番号を記憶し、ワンクリック再利用・スタイル一時切替・下書き推敲に対応（`Alt+Shift+G` 生成・`Alt+Shift+R` 推敲/スタイル切替）。
- **5 種のスタイル & 8 種のプロバイダープリセット**：OpenAI / Anthropic / DeepSeek / Ollama / LM Studio 等をワンクリック入力（ローカル URL は API Key 不要）。
- **モデル検索ポップアップ・コミット前リスク通知・双方向バイリンガル UI**：直近利用モデルのピン留め、機密ファイル/デバッグログの非ブロッキング警告、ステータスバー所要時間表示、IDEA・VS Code 両対応の EN / 中文切替。

## 🏆 AIGitMuse が選ばれる理由（主な強み）

| 強み | 特徴とメリット |
| :--- | :--- |
| **⚡ 超軽量・完全ネイティブ** | IntelliJ IDEA 版は純粋な **Kotlin**（`< 1.5 MB`）、VS Code 版は純粋な **TypeScript**（`< 300 KB`）。常駐バックグラウンドプロセス不要で起動も軽快。 |
| **🎯 選択ファイルのみ解析・スマート Diff 分類** | 公式 `Git4Idea` / `vscode.git` と密結合。`ADDED / MODIFIED / DELETED / RENAMED` を正確に識別し、ロックファイルやバイナリを除外してトークン消費を最適化。 |
| **🔌 3 大 LLM プロトコル標準対応** | **OpenAI Chat Completions**・**OpenAI Responses**・**Anthropic Messages** をネイティブ対応。最終 URL プレビュー、モデル一覧取得（検索付き）、思考レベル（`off ~ max`）、実通信テストを搭載。 |
| **🧩 グローバル＋プロジェクト二重プロンプト** | 共通の Conventional Commits ルールを保ちつつ、プロジェクトごとの独自ルール（`.idea/aigitmuse-project.xml`）を自動合成。 |
| **🛡️ 厳格な名前付きプロキシ管理** | HTTP / HTTPS / SOCKS5 / SOCKS5h（初期テンプレート `127.0.0.1:7890`）をプロバイダー別に指定可能。到達不可時は明示的に通知し、無断で直結しません。 |
| **🔄 JSON 設定の選択的同期（IDEA ↔ VS Code 互換）** | モデル・グローバルプロンプト・プロキシ・プロジェクトプロンプトを自由に選んで JSON 保存／復元可能。別 PC や別 IDE へ瞬時に移行できます。 |
| **🚀 非同期シークレット保存・フリーズゼロ** | API キーは `PasswordSafe` / `SecretStorage` に非同期保存されるため、設定の Apply 時も一切引っかかりません。 |
| **🔒 BYOK・テレメトリゼロ・完全オフライン対応** | 外部サーバーへの送信は一切なし。自己完結の `.zip` / `.vsix` で閉域網やローカル LLM（Ollama / vLLM）でもそのまま動作します。 |

<div align="center">
  <img src="./docs/assets/promo-02-multi-protocol.png" alt="マルチプロトコルエンジン" width="420" />
  <img src="./docs/assets/promo-03-dual-prompt.png" alt="スマート Diff と二重プロンプト" width="420" />
  <br />
  <img src="./docs/assets/promo-04-offline-dual-ide.png" alt="両 IDE ネイティブ・オフライン対応" width="846" />
</div>

---

## 🖥️ 対応プラットフォーム＆マーケットプレイス

**Windows / macOS / Linux** すべてに対応し、主要な公式マーケットプレイスとオフラインパッケージを提供しています：

| エコシステム | 対応 IDE | 公式マーケットプレイス | 状態 | 導入方法 |
| :--- | :--- | :--- | :---: | :--- |
| **JetBrains IDE**（`2024.1 – 2026.3+`） | IntelliJ IDEA / PyCharm / WebStorm / GoLand / PhpStorm / CLion / Rider / DataGrip / Android Studio | **[JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37162-aigitmuse)** | ✅ 公開中 | `Settings → Plugins → Marketplace` で `AIGitMuse` を検索 |
| **Visual Studio Code**（`1.85+`） | VS Code | **[Visual Studio Marketplace](https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse)** | ✅ 公開中 | クイックオープン（`Ctrl+P`）→ `ext install wahl.aigitmuse` |
| **Open VSX / AI エディタ** | Cursor / Windsurf / Trae / Kiro / VSCodium / Eclipse Theia | **[Open VSX Registry](https://open-vsx.org/extension/wahl/aigitmuse)** | ✅ 公開中 | 拡張機能で `AIGitMuse`（`wahl.aigitmuse`）を検索 |
| **オフライン／閉域網** | 上記すべての JetBrains / VS Code 系 IDE | **[GitHub Releases](https://github.com/wahllllll/AIGitMuse/releases)** | ✅ 公開中 | `.zip` / `.vsix` をダウンロードして手動導入 |

---

## 📦 クイックインストール

> 詳しい導入・設定手順は **[ステップ別ユーザーガイド](./docs/USER_GUIDE.ja.md)** をご覧ください。

### IntelliJ IDEA・JetBrains IDE 全般（2024.1 – 2026.3+）
* **オンライン導入（推奨）**：**[JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37162-aigitmuse)**、または `Settings → Plugins → Marketplace` で **`AIGitMuse`** を検索して導入
* **オフライン導入**：**[GitHub Releases](https://github.com/wahllllll/AIGitMuse/releases)** から `AIGitMuse-0.1.5-intellij.zip` をダウンロード → `Settings → Plugins → ⚙ → Install Plugin from Disk...`

### VS Code / Cursor / Trae / Windsurf
* **オンライン導入（公開中）**：**[Visual Studio Marketplace](https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse)**（VS Code）または **[Open VSX](https://open-vsx.org/extension/wahl/aigitmuse)**（Cursor / Windsurf / Trae）から導入（`ext install wahl.aigitmuse`）
* **オフライン導入**：**[GitHub Releases](https://github.com/wahllllll/AIGitMuse/releases)** から `aigitmuse-0.1.5-vscode.vsix` をダウンロード → Extensions `⋯ → Install from VSIX...` または `code --install-extension aigitmuse-0.1.5-vscode.vsix`

## 📄 ライセンス

[MIT License](./LICENSE)

---

## 🤝 コミュニティ・謝辞

- オープンソース活動の応援とフィードバックをいただいている **[LINUX DO](https://linux.do)** コミュニティに感謝します。
