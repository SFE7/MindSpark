# MindSpark API & WebSocket Contracts (V1 + V2)

> **Source of truth** for the `mobile-compose/` Android client. Every endpoint, DTO field, status code, error body, timeout, and WebSocket envelope below is verified against the monorepo source (`backend/`, `notification-service/`, `session-service/`, `subscription-service/`, `ai-service/`, `media-service/`, `api-gateway/`, `frontend/`) and real gateway `curl` captures.
>
> All REST calls go through the API Gateway (`:8080`) with `Authorization: Bearer <token>` (except `/api/health` and `/api/plans`). IDs are UUID strings unless noted (`Long` for user `id`, category `id`, `uploadedById`, `createdById`).

---

## 1. User (V1)

- `POST /api/users/sync` → `200 OK`
  - Response (`ApiModels.UserResponse`):
    ```json
    {"id": 2, "username": "ilyesbelkahia@gmail.com", "email": "ilyesbelkahia@gmail.com"}
    ```
- `GET /api/health` → `200 OK`

---

## 2. Rooms (V1)

- `GET /api/rooms` → `200 OK` (`List<RoomResponse>`)
- `GET /api/rooms/{id}` → `200 OK` (`RoomResponse`)
- `POST /api/rooms` `{ "name": "Sprint Retro" }` → `201 Created` (`RoomResponse`)
  - Over plan limit → `403 Forbidden` `ROOM_LIMIT_REACHED` (see §18 Error codes).
- `PUT /api/rooms/{id}` `{ "name": "Updated Name" }` → `200 OK` (`RoomResponse`)
- `POST /api/rooms/join` `{ "invitationCode": "LD65SS" }` → `200 OK` (`RoomResponse`)
  - Over participant limit → `403 Forbidden` `PARTICIPANT_LIMIT_REACHED` (see §18 Error codes).
- `POST /api/rooms/{id}/reopen` → `200 OK` (`RoomResponse`)
- `POST /api/rooms/{id}/close` → `200 OK` (`RoomResponse`)
- `POST /api/rooms/{id}/open` → `200 OK` (`RoomResponse`)
- `DELETE /api/rooms/{id}/leave` → `204 No Content`
- `DELETE /api/rooms/{id}/members/{memberId}` → `204 No Content` (owner only)
- `DELETE /api/rooms/{id}` → `204 No Content` (owner only)

`RoomResponse` (`ApiModels.RoomResponse`):
```json
{
  "id": "e3787cab-d1ae-4fd5-9f0a-d803cae5d4f3",
  "name": "new",
  "invitationCode": "LD65SS",
  "owner": {"id": 2, "username": "ilyesbelkahia@gmail.com", "email": null},
  "createdAt": "2026-11-23T03:58:09.121536Z",
  "members": [{"id": 2, "username": "ilyesbelkahia@gmail.com", "email": null}],
  "memberCount": 1,
  "member": true,
  "closed": true,
  "offline": false
}
```
- **Invitation code:** 6 characters (`RoomService.generateCode()`).

---

## 3. Presence (V1 + V2)

- `POST /api/rooms/{id}/presence` `{ "clientId": "<uuid>" }` (every 10 s while in room)
- `POST /api/rooms/{id}/presence/leave` `{ "clientId": "<uuid>" }`
- Constants (`PresenceService.java`):
  - `HEARTBEAT_EXPIRY = 60 s`
  - `LEAVE_GRACE = 10 s`
  - Owner "offline" = owner was seen, then heartbeat expired (> 60 s) or left (> 10 s).

---

## 4. Categories (V1)

- `GET /api/rooms/{id}/categories` → `200 OK` (`List<CategoryResponse>`)
- `POST /api/rooms/{id}/categories` `{ "title": "Tech" }` (max 40 chars) → `201 Created`
- `PUT /api/categories/{id}` `{ "title": "Updated" }` → `200 OK`
- `DELETE /api/categories/{id}` → `204 No Content`

`CategoryResponse`: `{"id": 1, "title": "Tech"}`

---

## 5. Ideas (V1)

