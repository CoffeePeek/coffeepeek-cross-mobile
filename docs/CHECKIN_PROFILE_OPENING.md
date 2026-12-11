# Profile check-in opening — 2026-12-02

Continue the toolbar checkpoint in the primary Studio checkout, based on develop
fb5ba5029fe78669f2417491f70c346768dc3094. The screenshot's Shop preview sheet and
old Home detail are separate runtime routes, not a styling difference in the feed.

Plan: selecting either Shop or Home history item emits the existing OpenCheckIn
intent, mapped by app composition to the same CheckInDetail route as the feed.
Keep feature boundaries, account-scoped event envelopes, calendar/filter/paging,
inline photo viewer, back restoration and the existing Community writer/menu.
Retire the Shop preview sheet, its selected state/actions and unused profile-only
Home/Shop callbacks when their last consumers disappear. Do not remove Home's
editor or other independent Home detail routes. The removed modal's analytics
suppression is replaced by the existing root full-detail screen/exposure owner.

Verify common History unit contracts for both kinds, invalid IDs, deleted shops,
photo bounds, refresh/filter behavior and account changes. Compile History and
Community metadata plus Android directDebug/packaged DEX and relevant root DI
contracts. No automated UI/instrumentation tests, install/run, Studio variant
switch or live data writes. Manual Android/iOS route/back/large-text and full iOS
SDK checks remain separate gates.

## Result and verification — 2026-12-02

Both history item kinds now emit OpenCheckIn(id) directly. Profile composition
and Community feed composition both map it to Navigator.Screen.CheckInDetail(id).
The card/typography/photos and top-right menu are supplied by the existing
Community detail screen on Android and native iOS; Home editing keeps its existing
Home callback. No new data request implementation or writer was added.

Removed the unused preview sheet/card helpers, selected-modal state/actions and
profile-only Home/Shop navigation callbacks. Kept the shared history timeline,
calendar, photo infrastructure and preview fixture with its remaining card owner.
Existing tests were adapted to direct opening and inline photo contracts rather
than removed; a regression covers identical IDs across Home/Shop source kinds.
Other Home detail/editor routes and ownership remain unchanged.

Verification in the primary Studio checkout, local code over recorded base:
- Android directDebug assembly and packaged DEX runtime-class checks PASS.
  History/Community common metadata compiled. Final Gradle run passed in 11s;
  JDK 17, serial invocations, max 6 workers, no install or app launch.
- 93 History impl unit tests, 109 Community impl tests, 84 selected root
  History/Community DI/session contracts: all passing, zero failures/errors/skips.
  Community's unchanged tests were UP-TO-DATE on the final retry; History/root
  contracts executed. These are unit/non-UI checks, not manual navigation tests.
- Function limits PASS before and after serial baseline regeneration: 121
  recorded, zero new. Generated baseline only shrank 10 entries, no extensions.
- The toolbar's changed native Swift files pass frontend parsing and all 54
  existing portable iOS tooling contracts passed. This shared profile-routing
  change has no new platform-specific writer or Swift code. Full iOS SDK/device,
  native/Android manual route/back, private/rejected records and preview rendering
  remain unverified gates. No live-account writes or automated UI tests ran.
- `git diff --check` passes. Existing Gradle/Compose deprecation warnings remain.

Retained first failure: two tests still asserted the removed modal's preview
fallback. They now assert the existing inline photo policy (explicit unavailable
variants stay unavailable; absent thumbnails use originals), without changing
production photo delivery. The original 22s failure is retained in
/tmp/coffeepeek-profile-checkin-opening-gradle.log; the final passing run is in
/tmp/coffeepeek-profile-checkin-opening-gradle-final.log.

The changes were prepared in the primary Studio project on
codex/migration-checkin-toolbar-menu. Verification did not publish a build,
start TestFlight, deploy an app, switch the Studio variant or mutate an account.
Subsequent develop publication uses the recorded tested source.
