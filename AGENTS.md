# opencode-native: agent rules

Native Android client for [opencode](https://opencode.ai) servers. Kotlin, Jetpack Compose,
Material 3 Expressive. `CLAUDE.md` is a symlink to this file; edit this one.

## Read first

- **Product spec:** [`docs/spec/`](docs/spec/README.md) is the source of truth (API reference generated from `docs/spec/api/openapi.json` by `scripts/gen_api_docs.py`) for every screen,
  component, motion, API call and test. Build what it says; when the spec is ambiguous, ask
  and update the spec in the same PR.
- **Skills:** `.agents/skills/material-expressive-skill` (Material 3 Expressive: design, implement,
  modernize and review; Compose recipes in `references/compose-recipes.md`). Load it before designing
  or reviewing UI, and read only the references the task needs.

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

## UI rules (Material 3 Expressive)

Read `docs/spec/01-design-system.md` §10 before any UI work; it is normative (G-R1…G-R5) and
`scripts/audit.sh` enforces the bannable items. MUST use `MaterialTheme.colorScheme/shapes/typography`,
`OcDimens`/`OcSizes` and the shared `Oc*` components. MUST NOT put raw `Color(0x…)`, `RoundedCornerShape(n.dp)`
or numeric `.sp` in `app/` or `feature/`: colours/shapes/type tokens live only in `:core:designsystem` /
`:core:ui` (`ThemeTileLight/Dark`, `successColor`, `changeStatusColor`, `ocMonoFamily()`, `ocCodeStyle()`,
`ocTerminalStyle()`).

- Edge-to-edge: scrolling screens keep content above the navigation bar (`Scaffold` padding or
  `navigationBarsPadding()` + `contentWindowInsets = WindowInsets(0)`; scroll `contentPadding` adds the inset and
  FAB clearance). Text-entry screens add `imePadding()`. Every `OcModalSheet` body applies
  `navigationBarsPadding()` once (the sheet keeps only top/horizontal safe drawing); sheets with fields add
  `imePadding()`.
- Touch targets ≥ 48dp (visual sizes may be smaller only with a 48dp hit area); no fixed heights on text.
  Reduced motion (`LocalReduceMotion`) uses fades/static shapes and the standard motion scheme.
- Components (never call the stock primitive directly): lists `OcRow`/`OcSettingRow` + `groupedShape`/`seam`;
  buttons `OcButton`/`OcIconAction`; menus `OcMenu`/`OcMenuGroup`/`OcMenuItem`/`OcMenuDivider`; dialogs
  `OcConfirmDialog`; top bars `OcTopBar`; sheets `OcModalSheet`; selections `OcChoiceCards`/
  `OcChoiceCardsMultiple`/`OcChoiceRow`/`OcChoiceDropdown`; exclusive filters `OcButtonGroup` (single toggle
  `OcToggleChip`); search `OcSearchField`; page swaps `OcPageHost`/`OcPageTransition`; visibility
  `OcCollapsible`/`OcAnimatedVisibility`; icons `OcIcons`; strings in `strings.xml`.
- Audit bans outside `:core:ui`: `TextButton(`, `ListItem(`, `TopAppBar(`, `AlertDialog(`, `Button(`,
  `OutlinedButton(`, `FilledTonalButton(`, `AnimatedVisibility(`, `FontFamily.Monospace`,
  `DropdownMenu(`, `DropdownMenuPopup(`, `DropdownMenuGroup(`, `DropdownMenuItem(`, `SelectableDropdownMenuItem(`,
  `FilterChip(`, `SegmentedButton(`, `ToggleButton(`, `ButtonGroup(`, `SearchBar(`, `ModalBottomSheet(`,
  `RoundedCornerShape(`, `Icons.`; in `app/`/`feature/`: `Color(0x`, numeric `.sp`.
- Truncation: monospace paths use one-line `MiddleEllipsis`; names/titles/commands use end `Ellipsis` with
  `maxLines`; path/command supporting lines pass `supportingMaxLines = 1`. Respect 200% font scale (no clipping).
- Before commit: `./gradlew format`, `scripts/audit.sh`, and `scripts/check.sh` (or the equivalent
  `formatCheck assembleDebug lintDebug testDebugUnitTest` phases) must be green. Add Robolectric tests for new
  component behavior/colors/insets.

## Tests

- Unit tests (JUnit4 + coroutines-test + Turbine) for every ViewModel and repository.
- Network tests use `MockWebServer` (`mockwebserver3`). Never hit a real server in tests.
- Compose UI tests run on Robolectric (`@Config(sdk = [35])`) with
  `androidx.compose.ui.test.junit4.v2.createComposeRule`.

## Git

Feature branch → PR → squash merge into `main`. Keep CI green; never disable a test to pass.

## Dev environment (mise, dev only)

```bash
mise trust && mise install   # JDK 21 (temurin), Python 3.13, Android cmdline-tools
mise run sdk                 # SDK platform 37.1 + build-tools 37.0.0; writes local.properties
mise run check               # same as CI
mise tasks                   # format, install-debug, api-docs, …
```

CI does not use mise (it uses `.github/actions/setup`). Keep tool versions in `mise.toml` and
`.github/actions/setup/action.yml` in step.

## Emulator (read before starting it)

A careless emulator run crashed the developer's machine once (15 GiB RAM, Gradle daemons hold about 9 GB).
Always use `scripts/emulator.sh`; it refuses to start on low memory and caps the emulator with a cgroup limit.

```bash
./gradlew --stop                          # free the Gradle/Kotlin daemons first (they hold ~4.5 GB each)
scripts/emulator.sh start                 # AVD "quackify", Android 35, headless, 2 cores, 2 GB; ~30 s
./gradlew :app:assembleDebug              # build with the emulator STOPPED if memory is under ~8 GB free
scripts/emulator.sh install && scripts/emulator.sh launch   # launch prints any FATAL EXCEPTION
scripts/emulator.sh shot /tmp/screen.png  # then read the image; the screen is 1080x2400
scripts/emulator.sh stop                  # always stop when done
```

Rules:

- Package id of the debug build is `dev.eightsix.opencode.debug`. Tap with `mise exec -- adb shell input tap X Y`
  (screenshots shown to you may be scaled; the real screen is 1080x2400).
- Never run Gradle and the emulator at the same time when under ~8 GB free (`scripts/emulator.sh status`).
- Do not use `pkill -f` with a pattern that appears in your own command line (it kills your shell); use `[q]emu`-style patterns.
- Other sessions share this Android SDK and the `quackify` AVD; check `scripts/emulator.sh status` before starting.
- If the SDK image is missing, install it once: `sdkmanager "system-images;android-35;google_apis;x86_64"` (3.5 GB).
  A system-images folder with only `vendor.img` and `package.xml` is a broken install: delete that folder, then reinstall.
- Emulator reaches the host at `10.0.2.2`. Do not use the developer's real servers or credentials for tests.

## Background processes (mandatory)

- Always terminate the processes you start yourself, manually and explicitly (kill the PID, or a
  bracketed pattern such as `[o]pencode serve ...`). `--stop`, Gradle `--stop`, or a tool call
  ending does NOT reliably stop them and leaves orphan processes holding RAM and CPU indefinitely.
- After stopping anything you started, verify with `pgrep -af '[p]attern'`; leave nothing orphaned.

## Releases (GitHub Releases only)

| Workflow | Trigger | Output |
| --- | --- | --- |
| `ci.yml` | PRs, pushes to `main` | format + assemble + lint + unit tests; debug APK artifact |
| `nightly.yml` | every push to `main` or manual | rolling `nightly` prerelease: `opencode-native-nightly-<yyyymmdd>-<sha>.apk` (`.nightly` app id); the in-app updater reads its notes (`code N`) |
| `release.yml` | push tag `vX.Y.Z` that is on `main` | GitHub Release `vX.Y.Z` with signed APK + `.sha256`, generated notes |

Cut a release: `git tag v0.1.0 && git push origin v0.1.0`.
Signing secrets (repository → Settings → Secrets and variables → Actions):
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
Never commit the keystore. Local signed build: export `ANDROID_KEYSTORE_PATH` + the three
password/alias variables, then `./gradlew :app:assembleRelease`.
