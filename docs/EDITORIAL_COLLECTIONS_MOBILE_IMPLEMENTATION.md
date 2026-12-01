# CoffeePeek editorial collections — mobile implementation

Base: migration tip / develop `96c73a295`, 2026-12-01.
Backend contract: backend main `f7fde7f7`; admin main `9166bcf3`.

## Ownership and scope

The existing Discovery api/domain/data/impl boundaries own editorial collection
reads and presentation. Personal Collections remains the owner of the heart's
existing picker and favorite writes. No new Gradle module or business logic in
application composition is needed.

- Domain: public collection snapshots, ordered places, opaque pages and read contract.
- Data: public HTTP DTOs/mapping, configured-origin images and request failures.
- Impl: independent feed/catalog/detail MVI state, cancellation/generations,
  foreground refresh, revision replacement, favorite state and localized UI.
- Android: Compose entry, existing design-system primitives and paired previews.
- iOS: native SwiftUI rendering of the same feature session, localized rendering
  values and platform lifecycle/image/navigation adapters.
- Composition: DI, two public root routes, `/picks/{slug}`, sharing, analytics
  adapters and an offline Sandbox HTTP fixture.

The home section follows the map and precedes coffee shops. It is absent from
text search, check-in picking and expanded map/roaster content. Empty results hide
the whole section. Editorial failures must not block existing discovery content.
The catalog retains city context, includes global picks and supports a global-only
view; details retain manual place order and never enrich each place with another
shop request.

## Verification plan

1. Public HTTP contracts: city/locale/cursor, relative media, envelope/error mapping,
   nullable hours, cancellation, no personalized flags and no per-shop requests.
2. Shared MVI: late city/account responses, visibility, refresh, cursor/version
   invalidation, 404 cleanup, retry/paging and existing guest/favorite picker.
3. Root contracts: public deep links and navigation, DI, analytics schema/consent
   ownership, Sandbox reads with fixture City/Global/empty/hidden/version changes.
4. Build affected unit suites and `assembleDirectSandbox --max-workers=6`, including
   packaged DEX and isolation checks; verify function body limits without extending
   the baseline. Builds are serialized. No automated UI/instrumentation infrastructure.
5. Inspect available native tooling and execute supported non-UI native checks.
   Distinguish Swift parsing from Kotlin/Native+Xcode compilation/linking.
6. Manual Sandbox review, when a suitable agreed device is available: light/dark,
   long titles/large text, cards and back navigation, sharing/cancel, city switch,
   foreground refresh and accessibility. No live account/camera/network writes.

New Swift child screens stay in existing registered Discovery Swift files; both
SwiftPM and the current explicit Xcode project therefore include them without a
project-format migration. Source checkouts and user-staged changes are isolated.

## Results — 2026-12-01

Source: `codex/migration-editorial-collections-mobile`, based on `96c73a295`.
Environment: Linux, Microsoft JDK 17.0.20.1, Gradle 9.4.1, explicit `--max-workers=6`.
No device installation, app launch, Studio Build Variant change or live-account writes.
ADB inventory is empty. Android Studio MCP is unavailable in this session.

Final serialized verification passed:

| Suite | Executed | Failed / skipped |
| --- | ---: | ---: |
| Discovery data Android/JVM (4 suites) | 54 | 0 / 0 |
| Discovery impl Android/JVM (26 suites) | 226 | 0 / 0 |
| Selected root non-UI contracts (29 suites) | 126 | 0 / 0 |
| Total | 406 | 0 / 0 |

New editorial coverage includes 16 HTTP contracts, 15 MVI regressions, 9 Sandbox
API contracts, public link/share validation, analytics schema and cold/lazy DI
resolution. The root selection contains analytics, app links, Discovery adapters/
bindings and Sandbox editorial HTTP tests; it does not claim all root tests ran.
No automated UI, instrumentation or screenshot tests were added or executed.

`assembleDirectSandbox`, `verifyDirectSandboxRuntimeClasses`,
`verifyDirectSandboxIsolation` and `verifyFunctionBodyLimits` all passed.
The body-limit baseline was not extended. Android Debug production sources also
compiled as a dependency of selected JVM tests, with no Debug deployment.
APK: `composeApp/build/outputs/apk/direct/sandbox/composeApp-direct-sandbox.apk`.
Existing preview deprecations, AGP/KMP compatibility warnings and existing
DiscoveryAdaptersTest coroutine opt-in warnings remain outside this feature.

Original failures retained in local logs: the first Gradle attempt could not
write its lock in the read-only sandbox; elevated execution used the normal
cache. Initial guessed `desktopTest` and `testDirectSandboxUnitTest` tasks do not
exist in this layout; actual JVM tasks are `testDebugUnitTest` (feature) and
`testDirectDebugUnitTest` (app). First body check identified three new over-limit
functions; they were split without baseline additions. Initial data execution
failed JUnit initialization for two inferred non-Unit test functions; both were
fixed, and all 16 now execute. Initial integration compiles caught a preview
lambda arity, a generic test assertion, missing destination Modifier arguments
and a picker assembly argument; corrected before the successful final run.
Peer review additionally fixed unsafe URL parsing and stale city/account/revision
races, with regression cases included in the passing run.

Native verification: `swiftc -frontend -parse` on changed registered Swift files
passes. `tools.ios.test_native_controller_registration` and
`tools.ios.test_native_app_lifetimes` pass (Swift/Clang module cache under `/tmp`):
4 controller
registration checks and 2 native lifetime contracts pass. The first lifetime
invocation failed because default Swift module caches were read-only; a retry
using cache directories under `/tmp` passed. This is syntax/non-UI contract
evidence only. Linux has no Xcode/UIKit SDK, so Kotlin/Native iOS export, full
Swift type checking/linking and simulator/device behavior remain unverified.

Remaining manual gates: directSandbox light/dark, narrow window/large fonts,
VoiceOver/TalkBack, scroll/back/context retention, cancel/share, foreground
hide/republish and favorite picker; Xcode build plus iOS simulator/device review;
explicit live-backend read acceptance and production image lifecycle. Colocated
paired previews are provided; they were compiled, not visually rendered here.
A fake scenario and an assembled APK do not certify those remaining gates.

Final local build log: `/tmp/coffeepeek-editorial-mobile-integration-final.log`.
Earlier failure logs stay outside tracked sources under `/tmp/coffeepeek-editorial-mobile-*`.

Backend main `f7fde7f7` CI/CD and admin main `9166bcf3` validation both finished
successfully. Mobile remains local; it has not been pushed.
