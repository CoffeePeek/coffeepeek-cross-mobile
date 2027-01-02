# Добавление мест и предложения изменений

Сверено с `develop` `8cdc15f9` — 2026-11-27.

## Владение

`api` содержит entries форм, истории, request detail и narrow photo/location ports.
`domain` владеет draft/validation/schedule/submission rules и repository contracts;
`data` — submission HTTP/DTO и `ContributionCatalogSource`; `impl` — MVI, Android
Compose и Kotlin adapters нативных форм. Composition предоставляет permissions,
подготовку platform media, MapLibre canvas, feedback и root navigation.

Активны AddShop (пятишаговый мастер), AddRoaster, SuggestShopChange,
ShopChangeEditor, MyContributions и ShopChangeRequestDetail. Android использует
feature Compose, iOS — SwiftUI формы и историю через destination-owned sessions.
Старые app-level AddShop/AddRoaster/SuggestShopChange screens/ViewModels и legacy
catalog reader не являются production path. Не восстанавливать их как fallback.
Глобальная незавершённость migration отслеживается в
[LEGACY_EXIT_PLAN](../LEGACY_EXIT_PLAN.md), а не в старом порядке PR #202.

## Каталоги, revisions и writes

- `ContributionCatalogSource` читает собственные narrow DTO городов, beans,
  equipment, brew methods, shop tags, menu drinks и снимка кофейни. Roaster options
  приходят через application adapter публичного Roaster API; чужие domain/data
  не импортируются.
- Успешные каталоги/drinks кэшируются на lifetime источника; ошибка повторяется
  следующим вызовом. Одновременные callers делят catalog load, а уход одного
  ожидающего не отменяет загрузку для остальных. Shop snapshot читается свежим.
- В snapshot сохраняются нужные форме contacts, photo IDs/order, catalog IDs,
  menu availability/prices/photos и `inputRevision`. Favorite/check-in metadata
  формы не требуется.
- Menu editor передаёт `payload.menu.expectedInputRevision` из прочитанного
  snapshot/draft. Revision zero допустим для отсутствующего меню; missing/negative
  revision существующего меню отклоняется до upload/submission. Retry существующей
  заявки сохраняет наблюдавшуюся revision.
- Допустимые catalog IDs и модерация определяются серверным контрактом; успешный
  fake submit не доказывает, что production validator принимает новый ID.
- Non-owner изменения кофейни идут на модерацию. Подтверждённый owner direct edit,
  claims и business mode принадлежат [Business ownership](../business-ownership/README.md).

## Фото, карта и native lifetime

Feature владеет attachment presentation, лимитами и порядком; platform bridge —
URI/JPEG/camera/permission. `ContributionPhotoDelivery` копирует входные bytes,
ограничивает delivery текущим свободным местом, игнорирует duplicate, superseded,
disposed и previous-account callbacks. Draft сохраняется после отмены picker.

`ContributionMapPickerState` сохраняет debounce адреса 350 ms, drift tolerance,
current-point confirmation и StateFlow observation. MapLibre provider рисует карту;
feature/native screen — pin, controls и address/confirm. Подтверждение возможно
только для актуальной разрешённой точки. Native observation живёт до disposal
destination, включая временное покрытие map/gallery/camera.

Все четыре нативные формы используют существующие Kotlin validation/actions.
Back во время отправки поглощается и не уничтожает in-flight destination.
Busy/dirty, account replacement, menu revision и partial failure не обходятся
native callbacks. Успех/ошибка используют существующую haptic adaptation;
screen/exposure analytics сохраняют прежние root route IDs, новый tracker не создаётся.

## Источники и проверка

- [Публичные entries](api/src/), [domain rules](domain/src/),
  [catalog/submission implementation](data/src/), [presentation/tests](impl/src/).
- [Нативные формы](../../iosXtool/CoffeePeek/Sources/CoffeePeek/) и
  [composition adapters](../../composeApp/src/).

Unit/contracts покрывают steps/schedule, catalog mapping/cache/retry, menu revision,
account guards, late photo callbacks, геокодирование, submit/retry и native Back.
Платформенные сборки и Native test selection заданы в
[ios-verify.yml](../../.github/workflows/ios-verify.yml) и Android CI.
При изменениях нужны relevant suites и Android assembly/packaged DEX checks;
Native compilation/исполнение отдельно подтверждает macOS runner.

