# Поиск, карта и выбор кофейни

Сверено с `develop` `8cdc15f9` — 2026-11-27.

## Владение и активные экраны

`api` предоставляет tab/picker entries, map canvas, catalog и account/city/location/
favorites/analytics ports; `domain` — criteria, геометрию и repository contracts;
`data` — search/map/catalog HTTP и heatmap reads; `impl` — `SearchViewModel`,
`MapViewModel`, Android Compose и shared/native presentation sessions.
Composition соединяет их с session, выбранным городом, permission effects,
MapLibre и Roaster API. Root владеет tab/navigation, auth и check-in continuation.

Android использует feature Compose. iOS Discovery tab и CreateCheckIn shop picker
используют SwiftUI и destination-owned Kotlin sessions. Нативные roaster slots
собираются composition через Roaster session; они больше не являются следующим
неподключённым Compose checkpoint. Один native map остаётся смонтированным при
preview expansion/collapse, а списки/controls/zone cards/carousel рисует SwiftUI.
Global plus/type-choice sheet — отдельный app route, не этот shop picker.

## Поиск, город, permission и favorites

- List search и map text suggestions используют текущий выбранный город.
  Ручной выбор имеет приоритет после перезапуска. Автовыбор сопоставляет позицию
  и каталог независимо от порядка ответов; города без известного центра доступны
  вручную. Map viewport request не ограничивается городом списка.
- Nearby виден без GPS. Тап вызывает platform permission/fresh position flow;
  denial, timeout и permanently denied сохраняют recovery. Request identity
  проверяется до принятия callback, повторный разрешённый запрос работает.
  При отзыве permission stale origin/distance очищаются. Возврат из OS settings
  переоценивает authorization/position без изменения настроек телефона агентом.
- Query debounce, принятые criteria и retained rows принадлежат Kotlin. Pending
  query не должна выглядеть как подтверждённый empty result; stale rows не дают
  пагинировать или выбирать результат другой criteria.
- Гости сохраняют name search и public quick filters; advanced filters и roaster
  destination следуют существующим sign-in gates. Suggest-add карточки появляются
  после подтверждённых пустых shop/roaster результатов, с отличной от ошибки recovery.
- Heart передаёт управление [Collections](../collections/README.md) немедленно,
  включая уже выбранное сердце. Picker cancel не делает favorite write.
- Android и нативный фильтр имеют собственный draft. На текущем iOS крестик и
  swipe применяют draft через guarded apply, отдельной Done-кнопки нет. Reset
  меняет draft; при применении сохраняется актуальный city. Не восстанавливать
  прежнее описание «любой dismiss всегда отменяет выбор».
- Retap Search закрывает overlays/keyboard и запрашивает top-scroll, сохраняя
  query/city/filters; обычный переход вкладок не воспроизводит старый retap.

## Карта, clusters и heatmap

Map читает `POST /api/v1/coffee-shops/map` по camera bounds и фактическому zoom;
query/filters/Nearby origin согласованы с search. Camera center не подменяет GPS
origin. Нет silent fallback на старый нефильтрованный endpoint. Points/clusters/
zones — взаимно исключающие представления текущего ответа; cached overlays
предыдущего viewport не превращаются в stale count groups.

Cluster tap вписывает bounds и ограничивает шаг zoom; faces используют count,
type icon при единице и доступное полное описание. Native transitions допускают
interruption и учитывают reduced motion. Detailed carousel читает область вокруг
viewport, сохраняя surviving card order; поздний coarse response не стирает
более актуальные detailed cards. Viewport/filter changes обновляют карту
автоматически; старой кнопки «Искать в этой области» нет.

Heatmap использует только публичные CoffeePeek check-in counts: detailed map
points соединяются с paged search counters по slug. Невалидные координаты и
неположительные counts исключаются, missing/truncated data отмечается partial.
Полностью загруженные публичные counters кэшируются на 60 секунд; personalized
visited/favorites selections не используют этот cache. Ошибки/отмена не публикуют
частичный cache. Camera-only refresh сохраняет старые точки до успешного ответа;
успешный empty очищает их. Filter/account invalidation и toggle-off отзывают
старое состояние. Heatmap и zones взаимоисключающие; легенда/выбор dataset удалены.

## Источники и проверка

[Entry contracts](api/src/), [data/map/heatmap](data/src/),
[ViewModels/native sessions/unit tests](impl/src/),
[native composition](../../composeApp/src/iosMain/kotlin/com/coffeepeek/admin/di/discovery/),
[SwiftUI и MapLibre](../../iosXtool/CoffeePeek/Sources/CoffeePeek/).

Unit/contracts покрывают debounce/accepted rows/paging, empty/catalog/error retry,
city/permission recovery, map viewport/cache races, clusters, heatmap и account
replacement. Изменения требуют затронутых suites, Android assembly/packaged DEX,
а native части — macOS Swift/Native checks в
[ios-verify.yml](../../.github/workflows/ios-verify.yml).

Ручные gates: rapid list/map/roaster open-close, scroll restoration, keyboard,
permission/settings/real GPS, marker/cluster/zone/heatmap/carousel gestures,
ru/be/themes, large text и screen readers. Sandbox не заверяет live geography,
OAuth или backend filtering. Документационная сверка не выполняла эти gates
заново; прошлые rollout/failure records доступны в Git history.

