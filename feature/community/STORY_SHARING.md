# Check-in story sharing

Implementation checkpoint: 2026-11-29, integrated into develop via PR #464, with
the single-card refinement delivered directly at the owner's request. This slice adds sharing UI;
it does not change check-in publication, persistence, backend endpoints or moderation.

## Ownership and behavior

Community API exposes display-only story values, localized labels, source liveness
and measured single-card fitting. Community impl maps the existing post, retains public-link
eligibility and the existing share intent analytics, and owns Android presentation.
Native iOS UI lives in `iosXtool`; application composition registers its controller
and adapts the existing protected media/session services. No new Gradle module or
feature-to-feature implementation dependency is introduced.

The existing Share menu opens a four-design carousel: light, light with brew-method
artwork, dark, dark with the same artwork. Both platforms reuse their onboarding
page indicators and 24-point preview corner radius. Photos stay inside the card;
the share heading is centred. Both platforms centre three 66dp/pt yellow actions
with 27dp/pt icons, 28dp/pt gaps and naturally measured, centred single-line
labels. Save results appear in a transient notification overlay,
outside the measured layout, so the preview and actions do not move. Loading and
retry feedback also stays outside that layout. Native iOS reuses its shared
message component; Android uses a feature-owned Material snackbar host.
Each design contains one card. Up to the first two photos retain their source
order; additional photos are omitted. The photo row stays between 360 and 544px
high and is omitted if it cannot fit alongside readable text. Notes use the
remaining measured space at the existing 40px font and end with an ellipsis when
truncated. PNGs use 1080×1920, with a card height capped at 1600px. Save/share uses
the same renderer as the preview. The card shows a larger author/venue heading, one yellow
star with a localized author-rating label and numeric value beside the drink,
then photos, note and wordmark. Long drink labels move below the rating within
two lines; author/title lines are bounded to preserve content space. Feed statistics,
navigation and moderation internals are not
drawn into the export.

Home check-ins retain the original shown shelf-bag snapshot beside the coffee
name and optional roaster, aligned with the author/avatar columns. The bag image
fits its 136x168px slot without cropping and reserves heading space before the
single-card note/photo fit. Only the post's explicit shelfBagCardUrl is used;
hidden bags are not reconstructed from a shelf or catalogue identifier. The
snapshot loads through the existing protected-media service and blocks export
until ready, with the same timeout/retry/revocation behavior as other images.

Android saves directly to MediaStore Images under Pictures/CoffeePeek, without a
file picker or broad photo-library permission (the app minimum is API 31). Pending
images stay hidden until fully written; failures/cancellation remove the pending
entry. iOS asks only for Photos add access when Save is pressed. Instagram receives a local image
via the platform's supported Stories contract and the public app ID, with ordinary
system image sharing as the fallback. More includes the original check-in caption
and link. Android retains the existing attribution-link adapter. A user still
chooses whether to publish in the destination app.

Source/session replacement, content edits, withdrawal, author removal or owner
disposal revoke the preview. Protected pictures use existing grant-aware loaders;
missing images block export with a retry choice. No new HTTP image loader,
analytics SDK, public URL uploader or server-side favorite/history writer is added.

## Verification plan and record

Preserve: public-only share actions, post identity/content, source revocation,
one existing analytics intent per share tap, cancellation and protected-photo access.
Common unit contracts cover measured fitting/truncation, photo limits, gallery publication
failure/cancellation, finite/looping indicators, display mapping and liveness; existing share and native owner suites remain relevant.
Android Debug assembly must include the packaged DEX checks. Xcode must compile the
registered Swift sources and both launchers must register the same factory.

Local Windows record, 2026-11-29:

- Function-body verification passed after staging the initial implementation:
  123 recorded violations, zero new violations; no baseline expansion.
- Native controller registration: 3 tests passed. Presentation config: 4 passed.
- XML/plist parsing passed for Russian/Belarusian resources and usage descriptions.
- First Android attempt stopped on the source-set Gradle DSL; corrected before retry.
  The subsequent online run waited in Gradle HTTP artifact resolution (thread dump
  retained outside tracked sources). Only that agent-started daemon was stopped.
  Offline retry failed because required AndroidX/qrose AARs were absent from cache.
  This is not a passing compilation or unit-test execution record.
- Android compilation/affected unit suites and native iOS type checking remain CI
  gates. Colocated light/dark previews are present; no automated UI/screenshot suite
  was created or run. Studio MCP tools were not available in this session.

