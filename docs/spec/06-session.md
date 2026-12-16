# 06 — Session screen

Module: `:feature:session`. Route `Session(serverId, sessionId, messageId?)`.
Skills: `material-expressive-skill`.

## 1. Anatomy (compact)

```
┌ OcTopBar (small, pinned) ─────────────────────────────┐
│ ←  [agent avatar] Title ▾          ⟳status  ▦panels ⋮ │
├ Offline/retry banner (conditional) ───────────────────┤
│ Transcript (LazyColumn, reverseLayout=false,          │
│   bottom-anchored, contentPadding bottom = composer)  │
│   …                                                   │
│   [New messages ↓ pill]                    (M8)       │
├ Activity strip (todo pill · subagents · queue · goal) ┤
├ Request dock (permission / form)            (M5)      │
├ OcComposer (docked, imePadding)                       │
└───────────────────────────────────────────────────────┘
```
Medium+: same column centered at max 840dp inside the detail pane; panels in supporting pane
(03 §2). Composer floats (28dp corners, 16dp margin, level-2 shadow) on expanded.

## 2. Top bar & session actions

### 2.1 Title area
`TopAppBar` (small) with `scrollBehavior = pinnedScrollBehavior()`. Title: session title
(`titleMediumEmphasized`); subtitle (`labelMedium`, `onSurfaceVariant`): "project · branch"
(branch from `vcs.get` for the session location). Tap title → `SessionInfoSheet` (§2.3).
Leading agent avatar (24dp Clover4Leaf, agent color). If session has `parentID`, show a
breadcrumb chip "↑ parent title" under the bar that navigates to the parent.

### 2.2 Status & actions
- Working: `LoadingIndicator` 24dp next to title (M4) while `session.status.type == busy`;
  `retry` status → `warning` icon + text "Retrying in 12 s (attempt 2)" in subtitle with the
  `action` (if present) as an `OcButton` tonal action (label/link from `SessionStatus.retry.action`).
- Actions: `IconButton` panels (`difference` icon with `Badge` = changed files count) → opens
  last-used panel (default Review); `IconButton` overflow menu.
- Overflow menu (vertical `DropdownMenu`, grouped with dividers):
  1. Rename · Share link (copies deep link) · Copy session ID
  2. Compact history (`POST …/compact` {delivery: "steer" when busy, else default}) · Move to background (`POST …/background`, visible while busy)
  3. Fork from latest (§7) · Revert… (§6) · Jump to message… (§3.10 search)
  4. Export (Exp: `GET /api/experimental/session/{id}/export?sanitize=true` → SAF "Save as" `<title>.json`) · Archive · Delete (confirm)
  5. Panels: Review, Files, Context, Terminal, Shells, /btw, Goal, Details

### 2.3 Session info sheet (`OcSheet`)
Show collapsed sections for context, setup and rules together; tools in the last captured
or estimated session prompt; MCP servers configured for the session location; and timeline.
Distinguish the source of tool information and do not imply MCP availability bypasses session
permissions. Show loading, empty and unavailable states independently.
The sheet starts with the editable title (`headlineSmall`), then three tonal `OcStatCard`s (Messages,
Tokens, Cost: `labelMedium` onSurfaceVariant label over a `headlineSmall` value, 12dp padding) and
one-line facts (model/effort/agent with `SmartToy`, directory with `FolderOpen`, monospace middle
ellipsis). The context summary is always visible above the sections: token total `titleLarge` and a
12dp stacked bar of `CircleShape` pill segments with 3dp gaps and an 8dp minimum segment width.
Each section (Context/setup, Tools, MCP servers, Timeline) is a tonal `OcGroup` card: a 48dp
header row (`titleSmall` primary, expand/collapse icon, heading + collapsed/expanded semantics)
and, when expanded, its content in the same connected card with 16dp padding (bucket breakdown two
per row, no nested card; timeline rows 48dp minimum).
Key/value rows (`OcKeyValueRow`): Created, Last activity, Agent (tap → agent picker), Model (tap
→ model picker), Location (directory, copy), Project, Parent/fork origin (link), Cost, Tokens
(in/out/reasoning/cache r/w), Outcome. Editable: Title (inline `OutlinedTextField`, Save → `PATCH`),
Permissions ruleset (opens 08 §11 scoped to this session; `PATCH {permissions}`), Metadata (read-only JSON viewer).
Buttons: Move to folder/worktree (`POST …/move` {directory}; picker = 05 §5 folder picker +
worktrees; disabled while busy with helper text "Stop the agent to move this session"),
Mark all read.

