# Coffee shelf

Reviewed against `develop` on 2026-11-27. This guide replaces completed timber,
rail, scanner-label and native activation plans; prior verification is in Git.

## Ownership and entries

Shelf has populated `api/domain/data/impl` boundaries. `ShelfEntry` covers the
owner shelf, add, bag and archive routes; `ShelfProfileEntry` covers public
profile projection. ViewModels own shelf loading/reorder/finish/undo, visibility,
archive paging, scanner/add and bag actions. Composition supplies the account,
media, time-zone, camera, coffee catalogue and brew-history ports.

Android uses feature Compose. Native iOS profile slots and root destinations
use SwiftUI through feature-owned sessions over the same Kotlin ViewModels.
Sessions own their child stores and close subscriptions, camera and pending
work on disposal. Swift renders state; Kotlin retains mutation/scanner policy.

## Current profile presentation

- The owner's Shelf tab displays bags without a repeated shelf heading,
  bag/roaster/weight totals, bag captions or scan CTA. Accessible names and
  open/reorder/finish actions remain. Bags occupy rows of three on glass rails,
  including every returned item rather than only the first row. The old oak
  texture and timber material are retired.
- One glass settings control floats above the root navigation, matching the
  Collections control's placement. It opens visibility settings and the archive
  in one sheet: search, month groups and paging share one scrolling content area.
  Android bounds that sheet to 80% of its modal viewport and skips partial
  expansion. The archive child store exists for the opening and closes with it.
- Selecting an archived bag seeds its handoff before dismissing/navigating; an
  opening consumes only its first navigation event. Restore/delete refresh page
  one for the current query so shifted items remain reachable. Other full-screen
  archive consumers retain their public entry contract.
- Public shelf projection is read-only and respects visibility. Its bounded
  anonymous photo access is separate from private authorized bag images.

## Data, photos and scanner

Data owns `/api/v1/shelf` requests, DTOs, uploads and mapping. Finish, restore,
delete and reorder retain existing explicit writes, duplicate-work protection,
session guards and undo behavior. The add form edits optional metadata before
creation; a separate saved-bag editing UI must not be inferred from a data update
method. Closing settings does not create or modify bags.

Native camera uses the existing AVFoundation session; gallery uses PHPicker.
Retake/cancel preserves destination ownership. Revoked account callbacks cannot
apply selected photos. Scanner preparation, model readiness/download, original
processing and processed-card upload stay in Kotlin. Download progress renders
one percent sign. Scanner cutouts are a shelf capability; do not restore retired
drink-photo extraction in Home/Shop check-ins.

Private/archive covers observe the authorized `IosCatalogueMedia` image stream
and its current scope/photo identity. Cancellation and expiry clear frames;
protected URLs are not handed to a raw anonymous one-shot decoder. Public cards
use the public photo contract. See [media](../../core/media/README.md).

The iOS runtime remains checksum-pinned ONNX Runtime 1.24.2 with local bindings.
Keep the [package guide](data/ShelfOnnxRuntime/README.md) and
[third-party provenance](data/ShelfOnnxRuntime/THIRD_PARTY.md); do not disable TLS
or checksum verification to resolve a download failure.

## Source and verification

Start with [API](api/src/commonMain), [backend/scanner](data/src),
[shared UI and ViewModels](impl/src/commonMain) and [iOS sessions](impl/src/iosMain).
Existing unit/contract suites cover archive paging, handoffs, public projection,
scanner/add, mutation guards and native session disposal. For code changes run
the affected tests, platform compilation and Android DEX/Sandbox isolation checks.

Manual acceptance remains distinct: owner/public/hidden/guest states, empty and
multirow shelves, light/dark and reduced transparency, large text/accessibility,
sheet initial size, search/paging, back/cancel, drag/finish/undo, photos after
expiry/account replacement and native scanner continuity. Use an explicitly
selected Sandbox or authorized test account; this docs review performed no app
run, photo selection, model download, live write or device check.

