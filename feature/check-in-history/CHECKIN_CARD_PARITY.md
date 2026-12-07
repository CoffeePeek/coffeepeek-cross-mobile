# Home check-in card parity

Checkpoint: `codex/migration-checkin-card-parity`, based on develop
`f276b38aa3a02d79a04605d3e02099dae0e86ce7`. Verification date: 2026-12-07.

## Scope and verification plan

Use the same bag/name/roaster/recipe/rating layout in Android feed, profile history
and the Home detail destination. iOS feed/profile already share
`CoffeePeekCheckInCard`; align the adapters so a Home taste score reaches its stars.
Keep the bag's protected snapshot separate from gallery photos. A pending thumbnail
must use the snapshot original, while an absent bag stays absent.

Feed and profile owner menus share their actions and action-sheet presentation.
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
- Community: 151 tests; check-in history: 95; Home data: 41; Home presentation: 105.
  All 392 executed with zero failures/errors/skips, including new menu parity,
  visibility concurrency/account replacement and bag-photo fallback cases.
- Function body limits passed with 121 recorded entries and zero new violations.
- iOS tooling: 55 cases, zero failures, six platform-dependent skips. The first
  sandbox run retained three Git Bash permission failures; the unrestricted retry
  passed. These tooling tests do not compile SwiftUI or execute native app tests.
- Full Android assembly, application DI tests and affected lint are recorded in the
  local `.coffeepeek-harness` logs as they complete.
- Xcode/Apple SDK and iOS Simulator are unavailable on this Windows host. Native
  compilation/linking and manual device review are pending; no installation,
  TestFlight upload or live-account mutation has been performed.
- Light/dark previews use injected fake images/state. IDE rendering and device
  visuals have not been observed; Studio MCP is unavailable in this session.

The harness plan records the exact changed-file fingerprint. Its POSIX runner and
macOS checks cannot be treated as passed on Windows; equivalent Windows Gradle
commands retain their logs separately. The IDE checkout identity remains unverified.
