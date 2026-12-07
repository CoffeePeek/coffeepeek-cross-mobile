# Home check-in card parity

Checkpoint: `codex/migration-checkin-card-parity`, based on develop
`f276b38aa3a02d79a04605d3e02099dae0e86ce7`. Verification date: 2026-12-07.

## Scope and verification plan

Use the same bag/name/roaster/recipe/rating layout in Android feed, own/public profile history
and the Home detail destination. iOS feed/profile already share
`CoffeePeekCheckInCard`; align the adapters so a Home taste score reaches its stars.
Keep the bag's protected snapshot separate from gallery photos. A pending thumbnail
must use the snapshot original, while an absent bag stays absent.

Feed and own/public profile menus share canonical post actions and anchored dropdown presentation.
Hiding retains the existing ownership, account lifetime and concurrent-write guards,
and invalidates feed/profile reads after success. No production data is used by tests.
Remove the visible date-clear button in both clients; selecting the same day again
and accessibility hints remain supported.

Verify mapper fallbacks, owner menu parity, visibility writes and account replacement
with unit tests. Compile the Android app and verify packaged DEX classes. Run affected
lint and function limits. SwiftUI/Native linking and manual light/dark device review
remain separate platform gates.

## Local results

- First Gradle attempt could not access the shared wrapper cache in the Windows
  sandbox. Retrying with cache access succeeded.
- Community: 152 tests; check-in history: 95; Home data: 41; Home presentation: 105;
  public profile: 110. All 503 executed with zero failures/errors/skips, including menu parity,
  visibility concurrency/account replacement and bag-photo fallback cases.
- Function body limits passed with 121 recorded entries and zero new violations.
- iOS tooling: 55 cases, zero failures, six platform-dependent skips. The first
  sandbox run retained three Git Bash permission failures; the unrestricted retry
  passed. These tooling tests do not compile SwiftUI or execute native app tests.
- Android Direct Debug assembly, packaged DEX verification and affected lint passed.
  Application DI tests: 811; design-system tests: 86; zero failures/errors/skips.
  Including the feature suites above, 1,400 JVM tests passed. The final reruns
  cover public-profile rendering/actions and localized native presentation values.
- Xcode/Apple SDK and iOS Simulator are unavailable on this Windows host. Native
  compilation/linking and manual device review are pending; no installation,
  TestFlight upload or live-account mutation has been performed.
- Light/dark previews use injected fake images/state. IDE rendering and device
  visuals have not been observed; Studio MCP is unavailable in this session.

The harness plan records the exact changed-file fingerprint. Its POSIX runner fails
on Windows because `fcntl` is unavailable; the retained receipt records that failure.
Its POSIX runner and
macOS checks cannot be treated as passed on Windows; equivalent Windows Gradle
commands retain their logs separately. The IDE checkout identity remains unverified.


## Release 2.3.1 review follow-up

Base: `7e3ecde46d2fcabdd8b4792cd6a9b583d50ddd1a`, branch
`codex/migration-2-3-1-checkin-review`, verified 2026-12-07.

PR #476 findings addressed:

- A failed own-author lookup is tracked and retried with the post. Loading requests
  are deduplicated and responses from an earlier account generation are ignored.
- The Android Home detail retains the saved/custom drink name through the same
  footer primitive used in the feed and the same display-name rule as native details.

The owner requested restoration of the previous dropdown menu. Android feed uses
`CoffeePeekActionMenu` again; native cards use SwiftUI `Menu`. Profile menus retain
canonical permissions and use the same anchored/native dropdown style. Their native
placeholder uses an uncached deferred menu, so mounting a row does not read a post;
opening the menu starts the request. Deferred callbacks complete once on replacement
or disposal. No bottom action sheet is used for check-in action selection.

Android/iOS share marketing version 2.3.1. The built Android metadata reports
`2.3.1-debug`. Selected JVM suites passed: community 156, Home presentation 108,
design system 88 (352 cases, zero failures/errors/skips); release version contracts:
5 passed. Android assembly, packaged DEX checks, affected lint, function body limits
and design-system iOS ARM64 KLIB compilation passed. The first compile failure
(an incorrect retry icon name) and the successful corrected run are retained locally.
Additional Native compilation and final build evidence remain in local harness logs.
Full Xcode/SwiftUI linking and manual device visuals remain separate unverified gates.