- `GET /api/rooms/{id}/ideas?categoryId=&search=&sortBy=createdAt|voteCount` → `200 OK` (`List<IdeaResponse>`)
- `POST /api/rooms/{id}/ideas` `{ "text": "...", "title": "...", "description": "...", "x": 400.0, "y": 250.0, "color": "#...", "categoryId": 1 }` → `201 Created`
- `PUT /api/ideas/{id}` (same body; content edits require author, position-only update does not) → `200 OK`
- `DELETE /api/ideas/{id}` → `204 No Content`
- `POST /api/ideas/{id}/vote` → `200 OK`
- `DELETE /api/ideas/{id}/vote` → `200 OK`

Note: Card `(x, y)` is the card centre in world units (`CARD_WIDTH = 220`, `CARD_HEIGHT = 120` in V2).

---

## 6. Comments (V1)

- `GET /api/ideas/{id}/comments` → `200 OK` (`List<CommentResponse>`, nested `replies`)
- `POST /api/ideas/{id}/comments` `{ "content": "...", "text": "..." }` (max 2000 chars) → `201 Created`
- `POST /api/comments/{id}/replies` `{ "content": "...", "text": "..." }` → `201 Created`
- `PUT /api/comments/{id}` `{ "content": "...", "text": "..." }` → `200 OK`
- `DELETE /api/comments/{id}` → `204 No Content`

---

## 7. Drawings (V1)

- `GET /api/rooms/{id}/drawings` → `200 OK` (`List<DrawingResponse>`)
- `POST /api/rooms/{id}/drawings` `{ "id"?: "<uuid>", "kind": "pen|highlighter|rectangle|circle|triangle", "color": "#...", "width": 3.0, "opacity": 1.0, "payload": "<json-string>", "offsetX"?: 0.0, "offsetY"?: 0.0 }` → `201 Created`
- `PUT /api/rooms/{id}/drawings/{drawingId}` `{ "offsetX": 10.0, "offsetY": 20.0 }` → `200 OK`
- `DELETE /api/rooms/{id}/drawings/{drawingId}` → `204 No Content` (author or room owner)

---

## 8. WebSocket Envelopes (V1)

- Endpoint: `ws://<host>:8080/ws/rooms/{roomId}`
- **Client → Server:** `auth {token}`, `pong`, `cursor-move {x,y}`, `cursor-leave`, `card-move {id,x,y}`, `stroke-points {strokeId,color,width,opacity,points}`, `drawing-move {id,offsetX,offsetY}`, `object-unlock {objectType,id}`
- **Server → Client:** `auth.success`, `ping`, `presence {participants:[{userId,name}]}`, `cursor-move`, `cursor-leave`, `card-move`, `drawing-move`, `stroke-points`, `object-locked`, `object-unlocked`, `idea-created/updated/deleted`, `drawing-created/updated/deleted`, `comment-created/updated/deleted`, `category-created/updated/deleted`
- **Close codes:** `4400` bad room id, `4401` auth/token, `4403` forbidden, `4404` room not found, `4408` ping timeout.

---

## 9. Read-only Rules (V1 + V2)

- Room is read-only when `room.closed == true` or `room.offline == true` (when caller is not owner).
- V1 mutations in a closed/offline room return `403 Forbidden` with `NO_CODE`.
- V2 room-scoped mutations (`vote-pools`, `attachments`, `canvas-images`) in a closed room return `409 Conflict` with `NO_CODE` on `backend` (`RoomMediaService`, `VotePoolService`), or `409 ROOM_CLOSED` on `media-service` (`MediaController`). See §18 Error codes for the refresh-room-first rule.

---

## 10. Notifications (V2)

Source: `notification-service/src/routes/notificationRoutes.js`, `notificationRepository.js`, `kafkaConsumer.js`.

- `GET /api/notifications?limit=30&unreadOnly=false` → `200 OK`
  ```json
  { "items": [ NotificationItem ], "unreadCount": 2 }
  ```
- `GET /api/notifications/unread-count` → `200 OK`
  ```json
  { "unreadCount": 2 }
  ```
- `PATCH /api/notifications/{id}/read` → `200 OK` (`NotificationItem`) or `404` `{"error":"NOT_FOUND","message":"Notification not found"}`
- `PATCH /api/notifications/read-all` → `200 OK`
  ```json
  { "updatedCount": 2 }
  ```
- `DELETE /api/notifications/{id}` → `204 No Content` or `404` `{"error":"NOT_FOUND","message":"Notification not found"}`

