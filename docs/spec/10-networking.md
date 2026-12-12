# 10 — Networking & data

Modules: `:core:network`, `:core:data`, `:core:database`.

## 1. HTTP client
- One base `OkHttpClient` (`@Singleton`): connect 10 s, read 30 s (0 for streams), write 30 s,
  `retryOnConnectionFailure=true`, 50 MB disk cache (`cacheDir/http`) used only for `fs.read`,
  `experimental.media.get`, blob content, provider logos. HTTP/2 when TLS.
- Per server `newBuilder()` adds: `AuthInterceptor` (Basic `username:secret`, 04 §1),
  `BaseUrlInterceptor` (rewrites placeholder host to `activeUrl`), `UserAgentInterceptor`
  (`opencode-native/<version> (Android <sdk>)`), `ErrorBodyInterceptor` (parses `_tag` errors).
- Debug builds: `HttpLoggingInterceptor` at BASIC only, with header redaction for `Authorization`, `x-opencode-*`.
- JSON: `Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true; classDiscriminator = "type" }`;
  unions use `@JsonClassDiscriminator` matching wire fields (`type`, `status`, `_tag`). Unknown discriminator values decode to an `Unknown(raw: JsonObject)` fallback (custom polymorphic default deserializer) — never crash on new server types.
- Location param: encode `location[directory]=<dir>` (bracket form) on every location-scoped call.

## 2. API surface (`OpenCodeApi`)
One `suspend fun` per operationId (excluded list in api/excluded-operations.txt), named camelCase
of the operationId (`session.message.list` → `sessionMessageList`). Hand-written over OkHttp (no Retrofit) in files per tag
(`SessionApi.kt`, `VcsApi.kt`, …) to keep control of streaming/bodies. Models in `:core:model` mirror schemas.md names
(`Session.Info` → `SessionInfo`, `Session.Message.Assistant.Tool` → `AssistantToolPart`); keep a mapping table in `:core:model/README.md`.
`ApiCoverageTest` (11 §2.5) enforces coverage.

## 3. Event stream (SSE)
- `GET /api/event` (no `types` filter; we need all) with `Accept: text/event-stream`, OkHttp SSE `EventSources`.
- First frame `server.connected` {stream}. The server sends heartbeats every 15 s → client watchdog: no bytes for 45 s ⇒ reconnect.
- The stream is **volatile**: events during disconnection are lost; overflow (> 4,096 queued) closes the connection.
- Decode each `data:` JSON to `ServerEvent` sealed hierarchy (all event types from api/endpoints.md `event.subscribe` enum + `V2Event.rpc`, `experimental.space.*`), unknown → `ServerEvent.Unknown`.
- Decode on `Dispatchers.Default`, emit into a `SharedFlow<ServerEvent>(extraBufferCapacity = 1024, onBufferOverflow = SUSPEND)` per server; text/reasoning/tool deltas are **coalesced per frame** (16 ms) by `DeltaBatcher` before Room writes to avoid write amplification.
- Reconnect policy: 04 §6 backoff; on every (re)connect run **Resync** (§5.3).

## 4. WebSockets
PTY and persistent PTY (07 §5): OkHttp `WebSocket`, ticket auth (single-use; fetch a fresh ticket per connect),
ping interval 20 s, reconnect with cursor. Close codes ≥ 4000 from server → show message and stop retrying.

## 5. Sync engine (`SessionSyncEngine`)
### 5.1 What is synced
Per server: projects, session list pages (as viewed), active sessions, pending permissions & forms (server-wide),
and **full message state for "watched" sessions** (open on screen, running in background service, or pinned+recent ≤ 5).
### 5.2 Event → projection (Room transactions)
| Events | Effect |
| --- | --- |
| `session.created/renamed/metadata.updated/permissions/archived/unarchived/moved/forked/usage.updated/viewed/agent.selected/model.selected` | upsert `sessions` row fields from event data; if fields missing, refetch `session.get` |
| `session.deleted` | delete session + messages + drafts; navigate away if open (snackbar "Session deleted") |
| `session.status` | `sessions.status` (idle/busy/retry + retry info) |
| `session.execution.started/succeeded/failed/interrupted` | busy flags, outcome; on terminal → schedule message refetch of last assistant message (authoritative) |
| `session.inbox.enqueued/delivered/cancelled/delivery.changed` | `inbox` table |
| `session.step.started/first-token/streamed/ended/failed` | create/update assistant message shell (time, tokens, cost, finish) |
| `session.text.started/delta/ended`, `session.reasoning.*` | append/finish content part at `ordinal` |
| `session.tool.input.started/delta/ended`, `session.tool.called/progress/durable/success/failed` | tool part state machine streaming→running→completed/error |
| `session.retry.scheduled` | assistant `retry` info |
| `session.compaction.started/delta/ended/failed` | compaction message |
| `session.synthetic`, `session.skill.activated`, `session.shell.started/ended`, `session.instructions.updated` | corresponding message rows |
| `session.revert.staged/cleared/committed` | session `revert` field; on commit, refetch messages |
| `permission.asked/replied`, `form.created/replied/cancelled` | `requests` table |
| `project.updated`, `worktree.*`, `vcs.branch.updated` | project/vcs caches |
| `filesystem.changed`, `reference.updated` | invalidate file/ref caches (UI observers) |
| `pty.*`, `persistent-pty.*`, `shell.*`, `experimental.job.updated` | terminal/shell/job state flows (memory) |
| `agent/command/skill/plugin/provider/model/integration/credential/config/mcp.*/websearch.updated` | invalidate corresponding in-memory catalogs (refetch lazily) |
| `experimental.push.updated`, `artifact.updated`, `env_secret.updated` | refetch respective page if visible |
| `location.shutdown` | mark location caches stale; show "Server reloaded" snackbar |
| `installation.updated/update-available` | Settings › About badge "Server update available" |
| `tui.*` | ignored (TUI-only) |
| `V2Event.rpc` | dispatch to `RpcEventBus` (Goal, future plugin RPCs) |
Ordering: apply in arrival order; durable events carry `durable.seq` per aggregate — store `lastSeq` per session and ignore events with seq ≤ lastSeq (duplicates after resync).
### 5.3 Resync on (re)connect
1. `GET /api/session/active`, `GET /api/permission/request`, `GET /api/form`, project list.
2. For each watched session: if Exp `experimental.session.log` is available → `GET …/log?after=<lastSeq>` (no follow) and apply durable events; else refetch `GET /api/session/{id}` + last 50 messages and reconcile by id (server wins).
3. Refresh visible list pages (first page only).
Resync must complete < 1.5 s on a good connection for the open session (perf budget 11 §4).

