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
09 §1 (foss: foreground sync notifications), §2, §3, §4; notification actions; widgets; share target; shortcuts; QS tile.

## Phase 6 — Push relay & voice
Deploy relay (fork of opencode-mobile/relay with our FCM project; `wrangler deploy`), 09 §1.2–1.3 play flavor; 09 §5 dictation;
release workflow (11 §7).

## Phase 7 — Experimental surface
07 §7–11 (btw, goal, details, instructions, env, media, artifacts, MCP apps), 08 §12, 13, 15, 16.3, 20; realtime voice; spaces sync.

## Phase 8 — Polish
Motion lab sign-off (M1–M15), baseline profiles, macrobenchmarks, accessibility audit, translations scaffold, Play listing.

## Open questions (owner to decide; defaults assumed until answered)
1. Relay hosting: Cloudflare account & FCM project ownership (default: owner's Cloudflare + new Firebase project "opencode-native").
2. Distribution: Play Store + GitHub Releases, or GitHub/F-Droid only (default: GitHub Releases for both flavors; Play later).
3. Brand: name "OpenCode" vs distinct name to avoid confusion with the official app (default: "opencode native" label, own icon).
