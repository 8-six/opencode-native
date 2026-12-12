# 03 — Navigation & adaptive layout

Skills: `m3-layout`, `m3-motion` (transitions, predictive back), `m3-components` (navigation).

## 1. Routes (`:core:ui/navigation/Routes.kt`, all `@Serializable data class/object : NavKey`)

| Key | Args | Screen (spec) |
| --- | --- | --- |
| `Onboarding` | — | 04 §2 |
| `ServerList` | — | 04 §4 |
| `ServerEdit` | `serverId: String?` | 04 §5 |
| `PairScan` | — | 04 §3.2 |
| `Home` | `serverId` | 05 |
| `ProjectSessions` | `serverId, projectId` | 05 §3 (filtered) |
| `NewSession` | `serverId, projectId?, directory?` | 05 §5 |
| `Session` | `serverId, sessionId, messageId?` (scroll target) | 06 |
| `SessionPanel` | `serverId, sessionId, panel: PanelKind, arg: String?` | 07 (compact only; medium+ uses pane) |
| `FileViewer` | `serverId, location: String, path: String, line: Int?` | 07 §3.5 |
| `DiffViewer` | `serverId, sessionId?, file: String, mode` | 07 §2.6 |
| `Terminal` | `serverId, location, ptyId` | 07 §5 |
| `Settings` | `serverId?` | 08 §1 |
| `SettingsPage` | `page: SettingsPageKind, serverId?, arg: String?` | 08 §2–22 |
| `IntegrationConnect` | `serverId, integrationId, methodId?` | 08 §3.3 |
| `McpServerEdit` | `serverId, name?` | 08 §9.3 |
| `AutomationEdit` | `serverId, automationId?` | 08 §13.3 |

`PanelKind` = Review, Git, Files, Context, Terminal, Shells, Jobs, Btw, Goal, Details, Media, Artifacts, McpApp.

`Navigator` (in `:core:ui`) wraps the `NavBackStack`: `navigate(key)`, `back()`,
`replaceAll(key)`, `openSession(serverId, id)` (dedupes: if the top is the same session, no-op).

## 2. Adaptive scaffold

Window size classes from `currentWindowAdaptiveInfo()` (`m3-layout`):

| Class (width) | Top-level nav | Home + Session | Panels |
| --- | --- | --- | --- |
| Compact (< 600dp) | none (single stack; Home is root; Settings via top bar) | separate destinations | `ModalBottomSheet` (peek 50%, expand full) or `SessionPanel` route for Terminal/File/Diff |
| Medium (600–839) | `NavigationRail` collapsed (Home, Search, Settings) | `ListDetailPaneScaffold`: sessions list (360dp) + session | sheet (Terminal/Files full route) |
| Expanded (840–1199) | rail | list-detail (list 360dp) | `SupportingPaneScaffold` inside detail: session + panel (360–480dp, user-resizable drag handle) |
| Large/XL (≥ 1200) | `WideNavigationRail` expanded (labels) | list (400dp) + session | supporting pane 480dp default |

- Use Nav3 `ListDetailSceneStrategy` / `SupportingPaneSceneStrategy` from
  `compose-material3-adaptive-navigation3`; entries annotate `metadata = ListDetailSceneStrategy.listPane()` /
  `detailPane()` / `extraPane()`.
- Foldables: in `HALF_OPENED` table-top posture, Session puts transcript on top half and
  composer + docks on bottom half (`TwoPane` split at hinge); book posture → list/detail split at hinge.
- Multi-window & freeform supported (`resizeableActivity=true`), no orientation locks.
- Keyboard/mouse: hover states, right-click context menus on rows (same as long-press menu),
  shortcuts in 06 §8.

## 3. Deep links (manifest intent filters on `MainActivity`)

| URI | Action |
| --- | --- |
| `opencode-native://pair?code=…&url=…[&url=…][&name=…]` | open PairScan confirm with decoded values (04 §3.3) |
| `https://opencode.ai/pair#…` (autoVerify=false, BROWSABLE) | same, parse fragment |
| `opencode-native://server/{serverId}/session/{sessionId}[?message=…]` | open Session |
| `opencode-native://server/{serverId}/new?directory=…` | NewSession |
| Notification `PendingIntent`s | use the same deep links (09 §1.5) |

Unknown server id → ServerList with snackbar "That server isn’t on this device".

## 4. Transitions

- Forward/back: 01 §5.2 (platform-like slide+fade); predictive back via Nav3 default.
- Home → Session on compact: container transform M1 when started from a row; plain forward otherwise.
- Top level (rail destinations): fade-through.
- Settings sub-pages: forward/back.
- Sheets/dialogs: component defaults.

## 5. Back behaviour rules

1. Request dock with unsent typed text → back collapses dock, doesn't navigate.
2. Composer focused with IME up → back hides IME (system default).
3. Expanded panel on compact sheet → collapse to peek, then dismiss.
4. Session on compact → Home. Home → exit (with predictive back-to-home animation).