`NotificationItem` fields:
`id`, `eventId`, `userId`, `eventType`, `title`, `message`, `actionUrl` (nullable), `metadata` (nullable JSON object), `isRead` (boolean), `createdAt` (ISO-8601 string).

Known `eventType` values:
- `ROOM_CLOSED` (`actionUrl`: `"/room/{roomId}"`)
- `VOTE_POOL_CLOSED` (`actionUrl`: `"/room/{roomId}"`)
- `SUBSCRIPTION_CHANGED` (`actionUrl`: `"/billing"`)
- `NOTIFICATION` (default fallback)

---

## 11. Sessions (V2)

Source: `session-service/src/main/java/com/mindspark/session/...`

- `GET /api/sessions/snapshots?roomId=&q=` → `200 OK` (`List<SnapshotSummaryResponse>`)
- `GET /api/sessions/snapshots/{id}` → `200 OK` (`SnapshotDetailResponse`)
- `POST /api/sessions/snapshots` `{ "roomId": "...", "title"?: "...", "notes"?: "...", "aiSummary"?: "..." }` → `201 Created` (`SnapshotDetailResponse`)
  - `title` max 200 chars, `notes` max 2000 chars, `aiSummary` max 15000 chars.
- `DELETE /api/sessions/snapshots/{id}` → `204 No Content`
- `GET /api/sessions/snapshots/{id}/export?format=md|json|csv` → `200 OK` (file bytes with `Content-Disposition`)
- `GET /api/sessions/rooms/{roomId}/export?format=md|json|csv` → `200 OK` (file bytes with `Content-Disposition`)

**Permissions (`SessionSnapshotService`):**
- **Save** (`createSnapshot`): `isAdmin || isOwner || isParticipant` (any room member or admin; else `403 FORBIDDEN`).
- **Delete** (`deleteSnapshot`): `isAdmin || savedByUserId == sub || ownerUserId == sub` (else `403 FORBIDDEN`).
- **Top-voted ideas (`session-detail.ts`):** top **5** ideas sorted descending by `voteCount`.

---

## 12. Plans & Billing (V2)

Source: `subscription-service/src/main/java/com/mindspark/subscription/...`, `RoomController.java`, `billing-page.ts`, `billing-page.html`.

- `GET /api/plans` → `200 OK` (`List<PlanResponse>`)
- `GET /api/subscriptions/me` → `200 OK` (`SubscriptionMeResponse`)
- `GET /api/rooms/usage` → `200 OK` `{"activeRoomsCount": 0}`
- `GET /api/billing/history` → `200 OK` (`List<BillingRecordResponse>`)
- `GET /api/subscriptions/payment-config` → `200 OK` (`PaymentConfigResponse`: `{"mode": "POLAR_SANDBOX"|"SIMULATED", "provider": "POLAR"|"SIMULATED", "availablePlans": [...]}`)
- `POST /api/subscriptions/checkout` `{ "planCode": "PRO", "returnOrigin": "http://<HOST_IP>:4200" }` → `200 OK` (`CheckoutResponse`)
- `POST /api/subscriptions/checkout/confirm` `{ "checkoutId": "..." }` →
  - `200 OK` when `status == "ACTIVATED"` (`alreadyProcessed` true/false)
  - **`202 Accepted`** when `status == "PENDING_CONFIRMATION"` (`retryAfterMs: 1500`)
  - `409 Conflict` `PAYMENT_NOT_COMPLETED` with `{"error":"PAYMENT_NOT_COMPLETED","message":"...","polarStatus":"open|expired|failed|..."}`
  - `403 Forbidden` `CHECKOUT_OWNERSHIP_MISMATCH`
  - `400 Bad Request` `INVALID_RETURN_ORIGIN` / `UNKNOWN_POLAR_PRODUCT` / `PAYMENT_PROVIDER_ERROR`
  - `503 Service Unavailable` `PAYMENT_PROVIDER_UNAVAILABLE`
- `POST /api/subscriptions/subscribe` `{ "planCode": "...", "paymentMethodLabel"?: "..." }` → `200 OK` (`SubscriptionMeResponse`)
- `POST /api/subscriptions/upgrade` `{ "targetPlanCode": "...", "paymentMethodLabel"?: "..." }` → `200 OK` (`SubscriptionMeResponse`)
- `POST /api/subscriptions/cancel` → `200 OK` (`SubscriptionMeResponse`)

