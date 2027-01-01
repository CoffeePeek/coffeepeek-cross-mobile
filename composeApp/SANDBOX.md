# Offline Android Sandbox

Sandbox is a separate application, not a switch inside the production app.
Its package is `com.coffeepeek.sandbox`, its launcher label is **CoffeePeek Sandbox**
and its icon is purple. Production remains `com.coffeepeek` with its existing data.

For choosing between Sandbox and live Debug, Android Studio launch steps and
explicit-device commands, see [Android run modes](ANDROID_RUN_MODES.md). Sandbox
is the default for safe development tests; ordinary Debug is not a fake backend.

Reviewed against Sandbox sources on 2026-12-28. Historical device results are not current acceptance.

Build/select `directSandbox` in Android Studio, or run:

```shell
./gradlew :composeApp:assembleDirectSandbox --max-workers=6
```

APK: `composeApp/build/outputs/apk/direct/sandbox/composeApp-direct-sandbox.apk`.
`playSandbox` is also available; both delivery variants have the same Sandbox
package, so install only the preferred one. Normal debug/release IDs are unchanged.

## What it shows

The app opens on an invented slice of Minsk so that screens look the way guests see them: 12 cafés on real streets, four authors
with posts and profiles, an account with a few weeks of visits, stock photos and an offline map of the city. The purple icon
and the purple **SANDBOX** tab on the screen edge tell it apart from the real app.

- Names, people and texts live in `backend/SandboxCity.kt`; photos and the map in `src/sandbox/assets`, whose README lists
  every source and licence. Only Sandbox packs them.
- `SandboxBackend(wholeCity = false)`, the default in unit tests, keeps the small set that contract tests count: two cafés and one author.
- The leaderboard in `backend/SandboxLeaderboard.kt` is invented too: the account is 20th in its city this month and outside the first
  hundred among everyone. Its people open an empty profile. The panel's «Рейтинг» → «Начало месяца» takes every place away.
- The map is a cut of the real one. Streets of the whole city are there up to zoom 13, closer zoom covers the centre only.
  Rebuild it with `tools/sandbox/build_map_extract.py`.

## Application coverage

- The actual `AppContent`/`Navigator`, session-aware tabs and Android feature
  bindings, not a calendar-only host or a copy of the app screens.
- Local fixtures for discovery/search, shop detail/menu/check-ins, coffee list/
  detail, roasters, Community feed, profile/public activity, favorites and the moderation lists/submissions of Contributions.
- Home CRUD/uploads and Shop creation, favorites add/remove and profile name/
  biography edits use actual repositories and local HTTP state. Private or
  pending visits are not fabricated as public feed entries.
- Coffee: three synthetic coffees (Ethiopia fruity/floral/light with two offers, Kenya fruity/light
  out of stock, Brazil nutty/medium) plus taste/roast filter groups. Search honours query, selected
  taste/roast and "available only"; detail offers have seller links (blocked by the external-app
  guard) and taste-based "similar" coffees. Empty/reset mode returns no coffees or groups.
- Author blocking: a synthetic author (**anya.filter**, `sandbox-friend`) has one public
  visit with a protected-style photo (original plus thumb/feed/detail variants).
  `GET/PUT/DELETE /api/v1/me/blocks` follow the real client contract (cursor pages,
  idempotent writes, self → 400, unknown → 404). Blocking hides that visit from the
  feed and Shop cards while server aggregates (`checkInCount`) stay unchanged;
  `GET /api/Users/sandbox-friend` returns `authorId`/`isBlockedByViewer`. The
  protected photo URL supports ETag revalidation and returns 404 (even with a valid
  validator) while the author is blocked. Write-error/500/offline scenarios apply.
- Tap the **SANDBOX** tab on the right edge to open «Настройки Sandbox». Every row shows what is on now; its page
  explains what the setting affects and what each choice does. After a choice the app reopens on the screen where the
  change is visible (feed failures on «Лента», sign-in failures on the form as a guest) and leaves business mode.
  Special modes are listed on top under «Сейчас включено» with «Вернуть обычный режим», and the tab gets a yellow dot.
  Drag the tab up or down when it covers a real control. Save an open form first: a choice closes it.
