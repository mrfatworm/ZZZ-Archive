# Contributing to ZZZ Archive

Thank you for your interest in contributing to ZZZ Archive! This document provides guidelines and
instructions for contributing to this Kotlin Multiplatform project.

## Table of Contents

- [Getting Started](#getting-started)
- [Development Environment](#development-environment)
- [Code Quality Standards](#code-quality-standards)
- [Branch Strategy](#branch-strategy)
- [Pull Request Process](#pull-request-process)
- [Project Structure](#project-structure)
- [Architecture Guidelines](#architecture-guidelines)
- [Testing](#testing)
- [Commit Guidelines](#commit-guidelines)

## Getting Started

### Prerequisites

- **Android Studio** - Recommended IDE with Kotlin Multiplatform support
- **XCode** - Recommended IDE with Kotlin Multiplatform support
- **Git** - Version control

### Fork and Clone

1. Fork the repository on GitHub
2. Clone your fork locally:
   ```bash
   git clone https://github.com/YOUR_USERNAME/ZZZ-Archive.git
   cd ZZZ-Archive
   ```
3. Add the upstream repository:
   ```bash
   git remote add upstream https://github.com/mrfatworm/ZZZ-Archive.git
   ```

## Development Environment

### Local Setup

1. **Build the project**:
   ```bash
   ./gradlew build
   ```

2. **Run on Desktop**:
   ```bash
   # Regular run
   ./gradlew :desktopApp:run
   
   # Hot reload development
   ./gradlew :desktopApp:hotRun
   ```

## Code Quality Standards

### Kotlin Code Style Check

This project uses [kotlinter](https://github.com/jeremymailen/kotlinter-gradle) for Kotlin code
style enforcement. Before submitting a PR, ensure your code passes the style checks:

#### Check Code Style

```bash
./gradlew lintKotlin
```

#### Auto-fix Code Style Issues

```bash
./gradlew formatKotlin
```

### Code Style Guidelines

- **Kotlin**: Follow official Kotlin coding conventions
- **Compose**: Material 3 components, styled through the app's own `AppTheme` (`AppTheme.colors`,
  `.typography`, `.spacing`, …) — never `MaterialTheme` colors or typography
- **Architecture**: Follow MVI (Model-View-Intent) pattern
- **Naming**: Use descriptive names for classes, functions, and variables
- **Comments**: Document complex business logic and platform-specific code

## Branch Strategy

This project follows a GitFlow-style model with two long-lived branch roles:

| Branch          | Role                                                                          |
|-----------------|-------------------------------------------------------------------------------|
| `main`          | Development branch and default base — all feature work merges here.           |
| `release/x.x.x` | Release branch for a shipped version, cut from `main` after the version bump. |

- **Feature branches** (`feature/xxx`, `fix/xxx`, `refactor/xxx`) branch off `main` and merge
  back into `main` with **Squash and merge**, keeping one clean commit per change.
- **Releasing**: bump `zzz.version` in `gradle.properties` on `main` first, then cut
  `release/x.x.x` from `main`. The deploy workflows (Google Play, TestFlight, Mac App Store,
  Microsoft Store, GitHub Release APK) are manual only: run them from the Actions tab (or
  `gh workflow run <file> --ref release/x.x.x`) against the release branch. Build numbers are not
  in the repository: each deploy takes the next one from the `live_<platform>/N` git tags and pushes
  the tag back once the upload succeeded, so a hotfix on a release branch redeploys as it is. The
  Microsoft Store is the exception, since an MSIX version is the version name itself: a hotfix
  there needs a new `zzz.version`.
- **Hotfixes** for a shipped version are committed on that version's `release/x.x.x` branch.
- **Hotfixes forward-port automatically**: a push to `release/**` runs
  `.github/workflows/forward-port-hotfix.yml`, which cherry-picks the new commits onto `main` and
  opens a PR — a draft PR carrying the unresolved conflict when the cherry-pick conflicts. A fix
  that never gets back to `main` is silently reverted by the next release cut from `main`, and only
  users on that version ever hit it. Mark commits that should not flow back (version bumps, release
  notes) with `[no-forward-port]` in the commit message.
  *Maintainer setup*: the workflow needs a `FORWARD_PORT_TOKEN` secret (a PAT with `contents` and
  `pull_requests` write access); `GITHUB_TOKEN` is not usable because the PRs it opens would not
  trigger CI.
- **CI** (`on_push_and_pr.yml`) runs lint and unit tests on pushes to `main` / `release/**` and on
  PRs targeting either.

## Pull Request Process

### Before Submitting a PR

1. **Create a feature branch**:
   ```bash
   # Base on "main" branch
   git switch main && git pull
   git switch -c feature/your-feature-name
   ```

2. **Make your changes** following the project's architecture and coding standards

3. **Run code quality checks**:
   ```bash
   # Check Kotlin style
   ./gradlew lintKotlin
   
   # Auto-fix style issues
   ./gradlew formatKotlin
   
   # Run tests
   ./gradlew :composeApp:testAndroidHostTest :composeApp:desktopTest

   # On macOS, after touching commonMain or commonTest: the JVM accepts code Kotlin/Native rejects
   ./gradlew :composeApp:compileTestKotlinIosSimulatorArm64
   ```

4. **Test on multiple platforms**:
    - Android (if applicable)
    - Desktop
    - iOS (if applicable)

5. **Commit your changes**:
   ```bash
   git add .
   git commit -m "feat: your feature description"
   ```

6. **Push to your fork**:
   ```bash
   git push origin feature/your-feature-name
   ```

### CI Checks

The CI workflow will automatically run:

- `lintKotlin` - Kotlin code style checks
- `:composeApp:testAndroidHostTest` and `:composeApp:desktopTest` on Linux
- `:composeApp:iosSimulatorArm64Test` on macOS

Only PRs that pass all checks will be considered for merging.

## Project Structure

```
composeApp/src/
├── commonMain/          # Shared code for all platforms
│   ├── kotlin/
│   │   ├── di/         # Dependency injection modules
│   │   ├── feature/    # Feature modules (MVI architecture)
│   │   ├── database/   # Room database setup
│   │   ├── datastore/  # DataStore preferences
│   │   ├── network/    # Ktor networking
│   │   ├── ui/         # Shared UI components
│   │   └── utils/      # Common utilities
├── commonTest/          # Every test, run on all three platforms
├── androidMain/         # Android-specific code
├── iosMain/            # iOS-specific code
└── desktopMain/        # Desktop-specific code

androidApp/  desktopApp/  iosApp/   # Thin platform shells: entry point, packaging
```

## Architecture Guidelines

### MVI (Model-View-Intent) Architecture

Each feature should follow the MVI pattern:

```kotlin
// Model - State classes
data class FeatureState(
    val data: List<Item> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

// Intent - Action classes
sealed interface FeatureAction {
    data class ClickItem(val id: Int) : FeatureAction
    data object Refresh : FeatureAction
}

// ViewModel - Business logic
class FeatureViewModel(
    private val useCase: FeatureUseCase
) : ViewModel() {
    private var _uiState = MutableStateFlow(FeatureState())
    val uiState = _uiState.asStateFlow()

    fun onAction(action: FeatureAction) {
        when (action) {
            // Handle actions
        }
    }
}
```

### Feature Module Structure

```
feature/
├── feature_name/
│   ├── components/     # Shared UI Components
│   ├── data/           # Data layer (Repository, Database, Network)
│   ├── domain/         # Business logic (Use Cases)
│   ├── presentation/   # UI layer (ViewModel, Screen)
│   └── model/          # Data models and state
```

### Dependency Injection with Koin

- Use `koinViewModel()` for ViewModels in Compose
- Define modules in `di/` (`RepositoryModule.kt`, `UseCaseModule.kt`, `ViewModelModule.kt`, …)
- Platform-specific modules for each target

## Testing

### Unit Tests

```bash
# Every test lives in commonTest; this runs it as an Android host test
./gradlew :composeApp:testAndroidHostTest

# The same tests on the desktop JVM target
./gradlew :composeApp:desktopTest

# The same tests on the iOS simulator (macOS only)
./gradlew :composeApp:iosSimulatorArm64Test

# A single test class or method
./gradlew :composeApp:desktopTest --tests "*AgentsListUseCaseTest*"
```

### Test Guidelines

- Put tests in `commonTest` — Repository, UseCase, mapper and ViewModel alike
- No mocking library: reuse the hand-written `Fake*` classes next to the tests, or add one
- ViewModel test classes extend `MainDispatcherTest`
- Test MVI state transitions
- Test error handling scenarios

## Commit Guidelines

We follow [Conventional Commits](https://www.conventionalcommits.org/) specification:

### Format

```
<type>[optional scope]: <description>

[optional body]

[optional footer(s)]
```

### Types

- `feat`: New feature
- `fix`: Bug fix
- `docs`: Documentation changes
- `style`: Code style changes (formatting, etc.)
- `refactor`: Code refactoring
- `test`: Adding or updating tests
- `chore`: Maintenance tasks

### Examples

```bash
git commit -m "feat: Add agent detail screen"
git commit -m "fix: Resolve navigation issue in main screen"
git commit -m "docs: Update contributing guidelines"
```

## Getting Help

- **Issues**: Check existing issues or create a new one
- **Discussions**: Use GitHub Discussions for questions
- **Documentation**: Refer to project documentation and comments

## Code Review Process

1. **Automated Checks**: CI must pass all checks
2. **Code Review**: At least one maintainer must approve
3. **Testing**: Changes must be tested on relevant platforms
4. **Documentation**: Update docs if needed

## License

By contributing to ZZZ Archive, you agree that your contributions will be licensed under the same
license as the project.

---

Thank you for contributing to ZZZ Archive! 🎮
