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
The catalog retains city context and includes global picks; its only filter is
city (no selected city means global picks); details retain manual place order and never enrich each place with another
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

## Collection card and hero revision — 2026-12-01

The shared design-system `CoffeePeekCollectionCard` now renders personal-profile,
library, editorial feed/catalog cards and the editorial detail hero. Feature
wrappers supply localized text and image slots. The registered native Swift
collection component is reused by the same native surfaces; no Xcode project
registration or new dependency is required.

Title, city/global scope and count sit on the image over a contrast gradient.
The editorial detail body retains its description; the repeated title, geography,
byline and count have been removed from below the cover. The photo reaches the
top edge, has rounded bottom corners, and owns status/cutout-safe back/share
controls. Loading, error and unavailable states retain an accessible back action;
refresh disables sharing. Catalog insets and personal collection actions retain
their existing contracts. Root navigation includes only editorial detail among
routes whose photos render below the status bar.

Verification in the primary Android Studio checkout:
- `:core:design-system:testDebugUnitTest`: 84 tests / 23 suites, zero failures/skips.
- `:feature:collections:impl:testDebugUnitTest`: 110 / 7, zero failures/skips.
- `:feature:discovery:impl:testDebugUnitTest`: 226 / 26, zero failures/skips.
- Total: 420 existing non-UI tests; no new UI/instrumentation/screenshot tests.
- `:composeApp:assembleDirectSandbox`, packaged runtime DEX and isolation checks,
  and `verifyFunctionBodyLimits`: pass, no baseline extension.
- Changed Swift sources: `swiftc -frontend -parse` passes; native registration
  and lifetime contracts: 6/6 pass with Swift/Clang cache under `/tmp`.
- Paired light/dark and large-font previews are provided; they were compiled,
  not visually rendered. Android Studio MCP is unavailable. No app installation,
  Build Variant change, account mutation or live request was made for this revision.
- Full Xcode/UIKit typecheck/link and manual device review of image contrast,
  status/cutout placement, large text, light/dark, scrolling/back and sharing
  remain gates; the Linux Swift parse does not certify those behaviors.

Logs: `/tmp/coffeepeek-editorial-card-ui-build.log` and
`/tmp/coffeepeek-editorial-card-ios-contracts.log`. The earlier verification
record remains intact above. Mobile changes remain local until a requested push.

## In-place catalog and city filter revision — 2026-12-01

User-directed behavior: All expands collections inside the existing Discovery
surface, following the shop/roaster interaction, and Back restores the previous
Discovery context. The catalog offers only city using existing CoffeePeek
sheet/choice components; the separate only-global mode is removed. City requests
still include global picks, while no selected city naturally reads global picks.
Editorial catalog/detail and their feed do not initiate refresh from a pull
gesture. Foreground revalidation, explicit error retry and invalid-cursor reload
remain independent consistency mechanisms.

Verification plan: shared catalog city/page lifecycle, back/reselection/focus
priority and preserved Discovery context; embedded/standalone measured exposure
ownership; JVM unit/contract suites and serial directSandbox assembly with
runtime DEX/isolation/body limits; changed Swift syntax and native registration/
lifetime contracts. No UI/instrumentation/screenshot tests, live-account writes
or Build Variant changes. Manual device and full Xcode review remain separate.
Verification passed in the primary checkout on 2026-12-01:
- Discovery data: 54 tests / 4 suites; Discovery impl: 234 / 27;
  selected root contracts: 128 / 30. Total 416, zero failures/errors/skips.
- Added/updated coverage: repeated landing context without gesture refresh,
  selected/null city requests, hidden catalog lifecycle, local disclosure preserving
  three list scroll positions, Back priority and inline analytics visit ownership.
- `assembleDirectSandbox`, packaged runtime DEX and isolation checks pass.
- `verifyFunctionBodyLimits` passes with 0 new violations; baseline unchanged.
- Changed Swift sources parse; 6 native registration/lifetime contracts pass.
- New inline native catalog session/source is created lazily on first All, remains
  parent-owned across view teardown, and deactivates while hidden/backgrounded.
  The existing Discovery view stays mounted while its editorial feed is inactive.
- Android/Swift source checks are not a manual UI review. Full Xcode/UIKit export,
  typecheck/link and native device review remain unverified, as above.
