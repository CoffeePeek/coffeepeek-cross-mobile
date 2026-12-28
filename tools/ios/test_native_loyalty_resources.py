import json
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SHARED = ROOT / "feature/loyalty/impl/src/commonMain/composeResources"


class NativeLoyaltyResourceContractTest(unittest.TestCase):
    """The shared Kotlin code picks a key, and iOS looks the same key up in NativeLoyalty."""

    def test_native_table_repeats_the_shared_texts(self):
        for locale, folder in (("en", "values"), ("ru", "values-ru"), ("be", "values-be")):
            items = ET.parse(SHARED / folder / "strings.xml").getroot().findall("string")
            expected = {item.attrib["name"]: item.text for item in items}
            native = {}
            table = ROOT / f"iosApp/iosApp/{locale}.lproj/NativeLoyalty.strings"
            for line in table.read_text(encoding="utf-8").splitlines():
                match = re.fullmatch(r'"([^"\\]+)"\s*=\s*("(?:[^"\\]|\\.)*");', line)
                if match:
                    native[match[1]] = json.loads(match[2]).replace("%%", "%")
            with self.subTest(locale=locale):
                self.assertTrue(expected)
                self.assertEqual(expected, native)


if __name__ == "__main__":
    unittest.main()