### 2.4 Compact floating toolbar
When the IME is hidden and the user scrolls the transcript up by > 1 screen, the composer
collapses to a `HorizontalFloatingToolbar` (expressive, `vibrant` colors) with: Jump to
bottom, Panels, Stop (if busy), Compose (expands composer & focuses). Expand/collapse uses
`defaultSpatial`. Tapping anywhere in composer area expands.

## 3. Transcript

### 3.1 Loading model
- Initial: Room cache instantly (if any), then `GET /api/session/{id}/message?limit=50&order=desc`
  → reversed for display; older pages via `cursor` when the user scrolls within 10 items of top
  (show `OcLoading` row at top). Messages still in the inbox are excluded by the server; inbox
  items are shown separately (§4.8).
- Live: `SessionSyncEngine` applies `session.*` events for this session id (10 §5). The list
  keys items by message id (+ content index for assistant parts).
- Initial scroll: to `messageId` if given (highlight row with `primaryContainer` 24% fading out
  over 1.2 s `slowEffects`), else to bottom.
- Follow mode: while the user is within 48dp of the bottom (reverse-layout index 0), new content
  keeps the list pinned and a new inline question form scrolls into view. Scrolling up beyond 48dp
  exits follow mode: the transcript stays put when new messages arrive and a floating jump-to-latest
  button (rounded square, down arrow, trailing edge above the composer) appears. While follow is
  off, the button counts new messages since leaving followed content ("N new", exposed as the
  accessibility state description). Tapping the button scrolls to the latest item, re-enables
  follow and clears the count; with reduced motion it scrolls without animation and the button's
  enter/exit uses a fade only.

### 3.2 Message → row mapping (`TranscriptItem` sealed in `:feature:session/model`)
| Message type | Row composable | Notes |
| --- | --- | --- |
| `user` | `UserMessageRow` | end-aligned bubble (01 §4), text (markdown-lite: code spans, links), attachments grid (images 96dp thumbs, files as chips), agent/skill mention chips; long-press (haptic) opens the message actions sheet: preview (2 lines), Copy, Select text, Edit and resend (revert stage to before it §6, then prefills and focuses the composer), Fork from here (fork `before` = this message), Revert to here; Edit and Revert are disabled while busy |
| `assistant` | `AssistantMessageRow` → for each content part: `text` → `OcMarkdown`; `reasoning` → `ReasoningRow`; `tool` → `OcToolRow` | only the newest finished, non-reverted answer shows an action row while idle: borderless 32dp icon buttons (48dp touch, 18dp icons) Copy, Retry (resend last user prompt), Fork, then model short name · duration (completed−created) · cost (when > 0) in `labelSmall`, single line, end-aligned and vertically centered with the buttons. Long-press on any answer opens the actions sheet: Copy, Select text (text parts only), Retry (newest answer only), Fork from here (keeps this answer). Select text opens a full-screen view with the text in a `SelectionContainer`; `error` → `RunErrorRow`; `retry` → inline retry chip |
| `synthetic` | `SystemNoteRow` (muted, `info` icon, description as title, text collapsible) |
| `system` | `SystemNoteRow` |
| `skill` | `SkillRow`: `auto_awesome` icon + "Skill · *name*" + expandable text (markdown) |
| `shell` | `ShellRow`: terminal glyph `$ command`, status chip (Running / Exit N with error container on non-zero / Failed / Done), output in `OcCodeBlock` (mono, max 12 lines collapsed, "Show all"), truncated notice "Output truncated — open in Shells"; while running it polls `shellOutput(cursor)` incrementally and appends pages |
| `compaction` (running/completed/failed) | `CompactionRow`: divider-like row with `compress` icon "Compacting history…" (LoadingIndicator) / "History compacted" (expand shows summary markdown) / failed (error) |
| `idle` | `TurnEndRow`: only when outcome ≠ succeeded: compact "Session interrupted" divider when interrupted (deduplicated with the preceding assistant interruption) or error card; succeeded idle renders nothing (but drives unread & notifications). An assistant turn with an aborted/interrupted error or interrupted tool shows one compact "Session interrupted" divider in the compacted-context style instead of red error cards; "Continuing after restart" messages remain quiet notes. |
| `agent-switched` | `MarkerRow` "Switched to *agent*" with agent avatar |
| `model-switched` | `MarkerRow` "Model: *name* (*variant*)" |

