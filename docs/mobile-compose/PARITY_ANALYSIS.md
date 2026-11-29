# MindSpark Mobile (Compose) — Parity & Redesign Analysis

> **Purpose:** single reference for *what the web app has that the Compose client lacks* and *how the Compose UI must look* to match the web's current "Cosmic Midnight" theme. `IMPLEMENTATION_PLAN_V2.md` (Tasks 19–35) implements everything here. UI tasks read **§2 Design Tokens** and **§3 Component Specs**; feature tasks read **§4 Gap Matrix** and **§5 Contract Deltas**.

## 0. Sources and caveats

- **Web truth:** the `SFE7/MindSpark` repomix export (Angular `frontend/`, Spring `backend/`, and the `session-service`, `media-service`, `notification-service`, `subscription-service`, `ai-service`, `api-gateway`).
- **Mobile baseline:** `IMPLEMENTATION_PLAN.md` Tasks 0–18 + `AGENT_WORKFLOW.md`. The repomix did **not** contain `mobile-compose/` and `docs/`, so the mobile baseline is *as planned*, not as coded. If the code differs, the agent reports it in the Pre-Code Check of the relevant task.
- Items marked **(verify)** are inferred from web code and must be confirmed against source in Task 19 before use.
- **v2.1:** §5.3–§5.6 were cross-checked against the repomix source and corrected (error codes are often absent from `backend` bodies; media re-encoding; gateway 15 s limit; checkout outcomes). See §7.
- The backend is never modified. Everything is consumed through the gateway at `http://<HOST_IP>:8080` (verified: gateway routes `/api/rooms|ideas|comments|categories|drawings|users`, `/api/ai`, `/api/plans|subscriptions|billing`, `/api/sessions`, `/api/media`, `/api/notifications`, `/ws/**`).

---

## 1. What changed on the web since the mobile plan was written

| Area | Mobile plan (old) | Web (current) |
|---|---|---|
| Theme | Light cream/ink/coral, serif headings | Dark "Cosmic Midnight", glass surfaces, sans display font |
| Draw palette | Ink, Coral, Butter, Sage, Sky, Lilac | Mist, Periwinkle, Coral, Gold, Mint, Lilac |
| Idea card | 210×110, vote + comment | Category badge, title, description, attachment strip, vote, pool vote chip, attach, comment, AI |
| Header nav | Rooms only | Rooms · Sessions · Plans & Billing · Admin · notification bell |
| Room tools | Hand, Select, Pen, Highlighter, Shapes, Idea, Eraser | + **Image** upload tool, **AI** button, **Save/Export** menu, **Vote Pool** banner |
| Realtime events | idea/drawing/comment/category/cursor/lock | + `VOTE_POOL_UPDATED`, `IDEA_ATTACHMENT_ADDED/REMOVED`, `CANVAS_IMAGE_ADDED/UPDATED/DELETED` |
| Errors | closed room = 403 | Vote-pool and room-media mutations answer a closed room with **409**, but the `backend` sends **no JSON code** for it (§5.3); plan limits are **403 with a code** |

---

## 2. Design Tokens (source: `frontend/src/styles.scss`, `:root`)

### 2.1 Raw tokens → Kotlin (`ui/theme/MsColors.kt`, plain `object`, the *only* place besides `Color.kt` that may contain hex literals)