**Verification & formatting (`billing-page.ts`, `billing-page.html`):**
- `verifyCheckout`: max **6 attempts**, retry delay `res.retryAfterMs || 1500` ms (**1500 ms** default).
- Price formatting: plan cards show `$` + `(priceCents / 100)` as integer (`number:'1.0-0'`) + `/ month`; checkout summary shows `USD` currency (`(priceCents / 100) | currency:'USD'`) + `/ month`.

---

## 13. AI (V2)

Source: `ai-service/src/main/java/com/mindspark/ai/...`, `ai-drawer.ts`, `ai.service.ts`.

- `GET /api/ai/me` → `200 OK` `{"userId": "...", "tier": "FREE"|"PREMIUM"}`
- `GET /api/ai/usage` → `200 OK` `{"tier": "FREE"|"PREMIUM", "dailyLimit": 5, "usedToday": 0, "remainingToday": 5, "resetsAtUtc": "..."}`
- `POST /api/ai/ideas/generate` `{ "topic": "...", "context"?: "...", "count"?: 5 }` → `200 OK` `AiResponse<GenerateIdeasResult>`
- `POST /api/ai/ideas/improve` `{ "idea": {"id"?: "...", "text": "..."}, "mode": "improve"|"expand" }` → `200 OK` `AiResponse<ImproveIdeaResult>`
- `POST /api/ai/ideas/group` `{ "ideas": [{"id": "...", "text": "..."}] }` → `200 OK` `AiResponse<GroupIdeasResult>`
- `POST /api/ai/ideas/action-plan` `{ "goal"?: "...", "ideas": [{"id": "...", "text": "..."}] }` → `200 OK` `AiResponse<ActionPlanResult>`
- `POST /api/ai/ideas/risks` `{ "idea": {"id"?: "...", "text": "..."}, "context"?: "..." }` → `200 OK` `AiResponse<FindRisksResult>`
- `POST /api/ai/ideas/compare` `{ "ideas": [{"id": "...", "text": "..."}] }` → `200 OK` `AiResponse<CompareIdeasResult>`
- `POST /api/ai/sessions/summarize` `{ "sessionTitle"?: "...", "ideas": [{"id": "...", "text": "...", "votes"?: 3, "category"?: "..."}] }` → `200 OK` `AiResponse<SummarizeSessionResult>`

**Web drawer behaviour (`ai-drawer.ts`):**
- `action-plan` sends a 1-element `ideas` array for `currentIdea`.
- `risks` sends single `idea` for `currentIdea`.
- `compare` sends user-selected 2..4 ideas.
- `ai-drawer.ts` `ideaText()` does **not** truncate to `maxIdeaChars` (`AiCapsProperties.maxIdeaChars = 300` on backend).
- Errors (`GlobalExceptionHandler.java`): `{"error": "DAILY_LIMIT_REACHED"|"PROVIDER_BUSY"|"AI_UNAVAILABLE"|"BAD_MODEL_OUTPUT"|"VALIDATION_ERROR", "message": "...", "retryAfterSeconds"?: 60}`.

---

## 14. Media (V2)

Source: `media-service/src/main/java/com/mindspark/media/...`

- `POST /api/media/rooms/{roomId}` (multipart field **`file`**) → `201 Created` `MediaUploadResponse`:
  `{"mediaId", "roomId", "url", "contentType", "width", "height", "sizeBytes"}`
- `GET /api/media/rooms/{roomId}/{mediaId}` → `200 OK` (image bytes; requires `Authorization: Bearer`)
- `DELETE /api/media/rooms/{roomId}/{mediaId}` → `204 No Content` (room owner, uploader, or admin)

**Limits & validation (`ImageBinaryValidator.java`):**
- Max file size: **5 MB** (`5 * 1024 * 1024` bytes) → `413 FILE_TOO_LARGE`
- Max dimension: **4096 px** per side → `400 IMAGE_DIMENSIONS_EXCEEDED`
- Formats: PNG (re-encoded PNG), JPEG (re-encoded JPEG, strips EXIF), WebP (passed through unchanged). GIF, SVG, HTML, PDF, etc. → `415 UNSUPPORTED_MEDIA_TYPE`. Empty → `400 EMPTY_FILE`. Corrupt → `400 INVALID_IMAGE`.
- **Gateway timeout:** Route `response-timeout` is 20 s (`application.yml:182`), **but** `GatewayResilienceConfig.java:20` sets **15 s** for all non-AI circuit breakers (`mediaServiceCB` = 15 s).