Model changes between assistant turns also show a divider "Switched to *name* · *effort*" (sparkle icon, hairlines
on both sides) above the first assistant message that uses the new model or effort, even without a `model-switched` message.
Consecutive assistant steps with the same model and no error render as one block, so all tool calls of a turn form one
run. A folded run's header names the tools with counts ("Read ×4, Shell ×2") and a chevron; it expands and collapses
with expand/shrink motion (content stays drawn while it shrinks, so the list follows). While the session is busy, the
newest row is "Working" with an animated dot grid (still under reduced motion).
| `location-switched` | `MarkerRow` "Moved to *dir*" |

Day separators: `DayStampRow` ("Today 14:02") inserted when > 30 min gap or day change.
"New" divider (`NewMessagesDivider`, primary hairline + label "New") above first message after `time.viewed`.

### 3.3 Markdown text
`OcMarkdown` (01 §9) with streaming support: parser runs incrementally on the appended tail
(M3); unclosed code fences render as open code blocks; tables horizontally scrollable.
Links: http(s) open Custom Tab; `file://`/relative paths matching a project file → FileViewer;
session ids `ses_…` → that session. Text selectable via long-press (`SelectionContainer` per block).

### 3.4 Reasoning
`ReasoningRow`: collapsed by default (setting 08 §2 "Show reasoning": collapsed | expanded | grouped).
Header: `psychology` icon, "Thinking" + live duration while streaming ("Thought for 12 s" when done),
`onSurfaceVariant` labelLarge and an expand/collapse chevron; body `bodyMedium` rendered through
`OcMarkdown` inside a quote bar. Consecutive reasoning and tool parts stay in one activity run (§3.5).

### 3.5 Tool row (`OcToolRow`)
Container `surfaceContainer`, `large` shape (segmented for consecutive tools, 01 §4), min 56dp.
Header: tool icon (01 §7 mapping) in 32dp `MaterialShapes.Square` tinted by state; title =
tool-specific summary (table below); trailing state: streaming/running → `LoadingIndicator` 20dp,
completed → duration `labelSmall`, error → `error` icon. Tap expands (M7) to the body.

| Tool (name) | Collapsed title | Expanded body |
| --- | --- | --- |
| `bash` | `$ <input.command>` (mono, 1 line; description replaces it when present) | command + output (`metadata.output` when content text is empty, in Running, Completed and Error states) in `OcCodeBlock` |
| `read` | "Read `path`" (+ line range) | first 40 lines of file content (Tool.FileContent/text), or lazily read from the session base for Completed calls, with line numbers and "Show all"; "Open file" |
| `write` | "Write `path`" | content preview as numbered code with language from extension and wrap toggle; "Open file" |
| `edit` / `patch` / `multiedit` | "Edit `path`" | `OcDiffView` of before/after strings or output text in `OcCodeBlock` |
| `glob` / `grep` / `list` | "Search `pattern`" · N results | result list (paths tappable → FileViewer at line) |
| `webfetch` | "Fetch `host`" | URL, format, size, first 30 lines |
| `websearch` | "Search web: `query`" | result cards (title, url, snippet) |
| `task` (subagent) | "Agent · *subagent* — *description*" | `SubagentCard`: child session status, last step, "Open" → child Session; live running indicator |
| `todowrite`/`todoread` | "Updated todos · 3/7 done" | checklist (read-only) |
| `question` | "Asked N questions" (or dismissed) | one `surfaceContainerHigh` `large` card per Q&A (8dp gap): question `bodyMedium` `onSurfaceVariant`, single answer `titleMedium`, multiple answers as tonal `secondaryContainer` chips; "(Recommended)" suffix stripped |
| `skill` | "Skill · *name*" | text |
| MCP tools (`server_tool`) | "*server* · *tool*" | input JSON (collapsible) + content (text/markdown, images) |
| unknown | name | input JSON viewer + content |