| Token | Hex / value | Kotlin name |
|---|---|---|
| `--ms-bg` | `#060A22` | `Bg` |
| `--ms-canvas-bg` | `#080D2B` | `CanvasBg` |
| `--ms-canvas-dot` | `#1D2766` | `CanvasDot` |
| `--ms-surface` | `#0D1438` | `Surface` |
| `--ms-surface-raised` | `#141D4F` | `SurfaceRaised` |
| `--ms-surface-focus` | `#172159` | `SurfaceFocus` |
| glass gradient (72/58/68 %) | `rgba(16,24,66,.72) → rgba(10,16,48,.58) → rgba(22,32,86,.68)` | `GlassBrush` (no blur; see §2.4) |
| glass heavy (92/88/92 %) | `rgba(16,24,66,.92) → rgba(10,16,48,.88) → rgba(22,32,86,.92)` | `GlassHeavyBrush` (use for sheets, top/tool bars) |
| modal backdrop | `rgba(4,7,24,.75)` | `Scrim` |
| `--ms-primary` | `#6F82F2` (hover `#8294F8`, light `#B4BEFF`) | `Primary`, `PrimaryHover`, `PrimaryLight` |
| `--ms-gold` | `#FFC83D` (hover `#FFE17D`) | `Gold` |
| `--ms-coral` | `#FF9A8F` (hover `#FFB0A7`) | `Coral` |
| `--ms-violet` / `--ms-mint` | `#8B5CF6` / `#34D399` | `Violet`, `Mint` |
| text / secondary / muted / subtle | `#F4F6FF` / `#C5CEEE` / `#9AA5CE` / `#6F7AA8` | `Text`, `TextSecondary`, `TextMuted`, `TextSubtle` |
| border / subtle / glass / glass-strong | `#27316E` / `#27316E@50%` / `#B4BEFF@22%` / `#B4BEFF@42%` | `Border`, `BorderSubtle`, `BorderGlass`, `BorderGlassStrong` |
| success / warning / error / info | `#10B981` / `#F59E0B` / `#F43F5E` / `#38BDF8` (bg = same @14 %, border = same @40–42 %) | `Success…`, `Warning…`, `Error…`, `Info…` |
| disabled button fill | `#3A4582` (home-page.scss) | `Disabled` |

### 2.2 Material 3 `darkColorScheme` mapping (`ui/theme/Color.kt`)

| M3 role | Value |
|---|---|
| `primary` / `onPrimary` | `Primary` / `#FFFFFF` (web uses white on primary) |
| `primaryContainer` / `onPrimaryContainer` | `SurfaceFocus` / `PrimaryLight` |
| `secondary` / `onSecondary` | `Coral` / `Bg` (web: coral button text `#060A22`) |
| `tertiary` / `onTertiary` | `Gold` / `Bg` |
| `background` / `onBackground` | `Bg` / `Text` |
| `surface` / `onSurface` | `Surface` / `Text` |
| `surfaceVariant` / `onSurfaceVariant` | `SurfaceRaised` / `TextSecondary` |
| `surfaceContainer*` | `Surface` (low) → `SurfaceRaised` (high) → `SurfaceFocus` (highest) |
| `outline` / `outlineVariant` | `Border` / `BorderSubtle` |
| `error` / `onError` | `Error` / `#FFFFFF` |
| `scrim` | `Scrim` |

### 2.3 Typography (`ui/theme/Type.kt`; **system fonts only, custom fonts skipped by decision**)

| Role | Font | Weight | Notes |
|---|---|---|---|
| `displayLarge/Medium`, `headline*`, `titleLarge`, wordmark, card titles | Bricolage Grotesque | 600/700/800 | letter-spacing −0.03 em for hero (web `.hero-title`: 800, line-height 1.05) |
| `titleMedium/Small`, `body*`, `label*`, buttons | Inter | 400/500/600/700 | button text 700, 14 sp |
| codes, badges, OTP, room code pill, category badge | JetBrains Mono | 400/500/600 | category badge: 10 sp, uppercase, +0.04 em |

> The web uses Bricolage Grotesque / Inter / JetBrains Mono. On mobile the three roles map to `MsFonts.Display` (system sans, bold/extra-bold), `MsFonts.Body` (system sans) and `MsFonts.Mono` (system monospace). Keep weights, sizes and letter-spacing below; only the typeface differs. `MsFonts` is the single place to swap in real fonts later.

Wordmark: **MindSpark** (Display 800) in the shell app bar. The room top bar has **no wordmark** on mobile (no room for it on a 360 dp phone; see §3 `RoomTopBar`).

### 2.4 Shape, elevation, glass

