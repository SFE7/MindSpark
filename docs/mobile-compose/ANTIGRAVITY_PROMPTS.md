# Antigravity Prompts: MindSpark Compose V2

Copy-and-paste prompts for implementing `IMPLEMENTATION_PLAN_V2.md` (Tasks 19–35). **Start a fresh Antigravity chat for every task.** Replace `<N>` with the task number and `<ip>` with your LAN IP. Paths assume the four V2 docs are in `docs/mobile-compose/`.

---

## 0. Human preflight (once, before Task 19)

1. Copy these into the repo and commit: `docs/mobile-compose/{PARITY_ANALYSIS.md, IMPLEMENTATION_PLAN_V2.md, AGENT_WORKFLOW_V2.md, ANTIGRAVITY_PROMPTS.md}`. Keep the V1 `IMPLEMENTATION_PLAN.md`, `AGENT_WORKFLOW.md`, `contracts.md`.
2. Create a branch: `git checkout -b feature/compose-parity-v2`.
3. Whole stack running: `docker compose up --build -d`, and check `http://<ip>:8080/api/health` → 200. For features you will test, make sure these services are up: notification, session, media, subscription, ai (the AI service needs its provider key; billing "Polar" mode needs the sandbox keys, otherwise SIMULATED mode is used).
4. Confirm `CORS_ALLOWED_ORIGINS` contains `http://<ip>:4200` (default `.env.example` does). Needed for Task 28. The web app must also be reachable from the phone's browser at `http://<ip>:4200` (Polar sends the browser there after payment).
5. **Fonts: nothing to do.** Custom fonts are skipped; the app uses system fonts. (Optional: copy the web mascot, found with `find frontend -name "mindspark-mascot.png"`, to `mobile-compose/app/src/main/res/drawable/mindspark_mascot.png`; without it the agent uses a "M" mark.)
6. Have a **second account** (web) and the web app open in a browser for checkpoints; a FREE-plan account is needed to hit the room limit (3 active rooms).
7. Keep `hostIp=<ip>` in `~/.gradle/gradle.properties` so builds do not need `-PhostIp`.
8. For Task 19: have a Bearer token ready for `curl` (copy the `Authorization` header from browser DevTools → Network on the web app; it expires within minutes, so refresh it when the agent asks) and a **closed** room you own with at least one idea, so the real error bodies can be captured. Never paste the token into a doc or fixture.

---

## 1. Project kickoff prompt (**mandatory before Task 19**, no code)

```text
Read docs/mobile-compose/AGENT_WORKFLOW_V2.md, docs/mobile-compose/PARITY_ANALYSIS.md and the header sections (Code Level Rules delta, Global Constraints, Compose and Android traps, Review Focus, Execution notes) of docs/mobile-compose/IMPLEMENTATION_PLAN_V2.md.

Do NOT write code. Then inspect mobile-compose/app/src/main/java/com/mindspark/compose/ and report in under 55 lines:
1. Which V1 tasks (0-18) are actually present in the code, and any that look missing or different from IMPLEMENTATION_PLAN.md.
2. The current values of CARD_WIDTH/CARD_HEIGHT, the palette, the join-code max length, and how a card tap is handled.
3. Whether ./gradlew testDebugUnitTest currently passes (run it and show the summary line).
4. Whether docs/mobile-compose/contracts.md and app/src/test/resources/fixtures/ exist (list what is there).
5. Anything in PARITY_ANALYSIS.md or the V2 plan that conflicts with the existing code.
6. Whether AuthViewModel maps sessionExpired to SignedOut, how RoomViewModel is created and keyed, what UserDto contains (is there a Keycloak sub?), and what the room top bar currently shows.
```

---

## 2. Tier A task prompt (`20, 21, 22, 24, 25, 27, 32, 34`)

```text
Read docs/mobile-compose/AGENT_WORKFLOW_V2.md, docs/mobile-compose/PARITY_ANALYSIS.md (only the sections cited by the task), docs/mobile-compose/contracts.md, and from docs/mobile-compose/IMPLEMENTATION_PLAN_V2.md read the header sections (Code Level Rules delta, Global Constraints, Compose and Android traps, Review Focus, Execution notes) plus Task <N> only.

Implement Task <N> strictly following Tier A:
- Write the failing tests first and show the FAIL output.
- Implement the simplest Units 1-5 code; use exceptions only in the files the plan lists.
- Use theme/MsColors tokens only; no hard-coded hex outside the three allowed files.
- Update any V1 tests the task supersedes and tell me which.
- Run ./gradlew testDebugUnitTest (targeted, then full) and ./gradlew assembleDebug and show the output.
If the task has a Checkpoint, list exactly what I should test on my phone against the web app and STOP. Do not commit before I confirm.
```

---