## Scan intro illustration — 2026-11-30

The photo-to-shelf explanation uses a broad, flat-front coffee pouch with
almost parallel sides, thin neutral outlines, a flat themed fill and a small
yellow coffee-bean accent. The left pouch stays
inside a photo frame; the same pouch stands on a simple shelf line on the right.
Android renders it in the feature Canvas; iOS uses a stateless SwiftUI graphic
in the native boundary. It is an illustration, not a sample scan or acceptance
state. Existing caption resources and a single accessible explanation describe
it. Compose supports Russian/Belarusian; native Shelf strings retain their
existing Russian fallback. Camera/gallery, tips, scanner policy, uploads,
analytics and add/session lifetime are outside this visual change.

Verification plan: compile the affected feature/app, run existing Shelf impl
unit contracts and packaged DEX/Sandbox isolation/function-body checks;
parse changed Swift and verify Xcode native source registration/resource
contracts. Keep paired light/dark and compact previews beside the graphics.
Native rendering/device, font scaling and actual status/permission flows remain
manual gates; no UI/instrumentation or screenshot tests are introduced.

Verification result, 2026-11-30: base `1751c9f03`, working illustration on
`codex/migration-shelf-scan-illustration`. All 89 Shelf impl unit/contract tests
passed (11 suites, no failures/errors/skips). Android `directSandbox` assembly,
packaged DEX/runtime, Sandbox isolation and function-body limits passed in 30 s;
final incremental verification passed in 1 s. Function limits: 123 recorded,
0 new. APK `com.coffeepeek.sandbox`, `2.0.1-sandbox` (3515), SHA-256
`a3261727bb42ea10b4c5a155a09d93fdfa4a877b22cf98c171efb73be6cc1b63`.

Changed Swift sources passed frontend parse; all 54 iOS tooling/portable Swift
contracts passed without skips. Xcode Compile Sources contains the new graphic;
Swift/XcodeProj structural editing retains existing source/package relationships.
Separate SVG illustration previews were inspected in light/dark; they are not
app screenshots or device evidence. `git diff --check` passed. No APK installation,
app launch, camera/gallery selection, scanner/model download or backend write was
performed. Native Xcode compilation and real Android/iOS rendering, font scaling
and accessibility acceptance remain unverified. Existing unrelated build/preview
deprecation warnings were left unchanged.

An additional isolated iOS cross-SDK typecheck attempt stopped before checking
app code because the local SDK could not locate `SwiftShims`. This environment
failure is retained separately from the successful syntax/contract checks;
no full native typecheck or archive is claimed.

Reference correction, 2026-11-30: the owner rejected the first tapered silhouette
and supplied real flat-front coffee bags. Both renderers now use a 92 × 132
local canvas, nearly parallel side edges, rounded upper corners and thin heat
seals across the top/base. The wide triangular folds were removed. The same
photo/frame/arrow/actions remain; the yellow coffee badge stays centered.
The earlier APK hash above records the initial illustration, not this revision.

The corrected Android Sandbox assembly/DEX/isolation and function-body limits
passed in 17 seconds; Swift frontend parse and whitespace checks passed. No new
behavior tests or UI tests were added, and device/native Xcode rendering was
not run. Current corrected APK SHA-256: `66d6c2d733a32716530c598b4bd04875a8e99b1be2d6978a980fda2015d1a90a`.
The standalone corrected SVG preview was inspected against the owner's
silhouette references; it is not an app screenshot.

Minimal-style refinement, 2026-11-30: the owner kept the corrected flat silhouette
and requested the supplied clean outline-diagram style. Both renderers now use
flat theme surfaces, thin neutral outlines and small yellow accents. Kraft
colors, gradients, shadows, wrinkles and crimp detail were removed. The existing
labels, responsive layout, camera/gallery actions and accessibility explanation
remain. Separate light/dark SVG previews were inspected; these are not app UI
screenshots. Android Sandbox assembly/DEX/isolation and function-body limits
passed in 5 s; Swift frontend parse and whitespace checks passed. Device/native
Xcode rendering remains unverified. Current minimal APK SHA-256: `507efed84ab2a7fde844bd511bf05a13419cc987994aaff3962620a41839b67d`.