Input while `streaming`: show raw `input` string growing in mono (max 6 lines). Error: body
shows `StructuredError.message` in error container + "Copy error".
Images in `Tool.FileContent` (image mime) render as thumbnails → Media viewer (07 §9).
Permission-linked tool (`Permission.Source.id == tool id`) shows "Waiting for permission" chip.
Scrollable tool bodies (output, diff) keep the scroll inside the card: reaching the top or bottom never scrolls the chat;
a soft fade on the edge that has more content shows there is more to scroll.

Current build (`ToolCards.kt`, `ToolViews.kt`):
- Trailing count `labelMedium`: glob "N files" (`metadata.count`), grep "N matches" (`metadata.matches`), read "lines a–b"
  (first output line), opencode.models "N models", opencode.session.search "N sessions".
- Read body: code with a line-number gutter. Glob/grep body: file rows (file-type icon, name, folder; tap opens the file)
  with grep's matching lines under each file. websearch/codesearch/webfetch: Markdown in a bounded box.
- Consecutive tool calls and reasoning parts (`ToolRun` in `TranscriptItems.kt`) form one scannable activity container: a
  slim `surfaceContainer` `large` card (testTag `activity-run`) holding tool rows and `Thought for …` rows
  (`Thinking` with `inCard` padding, chevron, optional body per thinking mode); runs with two or more tools fold behind
  one summary row ("Wait ×3", "Read ×3, Bash") with spinner when live, error tint when failed and a rotating chevron,
  expanding to the same container. Detailed tool rows keep one `large` card per call; a single thought stays a standalone
  reasoning row without a card.
- Tool detail sheet (`ToolDisplay.sheet`): header row with state icon, one-line title and mono/plain subtitle
  (up to 2 lines, middle ellipsis) plus count badge, then a selectable, vertically scrollable body padded 16dp
  and `navigationBarsPadding`; opening a file closes the sheet before navigating.
- `opencode.*` tools (`opencode.models` or `opencode_models`) get a verb title and icon ("Searched models", "Created session",
  "Created worktree", …) and a subtitle from their arguments. Body: models grouped by provider (mark, name, id, price per
  million or "Free"); session search results (title, folder, snippets); else arguments as label/value rows plus output.
- Code Mode `execute` reports only each inner call's `tool`/`input`/`status`, not its output: rows without output show
  their arguments, never an empty body.
- Setting "Tool details" (08 §2.1): Under the row (default) | In a bottom sheet (header icon, title, subtitle, count; same body).
- Composer (phones): agent and model form one connected button pair 36dp high (`ButtonGroupDefaults` connected
  leading/trailing shapes, 2dp seam, agent `secondaryContainer`, model `surfaceContainerHighest`, model name with
  ellipsis at the end); attach and send/stop are 36dp square buttons (touch targets stay 48dp), 6dp row padding. The
  landscape row keeps the same 36dp controls. The effort ("Default") is hidden when the
  model runs at its default effort, in the chip and in the model switch divider, unless Settings → Conversation →
  "Show default effort" is on (off by default).
- Errors: known provider error types get a readable title ("Free limit reached", "Rate limited", "Authentication
  failed"…); unknown types show only the message. Text-button actions under the message: "Switch model" (limits, quota,
  no access, unsupported) opens the model sheet; "Retry" (rate limit, timeout, connection, provider error) sends the
  prompt again; "Providers" (auth) opens the server's Integrations; "Copy error" always. A failed-run marker that repeats
  the error of the answer just before it is not shown.
- Scroll position: the transcript keeps its place (and the follow / "N new" state) when the user returns from another
  screen (files, terminal) and after process death. Opening a session from the list starts at the newest message.
- Instructions updates render as a quiet divider like the model switch ("Instructions updated · source"; tap shows the text);
  a `core/date`-only update reads "Date is now …" and does not expand.