## 3. Tier B task prompt (`19, 23, 26, 28, 29, 30, 31, 33, 35`): step 1, Pre-Code Check only

```text
Read docs/mobile-compose/AGENT_WORKFLOW_V2.md, docs/mobile-compose/PARITY_ANALYSIS.md (only the sections cited by the task), docs/mobile-compose/contracts.md, and from docs/mobile-compose/IMPLEMENTATION_PLAN_V2.md read the header sections plus Task <N> only.

We are starting Task <N>. Follow Tier B: read the relevant web, backend and contract files first, then output ONLY your short Pre-Code Check:
1. Source check: files read + quoted key facts (endpoints, status/error codes and whether the code is in JSON "error", in "message" or absent (NO_CODE), limits, timeouts, event names).
2. Trap & gesture check: 5-10 bullets, including which exceptions you will use and where.
3. Differences found between the plan/PARITY/existing code and the source.
4. File plan: exact files to create or modify.
Do not write tests or code. Wait for my "Go".
```

### 3b. After you approve (same chat)

```text
Go. Proceed with Task <N> using TDD: write the failing tests first and show the FAIL output, implement, then run the targeted tests, the full ./gradlew testDebugUnitTest and ./gradlew assembleDebug and show the output. Add the Compose UI tests under app/src/androidTest/ and tell me the exact connectedDebugAndroidTest command to run. At a Checkpoint, list what I must test on the phone and STOP.
```

### 3c. Approve with corrections (same chat)

```text
Approved with changes: <your changes>. Update your file plan accordingly, then proceed with Task <N> following step 3b.
```

---

## 4. Task 19 prompt (contracts v2, special Tier B)

```text
Read docs/mobile-compose/AGENT_WORKFLOW_V2.md, docs/mobile-compose/PARITY_ANALYSIS.md (all of section 5), docs/mobile-compose/contracts.md and from docs/mobile-compose/IMPLEMENTATION_PLAN_V2.md the header sections plus Task 19 only.

This is Task 19. If docs/mobile-compose/contracts.md or the V1 fixtures in app/src/test/resources/fixtures/ do not exist, create them first (V1 sections and fixtures as described in Task 19 of the plan), then continue. First output the list of every source file you read (the plan's Step 3 lists them) and your answers to checks (a) to (m) with quoted evidence. For (a), capture the real error bodies with curl through the gateway (I will give you a Bearer token and a closed room; record NO_CODE where a body has no code; do not write the token anywhere). Then, without waiting, append the v2 sections to docs/mobile-compose/contracts.md, create the fixtures in app/src/test/resources/fixtures/v2/ using real JSON (copy from backend tests or DTO definitions; never invent fields; the error fixtures must be the real captured bodies), update FixturesTest, and show the FAIL then PASS output of ./gradlew testDebugUnitTest --tests "*FixturesTest".
Finish with a table of every difference between PARITY_ANALYSIS.md section 5 and what the source code actually does, then STOP for my verification. Do not start Task 20.
```

---

## 5. Task-specific lines to append to the prompts above

Append the line for your task to prompt 2 or 3 (they add context the plan only implies).

