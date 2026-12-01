# MindSpark Compose — Stabilization & Rubric Alignment Plan (Antigravity Agent Guide)

> **Purpose:** Fix all confirmed runtime, auth, networking, navigation, and UI bugs in `mobile-compose/` and bring the app into full compliance with the **Projet Développement mobile** evaluation rubric (`A`–`I`, 20 pts) without adding unrequested features or breaking existing tests.
>
> **Important:** Execute **Tier 1** and **Tier 2** in order, verifying tests and builds after each tier. Execute **Tier 3** only if requested or after Tier 1–2 are verified on a device.

---

## 1. Sources of Truth & Strict Guardrails

Before modifying any file, read:
1. `docs/mobile-compose/contracts.md` (API paths, status codes, WS envelopes)
2. `docs/mobile-compose/IMPLEMENTATION_PLAN.md` & `IMPLEMENTATION_PLAN_V2.md` (header rules, Compose/Android traps)
3. Existing tests in `mobile-compose/app/src/test/` and `mobile-compose/app/src/androidTest/` (excluded from repomix; inspect them directly in the repo before editing ViewModels or repositories)

### Non-Negotiable Rules
1. **No Backend / Web Edits:** Consume existing REST and WebSocket endpoints as-is.
2. **Architecture (Units 1–5 + DataStore Exception):**
   - Keep `AppContainer`, `ViewModel` + `StateFlow`, repository interfaces, and pure-JVM `logic/` files.
   - **Forbidden:** Hilt/Koin, Room/SQLite, `SharedFlow`/`Channel`, mocking libraries (use fakes), custom `Layout` modifiers, reflection.
   - **Flow Rule:** `dataStore.data.map { ... }` and terminal `.first()` / `.collect { ... }` are allowed. Do not use other intermediate Flow operators (`flatMapLatest`, `combine`, etc.).
   - **DataStore Exception:** Adding `androidx.datastore:datastore-preferences` is explicitly required by Rubric Criterion F (`Stockage local avec DataStore`).
3. **Pure-JVM Logic Rule:** Files in `logic/` and `core/config/EnvConfig.kt` must **never** import `android.*`.
4. **No Hard-Coded Colors:** Hex literals (`Color(0x...)` or `"#..."` used for rendering) are allowed **only** in `ui/theme/Color.kt`, `ui/theme/MsColors.kt`, and `features/whiteboard/logic/Palette.kt`. Never put hex literals in `@Preview` sample DTOs (use `DEFAULT_IDEA_COLOR`, `DEFAULT_DRAW_COLOR`, or `palette[...]`).
5. **Backward-Compatible Signatures:**
   - Keep `TokenStore` and `PendingCheckoutStore` interfaces unchanged.
   - Append any new constructor parameters (`ioDispatcher`, `whiteboardPrefsStore`, `hasPendingCheckout`, etc.) **at the end with defaults**.
   - Preserve exact existing English UI copy when extracting strings to `strings.xml` so `androidTest` text assertions do not break.
6. **DataStore Singleton Rule:** Declare each `preferencesDataStore(...)` delegate **once** at top-level in `AppContainer.kt` (one unique file name per delegate).
7. **Scope Boundary:** Implement `DataStoreTokenStore`, `DataStorePendingCheckoutStore`, and `WhiteboardPrefsStore` (Option A). Do **not** implement `RoomCacheStore` or `UserCacheStore` (intentionally omitted to prevent cross-user cache races and privacy leaks).

---

## 2. How to Execute Each Task

For every task:
1. Inspect the relevant production files **and** existing test files under `src/test/` and `src/androidTest/`.
2. Write or update failing unit/UI tests first (TDD), verify they fail, then implement the minimal fix.
3. Keep functions concise (~30 lines max where practical) and hoist state cleanly.
4. Run from `mobile-compose/` (`gradle.properties` already sets default `hostIp`):
   - Targeted test: `./gradlew testDebugUnitTest --tests "*<TestClass>"`
   - Full unit suite: `./gradlew testDebugUnitTest`
   - Lint & build: `./gradlew lintDebug` and `./gradlew assembleDebug` (or `-PhostIp=<ip>`)
5. Do **not** skip failing tests or alter assertions unless the test itself asserts the buggy behavior being intentionally fixed (document every test change in your final summary).

---

## 3. Tier 1 — Must Do (Direct Rubric Requirements & High-Safety Bug Fixes)

### Task T1.1: Fix Navigation Route Mismatch & Duplicate Deep-Link Parser
**Problem:** `Routes.SESSION_DETAIL` is `"sessions/{id}"` and `ui/logic/DeepLinks.kt` returns `"sessions/$id"`, but `MindSparkApp.kt` registers `"session-detail/{id}"` and `NotificationsViewModel` imports a duplicate naive `routeForActionUrl` from `TimeAgo.kt`. Opening a saved snapshot from `RoomScreen`'s Snackbar or tapping a notification with `/sessions/{id}` crashes `NavHost`.

