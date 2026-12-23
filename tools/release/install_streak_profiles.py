"""Install the two explicitly supplied App Store extension profiles on a macOS CI runner."""

import base64
import datetime
import os
import plistlib
import re
import subprocess
from pathlib import Path


EXTENSIONS = (
    ("StreakActivity", "IOS_STREAK_ACTIVITY"),
    ("StreakNotificationService", "IOS_STREAK_NOTIFICATION"),
)


def validate_profile(profile, team, bundle_id, now):
    entitlements = profile.get("Entitlements", {})
    if profile.get("TeamIdentifier") != [team] or entitlements.get("application-identifier") != f"{team}.{bundle_id}":
        raise ValueError(f"Provisioning profile does not match {bundle_id}")
    if entitlements.get("get-task-allow") is not False or "ProvisionedDevices" in profile or profile.get("ProvisionsAllDevices"):
        raise ValueError(f"App Store distribution profile required for {bundle_id}")
    if profile["ExpirationDate"] <= now:
        raise ValueError(f"Provisioning profile expired for {bundle_id}")
    uuid = profile.get("UUID", "")
    name = profile.get("Name", "")
    if not re.fullmatch(r"[0-9A-Fa-f-]{36}", uuid) or not name or any(char in name for char in "\r\n"):
        raise ValueError(f"Invalid provisioning profile metadata for {bundle_id}")
    return uuid, name


def install_extension(target, prefix, team, temp, profiles, env_path):
    raw = base64.b64decode("".join(os.environ[f"{prefix}_PROVISIONING_PROFILE_BASE64"].split()), validate=True)
    source = temp / f"{target}.mobileprovision"
    source.write_bytes(raw)
    decoded = subprocess.run(["security", "cms", "-D", "-i", str(source)], check=True, capture_output=True)
    uuid, name = validate_profile(plistlib.loads(decoded.stdout), team, f"com.coffeepeek.{target}", datetime.datetime.now(datetime.UTC).replace(tzinfo=None))
    destination = profiles / f"{uuid}.mobileprovision"
    destination.write_bytes(raw)
    Path(f"iosApp/Configuration/{target}Signing.xcconfig").write_text(f"PROVISIONING_PROFILE_SPECIFIER = {uuid}\n", encoding="utf-8")
    with env_path.open("a", encoding="utf-8") as env:
        env.write(f"{prefix}_PROFILE_NAME={name}\n{prefix}_PROFILE_PATH={destination}\n")
    source.unlink()


def main():
    temp = Path(os.environ["RUNNER_TEMP"])
    team = plistlib.loads((temp / "profile.plist").read_bytes())["TeamIdentifier"][0]
    profiles = Path.home() / "Library/MobileDevice/Provisioning Profiles"
    profiles.mkdir(parents=True, exist_ok=True)
    for target, prefix in EXTENSIONS:
        install_extension(target, prefix, team, temp, profiles, Path(os.environ["GITHUB_ENV"]))


if __name__ == "__main__":
    main()
