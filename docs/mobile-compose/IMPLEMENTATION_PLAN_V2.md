# MindSpark Compose Client — Implementation Plan V2 (Web Parity + Cosmic Midnight Redesign)

> **For agentic workers (Antigravity):** continue after the finished `IMPLEMENTATION_PLAN.md` (Tasks 0–18). Implement **one task per conversation**, in order. Steps use `- [ ]`; tick only after the command output matches the expectation. **Write basic code only** (Units 1–5). Read `PARITY_ANALYSIS.md` first: it holds the design tokens, component specs, gap matrix and contract deltas this plan refers to as **§N**.

**Goal:** bring the Compose client to full feature parity with the web app and restyle it to the web's dark "Cosmic Midnight" design, without modifying the backend.

**Architecture:** unchanged (data layer → ViewModel/`StateFlow` → composables; `AppContainer`; pure logic in `logic/`). New feature packages under `main/features/`: `notifications`, `sessions`, `billing`, `ai`, `media`, `votepool`; shared UI under `main/ui/components/`.

**Tech Stack:** same as V1. **No new third-party libraries.** (Images use `BitmapFactory`; sharing uses `FileProvider`; no Coil, no Glide.)

**Legacy:** Tasks 0–18 stay as written in `IMPLEMENTATION_PLAN.md`. Where this plan changes a V1 decision it says **"Supersedes V1: …"**.

---

## Code Level Rules (delta to V1)

All V1 rules stay (Units 1–5 only; forbidden list unchanged). Additional **exceptions**, each confined to the listed files:

| Exception | Where | Why |
|---|---|---|
| System font families only (`FontFamily.SansSerif`, `FontFamily.Monospace`) behind one `MsFonts` object | `ui/theme/Type.kt` | Fonts are not bundled (decision: skip custom fonts). `MsFonts` is the single swap point if TTFs are added later |
| `Brush.linearGradient/radialGradient`, `drawBehind`/`Canvas` for static decoration | `ui/components/{StarfieldBackground,GlassPanel}.kt`, `whiteboard/ui/widgets/DotGrid.kt` | Glass gradients, starfield, canvas dot grid |
| `enableEdgeToEdge()`, system-bar colours | `MainActivity.kt` | Dark chrome |
| `FileProvider`, `Intent.ACTION_SEND` / `ACTION_VIEW`, `res/xml/file_paths.xml` | `core/share/ExportSaver.kt`, `core/share/BrowserLauncher.kt`, manifest | Share exported files; open Polar checkout in the browser |
| `ActivityResultContracts.GetContent`, `ContentResolver`, `BitmapFactory`, `Bitmap.compress` | `features/media/` | Pick, downscale and upload images; decode downloaded images |
| `okhttp3.MultipartBody`, Retrofit `@Multipart`, `@Streaming` | `features/media/data/`, `features/sessions/data/` | Upload; file downloads |
| `delay()` loops in `viewModelScope` | notifications poll, billing verify, AI retry countdown | Plain coroutines (Unit 5) |
| `SharedPreferences` | `features/billing/data/SharedPrefsPendingCheckoutStore.kt` | Same justification as the token store |
| V1 exceptions `ModalBottomSheet`, `DisposableEffect`/`LifecycleEventObserver`, `LocalClipboardManager` **extended to these V2 files only** | `ModalBottomSheet`: `NotificationsSheet.kt`, `IdeaDetailSheet.kt`, `AiSheet.kt`; `LifecycleEventObserver`: `ui/shell/MainScaffold.kt` (polling), `features/billing/ui/BillingScreen.kt` (resume verification) (+ `RoomScreen.kt` from V1); `LocalClipboardManager`: `AiSheet.kt` and `features/ai/ui/*Result.kt` (Copy) | V1 limited them to named files; Milestone Reviews must not flag these V2 uses |

**Pure-JVM rule (V1) still applies** to `logic/` and every file marked *(pure)*: no `android.*`, no `Color` from Android graphics in logic that is unit-tested (use `androidx.compose.ui.graphics.Color` only where V1 already does, e.g. `Palette.kt`).

**No hard-coded colours.** Hex literals (`Color(0x…)`, `"#…"` used for rendering) are allowed only in `ui/theme/Color.kt`, `ui/theme/MsColors.kt`, `whiteboard/logic/Palette.kt`. Task 21 adds a unit test that enforces this.

## Global Constraints (delta)

- Paths: `main/` = `mobile-compose/app/src/main/java/com/mindspark/compose/`; `test/` likewise under `src/test/`.
- **Supersedes V1:** idea card is **220 × 120** world units (`CARD_WIDTH`, `CARD_HEIGHT`); join code is **6** characters; draw palette per PARITY §2.5; idea editor limits title ≤ 80, description ≤ 280.
- **Error handling:** use `apiErrorCode(t)` (Task 20), never `message.contains(...)`. **The `backend` returns no JSON code for its `ResponseStatusException` errors** (closed room, pool state, attachment limits, permissions: PARITY §5.3), so `apiErrorCode` is often `null` there. A room-scoped mutation answering **409 or 403 with a `null` code (or `ROOM_CLOSED`)** means *"refresh the room first"* (`isRoomStateError`, Task 20), never *"you were removed"*; after the refresh, a still-open room gets the per-feature fallback message of PARITY §5.3. Only `GET /api/rooms/{id}` / presence 403/404 means removed (V1 rule). Coded errors (`VOTE_BUDGET_EXCEEDED`, limits, media upload codes, AI, billing) are mapped by code.
- **Timeouts:** AI client read 70 s; media client read 40 s; default unchanged (PARITY §5.4). The gateway cuts media calls at **15 s** (circuit-breaker time limiter), so uploads are compressed to ≤ 3 MB.
- **Never log** tokens, `Authorization`, or image bytes.
- **Web origin for billing:** `EnvConfig.webOrigin = "http://<HOST_IP>:4200"` (added in Task 27). The stack must have `http://<HOST_IP>:4200` in `CORS_ALLOWED_ORIGINS` (default `.env.example` does).
- **Fonts: skipped by decision.** Do not add or download any font file. All text uses `MsFonts.Display` (SansSerif, bold/extra-bold), `MsFonts.Body` (SansSerif) and `MsFonts.Mono` (Monospace). Optional: copy the web mascot to `res/drawable/mindspark_mascot.png` (if it is missing, use the Primary "M" mark instead; do not stop).

## Compose and Android traps (V2 additions; V1 traps still apply)