* **Modify `main/MindSparkApp.kt`:**
  * Change `composable("session-detail/{id}")` to `composable(Routes.SESSION_DETAIL)`.
  * In `composable(Routes.SESSIONS)`, change `onOpenReport = { id -> navController.navigate("session-detail/$id") }` to `onOpenReport = { id -> navController.navigate(Routes.sessionDetail(id)) }`.
  * Remove unused imports (`ExitToApp`, `TopAppBar`, `Scaffold`, etc.).
* **Modify `main/features/notifications/logic/TimeAgo.kt`:**
  * Delete `fun routeForActionUrl(actionUrl: String?): String?`.
* **Modify `main/features/notifications/ui/NotificationsViewModel.kt`:**
  * Change import from `com.mindspark.compose.features.notifications.logic.routeForActionUrl` to `com.mindspark.compose.ui.logic.routeForActionUrl`.
* **Tests:** Inspect `TimeAgoTest` and `DeepLinksTest` in `src/test/`. Move any `routeForActionUrl` test cases to `DeepLinksTest` and assert unknown/external URLs return `null`.

---

### Task T1.2: Fix `HomeScreen` Ownership & Duplicate `AuthViewModel` in `RoomScreen`
**Problem:**
1. `MindSparkApp.kt` never passes `currentUserId` to `HomeScreen`, so `RoomCard` always displays `"Member"` and hides the owner delete button.
2. `HomeViewModel.init` and `HomeScreen`'s `LaunchedEffect(Unit)` both call `refresh()` on first launch, and returning from `RoomScreen` flashes `Loading` over the list.
3. `RoomScreen.kt` defaults `authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)`, creating a second `AuthViewModel` scoped to `NavBackStackEntry` instead of sharing `MindSparkApp`'s signed-in user ID (whose transient `sync()` failure breaks UI ownership/authorship checks even after WS `AuthSuccess` recovers `RoomViewModel.permissions.isOwner`).

* **Modify `main/MindSparkApp.kt`:**
  * Compute `val currentUserId = (authState as? AuthUiState.SignedIn)?.user?.id`.
  * Pass `currentUserId = currentUserId` to **both** `HomeScreen(...)` and `RoomScreen(...)`.
* **Modify `main/features/whiteboard/ui/RoomScreen.kt`:**
  * Remove the `authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)` parameter and unused `authState` collection.
  * Add parameter `currentUserId: Long? = null`, pass `currentUserId ?: 0L` to `RoomViewModel.provideFactory(...)`, and keep `LaunchedEffect(currentUserId)` calling `viewModel.setSelfUserId(currentUserId)`.
* **Modify `main/features/rooms/ui/HomeViewModel.kt` & `HomeScreen.kt`:**
  * Keep `HomeScreen`'s `LaunchedEffect(Unit)` (in Navigation Compose, `HomeScreen` leaves and re-enters composition on `Home -> Room -> Back`, so `LaunchedEffect(Unit)` refreshes on return).
  * In `HomeViewModel`: add `private var skipNextEnterRefresh = true` (since `init` already calls `refresh()`) and `fun onScreenEntered()`:
    ```kotlin
    fun onScreenEntered() {
        if (skipNextEnterRefresh) {
            skipNextEnterRefresh = false
            return
        }
        refresh()
    }
    ```
  * In `HomeViewModel.refresh()`: only set `_uiState.value = HomeUiState.Loading` when `_uiState.value !is HomeUiState.Success` (prevents flicker on return or rotation).
  * In `HomeScreen.kt`: replace `viewModel.refresh()` inside `LaunchedEffect(Unit)` with `viewModel.onScreenEntered()`.
* **Tests:** Verify in `HomeViewModelTest` that `init` still loads immediately, calling `onScreenEntered()` once right after `init` does not issue a duplicate `listRooms()`, and a second `onScreenEntered()` refreshes without setting `Loading` over `Success`.

---

### Task T1.3: Fix 7 Delete/Leave/Remove Endpoints Across 5 Repositories & Gateway Timeout
**Problem:** `DELETE /api/rooms/{id}/leave` and `/members/{memberId}` return `204 No Content` (`contracts.md §2`), but `RoomApi` expects `Room` (causing `SerializationException`). Meanwhile, 5 `Response<Unit>` delete methods ignore `!response.isSuccessful`, silently dropping 403/404/409 errors (including `HomeViewModel.delete()` removing rooms locally when the server rejects deletion). Also `AppContainer.okHttp` uses OkHttp's 10 s default read timeout instead of the gateway's 15 s timeout (`PARITY_ANALYSIS.md §5.4`).

