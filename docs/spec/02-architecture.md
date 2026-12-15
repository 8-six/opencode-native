# 02 — Architecture

## 1. Module graph (final; add modules only in roadmap phase 0 PRs)

```
:app ──► every :feature:*, :core:*
:feature:connect   :feature:home   :feature:session   :feature:review   :feature:files
:feature:context   :feature:terminal   :feature:settings   :feature:system   :feature:voice
   └──► :core:ui ─► :core:designsystem
   └──► :core:data ─► :core:network ─► :core:model
                   ─► :core:database ─► :core:model
                   ─► :core:datastore ─► :core:model
                   ─► :core:common
:core:testing (testImplementation for all): fakes, MockWebServer fixtures, MainDispatcherRule
```

| Module | Plugin | Owns |
| --- | --- | --- |
| `:core:common` | library | `Result`/`AppError`, dispatchers qualifiers (`@IoDispatcher`), `Clock`, `IdGenerator`, `OcLog` facade |
| `:core:model` | library | all `@Serializable` wire models (generated-style from schemas.md) + domain models |
| `:core:network` | library + hilt | `OpenCodeApi` (one method per operationId), `EventStream` (SSE), `PtySocket`, auth interceptor, JSON config, `ServerConnection` |
| `:core:database` | library + hilt + Room | cache of sessions, messages, projects, drafts, outbox (10 §7) |
| `:core:datastore` | library + hilt | Proto/Preferences DataStore: app prefs, server list, per-server prefs; `SecretStore` (Keystore AES-GCM) |
| `:core:data` | library + hilt | repositories (10 §10), `SessionSyncEngine`, `ConnectionManager`, `NotificationRouter` interfaces |
| `:core:designsystem` | library.compose | theme, tokens, `Oc*` components, icons, motions |
| `:core:ui` | library.compose | shared feature UI: `OcMarkdown`, `OcDiffView`, `OcCodeBlock`, `OcTopBar`, `OcConfirmDialog`, `OcSnackbarHost`, `OcDrawer*`, `OcRow`, `OcButton`, `OcChoiceCards`, syntax highlighter, `OcTerminalView` renderer, formatters (time/cost/tokens), `UiText`. `scripts/audit.sh` bans `TextButton`, `ListItem`, `TopAppBar` and `AlertDialog` outside `:core:ui`. |
| `:feature:*` | feature | screens + ViewModels; no cross-feature deps (navigation via keys in `:core:ui` `navigation/Routes.kt`) |
| `:core:testing` | library | test utilities |

Rule: features depend only on `:core:*`. Shared route keys live in `:core:ui/navigation`. The
`:app` module assembles `entryProvider` from each feature's `fun EntryProviderScope<NavKey>.xxxEntries(navigator: Navigator)`.

## 2. MVI contract (every screen)

```kotlin
// feature/session/src/main/kotlin/.../SessionContract.kt
@Immutable data class SessionUiState(...)            // all UI state, immutable, @Immutable/@Stable
sealed interface SessionAction { ... }               // user intents, named in imperative: SendPrompt, Interrupt
sealed interface SessionEvent { ... }                // one-shot: ShowSnackbar, OpenUrl, NavigateTo, Haptic

@HiltViewModel(assistedFactory = SessionViewModel.Factory::class)
class SessionViewModel @AssistedInject constructor(
    @Assisted val key: SessionRoute, private val repo: SessionRepository, ...
) : ViewModel() {
    val state: StateFlow<SessionUiState>   // stateIn(viewModelScope, WhileSubscribed(5_000), initial)
    val events: Flow<SessionEvent>         // Channel(BUFFERED).receiveAsFlow()
    fun onAction(action: SessionAction)
}
```

- `XxxRoute(viewModel)` collects with `collectAsStateWithLifecycle()` and events with
  `ObserveAsEvents(viewModel.events) { … }` (lifecycle-aware, `Dispatchers.Main.immediate`).
- `XxxScreen(state, onAction, modifier)` is stateless and previewable. Sub-composables take the
  minimal slice + lambdas; list rows never take the ViewModel.
- State reduction is in the ViewModel via `_state.update { reducer(it, input) }` with pure
  `reduce` functions in `XxxReducer.kt` (unit tested without coroutines).
- Process death: route keys are `@Serializable NavKey`s (saved by Nav3); transient UI input
  (composer text, scroll anchors) in `SavedStateHandle` or the drafts table.

## 3. DI (Hilt)

