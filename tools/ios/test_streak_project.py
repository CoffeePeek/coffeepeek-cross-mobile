import json
import plistlib
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class StreakProjectTest(unittest.TestCase):
    def test_extensions_are_embedded_in_native_target(self):
        project = (ROOT / "iosApp/iosApp.xcodeproj/project.pbxproj").read_text(encoding="utf-8")
        app = plistlib.loads((ROOT / "iosApp/iosApp/Info.plist").read_bytes())
        self.assertTrue(app["NSSupportsLiveActivities"])
        self.assertIn("remote-notification", app["UIBackgroundModes"])
        self.assertTrue(any("coffeepeek" in item["CFBundleURLSchemes"] for item in app["CFBundleURLTypes"]))
        self.assertIn("Embed App Extensions", project)
        self.assertEqual(2, project.count('productType = "com.apple.product-type.app-extension"'))
        for target in ("StreakActivity", "StreakNotificationService"):
            config = (ROOT / f"iosApp/Configuration/{target}.xcconfig").read_text(encoding="utf-8")
            self.assertIn(f"PRODUCT_BUNDLE_IDENTIFIER = com.coffeepeek.{target}", config)
            self.assertIn(f"{target}Signing.xcconfig", config)
            self.assertIn(f"{target}/Info.plist", project)
        definitions = set(re.findall(r"(?m)^\s*(57EAA[A-F0-9]{19})(?: /\*.*?\*/)? = \{", project))
        self.assertEqual(definitions, set(re.findall(r"\b57EAA[A-F0-9]{19}\b", project)))

    def test_original_mascots_and_all_three_languages_are_packaged(self):
        widget = ROOT / "iosApp/StreakActivity"
        for stage in ("Evening", "Hour", "Minutes"):
            assets = widget / "Assets.xcassets" / f"Streak{stage}.imageset"
            image = json.loads((assets / "Contents.json").read_text())["images"][0]["filename"]
            self.assertTrue((assets / image).read_bytes().startswith(b"\x89PNG"))
        self.assertTrue((ROOT / "iosApp/StreakNotificationService/StreakMorning.png").read_bytes().startswith(b"\x89PNG"))
        for locale in ("en", "ru", "be"):
            self.assertIn("streak_midnight", (widget / f"{locale}.lproj/StreakStrings.strings").read_text(encoding="utf-8"))
        self.assertEqual((ROOT / "iosApp/iosApp/CoffeePeekApp.swift").read_text(encoding="utf-8"),
                         (ROOT / "iosXtool/CoffeePeek/Sources/CoffeePeek/CoffeePeekApp.swift").read_text(encoding="utf-8"))
