# Home check-ins

Reviewed against `develop` on 2026-11-27. The feature is active on Android and iOS;
older foundation/activation and UI-fix ledgers are superseded by this guide.

## Ownership and entries

`api/domain/data/impl` own Home preparation read/write contracts, validation,
detail/editor MVI, the Shop/Home creation chooser and guest onboarding. Public
entries include `HomeCheckInDetailEntry`, `HomeCheckInEditorEntry`,
`CheckInCreatePickerEntry` and `GuestCheckInOnboardingEntry`. Android uses shared
Compose; iOS uses native editor/detail presentation over the same Kotlin owners.
Application composition owns navigation, the account-bound destination lifetime,
configured transport, photos, brew-method catalogue and analytics adapters.

Global creation and personal-history edit reuse these entries. A destination
retains its draft across its supported recreation and clears private data on
account replacement/final close. A same-account token renewal or recoverable
failure preserves the draft. Pending saves prevent conflicting dismissal or
replacement; accepted saves refresh/close once. Stale results cannot target a
replacement account. The chosen creation flow receives one consent-aware tracker,
so chooser recomposition does not duplicate attempt/start/created events.

The create menu always explains three choices: a coffee shop check-in, a home
check-in and a bag for the shelf. The coffee shop card also offers up to two
places in one tap: the last visited ones, or the nearest ones (10 km) for an
account without visits. They load after the menu is open and never trigger the
location prompt; without them the card leads to the full choice. A new account
sees the same menu once after signing up unless a link is waiting.

## Form and transport contracts

- The backend uses `/api/v1/check-ins/home`, its detail/calendar routes and
  `/api/Photos/check-in` upload preparation. Data owns DTOs, signed upload handling
  and response/error mapping. Signed upload transport is credential-free; it
  does not inherit API authorization headers.
- A create whose answer is lost, broken or 5xx reports `DeliveryUnconfirmed`: the
  entry may already exist, so the editor asks the user to look in their check-ins
  before saving again. A 4xx keeps its own reason. The request carries no
  idempotency key; adding one needs server support.
- Bean selection is mutually exclusive: catalogue slug, supported legacy product
  ID during edit, custom bean name or shelf bag. `HomeCheckInBean` is the narrow
  cross-feature input. A new creation must not submit a legacy product ID.
- The editor supports preparation date/time with offset, brew method, optional
  dose/duration/rating/note and ordered visit photos. Recipe fields are always visible;
  there is no separate drink selector. Editing preserves historical drink metadata.
  `HomePreparationValidation.kt` is the source of limits: note 1000 characters,
  custom bean 250, custom drink 1–100, rating 1–5 and at most five valid,
  nonduplicate image attachments. Date, dose and duration validation is shared.
- Brew methods come from the application `BrewMethodCatalog` adapter under
  `composeApp/.../di/catalog`, not from a nonexistent catalogue feature module.
  Preserve saved methods/options missing from a refreshed catalogue. Existing
  edits cannot replace photos through the current write contract; do not infer
  upload support for edit from the create UI.
- Photos remain ordinary ordered gallery photos. Retired drink-photo ML cutouts,
  extraction/selection/retry/skip steps and extra PNG uploads must not return.
  Preview/detail/original representations use the media contract, not fabricated
  file URLs. [Shelf](../shelf/README.md) has its own scanner capability.
- Known rejections retain editable state. Uncertain delivery is explicit and
  blocks blind repeated submission; the client cannot promise server-wide
  idempotency. Coroutine cancellation is propagated.

## Presentation and lifecycle

Publication controls yield to the keyboard; native notes/numeric accessories,
date selection, photo-source choice and editor use the existing shared platform
ports. Native picker/camera handoffs wait for source-sheet dismissal and retain
their destination owner. Cancelling a picker returns to the form. Delayed source,
photo, success or onboarding callbacks after disposal must be ignored.
Detail edit/delete and saved/unconfirmed actions keep their existing guards.
Native modal host lifetime is independent of incidental SwiftUI recomposition.

## Source and verification

Inspect [API](api/src/commonMain), [validation](domain/src/commonMain),
[transport](data/src/commonMain) and [MVI/native sessions](impl/src/commonMain).
Application history adapters are under `composeApp/.../di/checkinhistory`;
global/native creation adapters are under `composeApp/.../di/homecheckin`.
Native views are under `iosXtool/CoffeePeek/Sources/CoffeePeek/HomeCheckInNative*`.