### 3.6 Run error (`RunErrorRow`)
For assistant `error` / idle failed: `errorContainer` card: title from type
(`ProviderRequestError` reasons → "Rate limited", "Provider sign-in failed", …), message,
`status` code, Retry button (re-sends last user prompt via `POST …/prompt` with same text/attachments),
"Details" (sheet with response body). `retryAfterMs` → countdown on Retry.

### 3.7 Subagents & child sessions
Child sessions (`GET /api/session?parentID=<id>`) appear as `SubagentCard`s inline at their
`task` tool row and in the activity strip as `SubagentBar`: horizontally scrolling chips
"explore · running", tap → child Session (forward transition), long-press → peek sheet with live transcript tail.

### 3.7.1 Activity strip and jump to latest
The chips (sub-agents, commands, todos, goal) float over the transcript with their own fill: no band behind them.
Only the composer is opaque, plus the area from its middle down to the navigation bar. Chips are 32dp tall
(48dp touch target), `small` shape, no outline, `labelLarge` and 12dp horizontal padding: active/busy statuses
("1 sub-agent", "Following goal") use tonal `secondaryContainer`/`onSecondaryContainer` with a 14dp spinner,
quiet statuses (`surfaceContainerHigh`/`onSurface`) use a leading 16dp icon. The "Jump to latest" button ("↓" or "↓ N new") sits at the end of the same row. The header's
overflow button carries a thin ring that fills with the context window use (last step tokens ÷ model context limit;
primary, tertiary from 70%, error from 90%).

### 3.8 Todo pill
From latest `todowrite` tool metadata: activity strip `TodoPill` "3/7 · Writing tests" → tap
opens `TodoSheet` with full checklist (status icons: pending/in_progress/completed/cancelled).

### 3.8.1 Work sheets (Goal · Sub-agents · Background commands · Todos)
Opened from the activity chips. The Goal sheet shows the objective through `OcMarkdown`, an optional
reason, and a row of 56dp M3 Expressive medium buttons with 24dp icons and label-large text: Pause
(active) / Resume filled primary, and Clear filled-tonal in `errorContainer`/`onErrorContainer`
(omitted when complete). Sub-agent, background-command and todo rows are grouped
`surfaceContainerHigh` cards (`groupedShape`, 2dp seam) using the shared `OcRow` (48dp minimum,
16dp horizontal padding): leading 20dp icon, title `bodyLarge` up to 2 lines, and a 48dp tonal
`OcIconAction` dismiss aligned to the row center; sub-agent rows tap to open the child session
(`POST`-free forward navigation). The sheet applies `navigationBarsPadding` and a bottom spacer.

### 3.9 Read state
When the transcript bottom is visible and the session is idle: `POST /api/session/{id}/view`
{idle: <session.time.idle>} once per idle transition (debounced 1 s). Clears unread & notifications (09 §1.6).

### 3.10 In-session search
Overflow → "Find in session": top `SearchBar` inline; searches loaded messages locally
(text, tool titles), up/down arrows to jump, count "3 of 12"; loads older pages on demand.

## 4. Composer (`OcComposer`)

### 4.1 Layout
`Surface(surfaceContainerHigh, shape top 32dp)` docked above IME (`imePadding()` +
`navigationBarsPadding()`):
```
[attachments strip: thumbnails/chips with × ]
[ BasicTextField (min 1, max 8 lines, then scroll) ........................ ]
[+]  [Agent chip] [Model chip ▾]  [🎤]                     [Send split-button]
```
- Text: `bodyLarge`, placeholder "Ask opencode…" (busy: "Steer or queue a message…").
- `+` → `DropdownMenu` (non-focusable popup keeps IME): Photo (Photo Picker `PickMultipleVisualMedia`),
  Camera (`TakePicture`), File (SAF `OpenMultipleDocuments`), Project file (@ picker §4.3),
  Paste image (if clipboard has image), Skill…, Shell command (inserts `!`).
- Mic → dictation (09 §5). Long-press mic → voice mode (Exp).
- Send split-button (`OcSplitButton`): primary action icon `arrow_upward` (idle) / when busy
  the leading button becomes Stop (`stop`, errorContainer) and trailing menu offers Steer / Queue send.