- «Список городов» and the two filter failures restart the process, because the app reads these lists once per process.
  Data created in Sandbox is lost then; other choices keep it. «Данные» starts anew on purpose.
- App updates: «Новая версия» chooses what the check answers, «Чем закончится обновление» how the fake delivery ends.
  The top toast and **Настройки → Обновление приложения** show the same step. A successful fake installation returns
  «Новая версия» to «Обновлений нет». Real Google Play and Package Installer screens are not part of this scenario.
- The same modes work as launch extras: `--es sandbox_<setting> <mode>` with `scenario`,
  `discovery`, `feed`, `contributions`, `cities`, `rating`, `auth` or `update` (modes are the enum names in `backend/`), `--ez sandbox_empty true` and
  `--es sandbox_place <screen>` with a name from `SandboxPlace`.
  They are read on a cold start only, and Android may otherwise bring back the old task without them:
  `adb shell "am force-stop com.coffeepeek.sandbox; am start -f 0x10008000 -n com.coffeepeek.sandbox/com.coffeepeek.admin.sandbox.SandboxActivity --es sandbox_feed Failure --es sandbox_place Feed"`.
- Main content and session are in memory; process death/reset restores fixtures.
  Preferences use Sandbox's own Android storage, isolated by its package ID.

## Loyalty

«Зерно и двор» has a program (every seventh drink is free) and the guest already holds five stamps; «Лаборатория вкуса» has none.

- **Guest:** open a check-in at «Зерно и двор» and tap «Сканировать QR». Sandbox has no camera, so a list offers the barista's
  code, the printed one, an expired one, another café's and a foreign QR. The first visit gives the sixth stamp, the next one
  the free drink. The limit between visits lasts a minute instead of three hours.
- **From the system camera:** `adb shell am start -n com.coffeepeek.sandbox/com.coffeepeek.admin.sandbox.SandboxActivity --es sandbox_link
  "'https://coffeepeek.by/coffee-shops/sandbox-cafe?checkin=1&qr=phone'"`. Works for a signed-out guest too: the check-in opens after sign-in.
- **Barista:** Настройки → «Работа в кофейне» shows an invitation from «Вторая чашка». After accepting it, «Показать QR» appears.
- **Owner:** the business tab shows «Показать QR». Two imaginary guests scan the code a few seconds after it appears.
- «Сервер» → «Нет интернета» shows the QR screen without a network. The choice reopens the app, so open «Показать QR» after it.

## Safety boundary

- Variant-only `SandboxApplication`/`SandboxActivity`, not production
  `CoffeePeekApplication.onCreate`. Reuse the existing Koin definitions with
  explicitly replaced HTTP, session, auth and image ports. No real
  credential store, realtime or analytics installation. The root hosts the update prompt
  (`AppUpdatePrompt`) like `App.kt` with update checks enabled, but the versions are fixtures and the
  installer only plays the steps on a timer: nothing is downloaded or installed.
- Manifest removes INTERNET, CAMERA, location, storage, phone and APK-install permissions; production app links
  and MainActivity are absent. Provider authorities use the Sandbox package.
- API URL is `.invalid`; OAuth/analytics configuration is blank/disabled.
- ApiClients uses the injected MockEngine factory for all HTTP clients; feature
  factories receive these same clients. Kamel's default independent HTTP fetcher
  is excluded; both ordinary URL and protected-image requests use the mock client.
  Foreign hosts and unimplemented endpoints
  fail closed; no fallback engine, real token, login or backend deployment.
- Sandbox Kotlin/MockEngine dependencies are variant-only. Normal debug APK
  verification rejects Sandbox/mock-engine DEX definitions. Sandbox assemblies
  verify manifest isolation and required packaged runtime classes automatically.
- Backend contract tests compile that exact transport source as test-only input
  in the ordinary Direct/Play unit tests, without shipping it in live APKs.

## Deliberate limits

The shared photo-picker port hands over the **bundled stock photos** in turn. Camera/gallery launch,
URI decoding are not exercised; no private photos are bundled. Drink cutouts/ML
extraction were retired with develop `fc85f8e5`; Sandbox does not recreate them.
Ordinary photo reservation and upload requests do
exercise the real Home/Shop data layer, but upload bytes stay in memory.

