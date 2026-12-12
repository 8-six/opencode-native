# 00 — Product

## 1. Vision

A phone-first, tablet-great, **fully native** opencode client. Everything you can do from the
opencode desktop/web app against a server you can do from Android: start and steer coding agent
sessions, answer permission/questions, review diffs, browse files, run terminals, manage
providers/models/MCP/plugins/skills, automations and machines — with Material 3 Expressive
craft, offline-tolerant caching and notifications when work finishes or needs you.

Non-goals (v1): running an opencode server on the phone; editing files with a full IDE editor
(we provide view + quick edit of single files, see 07 §3.6); embedding a web view as app shell;
KMP/iOS. The browser-tunnel (`/api/experimental/browser/tunnel`) and the client-hosted MCP
WebSocket (`/api/experimental/client-mcp`) are desktop-only server features and are out of scope.

## 2. Principles

1. **Server is the source of truth.** REST snapshots are authoritative; the SSE stream
   (`GET /api/event`) keeps them live. Never fake state that the server didn't confirm, except
   explicitly optimistic actions listed in 10 §6.
2. **Expressive, not noisy.** M3 Expressive shapes, springs and emphasized type for hero
   moments (send, agent working, request arrives, goal reached). Utilitarian surfaces (lists,
   settings, diffs) use standard density and quiet motion.
3. **Thumb-first.** Primary actions in the bottom 40% of the screen on phones (composer,
   floating toolbar, FAB). ≥ 48dp targets. One-hand reachable request answers.
4. **Interruptible.** Every long operation is cancellable, every destructive one is undoable
   (snackbar Undo) or confirmed (dialog), every in-flight request survives rotation and process
   death (state restoration via `SavedStateHandle` + persisted drafts).
5. **Adaptive.** Compact = single pane; Medium = list-detail; Expanded+ = list-detail +
   supporting pane (panels). Foldables respect hinge/posture.
6. **Private.** Secrets in Android Keystore-backed storage. Never log message text, file
   contents, tokens, server URLs.

## 3. Personas & top jobs

- **On-the-go developer**: kicks off sessions from the phone, answers permission prompts from
  notifications, reviews diffs before commit.
- **Tablet power user**: runs several sessions side by side, uses terminal & files panes.
- **Operator**: manages providers, MCP servers, automations, machines for a team server.

Top jobs (must be ≤ 3 taps from launch): open last session; send a prompt; answer pending
permission; see what changed (Review); stop the agent; start a new session in a recent project.

## 4. Feature matrix

Legend: **Core** = phase 1–3; **Full** = phase 4–6; **Exp** = behind the server experimental
flag and/or our "Experimental features" toggle (08 §17). Gating rule: an Exp feature is shown
only when `GET /api/experimental/flag` (experimental.flag.get) or config shows it enabled AND
the endpoint did not return 404/403/501 on first use; otherwise its entry point is hidden (not
disabled).

