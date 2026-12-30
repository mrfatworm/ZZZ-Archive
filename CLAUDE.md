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
repo, whose `Sync R2.yml` workflow publishes `main` as `Live/` and `dev` as `Dev/` in a Cloudflare
R2 bucket. The build variant picks the folder, and `zzz.assetHost` in `gradle.properties` is the
bucket's custom domain. `ZzzConfig.API_URL` / `ASSET_URL` are generated from the two by the
BuildConfig plugin in `composeApp/build.gradle.kts`. Image URLs are built only through
`assetUrl(path)` in `network/AssetUrl.kt`, so the host lives in one place. Cloudflare does not cache
the JSON, so a push shows up at once; an image replaced under the same name can take a day.

While `zzz.assetHost` is blank the app reads the same files through jsDelivr's GitHub CDN
(`cdn.jsdelivr.net/gh/…@<branch>`), as every release before the move does. The repo is over
jsDelivr's 50 MB limit, so it answers 403 now and then, mostly right after a push. It also caches a
branch for hours, and the asset repo has to purge the changed paths. Not
`raw.githubusercontent.com` in either case: it throttles large files.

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

All five are `workflow_dispatch` only, run against a `release/x.x.x` branch: Google Play, the
GitHub Release APK, TestFlight, the Mac App Store and the Microsoft Store. The two desktop ones list
the secrets they need in their header comment.

### Versioning

`zzz.version` in `gradle.properties` is the one version name. The root `build.gradle.kts` validates
it and hands it to every module through `extra`, the iOS lane and `package-msix.ps1` read the same
line, and `Info.plist` takes it from the `MARKETING_VERSION` build setting the lane passes. It is in
`gradle.properties` rather than the version catalog because a catalog entry cannot be overridden
with `-P`.

The build number is not in the repository. `.github/actions/resolve-version-code` asks the remote
for the highest `live_<platform>/N` tag, adds one, and the workflow passes it on
(`-Pzzz.versionCode=N`, or `ZZZ_VERSION_CODE` for the iOS lane). The tag is pushed back only after
the upload succeeded, so a failed run reuses its number. Counters are per platform; the two Android
workflows share one and each take a number.

`zzz.versionCode=99999` in `gradle.properties` is not a counter and is never bumped: it is only
what a local build gets, high enough that a development build always installs over a store build.
The cost is that a build carrying it must never be uploaded by hand, because a store would accept
99999 and then reject every CI build after it. The counters start above 16, the last number
assigned by hand, which is a constant in the action.

Two limits follow from the stores, not from the workflows:

- A macOS build number has to rise across versions, not only within one, which is why
  `packageBuildVersion` is set at all: Compose would otherwise reuse the version name.
- An MSIX version is `zzz.version` plus `.0`, because the Store reserves the fourth segment. The
  Windows counter exists only to tag what was submitted, and the same `zzz.version` goes into the
  Microsoft Store once. A hotfix needs a new version name there, where the other stores take a new
  build number.

A build run straight from Xcode shows the placeholder numbers in `project.pbxproj`; only
`fastlane beta` sets the real ones.

The four store deploys end with a Discord notification, skipped when `DISCORD_WEBHOOK_URL` is not
set. Its release notes are the `release-notes` input, or else the commit subjects since that
platform's previous tag with the types a user never notices filtered out
(`.github/actions/resolve-release-notes`). That needs history, which is why those workflows check
out with `fetch-depth: 0`; the counter itself asks the remote and does not.

### Runners

The TestFlight and Mac App Store deploys run on a **self-hosted** runner, the maintainer's own Mac.
That is safe in a public repository only because they are `workflow_dispatch`: a fork pull request
runs the workflow file from the pull request, so anything triggered by `pull_request` must stay on
GitHub's runners. The two Android deploys stay on `ubuntu-latest`, which is free here and is the
only place their Docker-based signing action runs, and the Microsoft Store deploy on
`windows-latest`.

TestFlight checks `MIN_XCODE_VERSION` instead of selecting an Xcode. The Mac App Store deploy has no
such check, because it does not depend on the Xcode version: a jpackage app's main executable is the
JDK's launcher, so the machine's SDK does not end up in the product. It does need an arm64 Mac,
because the build takes only that architecture's native libraries out of their jars.

### Desktop packaging

