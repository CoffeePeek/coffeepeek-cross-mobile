# Android and iOS audit, 2026-12-25

Source: `feature/map-cleanup` at `58160ee67`. Made with the `ponytail-audit` rules; every fix was then checked against the
ponytail rules (smallest change, fix the shared cause, look at all callers). The audit itself changed no application code; the fixes are listed below.

**What this repo does:** CoffeePeek helps people find coffee shops and roasters, log check-ins, and keep collections and a
home coffee shelf. Android draws its screens with Compose. iOS draws its own Swift screens on top of the same Kotlin logic.
Assumed load: many app users on one live server, one account per phone.

Findings come from reading the code. None was reproduced on a phone.

## Fix status, 2026-12-25

The findings below describe the code before the fixes.

| Finding | Status |
| --- | --- |
| 1, 4, 5, 8, 9, 10, 11 | Fixed in shared or Android code; unit tests cover 4, 5, 8 and 10 |
| 2, 3, 6, 12 | Fixed; compiled for iPhone, not tried on one |
| 7 | The local unsigned iPhone Debug build passes with all fixes; the Xcode check and Kotlin/Native tests still need a run on a Mac |
| 13 | Leaderboard and coffee list deleted; the coffee detail page and picker stay |
| 14 | Unused iOS functions, the old filter controller and `ContentView.swift` deleted |
| 15 | `composeApp` builds the data; `impl` no longer depends on `data` or Ktor |

**Correction to findings 3 and 10.** The sign-out connection never worked on Android either. The app did not install Ktor's
WebSockets plugin, so each attempt failed right after the first request and started again 5 seconds later. The client also never
answered the server's pings, and SignalR servers normally drop a silent client after about 30 seconds. Both are fixed. This means
a forced sign-out can now really happen on both platforms for the first time, so try it against a test server before release.

**Checks after the fixes:** Android unit tests (4,298 results, 0 failures), lint, function limits, Sandbox and Debug builds, and the
Python and build-logic tests pass. The unsigned iPhone Debug app builds on Linux with xcross. Nothing was tried on a phone.

**Finding 5** warns the user instead of blocking a second save. Only a server that accepts an `Idempotency-Key` can rule out duplicates.

## Must fix

1. **Android crashes when an open post disappears** (`feature/community/impl/src/commonMain/kotlin/com/coffeepeek/feature/community/impl/ui/PostScreen.kt:L115-128`)
   - **What this is:** The post page fades from one state to another for 220 ms. During the fade, the old page is still drawn.
   - **Problem:** You delete your own post, or block its author, from the post page. The post becomes empty, but the old page still
     reads it with `state.post!!` ("this is never empty"). The app crashes. The Compose 1.12.1 source confirms the old page gets the new state.
   - **Fix:** Remember the last post and its actions, and draw the fading page from them. Remove both `!!`.
   - **If we skip it:** Deleting a post or blocking an author can close the app.

2. **Tapping a normal push on iPhone only opens the app** (`iosApp/iosApp/CoffeePeekApp.swift:L218-223`)
   - **What this is:** This code runs when the user taps a notification.
   - **Problem:** It leaves early for everything except the check-in streak reminder. A tap on any other notification does not open its target. Android opens it.
   - **Fix:** For other pushes, pass `notificationId` and `userId` to the existing `NotificationOpens.submit`. It is `internal`, so add a
     small public function for Swift. The iOS root already waits for this request. Change the identical copy in `iosXtool` too.
   - **If we skip it:** iPhone users must find the content themselves.