| Element | Spec |
|---|---|
| Buttons, inputs | height 46 dp, radius 12 dp |
| Cards (room, action) | radius 16–18 dp, 1 dp `Border`, fill `Surface` |
| Modals / sheets | radius 18 dp, fill `Surface` + 1 dp `BorderGlass` |
| Pills, chips, tool bar | radius 999 (`CircleShape`) |
| OTP slot | 42 × 46 dp, radius 10 dp, mono 20 sp |
| Glass panels | `GlassHeavyBrush` + 1 dp `BorderGlass`. **No `backdrop-filter` equivalent**: Compose cannot blur what is behind a panel, so we use the opaque-ish gradient. Do not use `Modifier.blur`. |
| Glow | selected/primary elements: `Primary@45%` ring or 1 dp border; no animated glow. |
| Focus ring | border `Primary` + 3 dp `Primary@28%` outer stroke (inputs); OTP focus uses `Coral`. |

### 2.5 Draw palette (`whiteboard/logic/Palette.kt`, replaces Ink/Coral/Butter/Sage/Sky/Lilac)

| Name | Hex |
|---|---|
| **Mist** (default selected) | `#E2E8F0` |
| Periwinkle | `#6F82F2` |
| Coral | `#FF9A8F` |
| Gold | `#FFC83D` |
| Mint | `#34D399` |
| Lilac | `#A78BFA` |

Rules (web `workspace-canvas.ts`): `renderColor("#273b3b") → "#E2E8F0"` **at render time only** (stored data is never rewritten); a missing idea colour falls back to `#6F82F2`; new ideas and shapes are saved with the *selected* colour; pen width 5 / opacity 1; highlighter width 30 / opacity 0.35; shapes minimum 12.

### 2.6 Canvas look

- Background `CanvasBg` with a **dot grid**: dots `CanvasDot`, radius 1.5 dp-equivalent. Web uses a 28 px screen-space grid; mobile draws the grid **in world space, one dot every 25 world units** (40 × 20 dots) inside the scaled world box so it pans/zooms with content.
- Strokes: round caps/joins, fill none.
- Selection box: dashed `Primary` rectangle, 4-unit padding, 4-unit radius.
- Remote cursor: white-outlined arrow + name chip filled with the user's colour.
- Home backdrop: `Bg` + two soft radial "nebulae" (`Primary@18%` top-right, `Coral@10%` bottom-left) + ~24 fixed star dots (`#FFFFFF`, `PrimaryLight`, `Gold`, radius 1–2.2, alpha 0.45–0.85) drawn once in a `Canvas`; **no animation**.

### 2.7 Status / system chrome

- Status & navigation bars `Bg`, light icons; `enableEdgeToEdge()`; splash background `Bg`.
- Launcher icon: web mascot (`mindspark-mascot.png`) on `Bg`, or a `Primary` "M" if the mascot is not legible at 48 dp.
- Connection pill (room): connected = `Mint` dot + "Connected"; reconnecting = `Warning` dot + "Reconnecting".
- Badges: **Closed** = coral tint (`Coral@16%` fill, `Coral@35%` border, coral text, 10 sp bold); **Offline (owner away)** = warning tint; **Creator/Owner** = `Gold` text on `Gold@14%`; AI tier **PREMIUM** = gold, **FREE** = primary.

---

## 3. Component Specs (`ui/components/`, Task 22)

