# 09 — System integration: notifications, background, widgets, share, voice

Module: `:feature:system` (+ `:feature:voice`). Skills: `m3-content-design` (notification copy), `m3-accessibility`.

## 1. Notifications

### 1.1 Transports (flavors)
- **`play` flavor** (default): push via a **relay** (FCM) + foreground SSE.
- **`foss` flavor**: no Google services; foreground SSE service only (§2).
`NotificationTransport` interface in `:core:data`; flavor-specific implementation in `:feature:system/src/<flavor>`.

### 1.2 Relay & registration (play)
The relay is our own deployment of the open-source notify relay
(`anomalyco/opencode-mobile/relay`, Cloudflare Worker, MIT) configured with **our** Firebase
project's FCM credentials. URL in `BuildConfig.RELAY_URL` (Gradle property `opencode.relayUrl`,
default empty → push disabled with a settings notice). Deploying the relay is an ops task in 12 §Phase 6.

Registration per server (on pairing with "Notify me" on, on FCM token refresh, and every 7 days or when `expiresAt` < 3 days):
1. Ensure device ECDH P-256 key pair for this server: generated in Android Keystore
   (`KeyGenParameterSpec(PURPOSE_AGREE_KEY)`, API 31+; API 29–30: software key wrapped with a Keystore AES key). `deviceID` = random UUID per server (persisted).
2. `POST {RELAY_URL}/v2/register` {token: <FCM token>, environment: "fcm", ref: <deviceID>} → {callbackURL, expiresAt}. 3 s timeout; failure → retry with WorkManager (exponential, network constraint).
3. `PUT /api/experimental/push/device/{deviceID}` {callbackURL, expiresAt, publicKey: base64(standard, padded) of the 65-byte uncompressed X9.63 point, platform: "android", name: "<device model>", settings: {default: "all"}} → `Push.Registered {publicKey}` (server key) stored in SecretStore.
4. Derive key: `secret = HKDF-SHA256(ikm = ECDH(devicePriv, serverPub), salt = UTF-8(deviceID), info = UTF-8("OpenCode mobile notifications v2"), L = 32)`.
Unregister on server removal / notifications off: `DELETE /api/experimental/push/device/{deviceID}`.
Server without `experimental.push` (404) → fall back to §2 and show settings notice.

### 1.3 Receiving (play)
`OpenCodeMessagingService : FirebaseMessagingService`. `data.opencode` = JSON `{"v":2,"ref":<deviceID>,"box":<base64>}`.
- Find server by `ref` (= deviceID). Decrypt: box = nonce(12) ‖ ciphertext ‖ tag(16); AES-256-GCM with `secret`, AAD = UTF-8(`"OpenCode mobile notifications v2:" + deviceID`).
- Parse the message per [api/push-format.md](api/push-format.md) (`v:1`, `type` permission|form|turn|plugin|clear). Unknown type/v → show `title`/`body`, open session, no actions.
- No box or decrypt failure → generic "OpenCode · New activity" notification (must always show one for high-priority messages).
- Ordering rules from push-format.md §Order: keep a `notification_ledger` table (serverId, id, time, clearedAt) for ≥ 1 h; replace only if newer; clears remove only if not newer.
- Suppress showing if that session is currently visible in the foreground (still update ledger).

### 1.4 Notification design
Channels (created at startup, ids stable):
| Channel id | Name | Importance | Used for |
| --- | --- | --- | --- |
| `needs_you` | Needs you | HIGH (heads-up), sound+vibrate | permission, form |
| `finished` | Finished | DEFAULT | turn succeeded |
| `failed` | Failed | HIGH | turn failed |
| `plugin` | From plugins | DEFAULT | plugin |
| `sync` | Background connection | MIN | §2 foreground service |
| `uploads` | Uploads | LOW | attachment uploads |
Group per server (`setGroup(serverId)`) with summary; `setShortcutId(sessionId)` + conversation-style for turn messages
(`MessagingStyle` with person "opencode", text = `data.text` excerpt rendered as plain text).
- **Permission**: title = `title` (session), text = "Needs permission: *action*" + resources (first 2). Actions from `decisions` only: "Allow once", "Always" (only if `always` in decisions), "Reject". Reject has `RemoteInput` "Reason (optional)". If `truncated` → no Allow actions (only "Open"), per contract.
- **Form**: text = question; if `inlineReply` and the single field is string with options ≤ 3 → one action per option; with `custom` → `RemoteInput` "Answer"; multiselect → open app. Plus "Dismiss" (`DELETE …/form/{formID}`).
- **Turn**: succeeded → "Finished" + excerpt; failed → "Failed: *error.message*"; actions "Reply" (`RemoteInput` → `session.prompt`), "Open".
- Tap → deep link `opencode-native://server/{serverId}/session/{sessionID}`.
- Actions run in `NotificationActionReceiver` → enqueue expedited `WorkManager` job (`setExpedited`) calling the API with
  `replySessionID`; on 404/409 → cancel notification silently; on success → update notification to "Allowed once ✓" for 2 s, then cancel. Errors → notification text "Couldn’t send — tap to open".