---

## 15. Room Media (V2)

Source: `backend/src/main/java/com/sme/maintenance/media/...`

- `GET /api/rooms/{roomId}/attachments` → `200 OK` `RoomMediaBundleDto` (`{"ideaAttachmentsByIdeaId": {...}, "canvasImages": [...]}`)
- `POST /api/rooms/{roomId}/ideas/{ideaId}/attachments` `{ "mediaId", "contentType", "width", "height" }` → `201 Created` (`IdeaAttachmentDto`)
- `DELETE /api/rooms/{roomId}/ideas/{ideaId}/attachments/{attachmentId}` → `204 No Content` (uploader, idea author, or room owner)
- `POST /api/rooms/{roomId}/canvas-images` `{ "mediaId", "contentType", "x", "y", "width", "height", "naturalWidth", "naturalHeight", "zIndex"? }` → `201 Created` (`CanvasImageDto`)
- `PATCH /api/rooms/{roomId}/canvas-images/{imageId}` `{ "x", "y", "width", "height", "zIndex"? }` → `200 OK` (`CanvasImageDto`)
- `DELETE /api/rooms/{roomId}/canvas-images/{imageId}` → `204 No Content` (uploader or room owner)

**Limits & uploader fields:**
- Max **3** attachments per idea (`IDEA_ATTACHMENT_LIMIT_REACHED`, 409 `NO_CODE`).
- Max **15** canvas images per room (`CANVAS_IMAGE_LIMIT_REACHED`, 409 `NO_CODE`).
- Uploader fields on both `IdeaAttachmentDto` and `CanvasImageDto`: `uploadedById` (`Long`, equals `UserResponse.id`), `uploadedBySub` (`String`), `uploadedByName` (`String`).

---

## 16. Vote Pools (V2)

Source: `backend/src/main/java/com/sme/maintenance/votepool/...`

- `GET /api/rooms/{roomId}/vote-pools/active?includeLatestClosed=true` → `200 OK` (`VotePoolResponse`) or **`204 No Content`** when none.
- `POST /api/rooms/{roomId}/vote-pools` `{ "title": "...", "votesPerParticipant"?: 3, "allowMultipleVotesPerIdea"?: true }` → `201 Created` (`VotePoolResponse`, owner only).
- `POST /api/rooms/{roomId}/vote-pools/{poolId}/votes` `{ "ideaId": "..." }` → `200 OK` (`VotePoolResponse`)
- `DELETE /api/rooms/{roomId}/vote-pools/{poolId}/votes/{ideaId}` → `200 OK` (`VotePoolResponse`)
- `POST /api/rooms/{roomId}/vote-pools/{poolId}/close` → `200 OK` (`VotePoolResponse`, owner only)

`VotePoolResponse` includes `myVotesUsed`, `myVotesRemaining`, `myVotesByIdeaId`, and `tallies: [{ideaId, ideaTitle, poolVotes}]` sorted descending by `poolVotes`.

---

## 17. WebSocket Envelopes V2

Source: `RoomMediaService.java`, `VotePoolService.java`, `realtime.service.ts`.

- `VOTE_POOL_UPDATED` (also `vote-pool-updated`): `{ "type", "poolId", "status", "title", "votesPerParticipant", "allowMultipleVotesPerIdea", "tallies": [{"ideaId","ideaTitle","poolVotes"}] }` (no per-user fields → refetch `/vote-pools/active`).
- `IDEA_ATTACHMENT_ADDED` (also `idea-attachment-added`): `{ "type", "attachment": IdeaAttachmentDto }`
- `IDEA_ATTACHMENT_REMOVED` (also `idea-attachment-removed`): `{ "type", "roomId", "ideaId", "attachmentId" }`
- `CANVAS_IMAGE_ADDED` (also `canvas-image-added`): `{ "type", "image": CanvasImageDto }`
- `CANVAS_IMAGE_UPDATED` (also `canvas-image-updated`): `{ "type", "image": CanvasImageDto }`
- `CANVAS_IMAGE_DELETED` (also `canvas-image-deleted`): `{ "type", "roomId", "imageId" }`

---

