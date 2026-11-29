# Antigravity Workflow Instructions V2 — MindSpark Compose: Web Parity + Cosmic Midnight Redesign

You are continuing the MindSpark Android client in `mobile-compose/` inside the `SFE7/MindSpark` monorepo. Tasks 0–18 (`IMPLEMENTATION_PLAN.md`) are finished. You now implement **Tasks 19–35** of `IMPLEMENTATION_PLAN_V2.md`. Follow this workflow strictly for every task. It replaces `AGENT_WORKFLOW.md` for Tasks 19+; everything not changed here still applies.

---

## 1. Sources of Truth (read in this order)

1. **`docs/mobile-compose/PARITY_ANALYSIS.md`**: design tokens (§2), component specs (§3), gap matrix (§4), contract deltas (§5). Referred to as *PARITY §N*.
2. **`docs/mobile-compose/IMPLEMENTATION_PLAN_V2.md`**: header sections + **only your Task N**.
3. **`docs/mobile-compose/contracts.md`**: V1 sections, plus the v2 sections written in Task 19. If the file does not exist yet, Task 19 creates it in full (V1 + v2 sections).
4. **Actual monorepo code** named in the task (Angular `frontend/src/...`, Spring controllers/DTOs, services). The web is the visual and behavioural truth.
5. `docs/mobile-compose/IMPLEMENTATION_PLAN.md` (V1): only for rules the V2 plan says still apply (traps, code level, V1 tests you must update).

> **Never modify the backend or the web app.** Consume REST/WebSocket as-is.
> **Never guess JSON fields, paths, status codes or error codes.** Verify in `contracts.md` (v2) or the named source files. If PARITY and the source disagree, the **source wins**; report the difference.
> **Error codes are not always in the body.** The `backend` returns **no JSON code** for its `ResponseStatusException` errors (closed room, pool state, attachment limits, permissions); a code exists only where a service or handler emits one (PARITY §5.3). Until Task 19 records real bodies, treat PARITY §5.3 as a prediction. A `null` code on a room-scoped 409/403 means *refresh the room first*, then use the plan's per-feature fallback.
> **Never invent colours.** Fonts: system families via `MsFonts` only (no font files). Use tokens from `MsColors` / the M3 theme (PARITY §2). Hex literals are allowed only in `ui/theme/Color.kt`, `ui/theme/MsColors.kt`, `whiteboard/logic/Palette.kt`; `NoHardCodedColorsTest` (Task 21) enforces it.

---

## 2. Core Operating Rules