| Component | Web origin | Spec |
|---|---|---|
| `MsButton(kind = Primary \| Coral \| Ghost)` | `.ms-btn`, `.create-btn`, `.join-btn` | 46 dp; Primary fill `Primary`/white text; Coral fill `Coral`/`Bg` text; Ghost = 1 dp `BorderGlass`, text `TextSecondary`; disabled fill `Disabled`, 60 % alpha |
| `MsTextField` | `.ms-input` | fill `SurfaceRaised`, border `Border`; focus per §2.4; placeholder `TextMuted@70%` |
| `OtpField(code, onChange, length = 6)` | `.otp-slot` | 6 slots, uppercase `[A-Z0-9]`, paste fills slots, backspace moves left |
| `GlassPanel` | `.ms-glass-panel` | §2.4 |
| `CodePill(code)` | `.code-pill` | mono 12 sp, `PrimaryLight` on `SurfaceRaised`, radius 6 |
| `StatusBadge(kind)` | `.closed-badge` etc. | §2.7 |
| `AvatarBadges(room)` | `home-page.ts getInitialsBadge` | owner username's first 2 letters uppercased (fallback: room-name initials: two words → first letter of each, one word → first two letters; else `MS`), then `+N` (N = `memberCount − 1`) only when `memberCount > 1`. **No member initials** |
| `MsDialog` | `.ms-modal-card` | max width 480 dp, `Surface`, `BorderGlass`, radius 18 |
| `StarfieldBackground` | `.cosmic-backdrop` | §2.6 |
| `MindSparkWordmark` | `.brand-name` | §2.3 |
| `RoomTopBar` + `RoomStatusStrip` | `.floating-header` | Row 1 (glass heavy): back, room name (1 line, ellipsis, takes the free width), ✨ AI, participants + count, overflow. Row 2 strip (≈ 28 dp): `CodePill` (tap to copy), connection pill, `StatusBadge` (Closed / Offline). No wordmark. AI, participants and overflow must stay visible at 360 dp with a 40-character room name |
| `EmptyView`, `LoadingView`, `ConnectionErrorView` | empty/loading states | restyled with tokens; empty state keeps the ✨ glyph and web wording ("No rooms yet — create your first room above to spark an idea.") |

Idea card (whiteboard, Task 23): fixed **220 × 120 world units** (was 210 × 110). Fill = idea colour at **18 %** over `Surface`; border 1.5 dp idea colour (≈70 % alpha); radius 18; title Bricolage 700 15 sp centred, 2 lines; description Inter 12 sp `TextSecondary`, 1 line; category badge mono pill on `SurfaceRaised@85%` with `PrimaryLight` text; footer: vote chip (▲ n, filled `Primary` when voted), 💬 icon, and — only when non-zero — 🖼 n (attachments) and 🗳 n (my pool votes). "Held by X" lock badge top-right (`Primary` fill, white 10 sp bold). **All other actions (pool +/−, attach, AI, edit, delete) live in the Idea Detail Sheet** (tap on card), because the web footer does not fit a phone card.

---

## 4. Gap Matrix

Legend: ✅ in old mobile plan · ➕ missing (planned task) · ⛔ intentionally out of scope.

### 4.1 App-level

| Web feature | Source | Mobile | Task |
|---|---|---|---|
| Rooms home, create, join, delete | `home-page` | ✅ (restyle) | 22 |
| Join code is **6** chars (OTP) | `home-page.ts` `otpSlots` | ✅ but plan said max 8 → fix | 22 |
| Room limit alert (`403 ROOM_LIMIT_REACHED {current, limit, message}`) + "Upgrade Plan →" | `home-page.ts` | ➕ | 22 |
| Participant limit on join (`403 PARTICIPANT_LIMIT_REACHED`) | `home-page.ts` | ➕ | 22 |
| Room avatars, room type icons | `home-page.html` | ➕ | 22 |
| Navigation: Rooms / Sessions / Plans & Billing | `header` | ➕ bottom nav | 24 |
| Notifications (bell, unread poll 30 s, list, read, read-all, delete, `actionUrl`) | `header`, `notification.service` | ➕ | 25 |
| Saved Sessions (list, search, detail report, delete, export md/json/csv) | `sessions-*` | ➕ | 26 |
| Plans & Billing (plans, subscription, usage, history, subscribe, upgrade, cancel, Polar checkout, simulated checkout) | `billing-*` | ➕ | 27, 28 |
| Admin console (overview, plans, subscriptions, admins) | `admin-*` | ⛔ desktop operations tool; `isAdmin` entry hidden on mobile | — |

### 4.2 In-room