Unit/contract suites cover validation, read/write mapping, photo delivery,
editor/detail state and native-session lifetime. For code changes execute those
suites, affected app contracts, Android assembly/DEX checks and relevant Native
CI selectors. Manual Sandbox/native acceptance must separately cover both themes,
large text, accessibility, date/time, keyboard/footer, ordered photos, picker
cancel/retake, guest onboarding, modal/back-swipe cancellation, failure recovery
and account replacement during pending work. Real CRUD/upload/analytics acceptance
requires an authorized test setup. This docs review ran no app or device tests.

## Onboarding top inset — 2026-11-30

The shared Android onboarding no longer reserves a separate top safe-area strip
above the pager. The poster can draw behind the status bar; only the close-button
overlay applies the top inset. Horizontal/bottom insets, button targets, existing
paired light/dark previews and onboarding callbacks remain in place.

Verification: base `d5e30ab94`, working change on
`codex/migration-onboarding-top-inset`; `assembleDirectSandbox` and
`verifyFunctionBodyLimits --max-workers=6 --offline` PASS in 40 seconds,
including packaged DEX/runtime and Sandbox isolation. Function limits:
123 recorded, 0 new. `git diff --check` PASS. No unit/contract behavior changed;
no UI/instrumentation tests were added or run. The APK was not installed or
launched; manual light/dark, cutout/status-icon contrast, large-font and modal/back
review remains unverified. Existing unrelated preview deprecation warnings remain.

The native iOS onboarding now also ignores the top container safe area for its
content. An outer safe-area-aware GeometryReader supplies the close button's
original top clearance; bottom/home-indicator protection remains unchanged.
The existing native light/dark, compact and large-text previews render the same
updated screen. Swift frontend syntax and 4 native-controller registration plus
2 portable app-lifetime contracts PASS (2026-11-30). Native Xcode compilation,
preview rendering, notch/status-icon contrast and device acceptance were not run
on this Linux host. The Android verification above remains applicable.

## Android note spelling ([#534](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/534))

The home and coffee-shop check-in notes opt in to Android's configured spelling
service. Underlining is presentation-only. The Android editor disables keyboard
suggestions and autocorrection in these fields. Spelling does not affect save
eligibility.

On 2026-12-20, working changes based on `ff3857df1` built as `directDebug` and
`directSandbox` with packaged DEX checks. All 1,191 JVM tests passed across
app composition, design system, home check-ins, and shop check-ins. Android
lint passed in the initial harness run. The same run reported five function
limit violations outside the changed files, so the Android build and test
retry excluded that task. Xcode verification was stopped during dependency
resolution.

The initial Sandbox 2.5.0 (3653) run stayed on Loading after sign-in. Sandbox now
supplies its in-memory session to the local HTTP client so the username readiness
request can complete. The initial keyboard check also reproduced autocorrection
despite the Compose option. Android now sets the editor flag that disables IME
suggestions for these two fields.

On `smoke35` (API 35) with system spell checking enabled, the normal Sandbox
sign-in opened the main screen. Typing `cofee teh` with the screen keyboard
preserved the misspellings in both check-ins. Visual review confirmed red
underlining in both forms, including the home note in dark theme. Correcting
`cofee` to `coffee` cleared the underline. Both saves showed confirmation and
the profile history displayed the original note text. The repeated Android
builds, packaged DEX and Sandbox isolation checks, 1,191 JVM tests and
design-system lint passed. Kotlin fell back from incremental to full compilation
in the successful run.

On the Pixel 10a (API 37), the enabled Gboard service marked every word in a
Russian note as present in its dictionary. Selecting Russian explicitly,
checking words separately, and repeating the request on the same connection
produced the same result. For notes in the Russian app locale, CoffeePeek now
checks the bundled offline Russian dictionary when Android reports no typos.
The fallback respects the system spell-check setting. The dictionary source
and regeneration instructions are recorded in the packaged spelling notice.

The revised 2.5.0-debug (3654) build was installed in place and the existing
coffee-shop draft was opened through Android Studio MCP. It underlined
`превет`, `милий`, `тваим` and `голасам` in the original phrase.
`что` and `с` had no underline. The draft text and phone settings were
preserved, and the check-in was left unsaved. Android unit tests, design-system
lint, Debug and Sandbox DEX checks, and Sandbox isolation passed.

On 2026-12-21, Sandbox 2.5.0 (3655) on `smoke35` (API 35) displayed a red
wavy line under misspellings while preserving the original text color. Manual
review covered a wrapped note in the home editor in light theme and the
coffee-shop note in dark theme. The notes were left unsaved. Android builds,
packaged DEX and Sandbox isolation checks, design-system lint and JVM tests passed.
