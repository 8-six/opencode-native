# 07 — Session panels

Modules: `:feature:review` (Review/Git), `:feature:files`, `:feature:context`, `:feature:terminal`
(Terminal, Shells, Jobs), `:feature:session` (/btw, Goal, Details, Media, Artifacts, MCP apps).
All location-scoped calls pass the session's location: query `location[directory]=<session.location.directory>`
(abbreviated "**@loc**" below).

## 1. Panel host

- Compact: `PanelSheet` (`OcSheet`, partially expanded 60%, full on drag/scroll) with a
  `PrimaryScrollableTabRow` of panel tabs at the top (icons + labels; badge counts). Terminal,
  FileViewer and DiffViewer open as full routes from the sheet.
- Medium: same sheet, max width 640dp.
- Expanded+: supporting pane (03 §2) with the same tab row; pane remembers last tab per session.
- Panel visibility: tabs hidden when feature is unsupported (00 §4 gating).
- Order: Review · Files · Context · Terminal · Shells · Jobs (Exp) · /btw · Goal · Details · Media (Exp) · Artifacts (Exp) · Apps (Exp).

## 2. Review (Git)

### 2.1 Header
Branch chip (`account_tree` + `vcs.get` branch.current; tap → branch list sheet from
`GET /api/vcs/branch?search=&limit=50` (read-only list with default/base marked)), base info
(`GET /api/vcs/base` → "vs main (reflog)"), and `OcButtonGroup` mode selector:
**This turn** (session.diff) · **Uncommitted** (`vcs.diff mode=working`) · **Branch** (`mode=branch`, base = vcs.base.ref) · **Committed** (`mode=committed`).
Toolbar: wrap lines toggle (setting), unified/split toggle (≥ 840dp only), "Untracked: files|folders" menu (working mode), refresh.

### 2.2 Data
- This turn: `GET /api/session/{id}/diff?from=<last user msg>&to=<last assistant msg>&context=3`
  (selector chip "Turn ▾" lists user messages to choose a range; "Whole session" = no from/to).
- Others: `GET /api/vcs/diff?mode=…&base=…&context=3&untracked=files` **@loc**.
- File status summary: `GET /api/vcs/status` **@loc** (counts for badge).
- Refresh triggers: `session.step.ended` (files non-empty), `filesystem.changed`, `vcs.branch.updated`, manual pull-to-refresh. Debounce 800 ms.
- `FileDiff.Info.more == true` → after the hunks show a notice row "Diff truncated" with "Open file" (FileViewer).

### 2.3 File list
`LazyColumn` grouped by folder (collapsible folder rows with counts), file rows: status icon
(added `add` success / deleted `delete` error / modified `edit` tertiary), filename (bold) +
dir (muted, middle ellipsis), `+a` (success) `−r` (error) tnum. Tap → expands inline diff
(`OcDiffView`) on compact if file < 300 lines changed, otherwise opens `DiffViewer` route.
Sticky header with totals "12 files · +340 −88".

### 2.4 Comments → agent
Long-press a diff line (or select a line range by dragging the gutter) → "Comment" →
bottom input → sends to the session as a prompt quoting `path:line-range` + snippet + comment;
split-button: Send / Steer / Queue (same semantics as 06 §4.8).

### 2.5 Empty / errors
No VCS (`vcs.get` provider null): `OcEmptyState` "Create a Git repository" — "Track, review and
undo changes in this project" + button → `POST /api/vcs/init` **@loc** (409 already exists → refresh; 501 → hide button).
No changes: "No uncommitted changes yet" / "No branch changes yet". 503 → "Can’t reach this server" retry.

### 2.6 DiffViewer route
Full-screen `OcDiffView` for one file with prev/next file arrows in top bar, hunk navigation
FAB pair (↑↓ small FABs), "Open file" → FileViewer at first changed line.

## 3. Files