| Web feature | Mobile | Task |
|---|---|---|
| Dark canvas, dot grid, new palette, new idea card, glass tool bar/top bar | ➕ (restyle) | 21, 23 |
| Vote Pool (start, banner, +/− per idea, live tallies, end, new pool; `VOTE_POOL_UPDATED`) | ➕ | 29 |
| Idea detail (all actions for an idea) | ➕ (new mobile pattern) | 29 |
| Idea image attachments (max 3, lightbox, delete by owner/uploader; WS events) | ➕ | 30 |
| Canvas images (max 15, move, resize, z-index, eraser, WS events) | ➕ | 31 |
| AI assistant: Room mode (generate, group, summarize, compare), Idea mode (improve/expand, action plan, risks), tier + daily quota, retry countdown, add/apply to canvas | ➕ | 32, 33 |
| Save session snapshot (title, notes, attach AI summary) | ➕ | 34 |
| Export live room md/json/csv | ➕ | 34 |
| Print / Save as PDF | ⛔ replaced by Android **Share** of the exported file | 26, 34 |
| Idea editor limits: title ≤ 80, description ≤ 280 | ➕ (not in old plan) | 23 |
| AI text added/applied as an idea: backend `IdeaService` rejects title > 200 or description > 2000 (400); the web does not truncate; mobile truncates to 200 / 2000 (the 80 / 280 limits are editor-UI only) | ➕ | 32 |
| Room name ≤ 120 | ✅ | — |
| Everything else (ideas, categories, comments, drawing, undo/redo, realtime, governance, read-only) | ✅ | 0–18 |

---

## 5. Contract Deltas (verified from source unless marked *(verify)*)

### 5.1 New endpoints (all `Authorization: Bearer`, gateway `:8080`)

| Area | Endpoints |
|---|---|
| Notifications | `GET /api/notifications?limit=30&unreadOnly=false` → `{items[], unreadCount}`; `GET /api/notifications/unread-count` → `{unreadCount}`; `PATCH /api/notifications/{id}/read`; `PATCH /api/notifications/read-all` → `{updatedCount}`; `DELETE /api/notifications/{id}`. Item: `id, eventId, userId, eventType, title, message, actionUrl?, metadata?, isRead, createdAt`. `actionUrl` values seen: `/room/{id}`, `/billing`. |
| Sessions | `GET /api/sessions/snapshots?roomId&q`; `GET /api/sessions/snapshots/{id}`; `POST /api/sessions/snapshots {roomId, title?, notes?, aiSummary?}`; `DELETE /api/sessions/snapshots/{id}`; `GET /api/sessions/snapshots/{id}/export?format=md\|json\|csv`; `GET /api/sessions/rooms/{roomId}/export?format=…` (both return a file with `Content-Disposition`, exposed by CORS). Permissions (`SessionSnapshotService`): **save** = any room member (or admin); **delete** = admin, `savedByUserId` or `ownerUserId` (room owner), otherwise `403 FORBIDDEN`. The web shows Delete to everyone and relies on the 403; mobile does the same (the app has no Keycloak `sub` to compare) |
| Plans & billing | `GET /api/plans`; `GET /api/subscriptions/me`; `GET /api/rooms/usage` → `{activeRoomsCount}`; `GET /api/billing/history`; `GET /api/subscriptions/payment-config`; `POST /api/subscriptions/checkout {planCode, returnOrigin}`; `POST /api/subscriptions/checkout/confirm {checkoutId}`; `POST /api/subscriptions/subscribe {planCode, paymentMethodLabel?}`; `POST /api/subscriptions/upgrade {targetPlanCode, paymentMethodLabel?}`; `POST /api/subscriptions/cancel` |
| AI | `GET /api/ai/me`, `GET /api/ai/usage`; `POST /api/ai/ideas/generate|improve|group|action-plan|risks|compare`; `POST /api/ai/sessions/summarize`. Responses `{result, meta:{model,tier}}`. Errors `{error, message, retryAfterSeconds?}`; 429 `DAILY_LIMIT_REACHED` vs provider-busy 429. |
| Vote pools | `GET /api/rooms/{r}/vote-pools/active?includeLatestClosed=true` (**204** when none); `POST …/vote-pools {title, votesPerParticipant?, allowMultipleVotesPerIdea?}`; `POST …/{pool}/votes {ideaId}`; `DELETE …/{pool}/votes/{ideaId}`; `POST …/{pool}/close` |
| Media | `POST /api/media/rooms/{r}` multipart field **`file`** → `{mediaId, roomId, url, contentType, width, height, sizeBytes}`; `GET /api/media/rooms/{r}/{mediaId}` (image bytes, needs Bearer); `DELETE /api/media/rooms/{r}/{mediaId}` |
| Room media | `GET /api/rooms/{r}/attachments` → `{ideaAttachmentsByIdeaId, canvasImages}`; `POST/DELETE /api/rooms/{r}/ideas/{i}/attachments[/{a}]`; `POST /api/rooms/{r}/canvas-images`; `PATCH …/canvas-images/{id} {x,y,width,height,zIndex?}`; `DELETE …/canvas-images/{id}` |