- Max height 40% of window; grows with `animateContentSize(defaultSpatial)`.
- Composer controls in the bottom row: attach 36×36, agent + model connected 36dp pair, send/stop 36×36; landscape
  uses the same sizes in its single row.
- Keyboard: Enter = newline by default; Settings "Enter to send" option; Ctrl/Cmd+Enter always sends.

### 4.2 Draft persistence
Per session draft (text, attachments refs, mentions) saved to Room `drafts` debounced 400 ms
and on `ON_STOP`; restored on open. New session draft keyed by project.

### 4.3 @-mentions and file references
Typing `@` opens the `AutocompletePanel` above the composer (max 6 rows visible, `LazyColumn`,
enter `expandVertically(defaultSpatial)`): sections **Agents** (subagent mode agents from
agent.list → `Prompt.AgentAttachment`), **Files** (`GET /api/fs/find?query=<q>&limit=20`, ranked;
→ `PromptInput.FileAttachment{uri: "file://<abs>", mention}`), **Skills** (skill.list →
`PromptInput.SkillAttachment`), **Sessions** (title search → inserts session id text).
Selected item becomes an atomic chip span in the text (`InputChip`-styled inline annotation, deleted as a unit) and records `mention {start,end,text}`.

### 4.4 Agent / model / variant pickers
- `OcAgentChip`: tonal small button with agent color dot + name. Tap → `AgentPickerSheet`
  (a list of primary agents rendered as one connected `OcChoiceCards` group in C5 language:
  unselected `surfaceContainerHigh`, selected `secondaryContainer`, leading radio, no outline,
  with descriptions and the current agent selected; fall back to all agents if no primary agents
  are available). Change → `POST …/agent` {agent} (session.switchAgent),
  applies from next model call; show marker row on event.
- `OcModelChip`: provider icon + model short name + variant badge. Below 600dp width the chip drops the provider icon and a trailing " Free", and the agent chip drops its icon, so the name fits beside the agent chip. Tap → `ModelPickerSheet`
  with a scrollable provider-grouped list and a borderless tonal `OcSearchField` fixed below it
  (search expands every provider). Each model row uses the C5 selection language in a connected
  grouped tonal card: current card `secondaryContainer`, provider rows `surfaceContainerHigh`,
  leading radio indicator, name/provider and variant pill (contrast-aware on the selected card),
  trailing favorite star and a 48dp overflow action opening `OcMenu` groups for effort/favorite
  and hide/show; provider headers are their own tonal card joined to their expanded rows with
  `groupedShape` and 2dp seams, showing badge, name, count, expand chevron and an aligned 48dp
  overflow menu. All trailing menus line up at the sheet's end. The current model remains visible
  even when hidden.
  (`OcSheet`, full height): search field; sections "Recent", "Favorites", then providers
  (sticky headers) listing `model.list?types=chat` enabled models; row: name, context window
  ("200K"), cost per 1M in/out, capability icons (image input, reasoning, tools), status badge
  (beta/alpha/deprecated). Each model's overflow menu offers its available variants and Default.
  Variant preferences are local to the device and scoped to server and model. Changing the active
  model's variant sends `POST …/model`; changing another model's variant applies when it is selected.
  The overflow menu also provides favorite and hide actions. "Manage models" → 08 §5.

### 4.5 Slash commands
Typing `/` at position 0 opens autocomplete with **Commands** (`GET /api/command`: name +
description) and **Skills** (`/skill-name`). Built-in client commands: `/btw <q>` (07 §7),
`/goal <objective|pause|resume|clear>` (07 §8.1), `/compact`, `/fork`, `/rename <title>`,
`/export`. Sending a server command → `POST …/command` {name, text: rest, files, agents, skills, delivery}.
Activating a skill → `POST /api/experimental/session/{id}/skill` (Exp) else attach as SkillAttachment.

### 4.6 Shell mode
Text starting with `!` turns the composer into shell mode: leading `terminal` icon, mono font,
tertiary tint; send → `POST …/shell` {command}. Result appears as `ShellRow`.