| Area | Feature | API (operationId) | Screen (spec §) | Tier |
| --- | --- | --- | --- | --- |
| Connect | Server info / health | server.info | 04 §4 | Core |
| Connect | Pair by code/QR/link | server.connect (GET /auth/connect/{code}) | 04 §3 | Core |
| Connect | Issue pairing code for another device | server.pair | 08 §19 | Full |
| Connect | Locations & reload | location.get, location.reload, debug.location.* | 08 §18 | Full |
| Home | Projects list / update / archived | project.list, project.update | 05 §2 | Core |
| Home | Sessions list, search, filter, paging | session.list | 05 §3 | Core |
| Home | Active sessions | session.active, session.status events | 05 §3 | Core |
| Home | New session (project, worktree, agent, model) | session.create, worktree.*, vcs.branch.list | 05 §5 | Core |
| Session | Transcript (all message types) | session.message.list/get, session.* events | 06 §3 | Core |
| Session | Send prompt w/ files, agents, skills, mentions | session.prompt, experimental.blob.create, fs.find | 06 §4 | Core |
| Session | Steer vs queue, inbox management | session.inbox.list/update/cancel | 06 §4.8 | Core |
| Session | Interrupt / resume | session.interrupt | 06 §2 | Core |
| Session | Slash commands | command.list, session.command | 06 §4.5 | Core |
| Session | Skills activate | skill.list, experimental.session.skill | 06 §4.5 | Full |
| Session | Shell `!cmd` | session.shell | 06 §4.6 | Core |
| Session | Switch agent / model / variant | agent.list, model.list, session.switchAgent/switchModel | 06 §4.4 | Core |
| Session | Permissions (once/always/reject) | session.permission.*, permission.asked/replied | 06 §5.1 | Core |
| Session | Forms / questions | session.form.*, form.* events | 06 §5.2 | Core |
| Session | Compact | session.compact | 06 §2.3 | Core |
| Session | Revert (stage/clear/commit) | session.revert.* | 06 §6 | Core |
| Session | Fork | session.fork | 06 §7 | Core |
| Session | Rename, archive, delete, move, metadata | session.update/remove/move | 06 §2.3 | Core |
| Session | Mark viewed | session.view | 06 §3.9 | Core |
| Session | Background running tools | session.background | 06 §2.3 | Full |
| Session | Synthetic message | session.synthetic | 06 §4.10 | Full |
| Session | Session environment vars | session.environment | 07 §8.4 | Full |
| Session | Wait | experimental.session.wait | (internal) | Exp |
| Session | Export / import transcript | experimental.session.export/import | 06 §2.3, 05 §6 | Exp |
| Session | Event log | experimental.session.log | 07 §4.4 | Exp |
| Session | Instructions entries | experimental.session.instructions.* | 07 §8.3 | Exp |
| Panels | Review: per-turn diff | session.diff | 07 §2 | Core |
| Panels | Git: status, branch, base, diff modes, init | vcs.get/status/base/diff/branch.list/init | 07 §2 | Core |
| Panels | Files: list, find, read, write, watch | fs.list/find/read, experimental.fs.write/watch/unwatch | 07 §3 | Core (write: Exp) |
| Panels | Context usage & raw context | session.context, experimental.session.contextUsage/contextRaw | 07 §4 | Core/Exp |
| Panels | Terminal (PTY) | pty.* (+ WebSocket connect) | 07 §5 | Full |
| Panels | Persistent terminals | experimental.persistentPty.* | 07 §5.7 | Exp |
| Panels | Shells (non-interactive) | shell.* | 07 §6 | Full |
| Panels | Jobs | experimental.job.list/cancel | 07 §6.4 | Exp |
| Panels | /btw side question | session.generate | 07 §7 | Full |
| Panels | Goal | rpc.call `opencode.goal/get`, session.command `goal` | 07 §8.1 | Full |
| Panels | Details/Extensions (MCP, plugins, skills per session) | mcp.list, plugin.list, skill.list | 07 §8.2 | Full |
| Panels | Media & blobs | experimental.media.get, experimental.blob.* | 07 §9 | Exp |
| Panels | Artifacts | experimental.artifacts.* | 07 §10 | Exp |
| Panels | MCP apps | experimental.mcp.app.resource/call | 07 §11 | Exp |
| Panels | References | reference.list, reference.updated | 07 §8.2 | Full |
| Settings | Providers & integrations (key/OAuth/command/external) | provider.*, integration.* | 08 §3 | Core |
| Settings | Credentials | credential.* | 08 §4 | Full |
| Settings | Models (list, default, visibility) | model.list, model.default | 08 §5 | Core |
| Settings | Agents | agent.list/get | 08 §6 | Full |
| Settings | Commands | command.list | 08 §7 | Full |
| Settings | Skills (+ files) | skill.list, experimental.skill.file | 08 §8 | Full |
| Settings | MCP servers (add/remove/connect/OAuth) | mcp.list, experimental.mcp.*, mcp.resource.catalog | 08 §9 | Full |
| Settings | Plugins (check/update/gui) | plugin.list/check/update | 08 §10 | Full |
| Settings | Saved permissions | permission.saved.*, permission.request.list | 08 §11 | Full |
| Settings | Secrets (env) | experimental.secret.* | 08 §12 | Exp |
| Settings | Automations | experimental.automation.* | 08 §13 | Exp |
| Settings | Worktrees | worktree.* | 08 §14 | Full |
| Settings | Machines | experimental.machine.* | 08 §15 | Exp |
| Settings | Notifications (on-device from SSE); server push devices read-only | experimental.push.get | 08 §16, 09 §1 | Core |
| Settings | Config view & patch, shells | config.get, config.shells, experimental.config.update | 08 §18 | Full |
| Settings | Usage limits & stats | experimental.usage.limits, experimental.session.stats | 08 §20 | Exp |
| Settings | Web search providers | websearch.providers, websearch.query | 08 §21 | Full |
| Settings | Spaces (sync KV) | experimental.space.* | — (used internally for app prefs sync, 10 §9) | Exp |
| Generate | Image / speech / transcription / video / decisions | experimental.generate.* | 09 §5, 07 §9 | Exp |
| Voice | Dictation (on-device / server transcription), realtime voice | experimental.generate.transcription, experimental.voice.* | 09 §5 | Full/Exp |
| System | Foreground sync notifications, widget, QS tile, share, shortcuts | — | 09 | Core/Full |
| Debug | Heap dump, migration status | debug.heapDump, experimental.migration.v1.status | 08 §22 | Exp (dev only) |

Coverage rule: CI test `ApiCoverageTest` (11 §2.5) parses `docs/spec/api/openapi.json` and fails
if an operationId is neither mapped in `:core:network` nor listed in
`docs/spec/api/excluded-operations.txt` (desktop-only or deprecated operations; each line is one operationId).