### 5.2 New WebSocket server → client messages

`VOTE_POOL_UPDATED {poolId,status,title,votesPerParticipant,allowMultipleVotesPerIdea,tallies[]}` (no per-user fields → **reload the pool via REST**); `IDEA_ATTACHMENT_ADDED {attachment}`; `IDEA_ATTACHMENT_REMOVED {roomId,ideaId,attachmentId}`; `CANVAS_IMAGE_ADDED {image}`; `CANVAS_IMAGE_UPDATED {image}`; `CANVAS_IMAGE_DELETED {roomId,imageId}`. The web also accepts lower-case-hyphen aliases (`vote-pool-updated`, …); accept both. Mobile strategy: **on any media or pool event, refetch** (`/attachments`, `/vote-pools/active`) — idempotent and tolerant of duplicates; skip applying server geometry for an image the user is currently dragging.

### 5.3 Error semantics (changes the old "403 means refresh" rule)

**Where the error code actually lives** (verified in source; Task 19 re-confirms with real `curl` bodies):

| Origin | Mechanism | JSON body |
|---|---|---|
| `backend` plan limits | `SubscriptionExceptionHandler` | `{error:"ROOM_LIMIT_REACHED" or "PARTICIPANT_LIMIT_REACHED", message, limit, current, …}` (403); `SUBSCRIPTION_SERVICE_UNAVAILABLE` (503) |
| `backend` vote budget | `@ExceptionHandler` in `VotePoolController` | `{error:"VOTE_BUDGET_EXCEEDED", remaining, limit}` (409) |
| `backend` everything else that throws `ResponseStatusException` (`VotePoolService`, `RoomMediaService`, `IdeaService`, …): `ROOM_CLOSED`, `NOT_ROOM_MEMBER`, `NOT_ROOM_OWNER`, `ACTIVE_VOTE_POOL_EXISTS`, `VOTE_POOL_CLOSED`, `DUPLICATE_IDEA_VOTE`, `IDEA_ATTACHMENT_LIMIT_REACHED`, `CANVAS_IMAGE_LIMIT_REACHED`, `UNAUTHORIZED_DELETE`, … | no `@ControllerAdvice` for it, and no `server.error.include-message` anywhere in the repo (Spring default `never`) | **status only**, e.g. `{"timestamp":"…","status":409,"error":"Conflict","path":"…"}`. The reason string (`ROOM_CLOSED`, …) is **not** in the body, so `apiErrorCode` returns `null`. The web has the same blind spot (it reads `err.error.message`) |
| `media-service`, `session-service`, `subscription-service`, `ai-service` | own `GlobalExceptionHandler` | `{error, message[, extra]}`; `media-service` sets both fields to the reason (`FILE_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE`, `INVALID_IMAGE`, …) |

