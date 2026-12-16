# 05 — Home: projects, sessions, search, new session

Module: `:feature:home`. Route `Home(serverId)`.

## 1. Layout

Compact: `Scaffold` with `LargeFlexibleTopAppBar` (title = server name, subtitle = connection/
host; navigation icon = server switcher button (`OcAvatar` 32dp) opening `ServerSwitcherSheet`;
actions: `search`, overflow (Settings, Archived sessions, Import session (Exp), Refresh)).
Body `LazyColumn` (with `PullToRefreshBox`, M11):
1. **Needs you** section (only if any): sessions with pending permission/form, `tertiaryContainer`
   cards with request summary and inline quick-answer buttons for permissions (Allow once / Reject).
2. **Running** section: sessions with `session.status` busy — row shows `LoadingIndicator` 20dp + live step text.
3. **Recent sessions**: grouped by day ("Today", "Yesterday", weekday, date) with sticky
   `OcSectionHeader`s; paging (§3.2).
No project cards or project filter on Home. FAB: `ExtendedFloatingActionButton` "New session" (icon `add`)
opens the "Choose a project" sheet: known projects (path hidden when it equals the name), then
"New project folder" → `FilesRoute(picker = true)` starting at the parent of the first project
(else `/`); "Use this folder" creates the session there and opens it. The sheet (title `titleLarge`
with heading semantics, `navigationBarsPadding` and 16dp bottom content padding) lists folder rows
as one connected group of `surfaceContainerHigh` cards (`groupedShape`, 2dp seam, 16dp horizontal
padding) using `OcRow` with a 24dp folder/add badge, single-line name and the canonical path in
monospace `bodyMedium` with middle ellipsis; "New project folder" joins the same group as the last
row with supporting hint. FAB, collapses to FAB on scroll
(`expanded = !listState.isScrollingDown`), M2-like press.
Medium+: list pane = this list (without carousel; projects as a filter chip row), detail pane =
selected session or `OcEmptyState` "Pick a session" with New session button.

## 2. Projects

API: `GET /api/project` (project.list; `archived=true` for the archived sheet), `PATCH
/api/project/{projectID}` (project.update) for rename/icon/commands; events `project.updated`.
Project row/sheet item: avatar (`Project.Icon` url via authenticated Coil fetch, or letter on
`MaterialShapes.Cookie9Sided` with color from id hash), name, worktree/dir (middle-ellipsized),
VCS branch (from `GET /api/vcs?location[directory]=…` lazily). Long-press menu: Rename,
New session here, Archive/Unarchive project, Copy path, Project settings (08 §14).

## 3. Sessions list

### 3.1 Row (`SessionRow`, 72–88dp)
- Leading: project avatar 40dp; overlay badge: running (`LoadingIndicator` 16dp), needs-you
  (`Badge` tertiary), unread (`Badge` dot primary when `time.idle > time.viewed`), failed outcome (`error` dot).
- Headline: `title` or "Untitled session" (italic `onSurfaceVariant`), 1 line.
- Supporting: "*agent* · *model short name* · *relative time*" + child count "· 3 subagents" if `parentID` children exist.
- Trailing: cost (`$0.42`, tnum, `labelMedium`) when > 0.
- Swipe actions (`SwipeToDismissBox`): end→start = Archive (confirm via `OcConfirmDialog`),
  start→end = Pin (`primaryContainer`, `push_pin`). Archiving leaves the list after confirmation;
  unarchiving from the archived list shows a snackbar with Undo that re-archives.
- Long-press: context menu (Rename, Pin/Unpin, Archive, Fork, Move to…, Copy ID, Delete (confirm)).
- Shared element for M1: row `Surface` has `sharedBounds(key = "session-${id}")`.

### 3.2 Data
`GET /api/session?limit=50&order=desc&archived=false[&directory|project|parentID=null]` with
`cursor` paging (Paging 3 `RemoteMediator` writing into Room). Child sessions hidden from the
list (`parentID=null`) and shown nested inside Session (06 §3.7). Pinned = local pref per
server (`pinnedSessionIds`), shown first. Live updates: `session.created/renamed/archived/
unarchived/deleted/moved/forked/usage.updated/viewed`, `session.status`,
`session.execution.*`, `permission.asked/replied`, `form.created/replied/cancelled`.
Active set: `GET /api/session/active` on (re)connect.

### 3.3 Search
`OcSearchBar` (compact: expands full-screen; medium+: docked). Query → `GET /api/session?search=<q>`
(server matches title, `%`/`_` wildcards escaped by us with `\`), debounce 250 ms, min 1 char.
Filters (`FilterChip` row in the search view): Project (menu), Running, Needs you, Archived,
Has subagents. Recent queries (last 8) as suggestions. Results highlight matched substring
(`primary`, `SpanStyle(fontWeight = Bold)`).

## 4. Server switcher sheet
`OcSheet` listing servers (as 04 §4 rows, compact) + "Manage servers". Selecting switches
`activeServerId` and replaces stack with `Home(newId)` (fade-through).

## 5. New session (route `NewSession`)
Compact: full-screen; medium+: `Dialog` 560dp wide.
Sections:
1. **Project** (`OcListItem` with dropdown): recent projects (project.list sorted by last
   session), "Browse folders…" → `FolderPickerSheet` using `GET /api/fs/list?path=` starting
   at server home (`ServerInfo.paths`) with breadcrumbs, plus `GET /api/fs/find?type=directory` search.
2. **Workspace**: `OcButtonGroup` (connected) "Current folder" | "New worktree" | "Existing worktree".
   - New worktree: branch `OutlinedTextField` with suggestions from `GET /api/vcs/branch?search=<q>&limit=20` **(location = project dir)**
     (typing a non-existing name creates a new branch; validated `^[A-Za-z0-9._/-]+$`), optional name →
     `POST /api/worktree` {projectID, from: <project canonical dir>, branch, name?}. Show `LinearWavyProgressIndicator`
     (indeterminate) "Creating worktree… running setup script" (can take minutes). 400 WorktreeError → inline error text.
   - Existing: `GET /api/worktree?projectID=` list.
3. **Agent** chips (from `GET /api/agent?location[directory]=…`, primary agents only; subagents hidden) with agent color avatars.
4. **Model**: `OcModelChip` → Model picker sheet (06 §4.4).
5. **First prompt** `OcComposer` (embedded, full features). Sending creates the session
   (`POST /api/session` {location/directory, agent, model, title?}) then `POST …/prompt`,
   then navigates to Session (replace) with M2 continuing on the new screen.
Empty project state: "Open a folder on the server to start" + Browse.

## 6. Archived & import
- Archived: top-bar Archive action on Home opens an archived-sessions dialog (`GET /api/session?archived=true`),
  listing each session with Unarchive (`PATCH session {archived:false}` per schema of session.update).
  Unarchiving closes the dialog so the "Session unarchived" snackbar with Undo is visible; Undo
  re-archives (`PATCH session {archived:true}`). The dialog has a single Dismiss button and scrolls
  for long lists.
- Import (Exp): system file picker (`application/json`) → `POST /api/experimental/session/import` → open result.