Blocking fixtures cover one author and the contracts above; they do not model
incoming (two-way) blocks, follow removal, pagination beyond one author or the real
server's revision semantics beyond a change counter. Local login is not tied to
block state (blocks reset with the fixtures).

Root destinations are the existing application routes. Route availability does
not imply every remote contract is emulated: moderation decisions, password
recovery email delivery, follow/account-deletion lifecycle and update delivery
are not complete fixtures yet; unsupported calls fail rather than pretending to
save. Local email/password login does not store or transmit either field. OAuth
is disabled. External browsers, map providers and share targets are blocked;
the map draws bundled tiles of Minsk, so other cities stay empty.
Synthetic success/error responses are not evidence of server contract acceptance,
production persistence, permissions, live analytics, moderation or iOS readiness.

Keep test credentials, private images and device logs out of this folder/repository.
Current test layers and remaining manual/live gates are in
[VERIFICATION_FLOW.md](../docs/VERIFICATION_FLOW.md) and each feature README.
Completed checkpoint logs remain in Git history; they do not certify a fresh build.

## Contributions fixtures

`SandboxContributionsBackend` serves `ModerationShops`, `ModerationRoasters` and `ShopChangeRequests` (list `/mine` with status, paging and, for changes,
shop and section filters; create/submit; read and edit of a change request) plus the equipment, bean and shop-tag catalogs the forms read. Submissions live in RAM
and are cleared by «Данные». Choose the fixture with the panel row «Отправленные заявки» or at launch with `--es sandbox_contributions <mode>`:
`Seeded` (default: shops, roasters and changes in every status, a rejected reason, an approved shop that is not published yet), `Paged` (45 more approved items),
`Empty`, `ListFailure` (every list answers 500), `SubmitFailure` (every create, submit and edit is refused with a server message).
Not covered: moderation decisions (a submission stays pending), uploaded photo keys are not checked against the reservation, no real map or location.

## Discovery fixtures

API update (2026-10-26): `POST /api/v1/discovery/search` has been removed with its Gateway route, DTOs and OpenAPI schemas. `GET /api/CoffeeShops` has also been removed entirely, including its check-in picker use. All clients and fixtures now use only `POST /api/v1/coffee-shops/search`: ordinary search omits origin/radius/distance sort, nearby search sends them. GET list requests return 404. Search cards omit coordinates; map selection resolves them from the existing details endpoint.

`SandboxDiscoveryBackend` serves ordinary and nearby shop search (`POST /api/v1/coffee-shops/search`) and the map (`GET /api/Map`). Choose the fixture with the panel row «Поиск и карта» or at launch with
`--es sandbox_discovery <mode>`:
`Seeded` (default: the 12 cafés of `SandboxCity`, the same ones on the map), `Paged` (47 shops in Минск and Брест with types, price levels, ratings, open/new/visited flags, tags, roasters, brew methods, equipment and beans; JSON search
filters, paging, the nearby search sorted by distance and limited to the radius, map content by bounds and filters, two zones with polygons, no clusters), `Truncated` (`Paged` whose map keeps 25 shops and sets `isTruncated`), `Empty`, `SearchFailure` (both
searches answer 500, the map works) and `MapFailure` (the map answers 500, the searches work). Favorite flags follow the favorites of the application backend (the core cafe starts as a favorite); «Вернуть обычный режим» returns the default.
Not covered: shop details for the generated shops (only the cafés of `SandboxCity` have details, opening another one shows the not found state), server-side clusters, location (the device decides), and the query semantics of the real server for lists of ids (here: any of a group, all groups together).

Manual recovery fixtures: `PageFailure` fails the first request for page two and
allows an explicit retry; loading page one rearms it. `RefreshFailure` succeeds
on the first page-one request for each query/filter body, fails the second, then
succeeds on later requests. Page-two reads do not consume that refresh failure.
Switching away from `RefreshFailure` and back resets its attempts. Use Home or
search pull-to-refresh followed by the inline retry to inspect retained cards.

