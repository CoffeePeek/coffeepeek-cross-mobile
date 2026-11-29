"""Static native-boundary contract; no UI, SDK, network, account or device."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCE_ROOTS = (
    "iosApp/iosApp",
    "iosXtool/CoffeePeek/Sources/CoffeePeek",
    "composeApp/src/iosMain",
)
RETIRED_RUNTIME = re.compile(
    r"\b(?:FBSDKCoreKit|FacebookCore|MetaAppEventsTestSession|MetaAppEventsTestPolicy|"
    r"IosMetaAppEventsConsent|AppTrackingTransparency|ATTrackingManager)\b"
)


class MetaPolicyTest(unittest.TestCase):
    def test_app_sources_have_no_meta_session_or_tracking_permission_calls(self):
        sources = [path for root in SOURCE_ROOTS for path in (ROOT / root).rglob("*")
                   if path.suffix in {".swift", ".kt"}]
        self.assertTrue(sources)
        for path in sources:
            with self.subTest(source=str(path.relative_to(ROOT))):
                self.assertNotRegex(path.read_text(encoding="utf-8"), RETIRED_RUNTIME)


if __name__ == "__main__":
    unittest.main()
