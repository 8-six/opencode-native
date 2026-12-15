# 08 — Settings

Module: `:feature:settings`. Route `Settings(serverId?)` and `SettingsPage(page, serverId?, arg?)`.
Skills: `material-expressive-skill`.

## 1. Structure

Current build (Mihon-style index): pinned `TopAppBar`; root = one grouped list of categories
(Appearance, Conversation, Notifications and sync, Privacy and security, About), each row with a
one-line summary, opening its own page; a second group shows "OpenCode <version>" with the update
check. No hero card. The full structure below is the target.


Root screen: `LargeFlexibleTopAppBar` "Settings" + search action (searches all setting titles/
keywords from a static index `SettingsIndex.kt`, results jump & highlight the row).
Medium+: list-detail (root list left, page right). Segmented `OcListItem` groups:

**This device**
1. Appearance (§2) 2. Behavior (§2.2) 3. Notifications (§16) 4. Voice & dictation (09 §5) 5. Servers (04 §4)
**Server: *name*** (hidden when no server; header shows server avatar + status)
6. Providers (§3) 7. Credentials (§4) 8. Models (§5) 9. Agents (§6) 10. Commands (§7) 11. Skills (§8)
12. MCP servers (§9) 13. Plugins (§10) 14. Permissions (§11) 15. Secrets (§12, Exp) 16. Automations (§13, Exp)
17. Projects & worktrees (§14) 18. Machines (§15, Exp) 19. Server notifications (§16.3) 20. Configuration (§18)
21. Usage (§20, Exp) 22. Web search (§21) 23. Pair another device (§19)
**About**
24. Experimental features (§17) 25. About & diagnostics (§22)

Every page: loading skeleton, error state with retry, pull-to-refresh, and live updates via
the listed SSE events. Pages for experimental server features are hidden when unsupported.

## 2. Appearance & behavior (local, DataStore)

### 2.1 Appearance
- Theme: `OcButtonGroup` System | Light | Dark.
- Density: Compact | Comfortable (default) | Spacious. One row/spacing scale for every list in the app (01 §8).
  Single-choice settings (Theme, Density, Motion, thinking mode, …) expand inline as `OcChoiceCards`.