* **Modify `main/features/rooms/data/RoomApi.kt`:**
  * Change `leaveRoom(...)` and `removeMember(...)` return types from `Room` to `Response<Unit>`.
* **Modify `main/features/rooms/data/RoomRepository.kt`:**
  * In `leaveRoom`, `removeMember`, and `deleteRoom`: capture `val res = api...` and `if (!res.isSuccessful) throw HttpException(res)`.
* **Modify:**
  * `main/features/whiteboard/data/CategoryRepository.kt`
  * `main/features/whiteboard/data/CommentRepository.kt`
  * `main/features/whiteboard/data/DrawingRepository.kt`
  * `main/features/whiteboard/data/IdeaRepository.kt`
  * In each `delete(...)` implementation, check `val res = api.delete(...); if (!res.isSuccessful) throw HttpException(res)` (matching `SessionRepository.delete`).
* **Modify `main/core/network/HttpClientFactory.kt`:**
  * In `buildOkHttp`: add `.readTimeout(15, TimeUnit.SECONDS)`.
* **Tests:** Update/add `MockWebServer` tests in `RoomRepositoryTest` and `RepositoriesTest` asserting `204 No Content` succeeds on `leaveRoom`/`removeMember` and `403`/`409` throws `HttpException` on all 7 endpoints.

---

### Task T1.4: Migrate Local Persistence to Preferences DataStore (+ Keystore Encryption & Backup Lock)
**Problem:** Rubric Criterion **F** requires `DataStore`, and Criterion **H** checks data security. Currently, `SharedPrefsTokenStore` and `SharedPrefsPendingCheckoutStore` store plaintext tokens/IDs in `SharedPreferences` with `android:allowBackup="true"`.

* **Modify `mobile-compose/gradle/libs.versions.toml` & `mobile-compose/app/build.gradle.kts`:**
  * Add `datastorePreferences = "1.1.1"` and `androidx-datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastorePreferences" }`.
  * Add `implementation(libs.androidx.datastore.preferences)`.
* **Create `main/core/auth/TokenCipher.kt`:**
  * Define `interface TokenCipher { fun encrypt(plain: String): String; fun decrypt(encoded: String): String? }` plus `object IdentityTokenCipher : TokenCipher` (for JVM unit tests).
  * Implement `class KeystoreTokenCipher : TokenCipher` using Android Keystore `AES/GCM/NoPadding` (`KeyGenParameterSpec`, alias `"mindspark_token_key"`, `minSdk = 26`). Prepend 12-byte IV to ciphertext and Base64-encode (`Base64.NO_WRAP`). In `decrypt`, catch `GeneralSecurityException` and `IllegalArgumentException` and return `null`.
* **Create `main/core/auth/DataStoreTokenStore.kt`:**
  * Constructor: `class DataStoreTokenStore(private val dataStore: DataStore<Preferences>, private val cipher: TokenCipher, private val scope: CoroutineScope) : TokenStore`
  * Internal synchronization & preload design (prevents preload races, out-of-order writes, and `read()` hangs, with **zero `runBlocking` on the Main thread**):
    * `@Volatile private var cache: AuthTokens? = null`
    * `private var dirty = false`
    * `private val stateLock = Any()`
    * `private val writeMutex = Mutex()`
    * `private val preloadDone = CompletableDeferred<Unit>()`
    * In `init`: launch `scope.launch { try { val prefs = dataStore.data.first(); val decoded = ...; synchronized(stateLock) { if (!dirty) cache = decoded } } finally { preloadDone.complete(Unit) } }`.
    * `override fun read(): AuthTokens?`: if `!preloadDone.isCompleted`, `runBlocking(Dispatchers.IO) { preloadDone.await() }`; return `synchronized(stateLock) { cache }`.
    * `override fun save(t: AuthTokens)` / `override fun clear()`:
      ```kotlin
      synchronized(stateLock) {
          dirty = true
          cache = t // or null for clear()
      }
      preloadDone.complete(Unit)
      scope.launch {
          writeMutex.withLock {
              val snapshot = synchronized(stateLock) { cache }
              dataStore.edit { prefs ->
                  if (snapshot == null) prefs.clear()
                  else { /* encrypt and put keys */ }
              }
          }
      }
      ```
      *(Persisting the latest `cache` snapshot inside `writeMutex` prevents `save(A)` followed by `clear()` from landing out of order.)*
* **Create `main/features/billing/data/DataStorePendingCheckoutStore.kt`:**
  * Constructor: `class DataStorePendingCheckoutStore(private val dataStore: DataStore<Preferences>, private val scope: CoroutineScope, private val clock: () -> Long = { System.currentTimeMillis() }) : PendingCheckoutStore`
  * Use the same `init` preload (`try/finally { preloadDone.complete(Unit) }`), `dirty` flag, `stateLock`, `writeMutex`, and latest-snapshot persistence pattern, keeping the 30-minute `PENDING_TTL_MILLIS` check in `read()` (calling `clear()` if expired).