### 1.5 In-app requests while foreground
When the app is visible, permission/form events for **other** sessions show a top in-app banner (`Snackbar`-like
surface sliding from top, `tertiaryContainer`) "*Session* needs permission" with "Open" and quick "Allow once".

### 1.6 Clearing
On `session.view`, request replied (event), session archived/deleted → cancel corresponding notifications locally (ids = request/form/session id).
On app open: fetch `GET /api/permission/request` and forms (`GET /api/form`) to reconcile (contract: "ask the server what is still waiting").

### 1.7 Runtime permission
`POST_NOTIFICATIONS` requested in context: after first successful pairing (pre-prompt sheet
explaining value: "Get notified when opencode needs you or finishes"), never on cold start.

## 2. Foreground sync service (both flavors)
`SessionSyncService` (`foregroundServiceType="dataSync"` on API 34+ requires justification; use
`specialUse` with property `"Keeps the connection to your opencode server while agents run"` if dataSync time limits apply on API 35+ — implement time-limit handling `onTimeout`).
- Starts when: setting "Background sync" = While sessions run AND any session on any server is busy and app goes to background; or = Always.
- Holds one SSE connection per server with running sessions; produces the same local notifications as §1.4 from events
  (`permission.asked`, `form.created` w/ kind question, `session.execution.succeeded/failed` for top-level sessions, applying the same text rules) when push is unavailable. De-dupe with relay pushes via the ledger (same ids).
- Ongoing notification (channel `sync`): "Watching 2 running sessions" + "Stop" action; updates live with step text of the most recent session (Android 16: `Notification.ProgressStyle` "live update" with segments = sessions).
- Stops 60 s after no session is busy.

## 3. Widgets (Glance)
1. **Sessions widget** (4×2, resizable 2×2–5×4): server name header + up to 4 recent sessions (title, status icon running/needs-you/unread, relative time); tap row → session; "+" → NewSession. Updates: on sync events (debounced 30 s) and WorkManager periodic 30 min.
2. **Needs you widget** (2×2): count of pending requests across servers with big number (`displaySmall`) in `MaterialShapes`-like rounded square; tap → Home "Needs you" section.
Glance Material 3 theme with dynamic color; preview layouts (`previewLayout`) and generated previews (API 35).

## 4. Other entry points
- **Quick Settings tile** "New opencode session": opens NewSession for the active server (`TileService`, `startActivityAndCollapse(PendingIntent)`).
- **App shortcuts**: static "New session", dynamic: 4 most recent sessions (`ShortcutManagerCompat.pushDynamicShortcut`, person-less, icon = project avatar bitmap).
- **Share target**: `ACTION_SEND`/`SEND_MULTIPLE` for `text/*`, `image/*`, `application/*` → `ShareActivity` (translucent, `ModalBottomSheet`): choose server → session (recent list + "New session" with project picker) → composer prefilled with shared text/attachments → Send. Direct share targets via sharing shortcuts for recent sessions.
- **Assist/voice**: app action "Ask opencode" via launcher long-press shortcut → opens NewSession with dictation started (§5).

## 5. Voice & dictation (`:feature:voice`)
### 5.1 Dictation into composer
Mic button (06 §4.1). Engines (Settings › Voice):
1. **On-device** (default): `SpeechRecognizer.createOnDeviceSpeechRecognizer` (API 31+) else
   `createSpeechRecognizer`; partial results stream into the composer at the cursor in `onSurfaceVariant` until final.
2. **Server transcription** (Exp): record AAC/Opus via `MediaRecorder` (max 5 min), then
   `POST /api/experimental/generate/transcription` (`Generate.TranscriptionRequest` with base64 audio + model chosen from `model.list?types=transcription`) → insert text.
UI while listening: composer replaced by `DictationBar`: live waveform (Canvas, 24 bars, amplitude from `onRmsChanged`),
elapsed time, Cancel (×) and Done (✓); mic icon morphs Circle → `MaterialShapes.SoftBurst` pulsing with level (reduced motion: static).
Permission `RECORD_AUDIO` requested on first use with rationale sheet.
### 5.2 Realtime voice mode (Exp)
If `GET /api/experimental/voice/models` lists models with WebRTC transport: long-press mic → `VoiceScreen`
(full-screen, large `MaterialShapes` orb morphing with audio level, captions list, End button).
`POST /api/experimental/voice/session` {model, transport: {type:"webrtc", sdp: <offer>}} → SDP answer → `io.getstream:stream-webrtc-android` peer connection; audio routed via `AudioManager` communication device API; foreground service type `microphone`.
### 5.3 Read aloud (Exp)
Assistant message menu "Read aloud" → `POST /api/experimental/generate/speech` (model `types=speech`) → stream into Media3 player; fallback Android `TextToSpeech`.
