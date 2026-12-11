# Coffee shelf

## Arrival mark, form chips, photo tools and camera targets — 2026-12-10

Native iOS now marks an arriving bag like Android: a 2 pt accent outline and the
"НОВАЯ" badge on the fitted card itself instead of a tint over the whole slot.
Its weight/grind/roast choices use the app's single-choice chips (as in check-in,
"1 кг" instead of a wrapped "1000 г"). On both platforms the compare, boundary and
retake tools now sit in a row under the review photo; none overlays it.

Every iOS camera control is a 48 pt target whose backdrop belongs to the button
label (plain-style buttons previously reacted only on the glyph/text). The shutter
dims until the camera runs; while a shot is taken the loader circles the shutter
and the hint reads "Не двигайте телефон" instead of an unlabeled centre loader.
A shot AVFoundation drops without a photo now ends through its final callback or a
10 s timeout, re-enabling the shutter with the photo-failure message.

The endless camera spinner (TestFlight build 3560) had a different root cause: the
native camera publishes Compose snapshot state through `snapshotFlow`, but iOS no
longer hosts any Compose view, so Compose's global snapshot manager never applied
those writes and SwiftUI kept the first "Starting" value. The camera observer now
applies global snapshot writes itself while it is collected.

Android shelf compile and iOS Kotlin klib compile are checked; Swift was not
compiled on this host and no device/visual check was performed.

## Monitor strip at the lower edge and processing outline — 2026-12-09

A final appearance check refines an overextended lower edge: compare its inner
colour with the other three pouch rims, require a coherent reference, real edge
support and a clear score gain. Only a bounded inward correction is allowed;
no uniform inset or change to a manual frame is applied. Unclear/flat borders
are left unchanged. This common code also runs on iOS.

The post-alignment spinner is removed. Dash phase moves continuously around the
found contour and fold strokes while processing; reduced-motion mode keeps the
outline static. Android and native SwiftUI use the same24-unit/1.2-second rhythm.

A local diagnostic on the supplied full-resolution photo with a deliberately
approximate overextended mask moved its lower line from0.795 to0.7404 of image
height. This validates photographic evidence for that candidate, not an actual
ML Kit inference or phone acceptance. No user images/diagnostic masks are tracked
or uploaded. Synthetic wrong-mask, true-edge, flat-photo and integrated front-fit
regressions cover the behaviour. Device ML Kit and native iOS builds remain
separate verification gates; manual boundary adjustment stays available.

## Photo review, crop gestures and automatic label fill — 2026-12-09

The crop editor fills the available screen, initially zooms/centres the selected
pack, supports pinch zoom/pan and double-tap reset, and keeps saved corners in
source-normalized coordinates. Photo/outline/drag use the same transform. Native
iOS follows the same interaction. Android now uses the same tested perspective
sampler as iOS, including stable sampling near an integer downscale factor.

The reveal animation is local to the photograph; root/window flight offsets and
their overlay have been removed. Compare and boundary tools stay beside the photo,
retake overlays it. Review advice is a transient entry notification instead of a
permanent yellow card. Switching comparison never changes the saved image.

Globally dim output is gently brightened without inventing image details; bright
printing on dark packaging prevents false dark-image classification. Original
mode stays untouched. Optional edge repair now prepares/applies automatically;
a failed/unavailable model retains the basic image. Android preview luminance and
iOS camera exposure heuristics suggest enabling the torch; only a user tap enables
it. These heuristics and the gesture layout still require phone review.

Coffee/roaster suggestions share a bounded row style, keyboard-safe scrolling,
debounced search and stale-query guards. Coffee lists can fetch further pages. Choosing a roaster scopes coffee search and
pagination to its public catalogue slug, including an empty coffee query. Editing
or clearing the selected roaster resets that scope and old results. Both native
iOS and shared UI show a localized roaster-search placeholder.
OCR fills empty form fields automatically and opens matching catalogue suggestions;
it never selects a catalogue link without the owner's tap or overwrites edits
made while recognition was running. Ambiguous values stay empty. Name extraction
currently relies on origin/country lines or explicit name labels; full catalogue
roaster names and explicit roaster lines are preferred. It does not understand
every packaging design semantically.

