# opencode-native: agent rules

Native Android client for [opencode](https://opencode.ai) servers. Kotlin, Jetpack Compose,
Material 3 Expressive. `CLAUDE.md` is a symlink to this file; edit this one.

## Read first

- **Product spec:** [`docs/spec/`](docs/spec/README.md) is the source of truth (API reference generated from `docs/spec/api/openapi.json` by `scripts/gen_api_docs.py`) for every screen,
  component, motion, API call and test. Build what it says; when the spec is ambiguous, ask
  and update the spec in the same PR.
- **Skills:** `.agents/skills/` (Material 3 for Android: theming, color, typography, shape,
  elevation, icons, motion, interaction, layout, components, accessibility, content design).
  Load the matching skill before designing or reviewing UI. `.claude/skills` is a symlink to it.

## Toolchain

JDK 21, Gradle 9.8 (wrapper), AGP 9.4, Kotlin 2.4, compileSdk 37.1, minSdk 29, targetSdk 37.
Every version lives in `gradle/libs.versions.toml`; never hard-code coordinates in a module.
Shared build config lives in `build-logic/convention` plugins:

| Plugin id | Use for |
| --- | --- |
| `opencode.android.application` | `:app` |
| `opencode.android.library` | plain Kotlin/Android libraries (no Compose): `:core:model`, `:core:network` |
| `opencode.android.library.compose` | libraries with UI: `:core:designsystem` |
| `opencode.android.feature` | `:feature:*` modules (Compose + Hilt + core deps + Nav3) |
| `opencode.android.hilt` | Hilt + KSP |
| `opencode.spotless` | root only: ktlint + Spotless |

## Commands

```bash
./gradlew format          # ktlint -F (with Compose rules) + spotlessApply (xml/md/yml/toml)
./gradlew formatCheck     # what CI runs for style
scripts/check.sh          # formatCheck + assembleDebug + lintDebug + testDebugUnitTest
scripts/check.sh :core:network
```

Run `./gradlew format` before every commit. CI (`.github/workflows/ci.yml`) runs `formatCheck`
and `assembleDebug lintDebug testDebugUnitTest` on every PR and push to `main`.

## Architecture (summary; details in docs/spec/02-architecture.md)

- **MVI + ViewModel.** Each screen: `XxxUiState` (immutable data class), `XxxAction`
  (sealed interface of user intents), `XxxEvent` (one-shot effects via `Channel`),
  `XxxViewModel` exposing `StateFlow<XxxUiState>` and `fun onAction(action)`.
  Screens are `XxxRoute` (collects VM) + stateless `XxxScreen(state, onAction)`.
- **Hilt** for DI, **Navigation 3** for navigation, **kotlinx.serialization** for JSON,
  **OkHttp** (+ SSE, WebSocket) for transport, **DataStore** for preferences.
- Repositories own data; ViewModels never touch OkHttp. Server events (SSE) are the single
  source of live updates; REST snapshots are authoritative on (re)connect.
- No business logic in composables. No `android.util.Log` outside the logging facade.
- UI text in `strings.xml` (module-prefixed names). Icons are Material Symbols vector drawables
  in `:core:designsystem` (`ic_<name>_24.xml`). Touch targets ≥ 48dp.

## Tests

- Unit tests (JUnit4 + coroutines-test + Turbine) for every ViewModel and repository.
- Network tests use `MockWebServer` (`mockwebserver3`). Never hit a real server in tests.
- Compose UI tests run on Robolectric (`@Config(sdk = [35])`) with
  `androidx.compose.ui.test.junit4.v2.createComposeRule`.

## Git

Feature branch → PR → squash merge into `main`. Keep CI green; never disable a test to pass.