Remote record, 2026-11-29, source `499f5f7` (tree `b94ce991`): Android CI #819
passed Direct Debug and Play Debug assembly, packaged runtime checks, Android unit
tests, lint and function limits. iOS verification #847 reached native Swift and
failed at `CommunityStoryModel.swift:57` on ambiguous `greatestFiniteMagnitude`;
the explicit `CGFloat` type fixes this compile error. The original failure log
is retained locally. Kotlin/Native suites continue separately; this compile fix
requires a new exact-head verification. Android delivery now sets its busy flag
before launching work, preventing two taps from starting simultaneous exports.

Manual gates remain: both themes, large text, VoiceOver/TalkBack, small windows,
long names/notes, zero/one/five photos, image failure/retry, back/swipe/dismiss,
account replacement under a preview, cancelled document/Photos access, saved PNG
size/readability, Instagram installed/absent, and successful handoff with a tester.
No device was selected or launched and no production analytics/events were emitted
as a test. Preview exports and external-app publication are not certified by unit
contracts alone. Actual source/build identity and results must be added here after
the remaining checks.

Device installation checkpoint, 2026-11-29 (Europe/Minsk): local source
`28bec8d34665a4452685bac372bb445969ec01c9`, `directSandbox`, package
`com.coffeepeek.sandbox`, version `2.0.1-sandbox` / code `3490`, Pixel 9 / API 37.
The first local assembly stalled while preparing the configuration-cache graph
and was cancelled. The retry with `--no-configuration-cache --max-workers=6`
passed in 5m33s, including runtime DEX-class and Sandbox-isolation checks.
APK SHA-256: `fe36e22039092a5f52ecf9628ebc0b68f6264d87a1940afa96e2c6457346b7f9`.

The installed Sandbox had a different certificate; after explicit owner approval
only that package was removed and the new APK installed successfully. Package
manager confirmed code 3490 and the Sandbox entry Activity. Cold launch returned
OK, with the Sandbox process alive and Activity resumed. This is an installation
and startup smoke check, not verification of PNG saving, Instagram handoff or
the manual visual/accessibility gates above. No real-account actions were used.

iOS verification #850 (`80b67eeb`, 2026-11-29) passed Kotlin/Native suites but
failed Swift compilation at `CoffeePeekNativeStyle.fixedFont`: its UIKit fallback
received `Font.Weight` instead of `UIFont.Weight`. The export fallback now uses
an explicitly typed UIKit weight with the same regular/medium/semibold/bold
mapping. This does not alter the story palette or bundled-font selection. The
full original build log is retained locally; a new macOS build must confirm the
fix, because Windows Swift syntax parsing cannot type-check UIKit.