3. **iPhone never listens for "you were signed out"** (`composeApp/src/androidMain/kotlin/com/coffeepeek/admin/CoffeePeekApplication.kt:L54`)
   - **What this is:** `SessionRealtimeManager` keeps a live connection. The server uses it to end a session at once.
   - **Problem:** Its comment says both platforms use it, but only Android starts it. Someone changes their password to lock out a stolen
     iPhone. The iPhone gets no sign-out message and keeps showing the account until a server request fails.
   - **Fix:** Start the same class after Koin (the app's object setup) starts on iOS. About five lines.
   - **If we skip it:** Blocked, deleted or revoked accounts stay visible longer on iPhone, with no reason shown.

4. **"Show on map" leaves Android users on the wrong page** (`composeApp/src/commonMain/kotlin/com/coffeepeek/admin/ui/Navigator.kt:L336`, `L437`, `L854`)
   - **What this is:** These functions close one page and then choose a tab.
   - **Problem:** Open a roaster, then a shop, then "Show on map". Android returns to the roaster page; the map changes underneath.
     "Go to feed" and the returns to history and shelf use the same path. iOS works.
   - **Fix:** Add a `closeAll` flag to `SelectTab`, set only by `openShopOnMap` and `popThenSelectTab`. When set, Android closes everything above
     the main screen. Do not do this for every `SelectTab`: a streak push also sends it and could close an unsaved form. Add one test.
   - **If we skip it:** The button looks broken unless the shop was opened straight from a tab.

5. **Retrying a home check-in can save it twice, on both platforms** (`feature/home-check-in/impl/src/commonMain/kotlin/com/coffeepeek/feature/homecheckin/impl/ui/HomeCheckInEditorViewModel.kt:L349`)
   - **What this is:** Saves a new home coffee check-in.
   - **Problem:** The server saves it, but the reply is lost. The app says "Try again" and sends a second create request with no shared ID.
     Shop check-ins already guard against this. Whether the server removes duplicates is unknown.
   - **Fix:** Best: the server accepts an `Idempotency-Key` (one ID per save, so repeats are ignored). Otherwise copy the shop rule: after a lost
     reply, say the result is unknown and ask the user to check history before retrying. Add one test.
   - **If we skip it:** Bad network can create duplicate entries.

6. **iPhone can lose the login while saving it** (`core/session/src/iosMain/kotlin/com/coffeepeek/core/session/PlatformSessionSecureStore.ios.kt:L54-85`)
   - **What this is:** Stores the login in the Keychain, the iPhone's safe storage.
   - **Problem:** It deletes the old login and then adds the new one. If iOS stops the app between these steps, or the add fails, no login is left.
   - **Fix:** Use `SecItemUpdate`. Use `SecItemAdd` only when no item exists.
   - **If we skip it:** Some users are signed out for no visible reason.

## Should fix

7. **The current branch has not been compiled for iOS** (`.github/workflows/ios-verify.yml`)
   - **What this is:** The automatic check that builds the iPhone app and runs its Kotlin tests.
   - **Problem:** The run for `58160ee67` stopped before compiling: the Java download site (Adoptium) was offline. Two `develop` runs stopped
     because no Mac machine became free. These are service failures, not code errors. But the map change edits Swift files that no build has checked.
   - **Fix:** Run the check again when the services are back. Wait for green before merging. No code change.
   - **If we skip it:** A broken iPhone build can reach `develop`.

8. **An unavailable post stays on screen, on both platforms** (`feature/community/impl/src/commonMain/kotlin/com/coffeepeek/feature/community/impl/post/PostViewModel.kt:L231-233`)
   - **What this is:** Reloads a post when the user returns to it.
   - **Problem:** The server says the post no longer exists. The app records the error but keeps the old post, and both platforms show the post first.
   - **Fix:** Clear `post` when the error is "not found". Do finding 1 first, or this adds a new way to crash. Add one test.
   - **If we skip it:** Users read and react to removed posts.

9. **A failed theme save can crash the app, on both platforms** (`composeApp/src/commonMain/kotlin/com/coffeepeek/admin/theme/ThemeManager.kt:L50-58`)
   - **What this is:** Saves the light or dark theme choice.
   - **Problem:** Nothing catches a database error, for example when storage is full. Also, each tap saves separately, so two quick taps can finish in the wrong order.
   - **Fix:** Save through one queue that keeps only the latest choice, and catch errors except cancellation.
   - **If we skip it:** Rare crashes, or the old theme after a restart.

10. **The live connection retries every 5 seconds forever** (`composeApp/src/commonMain/kotlin/com/coffeepeek/admin/auth/SessionRealtimeManager.kt:L59`)
    - **What this is:** The reconnect wait for the connection in finding 3.
    - **Problem:** If the server goes down, every running Android app calls it every 5 seconds, just as it tries to recover.
    - **Fix:** Double the wait up to 60 seconds and add a small random part. Reset it after a good connection. Do this before finding 3 adds iPhones.
    - **If we skip it:** Outages last longer and phones use more battery.

11. **The Belarusian update text shows extra percent signs on Android** (`feature/app-update/impl/src/commonMain/composeResources/values-be/strings.xml:L10`)
    - **What this is:** The download progress text.
    - **Problem:** The code passes `45%`, and the text adds `%%`. The user sees `45%%%`. English and Russian are correct.
    - **Fix:** Change it to `Загружана %1$s`.
    - **If we skip it:** The text looks broken during every update.

12. **The iPhone coffee shelf is Russian in Belarusian mode** (`iosXtool/CoffeePeek/Sources/CoffeePeek/ShelfNativeScreen.swift:L108`)
    - **What this is:** Loads the shelf texts.
    - **Problem:** There is no Belarusian file, so the code uses Russian on purpose. Android has Belarusian texts.
    - **Fix:** Add `be.lproj/NativeShelf.strings`, reusing the Android translations, and remove the special fallback.
    - **If we skip it:** Belarusian users see two languages in one app.

13. **Two finished features have no way in** (`feature/leaderboard/`, `feature/coffee/impl/src/commonMain/kotlin/com/coffeepeek/feature/coffee/impl/CoffeeListApiImpl.kt`)
    - **What this is:** The leaderboard and the coffee list, with screens, logic and tests.
    - **Problem:** Nothing in either app opens them. The leaderboard was hidden on purpose, but each shared change must still compile and test it.
    - **Fix:** Decide: give them a release date or delete them. Git keeps the code. Keep the coffee detail page, which is used.
    - **If we skip it:** About 1,100 lines keep costing build and review time.

## Nice to have

14. **Old iOS bridge functions are never called** (`iosNativeCommunityContent`, `iosDiscoveryContent`, `iosCheckInShopPickerContent`, `iosOwnershipContent`, `iosRoasterDetailContent`, `iosSettingsContent` in `composeApp/src/iosMain`)
    - **What this is:** Connectors from the time when iOS still used Compose for its main screens.
    - **Problem:** A search finds only their definitions. `iosXtool/.../ContentView.swift` is also unused.
    - **Fix:** Delete them, about 100 lines, once iOS builds work again. More connectors look old but still have references; check those separately.
    - **If we skip it:** New developers may edit code that never runs.

15. **Author blocking exposes network code** (`feature/author-blocking/impl/build.gradle.kts:L14-17`)
    - **What this is:** The screen module for blocked authors.
    - **Problem:** It depends on its own `data` module and passes the Ktor network library to its users. The project rules forbid this, so a network change also rebuilds screen code.
    - **Fix:** Build the repository in `composeApp`, as `feature/leaderboard` does, and remove both dependency lines.
    - **If we skip it:** No user impact; the feature stays harder to change.

## Platform differences that are not bugs

- A home check-in opened from the profile uses its own page on iOS and the shared check-in page on Android.
- iOS keeps one page history per tab. Android keeps one history above all tabs. This is the reason for finding 4.
- Neither platform can change the photos of an existing home check-in.

## Checks run before the fixes

| Check | Result |
| --- | --- |
| Android unit tests (`testDebugUnitTest`, `testDirectDebugUnitTest`) | Passed. 3,496 results on disk, 0 failures; most tasks were cached |
| Function length check, Sandbox build, packaged-class check | Passed |
| Full Android lint suite | Passed |
| Python tool tests (`harness`, `ci`, `release`, `ios`) | Passed, 192 tests |
| iOS build and Kotlin/Native tests | Not run: they need a Mac |

**Verdict:** Android checks are green, but fix the post crash (1) first, then the iPhone push and sign-out gaps (2, 3).

**Lean:** -1,200 lines, -0 dependencies possible.

**Not checked:** any running app on a phone; iOS compilation; the server code; Play-flavour unit tests; speed and memory measurements.
Contributions, collections, business ownership and shelf scanning were only read in part.
