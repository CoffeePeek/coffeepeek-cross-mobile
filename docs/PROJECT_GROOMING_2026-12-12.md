# CoffeePeek Project #6 — груминг 2026-12-12

Снимок [GitHub Project CoffeePeek](https://github.com/orgs/CoffeePeek/projects/6)
после переноса backlog лояльности и проверки прежних задач. Основание статусов —
issues, история и описания PR, результаты GitHub Actions и проверка включения
коммитов в main. Устройства, production API, фактическое качество функций
и поведение пользователей в ходе груминга не проверялись.

## Итог проекта

| Статус | До | После | Смысл снимка |
| --- | --- | --- | --- |
| Done | 119 | 121 | Закрытые issues; две серверные реализации закрыты в этом груминге |
| Preview | 0 | 6 | Код есть; остаются условия приёмки, проверки или rollout |
| In Progress | 5 | 2 | Межплатформенный эпик и ранее отмеченное исправление уведомлений |
| Todo | 5 | 7 | Задачи для следующего планирования |
| Backlog | 6 | 44 | Отложенные или зависимые задачи |
| Всего | 135 | 180 | 59 открытых и 121 закрытая issue; архивирование не выполнялось |

119 прежних Done-карточек сохранили статус; их issues закрыты как completed.
Это проверка согласованности состояния, а не новая аттестация их runtime-поведения.
Карточек без статуса и дублей новых задач по итоговой проверке нет.

## Лояльность V1

Полный [план и карта 39 задач](BUSINESS_LOYALTY_V1_PLAN.md) сохранены в репозитории,
а продуктовый план также опубликован в
[эпике #319](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/319).

- Созданы 38 issues; прежняя #318 использована для P-01, #319 — для эпика.
- Все 39 задач добавлены в Project #6 и связаны с эпиком как sub-issues.
- Установлены 65 штатных blocked-by зависимостей и ссылки в описаниях.
- Backend: 10 задач, cross-mobile: 7 KMP + 7 Android + 7 iOS; продукт и запуск:
  8 задач, включая сохранённую P-01 в мобильном репозитории.
- P-01 и P-04 — Todo; 37 зависимых задач — Backlog. Ни одна реализация
  лояльности не отмечена выполненной или начатой только по наличию плана.
- Team заполнен для Backend, Android, iOS и Product. Для семи общих KMP-задач
  поле Team оставлено пустым: существующий список команд не содержит KMP,
  общая ответственность явно указана в заголовках и эпике.

## Что закрыто в этом груминге

| Issue | Основание закрытия | Что не подтверждено этим закрытием |
| --- | --- | --- |
| [Backend #389: API полки](https://github.com/CoffeePeek/coffeepeek-backend/issues/389) | Реализация в main через PR #392, успешный build_and_test | Ручная приёмка клиентов и весь production-каталог |
| [Backend #390: cutout pipeline](https://github.com/CoffeePeek/coffeepeek-backend/issues/390) | Реализация в main через PR #392; в PR сохранены PostgreSQL/Python и малый CPU canary | Включение worker и массовый production-backfill |

Подтверждённый merge —
[Backend PR #392](https://github.com/CoffeePeek/coffeepeek-backend/pull/392),
SHA `ddb08533d4a1d62567e07da52bd770221e8e9bc9`.
[Workflow 48621204104](https://github.com/CoffeePeek/coffeepeek-backend/actions/runs/48621204104)
на этом SHA содержит успешные build_and_test и deploy_vps. Эти результаты
обновляют более раннюю запись в описании PR о локальном состоянии, но не
подтверждают включение worker, успешность всех production-операций или backfill.
Деплой/обработка данных в ходе груминга не запускались.

## Что находится в Preview

| Issue | Что реализовано | Что осталось |
| --- | --- | --- |
| [Backend #391](https://github.com/CoffeePeek/coffeepeek-backend/issues/391) | Интеграция импорта и управляемый backfill в PR #392 | Разрешение на production rollout, включение worker, canary, полный проход и статистика ready/fallback/failed/missing |
| [Mobile #471](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/471) | Scan recovery, OCR и native segmentation в PR #479 | Уточнить критерии общей задачи с пустой постановкой и записать Android/iOS-приёмку |
| [Mobile #317](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/317) | Исходная идея полки обжарщика реализована кодом PR #484 | Принять результат по #481–#483, не разрабатывать вторую полку |
| [Mobile #481, KMP](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/481) | Контракт, state, Sandbox и компоненты PR #484 | Matching успешное выполнение relevant JVM/Native проверок, счётчики и evidence |
| [Mobile #482, Android](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/482) | Compose-полка PR #484 | Assembly/DEX/function limits, ручной Sandbox: pagination/retry/409, cutout/card, темы и доступность |
| [Mobile #483, iOS](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/483) | Native SwiftUI-полка PR #484 | Полный Xcode/framework link, выполненные Native contracts, ручные iOS-сценарии |

[Mobile PR #484](https://github.com/CoffeePeek/coffeepeek-cross-mobile/pull/484)
merged в develop; включение merge-коммита
`6e215e07fa171afd2063d21de144c52313317e3f` в main проверено через compare:
`behind_by=0`. На самом merge-SHA
[Android run 48558382630](https://github.com/CoffeePeek/coffeepeek-cross-mobile/actions/runs/48558382630)
завершился failure,
[iOS run 48558383086](https://github.com/CoffeePeek/coffeepeek-cross-mobile/actions/runs/48558383086)
имеет отменённые build и kotlin-native-tests.

Это исходные результаты конкретного SHA, не утверждение о сбое текущего main.
Подходящее более позднее успешное свидетельство и ручная приёмка в рамках
груминга не установлены. Поэтому незавершённые критерии не были закрыты
по одному факту merge. Базовые правила автоматизации develop → Preview,
main → Done не менялись; эти карточки вручную оставлены в Preview по
перечисленным открытым критериям.

[Mobile PR #479](https://github.com/CoffeePeek/coffeepeek-cross-mobile/pull/479)
даёт основание отметить реализацию по #471, но не заменяет отсутствующие
продуктовые критерии и ручную проверку парсинга.

## Что остаётся In Progress

| Issue | Фактическое состояние | Следующий шаг |
| --- | --- | --- |
| [Mobile #478: полки BE/Web/Mobile](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/478) | Эпик частично реализован: backend готов, client-код есть, web и управление полкой кофейни остаются | Закрыть Preview-gates, продолжить Web #51/#52 и Mobile #316; админку не считать выполненной по чтению полки обжарщика |
| [Mobile #428: уведомление о правке](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/428) | Сохранён прежний статус доски; открытый связанный PR и подтверждённое завершение не найдены | Подтвердить текущую работу/ответственного, воспроизвести на актуальной сборке, исправить mapping destination и проверить переход |

У #428 In Progress отражает прежнюю отметку на доске. Свежая активная разработка
не доказана наличием PR; это явно записано в задаче, вместо предположения о готовности.

## Что находится в Todo

| Issue | Следующее действие |
| --- | --- |
| [Mobile #318 / P-01](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/318) | Закрепить правила обеих механик лояльности, сроки, совмещение, возвраты и перенос бумаги |
| [Tracker #73 / P-04](https://github.com/CoffeePeek/coffeepeek-tracker/issues/73) | Проверить legacy exit и определить разрешённый старт реализации loyalty |
| [Mobile #316](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/316) | Проработать управление полкой кофейни, права владельца и модерацию; полка обжарщика это не закрывает |
| [Mobile #356](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/356) | Уточнить экран/платформу и ожидаемую геометрию по скриншоту «Довести линии до конца» |
| [Mobile #429](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/429) | Воспроизвести неактивную кнопку кофейни в деталях правки, проверить canonical identity и переход |
| [Mobile #477](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/477) | Воспроизвести cold/warm universal-link вход на iOS и проследить attribution/root/auth; исходная гипотеза о двух очередях требует перепроверки |
| [Web #51](https://github.com/CoffeePeek/coffeepeek-cross-web/issues/51) | Подключить coffeeShelf и версионную пагинацию; серверная реализация #389 уже завершена |

В проверенном мобильном source `09a32def4` native root уже наблюдает
`Navigator.nativePendingLink`. Это уточняет исходное описание #477, но не
доказывает исправление наблюдавшейся пользователем ошибки.

## Что остаётся в Backlog

44 карточки состоят из 37 зависимых задач лояльности, её эпика #319 и шести
прежних продуктовых задач:

| Issue | Условие продолжения |
| --- | --- |
| [Tracker #67: расписание](https://github.com/CoffeePeek/coffeepeek-tracker/issues/67) | Согласовать конкретный сценарий удобного редактирования дней/часов; соседняя закрытая #68 не является доказательством выполнения |
| [Mobile #420: внешний вид ленты](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/420) | Продуктовое решение с учётом прежнего комментария сохранить пространство у вертикальных фото |
| [Mobile #320: тип пользователя](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/320) | Решить необходимость нового registration flow при текущем claim/business mode, затем согласовать подтверждение |
| [Mobile #321: пост кофейни](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/321) | Уточнить минимальный пост, автора, полномочия и модерацию |
| [Mobile #322: пост обжарщика](https://github.com/CoffeePeek/coffeepeek-cross-mobile/issues/322) | Отложенная идея, нужно отдельное решение о приоритете |
| [Web #52: glass shelves UI](https://github.com/CoffeePeek/coffeepeek-cross-web/issues/52) | Реализация Web #51 и ручная web-приёмка |

Семь прежних issues #316–#322, отсутствовавших на доске, добавлены без создания
дублей. Для #318/#319 это также обеспечило сохранение истории лояльности.
Для всех 21 прежних открытых задач вне нового loyalty-backlog обновлены описания:
основание статуса, что осталось и следующий шаг. Неопределённые идеи не закрывались
автоматически как not_planned. Assignees, приоритеты, workflow и schema проекта
не менялись; у новых задач приоритет требует планирования с владельцем.

## Проверка и ограничения

После записи выполнено повторное чтение GitHub. Подтверждены:

- 180 карточек, 59 открытых и 121 закрытая issue, согласованные Status-поля;
- 39 задач loyalty, каждая ровно один раз в проекте, все остаются открытыми;
- 39 sub-issues эпика #319 и точное соответствие всех 65 blocked-by зависимостей;
- реальные ссылки в описаниях, команды и статусы новых задач.

Оригинальные снимки до/после, сопоставление ID, результаты чтения и локальные
скрипты сохранены вне tracked sources в `/tmp/coffeepeek-groom-20261212/`.
Это диагностические материалы текущей сессии, не постоянное хранилище проекта.
Ссылки на задачи и основания решений находятся в этом отчёте и в GitHub.
Документальные проверки выполняются через CoffeePeek harness; app builds,
устройства, новые CI-запуски и реальные account/data writes не выполнялись.
Актуальные дальнейшие статусы нужно читать в GitHub, а не считать снимок живой доской.

Во время работы в основном checkout появились параллельные изменения auth,
profile и native iOS. Для проверки только трёх документов этой задачи создан
отдельный временный локальный clone от `09a32def4` с копиями этих документов.
Его независимый Git binding не меняет binding выбранной пользователем рабочей
копии. В нём выполняются doctor, plan и verify для Markdown; общий план основной
рабочей копии не выдаётся за проверенный вместе с чужими изменениями.
