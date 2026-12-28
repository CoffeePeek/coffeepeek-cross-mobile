# API contract audit: checklist

Mobile app compared with the backend, both at `origin/main` on 2026-12-28. The mobile branch was then merged with `develop`.

- **Mobile branch:** `fix/drop-block-list-gate`
- **Backend branch:** `perf/api-contract-cleanup` (local, no PR yet)
- **Overlapping work:** `codex/mobile-api-optimization`, uncommitted in both repositories. Its items are not repeated here.

Status: ✅ done · ⏸ waiting for the `codex` branch · ❓ needs an owner's decision · ➖ no change needed

## 1. Redundant requests

| # | Point | Status | Change | Regression test | Limitation |
|---|---|---|---|---|---|
| 1 | Block list loaded before feed, shop and profile | ✅ | The wait and its error screen are gone; the server already filters both directions. The first block or unblock now refreshes screens once, not twice. | `AuthorBlockRepositoryTest`: `signingInRequestsNothing…`, `theFirstChangeInvalidatesScreensExactlyOnce` | The first block in a session still reads the existing list, so local hiding stays correct. |
| 2 | Saving a favorite downloads the full shop | ✅ | Writes directly; looks the shop up only when the server answers 404 for a retired address. | `ServerFavoriteBridgesTest`: `savingACurrentAddressWritesOnce…`, `saveResolvesTheServerAddressOfARetiredSlug`; `FavoritesBackendContractTest` | A retired address costs one extra write. |
| 3 | Shop page waits for the viewer's profile | ✅ | Both load in parallel. | `ShopDetailViewModelTest`: `detailsAreRequestedWhileTheViewerIsStillLoading` | – |
| 4 | Own public profile reads favorites twice | ⏸ | – | – | The branch rewrites the same method to return full cards. The cached list has only names and photos, so using it now would lose card details. |
| 5 | Shop check-in list reloads on every return | ✅ | Keeps the loaded list for two minutes, like the shop page. | `ShopCheckInListViewModelTest`: `quickReturnFromAPhoto…` | Changes made elsewhere can take up to two minutes to appear; own writes still refresh at once. |
| 6 | Loyalty join re-reads the program | ✅ | Joining from the app had no caller on either platform. `develop` has since replaced the whole flow with a QR scan at check-in, so nothing of it remains. | – | The backend endpoint stays. |
| 7 | First use of collections reads the list twice | ✅ | The "create default" response supplies the membership. | `SavedCollectionsRepositoryTest`: `serverDefaultEnsureSuppliesTheTargetMembership…` | – |
| 8 | Changing a collection reloads all favorites | ✅ | Creating, renaming and featuring no longer reload them. | `SavedCollectionsRepositoryTest`: `onlyMembershipChangesTellHeartsToReload` | Adding or removing a place still reloads once, because new rows need their details. |

## 2. Additions and caching

| Point | Status | Result |
|---|---|---|
| Cache catalogs and drinks | ✅ | `/api/Catalogs/{cities,beans,equipments,brew-methods,shop-tags}`, `/api/catalogs/drinks` and `/api/menu/drinks` allow 120 s of public caching, like the coffee catalog. Admin routes stay `no-store`. Test: `ResponseCachePolicyTests`. **Limitation:** an admin edit can take up to two minutes to appear, including in the admin drink picker, which reads the public list. |
| Merge the two drink lists | ➖ | They differ on purpose: only the check-in list has "Other". |
| One session-sync request (streak, unread count, push) | ⏸ | The branch rewrites `NotificationPresenter`. Adding the endpoint first would ship a route without a client, which the backend rules forbid. |

## 3. Dead code and fields

| Point | Status | Result |
|---|---|---|
| Review reports, `POST /api/CoffeeShopReviews/{id}/reports` | ✅ | Route, screen parameter, texts and tests removed. The backend had already retired the endpoint and nothing opened the screen. |
| Review photo upload, `POST /api/Photos/review` | ✅ | Removed; it had no callers. |
| `shopTags`, `reviews`, `coffeeFocus`, `volumeMl` | ✅ | Removed; the server never sends them. |
| Public shop menu: `parseError`, `suggestedPriceRange` | ✅ | Always `null` for the public; owner and admin editors still get them. Test: `PublicShopMenuDiagnosticsTests`. |
| Public shop menu: `parseStatus`, `source`, `inputRevision` | ➖ | Kept. The app needs `inputRevision` to suggest menu changes. The other two are non-null contract values and small. |
| Owner's shop: `creatorId`, `moderationId` | ✅ | `null` for owners in every owner response. Test: `SubmitterAndSubmissionAreReturnedToAdministratorsOnly`. |
| Owner's shop list returns the full object | ➖ | Kept. The owner web pages read the same object. |
| Ownership claim: `reviewedByUserId` | ✅ | `null` for the applicant. `currentOwnerUserId` was already hidden, and `applicantUserId` is the reader's own ID. Test: `ApplicantSeesTheDecisionButNotWhoMadeIt`. |
| Roaster counters | ➖ | Kept. **The audit was wrong:** web and mobile both use them. |

