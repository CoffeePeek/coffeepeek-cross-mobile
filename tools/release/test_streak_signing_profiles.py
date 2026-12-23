import datetime
import unittest

from install_streak_profiles import validate_profile


class StreakSigningProfilesTest(unittest.TestCase):
    def test_requires_matching_distribution_profile(self):
        now = datetime.datetime(2026, 12, 21)
        bundle = "com.coffeepeek.StreakActivity"
        profile = {"TeamIdentifier": ["TEAM"], "Entitlements": {"application-identifier": f"TEAM.{bundle}", "get-task-allow": False},
                   "ExpirationDate": now + datetime.timedelta(days=1), "UUID": "00000000-0000-0000-0000-000000000001", "Name": "Streak"}
        self.assertEqual("Streak", validate_profile(profile, "TEAM", bundle, now)[1])
        with self.assertRaises(ValueError):
            validate_profile(profile, "TEAM", "com.coffeepeek.StreakNotificationService", now)
        with self.assertRaises(ValueError):
            validate_profile({**profile, "ProvisionedDevices": []}, "TEAM", bundle, now)
        with self.assertRaises(ValueError):
            validate_profile({**profile, "ExpirationDate": now}, "TEAM", bundle, now)
