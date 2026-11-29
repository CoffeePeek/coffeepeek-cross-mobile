"""Non-UI build contracts for retiring the Meta SDK while retaining story sharing."""
import json
from pathlib import Path
import plistlib
import unittest

from test_native_controller_registration import compiled_swift_names

ROOT = Path(__file__).resolve().parents[2]
PLISTS = ("iosApp/iosApp/Info.plist", "iosXtool/CoffeePeek/Info.plist")


class MetaConfigurationTest(unittest.TestCase):
    def test_native_build_has_no_facebook_package_or_linked_product(self):
        project = ROOT / "iosApp/iosApp.xcodeproj"
        lock = json.loads((project / "project.xcworkspace/xcshareddata/swiftpm/Package.resolved").read_text())
        self.assertTrue(lock["pins"], "Unrelated native dependencies must remain pinned")
        for pin in lock["pins"]:
            self.assertNotIn("facebook", pin["identity"].lower())
            self.assertNotIn("facebook-ios-sdk", pin["location"].lower())
        for path in (project / "project.pbxproj", ROOT / "iosXtool/CoffeePeek/Package.swift"):
            source = path.read_text(encoding="utf-8")
            self.assertNotRegex(source, r"facebook-ios-sdk|FacebookCore|FBSDKCoreKit")

    def test_sdk_configuration_and_tracking_prompt_are_absent_from_both_apps(self):
        for path in PLISTS:
            with self.subTest(app=path):
                info = plistlib.loads((ROOT / path).read_bytes())
                self.assertNotIn("NSUserTrackingUsageDescription", info)
                sdk_keys = {key for key in info
                            if key.startswith(("Facebook", "FBSDK", "CoffeePeekMeta"))}
                self.assertEqual({"FacebookAppID"}, sdk_keys)

    def test_build_settings_no_longer_enable_or_configure_meta(self):
        shared = (ROOT / "iosApp/Configuration/Shared.xcconfig").read_text(encoding="utf-8")
        self.assertNotRegex(shared, r"(?m)^META_[A-Z_]+\s*=")
        self.assertFalse((ROOT / "tools/ios/configure_meta_test.py").exists())

    def test_retired_meta_sources_are_not_compiled(self):
        retired = {"MetaAppEventsTestPolicy.swift", "MetaAppEventsTestSession.swift"}
        self.assertFalse(retired & compiled_swift_names())
        for name in retired:
            self.assertFalse((ROOT / "iosApp/iosApp" / name).exists())

    def test_instagram_stories_keeps_its_public_source_id_and_url_scheme(self):
        app_ids = set()
        for path in PLISTS:
            info = plistlib.loads((ROOT / path).read_bytes())
            app_ids.add(info["FacebookAppID"])
            self.assertRegex(info["FacebookAppID"], r"^[0-9]+$")
            self.assertIn("instagram-stories", info["LSApplicationQueriesSchemes"])
            self.assertTrue(info["NSPhotoLibraryAddUsageDescription"])
        self.assertEqual(1, len(app_ids), "Both launchers must identify the same sharing app")
        delivery = (ROOT / "iosXtool/CoffeePeek/Sources/CoffeePeek/CommunityStoryDelivery.swift").read_text()
        self.assertIn('forInfoDictionaryKey: "FacebookAppID"', delivery)
        self.assertIn("instagram-stories://share?source_application=", delivery)

    def test_independent_analytics_configuration_remains_available(self):
        info = plistlib.loads((ROOT / PLISTS[0]).read_bytes())
        self.assertEqual("$(POSTHOG_ENABLE_DEV)", info["PostHogEnableDev"])
        self.assertEqual("$(POSTHOG_PROJECT_TOKEN)", info["PostHogProjectToken"])
        shared = (ROOT / "iosApp/Configuration/Shared.xcconfig").read_text(encoding="utf-8")
        self.assertRegex(shared, r"(?m)^POSTHOG_ENABLE_DEV = NO$")
        self.assertRegex(shared, r"(?m)^POSTHOG_PROJECT_TOKEN =\s*$")


if __name__ == "__main__":
    unittest.main()