## Brew-method display order and artwork — 2026-12-01

Owner order: Espresso, Batch, V60, Cold Brew, Chemex, Aeropress, Moka, Cezve.
The intentionally shared `discovery/api` catalog contract exposes the rank for
the public/home catalog, discovery filters, contribution forms and shop detail/
public cards. Contributions/shop data depend only on that feature API; their
domains stay independent. No module, DTO, endpoint, stored method ID, selection
or analytics contract changes. Unknown methods remain at the end in their
original relative order; legacy method codes keep their values and ranks.

Five supplied SVGs from `CoffeePeek(6).zip` replace shared artwork: Group.svg
is espresso/coffee machine; batch.svg is Batch; cold brew.svg is Cold Brew;
Group-1.svg is Cezve; v60.svg is V60. Original black fill paths are retained in
24 dp vector resources, centered in square viewports without stretching.
Aeropress and the generic fallback artwork are unchanged. Batch has an explicit
shared resource/mapping. The last application resource consumer now uses the
design-system assets and its five duplicate vectors are removed. Native shop/
discovery renderers use these same resources through the existing vector-to-
UIImage bridge; no native source registration is necessary.

Verification plan: shuffled server-catalog/legacy-ID/unknown-ID ordering contracts
for all catalog owners and both shop mappers; affected data/design-system unit
suites, Android directSandbox build with packaged DEX/isolation and body limits.
Static vector conversion checks compare source path geometry, viewport/aspect and
supported XML attributes; colocated light/dark artwork previews use fake data.
No device/app run or automated UI tests. Device visual density, light/dark tint,
selector continuity and native Xcode rendering remain manual gates.

## Card rating placement — 2026-12-01

The owner requested the rating at the left of the photo. The shared card now
places it at the cover's top start, with favorite at top end. The New badge moves
to bottom start so the labels do not overlap. The existing native large card
already uses these positions. Colocated paired card previews include rated/new
and large-font states. The owner explicitly cancelled roaster-logo enrichment
if it requires extra requests: no new branding loader, endpoint/DTO extension,
ViewModel work or logo-visibility change was added. Existing logo slots keep
their behavior. Validation adds final Sandbox assembly/body limits; no UI tests
or real account/backend actions.

Verification result (base310406793 plus local changes): initial Android build
and affected non-UI suites PASS in 39 s: discovery data 38/38 (3 suites),
contributions data 36/36 (2), shop data 44/44 (11), design-system 84/84 (23),
202 total, no failures/errors/skips. After the rating-only layout change, final
directSandbox assembly/packaged DEX/isolation PASS in 29 s; body limits PASS
(123 recorded, 0 new). Static conversion checks PASS for all five exact SVG path
sets and centered square viewports. Standalone light/dark vector-asset previews
were inspected; they are not app/device screenshots. Whitespace PASS.

iOS tooling/portable checks 54/54 PASS in 3.358 s (no skips). No Swift source or
native project configuration changed; the existing shared-resource bridge loads
the replacement XML artwork. IDE previews and native Xcode build/device rendering
were not run. No app/device installation/run, live requests/account actions or
automated UI tests occurred. The backend source contract was inspected read-only;
no extra application requests or enrichment were implemented. Verification ran
before publication; the recorded native/device gates remain pending.
APK: `com.coffeepeek.sandbox`, `2.0.1-sandbox` (3516), SHA-256
`f6d0a0f1e673105bda283dbc34fd41be3531651183b9e7a3ae0725aaa9b051dc`.

## Подборки CoffeePeek

Публичные редакционные подборки принадлежат Discovery и используют отдельный
`EditorialCollectionsRepository`: список с городскими и общими карточками,
каталог, деталь с ручным порядком и непрозрачными курсорами. Данные состава
приходят готовыми карточками, без дополнительных запросов по каждой кофейне.
Shared MVI/session обслуживает Android Compose и native SwiftUI. Personal
Collections остаётся владельцем выбора коллекций при нажатии сердца.

Секция появляется после карты только в обычном Discovery. Ошибка/пустой ответ
не блокируют остальную выдачу. Данные обновляются при foreground/refresh;
404 очищает скрытую подборку, INVALID_CURSOR перечитывает текущую ревизию.
Общие подборки доступны без города и без входа. Прямые ссылки — `/picks/{slug}`.
Проверки и оставшиеся platform gates описаны в
[mobile implementation](../../docs/EDITORIAL_COLLECTIONS_MOBILE_IMPLEMENTATION.md).

«Все» у редакционных подборок раскрывает каталог в той же вкладке Discovery,
с кнопкой «Назад» и сохранением прежнего поиска/scroll. Каталог фильтруется
только по городу через CoffeePeek sheet/choice-компоненты; отдельного переключателя
«Только общие» нет. Запрос города включает общие подборки, а отсутствие города
выбирает общие. Pull-to-refresh у редакционных поверхностей и его передача из
главной секции удалены. Foreground, явный retry и INVALID_CURSOR продолжают
перечитывать актуальные данные. Native iOS использует ту же shared catalog session
и отдельное состояние раскрытия, не создавая новый root destination из «Все».
