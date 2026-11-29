import contextlib
import io
from pathlib import Path
import plistlib
import tempfile
import unittest

import configure_meta_test as meta
from test_native_controller_registration import compiled_swift_names

SHARED = "META_APP_ID = 123456789\n"
TOKEN = "testfixturetoken123456789"


class MetaConfigurationTest(unittest.TestCase):
    def test_disabled_build_does_not_require_or_use_token(self):
        result = meta.configuration({"META_CLIENT_TOKEN": TOKEN}, SHARED)
        self.assertEqual(result, {"META_APP_EVENTS_TEST_ENABLED": "NO", "META_CLIENT_TOKEN": ""})

    def test_enabled_build_uses_configured_id_and_client_token(self):
        result = meta.configuration({"META_APP_EVENTS_TEST_ENABLED": "true", "META_CLIENT_TOKEN": TOKEN}, SHARED)
        self.assertEqual(result["META_APP_ID"], "123456789")
        self.assertEqual(result["META_CLIENT_TOKEN"], TOKEN)
        self.assertEqual(result["META_APP_EVENTS_TEST_ENABLED"], "YES")

    def test_invalid_configuration_cannot_modify_local_settings_or_log_token(self):
        for key, value in (("META_APP_ID", "123\nOTHER=value"), ("META_CLIENT_TOKEN", TOKEN + "\n"),
                           ("META_CLIENT_TOKEN", ""), ("META_APP_EVENTS_TEST_ENABLED", "YES")):
            with self.subTest(key=key), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                shared, local = root / "Shared.xcconfig", root / "Local.xcconfig"
                shared.write_text(SHARED)
                local.write_text("EXISTING = unchanged\n")
                env = {"META_APP_EVENTS_TEST_ENABLED": "true", "META_CLIENT_TOKEN": TOKEN, key: value}
                output = io.StringIO()
                with contextlib.redirect_stdout(output), self.assertRaises(ValueError) as error:
                    meta.write_configuration(env, shared, local)
                self.assertNotIn(TOKEN, str(error.exception) + output.getvalue())
                self.assertEqual(local.read_text(), "EXISTING = unchanged\n")

    def test_enabled_build_preserves_existing_local_configuration(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            shared, local = root / "Shared.xcconfig", root / "Local.xcconfig"
            shared.write_text(SHARED)
            local.write_text("API_BASE_URL = preserved\n")
            meta.write_configuration({"META_APP_EVENTS_TEST_ENABLED": "true", "META_CLIENT_TOKEN": TOKEN}, shared, local)
            self.assertTrue(local.read_text().startswith("API_BASE_URL = preserved\n"))

    def test_sdk_automatic_collection_starts_disabled(self):
        info = plistlib.loads((meta.ROOT / "iosApp/iosApp/Info.plist").read_bytes())
        for key in ("FacebookAutoLogAppEventsEnabled", "FacebookAdvertiserIDCollectionEnabled",
                    "FBSDKAutoLogMetaDataEnabled", "FBSDKAutoLogProductImprovementEnabled",
                    "FacebookSKAdNetworkReportEnabled"):
            self.assertIs(info[key], False, key)

    def test_native_meta_sources_are_compiled_by_the_actual_app_target(self):
        self.assertTrue({"MetaAppEventsTestPolicy.swift", "MetaAppEventsTestSession.swift"} <= compiled_swift_names())


if __name__ == "__main__":
    unittest.main()
