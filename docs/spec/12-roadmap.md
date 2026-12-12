# 12 — Roadmap & PR plan

Each phase ends with a demoable build and green CI. PRs ≤ ~800 changed lines where possible.

## Phase 0 — Foundation (in place: scaffold)
- [x] Gradle build-logic, catalog, CI, ktlint/spotless, skills, AGENTS.md
- [ ] Add modules from 02 §1 (empty + DI wiring) and catalog deps from 02 §10
- [ ] Design system: theme (color/typography/shapes/motion), icons pipeline, `Oc*` catalog skeletons with previews + screenshot tests
- [ ] `:core:model` generated-style models for Session/Message/Event/Permission/Form/Model/Agent/Project; JSON config + Unknown fallbacks
- [ ] `:core:network` client, auth, error mapper, SSE decoder; `ApiCoverageTest` (starts with excluded list = all unimplemented, list shrinks every PR)

## Phase 1 — Connect & Home
04 complete; 05 §1–4; Room + SessionSyncEngine for lists; ConnectionManager; fake server flavor.

## Phase 2 — Session core
06 §1–5, 8–11: transcript (all rows), composer (text, @mentions, slash commands, attachments via data URI), steer/queue/inbox, stop,
permissions & forms docks, model/agent pickers, outbox; 05 §5 new session.

## Phase 3 — Review, Files, Context
07 §1–4; 06 §6–7 revert/fork; markdown/code/diff renderers at full fidelity; adaptive panes (03 §2).

## Phase 4 — Terminal & Shells, Settings core
07 §5–6; 08 §1–11, 14, 16.1–16.2, 17–19, 21–22.

## Phase 5 — System
09 §1–2 (foreground sync notifications + actions), §3, §4; widgets; share target; shortcuts; QS tile.

## Phase 6 — Voice
09 §5 dictation (release workflows already in place, 11 §7).

## Phase 7 — Experimental surface
07 §7–11 (btw, goal, details, instructions, env, media, artifacts, MCP apps), 08 §12, 13, 15, 16.3, 20; realtime voice; spaces sync.

## Phase 8 — Polish
Motion lab sign-off (M1–M15), baseline profiles, macrobenchmarks, accessibility audit, translations scaffold, Play listing.

## Decisions (2026-12-12)
1. Notifications: no FCM/relay; on-device from the SSE foreground service. Remote access via OpenTunnel addresses from `opencode pair --remote`.
2. Distribution: GitHub Releases only (rolling nightly prerelease + tagged releases).
3. Name: "OpenCode" label is fine; nightly shows "OpenCode Nightly".