OCR uses the original selected region at up to 1800px, before shelf thumbnail
compression or neural repair. iOS uses Vision; Android uses Tesseract4Android4.9.0
and pinned tessdata_fast4.1.0 Russian/English models (7,974,826 bytes combined),
lazily downloaded with size/SHA-256 checks and temporary cleanup. Neither source
photos nor extracted text are uploaded. Sandbox disables OCR model downloads.
Manual entry/saving remains available when OCR fails.

Verification receipts are local under /tmp/coffeepeek-ocr. Android JVM contracts,
Debug/Sandbox assembly, DEX/runtime, Sandbox isolation, function limits and lint
are checked. Swift syntax, isolated Vision/AVFoundation API frontend checks and
portable iOS tooling are separate from a full Xcode link. No device install,
manual visual/gesture check or real-camera OCR acceptance was performed.

## Independent subject selection on Android

ML Kit now requests individual subject confidence masks only. The previous
foreground mask combined people, hands and objects before fitting; desktop
U2-Net-p checks did not certify that native path. Each SDK subject is copied
using its own width, height and top-left origin into upright photo coordinates
before the native client closes. Bounds, mask values and memory failures are
checked. An empty subject list does not fall back to the combined foreground.

The shared pipeline evaluates up to four substantial independent regions,
including detached components from single-mask engines. Valid front geometry,
four-side support and placement determine selection; the largest region no
longer wins automatically. Original/manual/repair behavior remains separate.
The model still identifies general objects, not a trained coffee-pack class;
touching objects may remain merged by the SDK. That case can still require
manual correction. iOS retains its combined Vision mask adapter and uses the
shared region selection; independent Vision instance extraction is not claimed.

Verification: 250 Shelf JVM cases passed (9 domain, 122 data, 119 impl), including
real SDK result/option mapping, offset masks, separate person/bag selection,
empty/malformed masks, single-mask disconnected regions, cancellation and
forwarding through Android recovery. Debug/Sandbox assembly, DEX/runtime,
Sandbox isolation and function limits passed. The first run failed on a raw
Java empty-list test type, corrected to an explicitly typed SDK subject list.
An isolated native frontend check of the updated shared code passed `-Werror`.
The connected Pixel 9 was inspected read-only: installed Debug 2.3.1 (3554)
predates this change; no relevant scanner log remained in the app process.
No new APK was installed, no account data changed, and this new ML Kit path
has not yet been executed on the phone. The latest attachment is a processed
result screenshot and cannot serve as its original input quality benchmark.

## Bag boundary selection follow-up

Fitting now uses RGB channel edges and their orientation instead of luminance
alone or the segmentation outline as evidence of a photographed side. It rejects
off-image corners, scores the weakest side more strongly, keeps up to four
distinct Hough candidates, and deduplicates lines by angle as well as offset.
Border contact is measured for the fitted front, not an adjoining hand/monitor.
Clutter outside that front produces a review hint; it does not prove physical
occlusion. Missing-face, implausible geometry and unreadable-photo checks remain.

Local verification used three supplied original photos, the pinned U2-Net-p model
with ONNX Runtime CPU 1.31.1 and actual Kotlin fitting/warping/quality code. The
three resulting crops were visually reviewed: one accepted, two accepted with an
outside-clutter hint, without the previous broad monitor capture. The finger in
one photo remains without explicit repair. Thin edge/background rims and imperfect
seal alignment remain possible. Inputs, masks, annotated exploration and output
images stay outside tracked sources. This is a desktop diagnostic with resized
photos and matching normalization, not native ML Kit/Vision or phone acceptance.

Shelf JVM suites passed 238 cases (9 domain, 110 data, 119 impl), including colour
boundaries, merged foreground, line deduplication, bounded candidate selection,
border scope and advisory clutter. Debug/Sandbox assembly, packaged DEX/runtime,
Sandbox isolation and function limits passed. A first test incorrectly compared
boxed value-class identity; content comparison fixed that test before the passing
run. The baseline was regenerated with only resolved scanner-related debt removed.
An isolated native frontend check of the updated shared code and Vision adapter
passed with `-Werror`; full Xcode linking and native device execution remain gates.

## Native segmentation stage 2 — 2026-12-07