- `@Singleton`: `OkHttpClient` (base), `Json`, `AppDatabase`, DataStores, `ConnectionManager`.
- Per server: `ServerScope` objects are created by `ConnectionManager.connection(serverId)`
  (a `ServerConnection` holding an `OpenCodeApi`, `EventStream`, auth) — **not** a Hilt
  component; repositories take `ConnectionManager` and resolve the active connection.
- Bindings for interfaces in `:core:data/di/DataModule.kt`; fakes in `:core:testing` bound via
  `@TestInstallIn`.

## 4. Data flow

```
UI ──onAction──► ViewModel ──► Repository ──► OpenCodeApi (REST)      ──► server
                    ▲              │      └► Room cache (read model)
                    └─ StateFlow ◄─┴── SessionSyncEngine ◄── EventStream (SSE /api/event)
```

- Repositories expose `Flow` from Room (single source for UI) + suspend commands.
- `SessionSyncEngine` applies SSE events to Room (10 §5) and triggers REST refetches on gaps.
- Commands return `OcResult<T>` (`Success`, `Failure(AppError)`); ViewModels map failures to
  `UiText` + snackbar or inline error per screen spec.

## 5. Errors

`AppError` sealed: `Network(cause)`, `Unauthorized`, `Forbidden(message)`, `NotFound(kind)`,
`Conflict(message)` (409, e.g. SessionBusy), `Unavailable` (503), `InvalidRequest(field?, message)`,
`Provider(reason)` (ProviderRequestError reason: authentication|rate_limit|content_filter|
invalid_request|overloaded|provider), `Server(tag, message)`, `Unsupported` (404/501 on Exp
route → hide feature). Mapping from the `_tag` field of error bodies is in
`:core:network/ErrorMapper.kt`; unknown `_tag` → `Server`.
User copy (strings, `common_error_*`): "Couldn’t reach the server", "Sign in again to continue",
"That’s busy right now — try again when the agent stops", etc. Full table in 11 §5.

## 6. Concurrency & lifecycle

- `viewModelScope` for UI work; long-lived sync in `ApplicationScope` (`@ApplicationScope CoroutineScope` = `SupervisorJob + Default`).
- The SSE stream runs while (a) any UI is started, or (b) the foreground sync service runs
  (09 §2). `ProcessLifecycleOwner` STOP → stream closes after 30 s grace unless service active.
- All network on `@IoDispatcher`; JSON decode of large payloads on `Default`.

## 7. Persistence

- DataStore (proto via kotlinx.serialization): `AppPrefs` (appearance, behavior, experimental
  toggles), `ServersPrefs` (list of `ServerProfile`, last active id, per-server last project &
  session, notification levels).
- `SecretStore`: per server password/token (Android Keystore AES-GCM).
- Room `AppDatabase` (10 §7). Cache is per server (column `serverId`); cleared on server removal.

## 8. Logging & diagnostics

`OcLog.d/i/w/e(tag, message)` → Timber-free thin facade writing to Logcat in debug and to an
in-memory ring buffer (2,000 lines) exportable from Settings › About › Diagnostics. Never log
message text, file contents, tokens, passwords, server URLs (use `serverId`), pairing codes.
`StrictMode` on in debug.

## 9. Strings & i18n

All UI copy in `strings.xml` per module, names prefixed (`session_`, `home_`, `settings_`…).
Shared verbs `common_*` in `:core:ui`. Plurals via `<plurals>`. Sentence case everywhere
(`material-expressive-skill`). Error copy uses "Couldn’t …" with typographic apostrophe. RTL supported.
v1 ships English; structure must be translation-ready (no concatenation).

## 10. Dependencies to add to the catalog (phase 0)

Room 2.8 (+ KSP), DataStore 1.3 (`datastore`), Coil 3 (`coil-compose`, `coil-network-okhttp`,
`coil-svg`), `material-kolor` 3.x, CameraX 1.6 + ML Kit barcode (`com.google.mlkit:barcode-scanning`)
for QR, Media3 1.11 (audio/video preview), Glance 1.2 (widgets), WorkManager 2.12 (no Firebase: notifications come from the foreground SSE service, 09 §1), `jlatexmath-android`,
`commonmark-java` 0.24 + GFM extensions, `androidx.browser` (Custom Tabs for OAuth),
`kotlinx-datetime`, `kotlinx-collections-immutable`. Each addition gets a one-line
justification comment in `libs.versions.toml`.