## 6. Optimistic actions (only these)
Send prompt (pending bubble until `session.inbox.enqueued`/user message arrives; failure → bubble error state with Retry/Delete),
permission/form reply (dock collapses immediately; restored on failure), archive/pin/rename (revert on failure with snackbar).

## 7. Room schema (v1; export schemas to `core/database/schemas/`, migrations tested)
`servers_cache(serverId PK, version, lastInfoJson)`, `projects(serverId, id, json, updatedAt)`,
`sessions(serverId, id, parentId, projectId, title, status, busy, outcome, timeCreated, timeUpdated, timeIdle, timeViewed, archived, cost, tokensJson, agent, modelJson, locationDir, json)`,
`messages(serverId, sessionId, id, type, timeCreated, json, seq)`, index (sessionId, timeCreated),
`inbox(serverId, sessionId, id, delivery, json)`, `requests(serverId, id, sessionId, kind, json, time)`,
`drafts(serverId, key, text, attachmentsJson, mentionsJson, updatedAt)`, `outbox(serverId, sessionId, localId, payloadJson, createdAt, state)`,
`btw(serverId, sessionId, id, question, answer, state, time)`, `notification_ledger(serverId, id, time, clearedAt)`.
Messages store full JSON of `Session.Message.Info` + denormalized columns; content parts updated in place.
Cache eviction: messages of sessions not opened for 30 days; max 200 sessions with messages per server.

## 8. Rendering helpers (`:core:ui`)
- Markdown: `commonmark-java` + GFM extensions → our AST → Compose; incremental re-parse of last block only while streaming.
- Syntax highlighting: `dev.snipme:highlights` (KMP, Kotlin) with theme mapped to `LocalOcCodeColors`; languages by extension/fence;
  highlight off-main, cached by (hash, theme); > 5,000 lines → plain.
- Diff parsing: unified patch parser (`DiffParser.kt`) → hunks/lines with intra-line word diff (Myers on tokens) for line pairs.
- Formatters: relative time (`DateUtils`), tokens ("12.3K"), cost ("$0.042"; < $0.01 → "<$0.01"), durations ("1m 12s").

## 9. Spaces (Exp, internal)
Not user-facing in v1. Reserved: syncing app prefs across the user's devices through `experimental.space.*` (space name `opencode-native.prefs`). Do not implement until phase 7.

## 10. Repositories (`:core:data`)
| Repository | Responsibilities (API) |
| --- | --- |
| `ServerRepository` | profiles, secrets, info, pairing (server.info, server.connect, server.pair) |
| `ConnectionManager` | active URL resolution, SSE lifecycle, state |
| `ProjectRepository` | project.list/update, location.get |
| `SessionRepository` | session.list/get/create/update/remove/fork/move/agent/model/active/view/background/environment/compact/interrupt, revert.*, export/import |
| `MessageRepository` | message.list/get, context, prompt, command, shell, synthetic, skill, inbox.* , outbox |
| `RequestRepository` | session.permission.*, permission.request.list, session.form.*, form.list, permission.saved.* |
| `VcsRepository` | vcs.*, session.diff, worktree.* |
| `FileRepository` | fs.*, experimental.fs.*, blob/media |
| `TerminalRepository` | pty.*, persistentPty.*, shell.*, job.* |
| `CatalogRepository` | agent, command, skill, model, provider, integration, credential, mcp, plugin, reference, websearch, config, flag |
| `AutomationRepository`, `MachineRepository`, `SecretRepository`, `ArtifactRepository`, `UsageRepository`, `PushRepository`, `GenerateRepository`, `VoiceRepository`, `RpcRepository` | respective endpoints |