Ручные gates: Photos/iCloud/camera permission/cancel, повторный плюс, denied/manual
location, map pan/confirmation, keyboard, Back/dirty/busy states, ru/be, темы,
large text/accessibility и safe-account submission outcomes. Эти проверки заново
не выполнялись при документировании; исторические build logs и исправления
находятся в Git history. Не запускать и не восстанавливать UI/instrumented tests
ради удаления старого migration checklist.

## Add-shop schedule presets removed — 2026-12-01

Owner request: remove the Typical hours section from the add-shop schedule step.
Android now shows manual opening/closing controls and working days, or the
existing per-day mode. Default hours, step sizes, closed-day mapping, validation,
submission shape and analytics retain their contracts. Native iOS already had no
preset selector. The unused action, native preset dispatch/hour formatter and
ru/be source/native strings were removed with the last UI consumer. Colocated
light/dark schedule previews use default fake state and no production services.

Verification plan: existing contributions impl unit/contracts, updating the two
schedule cases to use the remaining manual time actions, plus Sandbox assembly/
packaged DEX/isolation and body limits. Native tooling/resource contracts and
static reference checks cover removal of the unused native path/resources. No
automated UI tests or app/device run; manual mode, per-day transitions, large
text/scrolling and native Xcode/device rendering remain device gates.

Verification result (base310406793 plus local changes): contributions impl
82 tests/9 suites PASS with zero failures/errors/skips; Android directSandbox
assembly/packaged DEX/isolation PASS in 18 s, function limits 123 recorded/0 new.
The two existing schedule tests still assert serialized manual/unified and
per-day values using the remaining time actions. iOS tooling/portable contracts
54/54 PASS in 2.283 s, no skips. Static references and whitespace PASS; the
native schedule entry already renders no presets. No UI/instrumentation tests,
device/app run, live writes or native Xcode compile/archive ran. Verification
preceded publication; native/device gates remain pending. Sandbox APK SHA-256:
`54d076016971453156c7d622fcff3246462f3b3b34d659ab861c4f4d81b0e980`.

## Add-shop copy cleanup — 2026-12-29

The five add-shop steps retain field/section labels, required markers, photo
counts, selectable catalog options and schedule controls. Redundant legends and
explanatory copy were removed. The short name, Instagram and menu-photo labels
are aligned in English, Russian and Belarusian for Compose and native iOS.

Verification (base `5c025f694` plus local working-tree edits): Android Direct
Debug assembly, packaged DEX and function body limits passed (105 recorded,
0 new). Contributions impl 95 tests and domain 17 tests passed, with zero
failures, errors or skips. iOS tooling passed 64 tests with six skips on retry;
the first run had three Git Bash sandbox permission failures. Native Xcode
compilation remains pending. The Debug APK was installed in place on Pixel 9;
the installed SHA-256 matched the build. Russian light-theme photo labels and
the 0/10 and 0/5 counters were visually verified. No live submission was made;
other theme/size checks and complete manual traversal remain pending.

Debug APK SHA-256: `6afcba4f7b43bd0fcf9392bcf193aba352ae1c400446b0f9c1f9c18e3813ee92`.

## Add-shop equipment and schedule headings — 2026-12-29

The equipment step now contains roasters and brewing methods. Removed the price,
wave, bean and equipment inputs and their presentation actions/native groups.
The existing `NewShop` request contract retains its optional defaults for these
fields; the submission test checks null values and empty lists. The Android
equipment and schedule section headings use the design-system 17sp SemiBold
heading variant, with the original grouped-section style retained for other uses.

Verification (base `5c025f694` plus local working-tree edits): Android Direct
Debug assembly, packaged DEX and function limits passed. Contributions impl and
design-system ran 95 tests each; data reused 42 cached passes, domain was up to
date with 17 passing results. The iOS tooling suite passed 64 tests with six
skips. The new Debug APK was installed in place on Pixel 9, its SHA-256 matched,
and the app launched. The Russian light-theme schedule headings were visually
verified. Full visual traversal and native Xcode compilation remain pending;
no live submission was performed.

Debug APK SHA-256: `05286ed78fd3c430bd772156008ca3ec4826d2616e9ed3ce57b43735e1bd0bc1`.
