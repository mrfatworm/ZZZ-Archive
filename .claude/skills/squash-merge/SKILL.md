---
name: squash-merge
description: 把 feature 分支以 squash merge 收進 main 的收尾流程（單人開發、不發 PR，取代 PR 流程）。流程：pre-flight → 問要不要 code-review → 同步 main 並 rebase → 跑 gate（lintKotlin + testAndroidHostTest，動到共用程式補 iOS 測試編譯，動到哪個平台再補那個平台）→ squash 進 main、push、刪分支。純文件變更跳過 gate 改走一致性自查。觸發關鍵字：squash merge、merge to main、合併到 main、合併進 main、收尾這個功能、把這支分支併回 main、merge 這個 feature、完成功能合併、可以 merge 了嗎、finish this feature。只要使用者想把分支工作併進 main，即使沒講「squash」都用這個 skill。
---

# Squash Merge to main

單人開發、不發 PR：feature 分支以 squash merge 收進 `main`，一個功能一個乾淨 commit。

不走這個流程的只有兩種，都在 GitHub 上 review 後 Squash and merge：

- 外部貢獻者的 PR。
- 已上線版本的 hotfix：commit 在 `release/x.x.x`，`forward-port-hotfix.yml` 會 cherry-pick 回 `main` 並開
  PR（cherry-pick 衝突時是帶著衝突的 draft PR）。這個 PR 要自己去合，沒合的修正會在下次從 `main` 切版時
  悄悄消失。

## Step 0：Pre-flight

```bash
git branch --show-current
git status --short
git fetch origin
git log main..HEAD --oneline
git log origin/main..main --oneline
```

`main` 上任何沒 squash 過的東西最後都會被 Step 4 的 push 原樣帶上 `origin/main`，所以依序處理：

1. **在 `main` 上、有未提交變更** → 開一支 `<type>/<簡短描述>` 分支（如 `fix/language-platform-reset`），
   commit 上去。這支分支從 `main` HEAD 長出，`main` 上還沒 push 的 commit 也一起帶走。
2. **在 feature 分支上、有未提交變更** → 先 commit 到這支分支（squash 只併已提交的內容；下一點的 reset
   也要工作樹乾淨）。
3. **`origin/main..main` 不為空**（`main` 上有還沒 push 的 commit），不論現在在哪支分支 → 那些 commit
   屬於這次的變更，要先離開 `main`：
   - 還在 `main` 上（第 1 點沒觸發）→ `git branch <feature-branch>`，commit 都留在新分支上。
   - 已在 feature 分支上 → 確認 `git log <feature-branch>..main` 為空（`main` 的 commit 都在這支分支裡）；
     不為空 → 停下來問，那些 commit 該併進哪支。
   - 接著 `git switch main && git reset --hard origin/main`，再切回 feature 分支。只有一個 commit 也照做，
     squash 時才有機會重寫訊息。
4. **在乾淨的 `main` 上** → `git branch --no-merged main | grep -v ' release/'` 列出還沒併的本地分支：
   只有一支就切過去；多支、看不出要併哪一支就先問使用者；一支都沒有 → 沒得併，回報並停。一次只併一支。
5. 以上都處理完，`git log main..HEAD` 仍為空 → 沒得併，回報並停。

## Step 1：問 code-review

用 `AskUserQuestion` 問：這支分支要不要跑 `code-review`？每次走到這一步都要當下問。使用者叫你
squash merge、或在「squash merge／先 code review」之類的選項裡挑了 squash merge，都只是啟動這個流程，
不是回答這一題；只有使用者對這一題明確說不要，才進 Step 2。

- **要** → 呼叫 `code-review` skill，target 用 `main..<feature-branch>`。
  - `important`（這次變更引入或惡化的 bug）→ 一定要修完才進 Step 2。
  - `pre_existing`／`nit` → 列給使用者，問要不要在這支分支一起修；不修的寫進 Step 6 回報。
  - 修正一律 commit 到 feature 分支後再進 Step 2；帶著未提交修改切分支會被 git 擋下。
- **不要** → 直接進 Step 2。

## Step 2：同步 main 並 rebase

```bash
git switch main && git merge --ff-only origin/main
git switch <feature-branch> && git rebase main
```

衝突 → 停下來回報，一起解完 `git rebase --continue`。

rebase 過才驗證：gate 要跑在「合併後實際會長成的樣子」上。

## Step 3：Gate