- Color: Dynamic (Material You) | opencode indigo | 8 swatches (`FilledIconToggleButton`s 48dp
  circles: indigo #4F46E5, teal #0D9488, green #16A34A, amber #D97706, red #DC2626, pink #DB2777,
  violet #7C3AED, slate #475569) — preview card shows a miniature transcript (user bubble, tool row, permission dock) live.
- Pure black dark theme switch. Contrast: Standard | Medium | High (`ButtonGroup`, hidden on API 34+ if "Follow system" switch on).
- Motion: Expressive | Standard | Reduced.
- Text size in transcript: slider 85–130% (step 5) scales transcript/markdown/code only.
- Code font size: slider 11–16sp. Show reasoning: Collapsed | Expanded | Hidden.
- Tool rows: Compact (title only) | Detailed (auto-expand edits). Show token/cost footers switch.
- App icon: Default | Monochrome (activity-alias switching).
### 2.2 Behavior
Enter key: Newline | Send. Default busy delivery: Steer | Queue. Confirm before Stop switch.
Keep screen on while agent works switch. Haptics switch. Open links: In app (Custom Tabs) | Browser.
Background sync (09 §2): Off | While sessions run (default) | Always. Default new-session agent/model per server (stored per server).

## 3. Providers & integrations

### 3.1 List
`GET /api/provider` **(no location → server default)** and `GET /api/integration`; events
`provider.updated`, `integration.updated`, `credential.updated/switched`, `models-dev.refreshed`.
Two sections: **Connected** (providers whose integration has connections or activation enabled)
and **Available** (search field at top; alphabetic with popular pinned: opencode, anthropic, openai, google, openrouter, github-copilot, groq, xai, mistral, deepseek).
Row: provider icon (Coil from `https://models.dev/logos/<id>.svg`, fallback letter avatar),
name, supporting = connection labels / "Not connected", trailing status. Tap → Provider detail.
### 3.2 Provider detail
Header (icon, name, package), activation `ButtonGroup` Auto | On | Off (shown read-only — config edits
not exposed by API; note "Change in opencode.json"), connections list (credential label, active radio → `POST /api/credential/{id}/activate`,
overflow Rename (`PATCH` label), Remove (`DELETE`, confirm)), models count → filtered Models page, "Connect" button.
### 3.3 Connect flow (route `IntegrationConnect`)
Choose method if > 1 (`Integration.methods`), each as a large `OcListItem` with icon by type:
- **key**: if `form` present render it with the 06 §5.2 form renderer, plus API key `OutlinedTextField`
  (password) + optional label → `POST /api/integration/{id}/connect/key` {key, answer?, label?}.
  Paste-from-clipboard trailing icon. Success → snackbar "Connected" + back.
- **oauth**: `POST …/connect/oauth` {methodID, answer?, label?} → Attempt {attemptID, url, instructions, mode, paste?, notice?, time.expires}.
  Show instructions card + countdown to expiry; open `url` in Custom Tab. `mode=auto`: poll
  `GET …/connect/oauth/{attemptID}` every 2 s until status done/failed (also stop on `integration.updated`).
  `mode=code`: show code field ("Paste the code or the full redirect URL" when `paste`) → `POST …/complete` {code}.
  Cancel → `DELETE …/connect/oauth/{attemptID}`.
  Note: the OAuth redirect usually targets the server machine's localhost; copy explains "Sign in finishes on the computer running opencode" when mode=auto.
- **command**: `POST …/connect/command` {methodID, label?} → poll `GET …/connect/command/{attemptID}` (1 s) showing streamed output in mono box; Cancel → `DELETE`.
- **external** (`connect/external` {methodID, answer?, label?}) and **env** (read-only: "Set `VAR` on the server").

## 4. Credentials
`GET /api/credential` (**contains secret values** — never cache to disk, never log; values masked
"sk-…a1b2" showing last 4 only, reveal requires device credential via `BiometricPrompt`
`DEVICE_CREDENTIAL|BIOMETRIC_STRONG`). Grouped by integration; actions: Activate, Rename, Delete, Add (`POST /api/credential` {integrationID, label, value, activate}).

## 5. Models
`GET /api/model?types=chat` (+ chip filter for other `Model.Type`s: image, video, speech,
transcription, realtime, embedding, decision) and `GET /api/model/default`. Events `model.updated`.
List grouped by provider (sticky headers), search, filter chips: Enabled only, Reasoning,
Vision (image input), Tools, Free. Row: name, `modelID` (mono small), context "200K", price
"$3 / $15 per 1M" (first `Model.Cost` tier), status badge, `enabled` indicator. Tap → Model
detail (all capabilities, limits, variants, release date, costs table incl. cache read/write).
Local prefs: Favorites (star) and Hidden (eye) per server → used by the model picker.
Default model: shown at top; "Default for new sessions on this device" override (local).
Per-agent model override → `PATCH /api/experimental/config` {agents: {<agentId>: {model: "provider/model"}}} (Exp; confirm "Changes the server's global config").

## 6. Agents
`GET /api/agent` (+ `agent.updated`). Row: Clover avatar in agent color, name, mode chip
(primary/subagent/all), description, model override. Hidden agents under "Hidden".
Detail (`GET /api/agent/{id}`): description, mode, steps, model, permissions ruleset table
(action, resource, effect allow/deny/ask chips), system prompt/instructions (collapsible, mono, copy).
Read-only (agents are defined in config/markdown on the server); footer link "Edit with opencode" → new session prefilled "Help me edit the *name* agent".

## 7. Commands
`GET /api/command` (+ `command.updated`): name (`/name` mono), description. Tap → "Run in session…" picker (recent sessions) → session.command.

## 8. Skills
`GET /api/skill` (+ `skill.updated`): name, description, autoinvoke badge, path. Detail renders
`content` (markdown) and lists files via `GET /api/experimental/skill/{skillID}/file/*` (Exp; SKILL.md body).

## 9. MCP servers
### 9.1 List
`GET /api/mcp` (+ `mcp.status.changed`, `mcp.resources.changed`). Row: name/title, status pill
(Connected success / Pending loading / Disabled outline / Failed error / Needs sign-in tertiary),
trailing `Switch` = connected (Exp actions: on → `POST /api/experimental/mcp/{server}/connect`, off → `…/disconnect`).
NeedsAuth row action "Sign in" → if `integrationID` → §3.3 flow for that integration.
### 9.2 Resources
"Resources" tab: `GET /api/mcp/resource` → resources & templates list (uri, name, mime) for browsing; tap → shows description (content fetch not exposed).
### 9.3 Add/Edit (Exp, `McpServerEdit`)
Type `ButtonGroup` Local | Remote. Local: command (chips/args editor), cwd, environment
(key/value), timeout (startup/catalog/execution ms), protocol (legacy|auto|2026-07-28), pool, codemode.
Remote: url, headers (key/value, values masked), OAuth (off | auto | custom: client_id, client_secret, scope, callback_port, redirect_uri, auth_server_metadata_url), identity.
Save → `PUT /api/experimental/mcp/{server}` {config}; Remove → `DELETE` (note "Until the server restarts").

## 10. Plugins
`GET /api/plugin` (+ `plugin.updated`): id, source (npm/file/etc.), state, features. Actions:
"Check for updates" → `POST /api/plugin/check` {} → shows updatable list; "Update all" →
`POST /api/plugin/update` (body per schema) with progress; result snackbar.

## 11. Permissions
- **Saved rules**: `GET /api/permission/saved?projectID=` per project selector; row: action, resource (mono),
  updated; edit (`PATCH` {action?, resource?}), delete (`DELETE`).
- **Pending across sessions**: `GET /api/permission/request` (server-wide) → list linking to sessions, with inline Allow/Reject.
- **Session ruleset editor** (from 06 §2.3): table of `Permission.Rule` (action text, resource glob, effect `ButtonGroup` allow|ask|deny), add/remove rows → `PATCH /api/session/{id}` {permissions}.

## 12. Secrets (Exp)
`GET /api/experimental/secret?scope=global` and `scope=project&projectID=` (metadata only; values never returned).
Add/replace → dialog name (`^[A-Z_][A-Z0-9_]*$`) + value (password) + scope → `PUT /api/experimental/secret`.
Delete → `DELETE /api/experimental/secret?name=&scope=&projectID=`. Event `env_secret.updated`.

## 13. Automations (Exp)
### 13.1 List
`GET /api/experimental/automation[?sessionID|directory]`: name, trigger summary ("Every 30 min",
"Cron 0 9 * * 1-5 (Europe/Berlin)", "At 14:00 tomorrow", "On *server*.*event*"), status chip
(active/paused/done), next run (relative), last outcome + run count. Row actions: Run now
(`POST …/{id}/run`), Pause/Resume, Delete.
### 13.2 Detail
Info + last output (mono) + linked session.
### 13.3 Editor (`AutomationEdit`)
Name; Trigger `ButtonGroup` At | Every | Cron | Event: At → date+time pickers; Every → number + unit
(minutes/hours/days) building `Automation.Duration`; Cron → text with live human-readable
preview and validation; Event → server (MCP server name) + event + args JSON. Timezone picker (default device tz).
Action `ButtonGroup` Prompt | Shell | Code: Prompt → multiline prompt + target (this session / new session in directory);
Shell → command; Code → code editor (mono). Expires (optional date), timeout.
Save → `POST /api/experimental/automation` (create) or `PATCH …/{id}`. 403 → "Automations are turned off on this server".

## 14. Projects & worktrees
Projects list (`project.list`, archived toggle) → project page: name (edit → `PATCH` name), icon
(pick from emoji/letter/colour → `Project.Icon` per schema; or "Use favicon" none), canonical dir,
commands (`Project.Commands` editor if schema is key→command map), sandboxes list.
Worktrees: `GET /api/worktree?projectID=` list (directory, strategy), Create (05 §5 fields),
Remove (`DELETE /api/worktree` {projectID, directory, force}; confirm with "Force (discard changes)" checkbox),
"Rescan" (`POST /api/worktree/refresh`). Events `worktree.updated/resolved`.

## 15. Machines (Exp, `machines` flag)
`GET /api/experimental/machine`: name, status (online/offline/updating with `Machine.UpdateState`), version.
Add → `POST /api/experimental/machine` {name, reach[]} → shows `Machine.Invite.join` string with copy/share + QR and expiry countdown.
Update → `POST …/{name}/update` {mode: drain|force}; Remove (confirm). File browse → `GET /api/experimental/machine/file/list?path=` (reuses Files UI; open via `…/file/ticket` URL for download).

## 16. Notifications
### 16.1 This device (local)
Master switch; categories (Android channels, 09 §1.3) each with a link to system channel settings;
"Notify when": Session finishes (all | only sessions I sent from this phone) · Needs permission/answer · Errors.
Background connection: Off | While sessions run (default) | Always (09 §2). "Send test notification" (local).
### 16.2 Per session
Session overflow → "Notifications: All | Only when it needs me | Off" (local per-session pref; Off with "for 1 h / 8 h / until I turn it on").
### 16.3 Server-wide (Exp)
`GET /api/experimental/push`: read-only list of phones registered for push on this server (e.g. the official app), with a link to remove one (`DELETE /api/experimental/push/device/{id}`, confirm).

## 17. Experimental features (local)
Master "Show experimental features" (default off) + per-feature switches (Files edit, Blobs/media,
Artifacts, MCP apps, Automations, Machines, Secrets, Persistent terminals, Jobs, Context breakdown,
Event log, Voice mode, Session export/import). A feature shows only if its local switch is on AND server supports it.
Shows server flags from `GET /api/experimental/flag` read-only.

## 18. Configuration
- `GET /api/config`: list of `Config.Entry` (documents/directories) lowest → highest priority;
  each expandable to a read-only JSON tree with source path; copy path.
- Shell: `GET /api/config/shell` options (path, name, acceptable) as inline `OcChoiceCards`
  radio cards → `PATCH /api/experimental/config` {shell} (Exp); the row shows the current shell and
  expands the cards in place.
- Experimental server switches (Exp): mcp_apps, env_secrets → `PATCH /api/experimental/config` {experimental:{…}}.
- Locations (developer): `GET /api/debug/location` list; "Reload all" → `POST /api/location/reload` (confirm: "Cancels pending permissions and forms").
- Migration status: `GET /api/experimental/migration/v1` progress (shown only while running).

## 19. Pair another device
`POST /api/pair` → `PairingCode {code, expires_in}` → show QR of JSON `{"code","urls":[activeUrl, …known baseUrls],"name"}` and the `opencode-native://pair` link, countdown; 403 → "Pairing is turned off on this server".

## 20. Usage (Exp)
`GET /api/experimental/usage/limits`: workspace, Go allowance meter (`LinearWavyProgressIndicator`), budgets list (model, used/limit), "Open usage page" (usageURL).
Stats: `GET /api/experimental/session/stats?from=&to=&timezone=<device tz>&tools=summary[&project=]`: range `ButtonGroup` 24h | 7d | 30d;
cards: sessions, messages, cost, tokens; per-model usage table; tool reliability (success %, failures) list; activity sparkline (Canvas).

## 21. Web search
`GET /api/websearch/provider` list (radio-less, informational) + "Try a search" field → `POST /api/websearch` {query, providerID?} result cards. Event `websearch.updated`.

## 22. About & diagnostics
App version/build/commit, server version (`server.info`), licenses (OSS licenses screen generated by
`com.google.android.gms:oss-licenses-plugin` alternative: `app.cash.licensee` + custom screen),
links (opencode docs, repo), Diagnostics: export logs (ring buffer → share .txt), connection test
(per address latency), "Motion lab" (developer: all named motions M1–M15 playable), Developer
options (shown after 7 taps on version): event log viewer (raw SSE, last 500), heap dump trigger
(`POST /api/debug/heap-dump?directory=` with strong warning), clear caches.