| Task | Append this line |
|---|---|
| 20 | `Remember: apiErrorCode must read both JSON "error" and "message" and accept only UPPER_SNAKE codes; ApiErrorBody also carries polarStatus. The backend returns NO code for its ResponseStatusException errors, so isRoomStateError (renamed from isRoomLockedError) is true for 409/403 with a null code or ROOM_CLOSED: add a test with Spring's default status-only body from error_backend_409_no_code.json and show both shapes from the Task 19 fixtures.` |
| 21 | `Fonts are skipped by decision: use system fonts only through an MsFonts object (Display/Body/Mono); do not add or download font files and do not write a FontFilesTest. The mascot is optional (use a Primary "M" mark if it is missing). Include NoHardCodedColorsTest and migrate every old light-theme colour it finds.` |
| 22 | `Supersedes V1: no FAB, join code length from Task 19 (6), plan-limit alert and participant-limit message. avatarBadges ports getInitialsBadge (owner initials or room-name fallback, then +N; no member initials). Delete CreateRoomDialog/JoinRoomDialog and update HomeScreenTest.` |
| 23 | `View each tool PNG before deciding about tinting and report the result. CARD_WIDTH/HEIGHT become 220/120: list every V1 test and UI assertion you updated. The room top bar is two rows (back, room name, AI, participants, overflow + a RoomStatusStrip with CodePill, connection pill, StatusBadge), no wordmark; prove it at 360 dp with a 40-character name. Do not change gesture or realtime logic.` |
| 24 | `No Admin entry anywhere. Bottom bar only on Home, Sessions, Billing. Add the single SignedOut effect in MindSparkApp (runs cleanup hooks once when AuthUiState becomes SignedOut, for log-out and session expiry); later tasks add their reset calls to it.` |
| 25 | `Polling must be idempotent and lifecycle-bound (ON_START/ON_STOP) and stop on sign-out; show the virtual-time test and the test that the SignedOut effect calls reset() once.` |
| 26 | `Print/PDF is replaced by Android Share of the exported file; confirm the FileProvider authority in the manifest, test filenameFromContentDisposition and sanitizeFilename (no path separator or ".." can reach cacheDir/exports). Delete is shown to every member like on the web; a 403 FORBIDDEN rolls back with the permission message.` |
| 27 | `returnOrigin = EnvConfig.webOrigin (http://<ip>:4200). The pending checkout (id + createdAt, 30 min window) must survive process death (SharedPreferences). Follow the verifyPending outcome table exactly: 409 PAYMENT_NOT_COMPLETED with polarStatus "open" keeps the pending id and shows a neutral notice; any other polarStatus, 403 CHECKOUT_OWNERSHIP_MISMATCH and 400s clear it; ACTIVATED clears it; IOException/503 keep it without looping. No AI hook: AiViewModel reloads usage on open.` |
| 28 | `I will test Polar only if sandbox keys are configured; otherwise SIMULATED. Show how resume + rotation cannot start two verification loops, and the "back from the browser without paying" test. After paying I must switch back to the app myself (the browser lands on the web billing page).` |
| 29 | `GET .../vote-pools/active returns 204 when there is no pool: use Response<VotePool>. VotePoolHolder is a plain class owned by RoomViewModel (not a keyed ViewModel). The backend's 409/403 bodies have no code: isRoomStateError -> refreshRoom() first, then the fallback message. Card tap now opens the Idea Detail Sheet for every member; update the V1 tap-to-editor test.` |
| 30 | `Never log image bytes or the Authorization header. Show the multipart request test proving there is no manual Content-Type. Check the source format with an inJustDecodeBounds pass BEFORE decoding: a real .gif must be rejected, not converted to JPEG. Target <= 3 MB (the gateway cuts media calls at 15 s). RoomMediaHolder is owned by RoomViewModel; the cache clears on room exit and on sign-out.` |
| 31 | `Canvas-image coordinates are TOP-LEFT (ideas are centre). Gestures inside the scaled layer use localDeltaToWorld. Images are draggable only under Hand/Select; Eraser deletes; drawing tools draw through images. Extend RoomMediaHolder (not a ViewModel).` |
| 32 | `AI calls must use the 70 s client (retrofitAi). Show the delayed-response test. Truncation and idea selection must follow what Task 19 recorded from ai-drawer.ts. Generated/improved text is truncated to 200 / 2000 characters before create/update (backend limit). No BillingViewModel hook: open() reloads /me and /usage.` |
| 33 | `Keep each composable small; one file per result type as listed. Daily-limit error must not offer Retry.` |
| 34 | `Save/Export must work in closed rooms (as on the web). AI summary checkbox only when activeSummaryText exists.` |
| 35 | `Do not refactor. Fix only what the new tests prove is broken, and list any bug you find in earlier tasks before fixing it. SessionReset is called from the single SignedOut effect (it covers log-out and session expiry): reset notifications, billing, pending checkout and image cache; holders and AiViewModel die with the room. Also fill docs/mobile-compose/PARITY_ACCEPTANCE.md from the real code.` |

---

## 6. Checkpoint report (you → agent, after testing on the phone)

```text
Checkpoint <number> result:
- Passed: <list>
- Failed or odd: <list with steps, what the web shows, what the phone shows>
- Screenshots attached: phone <screen> and web <screen> for Design QA.
Please give me the Design QA table (element | web | mobile | fix) and fix colour/font/shape deviations and the failures above. Re-run the tests and builds and show the output. Do not commit until I confirm.
```

If everything passed:

```text
Checkpoint <number> passed and the Design QA deviations are acceptable. Make the exact commit listed at the end of Task <N> (or give me the command), then stop.
```

---

## 7. Design QA only (use when a UI task is done but the look is off)

```text
Compare my attached screenshots (phone and web) of <screen> against docs/mobile-compose/PARITY_ANALYSIS.md sections 2 and 3. Output a table: element | web | mobile | token or spec | fix. Then fix only colour, font, shape, badge and copy deviations using MsColors/theme tokens (no hex literals), keep layout unless it is broken, and re-run ./gradlew testDebugUnitTest and ./gradlew assembleDebug.
```

---

## 8. Milestone code review (fresh chat; after Tasks 23, 28, 31, 35)