## Camera framing guide — 2026-11-30

The owner requested a yellow dashed outline matching a whole, upright coffee
pack. The camera guide reuses the accepted flat-front pouch outline, centers
it within the available framing area and preserves its 92:132 aspect ratio.
Screen-space stroke/dash sizes stay 3/14/10 dp or pt with rounded caps. It is a
static framing aid; scanner recognition and its processed-photo boundary remain
owned by the existing Kotlin scanner. There is no new tracking or automatic
capture state. Camera lifecycle, normalized focus coordinates, permission
handling, gallery, torch, shutter and visible instructions keep their contracts.
The guide is decorative and does not intercept taps or add accessibility actions.

Verification plan: compile affected feature/application with Sandbox runtime/DEX
and isolation/function-body checks, parse changed Swift and check new native
source registration. Use paired stateless previews for normal/compact layouts.
Actual camera positioning, bright/dark viewfinder contrast, device permissions
and capture remain device gates; no UI/instrumentation tests are introduced.

Verification result: Android Sandbox assembly/DEX/runtime/isolation passed in
17 s; function limits 123 recorded, 0 new. Swift frontend parse and all 54 iOS
tooling/portable contracts passed without skips. Xcode Compile Sources contains
both new guide/outline files; structured comparison confirms only their 4 new
PBX objects and memberships were added, with all prior project values retained.
Compose Matrix source inspection confirms the translation stays unscaled while
transforming the path, so the centered guide retains screen-space stroke sizes.
The standalone dark-background outline preview was inspected; it is not camera
or device evidence. No app/device, real camera/capture, permission changes,
backend writes, UI/instrumentation tests or native Xcode archive ran.
Current camera-guide APK SHA-256: `b172a69f5282f799f2bc75fb3eb06fa7bc5665d74d22a49e182166be4495763a`.

Camera-control contrast correction, 2026-11-30: the owner screenshot shows the
white close glyph disappearing on the default pale glass background. The
camera-local close control now uses the existing IconButton with glass disabled
and an explicit black 55% scrim; its glyph stays white. The help action uses the
same scrim. Shared design-system defaults, button callbacks, focus/shutter/gallery
and permission behavior are unchanged. Paired light/dark previews cover both
white and black viewfinder backgrounds. Android Sandbox assembly/DEX/isolation
and function-body checks PASS in 8 s, 123 recorded violations/0 new;
`git diff --check` PASS. No automated UI tests or actual device review ran.
Current control-fix APK SHA-256: `ac95355132c6503fb45199dd8347ab66fcab184e5428c794ead0cd145ff6132e`.

Five imagegen contour concepts were produced for owner comparison only: long
dashes, corner brackets, thin continuous line, dotted line, corners with a faint
connecting line. They do not replace the current in-app guide or add runtime
image resources; selecting a concept remains an owner design preference.

## Camera edge-to-edge and fold guides — 2026-12-01

The owner requested removal of the pale top safe-area strip, more space above
the instruction and two fold guides inside a slightly squarer pouch frame.
Android camera now uses the existing feature-owned CoffeePeekFullScreenDialog,
which supplies a full-window viewfinder independently of root-route top padding;
its controls retain system-bar insets and light system icons. Dismiss/back sends
the same CloseCamera action. Other add steps retain their existing route/layout.
The instruction has 12 dp of separation below the toolbar and 16 dp side margins.

