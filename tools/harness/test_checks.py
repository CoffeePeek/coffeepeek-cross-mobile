from checks import selected_checks
from test_workspace import GitFixture


class CheckSelectionTest(GitFixture):
    def checks(self, paths):
        return {item["id"]: item for item in selected_checks(self.root, paths)}

    def test_swift_requires_xcode_not_only_parse(self):
        checks = self.checks(["iosXtool/CoffeePeek/Sources/CoffeePeek/Card.swift"])
        self.assertEqual("macos", checks["xcode-simulator"]["platform"])
        self.assertNotIn("-parse", checks["xcode-simulator"]["argv"])
        self.assertNotIn("android", checks)

    def test_common_domain_data_changes_include_contracts_and_both_platforms(self):
        self.put("feature/shop/data/build.gradle.kts")
        checks = self.checks(["feature/shop/data/src/commonMain/Backend.kt"])
        self.assertIn(":feature:shop:data:testDebugUnitTest", checks["android"]["argv"])
        self.assertIn(":composeApp:assembleDirectDebug", checks["android"]["argv"])
        self.assertIn(":feature:shop:data:iosSimulatorArm64Test", checks["kotlin-native"]["argv"])

    def test_android_source_does_not_schedule_native_build(self):
        self.put("core/media/build.gradle.kts")
        checks = self.checks(["core/media/src/androidMain/Photo.kt"])
        self.assertIn("android", checks)
        self.assertNotIn("xcode-simulator", checks)

    def test_docs_only_does_not_build_app(self):
        self.assertEqual({"document-paths", "diff-whitespace"}, set(self.checks(["AGENTS.md"])))

    def test_build_configuration_broadens_verification(self):
        checks = self.checks(["gradle/libs.versions.toml"])
        self.assertIn("testDebugUnitTest", checks["android"]["argv"])
        self.assertIn("xcode-simulator", checks)

    def test_codex_configuration_is_not_an_app_build_dependency(self):
        self.assertNotIn("android", self.checks([".codex/config.toml"]))

    def test_harness_changes_use_own_unit_suite(self):
        self.assertIn("tools-harness", self.checks(["tools/harness/publication.py"]))

    def test_all_gradle_invocations_limit_workers_and_are_never_instrumented(self):
        checks = self.checks(["settings.gradle.kts"])
        for value in checks.values():
            if value["argv"][0] == "./gradlew":
                self.assertIn("--max-workers=6", value["argv"])
                self.assertFalse(any("connected" in argument.lower() for argument in value["argv"]))