- No installation, app launch, selected Build Variant change or live-account writes.
  Existing Compose preview and AGP/KMP/coroutine opt-in warnings remain out of scope.

Logs: `/tmp/coffeepeek-editorial-inline-build.log`,
`/tmp/coffeepeek-editorial-inline-body-limits.log`, and
`/tmp/coffeepeek-editorial-ios-revision-{contracts,swift-parse}.log`.
The ordinary shop Discovery refresh behavior is preserved; editorial surfaces no
longer forward or expose that gesture. Foreground/retry/revision invalidation
remain shared session behavior. No push was made.

## Develop / TestFlight publication — 2026-12-01

Published the three mobile commits to develop through the connected GitHub
provider after local HTTPS authentication failed. Published head `0f2d58a7`
has exactly the same tree (`c37089cd8baffae86fff48b752a0abdeae5a3e6a`) as
the verified local `00a2a5b41`; both active checkouts now follow published history.
Unrelated staged deletions and local documentation edits were preserved.

Android CI run `46667972980` initially failed in design-system common metadata:
ShopCard and BrewIcons used an Android-only Preview import. The scoped correction
uses the multiplatform Preview annotation already supplied by this module.
Verification on 2026-12-01: design-system common metadata compilation, Direct Debug
assembly and packaged DEX runtime checks pass; function limits report 122 recorded,
0 new violations. No installation, app launch, automated UI test or device check.
Log: `/tmp/coffeepeek-editorial-release-preview-fix.log`. The earlier failed CI
result is retained above; iOS archive/upload/Apple processing are separate CI gates.

TestFlight run `46668476891` also failed on those same design-system imports.
A subsequent source audit found the same unsupported import in four existing
Shelf/Contributions common UI files; these are corrected without changing UI bodies.
Their individual common metadata tasks, Direct Debug assembly, packaged DEX checks
and function limits all pass (0 new violations), recorded in
`/tmp/coffeepeek-editorial-release-feature-preview-fix.log`.
The broader `composeApp:compileCommonMainKotlinMetadata` attempt first failed in
generated Room constructor expect/actual metadata (`core:database`), before these
feature tasks; that unrelated aggregate-task limitation remains unmodified.
Original failed log: `/tmp/coffeepeek-editorial-release-common-preview-fix.log`.