```text
Read docs/mobile-compose/AGENT_WORKFLOW_V2.md (section 5) and the Code Level Rules delta, Compose and Android traps and Review Focus of docs/mobile-compose/IMPLEMENTATION_PLAN_V2.md, plus the V1 traps in docs/mobile-compose/IMPLEMENTATION_PLAN.md.
Review the Kotlin code in mobile-compose/app/src/main/ written in Tasks <RANGE> (23 = 19-23, 28 = 24-28, 31 = 29-31, 35 = 32-35).
List ONLY real bugs, Units 1-5 violations (forbidden Flow operators, SharedFlow/Channel, reflection, new libraries), hex colours outside Color.kt/MsColors.kt/Palette.kt, missing canEdit guards, missing LazyColumn keys or ViewModel keys, wrong coordinate scaling, 403/409 handling mistakes (a null code must refresh the room, never be ignored or read as "removed"), 204 handling, a failing checkout verification repeating on every resume, a GIF converted instead of rejected, state not reset on sign-out or room exit, WebSocket-thread safety, and gesture or coroutine leaks.
Output a table: file:line | problem | severity | minimal fix. No style rewrites, no advanced patterns. Do not edit files.
```

Then, to apply the review (new chat):

```text
Apply only the HIGH and MEDIUM findings from this review table: <paste table>. For each, write or extend a failing test first, fix minimally, then run ./gradlew testDebugUnitTest and ./gradlew assembleDebug and show the output. Do not touch anything else.
```

---

## 9. Recovery prompts

**Agent started coding in Tier B without approval / jumped ahead**

```text
Stop. You violated AGENT_WORKFLOW_V2.md (Tier B requires an approved Pre-Code Check; one task per conversation). Revert uncommitted changes with git stash, then output only the Pre-Code Check for Task <N> and wait for my "Go".
```

**Tests keep failing**

```text
Stop editing. Show the exact failing assertion and stack trace, state your hypothesis in two sentences, and name the single smallest change that tests it. Do not change tests to make them pass unless the test contradicts the plan or the contract; if so, quote the line that proves it.
```

**Agent invented JSON fields, paths or colours**

```text
You used values that are not in contracts.md or PARITY_ANALYSIS.md. List each invented value, the source file that proves the real one (quote it), and replace them. If no source proves it, remove it and tell me.
```

**Agent used a forbidden construct or library**

```text
Remove <construct/library>. Re-implement with Units 1-5 constructs only (see Code Level Rules in IMPLEMENTATION_PLAN.md and the exceptions table in the V2 plan). If the plan's exceptions table does not allow it for that file, ask me instead.
```

**New chat lost context mid-task**

```text
We are mid-way through Task <N> of IMPLEMENTATION_PLAN_V2.md. Read docs/mobile-compose/AGENT_WORKFLOW_V2.md, the header sections and Task <N> of the plan. Then run git status and git diff --stat, tell me which steps of Task <N> are already done (with evidence), which tests exist, and what remains. Do not rewrite finished work; continue from the first unfinished step.
```

**A backend error body has no code (closed room, pool state, attachment limit)**

```text
That is expected for the backend's ResponseStatusException errors (no include-message, no handler). Do not invent a code and do not use message.contains(...). Use isRoomStateError: on a null-code 409/403 refresh the room first (GET /api/rooms/{id}); if it is closed or you were removed, update the UI; otherwise use the per-feature fallback message from PARITY section 5.3. Show me the real captured body and the test that covers it.
```

**Build fails on a device-specific or Gradle problem**

```text
Show the full Gradle error, which command produced it, JAVA_HOME and the hostIp setting. Fix only the build configuration (no feature code), then re-run ./gradlew assembleDebug and show the output.
```

---

## 10. Suggested session schedule

| Session | Task(s) | Human time |
|---|---|---|
| 1 | Preflight, kickoff prompt, Task 19 (+ your verification) | 30 min |
| 2 | 20, 21 | 15 min + Design QA |
| 3 | 22 (Checkpoint 9) | 20 min |
| 4 | 23 (Checkpoint 10) then review | 40 min |
| 5 | 24, 25 (Checkpoint 11) | 20 min |
| 6 | 26 (Checkpoint 12) | 25 min |
| 7 | 27, 28 (Checkpoint 13) then review | 40 min |
| 8 | 29 (Checkpoint 14) | 30 min |
| 9 | 30, 31 (Checkpoints 15a/15b) then review | 45 min |
| 10 | 32, 33 (Checkpoint 16) | 35 min |
| 11 | 34 (Checkpoint 17), 35 (Checkpoint 18), final review | 50 min |

---

## 11. Revision log

- **v2.1 (cross-check against the repomix source):** kickoff prompt is mandatory; preflight adds the `:4200` reachability note and the Task 19 `curl` token/closed-room prerequisites; Task 19 prompt asks for real error bodies and checks (a)–(m); task-specific lines updated for tasks 20, 22–32 and 35; review prompt and recovery prompts extended (code-less 409/403, checkout resume loop, GIF conversion).