### 3.1 Browser
Breadcrumb bar (scrollable `AssistChip`-like segments) + `LazyColumn` of entries from
`GET /api/fs/list?path=<rel>` **@loc** (directories first, alphabetical; hidden files toggle
in overflow). Row: `folder`/file-type icon (by extension), name, changed indicator dot if in
vcs.status. Tap folder → push path (lateral slide); tap file → FileViewer.
View mode `OcButtonGroup`: Tree | Changed only (vcs.status list).
Current build (`FilesScreen.kt`): `OcSearchField` + `OcButtonGroup` All/Changed in a sticky header on the
background; top-right actions use tonal `OcIconAction`/`OcDrawerMenu` containers (refresh tonal); tree rows and
search results are cards in `surfaceContainerLow` with `groupedShape` per contiguous sibling run, 2dp seam, 16dp
horizontal padding, 48dp minimum row height and `secondaryContainer` when selected; the tree, preview content and
picker use explicit navigation-bar insets (`navigationBarsPadding`) so the last row stays above the system bar. The
Changed list wraps each file row + inline `OcDiffView` (old/new line-number gutter) in the same grouped tonal cards
with horizontal padding; the diff itself is a `surfaceContainerLowest` `small` card.

### 3.2 Find
Search field → `GET /api/fs/find?query=<q>&limit=50[&type=file]` **@loc**, debounce 200 ms;
results show path with matched chars highlighted (client-side fuzzy match highlight).

### 3.3 Open from transcript
Any path chip in tool rows/markdown → FileViewer(location, path, line).

### 3.4 Mention into composer
Row long-press → "Mention in prompt" (adds `@path` chip to the session composer) / "Copy path".

### 3.5 FileViewer route
- Fetch `GET /api/fs/read/<path>` **@loc** with `If-None-Match` (ETag cache in OkHttp disk cache 50 MB).
- Text (by mime or UTF-8 sniff, ≤ 2 MB): `OcCodeBlock` full-screen variant with line numbers,
  syntax highlighting, soft-wrap toggle, find-in-file (top search, highlights, ↑↓), go-to-line,
  scroll to `line` with highlight. > 2 MB: Range-request first 256 KB (`Range: bytes=0-262143`) + "Load more".
- Images: zoomable (`Modifier.zoomable` pinch/double-tap; Coil); SVG via coil-svg.
- Markdown files: rendered by the chat `OcMarkdown` engine with a Rendered/Source toggle in the
  top bar (Source shows `OcCodeBlock` mono text with line numbers).
- PDF: render with `PdfRenderer` after download to cache. Audio/video: Media3 player.
- Other binary: file card (size, mime) + "Save to device" (SAF CreateDocument) + "Share".
- Top bar actions: Copy path, Share, Open in Review (if changed), Edit (Exp, §3.6).
- Live: `POST /api/experimental/fs/watch` {path} on open (Exp) and `filesystem.changed` events
  → banner "File changed on server" + Reload; `DELETE /api/experimental/fs/watch` on close.

### 3.6 Quick edit (Exp: requires experimental.fs.write)
Edit toggles a plain `BasicTextField` editor (mono, line numbers, undo/redo via
`TextFieldState.undoState`), Save → `POST /api/experimental/fs/write?path=<abs>` octet-stream
body; conflict guard: before save re-fetch ETag; if changed → dialog "File changed on server" (Overwrite | Reload).

## 4. Context

### 4.1 Usage card
`OcTokenRing` (96dp) = last step input tokens / model `limit.context`; center "42%".
Rows: Model, Context limit, Total tokens, Input, Output, Reasoning, Cache read/write, Total cost,
Messages (user/assistant counts), Created, Last activity — from `Session.Info` + messages.
Buttons: "Compact now" (06 §2.2), "Export" (Exp).

### 4.2 Breakdown (Exp: contextUsage)
`GET /api/experimental/session/{id}/context/usage?topItems=12` → stacked horizontal bar of
`buckets` (system, tools, messages, media, …: colors from a fixed 8-color harmonized palette,
legend below with tokens & %), list of top items (kind, label, tokens) tappable to jump to message.
Steps chart: small bar chart of `steps` (tokens per step) using Canvas (load `dataviz`-style rules: no gridline clutter, tnum labels).

### 4.3 Raw context (Exp)
"Raw messages" → `GET /api/experimental/session/{id}/context/raw?includePrompt=false` (and `GET /api/session/{id}/context` for messages after last compaction) shown as collapsible JSON viewer (`JsonTree` composable in `:core:ui`), copy-all.