* **Create `main/features/whiteboard/data/WhiteboardPrefsStore.kt` (Option A — Idiomatic Unit 6 Reactive DataStore):**
  * `data class WhiteboardPrefs(val sortBy: String = "createdAt", val drawColor: String = DEFAULT_DRAW_COLOR)` (reference `DEFAULT_DRAW_COLOR` from `Palette.kt`).
  * `interface WhiteboardPrefsStore { val prefs: Flow<WhiteboardPrefs>; suspend fun setSortBy(sortBy: String); suspend fun setDrawColor(hex: String); suspend fun clear() }`
  * `class DataStoreWhiteboardPrefsStore(private val dataStore: DataStore<Preferences>) : WhiteboardPrefsStore` using `dataStore.data.map { ... }` and `dataStore.edit { ... }`.
* **Modify `main/AppContainer.kt`:**
  * Add top-level singletons:
    * `private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore("mindspark_auth")`
    * `private val Context.pendingCheckoutDataStore: DataStore<Preferences> by preferencesDataStore("mindspark_pending_checkout")`
    * `private val Context.whiteboardPrefsDataStore: DataStore<Preferences> by preferencesDataStore("mindspark_whiteboard_prefs")`
  * Construct `DataStoreTokenStore`, `DataStorePendingCheckoutStore`, and `DataStoreWhiteboardPrefsStore` using `appScope`.
* **Ensure No `read()` Runs on Main Thread:**
  * Add `private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO` as a trailing default parameter on `AuthViewModel`, `BillingViewModel`, and `WsService`.
  * In `AuthViewModel.restoreSession()`: move `authService.validAccessToken()` into `viewModelScope.launch` via `withContext(ioDispatcher)`.
  * In `AuthViewModel.signOut()`: run `withContext(ioDispatcher) { authService.logout() }` inside `viewModelScope.launch` (keep `_uiState.value = AuthUiState.SignedOut` synchronous or right after—check `AuthViewModelTest` expectations!).
  * In `WsService.connect()` and `onAppResumed()`: run `auth.validAccessToken()` + `connector.open(...)` inside `scope.launch(ioDispatcher)`.
  * In `BillingViewModel.verifyPending()` and `loadAll()`: read `pendingStore.read()` inside `viewModelScope.launch` via `withContext(ioDispatcher)`.
  * *(Important: in any unit tests using `StandardTestDispatcher` + `advanceUntilIdle()`, pass `testDispatcher` as `ioDispatcher` to `AuthViewModel` / `BillingViewModel` / `WsService`.)*
* **Wire `WhiteboardPrefsStore` in `RoomViewModel.kt`, `SessionReset.kt`, & `MindSparkApp.kt`:**
  * Append `private val whiteboardPrefsStore: WhiteboardPrefsStore? = null` to `RoomViewModel` constructor (wired in `provideFactory`).
  * In `RoomViewModel.loadRoomData()`: read `whiteboardPrefsStore?.prefs?.first()` (inside `try/catch` ignoring `CancellationException` rethrow) **before** `coroutineScope { ideaRepository.list(...) }` so `sortBy` and `_currentColor.value` are initialized without a race or extra API call.
  * Persist inside `RoomViewModel.setSort` and `setColor` via `viewModelScope.launch`.
  * Append `private val clearWhiteboardPrefs: () -> Unit = {}` to `SessionReset` and call it in `run()` (wired in `MindSparkApp.kt` via `app.container.appScope.launch { app.container.whiteboardPrefsStore.clear() }`).
* **Delete:** `SharedPrefsTokenStore.kt` and `SharedPrefsPendingCheckoutStore.kt`.
* **Modify `mobile-compose/app/src/main/AndroidManifest.xml`:**
  * Change `android:allowBackup="true"` to `android:allowBackup="false"`.
* **Tests:** Add JVM unit tests using `PreferenceDataStoreFactory.create(...)` + `IdentityTokenCipher` for `DataStoreTokenStore` (preload `dirty` race, out-of-order `save` then `clear`, `finally` completion on read failure), `DataStorePendingCheckoutStore` (30-min TTL), and `DataStoreWhiteboardPrefsStore` (`Flow` emission + `edit`).

---

### Task T1.5: Compose Rubric Polish (`strings.xml`, `@Preview`, List Key)
* **Modify `main/features/whiteboard/ui/IdeasSheet.kt`:**
  * Add `key = { it.id }` to `items(categories)` inside `LazyRow`.
