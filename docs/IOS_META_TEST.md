# Meta App Events — эксперимент закрыт

30.11.2026 владелец запросил полное удаление Facebook SDK. Эксперимент TestFlight закрыт: удалены FacebookCore, SwiftPM-зависимость, native session/policy, KMP consent bridge, запрос ATT и настройки автоматического сбора SDK. Приложение больше не инициализирует SDK и не отправляет `coffeepeek_testflight_launch`.

Из workflow iOS TestFlight удалены входной параметр эксперимента, передача Meta Client Token и отдельное разрешение тестовой ветки. Прежние инструкции включения эксперимента больше не применяются. Обычная доставка из main и ручная доставка из develop/codex/ios-native сохранены.

Публичный `FacebookAppID` остаётся в обоих iOS Info.plist только для `source_application` при публикации в Instagram Stories через URL scheme. Это не зависимость от SDK. PostHog, Firebase, Google Sign-In и feature attribution не меняются.

## Проверка удаления

База: `1d96f60aba3f9062294b55717f2b2f660eb1e594`, ветка `codex/migration-remove-facebook-sdk`. Marketing version остаётся `2.0.1`; номер новой сборки вычисляется из истории коммитов.

План проверки: non-UI iOS configuration/startup/registration contracts и release tests; синтаксис изменённого Swift; Android `directSandbox` assembly с packaged DEX/runtime и Sandbox isolation checks; root function-body limits. Сравнение структуры Xcode-проекта должно подтвердить сохранение остальных зависимостей и исходников. На Linux недоступна нативная Xcode-компиляция/подпись; устройство и приложение не запускаются, события в реальные аналитические сервисы не отправляются.

Проверки 30.11.2026 на Linux, исходники из указанной базы с удалением SDK:

- `assembleDirectSandbox verifyFunctionBodyLimits --max-workers=6 --offline`: PASS, 52 с; DEX/runtime и Sandbox isolation PASS, 123 прежних нарушения function-body limits, 0 новых. APK `com.coffeepeek.sandbox`, `2.0.1-sandbox` (3513), SHA-256 `f8486b863d7e61085b9bcaa4fa61121ce56caa7078101aaa9ae8011127bbd4e0`; среди 36 DEX нет классов `com.facebook`.
- Все 54 iOS tooling/portable Swift contract-теста PASS без пропусков. Первая попытка дала 6 ошибок из-за недоступного для записи системного Swift/Clang cache; повторный запуск с `CLANG_MODULE_CACHE_PATH` в `/tmp` прошёл без изменений исходников. Это не нативная сборка iOS.
- Все 59 release-тестов PASS без пропусков; изменённый `CoffeePeekApp.swift` прошёл `swiftc -frontend -parse`; `git diff --check` PASS.

Номер APK относится к локальной проверке до нового коммита; CI вычисляет новый build number по своей исходной ревизии. Xcode/macOS compile, подпись и ручные проверки на устройстве локально не выполнялись.

Xcode-проект изменён структурно через Swift/XcodeProj. Проверка OpenStep-дерева: удалены только 7 объектов Meta и их ссылки из 5 массивов; остальные значения и порядок элементов сохранены, включая local KMP package и Firebase resource reference. Сериализатор пересортировал определения объектов и нормализовал часть комментариев/кавычек, поэтому текстовый diff больше функционального. После финальной сериализации повторно прошли 7 Meta removal contracts и 4 native-controller registration contracts.