### 4.4 Event log (Exp, developer setting)
`GET /api/experimental/session/{id}/log?follow=true` streamed (NDJSON/SSE per response) into a virtualized list with type filter chips.

## 5. Terminal (PTY)

### 5.1 List
Terminal tab shows PTYs `GET /api/pty` **@loc** (title, command, status running/exited + exit
code). FAB-small "New terminal" → `POST /api/pty` **@loc** {cwd: session dir, title: "Terminal N"} → open.
Row menu: Rename (`PUT /api/pty/{id}` {title}), Close (`DELETE`). Events `pty.created/updated/exited/deleted`.

### 5.2 Connect
1. `POST /api/pty/{id}/connect-token` header `x-opencode-ticket: 1` **@loc** → `{ticket}`.
2. OkHttp WebSocket `GET /api/pty/{id}/connect?location[directory]=…&cursor=-1&ticket=<t>` (scheme ws/wss of activeUrl). First connect uses `cursor` omitted (replay all, capped by server); reconnects pass last received byte offset.
3. Frames: server text/binary frames = output bytes (UTF-8 stream; decode with a streaming
   decoder); client sends keystrokes as text frames. Resize → `PUT /api/pty/{id}` {size:{rows, cols}} debounced 150 ms.
4. Reconnect with backoff (10 §4) — never replay duplicated output (track cursor).

### 5.3 `OcTerminalView`
VT100/xterm emulation: use `com.termux:terminal-emulator` (Apache 2.0, vendored module
`:core:terminal` if not on Maven) for the emulator state; rendering in Compose `Canvas` with JetBrains Mono
at user font size (8–24sp, pinch to zoom). 256 colors + truecolor mapped to a terminal palette
derived from the color scheme (dark/light), cursor block blinking (respect reduced motion), selection by long-press-drag, copy/paste menu, URL detection (tap opens).
Extra keys bar above IME (horizontally scrollable `FilledTonalIconButton`s, 40dp): Esc, Tab,
Ctrl (sticky toggle), Alt (sticky), ↑ ↓ ← →, |, ~, /, -, Home, End, PgUp, PgDn. Hardware keyboard fully supported.
Route `Terminal` is full-screen immersive option (hide system bars toggle).

### 5.4 Persistent terminals (Exp)
If `experimental.persistentPty.list` works: section "Session terminals" (`GET /api/experimental/session/{id}/terminal`),
create (`POST …/terminal` {title, args:[], env:{}}), connect via `POST /api/experimental/persistent-pty/{id}/connect-token`
then WS `…/connect?role=controller&input_protocol=1&cursor=<n>&ticket=`; "Watch only" uses `role=observer`.
Snapshot (`GET …/snapshot`) used for instant first paint before WS replay. Rename/resize via `PUT`, remove via `DELETE`.
"Agent's terminal" quick view: `GET /api/experimental/session/{id}/terminal/read?lines=200`.

## 6. Shells & Jobs

### 6.1 Shells list
`GET /api/shell` **@loc** (running only) + `shell.created/exited/deleted` events + shell rows from
transcript history. Row: `$ command`, cwd, elapsed timer, status chip. Tap → ShellOutput.
### 6.2 ShellOutput
Pages `GET /api/shell/{id}/output?cursor=<n>&limit=65536` until `cursor == size`; while running,
poll every 1 s (stop on `shell.exited`). Mono `LazyColumn` of lines, auto-follow tail, "Kill" (`DELETE /api/shell/{id}`, confirm).
### 6.3 Run command
"Run…" → dialog with command + cwd (default session dir) + timeout (s) → `POST /api/shell`.
### 6.4 Jobs (Exp)
`GET /api/experimental/job?sessionID=<id>&descendants=true` + `experimental.job.updated`:
list by kind (shell/subagent/image/video/codemode) with status; running jobs have Cancel
(`POST /api/experimental/job/{id}/cancel`). Subagent jobs link to child session.