**Rule:** a room-scoped mutation on the `backend` that answers **409 or 403 with a `null` code** (or `ROOM_CLOSED`) means *"something about the room changed"*: **refresh the room first**, then decide. Only `GET /api/rooms/{id}` / presence 403/404 means removed (V1 rule).

| Situation | Status + code | Mobile behaviour |
|---|---|---|
| `POST /api/rooms` over the limit | `403 ROOM_LIMIT_REACHED {current, limit, message}` | limit alert + Upgrade |
| join over the limit | `403 PARTICIPANT_LIMIT_REACHED {limit, message}` | message |
| room-scoped mutation (pool, attachment, canvas image, idea) on `backend` | `409` / `403`, code `null` (or `ROOM_CLOSED`) | `isRoomStateError(t)` → refresh the room: 403/404 there → removed; closed/offline → read-only banner, stay in the room; room still open → feature fallback below |
| vote over budget | `409 VOTE_BUDGET_EXCEEDED {remaining, limit}` | message + reload pool |
| pool call, `409`, no code, room open (`ACTIVE_VOTE_POOL_EXISTS`, `VOTE_POOL_CLOSED`, `DUPLICATE_IDEA_VOTE`) | fallback | reload pool + "The vote pool changed, so it was reloaded."; `404` → reload pool |
| attachment / canvas-image add, `409`, no code, room open | fallback | reload the bundle; local count already ≥ 3 / 15 → the limit message, else "Could not add the image. Please try again." |
| `403`, no code, room open and still a member (`NOT_ROOM_OWNER`, `UNAUTHORIZED_DELETE`) | fallback | "You don't have permission to do that." |
| `400`, no code (`IDEA_ROOM_MISMATCH`, …) | fallback | generic message (client bug) |
| media upload (coded by `media-service`) | `413 FILE_TOO_LARGE`, `415 UNSUPPORTED_MEDIA_TYPE`, `400 INVALID_IMAGE` / `IMAGE_DIMENSIONS_EXCEEDED` / `EMPTY_FILE` | the web messages (Task 30) |
| gateway timeout / open circuit | `503 SERVICE_UNAVAILABLE` (gateway fallback) | transient "Service is busy, please try again." |