The native camera also draws the viewfinder behind container safe areas, with
separate stateless controls using the original top/bottom insets. Focus remains
normalized against the actual full viewfinder; camera start/stop, capture,
gallery and torch callbacks retain their owners/guards. The new native chrome
has paired previews with fake state. The guide now fits a 100:132 viewport;
the accepted pouch silhouette is widened slightly and dashed fold lines run at
24/132 and 118/132 of its local height. Stroke/dash lengths stay in screen units.

Verification: base1751c9f03 plus working Shelf changes; Android Shelf impl tests
89/89 (11 suites, no failures/errors/skips), Sandbox assembly/DEX/isolation and
function limits PASS in 9 s (123 recorded, 0 new). Swift frontend parse and all
54 iOS tooling/portable contracts PASS without skips. Xcode source membership
includes the new camera chrome; structural comparison found only its 2 new
objects/2 memberships, retaining all prior project values. Whitespace checks PASS.
A separate SVG frame preview with the fold lines was inspected; it is not an app
screenshot. No app installation/device run, camera/gallery action, permission
change, backend write, automated UI test or native Xcode archive was performed.
Manual device gates remain: safe-area/system-icon contrast, preview/focus mapping,
back/cancel/gallery continuity, compact/large text and modal placement.
Current APK SHA-256: `f3735386a382063cb116f72e0322441830fa08cfd9554900b690c386427dc57c`.

## Found-object pouch reveal — 2026-12-01

The owner clarified that the requested contour belongs to the found-object
highlight, not the processing indicator. The prior looping contour experiment
was removed. Android retains its original horizontal search beam; native iOS
retains its loader without a new processing overlay. The selected static camera
pouch and its top/base fold lines remain.

When a front is found, the highlight now draws that pouch outline once, then
fades in the two fold lines. Its local geometry is mapped into the scanner's
four corner points, following the found region's position, size and tilt. This
is presentation decoration, not a new segmentation mask. The scanner's actual
coordinates, crop/card output, data flow, stages, peel/landing callbacks and
retake boundary remain unchanged. The photo outside the decorative pouch dims.
The reveal lasts 700 ms and reduced-motion mode shows the finished outline
immediately. Native reveal navigation waits 700 ms rather than 350 ms so a fast
scan can display the complete highlight before opening the form.

Verification plan: geometry unit contracts for rotated/skewed front mapping and
invalid inputs, existing Shelf impl contracts, Android directSandbox assembly
with packaged DEX/isolation and function-body limits; Swift frontend parse,
existing iOS tooling/portable contracts and structured Xcode source rename.
Paired light/dark previews use fake found corners for complete/partial reveal.
No device/app run or automated UI tests; actual photo alignment, outline/dimming
contrast, animation-to-peel continuity, reduce-motion behavior and native Xcode
rendering remain manual device gates.

Verification result: base1751c9f03 plus local Shelf changes; Android directSandbox
assembly/packaged DEX/isolation PASS in 10 s. Shelf impl 92 tests/12 suites PASS
with zero failures/errors/skips, including 3 new non-UI mapping contracts.
Function-body limits PASS (123 recorded, 0 new); whitespace PASS. Existing
unrelated Preview/Gradle deprecation warnings remain. APK identity:
`com.coffeepeek.sandbox`, `2.0.1-sandbox` (3515), SHA-256
`c22d39f0e63bff243761a89b9259df94033925e743f680849a2dee64508d20d9`.

Swift frontend parse and all 54 iOS tooling/portable tests PASS (2.729 s, no
skips, Clang module cache explicitly under `/tmp`). Xcode source membership now
contains ShelfNativeFrameReveal instead of the discarded processing overlay.
Structured PBX comparison confirms only that file reference's name/path changed;
object IDs, source memberships and all other project values were retained.
The standalone vector/GIF final-highlight preview was inspected; it uses a fake
tilted pouch and is not device/app evidence. No app/device installation/run,
real photo/camera/gallery action, backend write, automated UI test or native
Xcode compilation/archive was performed. Verification preceded publication;
the recorded device/native Xcode gates remain pending.
