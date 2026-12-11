# AIGitMuse ユーザーガイド（ステップ別マニュアル）

> [English](./USER_GUIDE.md) | [简体中文](./USER_GUIDE.zh-CN.md) | **日本語**
> [日本語 README](../README.ja.md) に戻る

**JetBrains IDE（IntelliJ IDEA 等）** および **VS Code / Cursor / Windsurf / Trae / VSCodium** で **AIGitMuse** を導入・設定・利用する完全手順です。

---

## 1. IntelliJ IDEA での導入と使い方

### ステップ 1：プラグインの入手
* **オフラインパッケージ**：GitHub の [Releases ページ](https://github.com/wahllllll/AIGitMuse/releases) から **`AIGitMuse-0.1.5-intellij.zip`** をダウンロードします。
* **オンライン導入（推奨）**：**[JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37162-aigitmuse)**、または IDEA 内の `Settings → Plugins → Marketplace` で **`AIGitMuse`** を検索してインストールできます。

### ステップ 2：IDEA へのオフラインインポート

![オフライン導入手順](./assets/guide/step-01-install-disk.png)
1. IDEA の **`Settings`** → **`Plugins`** を開きます。
2. 右上の歯車アイコン **⚙** → **`Install Plugin from Disk...`** をクリックします。
3. ダウンロードした **`AIGitMuse-0.1.5-intellij.zip`** を選択して **OK** を押し、必要に応じて再起動します。

### ステップ 3：設定画面を開く（言語切替対応）
1. **`Settings → Tools → AIGitMuse`** を開きます。
2. 右上の **`EN / 中文`** ボタンで英語／中国語 UI を即時切り替え可能です。

### ステップ 4：プロバイダー・プロキシ・モデル設定

![モデル設定画面](./assets/guide/step-02-settings-models.png)
1. *（必要な場合）* **`Proxy`** タブで HTTP / HTTPS / SOCKS5 / SOCKS5h プロキシを追加し、**`Test Connection`** で疎通確認します（初期テンプレート `127.0.0.1:7890` 付き）。
2. **`Models`** タブで必須項目（`*` 付き）の **Name（表示名）**、**Base URL**、**API Key** を入力し、プロトコル（`OpenAI Chat Completions` / `OpenAI Responses` / `Anthropic Messages`）を選択します（**Show** ボタンでキーを確認可能）。
3. **`Fetch Models`** をクリックして利用可能モデル一覧を取得し、検索して複数選択インポートします。
4. モデルごとの **Thinking（思考レベル）** を設定し、**`Test Model`** で実通信と応答速度を確認します。
5. 使用するモデルの **Default** をチェックして **`Apply`** / **`OK`** を押します（非同期保存のためフリーズなし）。

### ステップ 5：グローバル／プロジェクトプロンプト（任意）

![二重プロンプトとプロキシ設定](./assets/guide/step-03-prompts-proxy.png)
* **Global Prompt**：Conventional Commits 準拠テンプレートを内蔵。
* **Project Prompt**：`.idea/aigitmuse-project.xml` に保存され、生成時にグローバルプロンプトと自動合成されます。

### ステップ 6：ワンクリックでコミットメッセージ生成

![コミット生成とクイックモデル選択](./assets/guide/step-05-commit-picker.png)

![ライブ動作デモ](./assets/demo-commit-flow.gif)
1. IDEA の **Commit** ツールウィンドウで対象ファイルをチェックします。
2. コミット入力欄ツールバーの **AIGitMuse** アイコンをクリックします（デフォルト未設定時はその場でクイック選択ポップアップが表示されます）。
3. 差分を自動分類し、ストリーミングでコミットメッセージを入力欄へ反映します。生成中に再クリックでキャンセル可能です。

---

## 2. JSON 設定の選択的エクスポート／インポート

![JSON 選択的エクスポートとインポート](./assets/guide/step-04-json-sync.png)

設定画面右上の **`Export JSON`** / **`Import JSON`** から、**モデル設定・グローバルプロンプト・プロキシ・プロジェクトプロンプト・API キー** を任意に選択して別 PC や **VS Code** へ移行できます。

---

## 3. VS Code / Cursor / Windsurf / Trae での使い方

![両 IDE ネイティブ・オフライン対応](./assets/promo-04-offline-dual-ide.png)

1. **オンライン導入（推奨）**：VS Code は **[Visual Studio Marketplace (`wahl.aigitmuse`)](https://marketplace.visualstudio.com/items?itemName=wahl.aigitmuse)**（`ext install wahl.aigitmuse`）、Cursor / Windsurf / Trae / VSCodium は **[Open VSX (`wahl.aigitmuse`)](https://open-vsx.org/extension/wahl/aigitmuse)** から導入します。
2. **オフライン導入**：[Releases](https://github.com/wahllllll/AIGitMuse/releases) から **`aigitmuse-0.1.5-vscode.vsix`** をダウンロードし、Extensions の **`⋯ → Install from VSIX...`** または `code --install-extension aigitmuse-0.1.5-vscode.vsix` で導入します。
3. コマンドパレットから **`AIGitMuse: Open Settings`** を開き設定（または IDEA の JSON を直接インポート）し、Source Control の **AIGitMuse** アイコンから生成します。
