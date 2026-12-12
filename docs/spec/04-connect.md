# 04 — Connect: onboarding, servers, pairing, auth

Module: `:feature:connect`. Skills: `m3-components`, `m3-content-design`, `m3-accessibility`.

## 1. Model

`ServerProfile { id: UUID, name, baseUrls: List<String> (ordered candidates), username = "opencode",
authKind: None | Password | PairingToken, createdAt, lastConnectedAt, color (seed for avatar),
notify: Boolean }`. Secrets (`password` or pairing `token`) in `SecretStore` under
`server/<id>/secret`. Auth header for every HTTP/WS request:
`Authorization: Basic base64(username:secret)` when a secret exists (pairing token is used as
the password, per API docs).

Connection resolution: try `baseUrls` in order with `GET /api/info` (timeout 4 s each, in
parallel with 250 ms stagger, first success wins); the winner is cached as `activeUrl` for the
session of the process and re-resolved on network change (`ConnectivityManager` callback).

## 2. Onboarding (first launch only, route `Onboarding`)

Purpose: get the user to a working server in ≤ 2 steps.

Layout (compact): full-screen `Column`, top 45% hero: 160dp `MaterialShapes.Cookie12Sided` in
`primaryContainer` slowly rotating (`slowSpatial` infinite 0→360° over ~40 s, stops when
reduced motion) with the opencode wordmark (vector) centered; `displayMediumEmphasized`
"Code with agents, anywhere"; `bodyLarge` "Connect to an opencode server running on your
computer or in the cloud." Bottom: vertical stack of buttons (full width, 56dp, `ButtonDefaults.MediumContainerHeight`):
1. `Button` (filled) icon `qr_code_scanner` "Scan pairing code" → PairScan.
2. `FilledTonalButton` icon `link` "Paste pairing link" → reads clipboard; if a valid pairing
   payload → PairConfirm sheet; else opens a text-field dialog.
3. `TextButton` "Enter address manually" → ServerEdit(null).
Footer `bodySmall`: "Run `opencode pair` on your computer to get a code." (monospace span).
Medium/expanded: hero left (50%), actions right, vertically centered.
Motion: hero shape enters scale 0.6→1 (`slowSpatial`), text fades in staggered 60 ms (`defaultEffects`).

## 3. Pairing

### 3.1 Payload formats (parser `PairingLinkParser` in `:core:data`, exhaustive unit tests)
- JSON `{"code": string, "urls": string[], "name"?: string}` (e.g. QR content).
- `https://opencode.ai/pair#<base64url(JSON above)>`.
- `opencode-native://pair?code=…&url=…&url=…&name=…` and `opencode://pair?…` (accept both).
- A bare `http(s)://host[:port]/auth/connect/<code>` link (single URL).
- Pasted text containing any of the above, possibly line-wrapped by a terminal: join lines
  that continue a URL (next line starts with indentation and URL-safe chars), take the first match.
Normalize URLs to origin (scheme+host+port, no path/query/credentials). Drop loopback
addresses (`127.0.0.0/8`, `::1`, `localhost`) when any non-loopback exists. Never log `code`.

### 3.2 Scan (route `PairScan`)
Full-screen CameraX preview (`camera-compose` `CameraXViewfinder`) + ML Kit barcode
(QR only). Overlay: 260dp rounded-28 cutout with corner brackets (primary, 4dp stroke) that
pulse (`defaultEffects`) while searching and morph to a filled check `MaterialShapes.Circle` +
`check` icon on success (`fastSpatial`), haptic `confirm`. Top bar: back, torch toggle
(`IconToggleButton`), "Paste" text button. Permission denied → `OcEmptyState` with
"Allow camera" (opens app settings) and "Paste link instead".

### 3.3 Confirm (`PairConfirmSheet`, `OcSheet` skipPartiallyExpanded)
Shows server name (payload `name` or first host), list of addresses (`OcListItem` with `lan`/`public`
icons; LAN = private ranges/`.local`/Tailscale `100.64/10`/`*.ts.net`; Remote = https tunnel addresses from `opencode pair --remote` (OpenTunnel), icon `public`), editable "Name on this
device" `OutlinedTextField`, toggle "Notify me on this phone" (default on; 09 §1).
Primary `Button` "Connect". On tap: `GET {url}/auth/connect/{code}` with header
`Accept: application/json` against each address (as §1) → `PairingSession {token}` → store
token, profile with `authKind=PairingToken`, then `GET /api/info` to verify, then navigate
`Home` (replaceAll) and, if notify on, enable background connection notifications (09 §2).
Errors: 404/410 → "This code expired. Run `opencode pair` again."; network → "Couldn’t reach
any address in this code" + per-address details expandable; 403 → "Pairing is turned off on
this server".

## 4. Server list (route `ServerList`; also Settings › Servers)

`LargeFlexibleTopAppBar` "Servers". `LazyColumn` of segmented `OcListItem`s:
leading `OcAvatar` (server color, first letter, 40dp, `MaterialShapes.Cookie9Sided`), headline
name, supporting "`host` · v`version`" (version from last `server.info`), trailing
`OcStatusChip` (Connected/Offline/Checking). Tap → set active, `Home(serverId)`. Long-press /
trailing overflow menu: Edit, Copy address, Re-pair, Notifications on/off, Remove (confirm
dialog "Remove *name*? Cached sessions on this device are deleted. The server isn’t changed.").
FAB menu (`FloatingActionButtonMenu`, M10): Scan code, Paste link, Add manually.
Health polling: on screen visible, `GET /api/info` every 15 s per server (max 4 concurrent).

## 5. Manual add/edit (route `ServerEdit`)

`MediumFlexibleTopAppBar` "Add server"/"Edit server", form (`OutlinedTextField`s, IME actions Next):
1. Name (optional; default host).
2. Address (required) — accepts `host:port`, adds `http://` if scheme missing; validates URL;
   supporting text "Use your computer’s LAN, Tailscale or tunnel address. Default port is 4096."
3. Username (default "opencode", collapsed under "Advanced").
4. Password (`visualTransformation` toggle `visibility` icon; "Leave empty if the server has no
   password (`OPENCODE_SERVER_PASSWORD`).").
5. Additional addresses (Advanced): chips input.
Bottom bar: `Button` "Test & save". Test runs `GET /api/info` showing an inline result card:
success (success container, version, hostname) or error (error container + reason + "Save anyway").
Cleartext warning: if `http://` and host is not private/Tailscale → warning card
"Traffic to this address isn’t encrypted. Use HTTPS or a private network."
401 → field error on Password "Wrong password".

## 6. Connection health (global)

`ConnectionManager` exposes `StateFlow<ConnectionState>` per server: `Connecting`, `Connected(version, latencyMs)`,
`Reconnecting(attempt, nextInMs)`, `Offline(reason)`, `Unauthorized`.
- Home and Session top bars show `OcStatusChip` only when not Connected (M13).
- Offline banner (below top bar, `errorContainer`): "Offline — showing saved data" + Retry.
- Unauthorized: full-screen blocking `OcErrorState` "Sign in again" → ServerEdit / re-pair.
- Reconnect backoff: 0.5, 1, 2, 4, 8, 15, 30 s (cap), jitter ±20%, immediate on network-available
  and on app foreground.
