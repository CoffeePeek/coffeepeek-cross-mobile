# Авторизация

Сверено с `develop` `496980e71` и изменениями выбора ника — 2026-11-27.

## Владение и активные экраны

`api` задаёт вход, регистрацию, восстановление пароля и платформенные OAuth-порты;
`domain` — правила и контракт репозитория; `data` — HTTP и запись сессии;
`impl` — общие ViewModel, Android Compose и адаптеры нативных форм.
Приложение предоставляет хранилище сессии, очистку локальных данных, аналитику,
провайдеры Apple/Google и навигацию. Авторизация не владеет корневым стеком.

Android использует feature Compose. На iOS вход, регистрация, восстановление
и вход из ссылки чекина используют SwiftUI с destination-scoped Kotlin-сессиями.
Пароль остаётся в форме и ViewModel; снимок для SwiftUI его не содержит.
Закрытие маршрута отменяет наблюдение, незавершённый OAuth и работу модели.
Строки принадлежат feature-ресурсам и нативным таблицам ru/be.

## Контракты

- Email нормализуется через `trim().lowercase()`, пароль отправляется без изменения.
- Парольный вход: `POST /api/tokens/native`. Правильный пароль при неподтверждённой
  почте отличается от неверных credentials, хотя оба ответа могут иметь HTTP 401.
  Ошибка подтверждения не создаёт локальную сессию.
- Регистрация: `POST /api/Users`; успешная парольная регистрация ожидает
  подтверждения почты и сама по себе не авторизует пользователя.
- Восстановление: `POST /api/Users/password/forgot`; завершение сброса остаётся
  веб-маршрутом. Не показывать пользователю сырые серверные диагностики.
- OAuth сохраняет сессию через тот же `SessionStore`. Google login поддерживает
  refresh token из существующего `Set-Cookie`; native refresh/logout используют JSON.
- При смене пользователя локальные данные очищаются перед сохранением новой сессии.
  Выход очищает локальные данные и делает best-effort отзыв refresh token;
  отмена coroutine остаётся отменой. Это не удаление серверного избранного.
- Android Google launcher получает Activity через `LocalActivity`, в том числе
  внутри локализованного Context wrapper. Пустой client ID скрывает провайдера;
  Debug/Sandbox не подтверждают реальный Google OAuth.
- iOS доступность Apple/Google зависит от конфигурации и capabilities подписанного
  приложения. Keychain должен использовать разрешённую конкретную access group;
  проверка исходников не заменяет проверку entitlements подписанного IPA.

Продолжение чекина принадлежит `Navigator`: после успешного входа исходная кофейня
открывается один раз; отмена и уход гостя очищают запрос. Внутри нативного flow
поля сохраняются при переходах вход → регистрация → восстановление. Корневой
стек меняется после завершения закрытия исходного контроллера.

## Где проверять

### Выбор ника после Google и Apple

`UsernameSelectionGate` разделяет действующую сессию и готовность профиля.
На каждом login lifetime `GET /api/Users/me` проверяет `usernameSelectionRequired`;
отсутствующее поле совместимо со старым сервером и означает `false`.
При `true` Android Compose и native SwiftUI показывают обязательный экран с
подтверждением текущего или нового ника. Выход из аккаунта доступен явно;
Back/swipe не открывают основной интерфейс.

Проверка профиля (`Checking`) показывает только индикатор, без заголовка выбора
ника, поля и действий регистрации. Ошибка проверки имеет отдельный нейтральный
заголовок и повтор запроса. Обычный вход существующего пользователя с серверным
`false` сразу переходит в `Ready`, не отправляя выбор или изменение имени.
Исправление backend отдельно снимает ошибочный legacy OAuth backfill; новые
Google/Apple регистрации сохраняют обязательное подтверждение.

План проверки исправления 29.11.2026: auth impl/data unit-контракты, Android
Sandbox assembly с DEX/isolation gates, парные light/dark previews проверки и
подтверждения, native Swift syntax/tooling. Live вход и миграция production
не проверяются через реальные аккаунты или данные телефона. Граница проверки
secure-code-review: Kotlin/Swift UI, серверный профиль и session generation;
ASVS V3/V4/V7 — отсутствие обхода серверного `required`, прежние account guards,
обработка ошибок без выдачи аккаунту статуса готовности до ответа сервера.

Результат 29.11.2026 на базе `914806486`: auth impl/data — 49/42 теста без
ошибок и пропусков. `assembleDirectSandbox`, packaged DEX/isolation и function
body limits прошли. Swift syntax parse и четыре presentation-config unit-теста
прошли; это не полная iOS сборка. Парные previews добавлены, но ручной UI/OAuth
на устройстве и production-миграция остаются отдельными непроверенными gates.