## 18. Error Codes & Captured Bodies (V2)

| Origin | Status | Code location | Notes |
|---|---|---|---|
| `backend` `SubscriptionExceptionHandler` | `403` / `503` | JSON `error` (`ROOM_LIMIT_REACHED`, `PARTICIPANT_LIMIT_REACHED`, `SUBSCRIPTION_SERVICE_UNAVAILABLE`) | Includes `message`, `limit`, `current`, `upgradeRequired` (room limit) |
| `backend` `VotePoolController` | `409` | JSON `error`: `VOTE_BUDGET_EXCEEDED` | Includes `remaining`, `limit` |
| `backend` `ResponseStatusException` (`VotePoolService`, `RoomMediaService`, `IdeaService`, …) | `409` / `403` / `404` / `400` | **`NO_CODE`** (Spring default status-only body: `{"timestamp":...,"status":409,"error":"Conflict","path":...}`) | Verified by `curl`: `ROOM_CLOSED` is **not** in the JSON body; `apiErrorCode` returns `null` → refresh room first |
| `media-service` `GlobalExceptionHandler` | `409`/`413`/`415`/`400`/`403` | JSON `error` & `message` (`ROOM_CLOSED`, `FILE_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE`, `INVALID_IMAGE`, `IMAGE_DIMENSIONS_EXCEEDED`, `EMPTY_FILE`) | Verified by `curl` on closed room: `409` `{"error":"ROOM_CLOSED","message":"ROOM_CLOSED"}` |
| `ai-service` `GlobalExceptionHandler` | `429`/`503`/`502`/`400` | JSON `error` (`DAILY_LIMIT_REACHED`, `PROVIDER_BUSY`, `AI_UNAVAILABLE`, `BAD_MODEL_OUTPUT`, `VALIDATION_ERROR`) | `PROVIDER_BUSY` includes `retryAfterSeconds` |
| `subscription-service` `GlobalExceptionHandler` | `409`/`403`/`400`/`503` | JSON `error` (`PAYMENT_NOT_COMPLETED`, `CHECKOUT_OWNERSHIP_MISMATCH`, `INVALID_RETURN_ORIGIN`, `UNKNOWN_POLAR_PRODUCT`, `PAYMENT_PROVIDER_UNAVAILABLE`) | `PAYMENT_NOT_COMPLETED` includes `polarStatus` |
| `api-gateway` `GatewayFallbackController` | `503` | JSON `error`: `SERVICE_UNAVAILABLE` | `{"error":"SERVICE_UNAVAILABLE","service":"<name>","fallback":true,"message":"Service is temporarily unavailable. Please retry shortly."}` |

**Real `curl` captures through gateway (`:8080`, room `e3787cab-d1ae-4fd5-9f0a-d803cae5d4f3` closed):**
- `POST /api/rooms/{r}/vote-pools` → `409` `NO_CODE`: `{"timestamp":"2026-11-29T15:57:32.658Z","status":409,"error":"Conflict","path":"/api/rooms/e3787cab-d1ae-4fd5-9f0a-d803cae5d4f3/vote-pools"}`
- `POST /api/rooms/{r}/vote-pools/{p}/votes` → `409` `NO_CODE`: `{"timestamp":"2026-11-29T15:57:32.686Z","status":409,"error":"Conflict","path":"/api/rooms/e3787cab-d1ae-4fd5-9f0a-d803cae5d4f3/vote-pools/00000000-0000-0000-0000-000000000000/votes"}`
- `POST /api/rooms/{r}/ideas/{i}/attachments` → `409` `NO_CODE`: `{"timestamp":"2026-11-29T15:57:32.711Z","status":409,"error":"Conflict","path":"/api/rooms/e3787cab-d1ae-4fd5-9f0a-d803cae5d4f3/ideas/00000000-0000-0000-0000-000000000000/attachments"}`
- `POST /api/rooms/{r}/canvas-images` → `409` `NO_CODE`: `{"timestamp":"2026-11-29T15:57:32.738Z","status":409,"error":"Conflict","path":"/api/rooms/e3787cab-d1ae-4fd5-9f0a-d803cae5d4f3/canvas-images"}`
- `POST /api/media/rooms/{r}` → `409` `ROOM_CLOSED`: `{"error":"ROOM_CLOSED","message":"ROOM_CLOSED"}`