### 4.7 Attachments upload
Images/files picked locally: upload via `POST /api/experimental/blob?name=&sessionID=` (octet-stream)
when Exp blobs supported → attach `uri` returned for blob (per Blob.Info), else write to the
server workspace via `POST /api/experimental/fs/write?path=<location>/.opencode/uploads/<uuid>-<name>`
(Exp) and attach `file://` uri; if neither available, images are sent as `data:` URIs in
`PromptInput.FileAttachment.uri` (base64, max 5 MB after downscale to 2048px JPEG q85).
Each chip shows `CircularWavyProgressIndicator` with upload progress; failed → error tint + retry.

### 4.8 Delivery: steer vs queue, inbox
- Idle: Send = `POST …/prompt` {text, files, agents, skills} (default delivery).
- Busy: primary = **Steer** (`delivery: "steer"`, injected at next step) — user setting picks
  default (Steer | Queue); trailing menu offers the other.
- Inbox: `GET /api/session/{id}/inbox` + `session.inbox.*` events → `QueuePanel` in activity
  strip: "2 queued" chip → sheet listing items (text preview, delivery badge) with actions:
  Steer now (`PATCH …/inbox/{inboxID}` {delivery:"steer"}), Edit (cancel + prefill composer),
  Cancel (`DELETE …/inbox/{inboxID}`). Undelivered items render as ghost user bubbles at
  the transcript bottom (60% alpha, "Queued"/"Steering…" label).
- Outbox (offline): when disconnected, sends go to Room `outbox` and show "Will send when
  connected" bubble state; flushed in order on reconnect; user can cancel.

### 4.9 Stop
Stop → `POST …/interrupt?resume=false`; long-press Stop → menu "Stop and continue queued"
(`resume=true`). Haptic `reject`.

### 4.10 Synthetic note (Full)
Overflow in `+` menu (developer setting on): "Add note for the agent" → dialog → `POST …/synthetic` {text, description?, resume}.

## 5. Requests

### 5.1 Permission dock (`OcRequestDock.Permission`)
Source: `GET /api/session/{id}/permission` on open + `permission.asked`/`permission.replied` events.
Multiple pending → stacked: show first, "1 of 3" counter + horizontal pager.
Layout (`tertiaryContainer`, `extraLarge` shape, 16dp padding):
- Header: `shield` icon + action title, e.g. "Run command", "Edit file", "Fetch URL" (map
  `action` → copy table in `PermissionCopy.kt`; unknown → action verbatim).
- Body: `message` if present; resources list (mono, max 3 lines + "and N more"); for edit
  actions show inline mini diff from tool metadata if available.
- Actions (`ButtonGroup`, full width, 56dp): **Allow once** (filled) · **Always** (tonal;
  shows sheet listing `save` patterns to confirm) · **Reject** (outlined, error text).
  Reject long-press / overflow → "Reject with message…" text field → `message`.
- API: `POST …/permission/{requestID}/reply` {decision: once|always|reject, message?}.
- M5/M6 motion; haptics confirm/reject. Notification actions mirror these (09 §1.4).

### 5.2 Form / question dock (`OcRequestDock.Form`)
Source: `GET /api/session/{id}/form` + `form.created/replied/cancelled`. `secondaryContainer`.
Renders `Form.Info.title` and fields (respect `hidden`, `when` conditions evaluated live, `required`):
| Field | Control |
| --- | --- |
| string w/ options | single-select list (`RadioButton` rows) + "Other…" text if `custom` |
| string (format email/uri/date/date-time) | `OutlinedTextField` with keyboard type; date → `DatePickerDialog`, date-time → date + `TimePicker` |
| string plain | text field (`placeholder`, min/max length, `pattern` validated live) |
| number/integer | numeric text field with min/max; integer uses `KeyboardType.Number` |
| boolean | `Switch` row |
| multiselect | checkbox list (min/max items) + custom entry if `custom` |
| external | card with url + "Open" (Custom Tab) — completes on server side |
Single-question forms with only options (common "question" case) render options as large
tappable `OcListItem`s that submit immediately. Buttons: Submit (`POST …/form/{formID}/reply`
{answer}), Dismiss (`DELETE …/form/{formID}?message=`). 400 FormInvalidAnswer → field errors.
If the form is long (> 3 fields) the dock shows a summary + "Answer" opening a full-height sheet.