## 7. /btw (side question)
Panel with a chat-like list of Q/A for this session (local only, Room `btw` table). Input
field → `POST /api/session/{id}/generate` {prompt: "<instructions>\n\n<question>"} where
instructions = "Answer the side question briefly using the conversation so far. Do not call tools." (string resource `btw_instructions`, not translated).
Response `SessionGenerateResponse.data` text rendered with OcMarkdown; actions Copy, Retry,
"Send to session" (prefills composer). Errors: "Couldn’t answer that question" + Retry; empty → "The model replied without any text."
Composer `/btw q` routes here and opens the panel.

## 8. Goal, Details, Instructions, Environment

### 8.1 Goal
Read: `POST /api/rpc/opencode.goal/get` **@loc** {input: {sessionID}} → `Goal.State | null`
(id, objective, status active|paused|complete, reason?, rounds, maxRounds, stalls?, updatedAt).
Live: SSE `V2Event.rpc` with rpc `opencode.goal` event `changed` {sessionID, goal}.
UI: header card with `MaterialShapes.Sunny` badge (M12), objective (markdown), status chip,
progress "Round 4 of 50" (`LinearWavyProgressIndicator` rounds/maxRounds), reason text.
Actions (icon buttons in the sheet header, beside the title): Pause / Resume / Clear → `POST /api/session/{id}/command` {name: "goal", text: "pause"|"resume"|"clear"};
Set goal (empty state) → text field → command {name:"goal", text:<objective>} (max 4000 chars, counter).
Hide the panel if `plugin.list` has no `opencode.goal` or RPC returns 404.
Activity strip shows a compact goal chip while active ("Following goal").

### 8.2 Details / Extensions
Sections (each with status pill): **Location** (directory, project, branch, worktree; "Move to worktree" → 06 §2.3),
**MCP** (`GET /api/mcp` **@loc**: name, status Connected/Pending/Disabled/Failed/NeedsAuth, tool count; actions per 08 §9),
**Plugins** (`GET /api/plugin` **@loc**), **Skills** (`GET /api/skill` **@loc**), **References**
(`GET /api/reference` **@loc**; `reference.updated`), **Commands** (count). Empty sections offer
"Add with opencode" which prefills the composer with the canned prompts (strings
`details_setup_mcp_prompt`, `details_setup_plugins_prompt`).

### 8.3 Instructions entries (Exp)
List `GET /api/experimental/session/{id}/instructions/entries`; add/edit (key + JSON/text value) → `PUT …/{key}`; delete → `DELETE`. 413 → "That’s too large".
### 8.4 Environment variables (Full)
Editor of key/value rows → `PUT /api/session/{id}/environment` {variables}. Values masked; note "Used for shell commands in this session; replaces the current set."

## 9. Media & blobs (Exp)
Grid (3 columns compact, adaptive `GridCells.Adaptive(120.dp)`) of session blobs
`GET /api/experimental/blob?sessionID=<id>&limit=50&cursor=` (image/video/audio/file), plus images from tool outputs
(`GET /api/experimental/media/{hash}`). Tap → `MediaViewer` (full-screen pager, pinch zoom,
swipe-down dismiss with predictive back, share/save). Rename (`PATCH /api/experimental/blob/{id}` {name}),
delete (`DELETE`, 409 "Still used in the conversation"). Content via `GET …/{blobID}/content` (Range for video).

## 10. Artifacts (Exp)
`GET /api/experimental/artifacts?sessionID=<id>` list (title, provider, visibility local/private/public, updated). Tap → detail: files list,
"Open" (public URL → Custom Tab; local provider → in-app WebView of
`GET /api/experimental/artifacts/{id}/view/<path>` with auth header injected via `WebViewClient.shouldInterceptRequest`), Delete.
Events `artifact.updated`.

## 11. MCP apps (Exp, needs `mcp_apps` flag)
When a tool row's metadata declares an MCP App UI resource, show "Open app" → `McpAppSheet`:
fetch `POST /api/experimental/mcp/{server}/app/resource` {uri} → HTML rendered in a sandboxed
WebView (JS enabled, no file access, `postMessage` bridge implementing the MCP Apps host
protocol subset: `tools/call` → `POST /api/experimental/mcp/{server}/app/call`, size changes,
open-link). Each app call shows permission prompts like model calls (server-side).
