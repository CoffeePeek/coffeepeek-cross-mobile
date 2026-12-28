# Loyalty V1 — аудит и контракт P-03

> **История.** Модель с купонами, кошельком и кассой отменена 27.12.2026 и удалена из приложений.
> Действует [README фичи](../feature/loyalty/README.md) и эпик [tracker #108](https://github.com/CoffeePeek/coffeepeek-tracker/issues/108).

Дата аудита: 2026-12-12. Статус на дату аудита: спецификация к реализации.

Актуализация 2026-12-18: спецификация ниже сохраняет исторические контракты
покупки и купонов. Общие клиентские порты уже интегрированы в
[feature/loyalty](../feature/loyalty/README.md). Для нового QR-чекина
действует контракт, подключённый в [#539](https://github.com/CoffeePeek/coffeepeek-cross-mobile/pull/539).
Основание: [24 решения P-01](BUSINESS_LOYALTY_V1_RULES.md).
Backend source: `516df77f78c066ded9c51a9960bb773a261df1cc` (main на момент чтения).
Mobile source: `01a847274a7e04a14aa9c2b0aeed23c20f07bcba`.
Это аудит исходников и контракт, не проверка production или исполнение DB tests.

## 1. Проверенные существующие границы

Все ссылки закреплены за проверенным SHA backend:

- [Agent guide](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/AGENTS.md): Shops, Account, Media, Moderation имеют отдельные базы; не вводить cross-database commit.
- [Owner controller](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/CoffeePeek.ShopsService/Controllers/OwnerCoffeeShopsController.cs): текущий owner определяется сервером из IUserContext; UUID endpoint и revisions.
- [Ownership service](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/CoffeePeek.Shops.Application/Features/Ownership/BusinessOwnershipService.cs): ownership привязан к конкретному бизнесу, user existence проверяется портом; историческая approved claim не grant.
- [ShopsDbContext](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/CoffeePeek.Shops.Persistance/Configuration/ShopsDbContext.cs): общая transaction/migration boundary для модулей Shops, но не разрешение на чужие writers.
- [Ownership map](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/docs/shops-module-ownership.md): Loyalty следует добавить как отдельного владельца таблиц и application ports, не в Discovery/Community.
- [Identity transform](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/CoffeePeek.Gateway/Extensions/YarpAuthTransforms.cs) и [service authentication](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/CoffeePeek.Shared.Auth/HeaderAuthenticationHandler.cs): gateway удаляет входные identity headers и формирует доверенные; service проверяет доверие.
- [Idempotency precedent](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/CoffeePeek.Shops.Persistance/EditorialCollections/EditorialCollectionsStore.Idempotency.cs): actor/request receipt, fingerprint, transactional locking. Переиспользовать паттерн, не editorial store/таблицы.
- [Errors](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/CoffeePeek.Shared.Kernel/Response/ErrorResponse.cs): есть errorCode и field errors; второй глобальный error envelope не нужен.
- [Menu item](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/CoffeePeek.Shops.Domain/Aggregates/MenuAggregate/ShopMenuItem.cs) и [drink definition](https://github.com/CoffeePeek/coffeepeek-backend/blob/516df77f78c066ded9c51a9960bb773a261df1cc/CoffeePeek.Shops.Domain/Aggregates/MenuAggregate/CoffeeDrinkDefinition.cs): stable definition UUID, неизменяемый slug, price nullable. Не обещать точную кассовую сумму на основании каталога.

Дерево репозитория и прочитанные ownership/model files не выявили готового
loyalty/staff/organisation aggregate. Это ограниченный source audit, не утверждение
об отсутствии любых похожих слов во всех исходниках/сервисах.

## 2. Решение о размещении и идентичности

Loyalty — модуль внутри ShopsService и его PostgreSQL/`ShopsDbContext`.
Account остаётся владельцем аккаунтов/auth; Menus — определений напитков;
Shops — текущего владения точками. Loyalty использует узкие read/access ports,
не пишет Shops/Menus/Account tables. Generated handlers, migrations и architecture
ownership tests добавляются в BE-01 по правилам backend.

Новая `LoyaltyBusiness` — явная группа participating shops, не автоматическая
группировка всех заведений одного user. Создание/присоединение точки требует
текущего подтверждённого ownership; в V1 self-service grouping только точек
одного текущего владельца. Другие владельцы/передача группы — ручной support
process с аудитом; это не автоматическое расширение полномочий.

Один current program на business; draft versions допустимы. StaffGrant привязан
к business, account и выбранным shop UUID, не к общему паролю. При потере текущего
владения точкой writes для её прежней бизнес-группы блокируются до разбора;
купоны/балансы не удаляются. Owner и staff не задаются значением role из клиента.
Owner имеет настройки/приглашения/исправления; staff — quote/confirm на своих точках.

## 3. Модели и ограничения БД для BE-01

| Ресурс | Минимальные поля / уникальность |
| --- | --- |
| Business / Point | UUID, title, owner binding revision, status; point(shopId,businessId), одна текущая binding точки |
| StaffGrant / Invitation | UUID, businessId, userId, shop scopes, status, revision; invite hash, recipient user, expiry, acceptedAt |
| Program / RuleVersion | UUID, businessId, status, currentVersion; version N, eligible/reward definition UUID sets, discountedAccrual=false, rewardValidityDays=90 |
| Membership / Card | membership(programId,userId) unique; progress, ruleVersion, revision, generation; прежний rule snapshot удерживается до завершения цикла |
| Campaign / Coupon | campaign immutable published rules, issuedCount, limit, endsAt; campaign/user claim unique; coupon sourceCycleId unique для наград, expiresAt/status/revision |
| Order / Reservation | clientOrderId unique в business, account/card/point/staff, basket fingerprint, quote snapshot, rule/grant revisions, expiresAt, outcome; один live reservation на card и выбранный coupon |
| Ledger / Receipt | append-only operation UUID, actor/business/point, quantities, rule versions, origin/reversal links; scoped requestId+fingerprint+result |
| Transfer / Correction / Review | single paper transfer(programId,userId); per-origin correction identity; reason, actor и audit; один unresolved review на исходный order |

Все quantities целые положительные; N и rewardValidityDays положительные;
percent в (0,100], нулевая цена по купону означает free и не даёт штампа.
Операционные размеры basket/quantity/page/request ограничены сервером до
выполнения работы; значения лимитов конфигурационные, не бизнес-правило накопления.

Ограничения campaign claim, cycle reward, paper transfer, commit receipt и
reservation проверяются не только предварительным read. Их гонки включаются
в реальные PostgreSQL contracts. Вся ledger mutation и receipt — один commit.
Claim последнего купона блокирует campaign capacity; reservation блокирует card
и выбранный coupon в стабильном порядке. Owner/access revision проверяется
в той же защищённой последовательности, что mutation; отзыв не обходит commit.

## 4. Представление и авторизация HTTP

Новые маршруты: `/api/loyalty/...`. Gateway proxy и policy регистрируются явно;
публичны только чтения published program/campaign. Все personal/work routes —
auth-required, server user context. Доступ сначала проверяется, затем читается
receipt. Повтор после отзыва grant не раскрывает прежний приватный результат.

Успех использует существующий Response<T> (`isSuccess`, `message`, `data`),
ошибка — ErrorResponse (`errorCode`, `errors`), HTTP status соответствует исходу.
UI использует локализованный mapping code, не message/stack trace.
UUID — JSON strings; время — UTC ISO-8601 с Z; `serverTime` и `expiresAt`
возвращаются для таймеров. На границе `now >= expiresAt` право истекло.
Дни награды считаются с выдачи; клиент показывает локальный точный срок.

Все новые commands несут `requestId` (UUID), auth actor берётся только с сервера.
Scope receipt: actor/business/command/requestId; fingerprint — canonical payload
и target IDs. Иной payload под прежним ключом → 409 IDEMPOTENCY_CONFLICT.
Неизменяемый command identity и ledger origin не переиспользуются; подробный
response receipt хранится минимум 90 дней, затем tombstone не допускает повторной
записи. Сроки персональных данных/анонимизация дополнительно проходят R-01;
runtime cleanup не включать до этой проверки. Terminal order outcome доступен
клиенту через разрешённое history/read, даже если локальный кеш исчез.

Приватные ответы `Cache-Control: no-store`; публичные ссылки не содержат user ID,
QR bearer token не помещается в path/analytics/logs. Parse/resolve читает данные,
но ничего не начисляет и не списывает.

## 5. Поверхности API

| Method / path после `/api/loyalty` | Request → data | Кто |
| --- | --- | --- |
| GET `/programs/by-shop/{slug}` | published summary, rules, points, campaigns, serverTime | Guest |
| GET `/programs/{programId}` | public program + rule summary; личный прогресс отдельным read | Guest |
| POST `/programs/{id}/memberships` | requestId → membershipId, card, active rules | User |
| GET `/me/wallet?cursor=&limit=` | cards, coupons, nextCursor, serverTime | User |
| GET `/me/memberships/{id}/history?cursor=&limit=` | immutable operation summaries, nextCursor | Its user |
| POST `/campaigns/{id}/claims` | requestId → coupon; тот же user не получает второй после expiry/use | Member |
| POST `/presentations` | requestId,membershipId,purpose,couponId? → opaque token,expiresAt | Its user |
| GET `/work/access` | points, business IDs, capabilities, access revision | Owner/staff |
| POST `/work/presentations/resolve` | token,pointId → scoped membership, eligible coupons, rules | Scoped staff |
| POST `/work/orders/quotes` | QuoteInput → Quote | Scoped staff |
| POST `/work/orders/{orderId}/confirm` | requestId,quoteId,quoteRevision,paymentConfirmed=true → OrderOutcome | Same authorized work actor |
| POST `/work/orders/{orderId}/cancel` | requestId,quoteRevision → cancelled/released; committed returns conflict | Same authorized work actor |
| GET `/work/orders/{orderId}` | terminal or reserved state; no hidden write | Scoped staff/owner |
| GET `/me/orders/{orderId}` | personal safe outcome, no staff private metadata | Its user |
| POST `/owner/businesses` | requestId,title,shopIds → checked explicit group | Current owner |
| POST `/owner/businesses/{id}/invitations` | requestId,recipientUserId,pointIds,expiresAt → invitation identity | Owner |
| POST `/invitations/{id}/accept` | requestId,oneTimeToken → grant, scopes | Bound recipient |
| POST `/owner/grants/{id}/revoke` | requestId,expectedRevision → revoked | Owner |
| POST `/owner/businesses/{id}/programs/drafts` | requestId,RuleInput → draft+revision | Owner |
| PUT `/owner/programs/{id}/draft` | requestId,expectedRevision,RuleInput → new revision | Owner |
| POST `/owner/programs/{id}/publish` | requestId,expectedRevision → immutable rule version | Owner |
| POST `/owner/programs/{id}/pause` / `/resume` | requestId,expectedRevision → status | Owner |
| POST `/owner/programs/{id}/campaigns` | requestId,CampaignInput → draft | Owner |
| PUT `/owner/campaigns/{id}/draft` | requestId,expectedRevision,CampaignInput → draft | Owner |
| POST `/owner/campaigns/{id}/publish` / `/stop-issuance` | requestId,expectedRevision → status; issued rights unchanged | Owner |
| POST `/owner/orders/{id}/corrections` | requestId,reason,originOperationId,paidUnitReversals → correction/review | Owner |
| POST `/owner/orders/{id}/coupon-restoration` | requestId,reason,originRedemptionId → same eligible coupon restored once | Owner |
| POST `/owner/memberships/{id}/paper-transfer` | requestId,reason,verifiedStampCount → rewards/progress | Owner |
| GET `/owner/businesses/{id}/operations` | point/program/time filters,cursor,limit → audit summaries | Owner |
| GET `/owner/businesses/{id}/summary` | interval → issued,redeemed,reversed,transfers,review count | Owner |
| POST `/owner/programs/{id}/closure-requests` | requestId,reason → support review, not destructive closure | Owner |

Лимит участия/публикация защищены проверкой current owner по всем точкам.
Принятие приглашения одноразовое, expired/wrong recipient запрещены.
Публичный login/регистрация не меняют роль и не принимают invite автоматически.

### DTO входа и результата расчёта

`QuoteInput`: requestId, clientOrderId, presentationToken, pointId,
lines[{lineId,drinkDefinitionId,quantity}], selectedBenefit (`None`,
`ExistingCoupon(couponId,lineId)` или `EarnedReward(lineId)`).
Одна benefit unit на один line; quantity включает как оплаченные, так и gift units.
Клиент не передаёт authoritative balance/earnedCount/price/role/discount percent.

`Quote`: orderId, quoteId, quoteRevision, state=Reserved, createdAt,expiresAt,
serverTime, pointId, ruleSnapshots, normalizedLines[{lineId,quantity,paidUnits,
freeUnits,discountedUnits,stampUnits,discountPercent}], stampsBefore,
stampsAfter, cycles[{ruleVersion,issuedRewardCount}], issuedRewardPreview,
selectedBenefit, expectedCouponOutcome. Сумма оплаты не authoritative: staff
применяет benefit в кассе. Definition name/reward label — отображаемый snapshot.

`OrderOutcome`: orderId,state,serverTime, ledgerOperationIds, cardAfter,
issuedCoupons, redeemedCouponId?, reviewId?, safeErrorCode?.
States: Reserved, Committed, Cancelled, Expired, ReviewRequired.
`RuleInput`: threshold,eligibleDrinkDefinitionIds,rewardDrinkDefinitionIds,
pointIds,discountedAccrual,rewardValidityDays. Version publication preserves old cards.
`CampaignInput`: title,description,kind=Percent|Gift,percent?,drinkDefinitionIds,
limit,endsAt. Published campaign immutable. Claims counted across expiry/use.

Presentation purpose — `Accrual` или `Redeem(couponId)`, TTL 60 секунд,
server-minted opaque random token stored hashed, отдельный от auth token.
Это новый технический default; он не изменяет пятиминутный TTL резерва P-01.
Accrual token не разрешает existing coupon redemption. EarnedReward quote
проверяет право нового подарка на сервере. Во время quote token связывается
с order; retry того же order безопасен, другая запись под токеном отклоняется.

## 6. Протокол расчёта и отказов

1. Resolve проверяет point scope/token, без side effects наград.
2. Quote валидирует ассортимент через Menus read port, текущие права и program
   status, исключает free unit; пересчитывает при необходимости границу версии.
3. В транзакции создать reservation на card и selected existing coupon,
   сохранить quote snapshot/fingerprint; срок — 5 минут server time.
   Другой живой quote → ORDER_BUSY. Изменение basket требует отмены прежнего
   quote и нового requestId/quoteRevision; просроченный quote заменить до оплаты.
4. Confirm после оплаты повторно проверяет actor/current grant и неизменяемый
   quote identity. При действующем reservation атомарно записать stamps,
   cycle rewards, selected redemption (включая новую награду), order result,
   release и receipt. UI получает успех только от committed result.
5. Cancel выигрывает гонку только для ещё не committed заказа. Confirm/cancel/
   expire сериализуются по тому же order/card/coupon; второй запрос видит итог.
6. Если оплата состоялась, но reservation истёк/состояние конфликтует, не
   обещать успех и не делать повторный quote. При действующем grant сохранить
   ReviewRequired по исходному order, без ledger mutation; owner разбирает
   с ссылкой на него. Повтор confirm возвращает тот же review, не второй кейс.
7. Отзыв grant запрещает запись и чтение чужого receipt. Приложение сохраняет
   order ID и направляет к действующему владельцу; revoked actor не получает
   права создать review или заново выполнить command. Клиент не считает HTTP
   403 доказательством отмены уже завершившегося ранее commit.

Публикация новых правил не меняет зарезервированный snapshot. Пауза/отзыв
доступа/закрытие точки запрещают новые quotes; при инвалидированном active quote
до оплаты нужен пересчёт/отказ. После оплаты такой конфликт — review, не
скрытый пересчёт оплаченного заказа. Истечение уже удержанного купона не
продлевает expiresAt: если confirm пришёл после срока, нужен review.

Нет гарантии оплаты от QR, геолокации или client paymentConfirmed: до POS
подтверждение является доверенным действием staff, дополненным аудитом/лимитами.
Не добавлять самодельный платёжный сервис или распределённый Account commit.

## 7. Ошибки, приватность, lifecycle

| HTTP | Stable codes | Поведение |
| --- | --- | --- |
| 400 | INVALID_REQUEST, INVALID_PRESENTATION | Исправить ввод/код; ничего не начислено |
| 401/403 | AUTH_REQUIRED, WORK_ACCESS_REVOKED | Вход/смена доступа; запрет повторной записи новым order |
| 404 | RESOURCE_NOT_FOUND | Не раскрывать чужие private identities |
| 409 | IDEMPOTENCY_CONFLICT, ORDER_BUSY, QUOTE_EXPIRED, RULES_CHANGED, PROGRAM_PAUSED, COUPON_UNAVAILABLE, CAMPAIGN_LIMIT_REACHED, ALREADY_CLAIMED, PAPER_ALREADY_TRANSFERRED, CORRECTION_REQUIRES_REVIEW | Mapping по состоянию; late paid confirm сохраняет ReviewRequired, где разрешено |
| 429 | RATE_LIMITED | Ограниченный повтор с Retry-After, прежний request/order |
| 503/timeout | TEMPORARILY_UNAVAILABLE | После отправки confirm читать outcome, не считать timeout отменой |

Pending reservation — не поле available balance; coupon reserved не показывать
как spent, но второе redemption запретить. Expiry cleanup не удаляет audit,
и корректность не зависит от того, успел ли отработать worker cleanup.

Account replacement немедленно отзывает local cache/presentation/pending UI;
server resources остаются bound исходному account. Token refresh того же login
не создаёт новый order. Account deletion получает отдельный loyalty consumer:
отзыв grants/reservations и обезличивание журнала по проверенной R-01 политике,
не удаление истории чужого бизнеса и не автоматическое восстановление наград.

Analytics port существующей службы: program_viewed, membership_joined,
coupon_claimed, order_quote_shown, order_confirm_started, order_outcome_viewed,
order_retry_requested. Одна exposure owner в mobile feature session;
server ledger не является второй копией клиентского success event. Properties:
surface, outcome, fixed errorCode, couponSource, app environment; без user/contact,
QR tokens, reasons, order payload или свободного текста. Consent/session guards
применяются прежним app adapter; тесты — in-memory, без production events.

## 8. Ссылки и fixtures

Public URL: `https://coffeepeek.by/loyalty/programs/{programId}`; UUID без user/token.
Guest page показывает условия, точки и установку приложения. Вход продолжает
join один раз, Cancel очищает continuation. После установки повторный скан;
автоматический deferred deep link не предполагается. Campaign URL открывает
program с campaign ID и не выполняет claim. QR presentation не public URL.

Общие fake fixtures Android/iOS: business A с двумя точками и owner/staff,
business B с чужим staff; card 5/6; two eligible drinks; gift и percent campaign;
expired coupon, last-claim race, revoked grant, stale rules, 409 busy, expired
reservation и paid timeout/review. Synthetic identities только локальные.

Начальный [набор fixtures](prototypes/loyalty-v1-fixtures.json) содержит две
синтетические группы, точки, capabilities, семь расчётных примеров и десять
именованных fault scenarios. Проверены JSON и арифметика семи примеров;
fault tests и серверные endpoints ещё не реализованы и не выполнялись.

Проверяемые обязательства BE-01–BE-10: unique grants/claims/transfer/reward,
concurrent quote/confirm/cancel/expiry, последняя campaign capacity, owner revoke
при commit, late confirm review, result replay/fingerprint mismatch, граница
старых/новых card rules в одном basket, recovery после перезапуска, correction
выданной/использованной награды, restore один раз без продления и без создания
награды из отменённого заказа. Это план тестов, не выполненные тесты.

## 9. Миграции и поставка

BE-01 добавляет новые Loyalty* tables и constraints без импорта личных чекинов,
избранного или paper rows. Проверить empty DB и upgrade snapshot на test PG;
сначала additive schema, затем feature-disabled API, затем fake/mobile contract,
ограниченный pilot после R-01. Откат отключает новые writes, сохраняя journal и
порядок исполнения выданных прав; destructive down migration с данными запрещена.
Gateway route/auth tests и DTO compatibility нужны до включения API.

P-03 определяет контракт; BE-01 реализует его, проверяет migrations/locks на
реальной БД и регистрирует codegen handlers. Никаких миграций, account writes,
нового CI или deploy этот документ не выполняет. Старт runtime-реализации
разрешён решением владельца в [P-04](BUSINESS_LOYALTY_PREPARATION.md); production rollout требует отдельного согласования.
