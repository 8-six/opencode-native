# 11 — Quality: tests, accessibility, performance, security, release

## 1. Definition of done (every PR)
`scripts/check.sh` green (formatCheck, assemble, lint, unit tests) · new strings in resources ·
previews for new components · tests per §2 · spec section cited in PR body · no new lint baseline entries.

## 2. Tests
### 2.1 Unit (JVM)
- Reducers: pure tests for every action/event. ViewModels: `runTest` + `MainDispatcherRule` + Turbine on `state`/`events`, fakes from `:core:testing`.
- Repositories: against `MockWebServer` with recorded fixtures (`core/testing/src/main/resources/fixtures/*.json`) — capture fixtures from a real opencode server via `scripts/record-fixtures.sh` (curl).
- Parsers: pairing links, SSE decoding (every event type has a fixture), push box decryption (test vectors generated with node `crypto` mirroring server `PushCrypto.seal`), diff parser, markdown streaming.
### 2.2 Compose UI (Robolectric)
`androidx.compose.ui.test.junit4.v2.createComposeRule`, `@Config(sdk=[35])`. Each screen: loading, content, empty, error states; key interactions from its spec "Tests" section.
### 2.3 Instrumented (later, CI optional job)
Macrobenchmark (startup, transcript scroll, streaming), Baseline Profile generation module `:baselineprofile`.
### 2.4 Screenshot tests
Compose Preview Screenshot Testing (`com.android.compose.screenshot` plugin) for all `Oc*` components and row types; references committed; CI `validateDebugScreenshotTest`.
### 2.5 Contract test
`ApiCoverageTest`: parses `docs/spec/api/openapi.json`, collects operationIds, asserts each is either annotated `@Operation("<id>")` on an `OpenCodeApi` member or listed in `excluded-operations.txt`.
### 2.6 Fake server
`:core:testing` `FakeOpenCodeServer` (MockWebServer dispatcher) supporting sessions, prompt → scripted SSE event sequences ("happy turn", "permission turn", "form turn", "error turn") for end-to-end ViewModel/UI tests and a debug build flavor `fake` to demo the app without a server.

## 3. Accessibility (`m3-accessibility`)
- TalkBack: every icon button has `contentDescription`; decorative images `null`; headings marked; custom actions on rows; live regions per 06 §10.
- Targets ≥ 48dp; focus order logical; keyboard navigation (Tab/arrows) through all controls; visible focus indicators.
- Contrast: all text ≥ 4.5:1 (checked in screenshot tests with high contrast scheme); font scale 200% layouts tested.
- Reduced motion respected (01 §5.1). Accessibility Scanner clean on main screens (manual checklist in PR template).

## 4. Performance budgets
Cold start to first frame < 600 ms (Pixel 6a, baseline profile); Home interactive < 1 s with cache.
Session open (cached) < 300 ms to content; transcript scroll 0 janky frames over 1,000 messages (p95 frame < 12 ms).
Streaming: ≤ 1 recomposition of the streaming row per frame; Room writes batched ≤ 10/s per session.
Memory: < 200 MB with 5 watched sessions. APK < 20 MB (R8 full mode, resource shrinking).
Battery: background sync off ⇒ zero background wakeups; sync service only while sessions run.

## 5. Error copy table (excerpt; full in `:core:ui/res/values/strings_errors.xml`)
| AppError | Copy |
| --- | --- |
| Network | "Couldn’t reach the server. Check your connection." |
| Unauthorized | "Sign in again to continue." |
| Forbidden | "This server doesn’t allow that." |
| NotFound(Session) | "This session was deleted." |
| Conflict(SessionBusy) | "The agent is busy. Try again when it stops." |
| Unavailable | "The server is starting up. Try again in a moment." |
| Provider(rate_limit) | "Rate limited by the provider. Try again later." |
| Provider(authentication) | "The provider rejected the API key. Check Providers." |
| Unsupported | (feature hidden; no copy) |

## 6. Security & privacy
- Secrets only in `SecretStore`; `android:allowBackup="false"`; `dataExtractionRules` exclude everything.
- Cleartext allowed (LAN servers) but warned (04 §5); certificate pinning not used (self-hosted); support user-added CAs via `network_security_config` `<certificates src="user"/>` in base-config (documented risk).
- `FLAG_SECURE` optional setting "Hide content in recents".
- WebViews (artifacts, MCP apps, mermaid): JS only where required, no file access, `safeBrowsing` on, no `addJavascriptInterface` except the MCP bridge with origin checks.
- Credentials page reveal gated by device credential.

## 7. Release
- Distribution: **GitHub Releases only** (no Play Store). Build types: `debug` (`.debug` suffix), `nightly` (`.nightly` suffix, "OpenCode Nightly", R8, signed), `release`. A `fake` demo flavor may be added for debug only.
- Versioning: `versionCode` = `git rev-list --count HEAD`; `versionName` = tag without `v` (release) or `nightly-YYYYMMDD-<sha>`.
- Workflows: `ci.yml` (PRs + main), `nightly.yml` (03:17 UTC rolling `nightly` prerelease when main changed), `release.yml` (tag `vX.Y.Z` on main → GitHub Release with APK + SHA-256). Signing from repo secrets (AGENTS.md › Releases).
- Dependency updates: Renovate config (`renovate.json`) grouping AndroidX/Compose/Kotlin.

## 8. Acceptance checklist (v1.0)
1. Pair with QR, LAN URL and password; reconnect after network switch.
2. Create session in new worktree; send prompt with image + @file + subagent mention; watch streaming with tools; stop; steer while busy; queue and reorder/cancel.
3. Answer permission (once/always/reject+message) from dock and from notification; answer question form from notification inline.
4. Review: turn diff, uncommitted, branch; comment on a line to the agent; init git on a non-repo.
5. Files: browse, find, open code/image/markdown, edit & save (Exp).
6. Terminal: create, type with extra keys, resize on rotate, reconnect without duplicate output.
7. Revert stage/undo/commit; fork; compact; rename; archive; delete; move to worktree.
8. Providers: connect via API key and OAuth (code + auto); MCP add/connect/sign-in; plugin update.
9. Goal set/pause/resume/clear; /btw answer; context usage ring + breakdown.
10. Tablet: list-detail + supporting pane; foldable table-top; keyboard shortcuts.
11. TalkBack walkthrough of Home → Session → Permission; font scale 200%; reduced motion.
12. Background sync notifications (permission, question, finished, failed) with actions; OpenTunnel remote address pairing.