* **Modify `mobile-compose/app/src/main/res/values/strings.xml`:**
  * Add string entries for bottom nav tabs (`Rooms`, `Sessions`, `Plans`), screen headings (`MindSpark`, `Plans & Billing`, `Saved Sessions`, `Notifications`), empty states (`You're all caught up!`, `No rooms yet — create your first room above to spark an idea.`, etc.), and primary buttons (`Sign in with MindSpark`, `Create Room`, `Join Room`, `Retry`, etc.) — keeping exact existing English text.
* **Modify `LoginScreen.kt`, `HomeScreen.kt`, `SessionsScreen.kt`, `BillingScreen.kt`, `BottomNavBar.kt`, `NotificationsSheet.kt`:**
  * Replace those static string literals with `stringResource(R.string...)`.
* **Add `@Preview` Composables:**
  * In `LoginScreen.kt`: extract stateless `LoginContent(isBusy: Boolean, errorMessage: String?, onSignInClick: () -> Unit, onRetryClick: (() -> Unit)? = null)` and add `@Preview` for `LoginContent`.
  * Add `@Preview(showBackground = true)` functions wrapped in `MindSparkTheme { ... }` in `RoomCard.kt`, `PlanCard.kt`, `IdeaCard.kt`, and `BillingHistoryList.kt` using static dummy DTOs (**zero hex literals**—use `DEFAULT_IDEA_COLOR` / `palette`).

---

## 4. Tier 2 — Should Do (Auth Resilience, Billing, AI, Notifications, Sessions Fixes)

### Task T2.1: Typed Auth Refresh Errors, Offline Cold Start, `forceRefreshAccessToken()`, & WS `4401` Backoff
**Problem:**
1. `AuthService.refreshAccessToken` catches every `Exception` (including `IOException`), clears `TokenStore`, and sets `sessionExpired = true`. Being offline for 5+ minutes silently logs the user out on cold start or room entry.
2. `BillingViewModel` passes `null` to `refreshAccessToken(null)`, which is a no-op (`current.accessToken != null` is always true).
3. `AuthViewModel.restoreSession()` treats `IOException` and all `HttpException`s (even `502`/`503`) as `SignedOut`, triggering `SessionReset` and wiping caches/pending checkouts.
4. `WsService`'s `4401` branch treats any exception from `refreshAccessToken` as fatal (`Disconnected`), so an offline blip on `4401` kills WebSocket reconnection permanently.

* **Modify `main/core/auth/AuthModels.kt` & `OkHttpAuthGateway.kt`:**
  * Add `class AuthRejectedException(message: String) : Exception(message)` and `class TransientAuthException(message: String) : IOException(message)`.
  * In `OkHttpAuthGateway.refresh()`: throw `AuthRejectedException` on HTTP `400` / `401`, `TransientAuthException` on HTTP `5xx`, other `Exception` on unexpected status, and let network `IOException` propagate.
* **Modify `main/core/auth/AuthService.kt`:**
  * In `refreshAccessToken(failedToken: String?)`:
    * If `gateway.refresh(...)` throws `IOException` (including `TransientAuthException`): **do NOT clear `store` and do NOT set `sessionExpired`**; rethrow `IOException`.
    * On `AuthRejectedException` or any other `Exception` (keeps fake-gateway tests passing): clear `store`, set `_sessionExpired.value = true`, and throw `SessionExpired()`.
  * In `validAccessToken()`: catch `IOException` and return the existing (stale) `tokens.accessToken` rather than `null`.
  * Add `@Synchronized fun forceRefreshAccessToken(): Boolean`: if no tokens -> `false`; calls `gateway.refresh(current.refreshToken)` and saves new tokens (`true`); on `IOException` leaves store/session intact and returns `false`; on `AuthRejectedException` or other `Exception` clears store, sets `_sessionExpired.value = true`, and returns `false`.
* **Modify `main/core/network/WsService.kt`:**
  * In `handleDisconnect` `4401` branch: catch `IOException` separately from `SessionExpired`:
    * On `IOException`: fall through to exponential backoff (`delay(calculateBackoff(reconnectAttempts++)); if (!manualClose) { openSocket(); resyncCallback?.invoke() }`) instead of setting `Disconnected`.
    * On `SessionExpired`: set `_status.value = ConnectionStatus.Disconnected` and return.
* **Modify `main/core/auth/AuthViewModel.kt` & `LoginScreen.kt`:**
  * In `restoreSession()`:
    * On `HttpException`: emit `AuthUiState.SignedOut` **only when `e.code() == 401`**; for other HTTP codes (`403`, `5xx`), emit `AuthUiState.Error("Server error (${e.code()})")`.
    * On `IOException`: emit `AuthUiState.Error("Network connection error")` (never `SignedOut`—no `SessionReset`!).
  * Add `fun retryRestore() = restoreSession()` and wire `"Retry"` in `LoginContent` when `uiState is AuthUiState.Error` and tokens are present (track a `canRetrySync` boolean or `showRetry: Boolean` on `AuthUiState.Error` with default `false` so existing tests stay compatible).