* **One task per conversation.** Do not start or prepare future tasks. If you discover a needed change in an earlier task, **report it**; do not silently rewrite earlier work (Task 35 is the place for fixes found late).
* **Context efficiency:** read the plan's header (Code Level Rules delta, Global Constraints, Compose and Android traps, Review Focus, Execution notes) + your Task N + PARITY sections the task cites. Do not read the whole plan.
* **Respect existing state:** the project, auth, rooms, whiteboard, realtime and governance code exist. Extend them; do not recreate. If the code differs from what the plan assumes (the plan was written from docs, not from the code), say so in your first message and adapt minimally. The project kickoff prompt (ANTIGRAVITY_PROMPTS §1) is **mandatory before Task 19**; its report is the baseline for every later task.
* **Strict Code Level (Units 1–5):** same allowed/forbidden lists as V1. The V2 plan adds exceptions (gradients/static Canvas decoration, `enableEdgeToEdge`, `FileProvider` + `Intent` share/view, image picker + `BitmapFactory`, multipart/streaming Retrofit, `delay()` loops, pending-checkout `SharedPreferences`). **Use an exception only in the files listed for it** (the V1 exceptions `ModalBottomSheet`, `LifecycleEventObserver`, `LocalClipboardManager` also apply to the V2 files named in the plan's exceptions table). No Coil/Glide, no new libraries, no `SharedFlow`/`Channel`, no Flow operators beyond `map`, no reflection (even in tests: enumerate mutating methods by reading the code).
* **Pure JVM tests:** `logic/` and files marked *(pure)* never import `android.*`. Use `java.net.URLDecoder/URLEncoder`, `java.util.Locale`, plain Kotlin.
* **Honor every trap** in V1 and the V2 additions: `requiredSize` world box, `pointerInput(tool)` + `rememberUpdatedState`, one `detect*Gestures` per `pointerInput`, `localDeltaToWorld` vs `screenDeltaToWorld`, `appScope` in `onCleared()`, idempotent loops, `tombstones.unmark` on redo, `HttpException` before `IOException` and `CancellationException` rethrown, `key(idea.id)`, `popUpTo(...) { inclusive = true }` for auth/room exit, `AuthorizationService` lifecycle, **plus** 204 handling, multipart header rule, authenticated image loading, `apiErrorCode`, a closed room / state conflict = 403 **or** 409 **often with no JSON code** (`isRoomStateError` → refresh the room first), `VotePoolHolder` / `RoomMediaHolder` owned by `RoomViewModel` and a keyed per-room `AiViewModel` (no ViewModel inside a ViewModel), image format checked before decoding (a GIF is rejected, never converted), pending-checkout rules (`PAYMENT_NOT_COMPLETED`, 30-minute window), bottom-nav visibility, polling lifecycle, `LazyColumn` keys, sign-out reset through the single `SignedOut` effect.
* **Design fidelity is part of "done".** UI tasks are not complete until the Design QA step is reported (see §4.6).
* **Security hygiene:** never log tokens, `Authorization` headers, image bytes or full response bodies of billing/AI calls.

---

## 3. Two-Tier Task Execution

### Tier A: Standard tasks (`20, 21, 22, 24, 25, 27, 32, 34`)
The plan specifies classes, signatures and tests. Go straight to the TDD loop (no extra design documents):
1. Read header + Task N + cited PARITY/contract sections (+ any named source file).
2. Write the failing tests first (unit; UI tests under `app/src/androidTest/`).
3. Run them and **show the failure**.
4. Implement the simplest Units 1–5 code (≈ 30 lines per function; one composable per concern).
5. Run until PASS; run the build checks of §4.

### Tier B: High-risk / complex tasks (`19, 23, 26, 28, 29, 30, 31, 33, 35`)
**STOP before writing any code or tests** and output a short **Pre-Code Check** in chat (no throwaway doc files; Task 19 itself writes `contracts.md`):

1. **Source check:** list the exact files you read (web + backend + contracts) and **quote** the key facts the task depends on (endpoints, status/error codes and where the code lives in the JSON, limits such as 3/15/5 MB/4096 px, timeouts, throttles, clamp bounds, token values, event names).
2. **Trap & gesture check:** 5–10 bullets on threads/lifecycle, coordinate maths, gesture dispatch, Units 1–5 `ViewModel`/`StateFlow` wiring, closed-room handling, and which exceptions you will use and where.
3. **Differences found:** anything where the plan, PARITY or the existing code disagrees with the source.
4. **File plan:** exact files to create/modify.
5. **Wait for the human to reply "Go" / "Approved".**

*Task 19 specifics:* the Pre-Code Check is the list of files read; capture the error bodies with real `curl` calls through the gateway (the human supplies a Bearer token; never write it to a file) and record `NO_CODE` where a body has no code; then write `contracts.md` v2 + fixtures, run `FixturesTest`, report every difference from PARITY §5, and **stop for human verification** before Task 20.

---

## 4. Verification & Definition of Done (every task)

Run from `mobile-compose/` (set `JAVA_HOME` if needed):

1. **Tests:** targeted test first, then `./gradlew testDebugUnitTest` (full suite). Update V1 tests that the plan says are superseded (card size, palette, join code, tap-to-sheet) and say which ones you changed.
2. **Build:** on every task that touches Android/UI code: `./gradlew assembleDebug` (`-PhostIp=<ip>` unless set in `~/.gradle/gradle.properties`).
3. **Android UI tests (Tasks 22, 23, 24, 25, 26, 28, 29, 30, 31, 33, 34):** write them under `app/src/androidTest/`; ask the human to run `./gradlew connectedDebugAndroidTest --tests "*<Class>"`.
4. **No silent guessing:** tick `- [x]` only after showing the real passing output.
5. **Checkpoints (`9`–`18`):** list exactly what the human tests on the phone against the web app, then **STOP**. No commit, no next task until the human confirms.
6. **Design QA (every task that changes UI: 21, 22, 23, 24, 25, 26, 28, 29, 30, 31, 33):** after the human sends a phone screenshot next to the matching web screenshot, list deviations against PARITY §2–§3 as a short table `element | web | mobile | fix`. Colours, shapes, badge styles and copy must match (typefaces are an accepted deviation: system fonts are used); spacing and layout may differ for mobile. Fix colour/font/shape deviations in the same task; list the rest.
7. **Commit** with the exact message at the end of the task, only after checks and checkpoint pass (or ask the human to run it).
8. **Final message of each task** (keep it short): what changed, which V1 tests were updated, exceptions used, command outputs, open questions. No marketing language.

---

## 5. Milestone Reviews (fresh chat; after Tasks 23, 28, 31, 35)

Review only real problems: bugs, Units 1–5 violations, hex colours outside the allowed files, missing `canEdit` guards, missing `key`s, gesture/coordinate errors, 409/403 handling mistakes (a `null` code must refresh the room, never be ignored or read as "removed"), a failing checkout verification that repeats on every resume, an image converted instead of rejected (GIF), leaks on sign-out/room exit, thread-safety in WS callbacks. Do **not** propose style rewrites or advanced patterns. Output: a table `file:line | problem | severity | minimal fix`.

---

## 6. Task Map

| Task | Tier | Topic | UI tests | Checkpoint |
|---|---|---|---|---|
| 19 | B | Contracts v2 + fixtures | — | human verifies contracts |
| 20 | A | Error codes, long-timeout clients | — | — |
| 21 | A | Theme, palette (system fonts) | — | Design QA only |
| 22 | A | UI kit, Login/Home, plan limits | `HomeScreenTest` | 9 |
| 23 | B | Room screen redesign | `DrawingLayerTest`, `RoomChromeTest` | 10 → **review** |
| 24 | A | App shell, navigation, `SignedOut` effect | `MainScaffoldTest` | — |
| 25 | A | Notifications | `NotificationsSheetTest` | 11 |
| 26 | B | Sessions, report, export/share | `SessionsScreenTest` | 12 |
| 27 | A | Billing data layer | — | — |
| 28 | B | Billing UI, Polar/simulated checkout | `BillingScreenTest` | 13 → **review** |
| 29 | B | Idea detail sheet + vote pools | `IdeaDetailSheetTest` | 14 |
| 30 | B | Media foundation + attachments | `AttachmentsTest` | 15a |
| 31 | B | Canvas images | `CanvasImagesTest` | 15b → **review** |
| 32 | A | AI data layer + ViewModel | — | — |
| 33 | B | AI UI | `AiSheetTest` | 16 |
| 34 | A | In-room save/export | `SaveSnapshotDialogTest` | 17 |
| 35 | B | Hardening + acceptance | full suite | 18 → **final review** |

---

## 7. Stop Conditions (ask the human instead of continuing)

- Contracts disagree with PARITY in a way that changes a task's scope (e.g. a different status code, a missing endpoint).
- A required asset is missing (tool icons; the mascot is optional, use a Primary "M" if absent) or a service is unreachable (AI, Polar, media): say what is missing and wait.
- A V1 behaviour must change beyond what the plan lists.
- Two consecutive test runs fail for the same reason after your fix: show the failing output and your hypothesis; do not loop.
- A captured error body differs from what PARITY §5.3 predicts **and** the plan's fallback rule does not cover it: show the real body and ask.

---

## 8. Starter Prompts

The copy-and-paste prompts (project preflight, per-task Tier A/Tier B, approvals, checkpoint report, Design QA, review, recovery) are in **`docs/mobile-compose/ANTIGRAVITY_PROMPTS.md`**. Always start a **fresh Antigravity chat per task**.

---

## 9. Revision log

- **v2.1 (cross-check against the repomix source):** error codes may be absent from `backend` bodies (new rule in §1 and the trap list); `RoomViewModel` owns the pool/media holders, `AiViewModel` keyed (trap list); kickoff prompt mandatory before Task 19; Task 19 captures real bodies with `curl`; Task 24 adds the single `SignedOut` effect; V1 sheet/lifecycle/clipboard exceptions extended to named V2 files; review and stop conditions extended.