Финальный `directDebug` на `a260a0a1d` (`2.0.1-debug`, code 3493) собран с
проверкой packaged DEX. [iOS #852](https://github.com/CoffeePeek/coffeepeek-cross-mobile/actions/runs/46247323227)
на коде `eae254548` прошёл Simulator app build, binary compatibility и все
Kotlin/Native suites, включая авторизацию. Последующие записи результатов меняют
только документацию. Реальный вход и ручной UI этим CI не подтверждаются.

`PUT /api/Users/me/username-selection` отправляет `{username}`. Первая явная
установка не расходует лимит обычного переименования; подтверждение того же имени
идемпотентно. Ошибки `USERNAME_TAKEN` и конфликт подтверждения обрабатываются
отдельно; после конфликта клиент перечитывает профиль. Правила: 3–30 UTF-16
символов, первая Unicode-буква, далее буквы, десятичные цифры, `.` и `_`.

Перед `Ready` имя в JWT сверяется с профилем. Несовпадение вызывает существующий
координированный refresh; сбой сохраняет блокировку. Это восстанавливает также
сценарий, когда сервер уже сохранил ник, но ответ потерян или приложение закрыли.
Own-profile cache и публичные snapshots инвалидируются через профильные API.
Результаты старого аккаунта/login lifetime отбрасываются, включая A → B → A.

Корневая навигация и продолжение QR/избранного ждут `Ready`. Сессия при этом не
считается невалидной: она нужна для подтверждения и refresh. Таймер picker не
стартует, пока пользователь выбирает ник; прежний guest TTL также приостанавливается
для этого login lifetime. Выход отзывает отложенное избранное.
Сами отложенные действия остаются в памяти, восстановление после process death
этот checkpoint не добавляет. Смена существующего ника меняет ссылку профиля;
экран предупреждает об этом, серверные aliases не добавляются.

Sandbox имеет сценарий `UsernameSelectionRequired` (`authPolicy` launch extra).
Запускать его нужно до создания account lifetime либо после повторного входа;
он использует только локальный backend. Имя `taken` демонстрирует занятый ник.

План проверок checkpoint: auth domain/data/impl и profile data/impl unit/contract
tests; root continuation contracts; Debug/Sandbox assembly и DEX; ограничения
размера функций; нативная компиляция и factory registration. Ручные OAuth,
VoiceOver, клавиатура и темы требуют отдельной проверки на согласованном устройстве.

Локальная проверка 2026-11-27, база `496980e71`, Windows, без установки приложения:
auth domain/data/impl — 12/42/48; profile data/impl — 45/110; app — 779 unit/contract
tests, все без failures/errors/skips (всего 1 036). Debug и Sandbox собраны,
проверки DEX и Sandbox isolation прошли; новых нарушений 40/20 нет. Дополнительные
5 native non-UI contracts прошли. Первые прогоны выявили отсутствующий import
ресурса и старые фикстуры с пробелами в никах; они исправлены. Запуск Swift
компилятора был запрещён sandbox; тот же прогон с разрешённым запуском прошёл.
Полная локальная iOS сборка остановилась до компиляции: установленный xcross не
содержит pinned SHA для Kotlin/Native 2.4.21. SwiftUI/Kotlin Native сборка остаётся
за macOS CI; реальный OAuth, устройство, визуальные темы/клавиатура/VoiceOver
локально не проверялись. Эти ограничения не заменяются успешной Android сборкой.

Исправление iOS CI 27.11.2026 в [PR #455](https://github.com/CoffeePeek/coffeepeek-cross-mobile/pull/455):
`UsernameSelectionAccount.observe()` возвращает публичный `Flow`, но coroutines
из-за отсутствующего KMP import попали только в Android `implementation`.
Оба macOS job на `55b1d63d1` остановились в auth domain с unresolved
`coroutines`/`Flow`. Зависимость теперь объявлена через commonMain `api`, как у
других публичных Flow-контрактов. CI также исполняет auth domain/data/impl suites
и общий `DiscoveryBindingsTest` на Native.

Локальный исходный сбой повторён `compileCommonMainKotlinMetadata`; после исправления
эта задача и `compileKotlinIosSimulatorArm64` прошли. Проверен KLIB manifest:
Kotlin 2.4.21, `native_targets=ios_simulator_arm64`; это компиляция domain,
не линковка/запуск полного приложения. Android auth suites: 12/42/48 тестов,
без failures/errors/skips; Direct Debug assembly с DEX checks и function limits
прошли. Все 45 tools/ios unit-проверок прошли после разрешённого запуска Swift/Bash;
первый sandbox-прогон имел 9 ошибок запуска дочерних инструментов. Полные macOS
build/test результаты фиксируются в PR; реальные OAuth и device gates остаются отдельно.

Повторный macOS прогон на `6b57f0932` скомпилировал auth domain и Kotlin-исходники приложения,
но Native test link выявил несовместимую Compose-заглушку `DiscoveryBindingsTest`.
Общая проверка единой ленивой фабрики теперь не создаёт UI-объект; две проверки
порядка разрешения с Compose-рендерером находятся в androidUnitTest. Все три
DI-проверки сохраняются, Native selector общей проверки остаётся включённым.

App build на `aeb1c853c` выявил отсутствующий `UsernameSelectionNativeScreen.swift`
в Xcode Compile Sources (`makeUsernameSelectionController` не был виден target).
Файл подключён к существующему app target. Новая non-UI проверка всех именованных
native factory sources воспроизводит этот пропуск до исправления; после подключения
все 46 tools/ios checks проходят.

- [Общие модели и Android UI](impl/src/), [HTTP и токены](data/src/commonMain/),
  [контракты](domain/src/commonMain/).
- [Нативные экраны](../../iosXtool/CoffeePeek/Sources/CoffeePeek/) и
  [iOS composition](../../composeApp/src/iosMain/).
- Регрессии находятся в `domain`, `data`, `impl` commonTest/iosTest и app tests:
  неподтверждённая почта, отмена запросов, смена аккаунта, OAuth и продолжение чекина.
  Текущий набор Native selectors задаёт
  [ios-verify.yml](../../.github/workflows/ios-verify.yml).

Для изменения логики выполняются затронутые unit/contract suites и Android
assembly с packaged DEX checks; нативный код проверяется macOS CI. Ручные gates:
клавиатура/AutoFill, Back/Cancel, оба языка и темы, Dynamic Type/VoiceOver,
системный OAuth chooser и запись сессии в подписанном приложении. Реальный вход
и письма требуют безопасного тестового аккаунта. Обновление этого руководства
не выполняло эти проверки заново; старые журналы сборок доступны в Git history.