* **Modify `main/MindSparkApp.kt`:**
  * Update `BillingViewModel` `refreshToken` lambda to call `withContext(Dispatchers.IO) { app.container.authService.forceRefreshAccessToken() }`.
* **Tests:**
  * Update/add tests in `AuthServiceTest`, `HttpClientTest` (verify `TokenAuthenticator` lets `IOException` propagate as network failure without setting `sessionExpired`), `WsServiceTest` (verify `4401` + `IOException` backs off and reconnects instead of `Disconnected`), and `AuthViewModelTest` (`503`/`IOException` in `restoreSession` stays `Error`, `401` goes `SignedOut`).

---

### Task T2.2: Fix Billing Rules, `verifyPending` Ordering, & Retry UI
**Problem:**
1. `PlanRules.buttonFor` hits `else -> PlanAction.Subscribe` for `TEAM` users, showing active `"Subscribe"` buttons on `FREE` and `PREMIUM`.
2. `BillingScreen` shows `"Retry verification"` on `state.notice` (even `"Subscription updated."`) and hides it on `state.error` (where failed Polar verification errors live).
3. `BillingViewModel.verifyPending()` can drop updates if `loadAll()` is still `Loading`, and sets `verifying = true` before confirming a pending checkout exists.

* **Modify `main/features/billing/logic/PlanRules.kt`:**
  * Inspect `PlanRulesTest` in `src/test/`, then make `buttonFor(planCode, sub)` explicit and consistent with `canTakeAction`:
    * `if (sub.planCode == planCode && sub.status == "ACTIVE") return PlanAction.Current`
    * `"FREE" -> if (planCode != "FREE") PlanAction.Subscribe else PlanAction.Included`
    * `"PREMIUM" -> if (planCode == "TEAM") PlanAction.Upgrade else PlanAction.Included`
    * `else -> PlanAction.Included`
* **Modify `main/features/billing/ui/BillingUiState.kt`:**
  * Append `val hasPendingCheckout: Boolean = false` to `BillingUiState.Ready`.
* **Modify `main/features/billing/ui/BillingViewModel.kt`:**
  * Track `private var verifyInFlight = false`, `private var verifyingUi = false`, `private var pendingNotice: String? = null`, `private var pendingError: String? = null`.
  * In `loadAll()`: read `val hasPending = withContext(ioDispatcher) { pendingStore.read() != null }`, pass `hasPendingCheckout = hasPending`, `verifying = verifyingUi`, `notice = prev?.notice ?: pendingNotice`, `error = prev?.error ?: pendingError`, and clear `pendingNotice`/`pendingError` once consumed.
  * In `verifyPending()`:
    * Guard `if (verifyInFlight) return; verifyInFlight = true`.
    * Inside `viewModelScope.launch(ioDispatcher)`: read `val pending = pendingStore.read() ?: return@launch`.
    * Only after `pending != null`, set `verifyingUi = true` and `updateReady { it.copy(verifying = true, hasPendingCheckout = true, error = null, notice = null) }`.
    * When `Ready` is not yet emitted, store `pendingNotice`/`pendingError`; when clearing pending checkout, update `hasPendingCheckout = false`.
    * In `finally`: reset `verifyInFlight = false; verifyingUi = false; updateReady { it.copy(verifying = false) }`.
  * Add `fun dismissError()` clearing `pendingError` and `error` on `Ready`.
* **Modify `main/features/billing/ui/BillingScreen.kt`:**
  * Remove `"Retry verification"` from `state.notice` (keep only `"Dismiss"`).
  * In `state.error` (`browserError == null`): show `"Retry verification"` **only when `state.hasPendingCheckout` is `true`**, plus `"Dismiss"` calling `viewModel.dismissError()`.

---

### Task T2.3: Fix AI Idea Isolation, Notification Error Display, & Session Detail Delete
* **Modify `main/features/ai/ui/AiViewModel.kt`:**
  * Extract `private fun clearIdeaResults(s: AiUiState): AiUiState` resetting `improveResult = null, actionPlanResult = null, risksResult = null, improveApplied = false, improveAddedAsNew = false`.
  * Call `clearIdeaResults` in **both** `selectIdea(id)` (when `id != curr.selectedIdeaId`) **and** `open(selectedIdea)` (when `selectedIdea != null && selectedIdea != curr.selectedIdeaId`).
  * In `open(selectedIdea)`: always set `mode = if (selectedIdea != null) AiMode.Idea else AiMode.Room`.
* **Modify `main/features/notifications/ui/NotificationsSheet.kt`:**
  * Add a branch for `state.error != null && state.items.isEmpty()` before `state.items.isEmpty()` so failed loads show the error message instead of `"You're all caught up!"`.