TestFlight 119 (`46670923419`, build 3522) compiled the sources but stopped at
`linkReleaseFrameworkIosArm64`: `DiscoveryTabEntryImpl` was reported as missing
its abstract `Content` implementation. Both source signatures match. This matches
the Compose compiler default-argument linkage defect documented by JetBrains in
[KT-82808](https://youtrack.jetbrains.com/issue/KT-82808) and the iOS report
[CMP-9841](https://youtrack.jetbrains.com/issue/CMP-9841).
Applied the documented workaround only to this failing entry: remove the two
abstract callback defaults. Its production caller already supplies both values.
No cache suppression, compiler upgrade, UI change or partial-linkage guard change.
Local verification: Discovery API common metadata, Discovery presentation tests,
root Discovery DI tests, Direct Debug assembly/runtime DEX and function limits pass.
Log: `/tmp/coffeepeek-editorial-release-linkage-fix.log`. Native release linkage
and upload still require the next TestFlight CI attempt; no device/UI tests ran.

TestFlight 120 (`46678532108`, build 3523) passed Kotlin/Native release linkage,
then Swift rejected the existing `ShelfNativeFrameContour: View, Animatable`
conformance because View-inferred MainActor isolation crossed Animatable's
nonisolated interpolation requirement. Make this geometry-only value type
explicitly `nonisolated`; its View.body requirement remains MainActor-isolated.
No animation/drawing/state logic or Xcode registration is changed, and concurrency
checks remain enabled. This follows the nonisolated conformance option in the
[Swift isolation diagnostics](https://docs.swift.org/latest/documentation/diagnostics/conformance-isolation/).
Verification on 2026-12-01: an external portable Swift 6 protocol/isolation probe
reproduces the original conformance error and passes with the corrected value
type under strict concurrency/warnings-as-errors; the changed source parses.
This is not a SwiftUI/UIKit typecheck or UI test. Probe log:
`/tmp/coffeepeek-shelf-animation-isolation-probe.log`. Full archive/upload/Apple
processing remain the next CI gates; no Android code changed in this correction.

TestFlight 121 (`46685175367`, build 3524) passed the conformance correction but
found an actor-isolated theme color read inside Canvas's nonisolated renderer.
The first Swift correction was incomplete: mark the view body explicitly
MainActor and capture the immutable accent value before constructing Canvas.
The geometry/interpolation value remains nonisolated, with no unchecked
conformance or suppressed concurrency checks. A stricter portable Swift 6 probe
with an actor-isolated style and Sendable renderer reproduces the original color
error and passes after this correction; the actual source parses. Log:
`/tmp/coffeepeek-shelf-animation-color-probe.log`. This remains a compiler probe,
not an SDK/UI test. Fresh public Actions reads are used for subsequent status
checks after polling returned state older than the failure's logged timestamp.

TestFlight 122 (`46695404176`, build 3525) successfully archived the complete
SwiftUI/Kotlin app and passed archive configuration/signature checks. Apple then
rejected upload because approved version 2.0.1 is closed to new submissions.
Advance the shared marketing version to 2.0.2; Android and iOS continue to read
the same source of truth, without changing server version policy or main.
Verification: all 5 release-versioning contracts pass; Direct Debug assembly and
packaged DEX checks pass, and merged manifest reports `2.0.2-debug`. Log:
`/tmp/coffeepeek-editorial-release-202-version-build.log`. The local dirty-source
verification used commit 0239d65e + the version edit (build code 3525); the next
committed TestFlight upload gets its own incremented build number. Manual device
review remains unperformed. Missing third-party MapLibre/ONNX dSYMs were upload
warnings, separate from Apple's blocking version-train rejection.

## iOS review corrections — 2026-12-02

TestFlight run `46702120148`, attempt 2, completed successfully for source
`329c6111af2bd69e360f1dcb9a834e74f7b010e3`, version 2.0.2 (3526).
The first attempt was not acquired by a hosted runner; retrying that job succeeded.
The user's subsequent iPhone screenshots are the input for these corrections.

Verification plan: preserve native tab/navigation ownership, collection exposure,
city selection and favorite actions; change presentation only. Compile shared
design-system/Discovery metadata, execute their unit suites, assemble Direct Debug
with packaged DEX checks, run function limits and existing native registration/
lifetime contracts. Device rendering, scroll behavior and full SwiftUI SDK
typechecking remain separate gates.

- Discovery now extends underneath the native floating tab bar. Inline collection
  bottom clearance is inside scroll content, rather than a reserved opaque strip
  below the entire screen. The native tab bar itself is unchanged.
- The iOS city selector reuses Discovery's glass filter capsule with a location
  symbol and disclosure indicator; its existing city sheet/actions remain intact.
- Remove the standalone city after each iOS shop. The editorial shop note is
  rendered inside the existing native/shared shop card, through an optional text
  parameter; other consumers keep their existing appearance. No data calls added.
- The detail photo and back/share controls form one explicit scroll item. Only
  the initial loading/unavailable state retains an independent back control.
- Colocated light/dark previews cover notes and narrow/large-text city controls.

Verified in the Android Studio checkout on base `329c6111a` + these changes:
84 design-system and 234 Discovery tests passed (318 total; no failures/skips);
both common metadata tasks and Direct Debug APK assembly/runtime DEX checks passed.
Function limits: 122 recorded, 0 new. Build log:
`/tmp/coffeepeek-editorial-ios-polish-2026-12-02-build.log`.
All three changed Swift files parse; 6 native registration/lifetime contracts pass
(`/tmp/coffeepeek-editorial-ios-polish-2026-12-02-native.log`). An initial lifetime
test invocation failed because its Swift compiler cache used a read-only default
directory; rerunning with the writable module-cache environment passed.
No device installation, app UI tests, live-account writes or IDE rendering ran.
Full Xcode build and manual iPhone light/dark/scroll review remain unperformed for
this correction; the earlier successful TestFlight predates it.

### Shop metadata on the cover — 2026-12-02

Owner review requested the shop name/address/kind/open status on the photograph
with darkening, and the chevron at the card's bottom right. The existing shared
`CoffeePeekShopCard` and native `DiscoveryShopCard` now expose a presentation-only
`detailsOnPhoto` option used by editorial places. The description stays in the
card below the photo; its row aligns the chevron at the bottom right. Rating and
favorite remain at the top. Existing brew methods/roaster logos are retained in
the lower content, using the same supplied data and actions. Other call sites
retain their current layout through the default option.

The caption uses white text and a black gradient; open/closed text remains
explicit, with a colored indicator. The photo's height grows with its contents
instead of letting large captions collide with favorite/rating controls. Native
favorite remains a separate button, outside the shop-opening button. Analytics,
image loading, routing and favorite writes keep their existing ownership.
Updated paired light/dark and narrow large-text previews remain beside the cards.

Verification on source `329c6111a` + the local corrections: common metadata tasks,
Direct Debug assembly and packaged DEX checks pass; 84 design-system + 234
Discovery tests pass with no failures/skips. Function limits: 122 recorded, 0 new.
Log: `/tmp/coffeepeek-editorial-photo-card-2026-12-02-build.log`. Both changed Swift
files parse; 6 native registration/lifetime contracts pass (log with the same
prefix and `-native.log`). Full Xcode SDK typechecking and manual light/dark,
large-text, favorite/open/cancel and empty-description review remain device gates.
No device app run, live writes, new UI tests, IDE rendering or TestFlight upload
was performed. Corrections stay uncommitted in the main Android Studio checkout
so the owner can inspect them in Changes before rebuilding.

### Card alignment and empty lower content — 2026-12-02

Owner follow-up: place kind at the right, above open/closed status; remove the
empty lower surface when there is no description; slightly increase photo height.
Shared and native editorial cards now use that trailing kind/status column. At
large font sizes the column stays trailing below the main name/address content,
so it cannot squeeze or overlap those labels. Price/tag data remains visible.

The lower block is emitted only for actual note/brew-method/roaster content. A
card without any lower content ends at its rounded photograph; its chevron moves
onto the photo at the bottom right. The base photo aspect ratio changes from 2
to 1.7 (about 18% taller at equal width), retaining intrinsic growth for large
captions. Paired light/dark no-description previews were added to both card files.
Favorite, open-shop actions, data loading and other card layouts are unchanged.

Verification on `329c6111a` + all local corrections: common metadata, Direct Debug
APK/runtime DEX and function limits pass (122 recorded, 0 new). 84 design-system
and 234 Discovery tests pass with no failures/skips. Log:
`/tmp/coffeepeek-editorial-card-refinement-2026-12-02-build.log`. Native Swift source
parses; 6 existing registration/lifetime contracts pass (matching `-native.log`).
No device/IDE visual review, app UI tests, live writes, full Xcode SDK build or
TestFlight upload ran. The owner's Android screenshots document the pre-fix
alignment/empty-block issue; new rendering still requires their manual rebuild.
All corrections remain unstaged in the main Android Studio checkout.

Latest owner review (2026-12-02) removes kind and chevron from editorial shop
cards on both platforms, superseding their placement above. Open/closed status
remains trailing; note text now uses the full lower width. No empty lower block
is restored, and photo height/open/favorite actions are preserved. Existing
colocated light/dark, large-text and no-description previews use the updated UI.
Shared metadata, Direct Debug APK/DEX, 318 unit tests and function limits pass
(122 recorded, 0 new); Swift parses and 6 native contracts pass. Logs:
`/tmp/coffeepeek-editorial-card-simplification-2026-12-02-{build,native}.log`.
No device/IDE rendering or full Xcode SDK verification ran; edits stay in Changes.

Subsequent owner review limits darkening to the bottom caption. Shared/native
cards now draw the scrim behind measured name/address/status content, with a
24-point fade above it; the rest of the photo has no full-cover overlay. Caption
size, photo height and actions remain unchanged. Existing paired previews cover
both themes, large text and no description. Shared metadata, Android APK/DEX,
318 unit tests and function limits pass (122 recorded, 0 new); Swift parses and
6 native contracts pass. Logs:
`/tmp/coffeepeek-editorial-caption-shade-2026-12-02-{build,native}.log`.
Visual/device and full Xcode SDK checks remain unperformed. Changes stay local.