The complete combined stack `eae254548` passed [iOS verification #852](https://github.com/CoffeePeek/coffeepeek-cross-mobile/actions/runs/46247323227)
on 2026-11-29: Simulator app compilation, binary compatibility and all Kotlin/Native
unit/contract suites, including community. This verifies the UIKit fallback fix
together with the child auth change in PR #465; it is not a manual export or
device-review record. The visual, save/Instagram and real-account gates above remain.

Reference refinement, 2026-11-29: match the owner's supplied share-sheet example
with a large, centred 9:16 preview, portrait photo pair, right-aligned drink row
and CoffeePeek wordmark, three format indicators and equally prominent yellow
delivery actions. Keep Manrope, the existing cream/espresso palette and theme
choice. Scope: community presentation on Compose and native SwiftUI; preserve
pagination, source revocation, image readiness, cancellation and existing delivery.
Verification plan: affected community unit/contract suites, Direct Sandbox assembly
and DEX/isolation checks, function limits, native compilation, then manual Sandbox
light/dark and small-window review. Live accounts and production analytics are not
part of the visual checks.

Owner refinement, 2026-11-29: replace the previous three format choices with the
four-design order above, match onboarding indicators/corners, save directly to the
gallery and add the unnumbered heart opposite the drink. Both platforms use the
existing design-system V60, Aeropress, cup, Cold Brew, Turkish and espresso-machine
artwork for the pattern; no new illustration assets or image service are added.
The earlier reference-only head 6d88e58 passed native Simulator compilation in iOS
verification #853; its remaining Native suites are separate from this revision.
The preceding APK (code 3493) was installed as an in-place signed Sandbox update;
light/dark card composition was manually inspected on Pixel 9. That earlier APK
still used the document picker and does not verify this revision's gallery flow.

Local carousel/gallery checkpoint: community 97 tests and design-system 84 tests
passed; Direct Sandbox assembly, packaged DEX and isolation checks passed in 4m03s.
The initial attempt stopped at one function-size violation in the native label
adapter; removing obsolete template labels resolved it without baseline growth
(123 recorded, zero new). Swift syntax and presentation-config checks passed.
The final carousel also blocks delivery while a swipe animation is settling;
the final combined child build and device gallery review are pending below.

Final combined Android checkpoint, 2026-11-29 (Europe/Minsk): local ecdf1ff21,
remote ff6bedda, source tree 86c463c3. Community 97, design-system 84, auth impl 49
and auth data 42 unit/contract tests passed with zero failures/errors/skips. Final
Direct Sandbox assembly passed in 4m11s, including DEX, isolation and function
limits. Swift syntax parse and four presentation-config tests passed. No automated
UI/instrumentation/screenshot tests were created or run; Studio tools were absent.

Pixel 9 / API 37, explicitly selected and unlocked: installed directSandbox,
com.coffeepeek.sandbox, 2.0.1-sandbox / 3497, as an in-place update from 3493 with the
same signing certificate. APK SHA-256:
c454fba70c8b38d7eae51c09b3ea1bc1c99417554d010309ba5f5471eb850c5c.
No uninstall, data clearing, production account or network write was used. The
package-update overlay delayed the first launch; retry resumed the Sandbox.

Manual inspection confirmed the light patterned card, actual onboarding capsule
indicator, 24-point preview corners, unnumbered yellow heart, right drink/wordmark,
and three yellow actions. Save stayed in the Sandbox sheet and showed success,
without a file/folder picker. The created file exists in Pictures/CoffeePeek; its
pulled PNG was inspected at 1080x1920 RGBA and matched the displayed composition.
This was fake public post data with one photo. During a later attempt to review
the dark carousel page the owner switched apps; that observation was discarded.
The new dark-pattern/portrait-pair, large-text/window, accessibility, source-revocation,
failure/retry and external Instagram handoff device gates remain unverified.
The previous 3493 plain light/dark review does not certify the new patterned themes.

Native verification #854 runs on ff6bedda:
https://github.com/CoffeePeek/coffeepeek-cross-mobile/actions/runs/46258216254.
The earlier reference-only head passed all #853 checks; #854 is required for the
four-design revision and is not yet recorded as a native compile/test pass.

Final owner reference, 2026-11-29: enlarge the avatar and venue title, replace the
five-star/heart treatment with a single author-rating star/value and inline drink,
place photos above the note, and use nine faint, widely spaced brew motifs around
the card. Keep four designs, onboarding carousel/corners and gallery saving.
Both renderers now use the same 76px title, 136px avatar, 40px note, portrait photo
geometry and sparse motif positions. Note pagination reserves 280px for the larger
export font when photos are present; complete text/photos remain preserved.

The #854 native build failed because CoffeePeekPageControl.swift was not part of
the explicit Xcode Compile Sources list. The original full log is retained locally.
The shared control is now in the already-compiled onboarding source, visible to
both callers; its separate unregistered file is removed. A non-UI registration
contract checks that the control definition belongs to the Xcode target. Windows
Swift syntax and all eight native-registration/presentation checks passed. Native
compilation and the new Android visual/export review require the next exact-source
checks; earlier gallery screenshots do not certify this new card arrangement.

Latest reference verification, 2026-11-29 (Europe/Minsk): local 140ba4fd5,
remote 01fe8a222, source tree 62ac0ae3. Community: 97 unit/contract tests passed;
Direct Sandbox assembly, packaged DEX, isolation and function limits passed.
Swift syntax and eight native registration/presentation contracts passed. Native
iOS verification #855 (run 46261729062) passed the Simulator app compilation and
binary-compatibility job; the separate Kotlin/Native suites were still running
when the owner explicitly requested merging without waiting for CI completion.

Pixel 9 / API 37: directSandbox, com.coffeepeek.sandbox, 2.0.1-sandbox / 3499,
updated in place with the same signing certificate. APK SHA-256:
51dc9899c862e42e0f10b22773466e716937e4a9ad93cd2df6dc8c422f4c78a6.
Manual fake-data review covered the latest light-patterned and dark-patterned
cards, author-rating/drink row, photo-before-note layout, sparse motifs and
onboarding indicators/corners. Save stayed in the sheet and wrote a new
1080x1920 RGBA PNG to Pictures/CoffeePeek without a destination picker. The
fixture had one photo; portrait pairs, long-drink fallback, large text/window,
accessibility, failure/retry/revocation and Instagram handoff remain device gates.
No automated UI tests, real-account writes, uninstall or data clearing were used.

Delivery: the owner authorized merging the stack into develop and starting a
TestFlight build without waiting for PR checks. Manual TestFlight dispatch now
allows develop; automatic publication remains main-only. The Meta experiment
defaults off and is not enabled for this story review. Rollback before upload:
cancel the dispatched iOS TestFlight run. After upload, testers can select the
previous valid TestFlight build; no App Store release is requested. Monitor the
workflow archive/upload and Apple processing separately from device acceptance.

Single-card refinement, 2026-11-29 (Europe/Minsk): local executable source
84d7db2b4, remote 5e8e52bd2, tree 0b29bffb. The owner replaced the earlier
pagination requirement: each design now exports one card, omits excess photos
and ellipsizes the note within the measured remaining height. Photo rows shrink
only to 360px before being omitted; title/author/drink line limits keep header
space bounded. Page counters and continuation controls were removed on both
platforms. Full original post content and caption/link remain unchanged.

104 community unit/contract tests passed with zero failures/errors/skips,
including seven single-card contracts for exact fits, photo omission/shrinking,
long notes, whitespace and joined emoji/flags/combining marks. Direct Sandbox
assembly passed in 6m45s, including packaged DEX runtime classes, isolation and
function limits (123 recorded, zero new). Eight native registration/presentation
contracts and Windows Swift syntax parsing passed. Existing coroutine opt-in and
Gradle deprecation warnings remain; no automated UI tests were created or run.

This refinement has no new device review or UIKit compilation result yet; the
earlier Pixel/#855 observations certify the preceding composition only. Native
compilation/export, large text/window, accessibility, failure/retry/revocation and
external Instagram handoff remain separate gates. The owner requested direct
develop publication without a PR; a new TestFlight dispatch is required to
include this refinement instead of the earlier #112 source.

Home-bag and share-panel refinement, 2026-11-29 (Europe/Minsk): local executable
source 9eea0ae14, remote 2800ffb47, tree 82a6fe39. Home cards now retain the
original shown bag snapshot, coffee name and optional roaster. Five additional
contracts cover shown/hidden/blank/unnamed bags, cafe isolation and revocation
when the author changes the shown bag. The single-card fitting rule is retained.

The share panel now uses 44-point yellow actions with 22-point icons. Its side
actions track the actual preview edges; the heading is centred. Save results
are transient overlays rather than rows in the content layout. Loading/retry
feedback also remains outside that layout. Native success feedback reuses
CoffeePeekNativeMessage, announces accessibly and auto-dismisses; saving again
resets it. Paired home-card and saved-notification preview fixtures were added.

109 community unit/contract tests passed with zero failures/errors/skips. All
eight native registration/presentation contracts and Windows Swift syntax passed.
Function limits passed (123 recorded, zero new). The first panel compilation
reported an implicit-receiver width access; capturing the width before the nested
Column fixed it. The next run passed compilation/tests but failed APK packaging
without an underlying cause in its log. A targeted assembly retry with stacktrace
passed in 1m54s, including packaged DEX and Sandbox isolation, without another
source change. Original failure and retry logs remain local, outside tracked files.
Built directSandbox com.coffeepeek.sandbox 2.0.1-sandbox / 3503; APK SHA-256:
c28d2ece031833fa1b826276088bab82ece590d47812ffc0184ca918024dcdcf.

Pixel was not connected, so no new manual device result or rendered-preview
result is claimed. Native UIKit compilation/export, real snapshot appearance,
edge alignment at large text/window sizes, notification stability, accessibility
and external handoff remain device/release gates. Delivery follows the owner's
direct-develop/no-PR instruction and starts a fresh TestFlight build for this head.

Android action alignment, 2026-11-29 (Europe/Minsk), based on develop `f13281329`:
the owner requested centred labels and a centred group of three 66dp delivery
buttons with 24dp gaps. The action row now uses the sheet's available width rather
than the narrower poster width, so its 246dp group fits a 320dp window with the
existing horizontal padding. Wrapped labels stay centred beneath their buttons.
Preview fitting rules, source/session guards, analytics and delivery callbacks remain
unchanged; native iOS presentation is outside this Android refinement.

Verification plan: existing Community unit/contract tests, Direct Sandbox APK
assembly with packaged DEX/isolation checks, and function-body limits. Existing
colocated light/dark previews exercise the updated actions. The owner will run
Android manually after the local change; no push, installation or launch is part
of this checkpoint. Manual gates include light/dark, 320dp width, larger font
sizes, centred multiline labels and all three delivery actions.

Local verification: develop base `f13281329` plus the local UI diff on
`codex/migration-community-share-alignment`. Community: 109 unit/contract tests
passed, zero failures/errors/skips. Direct Sandbox assembly passed in 3m41s,
including packaged runtime DEX classes and Sandbox isolation. Function limits:
123 recorded, zero new. The initial online attempt was cancelled while waiting
in Gradle HTTP resolution; the offline retry failed because
`kotlin-stdlib-jdk8:1.9.0` was missing from cache. A subsequent online retry with
bounded HTTP timeouts passed; original diagnostics remain local and untracked.

Built `com.coffeepeek.sandbox`, `2.0.1-sandbox` / `3512`; APK SHA-256:
`6af438f4c4d8b05a4149e96056122d5c07c4b9dcc9f7833379ac2ef5b6bd5671`.
Existing AGP/KMP deprecation warnings remain. Studio MCP was unavailable, so the
colocated previews were not rendered. No device was selected, installed or
launched; manual visual/accessibility and delivery checks remain for the owner.

Owner size refinement, 2026-11-29: increase Android delivery icons from 22dp to
27dp and gaps from 24dp to 28dp. Buttons remain 66dp; the centred group is now
254dp wide and still fits the 280dp content area of a 320dp window. Preserve the
centred labels, callbacks and source/session guards. Verification: incremental
Direct Sandbox assembly with packaged DEX/isolation and function-body checks;
the preceding 109-test record applies to the earlier icon/gap sizes. Manual
appearance remains for the owner's Android run; no push or device launch.

The size refinement passed incremental Direct Sandbox assembly in 13s, including
packaged DEX/isolation and function limits (123 recorded, zero new). Same local
branch/base and Sandbox version as above; APK SHA-256:
`fad2d9bfdf055b5d05be1b236603fe36cdbdb1c96b6ba325a562778c8cd5c8f4`.
No unit rerun or device review was performed for this dimension-only adjustment.

Owner screenshot regression, 2026-11-29: the Android Save label wrapped inside
the fixed 66dp action column ("Сохрани" / "ть"). Labels now measure their natural
width and remain centred over the fixed-size buttons without soft wrapping.
The 66dp buttons, 27dp icons, 28dp gaps and delivery behavior are unchanged.
Paired light/dark label previews cover a 320dp window at 1.3 font scale. Local
Manrope font metrics put "Сохранить" at about 77.6dp at the normal 15sp size,
which explains why the previous 66dp text constraint failed; this is a font
measurement, not a rendered-device acceptance result. Verification: incremental
Direct Sandbox assembly, packaged DEX/isolation, function limits and diff checks.
The owner will review the updated appearance on Android. Extreme font scales,
where adjacent natural-width labels may overlap, remain a manual review gate.

The label fix passed incremental Direct Sandbox assembly in 11s, including
packaged DEX/isolation and function limits (123 recorded, zero new). Same local
branch/base and Sandbox version as above; APK SHA-256:
`f3c85a45e5c18a9f9e3dc09f9e8fd4810559658043ba65295b19ee4ca1ec1e6c`.
Previews are present but were not rendered; the supplied screenshot records the
original failure, not acceptance of this fix. No unit rerun, push, installation
or device launch was performed.

iOS parity follow-up, 2026-11-29: apply the same action geometry to the active
SwiftUI story screen: 66pt buttons, 27pt icons and 28pt gaps in a centred 254pt
group independent of preview width. Labels use their natural single-line width
and stay centred above the unchanged delivery callbacks; the Instagram drawing
scales uniformly to retain its proportions. Existing light/dark previews remain,
with additional 320pt large-text variants. Source/session guards, image rendering,
readiness/busy handling, messages and destination behavior are unchanged.

Verification plan: Swift syntax parsing and existing non-UI native-controller
registration/presentation contracts. No Xcode/iOS SDK is available on this Linux
host, so native type checking, rendered previews and device review remain gates.
The Android APK results above do not certify this new SwiftUI change. No push,
TestFlight dispatch or app/device launch is part of this follow-up.

Local result: Swift 6.4 syntax parsing passed for `CommunityStoryScreen.swift`;
four native-controller registration and four presentation-config contracts passed
(eight total, zero failures). Independent layout review confirmed the fixed
254pt group, natural-width centred labels, preserved callbacks and function-body
limits. These checks do not execute or type-check UIKit/SwiftUI. No native binary
was built and no rendered iOS preview/device result is claimed.

Release publication instruction, 2026-11-29: the owner authorized publishing this
refinement to develop and then main without waiting for CI/CD. The common
`MARKETING_VERSION` is already `2.0.1` in develop; promoting it updates main from
`2.0.0` to `2.0.1`. Build numbers continue to derive from Git history. Five version
contracts and 18 draft-release contracts passed. The native Xcode/device gates
above remain unverified locally; publication does not certify those gates.
