# Сообщество и чекины в ленте

Сверено с `develop` `8cdc15f9` — 2026-11-27.

## Владение и активные entry points

`api` предоставляет feed/post entries, публичные посты автора, saved posts,
presentation contracts и injected ports. `domain` владеет моделями и правилами,
`data` — HTTP/DTO, `impl` — общими `CommunityViewModel`/`PostViewModel`,
Android Compose и presentation sessions нативной ленты/поста.
App composition предоставляет сессию, media, навигацию, share, blocking и аналитику.
Соседние features подключаются через API; второго feed store или analytics service нет.

На Android активны feature Compose feed, standalone post, edit/report sheets.
На iOS лента, карточки, post, редактор и report используют SwiftUI/UIKit.
`NativeCommunityFeed` и `NativeCommunityPost` владеют ViewModel stores;
`IosCommunitySheet` передаёт локализованные presentation values и user intents.
Compose screen/editor/report renderer больше не является iOS fallback.
Notification bell — app-supplied slot из [Notifications](../notifications/README.md).

## Макет сообщений — 2026-12-30

PR [#590](https://github.com/CoffeePeek/coffeepeek-cross-mobile/pull/590), ветка
`experiment/onest-font`, локальные изменения от `7037ffb0c`.
Android Compose открывает `CommunityMessagesEntry` из внутренней вкладки.
Макет использует демонстрационные имена, пустое состояние диалогов,
список друзей и раскрываемый список приглашений. Действия показывают сообщение
о недоступности отправки, обращения к контактам/сети отсутствуют.
Светлое и тёмное превью расположены рядом с компонентами, строки согласованы для en/ru/be.

Сборка `directDebug`, `com.coffeepeek.debug` 2.7.0-debug (3692), прошла вместе
с packaged DEX и `verifyFunctionBodyLimits`. Первый Gradle-запуск обнаружил
превышение лимита `analyticsPage`; исправление прошло повторную проверку.
Выполнены JVM-тесты: app directDebug — 876, playDebug — 876, design-system — 95,
community impl — 156, без failures/errors; community api — NO-SOURCE.
Android lint прошёл для app directDebug/playDebug, design-system, community api/impl.
Windows harness не запустил Gradle из-за отсутствия `fcntl`, поэтому задачи
выполнены вручную. iOS tooling — 64 passed, 6 skipped после повторного запуска
с доступом Git Bash; Native/Xcode остаются pending. IDE identity unverified.
По решению владельца визуальная проверка будет выполнена в Android Studio;
ручной запуск и установка на Pixel 9 не выполнялись.

## Сохраняемые правила

- Гость видит один читаемый чекин и teaser следующего при наличии. Sign-in CTA
  открывает существующий auth flow; signed-in pagination остаётся общей.
- Публичность, статус публикации, account generation и author blocking определяют
  доступность поста и действий. Blur не является серверной авторизацией.
- Like/unlike оптимистично меняет сердце и счётчик до ответа. В feed pending
  operation принадлежит конкретному посту: повторный тап блокируется, другие
  посты доступны. Успех сверяет server count, ошибка возвращает прежние значения.
  Поздний ответ прежнего аккаунта игнорируется; cancellation пробрасывается.
- Редактор сохраняет три rating axes, лимиты, текущий drink name и допустимый
  выбор при catalog failure. Каталог использует retry, а shared model — submit.
- Edit/report sheets принадлежат исходному feed/post и имеют уникальный key.
  Принятый dismiss отзывает старый transport; временное покрытие photo viewer
  сохраняет draft. Busy/dirty guards не обходятся старым callback после открытия.
- Account replacement закрывает owner и очищает private state, даже под другим
  контроллером. Disposal закрывает store и collectors.
- «Скрыть» переводит собственный публичный чекин в приватный: запись остаётся
  в личной истории, её можно опубликовать снова. «Удалить» — отдельное действие
  владельца в меню ленты и общего detail. Оно требует подтверждения и вызывает
  существующий `DELETE /api/v1/check-ins/{id}` для Shop и Home. Успех определяется
  HTTP-статусом и `isSuccess` envelope; `data: null` допустим. Сервер помечает запись
  удалённой, а не обещает немедленно стереть файлы фотографий.
- Подтверждение удаления привязано к конкретному открытию, записи и аккаунту.
  Повторные и конфликтующие действия блокируются; ошибка сохраняет запись,
  cancellation пробрасывается. После успеха detail закрывается, feed обновляется,
  а история и календарь перечитываются при возврате через существующий Resume.

SwiftUI управляет sheet/keyboard safe areas и medium/large detents. Messages
используют общий native message view: четыре секунды в обычном режиме,
явное закрытие при VoiceOver. Они не позиционируются Compose SnackbarHost.
Нативный feed header реагирует на scroll, foreground/visibility контролируют
date ticker, refresh и exposures. Prefetch ограничен двумя запросами и шестью
изображениями, останавливается под photo cover и не продлевает display grant
и не скачивает защищённый original.

## Публикация и интеграция

Шаринг чекина в сторис: [владение, поведение и проверка](STORY_SHARING.md).

Создание home-чекина принадлежит [Home check-in](../home-check-in/README.md),
shop-форма — [Shop](../shop/README.md); Community владеет их отображением,
редактированием и модерационным состоянием в ленте. Возврат из внешнего home editor
вызывает один refresh. Корневые маршруты и screen/exposure analytics остаются
в composition, like/report/edit events — у существующих моделей и consent guards.
Тестовые действия не отправляют production analytics.

## Источники и проверка

- [Общие модели, native transports и unit contracts](impl/src/).
- [Публичные contracts](api/src/), [HTTP](data/src/).
- [SwiftUI renderers](../../iosXtool/CoffeePeek/Sources/CoffeePeek/) и
  [native root composition](../../composeApp/src/iosMain/).

Затронутые commonTest suites проверяют optimistic likes, independent pending
posts, failures/cancellation, account/author guards, draft revocation, rating/drink
mapping и JSON transport. Native tests и Swift build задаёт
[ios-verify.yml](../../.github/workflows/ios-verify.yml).
После логических изменений нужны relevant unit/contracts и Android assembly/DEX.

Ручные gates: keyboard/growing text, Back/cancel/swipe при отправке, catalog retry,
moderation states, protected photos, темы/ru/be, крупный текст и VoiceOver/TalkBack.
Live публикация/likes/report требуют согласованного тестового аккаунта.
Обновление документации не выполняло эти gates заново. Завершённые rollout/fix
журналы сохранены в Git history, а не используются как доказательство текущей сборки.

## Удаление собственного чекина — проверка 2026-12-02 UTC

Исходная ревизия `59f56a847`, ветка `codex/migration-check-in-delete`, рабочие
изменения этой задачи. Новых Gradle-зависимостей и модулей нет. Существующие
feed/edit analytics сохранены; отдельного события удаления в текущем контракте
нет, production telemetry и live CRUD при проверке не использовались.

- Выполнены 200 JVM unit/contract-тестов без ошибок/пропусков: Community domain
  13, data 30, impl 143; app composition 14 (`SandboxCheckInDeletionTest` и
  `IosCommunitySheetTest`). Проверены Shop/Home, ownership, отмена/ошибки,
  повторные и устаревшие подтверждения, смена аккаунта, buffered navigation,
  offset pagination Mine и отражение удаления в fake history/calendar/detail.
- Первый data-запуск: 25 тестов, 1 initialization failure из-за возвращаемого
  типа нового cancellation-теста; исправлен на `runBlocking<Unit>`, повтор прошёл.
  Первый объединённый запуск остановился до тестов: Sandbox не имеет отдельной
  unit-test задачи. App contracts выполнены через `testDirectDebugUnitTest`,
  который включает локальные Sandbox fixtures без live backend.
- `assembleDirectSandbox` и `assembleDirectDebug` PASS, версия `2.1.0`, code
  `3546`; пакеты `com.coffeepeek.sandbox` и `com.coffeepeek.debug`. DEX/runtime
  проверки обоих APK и изоляция Sandbox PASS. Финальный повтор после защиты
  buffered navigation — 23 секунды, `--max-workers=6 --offline`.
- `verifyFunctionBodyLimits`: 121 recorded, 0 new; `git diff --check` PASS.
  Swift syntax parsing трёх изменённых/новых файлов PASS. Light/dark previews
  меню, подтверждения и progress colocated; IDE rendering не выполнялся.
  Существующие предупреждения AGP/KMP, preview tooling и coroutine opt-in остаются.

Устройство не выбиралось, APK не устанавливались и не запускались. Не выполнены
ручные Sandbox light/dark, крупный шрифт, TalkBack/VoiceOver, placement/back/cancel,
а также Kotlin/Native/Xcode build и iPhone review. JVM native transport contracts
и Swift syntax не заменяют эти проверки; live backend/фото/аналитика не проверены.
