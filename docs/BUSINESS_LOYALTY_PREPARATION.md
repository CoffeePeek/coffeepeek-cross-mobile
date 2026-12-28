# Loyalty V1 — P-04: границы и порядок реализации

> **История.** Модель с купонами, кошельком и кассой отменена 27.12.2026 и удалена из приложений.
> Действует [README фичи](../feature/loyalty/README.md) и эпик [tracker #108](https://github.com/CoffeePeek/coffeepeek-tracker/issues/108).

Дата: 2026-12-12. Mobile source: `01a847274a7e04a14aa9c2b0aeed23c20f07bcba`.
Ветка подготовки: `codex/migration-loyalty-preparation` от этого checkpoint.

Актуализация 2026-12-18: этот документ фиксирует границы и условия на момент
подготовки. Общая клиентская реализация и отдельный сценарий QR-чекина
уже влиты через [#539](https://github.com/CoffeePeek/coffeepeek-cross-mobile/pull/539).
Текущие точки входа см. в [README фичи](../feature/loyalty/README.md).
Открытых mobile PR при проверке не найдено; новая ветка не основана на main.

## Условие начала runtime-реализации

[Legacy exit](../feature/LEGACY_EXIT_PLAN.md) не имеет полного актуального
evidence завершения. В исходниках остаются `base/BaseViewModel.kt`, preferences,
session migration и platform wrappers; некоторые нужны для совместимости.
Наличие этих файлов само по себе не доказывает дефект и не разрешает удаление.
Device/Native acceptance прежних срезов нельзя переаттестовать чтением кода.

Владелец 2026-12-12 явно выбрал: «Разрешаю начать реализацию лояльности сейчас,
до завершения остальных legacy gates». P-04 закрыта по этому решению о приоритете,
а не по утверждению о завершении legacy exit. Legacy gates сохраняются в своём плане.
Разрешён следующий runtime checkpoint: BE-01, затем зависимые задачи по контракту.
Это не разрешение на production migrations/deploy или реальные операции клиентов.

## Входы и владельцы

- Android: личный профиль → карточки/купоны; Shop entry → программа; business
  graph → выбор точки, scanner, owner forms. Root владеет маршрутом, loyalty
  entry — состоянием/экранами; shop/profile получают callbacks/API, не impl.
- iOS: native root → зарегистрированный loyalty controller; SwiftUI/UIKit
  получает snapshots и команды общей Kotlin-сессии. Нет нового Compose fallback.
- Public link → root → программа → auth continuation, один возврат; Cancel
  очищает продолжение. При замене аккаунта старое намерение отзывается.
- `feature/loyalty/{api,domain,data,impl}` создаются первым рабочим read-срезом.
  Domain хранит правила/порты; data — DTO/cache; impl — MVI и native sessions.
  ComposeApp собирает DI/navigation/session/analytics adapters.

## Сотрудник без owned businesses

Существующий `BusinessSessionState` содержит businessMode/hasBusinesses/ownedIdentities.
Текущий main graph выбирает business mode по ownership session. Это не готовый
доступ сотрудника: нельзя подменять hasBusinesses или добавлять фиктивное владение.

Предлагается минимальный loyalty API контракт рабочего доступа: разрешённые
точки, роли и ревизия доступа. Composition объединяет ownership access с этим
контрактом для доступности рабочего режима и передаёт root callbacks выбора
точки. Ownership продолжает отвечать за claims/owner editor; loyalty — за staff
operations. Ни один feature не импортирует чужие domain/data/impl.
Server проверяет грант при каждом действии, root mode не является полномочием.

## Следующие срезы после разрешения старта

1. BE-01/02: новые таблицы и staff authorization с PostgreSQL контрактами.
2. Read API + KMP boundary + guest/auth entry без записей купонов.
3. Join/campaign claim и общий wallet на обеих платформах.
4. Единый quote/reserve/confirm/reconcile, затем исправления и перенос бумаги.
5. Остальные acceptance/pilot gates по основному плану.

Кодовые checkpoint должны сохранять Android assembly/DEX и relevant tests;
iOS требует выполненные Native contracts и полный Xcode compile/link.
Новый код не размещается в legacy или business UI корневой композиции.