* **Modify `main/features/sessions/ui/SessionDetailScreen.kt`, `SessionsViewModel.kt`, & `SessionsScreen.kt`:**
  * Add a Delete `IconButton` + confirmation `MsDialog` next to `Share ▾` in `SessionDetailScreen` calling `viewModel.delete()`.
  * In `SessionsViewModel`: add `private var skipNextEnterRefresh = true` and `fun onScreenEntered()` (preserving `_query` and `_roomFilter`), and skip setting `SessionsUiState.Loading` in `refresh()` if `_uiState.value is SessionsUiState.Success`.
  * In `SessionsScreen.kt`: add `LaunchedEffect(Unit) { viewModel.onScreenEntered() }` so deleted snapshots disappear on return from `SessionDetailScreen`.

---

## 5. Tier 3 — Optional / High-Risk Canvas & WebSocket Refactors (Device-Test Carefully)

### Task T3.1: `WsService` Generation Guard, Async Connect Job, & `CANVAS_IMAGE_*` Events
* **Modify `main/features/whiteboard/model/RoomEvent.kt`:**
  * Add `"CANVAS_IMAGE_ADDED"`, `"canvas-image-added"`, `"CANVAS_IMAGE_UPDATED"`, `"canvas-image-updated"`, `"CANVAS_IMAGE_DELETED"`, `"canvas-image-deleted"` to `parseRoomEvent` returning `RoomEvent.MediaChanged`.
* **Modify `main/core/network/WsService.kt`:**
  * Replace identity assumptions with `@Volatile private var generation: Long = 0L` and `private var connectJob: Job? = null`.
  * Increment `generation` inside `@Synchronized` `openSocket()` and `close()`.
  * Capture `val myGen = generation` in each `WebSocketListener` and guard `onOpen`, `onMessage`, `onClosing`, `onClosed`, and `onFailure` with `if (myGen != generation) return` (do **not** use `webSocket !== activeSocket` in `onOpen`, as `onOpen` can fire before `activeSocket = connector.open(...)` finishes).
  * Cancel `connectJob` inside `close()` and re-check `if (manualClose || myGen != generation) return` before calling `connector.open(...)`.
  * Build the `auth` payload in `onOpen` with `buildJsonObject { put("type", "auth"); put("token", token) }.toString()`.
* **Modify `main/features/whiteboard/ui/RoomViewModel.kt` & `RoomScreen.kt`:**
  * In `onRemoteEvent`: handle `RoomEvent.SocketClosed` for `4403`/`4404` by calling `stopLoops()` and setting `_exitMessage.value` (`"You were removed from this room"` / `"This room was deleted"`).
  * Add `fun resyncNow() { viewModelScope.launch { resync() } }` and call it from `RoomScreen`'s `LifecycleEventObserver` when `ON_START` runs after `ON_STOP`.
  * Replace raw JSON string interpolation in `sendCursor`, `sendCursorLeave`, `sendCardMove`, `sendDrawingMove`, `sendStrokePoints`, and `sendUnlock` with `kotlinx.serialization.json.buildJsonObject` / `buildJsonArray`.

---

### Task T3.2: Canvas Gestures, Slow-Drag Precision, Mid-Drag Rollback, & `rememberSaveable`
* **Modify `main/features/whiteboard/ui/widgets/CanvasViewport.kt`:**
  * Replace custom `.layout { ... }` on `world_box` with `.wrapContentSize(align = Alignment.TopStart, unbounded = true).requiredSize(1000.dp, 500.dp)`.
  * Move `if (!currentCanEdit) return@...` **inside** `detectDragGestures` and `detectTapGestures` callbacks (or key `pointerInput(tool, currentCanEdit)`) so closed → reopened rooms restore drawing/select/idea/eraser tools immediately.
  * Keep existing `ViewportState(scale = 1f, ...)` unless `androidTest` asserts otherwise.
  * Add `onEmptyTap: (() -> Unit)? = null` for `Hand`/`Select` empty-canvas taps to call `mediaHolder?.selectImage(null)`.
* **Modify `main/features/whiteboard/ui/widgets/IdeaCard.kt`:**
  * Attach `dragModifier` only when `gesturesEnabled && onDrag != null` (`pointerInput(idea.id, gesturesEnabled)`), and `tapModifier` only when `tapEnabled && onClick != null` (`pointerInput(idea.id, tapEnabled)`).
  * Gate vote chip and comment icon `Modifier.clickable` on `tapEnabled` so Pen/Highlighter/Shapes/Eraser strokes starting over cards are not swallowed.
* **Modify `main/features/whiteboard/ui/widgets/ObjectLockOverlay.kt`:**
  * Inspect `src/androidTest/` for `"Moved by"` vs `"Held by"` assertions first; if safe, remove the `ideas` `"Moved by"` overlay (keeping `"drawing:..."` locks only) so locked cards show one badge.