Mac App Store: `packagePkg -PmacOsAppStoreRelease=true` signs with the two `3rd Party Mac Developer`
certificates and embeds a provisioning profile from `desktopApp/config/macos/`. The profiles are
gitignored and restored from a secret; the two entitlements files beside them are tracked. A profile
expires after a year and still packages fine when expired, so the workflow checks the date before it
builds, and compares the bundle id, version and build number of the finished app before it uploads.

Compose builds that `.pkg` in two jpackage runs, and its 1.13.0 plugin passes `--resource-dir` only
to the first, so `desktopApp/build.gradle.kts` adds it to the second. Without it the installer
carries jpackage's own minimum system version, 10.11, beside the app's 12.0, and App Store Connect
rejects an upload whose two values differ (90264) after packaging and signing have both succeeded.
The 1.12 plugin the project is on passes it by itself and the extra copy is harmless; it stays for
the next upgrade. The workflow compares the two values before it uploads.

A sandboxed app cannot load a native library it unpacked itself: the copy is quarantined, Gatekeeper
refuses it, and the user gets a malware warning about a `jna….tmp` file. So the Mac App Store build
ships SQLite's and JNA's inside the app, where they are signed with it, and
`configureSandboxedNativeLibraries` in `Main.kt` points each library there. Both are extracted from
their jars at build time (`macAppStoreResources`) rather than committed, so each matches the classes
that load it: a committed copy goes stale at the next dependency bump, and JNA rejects a native
library of another version than its jar. A dependency that brings its own native library needs the
same treatment, and the workflow checks both signatures before it uploads.

Microsoft Store: `desktopApp/msix/package-msix.ps1` turns the `createDistributable` app-image into
an MSIX with `makepri` and `makeappx`, with no MSI and no MSIX Packaging Tool. The package is
unsigned, because the Store signs what it publishes. `AppxManifest.xml` carries the identity of the
package already in the Store, which is what makes an upload an update of it; those values are public
in the Store catalog. Keep the script ASCII-only: Windows PowerShell 5.1, which it needs for
`System.Drawing`, reads a BOM-less script in the ANSI codepage.

The Windows deploy goes to a **package flight** by default (`target: flight`, the flight named by the
`WINDOWS_FLIGHT_ID` repository variable), so only the test group gets the package. Running the
workflow with `submission: list-flights` prints each flight's ID. Once it checks out, the flight's
package is copied into the public submission and submitted by hand in Partner Center; that step does
not come back through the workflow, which is why the `live_windows/N` tag is pushed when the flight
ships. A new flight's first submission has to be made by hand as well:
`msstore publish` starts by deleting the pending submission, and a flight that has never published
disappears with it.

A submission created through the Store API must not be touched in the Partner Center dashboard, not
even to submit it: after that the API can no longer change or commit it. Release a draft with
`msstore submission publish <productId>`.

### The self-hosted Mac

The Mac keeps state between runs, and its keychain search list is shared with anything else signing
on it. So each of the two workflows builds a throwaway signing keychain, refuses to start while
another deploy holds the search list, and in an `always()` step puts the list back and removes the
keychain, the provisioning profiles and `local.properties`. That block is the same in both files;
change them together.

## Conventions

- New Kotlin files carry the MIT copyright header block used throughout the repo (present in about
  nine files out of ten; nothing enforces it, so it drifts).
- ktlint via kotlinter, configured in `.editorconfig`: `android_studio` style, 120-column limit,
  function signatures forced multiline at 2+ parameters, `@Composable` exempt from function naming.
  `ignoreLintFailures = false` — lint failures break the build.
- Version catalog (`gradle/libs.versions.toml`) is the only place dependency versions are
  declared. The app's own version is `zzz.version` in `gradle.properties`, for every platform, and
  build numbers come from git tags; see [Versioning](#versioning).
- `main` is the development branch, `release/x.x.x` are release branches, and hotfixes pushed to
  `release/**` auto-forward-port to `main` via `.github/workflows/forward-port-hotfix.yml`.
- **Finishing a change: squash merge straight into `main`** — one feature, one clean commit. The
  `squash-merge` skill holds that flow (code review → rebase → gate → squash → push → delete branch).
  Pull requests are reserved for outside contributions; the PR process in
  [CONTRIBUTING.md](CONTRIBUTING.md) is written for contributors, not for the maintainer's own work.
- Commit messages follow Conventional Commits (see [CONTRIBUTING.md](CONTRIBUTING.md)).