Current working checkpoint: `codex/migration-shelf-scan-recovery`, based on
develop `8a17618339`. The data layer now supplies a suspending subject-mask port
to the existing local rectification pipeline. Domain and UI expose no platform
ML types. Manual correction, original-photo processing, optional repair and undo
from stage 1 remain available; outputs still use the existing JPEG card contract,
not a transparent natural silhouette.

- Android with available Google Play Services uses ML Kit Subject Segmentation.
  Missing models are prepared in the background on application startup. Readiness
  itself does not construct an inference client: a pinned public module descriptor
  avoids ML Kit's implicit download during client initialization. An SDK contract
  test checks that descriptor when dependencies change. Preparation waits for
  completed installation, handles failure,
  cancellation and timeout, and unregisters late callbacks. Google may finish
  an already requested system download after the app stops waiting.
- Android without available Google Play Services retains the checksum-verified
  4,574,861-byte U2-Net download. Android also switches to that local engine if
  ML Kit's client, readiness, preparation or inference fails, including an invalid
  mask. GMS installation alone does not establish a working native inference
  runtime. The failed engine is skipped for the rest of that application lifetime.
  A missing local model follows the existing automatic preparation flow and retries
  the same selected photo. Cancellation and memory failures never trigger fallback.
  Only failure stage/type and SDK error code are logged locally; exception messages,
  paths, images and account data are excluded. Manual/original remain usable.
- iOS 17+ uses Apple Vision foreground-instance segmentation directly from
  Kotlin/Native, without downloading an application segmenter. Unsupported or
  failed recognition leaves the same manual/original recovery actions available.
- The 28,079,181-byte MI-GAN model is also prefetched; applying repair to a photo
  remains an explicit, reversible action. ONNX Runtime remains bundled for
  repair and Android fallback; this change does not claim
  removal of the runtime or a fixed size for Google's managed module.
- Android Sandbox explicitly disables the platform segmenter and uses local
  model files. Its older `PackScanProbe` bypasses this pipeline and cannot serve
  as evidence of ML Kit quality. xcross now uses Vision for basic scanning while
  keeping ONNX repair disabled.

Startup composition launches the feature preparation contract without delaying
the first screen or waiting for login. DI resolution remains inert. Preparation
checks the actual cache instead of a persisted first-launch flag; bounded retries
cover temporary failures. The add screen automatically awaits a missing model
and continues with the same photo. It shows a loader, not a download decision;
retry appears only after failure. Manual correction and original-photo processing
remain available. Background preparation and inference have separate locks, and
same-model preparation is serialized so screen cancellation cannot stop an
independent startup download or corrupt its partial file.

Native masks must match upright input dimensions and pixel order. ML Kit copies
the confidence buffer before closing its client and retains bitmap/client lifetime
until the actual task completes, even after cancellation. Repeated inference
cannot overlap that task. Vision checks dimensions/format, respects padded rows,
and releases locked buffers. Cancellation prevents stale cards from being
published; already executing native inference is not claimed to stop immediately.

Verification on 2026-12-07: Shelf JVM suites contain 222 passing tests (8 domain,
95 data, 119 impl; zero failures/errors/skips), including 45 new platform-selection,
module-installation, startup/cancellation and shared-mask contracts since stage 1.
Android directSandbox assembly,
packaged DEX/runtime, Sandbox isolation and function-body checks passed (120
recorded, zero new violations). Initial function-body checks found expanded
functions and an abstract-interface parsing issue; cohesive helpers, a separate
interface file and explicit block bodies resolved them without growing the
baseline. A native resource-parity test initially failed after an obsolete-key
cleanup; the still-required progress key was restored. All 57 portable iOS
tooling contracts passed on the subsequent run.

An isolated Kotlin/Native frontend check with real iOS Vision/CoreVideo klibs and
`-Werror` passed for the Vision adapter, codec, shared pipeline, xcross scanner and
mask tests. It used temporary seams for unrelated application types; it is not a
full framework link, Xcode build or execution of the iOS tests. Full macOS/native
checks, same-photo comparisons on Android/iPhone, first-use/offline/module-update
flows, orientations, light/dark, large text, accessibility, camera/gallery and
quality/latency measurements remain acceptance gates. No app installation or
live-account write was performed for this scanner change.