## 4. Endpoints: none deleted

Compatibility was checked against the full Git history of the mobile and web repositories. Gateway logs were not available.

| Endpoint | Evidence | Status |
|---|---|---|
| `PATCH /api/Users/me/phone-number` | Never in mobile; web stopped using it on 2026-10-04 | ❓ Best candidate; confirm in gateway logs |
| `GET /api/v1/check-ins/home/stats/{beans,methods}` | In the mobile code from 2026-10-13 to 2026-10-27 | ❓ Old app versions may still call them |
| `PUT /api/{owner,admin}/…/primary-equipment` | Never called by a client, but a documented feature | ❓ Build the screen or retire it |
| `PUT /api/Users/me/password` | Removed from web on 2026-10-04 and from mobile on 2026-11-13 | ❓ Is a change-password screen planned? |
| `GET/PUT /api/v1/me/notifications/preferences` | Never in mobile; web stopped using it on 2026-12-10 | ❓ Product decision |
| `GET /api/CoffeeShops` (API-001) | No current caller | ❓ Confirm the oldest supported app version |

## 5. Contract bugs

| Point | Status |
|---|---|
| Own pending posts missing from the feed | ⏸ In the branch |
| Shop rating summary uses only the 10 latest check-ins | ⏸ In the branch |

## 6. Areas audited afterwards

| Area | Result |
|---|---|
| Attribution | ✅ **New problem, fixed.** `/attribution/capabilities` was requested on every shareable page, even with nothing left to report. Test: `reportedVisitDoesNotAskForCapabilitiesOnEveryPage`. |
| App start | ⏸ **New problem.** `GET /api/Users/me` is read by the username check and again by the profile, because the check discards what it read. The fix touches four files the branch is rewriting. |
| Analytics preference | ➖ A separate request at start. It could join `/api/Users/me`, but consent is deliberately read uncached. |
| App version | ➖ Checked on each return to the app, as `app-version-client.md` requires. |
| "My submissions" lists | ⏸ Mobile reads 5–6 fields; the server sends menus, photos and schedules. The branch adds `view=summary`. |
| Home check-ins | ➖ `drinkPhoto`, `contentRevision` and `photoEditsApplied` are unread by mobile; too small to justify a contract change. |
| Notification inbox | ➖ Every field sent is read. |
| Contribution forms | ➖ Catalogs are kept in memory and shared between forms. |
| Account deletion, profile editing | ➖ Editing uses the cached profile. |
| Search rows | ⏸ The branch changes this contract. |

## 7. Verification

| Check | Result |
|---|---|
| Mobile unit tests, local | 1,644 passed, 0 failed |
| Function length limits | Passed; baseline unchanged |
| Android `directDebug` build, local | Passed |
| Shared Kotlin compiled for iOS, local | Passed for the changed feature modules; the app module needs macOS |
| Android CI | Passed before the merge with `develop` ([run](https://github.com/CoffeePeek/coffeepeek-cross-mobile/actions/runs/52307121330)); the merged code is checked on the pull request |
| iOS CI | The first run found an iOS test still using a removed argument; fixed. The merged code is checked on the pull request |
| Backend tests, local | 3,848 passed, 0 failed, 632 skipped (they need PostgreSQL, RabbitMQ, Redis and MinIO) |
| Backend secret scan | Clean |
| Backend CI | Not run: it starts only for a pull request |

Not measured: real traffic, payload sizes, or behavior on a device.

## 8. Merging with `codex/mobile-api-optimization`

Both branches change these files; expect manual merges:

- **Mobile:** `ServerFavoriteShopsRepository`, `FavoritesBackend`, `HttpSavedCollectionsRepository`, `ShopDetailsDtos`, `ShopDetailsRepositoryFactory`, `ShopDetails`, `ShopDetailViewModel`, `ShopCheckInListViewModel`, `CatalogDtos`, `ContributionDtos`
- **Backend:** `CatalogsController`

After the merge, finish the ⏸ items: 1.4, the session-sync request and the double profile read at start.
