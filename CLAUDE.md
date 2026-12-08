# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
./gradlew :desktopApp:run                    # Run desktop app
./gradlew :desktopApp:hotRun                 # Run desktop with hot reload
./gradlew lintKotlin                         # ktlint check (CI gate)
./gradlew formatKotlin                       # ktlint auto-fix
./gradlew :composeApp:testAndroidHostTest    # Unit tests (CI gate) — covers commonTest too
./gradlew :composeApp:desktopTest            # Same commonTest, run on the desktop JVM target
./gradlew :composeApp:iosSimulatorArm64Test  # Same commonTest, run on the iOS simulator (macOS only)
```

Run a single test class or method with the standard Gradle filter:

```bash
./gradlew :composeApp:testAndroidHostTest --tests "feature.agent.presentation.AgentsListViewModelTest"
./gradlew :composeApp:desktopTest --tests "*AgentsListUseCaseTest.getFactionsList*"
```

The same commands are committed as shared IDE run configurations under `.run/` — `AndroidApp Dev`,
`AndroidApp Live Install`, `DesktopApp Dev` / `Live` / `Hot Reload`, `Lint Kotlin`, `Format Kotlin`,
`Unit Tests` and `Unit Tests All Platforms`. They sit outside `.idea/` (which is gitignored) so every
machine gets the same list. iOS is not among them: it runs from the `iosApp *` entries Android Studio
generates per machine in `.idea/runConfigurations/`, one per Xcode configuration.

### Build variant

`Dev` / `Live` is decided by **one** Gradle property, `zzz.variant`, defaulting to `Dev` in
`gradle.properties`. The root `build.gradle.kts` validates it (an unknown value fails the build) and
hands it to every module through `extra["zzzVariant"]`, which `composeApp` turns into
`ZzzConfig`, `androidApp` into its product flavor, and `desktopApp` into its package id.

```bash
./gradlew :androidApp:assembleLiveRelease -Pzzz.variant=Live   # Live
./gradlew :desktopApp:run                                      # Dev, from gradle.properties
```

To build Live from the IDE, where `-P` is not available, set `zzz.variant=Live` in
`~/.gradle/gradle.properties` — it outranks the project file in Gradle's property precedence, so it
switches the machine without touching a tracked file. Never commit a non-`Dev` value to
`gradle.properties`; CI asserts the committed default, because a `Live` default would silently point
every local build at the production asset branch.

Only the flavor named by the property is created, so `assembleLiveRelease` exists **only** under
`-Pzzz.variant=Live` — a mismatched pair fails as an unknown task rather than quietly shipping the
wrong asset branch. iOS has no Gradle entry point of its own: each Xcode configuration sets a
`VARIANT` build setting (`Dev Debug` → `Dev`, `Production Release` → `Live`) and the framework build
phase forwards it as `-Pzzz.variant`.

## Architecture

### Module topology

Three Gradle modules, but only one holds code: **`:composeApp`** is the KMP module containing every
feature, the design system, DI, networking, and persistence. `:androidApp`, `:desktopApp` and
`iosApp/` are thin platform shells (entry point, platform DI bindings, packaging config) that depend
on it. Adding a feature means adding a package under `composeApp/src/commonMain/kotlin/feature/`,
not a new Gradle module.

### Feature layering

Each `feature/<name>/` is self-contained and internally layered:

```
feature/<name>/
├── presentation/   *Screen.kt, *Content, *ViewModel.kt, *Action.kt
├── domain/         *UseCase.kt
├── data/           repository/, database/, mapper/
├── model/          *Response.kt (DTO), *State.kt (UI state), domain models
└── components/     feature-local Composables
```

Cross-feature code lives at the top level: `network/`, `database/`, `datastore/`, `di/`, `ui/`,
`utils/`, `root/`.

### MVI, and where navigation actions are handled

A screen is split into a **stateful `*Screen`** (resolves the ViewModel via `koinViewModel()`,
collects `uiState`) and a **stateless `*Content`** (takes `uiState` + `onAction`). The non-obvious
part is that `*Screen` **intercepts navigation actions before they reach the ViewModel** and routes
them to nav lambdas instead:

```kotlin
onAction = { action ->
    when (action) {
        is AgentsListAction.ClickAgent -> onAgentClick(action.agentId)
        AgentsListAction.ClickBack -> onBackClick()
        else -> viewModel.onAction(action)
    }
}
```

So navigation-flavoured branches inside a ViewModel's `onAction` are unreachable — they exist only
to keep the `when` exhaustive. ViewModels never touch the NavController.

State is a single `data class *State` in `model/`, held in a `MutableStateFlow`, exposed via
`stateIn(viewModelScope, SharingStarted.WhileSubscribed(15000L), …)` with initial work kicked off in
`.onStart { }`.

### Data flow: Room is the source of truth

Repositories do **not** return network responses to the UI. The pattern is:

1. `requestAndUpdate<X>DB()` fetches from Ktor and writes entities into Room, returning `Result<Unit>`.
2. `get<X>()` returns a `Flow` straight from the DAO, mapped entity → domain model.
3. The UI observes that Flow; a refresh is a write to Room, which re-emits.

`UpdateDatabaseUseCase` (in `database/`) is the cross-feature entry point ViewModels call to trigger
a refresh.

There are **two Room databases**, split by migration policy rather than by feature — both built in
`databaseModule`, each with its own folder of exported schema JSON under `composeApp/schemas/`.
Those files are committed: commit the new one with any version bump, because a migration for
`HoYoLabAccountDB` is written and tested against the version before it.

- `ZzzCacheDB` (`database/`) holds every re-downloadable table — currently `AgentsListItemEntity`
  and `CoverImageListItemEntity`, one DAO each. It is built with
  `fallbackToDestructiveMigration(true)`, so a schema change never needs a hand-written migration.
  New cache tables belong here; only add one if losing its rows is harmless.
- `HoYoLabAccountDB` stays on its own because losing its rows means the user has to link every
  HoYoLab account by hand again. It cannot take the destructive shortcut, so keeping it apart keeps
  the two policies apart. The session cookies themselves are **not** in it — see
  [HoYoLab credentials](#hoyolab-credentials).

`RoomDatabaseFactory.deleteLegacyCacheDatabases()` drops `agent_list.db` and
`cover_images_list.db`, the pre-consolidation caches, the first time `ZzzCacheDB` is built. It is
temporary — remove it, and `ZzzCacheDB.LEGACY_DATABASE_NAMES`, once those versions are out of
circulation.

### HoYoLab credentials

The `ltoken_v2` / `ltuid_v2` cookies the user pastes in are the one genuinely sensitive thing the
app stores, and they do **not** go into Room. `HoYoLabCredentialStore`
(`feature/hoyolab/data/credential/`) keeps them in **KSafe**, whose AES-GCM key is held by the
platform rather than compiled into the binary: Android Keystore, the iOS Keychain, the host OS
secret store on desktop. Keys are `hoyolab_ltoken_<uid>` / `hoyolab_ltuid_<uid>`, one pair per
account row. Everything else about an account (uid, region, level, nickname, image urls) stays in
Room, because the multi-account list is a query.

Desktop is the weak corner and should not be described as hardware-backed: the JVM has no
Keystore/Keychain equivalent that the app alone can reach, so anything running as the same user can
still get at the key. What it buys there is a key that differs per machine instead of one shared by
every install.

On Android neither half is backed up: `backup_rules.xml` and `data_extraction_rules.xml`
(`androidApp/src/main/res/xml/`) exclude `HoYoLabAccountDB` and KSafe's own store from cloud backup
and device transfer, because the Keystore key does not travel and a restored account could never
sign in. A new file that depends on that key needs a line in both.

Until 1.7.x the cookies sat in Room, AES-CBC encrypted under `ZzzConfig.AES_KEY` — one constant
baked into the binary, and a *public* constant in any build made from these sources.
`HoYoLabCredentialMigrationUseCase`, run from `InitViewModel` before anything else, moves them
across once and blanks the columns; a row it cannot decrypt is unlinked and the user is asked to
link it again. Until that migration is deleted:

- **The `AES_KEY` CI secret must not be rotated.** Rotating it makes every existing user's cookies
  undecryptable, and the migration's only answer to that is to unlink the account.
- `ZzzCrypto` / `ZzzCryptoImpl` / `ByteArrayConverter`, the `lToken` / `ltUid` columns on
  `HoYoLabAccountEntity`, `ZzzConfig.AES_KEY` and the `cryptography-*` dependencies all exist only
  to serve it. Remove them together, with a real Room migration, once the releases that still run
  it are out of circulation.

### Networking

One interface + `Impl` pair per remote source in `network/` (`ZzzHttp`, `OfficialWebHttp`,
`PixivHttp`, `HoYoLabHttp`, `GoogleDocHttp`, `ForumHttp`), each with its own `HttpClient` built by a
factory function in `ZzzHttpClientFactory.kt`. Engines are injected per platform (OkHttp on
Android/desktop, Darwin on iOS) from `platformModule`.

Game data is not a real API: it is JSON committed to the separate **`mrfatworm/ZZZ-Archive-Asset`**
repo and served through jsDelivr's GitHub CDN (`cdn.jsdelivr.net/gh/…@<branch>`), not
`raw.githubusercontent.com`, which throttles large files. The branch is chosen by build variant —
`Live` reads that repo's `main`, `Dev` reads its `dev` — via `ZzzConfig.API_URL` / `ASSET_URL`,
generated by the BuildConfig plugin in `composeApp/build.gradle.kts` from `zzz.variant`. Image URLs
are built only through `assetUrl(path)` in `network/AssetUrl.kt`, so the host lives in one place.

jsDelivr caches a branch reference for hours, so a push to the asset repo does not show up at once;
the asset repo has to purge the changed paths for it to.

The one exception is `Api/RedeemCodes.json`, read from `raw.githubusercontent.com` through
`ZzzConfig.REDEEM_CODES_URL`. It changes several times an hour around a livestream, and jsDelivr
throttles purging the same file again within about 15 minutes; even successful purges were seen to
keep serving the old list. Raw caches it for at most 5 minutes, and the file is a few KB. The asset
repo's notify job pushes new codes to the app through FCM only once raw serves them.

### DI (Koin)

`initKoin()` in `di/InitKoin.kt` registers six modules: `platformModule` (an `expect val`,
`actual` per platform), `databaseModule`, `dataStoreModule`, `repositoryModule`, `useCaseModule`,
`viewModelModule`. Each platform shell calls `initKoin` at startup. ViewModels are obtained in
Composables with `koinViewModel()`; constructor injection everywhere else.

There is one DataStore, the file `zzz.preferences_pb`, and `PreferencesRepository` and
`SystemConfigRepository` both write to it — so their keys share a namespace and must stay distinct.

### Design system

**Do not use `MaterialTheme` colors/typography.** The app provides its own `AppTheme` object backed
by `staticCompositionLocalOf` — `AppTheme.colors`, `.typography`, `.shape`, `.spacing`, `.size`,
`.adaptiveLayoutType`, `.contentType`, `.themeController`. All of it is installed by
`ZzzArchiveTheme` in `ui/theme/Theme.kt`, which also hosts the global `SnackbarHost` and overrides
`LocalUriHandler` with a snackbar-aware safe handler.

`ThemeController` carries user-adjustable `isDark`, `fontScale` and `uiScale` (both scales clamped
0.5–2.0). `provideTypography(fontScale)` and `provideSize(uiScale)` re-derive tokens from them, so
new tokens must be added there rather than hardcoded — otherwise they ignore the user's scale
setting.

Shared Composables live in `ui/components/<category>/` (buttons, cards, chips, dialogs, items,
navigation) and are prefixed `Zzz*` when they wrap a Material 3 component.

### Adaptive layout

`AdaptiveLayout()` maps the window size class onto two enums in `ui/utils/WindowsStateUtils.kt`:
`AdaptiveLayoutType` (Compact / Medium / Expanded) drives navigation chrome — `MainContainer` shows
a `ZzzArchiveNavigationRail` at Medium+ and a bottom bar at Compact — while `ContentType`
(Single / Dual) drives list-detail. Screens that behave differently are split into explicit
`*ScreenSingle` / `*ScreenDual` files rather than branching inline.

Every screen is expected to handle all three widths.

Width is not the whole story on iPhone Duo. In both postures the system stacks the camera, clock
and signal down the trailing side and sets that band aside as an 84pt horizontal safe area inset
(`UITraitCollection.verticalBarEdge`, iOS 27.1). Apple's intent is that the app's own vertical bar
shares that side, so the rail moves into the band, below the indicators, and the rest of the width
is content, at Compact width too. `SystemVerticalBarReporter` in `iosApp/iosApp/ContentView.swift`
reads the band and hands it to `AppTheme.systemVerticalBar`; it is read in Swift because the UIKit
that Kotlin binds predates those APIs, and it is null on every other device and platform. Two
things follow:

- Ask `AppTheme.usesNavigationRail`, not `adaptiveLayoutType == Compact`, whether a screen draws
  its own back button: the rail carries it, and the cover screen is Compact with a rail.
- `MainContainer` consumes the band's inset for everything beside the rail, so a `Scaffold` or top
  bar does not leave the same 84pt empty a second time. A dialog or sheet is its own window and
  sits outside that.

Nothing here asks which device it is. There is no API for that, and a new device with a vertical
bar gets the same layout.

### Navigation

Type-safe Navigation Compose. Destinations are `@Serializable` members of the `Screen` sealed
interface (`ui/navigation/Screen.kt`); top-level tabs are `MainFlow` entries that each name a
`startScreen`. Graphs are nested: `RootNavGraph` → `MainNavGraph` → per-area graphs in
`ui/navigation/graph/app/`. `NavActions` wraps the controller so screens never see it directly.

### Resources and localization

Compose Resources under `composeApp/src/commonMain/composeResources/` — a single `strings.xml` per
locale (`values`, `values-zh`, `values-zh-rCN`, `values-ja`), plus `drawable/` and `font/`. The
`Language` enum in `utils/Language.kt` maps app languages to both the resource code and the
`officialCode` used when querying HoYoverse endpoints; `changePlatformLanguage` is an `expect fun`.

Switching language needs no restart. `InitViewModel` observes `LanguageUseCase.getLanguage()`,
applies it with `changePlatformLanguage`, and `ZzzArchiveApp` wraps the nav tree in
`key(language)`. The rebuild is required: Compose Resources picks strings by `Locale.current`,
which reads the platform locale without notifying anyone, so only a fresh composition sees the
change. Each rebuilt tree gets its own `ViewModelStore` from `InitViewModel`, because Navigation
never clears its back stack's ViewModels when a `NavHost` leaves composition. Clearing that store
also makes every screen refetch what it loaded in the old language.

## Testing

Every test lives in **`commonTest`** — Repository, UseCase, mapper *and* ViewModel — so all three
platforms run the same suite. There are no mocks: hand-written `Fake*` classes live next to the
tests they serve (`FakeZzzHttp`, `FakeAgentListDao`, `FakeAgentRepository`, …). Reuse the existing
Fake instead of reaching for a mocking library.

The `*HttpImpl` classes are the one layer a `Fake*` cannot reach, since the Fake replaces them. They
are tested through Ktor's `MockEngine` (`ktor-client-mock`), which every `*HttpImpl` can take
because its constructor already accepts an `HttpClientEngine` — see `ZzzHttpImplTest`.

Because UseCases are concrete classes rather than interfaces, a ViewModel test builds the *real*
UseCase on top of Fake repositories, and asserts against the repository's own state instead of
verifying calls. Only two collaborators are faked at the UseCase level, because their production
implementations are platform-bound: `LanguageUseCase` and `AppInfoUseCase`.

ViewModels need a `Dispatchers.Main`, which desktop and iOS do not have by default. Test classes
extend **`MainDispatcherTest`** (`commonTest/kotlin/MainDispatcherTest.kt`), the multiplatform
replacement for the old JUnit 4 `MainDispatcherRule`; it installs an `UnconfinedTestDispatcher` from
its `init` block so the ViewModel can be built in a subclass property initializer.

`testAndroidHostTest` compiles and runs `commonTest`, but only for the JVM: code that Kotlin/Native
rejects still passes it. So the local gate for a change to `commonMain` or `commonTest` adds
`:composeApp:compileTestKotlinIosSimulatorArm64`. Nothing gates a push to `main` on GitHub; CI runs
after it, `testAndroidHostTest` + `desktopTest` on Linux and `iosSimulatorArm64Test` on macOS.
The iOS test job runs on the `xcode-27` runner with the Xcode named by `XCODE_VERSION`, not
`macos-latest`: an app linked against an older iOS SDK runs letterboxed in compatibility mode on an
unfolded iPhone Duo, and the iOS shell uses API from the iOS 27.2 SDK.
`desktopTest` adds what only a desktop JVM can run: `RoomDaoTest`, the DAOs on a real in-memory
SQLite database (Room needs a `Context` in an Android host test), and `MoveDatabaseFilesTest`. A
Fake DAO must behave the way `RoomDaoTest` shows the real one does — `REPLACE` on the primary key,
null for a missing row, a delete that matches nothing is a no-op. `iosTest` adds only a placeholder.

## Deploy workflows

All three are `workflow_dispatch` only, run against a `release/x.x.x` branch.

The TestFlight deploy is the one workflow on a **self-hosted** runner, the maintainer's own Mac, and
checks `MIN_XCODE_VERSION` instead of selecting an Xcode. That is safe in a public repository only
because it is `workflow_dispatch`: a fork pull request runs the workflow file from the pull request,
so anything triggered by `pull_request` must stay on GitHub's runners. The two Android deploys stay
on `ubuntu-latest`, which is free here and is the only place their Docker-based signing action runs.

The Mac keeps state between runs, and its keychain search list is shared with anything else signing
on it. So that workflow builds a throwaway signing keychain, refuses to start while another deploy
holds the search list, and in an `always()` step puts the list back and removes the keychain, the
provisioning profile and `local.properties`.

## Conventions

- New Kotlin files carry the MIT copyright header block used throughout the repo (present in about
  nine files out of ten; nothing enforces it, so it drifts).
- ktlint via kotlinter, configured in `.editorconfig`: `android_studio` style, 120-column limit,
  function signatures forced multiline at 2+ parameters, `@Composable` exempt from function naming.
  `ignoreLintFailures = false` — lint failures break the build.
- Version catalog (`gradle/libs.versions.toml`) is the only place versions are declared;
  `zzzVersionName` / `zzzVersionCode` there drive Android and desktop packaging. iOS does not read
  them: `CFBundleShortVersionString` / `CFBundleVersion` in `iosApp/iosApp/Info.plist` are bumped by
  hand in the same commit.
- `main` is the development branch, `release/x.x.x` are release branches, and hotfixes pushed to
  `release/**` auto-forward-port to `main` via `.github/workflows/forward-port-hotfix.yml`.
- **Finishing a change: squash merge straight into `main`** — one feature, one clean commit. The
  `squash-merge` skill holds that flow (code review → rebase → gate → squash → push → delete branch).
  Pull requests are reserved for outside contributions; the PR process in
  [CONTRIBUTING.md](CONTRIBUTING.md) is written for contributors, not for the maintainer's own work.
- Commit messages follow Conventional Commits (see [CONTRIBUTING.md](CONTRIBUTING.md)).
