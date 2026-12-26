"""Non-UI contracts: both iOS launchers can receive web links and the app's own URL scheme."""

import plistlib
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APPS = ("iosApp/iosApp/CoffeePeekApp.swift", "iosXtool/CoffeePeek/Sources/CoffeePeek/CoffeePeekApp.swift")


def schemes(info):
    return [scheme for kind in info.get("CFBundleURLTypes", []) for scheme in kind["CFBundleURLSchemes"]]


class LinkConfigurationTest(unittest.TestCase):
    def test_both_launchers_declare_the_streak_scheme(self):
        for path in ("iosApp/iosApp/Info.plist", "iosXtool/CoffeePeek/Info.plist"):
            self.assertIn("coffeepeek", schemes(plistlib.loads((ROOT / path).read_bytes())), path)

    def test_google_callback_does_not_replace_the_streak_scheme(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / "iosApp/Configuration").mkdir(parents=True)
            (root / "iosXtool/CoffeePeek").mkdir(parents=True)
            for path in ("iosApp/configure-auth.py", "iosXtool/CoffeePeek/Info.plist"):
                (root / path).write_bytes((ROOT / path).read_bytes())
            (root / "iosApp/Configuration/Local.xcconfig").write_text(
                "GOOGLE_IOS_CLIENT_ID = 1-a.apps.googleusercontent.com\n"
                "GOOGLE_WEB_CLIENT_ID = 1-b.apps.googleusercontent.com\n"
                "GOOGLE_REVERSED_CLIENT_ID = com.googleusercontent.apps.1-a\n", encoding="utf-8")
            subprocess.run([sys.executable, str(root / "iosApp/configure-auth.py")], check=True, capture_output=True)
            info = plistlib.loads((root / "iosXtool/CoffeePeek/.build/Info.plist").read_bytes())
        self.assertEqual(schemes(info), ["coffeepeek", "com.googleusercontent.apps.1-a"])

    def test_the_signed_app_claims_the_public_domain(self):
        entitlements = plistlib.loads((ROOT / "iosApp/iosApp/CoffeePeek.entitlements").read_bytes())
        self.assertIn("applinks:coffeepeek.by", entitlements["com.apple.developer.associated-domains"])

    def test_both_launchers_forward_urls_and_web_activities(self):
        for path in APPS:
            source = (ROOT / path).read_text(encoding="utf-8")
            for entry in (r"\.onOpenURL", r"\.onContinueUserActivity\(NSUserActivityTypeBrowsingWeb\)"):
                self.assertRegex(source, entry, path)
            self.assertEqual(len(re.findall(r"handleAppLink\(link:", source)), 2, path)


if __name__ == "__main__":
    unittest.main()