```bash
./gradlew -Pzzz.variant=Dev lintKotlin :composeApp:testAndroidHostTest
```

`testAndroidHostTest` 會編譯並跑 `commonTest`，是本地最小 gate。`-Pzzz.variant=Dev` 不能省：機器若在
`~/.gradle/gradle.properties` 設了 `Live`，Dev flavor 就不存在，下面的 `compileDevDebugKotlin` 會變成
unknown task。分支動到平台專屬的程式時，同一行再補上那個平台：

| 動到的路徑 | 加跑 |
|---|---|
| `composeApp/src/commonMain/**`、`composeApp/src/commonTest/**` | `:composeApp:compileTestKotlinIosSimulatorArm64`（macOS）：`testAndroidHostTest` 只在 JVM 上編譯，Kotlin/Native 才會報的錯它抓不到，而 `main` 沒有合併前的 CI |
| `composeApp/src/androidMain/**`、`androidApp/**` | `:androidApp:compileDevDebugKotlin` |
| `composeApp/src/desktopMain/**`、`desktopApp/**` | `:composeApp:desktopTest :desktopApp:compileKotlin` |
| `composeApp/src/iosMain/**` | `:composeApp:iosSimulatorArm64Test`（macOS） |
| `gradle/**`、`**/*.gradle.kts`、`gradle.properties` | 上面三列全跑：依賴或建置設定一改，每個平台都可能壞 |

`iosApp/**`（Swift、Xcode 專案）Gradle 編不到，另外跑一次 Xcode build（macOS，會連 Kotlin framework 一起建）：

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme "iosApp Dev Debug" \
  -destination 'generic/platform=iOS Simulator' ARCHS=arm64 CODE_SIGNING_ALLOWED=NO -quiet build
```

`ARCHS=arm64` 不能省：generic 模擬器預設也建 x86_64，而 Kotlin 只設了 `iosSimulatorArm64`。

- ktlint 失敗 → `./gradlew formatKotlin`，commit 後重跑。`ignoreLintFailures = false`，不能略過。
- 測試／編譯失敗 → 停，回報，修好後重跑。不併紅燈。
- 新增的編譯器警告（`w:` 開頭）也要處理：repo 維持零警告。

其餘平台的完整編譯在 push 後由 CI（`on_push_and_pr.yml`）跑。

**純文件／設定變更**（只動 `*.md`、`docs/**`、`.claude/**`、`.github/**`，沒有任何 Kotlin／Gradle／
資源檔改動）→ 跳過 gate，改做一致性自查：

- 引用的路徑、symbol、Gradle task、skill 名稱仍存在（寫進文件的指令實際跑一次）
- 沒有殘留對已移除機制的引用
- 符合「文件寫最終狀態」：不留過場句與修正痕跡

## Step 4：Squash Merge

```bash
git switch main
git merge --squash <feature-branch>
git commit          # 訊息見下
git log -1 --format=%s | awk '{ print length }'   # subject ≤ 70，超過就 git commit --amend
git push origin main
```

push 前一定要量 subject 長度：push 之後只剩 force-push `main` 能改。

衝突 → 停下來回報，解完 `git add` 再 commit。

push 被拒（Step 2 之後 `origin/main` 又動了，例如合了一個 forward-port PR）→ `git fetch origin &&
git rebase origin/main`，重跑 Step 3，再 push。不要 `git pull`（會在 `main` 長出 merge commit），也不要
force-push。

## Step 5：清理

```bash
git diff main <feature-branch>                     # 必須為空
git branch -D <feature-branch>                     # squash 後 -d 會被擋
git push origin --delete <feature-branch>          # 曾 push 過才需要
```

## Step 6：回報

squash commit hash 與訊息、gate 結果（跑了哪些 task）、code review 狀態與未修項目、已刪分支。

## Squash commit 訊息

- `<type>: <English subject>`，type 用 Conventional Commits（`feat`／`fix`／`refactor`／`docs`／`chore`／
  `style`／`perf`／`test`／`build`／`ci`）。subject 用英文、sentence case，與 repo 歷史一致。
- subject ≤ 70 字元，寫最終成果，不寫「先 X 再 Y」。
- body（較大的變更才寫）：描述讀者在合併後的 code 看得到的東西，可用條列或 2-5 個粗體小標區塊；
  有實機／模擬器驗證過的，最後一段寫驗證了什麼。
- 不要串接中途的 WIP 訊息。