- **204 responses:** `GET …/vote-pools/active` returns `204 No Content` when there is no pool. Declare it as `suspend fun active(...): Response<VotePool>` and treat `body() == null` as "no pool". Never declare a bare `VotePool` return type for it.
- **Multipart:** let Retrofit set `Content-Type` (with boundary). Never add a manual `Content-Type` header. Field name is `file`.
- **Authenticated images:** `GET /api/media/...` needs the Bearer header, so URL-based image loaders do not work. Download bytes through Retrofit, decode off the main thread (`withContext(Dispatchers.IO)`), cache decoded bitmaps in a small in-memory map (≤ 40), clear it when leaving the room and on sign-out.
- **Downloads:** `@Streaming` + `Response<ResponseBody>`; read `Content-Disposition` with `filenameFromContentDisposition` (RFC 5987 `filename*=UTF-8''…` first, then `filename="…"`).
- **Gestures inside the scaled world layer** (canvas images, resize handle): same rule as idea cards — `localDeltaToWorld`, never divide by `scale` again; separate chained `.pointerInput(...)` for tap vs drag; discard on `canEdit` flip.
- **Idea tap:** after Task 29 a tap on any card opens the Idea Detail Sheet (V1's "tap own card → editor" is superseded); drag still moves the card. Under Pen/Highlighter/Shapes cards stay non-interactive (V1 trap).
- **Bottom navigation** is shown only on Home, Sessions, Billing. Never on Login or Room. Use `launchSingleTop` + `popUpTo(Routes.HOME)` so Back exits instead of cycling tabs.
- **Polling lifecycle:** notification polling (30 s) starts in `ON_START` and stops in `ON_STOP` of the signed-in shell, idempotent, and stops on sign-out.
- **Large lists** (`LazyColumn`) always pass `key = { it.id }`.
- **Billing resume loop:** run `verifyCheckout` once per resume; never start a second loop while one is active. The pending id is cleared on `ACTIVATED`, on `PAYMENT_NOT_COMPLETED` with a `polarStatus` other than `open`, on `CHECKOUT_OWNERSHIP_MISMATCH` / 400s, when it is older than 30 minutes, or when the user dismisses; it is **kept** on `open`, `PENDING_CONFIRMATION` give-up and `IOException`/503 (Task 27 table). `open` is a neutral notice, never an error banner.
- **Sign-out / session expiry** clears notification state, billing state, pending checkout and the image cache, from **one** `LaunchedEffect` in `MindSparkApp` that fires once on the transition to `AuthUiState.SignedOut` (log-out and `sessionExpired` both end there; added in Task 24, extended in Tasks 25, 27, 30, gathered in `SessionReset` in Task 35). The token store is already cleared by `AuthService`. Room-scoped state (`VotePoolHolder`, `RoomMediaHolder`, `AiViewModel`) dies with the room's back-stack entry, which sign-out pops (`inclusive = true`).
- **State ownership (one model, no ViewModel inside a ViewModel):** `VotePoolHolder` and `RoomMediaHolder` are **plain Kotlin classes owned by `RoomViewModel`**: constructed in its `init` with its `viewModelScope`, exposing `StateFlow`s, receiving WS events, the 15 s resync and reconnect loads from `RoomViewModel`, and taking `canEditProvider` / `isOwnerProvider` / `refreshRoom: suspend () -> Boolean` (refreshes the room, returns `true` while it is still open and the user is a member). They die with `RoomViewModel`, so no per-room keys and no sign-out hook are needed. `AiViewModel` is the one separate per-room ViewModel (nothing pushes events to it): `viewModel(key = "ai-$roomId", factory = …)`, scoped to the room's back-stack entry. `NotificationsViewModel` and `BillingViewModel` are Activity-scoped and reset by the `SignedOut` effect.

## Review Focus (V2)

R1. A closed room returns 409 (or 403) **with no JSON code** on a vote, an upload, a canvas-image drag: the UI refreshes the room first, then shows the read-only state or the feature fallback, and does not navigate away (Tasks 29–31, 35).
R2. Room-limit and participant-limit 403s never show as "removed" or "refresh" (Task 22).
R3. Two simultaneous `VOTE_POOL_UPDATED` / media events cause at most one extra reload each and no flicker of old values (Tasks 29–31).
R4. Dragging or resizing a canvas image while a sync arrives: image does not jump back (Task 31).
R5. A 20 MB or 6000 px photo is downscaled/compressed below 5 MB / 4096 px before upload; a bad format shows the web's message (Task 30).
R6. AI request > 10 s does not time out; `PROVIDER_BUSY` shows a countdown and disables Retry; `DAILY_LIMIT_REACHED` never offers Retry (Tasks 20, 32).
R7. Returning from the browser after Polar checkout confirms exactly once; rotating the screen during verification does not start a second loop (Task 28).
R8. Sign-out then sign-in as another user shows none of the previous user's notifications, plan, AI results or images (Task 35).
R9. No hex colour literal outside the three allowed files (Task 21 test).
R10. Every new mutating ViewModel/holder method checks `canEdit` first and does nothing when false (Tasks 29–31, 33, 35).
R11. A `null` error code is never ignored or treated as "removed": it triggers the room refresh and the fallback of PARITY §5.3 (Tasks 20, 29–31).
R12. Backing out of the Polar browser without paying does not leave a failing verification repeating on every resume beyond the 30-minute pending window, and does not show an error banner (Tasks 27–28).
R13. Picking a GIF/SVG/HEIC is rejected with the unsupported-format message and nothing is uploaded; it is never silently converted to JPEG (Task 30).

## Execution notes

Same as V1 (`JAVA_HOME`, `-PhostIp`, single-test form, checkpoints need a human with the phone). Commands that install on a device or contact external services (Polar, AI provider) are approved by the human. **Design QA:** every UI task ends with the human attaching a phone screenshot and the matching web screenshot; the agent lists deviations against PARITY §2–§3 (spacing may differ, colours/fonts/shapes may not).

---

### Task 19: Contracts v2 and fixtures

**Files:**
- Create **or** modify: `docs/mobile-compose/contracts.md`. **If it does not exist** (V1 Task 2 was never done), first create it with the V1 sections **User, Rooms, Presence, Categories, Ideas, Comments, Drawings, WebSocket envelopes, Read-only rules** (from V1 Appendix A, verified against the backend source as V1 Task 2 describes), and the V1 fixtures from V1 Task 2 in `app/src/test/resources/fixtures/`. Then append the v2 sections **Notifications**, **Sessions**, **Plans & Billing**, **AI**, **Media**, **Room media**, **Vote pools**, **WebSocket envelopes v2**, **Error codes**, **Presence**
- Create: `app/src/test/resources/fixtures/v2/*.json`, update `test/FixturesTest.kt`

**Interfaces:**
- Produces fixtures: `notification_list.json`, `notification_item.json`, `snapshot_summary.json`, `snapshot_detail.json`, `plan.json`, `subscription_me.json`, `billing_record.json`, `payment_config_polar.json`, `payment_config_simulated.json`, `checkout_response_polar.json`, `checkout_confirm_activated.json`, `checkout_confirm_pending.json`, `ai_usage.json`, `ai_generate_ideas.json`, `ai_improve.json`, `ai_group.json`, `ai_action_plan.json`, `ai_risks.json`, `ai_compare.json`, `ai_summarize.json`, `vote_pool_open.json`, `vote_pool_closed.json`, `media_upload.json`, `room_media_bundle.json`, `canvas_image.json`, `ws_vote_pool_updated.json`, `ws_idea_attachment_added.json`, `ws_idea_attachment_removed.json`, `ws_canvas_image_added.json`, `ws_canvas_image_updated.json`, `ws_canvas_image_deleted.json`, `error_room_limit.json`, `error_participant_limit.json`, `error_room_closed_409.json`, `error_vote_budget.json`, `error_ai_daily_limit.json`, `error_ai_provider_busy.json`, `error_backend_409_no_code.json`, `error_backend_403_no_code.json`, `error_payment_not_completed.json`, `error_media_unsupported.json`, `error_gateway_503.json`.

Error fixtures are the **real captured bodies**. `error_room_closed_409.json` is expected to be the status-only Spring body (no `ROOM_CLOSED` string); if the capture shows otherwise, record it and say so.

- [ ] **Step 1: Failing test.** `FixturesTest` also parses every file in `fixtures/v2/` (non-empty object/array) and checks all names above exist.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*FixturesTest"` — Expected: FAIL.
- [ ] **Step 3: Read and record.** Read (list them in your Pre-Code Check): `notification-service/src` (routes + JSON mapping), `SessionController` + DTOs, subscription-service controllers + DTOs, `ai-service` controllers + error handler, `MediaController`, `RoomMediaController` + DTOs, `VotePoolController` + `VotePoolService` + DTOs, `GlobalExceptionHandler` classes of every service **plus the backend's `SubscriptionExceptionHandler` (and the absence of any handler for `ResponseStatusException`)**, `GatewayResilienceConfig`, `GatewayFallbackController`, `ImageBinaryValidator`, `RoomWebSocketHandler`, frontend `realtime.service.ts`, `billing-page.ts`, `session-detail.ts`, `ai-drawer.ts`, `ai-drawer.html`, `home-page.ts`. Real JSON only (copy from backend tests or capture with `curl`). **Record in `contracts.md`** and confirm or correct PARITY §5: (a) for each error in PARITY §5.3 capture the **real response body through the gateway with `curl`** (the human supplies a Bearer token; never write it to a file): vote and attachment upload in a **closed** room, a 4th attachment, a 16th canvas image, a vote over budget, a second active pool, deleting someone else's attachment, plus the room/participant limit errors; record the exact status and whether the code is in JSON `error`, in `message`, or **absent** (record `NO_CODE`; PARITY §5.3 predicts `NO_CODE` for every `backend` `ResponseStatusException`); (b) the invitation-code length the backend generates; (c) top-voted list size and ordering in `session-detail.ts`; (d) max verification attempts and delay in `billing-page.ts` `verifyCheckout`; (e) which ideas the web sends for `action-plan`, `risks`, `compare`, and the truncation to `maxIdeaChars` (300) in `ai-drawer.ts`; (f) price formatting in `billing-page.html`; (g) who may save a snapshot and who may delete one; (h) notification `eventType` values; (i) whether `poolVotes`/tallies appear in `GET active`; (j) exact field names (`isRead`, etc.); (k) the effective gateway timeout for `/api/media/**` (PARITY §5.4 says 15 s) and the body of the gateway fallback; (l) the exact body of `409 PAYMENT_NOT_COMPLETED` (does it carry `polarStatus`?) and of `CHECKOUT_OWNERSHIP_MISMATCH`; (m) which uploader fields attachments and canvas images carry (`uploadedById` number vs `uploadedBySub`) and that `UserDto.id` matches `uploadedById`.
- [ ] **Step 4: Run** the same test — Expected: PASS. Report every difference from PARITY §5, then **stop for human verification**.
- [ ] **Step 5: Commit** `git add docs/mobile-compose mobile-compose && git commit -m "docs(compose): v2 contracts and fixtures"`

---

### Task 20: Network and error foundations

**Files:**
- Create: `main/core/network/ApiErrorCodes.kt` *(pure)*
- Modify: `main/core/network/{ApiErrors,HttpClientFactory}.kt`, `main/AppContainer.kt`
- Test: `test/core/network/ApiErrorCodesTest.kt`, `test/core/network/LongClientTest.kt`

**Interfaces:**
- `fun apiErrorCode(t: Throwable): String?` — for `HttpException`, parse the error body JSON; return `error` if it matches `^[A-Z][A-Z0-9_]+$`, else `message` if it matches, else `null`. Never throws on empty/invalid bodies. Read the body once (`response()?.errorBody()?.string()`), tolerate already-consumed bodies.
- `data class ApiErrorBody(val code: String?, val message: String?, val current: Int?, val limit: Int?, val remaining: Int?, val retryAfterSeconds: Int?, val polarStatus: String?)`; `fun apiErrorBody(t: Throwable): ApiErrorBody?` (same parsing, all fields optional).
- `fun isRoomStateError(t: Throwable): Boolean` (**renamed from `isRoomLockedError`**) — `true` for status `409` or `403` whose code is `null` or `ROOM_CLOSED`; `false` for any other explicit code (`ROOM_LIMIT_REACHED`, `PARTICIPANT_LIMIT_REACHED`, `VOTE_BUDGET_EXCEEDED`, `NOT_ROOM_MEMBER`, …), for other statuses and for `IOException`. Reason: the `backend` returns **no code** for its closed-room 409 and permission 403 (PARITY §5.3), so a missing code must mean *"refresh the room and decide"*.
- `fun buildLongTimeoutClient(base: OkHttpClient, readSeconds: Long): OkHttpClient` = `base.newBuilder().readTimeout(readSeconds, SECONDS).callTimeout(0, …)` (shares interceptors and authenticator, so refresh-on-401 still works).
- `AppContainer` exposes `retrofitAi` (read 70 s) and `retrofitMedia` (read 40 s, write 40 s) built from the same `EnvConfig`.

- [ ] **Step 1: Failing tests:** body `{"error":"ROOM_LIMIT_REACHED","current":3,"limit":3,"message":"…"}` → code `ROOM_LIMIT_REACHED`, current 3; body `{"status":409,"message":"ROOM_CLOSED"}` → `ROOM_CLOSED`; body `{"error":"Conflict","message":"ROOM_CLOSED"}` → `ROOM_CLOSED` (human-readable `error` ignored); empty/HTML/null body → `null`; `isRoomStateError` true for `409 ROOM_CLOSED`, for a `409` with Spring's default status-only body `{"timestamp":"…","status":409,"error":"Conflict","path":"/x"}` (code `null`), and for plain `403`; false for `403 ROOM_LIMIT_REACHED`, `409 VOTE_BUDGET_EXCEEDED`, `403 NOT_ROOM_MEMBER`, `500`, `IOException`; body `{"error":"PAYMENT_NOT_COMPLETED","message":"…","polarStatus":"open"}` → `polarStatus == "open"`; `LongClientTest` (MockWebServer response with `setBodyDelay(2, SECONDS)`; a base client with a 1 s read timeout fails with `SocketTimeoutException`, `buildLongTimeoutClient(base, 5)` succeeds); both still add the Bearer header and retry once on 401.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*ApiErrorCodesTest" --tests "*LongClientTest"` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the same tests, then the full unit suite — Expected: PASS.
- [ ] **Step 5: Commit** `git add mobile-compose && git commit -m "feat(compose): api error codes and long-timeout clients"`

---

### Task 21: Design tokens, theme, palette (system fonts)

**Files:**
- Create: `main/ui/theme/{MsColors,MsFonts,Shape}.kt`; `main/whiteboard/...` n/a
- Modify: `main/ui/theme/{Color,Type,Theme}.kt`, `main/features/whiteboard/logic/Palette.kt`, `main/MainActivity.kt`, `app/src/main/res/values/{themes,colors}.xml`, launcher icon/splash resources
- Test: `test/ui/ColorTokensTest.kt`, `test/ui/NoHardCodedColorsTest.kt`, `test/features/whiteboard/PaletteTest.kt`, `test/ui/MsFontsTest.kt`

**Interfaces:**
- `object MsColors` with every token of PARITY §2.1 (exact names there) plus `GlassBrush`, `GlassHeavyBrush`.
- `MindSparkTheme { }` = `MaterialTheme(darkColorScheme per §2.2, typography per §2.3, shapes per §2.4)`; always dark (no light scheme).
- `object MsFonts { val Display; val Body; val Mono }` = system families; typography per §2.3 uses these three only (Display for headings/wordmark/card titles, Body for text/buttons, Mono for codes/badges/OTP). Fonts are an **accepted Design QA deviation**.
- `Palette.kt` (supersedes V1): `val palette` = Mist, Periwinkle, Coral, Gold, Mint, Lilac (§2.5); `val DEFAULT_DRAW_COLOR = "#E2E8F0"`; `val DEFAULT_IDEA_COLOR = "#6F82F2"`; `fun renderColor(hex: String): String` (`#273b3b` case-insensitive → `#E2E8F0`, else unchanged); `fun colorFromHex(hex: String): Color` (bad value → Mist); `fun ideaCardFill(ideaHex: String): Color` = idea colour at 18 % over `Surface`; `fun ideaCardBorder(ideaHex: String): Color` = idea colour at 70 % alpha.
- `MainActivity`: `enableEdgeToEdge(SystemBarStyle.dark(Bg))`.

- [ ] **Step 1: Failing tests:** `ColorTokensTest` asserts every token hex of §2.1 and the M3 mapping of §2.2; `PaletteTest`: six colours in order, default Mist, `renderColor("#273B3B") == "#E2E8F0"`, `renderColor("#6F82F2")` unchanged, `colorFromHex("nope")` = Mist, `ideaCardFill` of `#6F82F2` equals the 18 %-over-`#0D1438` blend (compute expected in the test), idea default `#6F82F2`; `NoHardCodedColorsTest` scans `src/main/java` for `Color(0x`, `Color(0xFF` and `"#[0-9A-Fa-f]{6}"` outside the three allowed files and fails listing offenders; `MsFontsTest` asserts `MsFonts.Display/Body/Mono` are defined (no resource files needed).
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*ColorTokensTest" --tests "*PaletteTest" --tests "*NoHardCodedColorsTest" --tests "*MsFontsTest"` — Expected: FAIL.
- [ ] **Step 3: Implement.** Replace every hard-coded colour found by the scanner in existing V1 files by a theme/`MsColors` reference (this is the migration of the old light theme). Update V1 tests that asserted the old palette hex values. Wordmark and splash use the new tokens; launcher icon per §2.7.
- [ ] **Step 4: Run** full `./gradlew testDebugUnitTest` and `./gradlew assembleDebug -PhostIp=<ip>` — Expected: PASS / BUILD SUCCESSFUL.
- [ ] **Step 5: Design QA (human):** install; Login and Home already dark with correct fonts (screens still V1 layouts). Report deviations.
- [ ] **Step 6: Commit** `git add mobile-compose && git commit -m "feat(compose): cosmic midnight theme, fonts and palette"`

---

### Task 22: UI kit, Login and Home restyle, plan-limit UX

**Files:**
- Create: `main/ui/components/{MsButton,MsTextField,OtpField,GlassPanel,CodePill,StatusBadge,AvatarBadges,MsDialog,StarfieldBackground,MindSparkWordmark}.kt`, `main/features/rooms/logic/{JoinCode,RoomPresentation}.kt` *(pure)*
- Modify: `main/ui/{ConnectionErrorView,LoadingView,EmptyView}.kt`, `main/features/auth/LoginScreen.kt`, `main/features/rooms/ui/{HomeScreen,RoomCard,HomeViewModel,HomeUiState}.kt` (delete `CreateRoomDialog.kt`, `JoinRoomDialog.kt`)
- Test: `test/features/rooms/{JoinCodeTest,RoomPresentationTest,HomeLimitsTest}.kt`, `app/src/androidTest/.../HomeScreenTest.kt` (updated)

**Interfaces:**
- `fun sanitizeJoinCode(raw: String): String` (uppercase, keep `[A-Z0-9]`, max 6); `fun isCompleteJoinCode(code: String): Boolean` (length 6; use the length recorded in Task 19 if different).
- `fun avatarBadges(room: Room): List<String>` (port of `home-page.ts getInitialsBadge`: owner username's first 2 letters uppercased; if there is no owner username, room-name initials (two words → first letter of each, one word → first two letters), else `"MS"`; then `"+N"` with N = `memberCount − 1` only when `memberCount > 1`; **no member initials**); `fun roomIconIndex(index: Int): Int` (0 bulb, 1 chart, 2 code, cycling).
- `HomeViewModel`: `val limitAlert: StateFlow<LimitAlert?>` with `LimitAlert(current: Int, limit: Int, message: String)`; `create()` on `403 ROOM_LIMIT_REACHED` sets it (clears on next attempt, no Snackbar); `join()` on `403 PARTICIPANT_LIMIT_REACHED` sets `message` to the server message or "This room has reached its host's participant limit (N/N)."; any other join failure → "That invitation code is not available". `delete` still requires confirm.
- `HomeScreen(onOpenRoom, onSignOut, onUpgrade: () -> Unit)`: **Supersedes V1:** no FAB. One `LazyColumn` on `StarfieldBackground`: hero ("Turn bright **sparks** into momentum." — Bricolage 800, "sparks" in `Gold`; subtitle "Open a room, invite your crew, and shape the best ideas together."), **Create** card (`MsTextField` + Primary button), **Join** card (`OtpField` + Coral button; mascot peeking above the card), limit alert card (Gold border, "Room limit reached (n/m active rooms)", message, "Upgrade Plan →"), "Your rooms" header with count pill, room cards (icon badge, name, `StatusBadge(Closed)`, `CodePill` tap-to-copy, Owner/Member label, `AvatarBadges`, delete for owner), empty state with the web wording. Top bar is replaced in Task 24; until then keep the V1 top bar restyled.

- [ ] **Step 1: Failing tests:** `sanitizeJoinCode("ab-12 cd34")` = `"AB12CD"`; paste of a 6-char code fills; `avatarBadges`: owner "alice", `memberCount` 3 → `["AL", "+2"]`; no owner + name "Product launch" → `["PL", …]`; no owner + name "Solo" → `["SO"]`; no owner, no name → `["MS"]`; `memberCount` 1 → no `+N`; `HomeLimitsTest` with a fake repository throwing `HttpException(403)` with `ROOM_LIMIT_REACHED` body: `limitAlert` set, `message` null, list unchanged; `PARTICIPANT_LIMIT_REACHED` join → message with limit; a plain 403 on create → generic failure message (not a limit alert); UI test: alert shows "Room limit reached (3/3 active rooms)" and Upgrade calls `onUpgrade`; OTP accepts paste; Create/Join buttons disabled while loading.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*JoinCodeTest" --tests "*RoomPresentationTest" --tests "*HomeLimitsTest"` — Expected: FAIL.
- [ ] **Step 3: Implement** per PARITY §3 component specs (use only tokens).
- [ ] **Step 4: Run** unit tests; human runs `connectedDebugAndroidTest --tests "*HomeScreenTest"`; `assembleDebug` — Expected: PASS.
- [ ] **Step 5: Checkpoint 9 (human):** Login and Home match the web home (colours, fonts, OTP slots, cards); hit the room limit on a FREE account and see the alert; join a full room and see the participant message; Design QA screenshot pair.
- [ ] **Step 6: Commit** `git add mobile-compose && git commit -m "feat(compose): ui kit, home redesign and plan limit alerts"`

---

### Task 23: Room screen redesign (canvas, idea card, tool bar, sheets)

**Files:**
- Create: `main/features/whiteboard/ui/widgets/DotGrid.kt`, `main/features/whiteboard/ui/RoomStatusStrip.kt`
- Modify: `main/features/whiteboard/logic/IdeaLayout.kt` (card size), `ui/widgets/{CanvasViewport,DrawingLayer,IdeaCard,ToolBar,ColorRow,ShapePicker,CursorOverlay}.kt`, `ui/{RoomScreen,RoomMenu,RoomBanner,IdeasSheet,ParticipantsSheet,CommentsSheet,IdeaEditorDialog}.kt`
- Test: update `test/features/whiteboard/ViewportMathTest.kt` (card constants), `test/features/whiteboard/IdeaLimitsTest.kt` (new), `app/src/androidTest/.../DrawingLayerTest.kt`, `.../RoomChromeTest.kt` (new)

**Interfaces:**
- **Supersedes V1:** `CARD_WIDTH = 220f`, `CARD_HEIGHT = 120f`; `ideaTopLeft(500f, 250f)` = `(390, 190)`; every V1 test or UI assertion using 210/110 is updated. `defaultIdeaCentre` ranges unchanged.
- `const val IDEA_TITLE_MAX = 80; IDEA_DESCRIPTION_MAX = 280`; editor dialog enforces them and shows "A title is required." for blank.
- `DotGrid`: draws dots `CanvasDot` every **25 world units** inside the world box (draw first, below everything).
- `DrawingLayer`: every stroke/shape colour goes through `renderColor`; selection box dashed `Primary`.
- `IdeaCard(idea, gesturesEnabled, lockedBy: String?)`: layout per PARITY §3 (badge, title, 1-line description, footer: vote chip, 💬, and optional 🖼 n / 🗳 n — the counts are `0`/hidden until Tasks 29–30), fill/border from `ideaCardFill/Border`, "Held by X" badge. Footer buttons keep V1 behaviour (vote toggle, comment sheet).
- `RoomScreen` top bar, **two rows** (a single row would not fit ~560 dp of content on a 360 dp phone): **row 1** (glass heavy): back, room name (1 line, ellipsis, takes the remaining width), ✨ **AI** icon button, participants icon with count (render the AI button now, wired as a no-op `onOpenAi` default), overflow menu (Rename, Close/Reopen, Leave, Delete, and later Save/Export); **row 2** `RoomStatusStrip` (≈ 28 dp, glass): `CodePill` (tap to copy), connection pill (Mint/Warning dot + label), `StatusBadge` "Closed (read-only)" / "Offline (owner away)". **No wordmark in the room** (PARITY §3 `RoomTopBar`). Tool bar: glass pill, scrollable `Row`, selected tool = `Primary@18%` pill with `PrimaryLight` icon; colour row uses the new palette; shapes popover as glass.
- Sheets/dialogs use `Surface`/`GlassHeavyBrush`, `MsTextField`, `MsButton`, `StatusBadge`. Offline banner text "Room offline: the owner has left".
- **Tool icons:** the web PNGs (`select, pen, highlighter, shapes, idea, eraser, triangle, circle, rectangle`) were designed for the dark glass bar: *view each PNG*; if one is dark-on-dark, tint it with `ColorFilter.tint(TextSecondary)` rather than replacing the asset; report which.

- [ ] **Step 1 (Tier B): Pre-Code Check** (workflow): source check = PARITY §2–§3 + `workspace-canvas.scss` `.idea-card`, `.floating-toolbar`, `.floating-header`; trap check = card size change vs gesture maths (`localDeltaToWorld`, `clampIdeaPosition` unchanged), `requiredSize` world box, `key(idea.id)`; file plan. Wait for "Go".
- [ ] **Step 2: Failing tests:** updated `ideaTopLeft` expectations; title 81 chars rejected, description 281 rejected; UI: world box still 1000 × 500 dp on a 360 dp screen; at 360 dp with a 40-character room name the AI, participants and overflow buttons are all displayed (name ellipsized) and the `RoomStatusStrip` shows the `CodePill` and the connection pill; a card at (500,250) is centred at world (500,250) with the 220 × 120 size; closed room banner and `StatusBadge` render; legacy `#273b3b` stroke renders Mist (assert via the pure `renderColor` call used by the layer).
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest --tests "*ViewportMathTest" --tests "*IdeaLimitsTest"` — Expected: FAIL.
- [ ] **Step 4: Implement.** Do not change gesture or realtime logic.
- [ ] **Step 5: Run** the full unit suite, `assembleDebug`; human runs the two UI tests — Expected: PASS.
- [ ] **Step 6: Checkpoint 10 (human):** open a complex web-made room: positions identical to the web, dot grid visible, colours/fonts match; draw, move cards at 0.3×/1×/4× (no drift), connect/disconnect pill, closed/offline badges; Design QA pair of screenshots.
- [ ] **Step 7: Commit** `git add mobile-compose && git commit -m "feat(compose): cosmic midnight room screen"`

---

### Task 24: App shell and navigation

**Files:**
- Create: `main/ui/shell/{MainScaffold,AccountMenu,BottomNavBar}.kt`, `main/ui/logic/DeepLinks.kt` *(pure)*, placeholder screens `main/features/sessions/ui/SessionsScreen.kt`, `main/features/billing/ui/BillingScreen.kt`
- Modify: `main/ui/Routes.kt`, `main/MindSparkApp.kt`, `main/features/rooms/ui/HomeScreen.kt` (remove its own top bar; use shell)
- Test: `test/ui/DeepLinksTest.kt`, `app/src/androidTest/.../MainScaffoldTest.kt`

**Interfaces:**
- `Routes`: add `SESSIONS = "sessions"`, `SESSION_DETAIL = "sessions/{id}"`, `BILLING = "billing"`.
- `fun routeForActionUrl(url: String?): String?` — `/room/{id}` → `room/{id}`; `/billing` → `billing`; `/sessions/{id}` → `sessions/{id}`; blank/other → `null`.
- `MainScaffold`: top app bar (wordmark, bell slot `bell: @Composable () -> Unit` (stub until Task 25), account menu with username and **Log out**; **no Admin entry**); `NavigationBar` with three items **Rooms / Sessions / Plans** (icons from Material icons extended), selected item `Primary`; visible only when the current route is Home, Sessions or Billing.
- Navigation: tabs use `navigate(route) { popUpTo(Routes.HOME); launchSingleTop = true }`. Sign-out and room-exit keep V1 `popUpTo(...) { inclusive = true }`.
- Home's `onUpgrade` navigates to `Routes.BILLING`.
- `MindSparkApp` gets one `LaunchedEffect(authState)` that runs the sign-out cleanup hooks **once** on the transition to `AuthUiState.SignedOut` (manual log-out and session expiry both end there, because `AuthViewModel` maps `sessionExpired` to `SignedOut`). Task 24 adds the effect with no hooks; Tasks 25, 27 and 30 each add their own reset call; Task 35 gathers them in `SessionReset` and tests them.

- [ ] **Step 1: Failing tests:** `DeepLinksTest` for the four mappings + `null`; UI test: bottom bar visible on Home, hidden in Room and Login; tapping Plans opens Billing placeholder; Back from Billing returns Home, a second Back exits (no tab cycling); Log out returns to Login and Back does not reopen Home.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*DeepLinksTest"` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** unit tests, `assembleDebug`; human runs `MainScaffoldTest` — Expected: PASS.
- [ ] **Step 5: Commit** `git add mobile-compose && git commit -m "feat(compose): app shell with bottom navigation"`

---

### Task 25: Notifications

**Files:**
- Create: `main/features/notifications/model/NotificationItem.kt`, `data/{NotificationApi,NotificationRepository}.kt`, `ui/{NotificationsViewModel,NotificationsSheet,BellButton}.kt`, `logic/TimeAgo.kt` *(pure)*
- Modify: `main/AppContainer.kt`, `main/ui/shell/MainScaffold.kt`, `main/MindSparkApp.kt`
- Test: `test/features/notifications/{NotificationRepositoryTest,NotificationsViewModelTest,TimeAgoTest}.kt`, `app/src/androidTest/.../NotificationsSheetTest.kt`

**Interfaces:**
- `NotificationItem(id, eventId, userId, eventType, title, message, actionUrl: String? = null, metadata: JsonObject? = null, isRead: Boolean, createdAt)` (field names per Task 19 fixture); `NotificationList(items, unreadCount)`.
- `NotificationRepository { list(limit = 30, unreadOnly = false); unreadCount(); markRead(id); markAllRead(); delete(id) }` (paths PARITY §5.1).
- `NotificationsViewModel` (Activity-scoped, created in `MindSparkApp`): `StateFlow<NotificationsUiState(items, unread, loading, error)>`; `refreshUnread()`, `load()`, `markRead(id)` (optimistic; `unread = max(0, unread − 1)` only when it was unread; rollback on failure), `markAllRead()`, `delete(id)` (decrement only if unread), `startPolling()` / `stopPolling()` (idempotent, 30 s `delay` loop, first refresh immediately; errors never stop the loop), `reset()` on sign-out. `val navigateTo: StateFlow<String?>` + `navigated()`: `onItemClick(item)` marks read, then sets `routeForActionUrl(item.actionUrl)` if non-null.
- `fun timeAgo(createdAtIso: String, nowMillis: Long): String` — `just now` (< 60 s), `Nm ago`, `Nh ago`, `Nd ago`, `""` on a bad date.
- `BellButton(unread)`: bell icon, badge `Coral` with `99+` cap; `NotificationsSheet`: header "Notifications", "Mark all read" (only if unread), list (title, message, time, unread dot `Primary`, delete ×), empty "You're all caught up!" with ✨.
- Polling is started/stopped from `ON_START`/`ON_STOP` in the shell, only while signed in.

- [ ] **Step 1: Failing tests:** repository paths/methods (MockWebServer); `markRead` on an unread item → unread 3 → 2 and item read; on an already-read item unread unchanged; `delete` of a read item leaves unread; failed `markRead` rolls back; `startPolling()` twice leaves one loop (advance virtual time 65 s → exactly 3 unread requests including the first); polling continues after a failed request; click with `/room/abc` sets `navigateTo = "room/abc"`, `navigated()` clears; `reset()` empties state and stops polling, and the `SignedOut` effect calls it exactly once per sign-out (fake); `timeAgo` cases; UI: badge shows `99+` for 120, empty state text.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*features.notifications*"` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** tests + `assembleDebug`; human runs `NotificationsSheetTest` — Expected: PASS.
- [ ] **Step 5: Checkpoint 11 (human):** close a vote pool (Task 29 not required: any event that creates a notification, e.g. a billing change on the web) and see the badge update within ~30 s; open, tap an item with a room link → opens that room; mark all read; delete.
- [ ] **Step 6: Commit** `git add mobile-compose && git commit -m "feat(compose): notifications"`

---

### Task 26: Sessions history, report and export/share

**Files:**
- Create: `main/features/sessions/model/SessionModels.kt`, `data/{SessionApi,SessionRepository}.kt`, `logic/{SessionReport,ContentDisposition}.kt` *(pure)*, `ui/{SessionsViewModel,SessionDetailViewModel,SessionsScreen,SessionDetailScreen}.kt`, `main/core/share/ExportSaver.kt`, `app/src/main/res/xml/file_paths.xml`
- Modify: `AndroidManifest.xml` (FileProvider `${applicationId}.fileprovider`), `MindSparkApp.kt`, `AppContainer.kt`
- Test: `test/features/sessions/{SessionRepositoryTest,SessionsViewModelTest,SessionReportTest,ContentDispositionTest}.kt`, `app/src/androidTest/.../SessionsScreenTest.kt`

**Interfaces:**
- Models port `session.models.ts` exactly (`SessionSnapshotSummary`, `SessionSnapshotDetail { aiSummary?, snapshotData: BackendRoomExportDto }`, `ExportFormat { md, json, csv }`).
- `SessionRepository { list(roomId: String?, q: String?); get(id); save(CreateSnapshotRequest); delete(id); exportSnapshot(id, format): ExportedFile; exportLiveRoom(roomId, format): ExportedFile }`, `data class ExportedFile(val filename: String, val bytes: ByteArray, val mimeType: String)`; export calls are `@Streaming Response<ResponseBody>` using the media client's timeout.
- `fun filenameFromContentDisposition(header: String?, fallback: String): String` — port of `extractFilenameFromHeader` (RFC 5987 `filename*=UTF-8''…` decoded with `java.net.URLDecoder`, then plain `filename="…"`, else fallback). Same file: `fun sanitizeFilename(name: String, fallback: String): String` *(pure)* — keeps only the last path segment (split on `/` and `\`), removes `: * ? " < > |` and control characters, trims dots and spaces, caps at 100 characters, returns `fallback` when nothing is left; `ExportSaver` always writes `cacheDir/exports/<sanitizeFilename(filename)>`.
- `SessionReport`: `topVotedIdeas(snapshot)` and `groupedCategories(snapshot)`/`uncategorizedIdeas(snapshot)` — ports of `session-detail.ts` (size/order as recorded in Task 19).
- `ExportSaver(context)`: writes into `cacheDir/exports/<filename>` and starts a share chooser via `FileProvider.getUriForFile` + `Intent.ACTION_SEND` (`FLAG_GRANT_READ_URI_PERMISSION`); `fun share(file: ExportedFile)`. MIME: `text/markdown`, `application/json`, `text/csv`.
- `SessionsViewModel`: `uiState` (Loading/Success/Error), `setQuery(text)` (300 ms debounce, one request), `roomFilter`, `refresh()`, `delete(id)` (confirm in UI; optimistic removal, rollback on error; Delete is shown to every member as on the web because the app has no Keycloak `sub` to compare with `savedByUserId` / `ownerUserId`; `403 FORBIDDEN` → rollback + "You do not have permission to delete this snapshot."). `SessionDetailViewModel(id)` (`Factory`, keyed `viewModel(key = "session-$id")`): load, delete, export(format) → `ExportedFile` handed to the screen via `StateFlow<ExportedFile?>` + `exportHandled()`.
- UI: list = `Card`s (room name, `CodePill`, ✨ AI badge when `hasAiSummary`, date, title, notes, stats strip "N ideas · N votes · N categories · N people", "Saved by X", **Open report**, delete); detail = report (title, code, notes, AI summary & plan, 🏆 top voted, ideas by category with comments, uncategorized, contributors) with a top action row: **Share ▾** (md/json/csv). Empty/loading/error states per §3. **Print/PDF is replaced by Share (PARITY §6).**

- [ ] **Step 1 (Tier B): Pre-Code Check** (source: `session-history.service.ts`, `sessions-list.*`, `session-detail.*`, Task 19 contracts; trap check: streaming downloads, FileProvider authority, debounce, keyed ViewModels, large `LazyColumn` keys; file plan). Wait for "Go".
- [ ] **Step 2: Failing tests:** repository paths/query params (`roomId`, `q` omitted when blank); `ContentDispositionTest` (`attachment; filename*=UTF-8''caf%C3%A9.md` → `café.md`; `filename="a.csv"`; null → fallback; `sanitizeFilename("../../x/evil?.md", "export")` → `evil.md`, `".."` and `""` → fallback, a 150-character name → 100 characters); `SessionReportTest` with `snapshot_detail.json` (top voted order, uncategorized bucket, comments kept); VM: typing "abc" quickly → one request with `q=abc`; delete rolls back on failure and on `403 FORBIDDEN` (permission message); export hands over bytes and filename once.
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest --tests "*features.sessions*"` — Expected: FAIL.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run** tests + `assembleDebug`; human runs `SessionsScreenTest` — Expected: PASS.
- [ ] **Step 6: Checkpoint 12 (human):** snapshots saved on the web appear; search works; open a report that matches the web report; export md/json/csv and share to Files/Drive; open the shared file; delete a snapshot and confirm it disappears on the web.
- [ ] **Step 7: Commit** `git add mobile-compose && git commit -m "feat(compose): saved sessions, report and export"`

---

### Task 27: Plans & billing data layer

**Files:**
- Create: `main/features/billing/model/BillingModels.kt`, `data/{BillingApi,BillingRepository,PendingCheckoutStore,SharedPrefsPendingCheckoutStore}.kt`, `logic/PlanRules.kt` *(pure)*, `ui/{BillingViewModel,BillingUiState}.kt`
- Modify: `main/core/config/EnvConfig.kt` (`webOrigin`), `main/AppContainer.kt`
- Test: `test/features/billing/{BillingRepositoryTest,PlanRulesTest,BillingViewModelTest}.kt`, `test/core/config/EnvConfigTest.kt` (extend)

**Interfaces:**
- `EnvConfig.webOrigin` = `http://<ip>:4200`.
- Models port `billing.models.ts` (`Plan, SubscriptionMeResponse, BillingRecord, RoomUsageResponse, PaymentConfigResponse, CheckoutResponse, CheckoutConfirmResponse`), tolerant defaults, unknown keys ignored.
- `BillingRepository { plans(); subscriptionMe(); roomUsage(); history(); paymentConfig(); startCheckout(planCode); confirmCheckout(checkoutId); subscribe(planCode, label?); upgrade(target, label?); cancel() }` (`startCheckout` sends `returnOrigin = env.webOrigin`).
- `PlanRules` *(pure)*: `isCurrentPlan(sub, plan)` (same code and `ACTIVE`), `canTakeAction(sub, plan)` and `buttonText(sub, plan)` — port of `billing-page.ts` (`Current Plan`; FREE user → `Subscribe`; PREMIUM→TEAM → `Upgrade to Team`; TEAM never; PREMIUM→FREE not offered (must cancel); else `Unavailable`), `priceLabel(plan)` as recorded in Task 19 (f), `FREE_FALLBACK` subscription (`FREE`, 3 rooms, 5 participants, 10 AI/day).
- `BillingViewModel(Factory)`: `uiState` (Loading / Ready(plans, subscription, activeRooms, history, paymentConfig, notice, error, verifying, submitting) / Error). `loadAll()` runs the five calls independently: a failure falls back (plans `[]`, subscription `FREE_FALLBACK`, usage 0, history `[]`, config SIMULATED) and never fails the whole screen; the screen shows the error only if *all* calls failed with `IOException`. Actions: `openCheckout(plan)` (if `mode == POLAR_SANDBOX` → `startCheckout`; response with `checkoutUrl` → saves `checkoutId` in `PendingCheckoutStore` and sets `openBrowser: StateFlow<String?>` + `browserOpened()`; no URL → simulated dialog state), `submitSimulated(plan)` (`subscribe` if FREE else `upgrade`, label "Simulated Card •••• 4242"), `cancel()`, `verifyPending()` (see below), `dismissPending()`. After any successful change: `postActionSync()` = `auth.refreshAccessToken(currentToken)` (best effort, errors ignored) → `loadAll()` (there is **no AI hook**: `AiViewModel.open()` reloads `/me` + `/usage` every time the sheet opens).
- `PendingCheckoutStore { read(): PendingCheckout?; save(id, nowMillis); clear() }`, `PendingCheckout(id, createdAtMillis)`, `const val PENDING_TTL_MILLIS = 30 * 60 * 1000L` (design choice; a pending id older than this is cleared on `read`). `startCheckout` success saves the id with `clock()`.
- `verifyPending()`: no-op if there is no (unexpired) pending id or a verification is already running; calls `confirmCheckout` and follows the outcome table of PARITY §5.6: `ACTIVATED` → clear pending, notice "Subscription activated", `postActionSync`; `PENDING_CONFIRMATION` → wait `retryAfterMs ?: 1500`, retry up to the attempt cap from Task 19 (d), then error "Payment is still finalizing in Polar. Please retry verification shortly." and **keep** the pending id; `409 PAYMENT_NOT_COMPLETED` with `polarStatus == "open"` → **keep** pending, set the neutral `notice` "Payment not completed yet. Finish checkout in the browser, then come back." (no error, no loop); any other `polarStatus` → clear pending + notice "Checkout was not completed. Your plan was not changed."; `403 CHECKOUT_OWNERSHIP_MISMATCH` or a `400` → clear pending + error; `IOException` / `503` → keep pending + error "Could not verify the payment right now. Check your connection and retry." (no automatic loop).

- [ ] **Step 1: Failing tests:** repository paths + bodies (`returnOrigin` is `http://<ip>:4200`); `PlanRulesTest` table of (current, plan) → text/enabled; `loadAll` with plans endpoint failing still produces Ready with FREE fallback; PREMIUM user `openCheckout(TEAM)` in POLAR mode saves the checkout id and emits the URL once; `verifyPending` twice concurrently → one confirm loop (fake counts); pending → pending → activated: pending cleared, token refresh called once, `loadAll` called; give-up path keeps pending id; `409 PAYMENT_NOT_COMPLETED` with `open` keeps the pending id, sets the notice and leaves `error` null; with `expired` clears it; `403 CHECKOUT_OWNERSHIP_MISMATCH` clears it; `IOException` keeps it without retry; a pending id older than 30 min is dropped on `read` (fake clock); `dismissPending()` clears it; `reset()` on sign-out clears everything.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*features.billing*" --tests "*EnvConfigTest"` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the same tests, full suite — Expected: PASS.
- [ ] **Step 5: Commit** `git add mobile-compose && git commit -m "feat(compose): plans and billing data layer"`

---

### Task 28: Billing screen and checkout flow

**Files:**
- Create: `main/features/billing/ui/{BillingScreen,PlanCard,CurrentPlanCard,BillingHistoryList,SimulatedCheckoutDialog}.kt`, `main/core/share/BrowserLauncher.kt`
- Modify: `main/ui/shell` (remove placeholder), `MindSparkApp.kt`, `main/features/rooms/ui/HomeScreen.kt` (`onUpgrade` already routes here)
- Test: `app/src/androidTest/.../BillingScreenTest.kt`

**Interfaces:**
- `BrowserLauncher(context).open(url)` — `Intent.ACTION_VIEW` with `FLAG_ACTIVITY_NEW_TASK`; failure → error notice "No browser available".
- `BillingScreen`: current-plan card (plan name, status chip, period end, **Active rooms n / max**, **Participants per room**, **AI quota "N calls / day"**), plan cards (name, price label, description, limits, button per `PlanRules`; current plan highlighted with `Primary` border), history list (invoice number, event type, plan, amount, status chip PAID = success / VOID = muted, date), **Cancel subscription** (confirm dialog; text "Subscription canceled. Your account has returned to the Free plan. All existing rooms remain active."), notice/error banners, "Verifying payment…" progress with **Retry verification** and **Dismiss**.
- `LifecycleEventObserver` `ON_RESUME` → `viewModel.verifyPending()` (VM guards duplicates, see Task 27). The "Payment not completed yet…" message is a dismissible notice banner, never styled as an error. `openBrowser` is consumed in a `LaunchedEffect` then `browserOpened()`.
- `SimulatedCheckoutDialog`: plan summary, "Simulated Card •••• 4242", Confirm / Cancel; disabled while submitting.

- [ ] **Step 1 (Tier B): Pre-Code Check** (source: `billing-page.ts/html/scss`, `billing.service.ts`, Task 19 (d), (f); trap check: resume loop + rotation, browser Intent, token refresh after change; file plan). Wait for "Go".
- [ ] **Step 2: Failing UI tests:** plan buttons match `PlanRules`; tapping Subscribe in SIMULATED mode opens the dialog and Confirm calls `submitSimulated`; in POLAR mode the browser launcher is invoked once with the URL; `ON_RESUME` with a pending id shows "Verifying payment…"; a second resume while verifying does not start another; back from the browser without paying (fake `PAYMENT_NOT_COMPLETED`, `open`) shows the neutral notice and no error banner, `expired` clears the pending id; usage line reads `1 / 3` style.
- [ ] **Step 3: Run** `./gradlew connectedDebugAndroidTest --tests "*BillingScreenTest"` (human) — Expected: FAIL.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run** unit suite, `assembleDebug`, then the UI test — Expected: PASS.
- [ ] **Step 6: Checkpoint 13 (human):** SIMULATED: subscribe to PREMIUM, then upgrade to TEAM, then cancel; the web shows the same plan; creating a 4th room on FREE → alert → Upgrade opens this screen. POLAR sandbox (if configured): complete checkout in the browser, then **switch back to the app yourself** (Polar sends the phone's browser to the web billing page at `http://<ip>:4200`, which may show a login page or confirm the checkout on its own: neither is a bug); the subscription becomes active exactly once; rotate during verification; separately, open checkout and press Back without paying → the app shows the neutral "not completed yet" notice, no error; Design QA pair.
- [ ] **Step 7: Commit** `git add mobile-compose && git commit -m "feat(compose): billing screen and checkout"`

---

### Task 29: Idea Detail Sheet and Vote Pools

**Files:**
- Create: `main/features/votepool/model/VotePool.kt`, `data/{VotePoolApi,VotePoolRepository}.kt`, `logic/VotePoolRules.kt` *(pure)*, `ui/{VotePoolHolder,PoolBanner,StartPoolDialog,TalliesDialog,PoolVoteStepper}.kt`; `main/features/whiteboard/ui/IdeaDetailSheet.kt`
- Modify: `RoomViewModel.kt` (construct and own `VotePoolHolder`; forward WS pool events, the 15 s resync and reconnect to it), `model/RoomEvent.kt`, `core/network/WsService.kt` (`parseRoomEvent`), `IdeaCard.kt`, `RoomScreen.kt`, `AppContainer.kt`
- Test: `test/features/votepool/{VotePoolRepositoryTest,VotePoolRulesTest,VotePoolHolderTest}.kt`, `test/core/network/WsServiceTest.kt` (extend), `app/src/androidTest/.../IdeaDetailSheetTest.kt`

**Interfaces:**
- `VotePool(id, roomId, title, votesPerParticipant, allowMultipleVotesPerIdea, status: OPEN|CLOSED, createdByName?, createdAt, closedAt?, myVotesUsed, myVotesRemaining, myVotesByIdeaId: Map<String,Int>, tallies: List<VotePoolTally(ideaId, ideaTitle, poolVotes)>)`; unknown `status` → treated as CLOSED.
- `VotePoolRepository { active(roomId, includeLatestClosed = true): VotePool? /* 204 → null */; create(roomId, title, votesPerParticipant, allowMultiple); cast(roomId, poolId, ideaId); remove(roomId, poolId, ideaId); close(roomId, poolId) }`.
- `VotePoolRules` *(pure)*: `clampVotes(n) = n.coerceIn(1, 20)`; `canCast(pool, ideaId, canEdit): CastCheck` (`Allowed`, `NoVotesLeft` → "You have used all your pool votes.", `OnlyOnePerIdea` → "Only 1 vote per idea is allowed in this pool.", `Locked`); `rankedTallies(pool)` (descending by `poolVotes`, stable).
- `VotePoolHolder(roomId, scope: CoroutineScope, repo: VotePoolRepository, canEditProvider: () -> Boolean, isOwnerProvider: () -> Boolean, refreshRoom: suspend () -> Boolean)` — a **plain class owned by `RoomViewModel`** (built in its `init` with `viewModelScope`; tests pass a `TestScope`; see the state-ownership trap): `active`, `latestClosed`, `error` (transient), `busy`; `load()`; `onPoolEvent()` → `load()` (single in flight; repeat events while loading coalesce into **one** extra reload); `start(title, votes, allowMultiple)` (owner & `canEdit`; blank title → "Pool title is required."; 409 `ACTIVE_VOTE_POOL_EXISTS`/`ROOM_CLOSED` → message + reload); `cast(ideaId)` / `remove(ideaId)`; `end()` (owner; sets results visible); errors per PARITY §5.3: `VOTE_BUDGET_EXCEEDED` → message + reload; `isRoomStateError` (the `backend` sends **no code** for closed room / pool state) → `if (!refreshRoom()) return` (room closed or removed: `RoomViewModel` already updated the UI), else the fallback "The vote pool changed, so it was reloaded." + reload; 404 → reload. Every mutating method begins with `if (!canEditProvider()) return`.
- WS: `RoomEvent.VotePoolUpdated(poolId, status)`; `parseRoomEvent` accepts `VOTE_POOL_UPDATED` and `vote-pool-updated`. Included in the 15 s resync and on (re)connect (`load()`).
- `PoolBanner` (glass, under the top bar): OPEN → "🗳 Vote Pool: {title} · {remaining}/{perParticipant} votes left", "Max 1/idea" tag when applicable, **Live Tallies**, owner: **End Pool**; CLOSED → "🏆 Vote Pool Closed: {title}", **View Results**, owner: **New Pool…**; none and owner → **🗳 Start Vote Pool**. `StartPoolDialog` (title, votes 1–20 default 3, allow-multiple switch default on, error line). `TalliesDialog`: ranked list with rank number, idea title, votes.
- **`IdeaDetailSheet(idea)`** (supersedes V1 "tap own card → editor"): `ModalBottomSheet` with title, description, category chip, author, ▲ vote toggle (V1 optimistic vote), **pool stepper** (`−  🗳 n  +`) only while a pool is OPEN (+ disabled by `canCast`), **Edit** (own idea & `canEdit`, opens the editor), **Delete** (owner or author & `canEdit`, confirm), **💬 Comments**, **✨ Ask AI** (disabled until Task 33), and an empty **Attachments** section slot (filled in Task 30). Card tap → this sheet for every member, also when read-only (actions disabled). `IdeaCard` shows `🗳 n` when `myVotesByIdeaId[id] > 0`.

- [ ] **Step 1 (Tier B): Pre-Code Check** (source: `VotePoolController/Service`, `vote-pool.service.ts`, `workspace-canvas.html/ts` pool sections, Task 19 (i); trap check: 204 handling, event coalescing, `canEdit` guards, card tap vs drag, holder owned by `RoomViewModel`, refresh-room-first on code-less 409/403; file plan). Wait for "Go".
- [ ] **Step 2: Failing tests:** repository `active` returns `null` on 204 and a pool on 200 (MockWebServer); rules table (`canCast` for 0 remaining, `allowMultiple=false` with 1 vote already, locked); `rankedTallies`; VM: five rapid `onPoolEvent()` → at most 2 `active` calls; `RoomViewModel` forwards a `VotePoolUpdated` event, a resync tick and a reconnect to the holder (fake); `cast` on `409 VOTE_BUDGET_EXCEEDED` sets message and reloads; `cast` / `start` answered by a `409` with **no code** and `refreshRoom()` = true → one room refresh, the message "The vote pool changed, so it was reloaded.", one pool reload, no navigation; the same with `refreshRoom()` = false → no pool message; `cast` when `canEdit=false` makes no request; `end()` by non-owner does nothing; `parseRoomEvent(ws_vote_pool_updated)` and the lower-case alias → `VotePoolUpdated`; UI: tapping a card opens the sheet; pool stepper hidden when no pool; Edit hidden for others' ideas; all actions disabled in a closed room.
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest --tests "*features.votepool*" --tests "*WsServiceTest"` — Expected: FAIL.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run** unit suite, `assembleDebug`; human runs `IdeaDetailSheetTest` — Expected: PASS.
- [ ] **Step 6: Checkpoint 14 (human):** start a pool on the phone: the web banner appears within ~1 s; cast votes on both sides, budget counts agree, 1/idea rule respected; end the pool on the web: the phone shows the closed banner and results; closed room → everything disabled; tap a card opens the sheet, Edit/Delete rules correct.
- [ ] **Step 7: Commit** `git add mobile-compose && git commit -m "feat(compose): idea detail sheet and vote pools"`

---

### Task 30: Media foundation and idea attachments

**Files:**
- Create: `main/features/media/model/MediaModels.kt`, `data/{MediaApi,RoomMediaApi,MediaRepository,ImageCache,ImageDecoder,ImagePreparer}.kt`, `logic/{ImageRules,ImageCacheLogic}.kt` *(pure)*, `ui/{RoomMediaHolder,AuthImage,AttachmentStrip,LightboxDialog,ImagePickerButton}.kt`
- Modify: `RoomViewModel.kt` (construct and own `RoomMediaHolder`, forward events/resync/reconnect, clear cache on exit), `model/RoomEvent.kt`, `WsService.kt` (parse), `IdeaDetailSheet.kt`, `IdeaCard.kt`, `AppContainer.kt`
- Test: `test/features/media/{ImageRulesTest,ImageCacheLogicTest,MediaRepositoryTest,RoomMediaHolderTest}.kt`, `test/core/network/WsServiceTest.kt` (extend), `app/src/androidTest/.../AttachmentsTest.kt`

**Interfaces:**
- Models: `MediaUploadResponse`, `IdeaAttachment`, `CanvasImage` (Task 31 uses it), `RoomMediaBundle(ideaAttachmentsByIdeaId: Map<String, List<IdeaAttachment>>, canvasImages: List<CanvasImage>)` (all tolerant). `IdeaAttachment` and `CanvasImage` carry `uploadedById: Long?`, `uploadedBySub: String?`, `uploadedByName: String?`; "mine" = `uploadedById == UserDto.id` (PARITY §5.5, Task 19 (m)).
- `ImageRules` *(pure)*: `MAX_BYTES = 5 * 1024 * 1024`, `MAX_DIMENSION = 4096`, `ALLOWED = [image/png, image/jpeg, image/jpg, image/webp]`; `validateImage(sizeBytes: Long, mime: String?): String?` returns the web messages ("File size exceeds the 5 MB maximum limit", "Unsupported image format. Allowed formats: PNG, JPEG, WebP"); `validateSourceMime(mime: String?): String?` (the same unsupported-format message for `null` or any type outside `ALLOWED`); `planDownscale(width, height, maxSide = 2048): Int /* inSampleSize power of two */`; `attachmentLimitMessage = "Maximum 3 images per idea."`; `canDeleteMedia(isOwner, uploaderId, myId)`.
- `ImageCacheLogic` *(pure)*: `class BitmapCacheIndex(max = 40)` with `touch(key)` / `evictions()` (LRU order over string keys); the Android `ImageCache` holds `ImageBitmap`s per `"$roomId:$mediaId"` and `clear()`.
- `ImagePreparer(context).prepare(uri): PrepareResult` (`Ready(PreparedImage(bytes, mime, width, height))` | `Rejected(message)`), on `Dispatchers.IO`: (1) a **bounds pass first** (`BitmapFactory.Options.inJustDecodeBounds = true`) reading `outMimeType`, `outWidth`, `outHeight`; a `null` type (SVG, corrupt file) or one outside `ALLOWED` (GIF, BMP, HEIC, …) → `Rejected("Unsupported image format. Allowed formats: PNG, JPEG, WebP")` **without decoding or converting** (a GIF must never become a JPEG); (2) `planDownscale`; (3) decode (a `null` bitmap → the same rejection); (4) re-encode JPEG 85 (PNG kept only when the source is PNG and the result is ≤ 3 MB), lowering quality 85 → 70 → 55 until ≤ **3 MB** (the gateway cuts media calls at 15 s, PARITY §5.4; the server limit stays 5 MB).
- `MediaRepository`: `upload(roomId, PreparedImage): MediaUploadResponse` (multipart field `file`, filename `upload.<ext>`), `download(roomId, mediaId): ByteArray` (`@Streaming`), `bundle(roomId)`, `addAttachment(roomId, ideaId, upload)`, `deleteAttachment(roomId, ideaId, attachmentId)` (and canvas-image methods for Task 31).
- `RoomMediaHolder(roomId, scope, repo, preparer, canEditProvider, myIdProvider, isOwnerProvider, refreshRoom: suspend () -> Boolean)` (plain class owned by `RoomViewModel`, same pattern as `VotePoolHolder`): `bundle`, `uploading`, `error` (transient), `lightbox: IdeaAttachment?`; `load()`; `onMediaEvent()` → `load()` (coalesced like pools); `attach(ideaId, uri)` (guards in order: `canEdit`; `< 3` attachments else the limit message; `preparer.prepare(uri)` (rejects a non-PNG/JPEG/WebP **source** before any decode); `validateImage` on the prepared bytes; upload; create attachment; one `uploading` flag. Errors: upload codes `FILE_TOO_LARGE` / `UNSUPPORTED_MEDIA_TYPE` / `INVALID_IMAGE` / `IMAGE_DIMENSIONS_EXCEEDED` / `EMPTY_FILE` → the web messages; `503 SERVICE_UNAVAILABLE` (gateway 15 s cut) → "Upload took too long. Please try again."; on the attachment `POST` (the `backend`, no code): `isRoomStateError` → `refreshRoom()`, then, if the room is still open, reload the bundle and show the limit message when the local count was already 3, else "Could not add the image. Please try again."); `delete(attachment)` (owner or uploader & `canEdit`); `openLightbox/closeLightbox`; `clearCache()`.
- WS: `RoomEvent.MediaChanged` for `IDEA_ATTACHMENT_ADDED/REMOVED` (+ aliases `idea-attachment-added/removed`).
- `AuthImage(roomId, mediaId, contentScale)`: `LaunchedEffect(roomId, mediaId)` loads through the cache, shows a placeholder while loading and an error glyph on failure. `AttachmentStrip` in `IdeaDetailSheet`: 64 dp thumbnails, "Attach image" button (`GetContent("image/*")`) hidden at 3 or when `!canEdit`, counter `n/3`. `LightboxDialog`: full-screen `Scrim`, image, info "`w×h · type`", delete (if allowed), close. `IdeaCard` footer `🖼 n` when attachments exist.

- [ ] **Step 1 (Tier B): Pre-Code Check** (source: `media.service.ts`, `room-media.service.ts`, `RoomMediaService`, `MediaController`, `ImageBinaryValidator`; trap check: multipart header, bearer images, IO threading, cache lifetime, 409/403 mapping, coalesced events; new exceptions used; file plan). Wait for "Go".
- [ ] **Step 2: Failing tests:** `validateImage` and `validateSourceMime` tables (6 MB, gif, svg/null mime, heic, ok); with a fake preparer: a GIF pick → `Rejected` message and **no upload request**; `planDownscale(6000, 4000, 2048)` returns a power of two (here 2) such that `6000 / result` is still ≥ 2048 but ≤ 4096, `planDownscale(1000, 800, 2048)` = 1, and a 12000 px side yields a value that brings it to ≤ 4096; LRU index evicts the oldest of 41 keys; repository upload sends a `multipart/form-data` request with part name `file` and **no manual `Content-Type`** (assert boundary header present), download returns the exact bytes, bundle parses `room_media_bundle.json`; VM: 4th attachment → limit message and no request; `canEdit=false` → nothing; a `409` with no body code → `refreshRoom()` called once, no navigation (and the limit/fallback message only when the room is still open); two rapid `onMediaEvent()` → ≤ 2 bundle loads; non-owner non-uploader cannot delete; `parseRoomEvent` for the added/removed fixtures and aliases.
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest --tests "*features.media*" --tests "*WsServiceTest"` — Expected: FAIL.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run** unit suite, `assembleDebug`; human runs `AttachmentsTest` — Expected: PASS.
- [ ] **Step 6: Checkpoint 15a (human):** attach a 12 MB phone photo: it uploads (downscaled) and appears on the web in seconds; attach on the web: appears on the phone; 4th image rejected with the message; lightbox shows size and type; delete as uploader and as owner; non-uploader cannot delete; a real `.gif` shows the unsupported-format message and nothing reaches the server; a 12 MB photo is downscaled, not rejected.
- [ ] **Step 7: Commit** `git add mobile-compose && git commit -m "feat(compose): media foundation and idea attachments"`

---

### Task 31: Canvas images

**Files:**
- Create: `main/features/media/logic/CanvasImageMath.kt` *(pure)*, `main/features/whiteboard/ui/widgets/CanvasImageLayer.kt`
- Modify: `features/media/ui/RoomMediaHolder.kt`, `features/whiteboard/logic/PositionGuard.kt` (`applyImages`), `logic/CanvasTool.kt`, `ui/widgets/{ToolBar,CanvasViewport}.kt`, `RoomViewModel.kt`, `WsService.kt` (parse `CANVAS_IMAGE_*`), `model/RoomEvent.kt`
- Test: `test/features/media/CanvasImageMathTest.kt`, `test/features/media/CanvasImageActionsTest.kt`, `test/features/whiteboard/PositionGuardTest.kt` (extend), `app/src/androidTest/.../CanvasImagesTest.kt`

**Interfaces:**
- `CanvasImageMath` *(pure)*: `const val MAX_CANVAS_IMAGES = 15`; `initialImageSize(naturalW, naturalH): Pair<Int, Int>` (long side 240, aspect kept, each side clamped 60…1200; unknown/zero size → 240 × 180); `clampImagePosition(x, y, w, h): Pair<Int, Int>` (`x ∈ 0..1000−w`, `y ∈ 0..500−h`, rounded; if `w > 1000` → 0); `resizeImage(w0, h0, dx, dy): Pair<Int, Int>` (each side rounded, 60…1200); `canEraseImage(isOwner, uploaderId, myId)`; message constants `"Maximum of 15 canvas images reached for this room."`, `"You can only erase your own images."`.
- `PositionGuard`: key `"image:<id>"`; `applyImages(images)` keeps the local geometry of a pending/just-saved image until a sync that started after the save (same semantics as ideas/drawings).
- `RoomMediaHolder`: `addCanvasImage(uri)` (guards: `canEdit`, `< 15`; upload → `POST canvas-images {mediaId, contentType, x = 380, y = 160, width, height, naturalWidth, naturalHeight, zIndex = 1}`), `selectImage(id?)`, `onImageDrag(id, x, y)` / `onImageResize(id, w, h)` (local only), `onImageDrop(id)` (**one** `PATCH` with `x, y, width, height, zIndex`, registered in `PositionGuard`; failure rolls back), `deleteImage(image)` (owner or uploader; also via Eraser tap), events `CANVAS_IMAGE_ADDED/UPDATED/DELETED` (+ aliases) → `load()` skipping geometry of an image being dragged/resized.
- `CanvasTool`: add `Image` (not a mode: the toolbar **Image** button triggers the picker; it does not change the active tool). `toolAllowsCardGestures` unchanged; images are draggable only under **Hand** and **Select**; under **Eraser** a tap deletes (permission rule above); under Pen/Highlighter/Shapes images are non-interactive (draw through them).
- `CanvasImageLayer(images, selectedId, tool, …)`: inside the scaled world box **between `DrawingLayer` and ideas**, ordered by `zIndex`; each image placed with `Modifier.offset(x.dp, y.dp).requiredSize(w.dp, h.dp)` (top-left origin), `AuthImage`; when selected and editable: border `Primary`, ✕ delete button, **resize handle** (24 dp touch target, bottom-right). Image drag and resize handle use separate chained `pointerInput`s with `localDeltaToWorld`; both discard if `canEdit` flips.

- [ ] **Step 1 (Tier B): Pre-Code Check** (source: `workspace-canvas.ts` lines for canvas-image pointer/resize, `room-media.service.ts`, `RoomMediaService`; trap check: local vs screen delta, tool dispatch, guard, z-order, memory; file plan). Wait for "Go".
- [ ] **Step 2: Failing tests:** `initialImageSize(4000, 2000) = (240, 120)`, `(1000, 3000) = (80, 240)`, `(0, 0) = (240, 180)`, `(10, 10)` → `(60, 60)` after clamp rule as web `Math.max(60, …)`; `clampImagePosition(-5, 900, 240, 120) = (0, 380)`; `resizeImage` bounds; guard keeps local geometry after a drop until a later sync; 16th upload blocked with the message and no network call; eraser tap by non-owner non-uploader → message, no delete; drop sends exactly one PATCH; `canEdit=false` mid-drag discards and sends nothing; event for an image being dragged does not move it.
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest --tests "*CanvasImageMathTest" --tests "*CanvasImageActionsTest" --tests "*PositionGuardTest"` — Expected: FAIL.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run** unit suite, `assembleDebug`; human runs `CanvasImagesTest` — Expected: PASS.
- [ ] **Step 6: Checkpoint 15b (human):** add an image on the phone: appears at the same spot/size on the web (top-left rule); move and resize on both ends at 0.3×, 1×, 4× with no drift and no snap-back; erase rules; pen strokes over images still draw; 15-image cap.
- [ ] **Step 7: Commit** `git add mobile-compose && git commit -m "feat(compose): canvas images"`

---

### Task 32: AI assistant data layer and ViewModel

**Files:**
- Create: `main/features/ai/model/AiModels.kt`, `data/{AiApi,AiRepository}.kt`, `logic/{AiErrors,AiCaps,AiPayloads}.kt` *(pure)*, `ui/AiViewModel.kt`
- Modify: `main/AppContainer.kt`, `RoomViewModel.kt` (provide ideas + `addIdea`/`updateIdea` callbacks)
- Test: `test/features/ai/{AiRepositoryTest,AiErrorsTest,AiPayloadsTest,AiViewModelTest}.kt`

**Interfaces:**
- Models port `ai.models.ts` (7 request/result pairs, `AiResponse<T>(result, meta)`, `AiUsageResponse`, `AiUserResponse`, `AiRoomIdea`). `AiApi` is built from **`retrofitAi`** (70 s).
- `AiCaps` *(pure)*: values of `AI_CAPS` (topic 500, idea 300, payload 6000, generate 1–10 default 5, group 2–30, action plan 1–15, compare 2–4, summarize 1–30).
- `AiErrors` *(pure)*: `data class NormalizedAiError(code, message, retryAfterSeconds?, canRetry)`; `normalizeAiError(t: Throwable)` — port of `normalizeAiError`: 400/`VALIDATION_ERROR` → not retryable; 429 `DAILY_LIMIT_REACHED` → not retryable ("Daily AI request limit reached. Resets at midnight UTC."); other 429 → `PROVIDER_BUSY`, `retryAfterSeconds ?: 60`, retryable; 502/`BAD_MODEL_OUTPUT`; 503/`AI_UNAVAILABLE`; `IOException` → `UNKNOWN_ERROR` with a connection message; else `UNKNOWN_ERROR` retryable.
- `AiPayloads` *(pure)*: `fun clampIdeaText(title: String, description: String): Pair<String, String>` (title ≤ 200, description ≤ 2000: the backend `IdeaService` answers 400 above that and the web does not truncate; the 80 / 280 limits are editor-UI only); `ideaText(idea)` = `"title: description"` / title / description / `"Untitled"`; `buildGroupRequest`, `buildSummarizeRequest` (votes + category), `buildCompareRequest`, `buildActionPlanRequest`, `buildRisksRequest`, `buildImproveRequest`, applying the truncation and idea selection recorded in Task 19 (e). Counts outside caps are rejected **before** any request with the web's messages.
- `AiViewModel(roomId, ideasProvider, canEditProvider, onAddIdea, onUpdateIdea, random)` (`Factory`): `state` = `mode (Room|Idea)`, `roomTool (Generate|Group|Summarize|Compare)`, `ideaTool (Improve|ActionPlan|Risks)`, one nullable result per tool, `loading`, `error`, `tier`, `usage`, `retrySeconds`, `copied`, `added: Set<String>`, `selectedIdeaId`, `compareSelected`. Methods: `open(selectedIdea: String?)` (reloads `/me` + `/usage` on **every** open, so a plan change made in Billing is picked up without any hook; selecting an idea switches to Idea mode), `generate(topic, context, count)` (blank topic ignored; ≤ 500 chars), `group()`, `summarize(title?)`, `toggleCompare(id)` (max 4, prune ids that no longer exist), `compare()`, `improve(mode)`, `actionPlan(goal?)`, `risks(context?)`; `addGenerated(item)` → `onAddIdea(title, description)` once per title (`added`), `applyImproved()` → `onUpdateIdea(id, title, text)`, `addImprovedAsNew()`; all three require `canEditProvider()`. Every call sets `loading`, ignores re-entry while loading, refreshes usage afterwards (success **and** error), and on `PROVIDER_BUSY` starts a 1 s countdown that disables retry until 0; `retry()` repeats the current tool. `val activeSummaryText: String?` = summary text, else action-plan text (`"title\n\n1. step: description…"`) — port of `getActiveSummaryOrActionPlan`. No `clear()` hook: `AiViewModel` is keyed per room and is destroyed with the room's back-stack entry.
- `RoomViewModel.addIdeaFromAi(title, description)` (text passed through `clampIdeaText`; `applyImproved` / `addImprovedAsNew` too): position `x = 250 + random(0…450)`, `y = 150 + random(0…200)` (web rule; pass `Random` for tests), colour = selected colour, `categoryId = null`, same rules as `createIdea`.

- [ ] **Step 1: Failing tests:** repository paths for all 9 endpoints and request bodies (MockWebServer; assert a 12 s-delayed response still succeeds through the AI client with a 15 s test timeout via an injectable client); `normalizeAiError` table from the fixtures (`error_ai_daily_limit.json`, `error_ai_provider_busy.json`, 400, 502, 503, `IOException`); payload builders respect caps and truncation; VM: blank topic → no call; group with 1 idea → message, no call; compare selection capped at 4; `PROVIDER_BUSY` with 3 s → countdown 3→0 in virtual time, `retry()` blocked until 0; `DAILY_LIMIT_REACHED` → `canRetry = false`; usage refreshed after success and after error; double `generate` while loading → one request; `addGenerated` twice → one `onAddIdea`; `addGenerated` with a 300-char title and a 3000-char description → `onAddIdea` receives 200 / 2000 characters; `canEdit=false` → `addGenerated`/`applyImproved` do nothing; `activeSummaryText` prefers summary over plan.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*features.ai*"` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the same tests, full suite — Expected: PASS.
- [ ] **Step 5: Commit** `git add mobile-compose && git commit -m "feat(compose): ai assistant data layer and viewmodel"`

---

### Task 33: AI assistant UI

**Files:**
- Create: `main/features/ai/ui/{AiSheet,AiHeader,AiRoomTools,AiIdeaTools,GenerateForm,GenerateResult,GroupResult,SummarizeResult,CompareForm,CompareResult,ImproveResult,ActionPlanResult,RisksResult,AiErrorBanner}.kt`
- Modify: `RoomScreen.kt` (✨ button opens the sheet), `IdeaDetailSheet.kt` (**✨ Ask AI** enabled), `IdeaCard.kt` (no direct AI button), `AppContainer.kt`
- Test: `app/src/androidTest/.../AiSheetTest.kt`

**Interfaces:**
- `AiSheet(roomId, selectedIdeaId?, onClose)`: full-height `ModalBottomSheet`. **Header:** "✨ MindSpark AI", tier badge (PREMIUM gold / FREE primary), quota pill "`remaining/dailyLimit` left" (tooltip text "resets at midnight UTC" as a caption). **Mode tabs** Room / Idea; **tool chips** (Room: Generate, Group, Summarize, Compare; Idea: Improve, Action plan, Risks) in a scrollable `Row` of `FilterChip`. Each tool: form → run button → loading ("Free tier models may take 3–5 seconds") → result cards with footer "Generated by {model} ({tier})".
- Results: Generate = list with **Add to canvas** (→ "Added ✓", disabled when `!canEdit`); Group = named groups with rationale and idea titles (resolve titles by id; `ungroupedIds` listed); Summarize = summary, themes chips, top ideas with reasons, open questions; Compare = criteria, per-idea scores/strengths/weaknesses, recommendation card; Improve = title, text, `changes` bullets, **Apply to this idea** (own idea only) and **Add as new**; Action plan = title, ordered steps with priority chip, related ideas, quick wins; Risks = items with severity chip (`Error` high, `Warning` medium, `Info` low) and mitigation. **Copy** button on each result (`LocalClipboardManager`, caption "Copied!" for 2.5 s).
- `AiErrorBanner`: message; **Retry** hidden when `!canRetry`; shows "Retry in Ns" disabled during the countdown; Daily-limit error shows plan hint with **View plans** → Billing.
- Opening from the top bar → Room mode; from the idea sheet → Idea mode with that idea selected.
- Closed room: generation allowed, add/apply buttons disabled with a caption.

- [ ] **Step 1 (Tier B): Pre-Code Check** (source: `ai-drawer.html/ts/scss`; trap check: sheet inside a screen with gestures, keyed VM, long lists keys, text-field IME; file plan; the 14 files ≤ 80 lines each). Wait for "Go".
- [ ] **Step 2: Failing UI tests** (fake `AiViewModel` state): header shows tier and `7/10 left`; running Generate shows loading then cards; **Add to canvas** calls the callback once and shows "Added ✓"; `PROVIDER_BUSY` shows a disabled "Retry in 3s"; daily-limit hides Retry; closed room disables add/apply; opening with an idea id lands on Improve.
- [ ] **Step 3: Run** `./gradlew connectedDebugAndroidTest --tests "*AiSheetTest"` (human) — Expected: FAIL.
- [ ] **Step 4: Implement** (one composable per concern, ≤ 30-line functions).
- [ ] **Step 5: Run** unit suite, `assembleDebug`, UI test — Expected: PASS.
- [ ] **Step 6: Checkpoint 16 (human):** (AI service running with a key) generate ideas and add two to the canvas (appear on web), group, summarize, compare 2–3 ideas, improve/expand an own idea and apply, action plan, risks; quota decreases; exhaust the quota → daily-limit message; Design QA pair.
- [ ] **Step 7: Commit** `git add mobile-compose && git commit -m "feat(compose): ai assistant"`

---

### Task 34: In-room Save snapshot and Export

**Files:**
- Create: `main/features/sessions/ui/{SaveSnapshotDialog,SaveExportActions}.kt`
- Modify: `RoomMenu.kt`, `RoomScreen.kt`, `RoomViewModel.kt`, `SessionRepository` usage via `AppContainer`
- Test: `test/features/whiteboard/SaveSnapshotTest.kt`, `app/src/androidTest/.../SaveSnapshotDialogTest.kt`

**Interfaces:**
- Overflow menu **Save / Export**: **Save session snapshot…**, **Export Markdown / JSON / CSV** (share via `ExportSaver`). Available to every member even when the room is closed (as on the web); not blocked by `canEdit`.
- `SaveSnapshotDialog`: title (default room name), notes (optional, multiline), checkbox **Attach latest AI summary** shown only when `AiViewModel.activeSummaryText != null`, default checked; **Save** disabled while saving.
- `RoomViewModel.saveSnapshot(title, notes, includeAi)` → `SessionRepository.save(CreateSnapshotRequest(roomId, title?.takeIf{it.isNotBlank()}, notes?…, aiSummary = if (includeAi) text else null))`; on success `savedSnapshot: StateFlow<SavedSnapshot?>` + `savedShown()` → Snackbar "Snapshot saved: {title}" with **Open** (navigates to `sessions/{id}`); failure → "Failed to save session snapshot." `exportLive(format)` → `ExportedFile` via `exportFile: StateFlow<ExportedFile?>` + `exportHandled()`; failure → "Failed to export room."

- [ ] **Step 1: Failing tests:** blank title/notes are sent as absent; `includeAi = false` sends no `aiSummary`; `includeAi = true` sends `activeSummaryText`; works when `room.closed = true`; success sets `savedSnapshot` once (`savedShown()` clears); failure sets the message; export hands over bytes once; UI: checkbox hidden without an AI summary.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*SaveSnapshotTest"` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** tests + `assembleDebug`; human runs `SaveSnapshotDialogTest` — Expected: PASS.
- [ ] **Step 5: Checkpoint 17 (human):** save a snapshot with an AI summary; it appears under Sessions on phone and web with the ✨ badge; export live room as CSV and share it.
- [ ] **Step 6: Commit** `git add mobile-compose && git commit -m "feat(compose): in-room snapshot save and export"`

---

### Task 35: Parity hardening and regression

**Files:**
- Modify: `RoomViewModel.kt`, `AppContainer.kt`, `AuthViewModel.kt`, all new ViewModels as needed; create `main/core/session/SessionReset.kt`, `docs/mobile-compose/PARITY_ACCEPTANCE.md`
- Test: `test/features/whiteboard/{ClosedRoomMatrixTest,ResyncCoverageTest,RoomExitTest}.kt`, `test/core/session/SessionResetTest.kt`

**Interfaces:**
- **Closed-room matrix:** a table-driven test calls every mutating method added in Tasks 29–34 (`votes`, `attach`, `addCanvasImage`, `onImageDrop`, `deleteImage`, `addGenerated`, `applyImproved`, `start/end pool`) with `canEdit = false` and asserts **zero** repository calls; and with a `409` / `403` whose body has **no code** (and with `ROOM_CLOSED`) from the fake, asserts the room is refreshed once, no exit message is emitted, and the error is transient; with the refreshed room still open the feature fallback message appears (PARITY §5.3).
- **Resync coverage:** the 15 s loop, `onResync`, and resume reload **ideas, drawings, categories, vote pool, attachments + canvas images**, each once; a late response never overrides a pending `PositionGuard` item (ideas, drawings, images).
- **Room exit:** `RoomViewModel.onCleared()` closes the socket, sends `presence/leave` via `appScope`, cancels uploads, clears `ImageCache`; rotation does none of these (V1 trap). `startLoops()/stopLoops()` still idempotent with the new loads.
- **`SessionReset`:** one function holding the cleanup hooks added in Tasks 25, 27 and 30: reset notifications, reset billing (+ clear the pending checkout), clear the image cache. It is called from the single `SignedOut` effect in `MindSparkApp` (Task 24), so manual log-out **and** `sessionExpired` are covered. It does **not** touch the token store (`AuthService` already clears it) nor room state (`VotePoolHolder`, `RoomMediaHolder` and `AiViewModel` die with the room's back-stack entry, which sign-out pops). Test with fakes: every reset is called exactly once per transition to `SignedOut`, not on recomposition, not on `SignedIn`.
- `PARITY_ACCEPTANCE.md`: table web feature → mobile screen → task → checkpoint → status, filled from the real code.
- Full verification: `./gradlew testDebugUnitTest`, `./gradlew lintDebug`, `./gradlew assembleDebug -PhostIp=<ip>`; the human runs the whole `connectedDebugAndroidTest` suite.

- [ ] **Step 1 (Tier B): Pre-Code Check** (list every mutating method found by reading, not guessing; trap check; file plan). Wait for "Go".
- [ ] **Step 2: Failing tests** as listed.
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest --tests "*ClosedRoomMatrixTest" --tests "*ResyncCoverageTest" --tests "*RoomExitTest" --tests "*SessionResetTest"` — Expected: FAIL.
- [ ] **Step 4: Implement** only what the tests demand; report any real bug found in earlier tasks instead of refactoring.
- [ ] **Step 5: Run** full unit suite, `lintDebug`, `assembleDebug` — Expected: all PASS, no new lint errors.
- [ ] **Step 6: Checkpoint 18 (human, end-to-end):** with the web app side by side: every row of `PARITY_ACCEPTANCE.md`; sign out/in as another user shows no leftovers (R8); close the room on the web while voting, uploading and dragging an image (R1); airplane-mode toggle; rotation; Back behaviour.
- [ ] **Step 7: Commit** `git add mobile-compose docs && git commit -m "feat(compose): parity hardening and acceptance"`

---

## Optional Task 36 (not scheduled): Admin read-only overview

Only if requested. `GET /api/admin/stats/platform|billing|ai` (needs realm role `admin`; hide entry otherwise), three read-only cards, no write actions. Plans/subscriptions/admin-accounts management stays web-only.

## Self-review notes

- **Coverage:** every row of PARITY §4 maps to a task: theme (21), components/Home (22), room redesign (23), nav (24), notifications (25), sessions (26), billing (27–28), pools + detail sheet (29), attachments (30), canvas images (31), AI (32–33), snapshot/export (34), hardening (35).
- **V1 decisions superseded:** card 220 × 120; join code 6; tap-card → detail sheet; no FAB on Home; palette; serif → Bricolage; "403 = closed" → 403 *or* 409; print/PDF → Share.
- **Dependencies:** 19 → 20 → 21 → 22 → 23 → 24 → 25 → 26 → 27 → 28 → 29 → 30 → 31 → 32 → 33 → 34 → 35. Task 25's checkpoint does not need Task 29. Task 34 needs Tasks 26 and 32.
- **Review gates:** fresh-chat code reviews after Tasks **23, 28, 31, 35** (see workflow).
- **Revision v2.1 (cross-check against the repomix source):** (1) the `backend` returns no JSON code for its closed-room / permission / pool-state / attachment-limit errors → `isRoomStateError` (renamed), refresh-room-first rule and per-feature fallbacks (Global Constraints, Tasks 19, 20, 29, 30, 35); (2) `VotePoolHolder` / `RoomMediaHolder` are owned by `RoomViewModel`, `AiViewModel` stays keyed per room, the `onPlanChanged` hook is removed and sign-out cleanup is one `SignedOut` effect (Tasks 24, 25, 27, 30, 32, 35); (3) checkout verification handles `PAYMENT_NOT_COMPLETED` and has a 30-minute pending window (Tasks 27–28); (4) the image format is checked before decoding and uploads target ≤ 3 MB (Task 30); (5) `avatarBadges` ports `getInitialsBadge` (Task 22); (6) the room top bar is split into two rows (Task 23); (7) snapshot Delete follows the web + 403 handling, filenames are sanitized (Task 26); AI text is truncated to the backend limits 200 / 2000 (Task 32); (8) the V1 sheet / lifecycle / clipboard exceptions are extended to the named V2 files.