* **Modify `main/features/media/ui/RoomMediaHolder.kt` & `CanvasImageLayer.kt`:**
  * Add `onImageDragDelta(id: String, dx: Float, dy: Float)` and `onImageResizeDelta(id: String, dw: Float, dh: Float)` (preserving `Int` overloads for existing unit tests). Accumulate unrounded `Double` coordinates/sizes (`CanvasImage` fields are already `Double`) clamped to `[0.0, 1000.0 - w]`, `[0.0, 500.0 - h]`, `[60.0, 1200.0]`, and round to `Int` only in `onImageDrop(id)`. Update `CanvasImageLayer` to call these delta methods.
  * Add `fun discardActiveGestures()` to roll back `activeGestureImageId` via `preGestureSnapshot` when `canEdit` flips `false` mid-gesture.
  * Render selection border, delete `X` button, and resize handle only when `isSelected && (currentTool == CanvasTool.Hand || currentTool == CanvasTool.Select)`.
* **Modify `main/features/whiteboard/ui/RoomViewModel.kt` & `RoomScreen.kt`:**
  * In `onIdeaDragDelta`: store pre-drag idea position in `private var activeIdeaDragSnapshot: Pair<String, Pair<Double?, Double?>>? = null` on drag start, accumulate unrounded `Double` coordinates (`Idea.x/y` are already `Double`) clamped to `30.0..970.0` and `20.0..480.0` (using `defaultIdeaCentre(index)` if null), and round via `clampIdeaPosition` in `onIdeaDrop`.
  * Roll back `activeIdeaDragSnapshot` (and call `roomMediaHolder?.discardActiveGestures()`) inside `pollOnce()` and `resync()` whenever `!perms.canEdit` (necessary because `pointerInput(idea.id, gesturesEnabled)` cancels without firing `onDragEnd`/`onDragCancel`).
  * Check foreign locks (`lock != null && selfUserId > 0L && lock.userId != selfUserId`) in `onIdeaDrop` and `dropSelected`; guard `selectAt` with `if (!_permissions.value.canEdit) return`.
  * Call `tombstones.mark(id, System.currentTimeMillis())` in `deleteIdea(id)`.
  * Fix `eraseAt`: use `defaultIdeaCentre(index)` fallback for null coordinates, `CARD_WIDTH / 2f` (110f) and `CARD_HEIGHT / 2f` (60f), and pass `toleranceInWorldUnits(18f * density, viewport, density)` from `RoomScreen`.
  * In `resync()`: update `_permissions`, handle `403`/`404` exit, and suppress Snackbar spam on background `IOException`.
  * In `RoomScreen.kt`: display `mediaError` via `snackbarHostState` + `mediaHolder?.clearError()`.
  * Use `rememberSaveable` **only** for primitives/IDs (`showAiSheet`, `showIdeasSheet`, `showParticipantsSheet`, `showSaveSnapshotDialog`, `showStartPoolDialog`, `showTalliesDialog`, `showRenameDialog`, `isCreatingIdea`, `detailIdeaId`, `editingIdeaId: String?`, `commentIdeaId: String?`, `creationWorldX: Float`, `creationWorldY: Float`), resolving `Idea` from `state.canvas.ideas`. Never pass `Idea` or `Offset` to `rememberSaveable`.
* **Modify `main/features/whiteboard/ui/IdeasSheet.kt`:**
  * Clamp `newCategoryTitle` to 40 characters if consistent with existing tests and `contracts.md §4`.

---

## 6. Final Verification Checklist

After completing Tier 1 + Tier 2 (and Tier 3 if run), execute from `mobile-compose/`:
1. `./gradlew testDebugUnitTest` — **all unit tests PASS** (including new tests for DataStore stores + `IdentityTokenCipher`, typed `AuthService` errors + `forceRefreshAccessToken`, `TokenAuthenticator` `IOException`, `WsService` `4401` `IOException` backoff, `RoomRepository` 204/403, `PlanRules`, `AiViewModel`, and `NoHardCodedColorsTest`).
2. `./gradlew lintDebug` — **no new errors**.
3. `./gradlew assembleDebug` (or `./gradlew assembleDebug -PhostIp=<ip>`) — **BUILD SUCCESSFUL**.
4. Ask the human to run `./gradlew connectedDebugAndroidTest` on a connected Android device and perform a quick manual smoke test:
   - Offline cold start with an expired token shows retry error (no forced logout).
   - Login persists across app kill via encrypted DataStore; whiteboard `sortBy` and draw color persist across rooms.
   - Owner badge and Delete appear on `HomeScreen`; leaving/removing/deleting rooms behaves accurately.
   - Opening a saved session snapshot from Snackbar or notification works; deleting from `SessionDetailScreen` updates `SessionsScreen`.