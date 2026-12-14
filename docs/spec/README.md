# opencode-native — product & engineering spec

Status: **v1.0 (2026-12-12)**. Target: a complete, native Android client for opencode servers,
built with Kotlin + Jetpack Compose + **Material 3 Expressive**, covering every capability the
opencode server API exposes (see [api/endpoints.md](api/endpoints.md)) plus the desktop app's
built-in panels (Review/Git, Files, Context, Terminal, /btw, Goal, Details/Extensions, MCP apps).

This spec is written for implementing agents. It is prescriptive: names, files, tokens, copy,
API calls and motion are decided here. If something is missing or contradictory, stop and ask the
owner, then fix the spec in the same PR. Never invent API behaviour: the source of truth for the
wire is [`api/openapi.json`](api/openapi.json) (generated docs: [endpoints](api/endpoints.md),
[schemas](api/schemas.md); regenerate with `scripts/gen_api_docs.py`).

## Documents

| # | File | Contents |
| --- | --- | --- |
| 00 | [00-product.md](00-product.md) | Scope, principles, feature matrix (API → feature → screen), experimental gating |
| 01 | [01-design-system.md](01-design-system.md) | M3 Expressive theme: color, type, shape, motion, elevation, icons, spacing, haptics, `Oc*` component catalog |
| 02 | [02-architecture.md](02-architecture.md) | Modules, MVI contract, DI, data layer, persistence, errors, logging, strings |
| 03 | [03-navigation.md](03-navigation.md) | Routes, adaptive scaffold (phone/foldable/tablet), deep links, predictive back, transitions |
| 04 | [04-connect.md](04-connect.md) | Onboarding, servers, pairing (QR/link/manual), auth, connection health |
| 05 | [05-home.md](05-home.md) | Home: projects, sessions list, search, inbox, new session |
| 06 | [06-session.md](06-session.md) | Session screen: header, transcript, every message/tool row, composer, requests (permission/form/question), queue, revert, fork, share/export |
| 07 | [07-panels.md](07-panels.md) | Session side panels: Review (Git), Files, Context, Terminal, Shells & Jobs, /btw, Goal, Details/Extensions, Media, Artifacts, MCP apps |
| 08 | [08-settings.md](08-settings.md) | Settings tree: appearance, providers/integrations/credentials, models, agents, commands, skills, MCP, plugins, permissions, secrets, automations, worktrees, machines, notifications, voice, config, usage, about |
| 09 | [09-system.md](09-system.md) | Notifications (on-device via foreground sync), OpenTunnel remote access, widgets, quick settings tile, share target, app shortcuts, voice/dictation |
| 10 | [10-networking.md](10-networking.md) | HTTP client, auth, SSE event stream & reconciliation, WebSockets (PTY), file transfer, caching, retries, every repository's API mapping |
| 11 | [11-quality.md](11-quality.md) | Testing strategy, accessibility, performance budgets, i18n, security, release, acceptance checklist |
| 12 | [12-roadmap.md](12-roadmap.md) | Implementation phases, PR breakdown, definition of done |

## How to use this spec (agents)

1. Read `AGENTS.md`, then 00–03 fully before touching UI.
2. Load `.agents/skills/material-expressive-skill` before building or reviewing any UI.
3. Implement phase by phase ([12-roadmap.md](12-roadmap.md)); each PR cites the spec sections it implements.
4. Each screen section has: **Purpose · Route · Layout (per window class) · Components · State · Actions · API · Events (SSE) · Motion · Empty/Loading/Error · Accessibility · Tests**. Every bullet is a requirement.

## Conventions

- "MUST/SHOULD/MAY" per RFC 2119.
- Compose names are exact (`LargeFlexibleTopAppBar`, `ButtonGroup`, …) from Compose Material3 1.5 (BOM 2026.12.00).
- `Oc*` = our design-system wrappers in `:core:designsystem` (catalog in 01 §9).
- String resources are given as `name = "English copy"`; names are module-prefixed.
- Motion tokens refer to `MaterialTheme.motionScheme.*Spec()` (01 §5).
- API references use `METHOD /path` (operationId) exactly as in endpoints.md.