`apiErrorCode(t)` must read both `error` and `message` and accept only `UPPER_SNAKE` values (Spring's human-readable `error:"Conflict"` is ignored) (Task 20). Confirm real bodies in Task 19; where a body has no code record `NO_CODE`.

### 5.4 Timeouts

| Call | Gateway | OkHttp read timeout on mobile |
|---|---|---|
| default REST | 15 s | 15 s |
| `/api/ai/**` | **60 s** | **70 s** (separate client) |
| `/api/media/**` | route 20 s, but the circuit-breaker time limiter (`GatewayResilienceConfig`: 60 s only for `aiServiceCB`, **15 s for every other route**) cuts it at **15 s** | 40 s (harmless); design uploads to finish in ≤ 15 s end to end |
| WebSocket | — | unchanged (Task 14) |

> A call cut by the gateway answers `503 SERVICE_UNAVAILABLE` (`GatewayFallbackController`). Session exports/downloads (`/api/sessions/**`) have the same 15 s limit.

### 5.5 Media limits (server-enforced, mirrored client-side)

≤ 5 MB, PNG/JPEG/WebP only (GIF, SVG, HTML, … are rejected with `415 UNSUPPORTED_MEDIA_TYPE`), ≤ 4096 px per side. `ImageBinaryValidator` re-encodes **PNG→PNG** and **JPEG→JPEG** (strips EXIF) and passes **WebP through unchanged** (validated only), so `contentType` is `image/png`, `image/jpeg` or `image/webp`. Uploader fields on `IdeaAttachment` / `CanvasImage`: `uploadedById` (number, equals `UserDto.id`), `uploadedBySub`, `uploadedByName`. Per room: ≤ 3 attachments per idea, ≤ 15 canvas images. Canvas image geometry: world units, `x,y` = **top-left** (unlike ideas), `width/height` 60…1200, initial `x=380,y=160`, long side 240 keeping aspect ratio, `x ≤ 1000−w`, `y ≤ 500−h` while dragging. Delete allowed to room owner or uploader.

### 5.6 Billing / checkout on mobile (no backend change possible)

`returnOrigin` is validated against the backend's CORS allow-list (`http://<HOST_IP>:4200` is in the default list). Polar redirects the **browser** to `<origin>/billing?provider=polar&checkout_id={CHECKOUT_ID}` on success and `<origin>/billing?provider=polar&canceled=true` on cancel: both are **web URLs**, never a custom scheme, so the app is never reopened automatically. Therefore: send `returnOrigin = http://<HOST_IP>:4200`, open `checkoutUrl` in the system browser, **keep the `checkoutId` returned by `/checkout`** in a pending store (with its creation time), and call `/checkout/confirm` when the app resumes. The web app at `:4200` must be reachable from the phone (otherwise the browser shows an error page after payment; the payment itself is unaffected). If the user is signed in to the web app in that browser, the web page may confirm the checkout first; the app's confirm is idempotent (`alreadyProcessed`).

**`/checkout/confirm` outcomes** (`SubscriptionService.confirmCheckout` + `GlobalExceptionHandler`):

| Outcome | Meaning | Mobile behaviour |
|---|---|---|
| `200 ACTIVATED` | done (or `alreadyProcessed`) | clear pending, notice, token refresh, reload billing |
| `200 PENDING_CONFIRMATION {retryAfterMs: 1500}` | Polar status `confirmed`, still finalizing | retry up to the cap (web: 6 attempts), then keep pending + error with **Retry verification** |
| `409 PAYMENT_NOT_COMPLETED {polarStatus}` | any Polar status other than `succeeded` / `confirmed` (`open` while the user is still paying or left the browser, `expired`, `failed`, …) | `open` → keep pending, **neutral dismissible notice** ("Payment not completed yet…"), no error banner, no loop; any other status → clear pending + "Checkout was not completed. Your plan was not changed." |
| `403 CHECKOUT_OWNERSHIP_MISMATCH` | checkout belongs to another account | clear pending + error |
| `400 INVALID_RETURN_ORIGIN` / `UNKNOWN_POLAR_PRODUCT` / Polar client error | configuration problem | clear pending + generic error |
| `503` / `IOException` | Polar or network unavailable | keep pending, error with **Retry verification**, no automatic loop |

A pending id older than **30 minutes** is discarded on read (design choice; prevents verifying forever after an abandoned checkout). After a plan change the realm role in the JWT is stale: force a token refresh (`AuthService.refreshAccessToken(currentToken)`), then reload billing (AI usage is reloaded every time the AI sheet opens).

### 5.7 Presence (answers old Task 2 question)

`HEARTBEAT_EXPIRY = 60 s`, `LEAVE_GRACE = 10 s` (`PresenceService`). Heartbeat every 10 s stays valid; an owner who backgrounds the app for > 60 s marks the room offline.

---

## 6. Explicitly out of scope

- Admin console (`/admin/*`), including role-gated entry. Optional read-only Task 36 is described at the end of the plan but not scheduled.
- Print/PDF via browser print; replaced by Share of the exported `.md/.json/.csv`.
- Backdrop blur (not feasible without advanced APIs).
- Animated starfield/sparkles, hover effects.

---

## 7. Revision log

- **v2.1 (cross-check against the repomix source):** §1/§5.3 error codes are absent from `backend` `ResponseStatusException` bodies → refresh-room-first rule; §3 `AvatarBadges` ports `getInitialsBadge` (no member initials); §3 room top bar split into two rows, wordmark dropped in the room; §4.2 / §5.1 AI text limits and snapshot permissions; §5.4 media gateway limit is 15 s; §5.5 PNG→PNG, JPEG→JPEG, WebP unchanged, uploader id fields; §5.6 `PAYMENT_NOT_COMPLETED` and other confirm outcomes, pending TTL.
