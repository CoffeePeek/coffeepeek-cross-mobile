from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[2]


class ReleaseVersioningTest(unittest.TestCase):
    def test_android_uses_shared_marketing_version_and_separate_build_number(self):
        config = (ROOT / 'iosApp/Configuration/Shared.xcconfig').read_text(encoding='utf-8')
        offset = int(re.search(r'^BUILD_NUMBER_OFFSET = ([0-9]+)$', config, re.MULTILINE).group(1))
        self.assertGreaterEqual(offset, 1000)
        gradle = (ROOT / 'composeApp/build.gradle.kts').read_text(encoding='utf-8')
        self.assertIn('file("iosApp/Configuration/Shared.xcconfig")', gradle)
        self.assertIn('val appVersionName: Provider<String> = appVersionConfig.map { config ->', gradle)
        self.assertIn('^MARKETING_VERSION = ', gradle)
        self.assertNotRegex(gradle, r'appVersionCode\.map \{ "[0-9]+\.[0-9]+\.[0-9]+\.\$it" \}')
        self.assertIn('gitCommitCount.zip(appBuildNumberOffset) { count, offset -> count + offset }', gradle)
        self.assertNotIn('"--all"', gradle)
        self.assertIn('commandLine("git", "rev-list", "--count", "HEAD")', gradle)

    def test_release_workflows_limit_publication_and_never_raise_server_policy(self):
        android = (ROOT / '.github/workflows/android-apk.yml').read_text(encoding='utf-8')
        ios = (ROOT / '.github/workflows/ios-testflight.yml').read_text(encoding='utf-8')
        self.assertNotIn('develop', android)
        self.assertIn("if: github.ref == 'refs/heads/main'", android)
        self.assertIn('push:\n    branches: [main]\n', ios)
        self.assertIn(
            "  upload:\n    if: >-\n"
            "      github.ref == 'refs/heads/main' ||\n"
            "      (github.event_name == 'workflow_dispatch' &&\n"
            "       (github.ref == 'refs/heads/develop' ||\n"
            "        github.ref == 'refs/heads/codex/ios-native' ||\n"
            "        (github.ref == 'refs/heads/codex/migration-ios-meta-test' && inputs.meta_app_events_test)))\n"
            "    runs-on:",
            ios,
        )
        for workflow in (android, ios):
            self.assertNotIn('/android/version', workflow)
            self.assertNotIn('/ios/version', workflow)
            self.assertNotIn('publish_android_release.py --publish', workflow)
        self.assertIn('Publish to Play internal testing', android)
        self.assertIn('--request POST', android)  # APK registration remains a draft.

    def test_meta_experiment_defaults_off_and_requires_manual_dispatch(self):
        workflow = (ROOT / '.github/workflows/ios-testflight.yml').read_text(encoding='utf-8')
        self.assertIn('meta_app_events_test:\n', workflow)
        self.assertIn('        type: boolean\n        default: false', workflow)
        self.assertIn("github.event_name == 'workflow_dispatch' && inputs.meta_app_events_test", workflow)
        self.assertIn('secrets.META_CLIENT_TOKEN', workflow)
        self.assertNotIn("startsWith(github.ref, 'refs/heads/codex/')", workflow)

    def test_ios_build_is_an_integer_commit_count_and_archive_checks_both_versions(self):
        config = (ROOT / 'iosApp/Configuration/Shared.xcconfig').read_text(encoding='utf-8')
        self.assertRegex(config, r'(?m)^MARKETING_VERSION = [0-9]+\.[0-9]+\.[0-9]+$')
        workflow = (ROOT / '.github/workflows/ios-testflight.yml').read_text(encoding='utf-8')
        self.assertIn('COMMIT_COUNT=$(git rev-list --count HEAD)', workflow)
        self.assertIn('IOS_BUILD_NUMBER=$((BUILD_NUMBER_OFFSET + COMMIT_COUNT))', workflow)
        self.assertIn("os.environ['IOS_BUILD_NUMBER']", workflow)
        self.assertNotIn('GITHUB_RUN_NUMBER', workflow)
        self.assertIn("Print :CFBundleVersion", workflow)
        self.assertIn("Print :CFBundleShortVersionString", workflow)

    def test_develop_distribution_is_separate_from_production_publication(self):
        workflow = (ROOT / '.github/workflows/android-firebase-develop.yml').read_text(encoding='utf-8')
        self.assertIn('branches: [develop]', workflow)
        self.assertEqual(2, workflow.count("if: github.ref == 'refs/heads/develop'"))
        self.assertIn(':composeApp:assembleDirectDebug', workflow)
        self.assertIn("metadata['applicationId'] == 'com.coffeepeek.debug'", workflow)
        self.assertIn('secrets.FIREBASE_GOOGLE_SERVICES_JSON_DEBUG', workflow)
        self.assertIn('appId: ${{ needs.build_apk.outputs.firebase_app_id }}', workflow)
        self.assertNotIn('secrets.FIREBASE_APP_ID_ANDROID', workflow)
        self.assertNotIn('assembleDirectRelease', workflow)
        self.assertIn('Distribute APK to Firebase', workflow)
        for production_action in ('publish_play:', 'publish_apk:', 'upload-google-play', 'VPS_',
                                  '/android/version', '/ios/version', 'publish_android_release.py --publish'):
            self.assertNotIn(production_action, workflow)


if __name__ == '__main__':
    unittest.main()