Android follow-up, 2026-12-07: the user reported the generic processing failure
on a physical phone. Native runtime failover now has nine additional JVM
contracts: healthy native execution, failed initialization/readiness/preparation,
bad masks, local-model preparation handoff, cancellation, memory failures and
sanitized diagnostics. Shelf now has 231 passing JVM cases (8 domain, 104 data,
119 impl); Debug and Sandbox assembly/runtime checks and function limits passed.
The first diagnostics test used an SDK exception constructor requiring Android
runtime; it was corrected to exercise message exclusion without that runtime.
The original failing log is retained locally. No phone was connected to ADB, so
the exact device exception and actual post-fix recognition remain unverified.

## Scanner recovery stage 1 — historical verification, 2026-12-07

Before the native-engine replacement above, the default local scan on this
checkpoint only located and rectified the front. It preserves colours
and photographed pixels without generative repair or automatic softening. Only
the 4,574,861-byte segmenter is required. The 28,079,181-byte repair model is
prepared after an explicit enhancement request; the usable base result remains
available for cancellation and undo.

Android Compose and native iOS expose four-corner manual correction and an
original-photo fallback before model preparation and after failed recognition.
Both work without ML models, including the scannerless xcross path. Original
means the full, upright photo without retouching; existing size limits and JPEG
encoding still apply before upload. It does not mean an unchanged HEIC/file.
The form preserves typed metadata, offers a larger source/result comparison,
and confirms discarding work. Photo/form state remains in memory, not a durable
draft. Camera failures render over the camera; Android permanent denial offers
Settings and rechecks access on resume.

Downloads verify the selected model checksum, promote a complete valid partial
file before requesting the network, and retry HTTP 416 once from zero. Geometry
and repaint limits are checked before expensive enhancement. Cancellation is
checked between CPU stages and before publishing results; an already executing
native inference is not claimed to stop immediately. Obsolete results and late
readiness callbacks cannot restart work after confirmed close. The UI shows only
the selected stages and respects reduced motion.

Verification on 2026-12-07: 177 Shelf JVM unit/contract tests passed (8 domain,
62 data, 107 impl; zero failures/errors/skips), including manual/original without
models, invalid corners, download recovery, repair failure/undo/cancel and late
callbacks. Tests use synthetic images/fake networks and do not measure real model
quality. Android directSandbox assembly, packaged DEX/runtime, Sandbox isolation
and function-body checks passed (121 recorded, zero new violations). Swift
frontend parse passed for all eight changed/new Swift files; 56 portable iOS
tooling contracts passed. New screens are registered in Xcode Compile Sources.

Full Xcode build/link and Kotlin/Native tests still require macOS. Real Android
and iPhone camera/gallery, corner alignment across orientations, light/dark,
large text, TalkBack/VoiceOver, reduced motion, offline/resume and first-download
acceptance remain device gates. No app installation, live account write or
actual ML quality/latency benchmark was performed. Blur/exposure assessment,
natural silhouettes, native ML replacement and durable drafts are later work.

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


### iOS bag form design alignment — 2026-12-10

Based on develop `b44df8552`, branch `codex/migration-shelf-ios-form`.
The native form uses the CoffeePeek input surface, Manrope labels, shared action
buttons/chips/navigation and one measured suggestion-row layout for both catalogues.
Coffee/roaster typing, explicit catalogue selection, roaster-scoped pagination,
OCR fill and save commands remain routed through the existing session unchanged.
Next/Done and interactive keyboard dismissal are supported. Suggestions measure
actual content before applying a Dynamic Type-scaled scroll limit. The preview
adapts between photo/tools arrangements. Dates display through shelf localization;
the native calendar is wrapped in CoffeePeek surfaces/actions with cancel support.
Entry advice uses the existing dismissible toast in a screen inset outside scroll.

Verification: Swift frontend syntax parsing and 57 existing portable iOS resource,
registration and tooling contracts passed. Android `assembleDirectDebug` passed
with packaged DEX runtime-class validation; function-body limits passed. Colocated
light/dark form, suggestion,
large-text and shared input previews added/updated; previews were not rendered here.
Full Apple SDK compilation, iPhone light/dark/large-text/keyboard/VoiceOver review
and actual catalogue/save acceptance remain device/macOS gates. No UI automation,
app installation, real-account writes or publication were performed.