**Question forms** (`metadata.kind == "question"`) do not use the dock. The composer turns into the question: the
same surface (`surfaceContainerHigh`, extraLarge shape) cross-fades its content (out 90 ms, in 210 ms) while its height
springs to the question's height (`SizeTransform`, no bounce), and back after Submit or Dismiss. Reduced motion: short
fade, no size animation. Layout: header (back from step 2, field title in labelLarge, "1 of 3" when there are several
steps, Close = Dismiss); the question in bodyLarge; options as one connected `OcChoiceCards` /
`OcChoiceCardsMultiple` group (unselected `surfaceContainerHigh`, selected `secondaryContainer`, leading radio or
checkbox indicator, no outline, "(Recommended)" as a tonal pill badge); when `custom`, "Answer in your own words" is
the group's last row with the same shape and indicator (testTag `question-custom-single` / `question-custom-multi`)
that toggles open a borderless M3 text field aligned with the option labels; the next/submit button is a 48dp
`large`-shape square beside that row (end-aligned below the group when there is no custom row) and stays disabled
until the step has an answer. Steps animate their height with reduced motion using a short fade. The host composer
gives keyboard (`imePadding`) and navigation-bar clearance; the panel caps at 60% of the screen height and scrolls
under the fixed header. The transcript shows only a quiet "Needs your answer" row with the dot spinner where the
agent waits.

## 6. Revert
Entry: user-message long-press "Revert to here" or overflow → pick message.
1. `POST …/revert/stage` {messageID, files: true}. Transcript shows messages after the boundary
   at 40% alpha with a `RevertBanner` (secondaryContainer) pinned above the composer:
   "Reverted N messages · M files restored" (files part only when M > 0; N counts user and assistant messages)
   + buttons **Undo** (`DELETE …/revert`) and **Keep** (`POST …/revert/commit`). Reverted answers lose the action row.
2. Sending a new prompt while staged commits implicitly (server behaviour); show info snackbar.
3. Busy session → 409 SessionBusy → snackbar "Stop the agent before reverting".
Files list from `Session.revert.files` (FileDiff.Info) viewable in Review panel "Reverted" tab.

## 7. Fork
"Fork from here" on a message → `POST …/fork` {before: <next message id>} (omit for full) →
opens the new session (forward), snackbar "Forked from *title*" with "Back" action.

## 8. Keyboard shortcuts (hardware keyboard; `onPreviewKeyEvent`)
Ctrl+Enter send · Esc stop (when composer empty) / close dock · Ctrl+K command search ·
Ctrl+/ panels · Ctrl+Shift+F find in session · Alt+↑/↓ previous/next session · Ctrl+N new session.
Also registered via `Activity.onProvideKeyboardShortcuts` so they appear in the system helper.

## 9. States
- Loading: `OcSkeleton.Message` ×4 alternating sides.
- Empty new session: centered "What should we build?" + 3 starter prompt chips (from project
  commands if any, else defaults "Explain this codebase", "Find and fix a bug", "Write tests").
- Not found (404) → `OcErrorState` "This session was deleted" + Back.
- Offline: cached transcript, composer in outbox mode.

## 10. Accessibility
Transcript rows are traversal groups (`semantics(mergeDescendants = false){ isTraversalGroup = true }`);
each message has a content description prefix "You said" / "opencode replied" / "Tool: …";
live region polite on the working indicator ("opencode is working", "opencode finished").
Request docks get `liveRegion = Assertive` and focus on arrival when TalkBack is on.
Custom actions on rows (Copy, Fork, Revert) via `customActions`.

## 11. Tests (minimum)
Reducer tests for every SSE event type affecting the transcript; ViewModel tests: send idle/busy
(steer/queue), interrupt, permission reply once/always/reject, form validation, revert stage/undo/commit,
fork, offline outbox flush; Compose tests: tool row expand, permission dock buttons, mention chip
deletion, follow-mode pill; screenshot tests of each row type in light/dark/large font.
