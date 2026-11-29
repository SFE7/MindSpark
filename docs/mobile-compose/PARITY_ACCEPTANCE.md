# MindSpark Mobile-Compose — Parity Acceptance Matrix

Verified against the `mobile-compose/` codebase at Task 35.

## App-Level Features

| Web Feature | Mobile Screen / Symbols | Task | Checkpoint | Status |
|---|---|---|---|---|
| Cosmic Midnight theme, tokens & palette | `MindSparkTheme`, `MsColors`, `MsFonts`, `Palette.kt` | 21 | Design QA | Implemented |
| Login, Home, Create/Join (6-char OTP), Delete, Avatars & Room icons | `LoginScreen`, `HomeScreen`, `HomeViewModel`, `OtpField`, `AvatarBadges` | 22 | 9 | Implemented |
| Room & Participant plan-limit alerts (`ROOM_LIMIT_REACHED`, `PARTICIPANT_LIMIT_REACHED`) | `HomeViewModel.limitAlert`, `HomeScreen` limit card | 22 | 9 | Implemented |
| Bottom navigation (`Rooms`, `Sessions`, `Billing`) & `SignedOut` reset | `MainScaffold`, `BottomNavBar`, `MindSparkApp`, `SessionReset` | 24, 35 | 18 | Implemented |
| Notifications (bell badge, 30 s poll, list, read, read-all, delete, `actionUrl` routing) | `NotificationsSheet`, `NotificationsViewModel`, `BellButton` | 25 | 11 | Implemented |
| Saved Sessions (list, search, detail report, delete, export md/json/csv + Share) | `SessionsScreen`, `SessionDetailScreen`, `SessionsViewModel`, `SessionDetailViewModel`, `ExportSaver` | 26 | 12 | Implemented |
| Plans & Billing (plans, subscription, usage, history, Polar sandbox + simulated checkout, 30-min TTL) | `BillingScreen`, `BillingViewModel`, `SharedPrefsPendingCheckoutStore`, `BrowserLauncher` | 27, 28 | 13 | Implemented |
| Admin console (`admin-*`) | — | — | — | Out of scope (web-only) |

## In-Room Features

| Web Feature | Mobile Screen / Symbols | Task | Checkpoint | Status |
|---|---|---|---|---|
| Dark canvas, dot grid, glass top bar/toolbar, idea card (220×120), editor limits (80/280) | `RoomScreen`, `CanvasViewport`, `DotGrid`, `IdeaCard`, `ToolBar`, `IdeaEditorDialog` | 23 | 10 | Implemented |
| Idea detail sheet & Vote Pool (start, banner, +/−, live tallies, end, results, `VOTE_POOL_UPDATED`) | `IdeaDetailSheet`, `VotePoolHolder` (in `RoomViewModel`), `VotePoolBanner`, `VotePoolStartDialog`, `VotePoolResultsDialog` | 29 | 14 | Implemented |
| Idea image attachments (max 3, PNG/JPEG/WebP, ≤ 5 MB / 4096 px, lightbox, delete, WS events) | `RoomMediaHolder`, `AndroidImagePreparer`, `ImageCache`, `IdeaDetailSheet` | 30 | 15a | Implemented |
| Canvas images (max 15, move, resize, z-index, eraser, `PositionGuard`, WS events) | `RoomMediaHolder`, `CanvasImageLayer`, `CanvasImageMath`, `PositionGuard` | 31 | 15b | Implemented |
| AI assistant (Room: generate, group, summarize, compare; Idea: improve/expand, action plan, risks; quota & retry countdown) | `AiSheet`, `AiViewModel` (keyed `ai-$roomId`), `AiCaps`, `AiErrors`, `AiPayloads` | 32, 33 | 16 | Implemented |
| Save session snapshot (title, notes, attach AI summary) & live room export (md/json/csv + Share) | `SaveSnapshotDialog`, `RoomMenu`, `RoomViewModel.saveSnapshot`, `RoomViewModel.exportLive`, `ExportSaver` | 34 | 17 | Implemented |
| Print / Save as PDF | Replaced by Android Share (`ExportSaver`) | 26, 34 | 12, 17 | Replaced by Share |
| Hardening: closed-room matrix (`NO_CODE` 409/403 + `ROOM_CLOSED`), resync (15 s + WS), room exit (`onCleared`), `SessionReset` | `SessionReset`, `RoomViewModel`, `RoomMediaHolder`, `VotePoolHolder`, `ClosedRoomMatrixTest`, `ResyncCoverageTest`, `RoomExitTest`, `SessionResetTest` | 35 | 18 | Implemented & unit-tested |
