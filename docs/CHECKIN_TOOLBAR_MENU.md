# Check-in toolbar menu — 2026-12-02

Base: develop fb5ba5029fe78669f2417491f70c346768dc3094.
Primary Studio checkout; branch codex/migration-checkin-toolbar-menu.

Plan: move the existing post overflow menu from the author row to the top bar
on the full check-in detail destination. Keep the feed/profile card menu and
all permission, account, mutation, sharing, reporting and analytics callbacks.
Android uses the existing design-system top-bar actions and action menu.
Native iOS uses the destination navigation item and the same feature menu/actions;
shared cards hide their own menu only in the full detail view.

Verification: Android directDebug assembly with packaged DEX checks, Community
unit contracts and shared metadata, function limits; Swift parsing and existing
portable iOS contracts. No new UI/instrumentation tests, app run/install, Studio
variant change or live writes. Full iOS SDK/device and preview rendering remain
separate gates.

## Result

The full Community post screen now renders the existing PostMenu in top-bar
actions and hides its card-header counterpart. Feed/profile default card menus
are unchanged; item availability, busy state, account guards, analytics and
callbacks retain their existing feature owners. PostMenu was extracted into its
own component file with paired light/dark previews.

Native iOS full detail hides the shared card's menu and shows the same allowed
items in its navigation item, refreshed from feature state and cleared when
access is revoked. The Home route uses a SwiftUI header: its new trailing slot
shows the same shared menu renderer, observing the same guarded detail owner.
The existing header retains its 44-point placeholder when no trailing view is
supplied. Other callers keep their previous behavior. Both header variants have
colocated light/dark previews with fake actions; previews were not rendered here.

Verified 2026-12-02 on this local working tree:
- Android directDebug assembly PASS in 19s, including packaged DEX runtime-class
  checks. Community common metadata compiled; 109 Community impl unit tests,
  zero failures/errors/skips. Gradle serial, JDK 17, max 6 workers.
- Function body limits PASS: 121 recorded, zero new; baseline unchanged.
- Changed Swift files pass frontend parsing. All 54 existing portable iOS tooling
  contracts passed. No full SwiftUI/UIKit SDK build or physical iOS check ran.
- `git diff --check` passes. No UI/instrumentation/screenshot tests were added or
  run, no live writes, no app deployment or Studio variant switch.

Logs stay outside tracked sources under /tmp/coffeepeek-checkin-toolbar-menu-*.
The checks used the primary Studio project and did not publish a build or
start TestFlight. Subsequent develop publication uses this verified source.
