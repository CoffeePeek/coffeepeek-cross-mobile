"""Configure the explicit Meta TestFlight experiment without logging credentials."""
import os
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[2]


def configuration(env, shared):
    enabled = env.get("META_APP_EVENTS_TEST_ENABLED", "false").lower()
    if enabled not in ("true", "false"):
        raise ValueError("META_APP_EVENTS_TEST_ENABLED must be true or false")
    if enabled == "false":
        return {"META_APP_EVENTS_TEST_ENABLED": "NO", "META_CLIENT_TOKEN": ""}
    default = re.search(r"(?m)^META_APP_ID = ([0-9]+)$", shared)
    app_id = env.get("META_APP_ID") or (default[1] if default else "")
    token = env.get("META_CLIENT_TOKEN", "")
    if not re.fullmatch(r"[0-9]{5,32}", app_id):
        raise ValueError("META_APP_ID must be a numeric Meta application ID")
    if not re.fullmatch(r"[A-Za-z0-9]{16,128}", token):
        raise ValueError("META_CLIENT_TOKEN is missing or invalid")
    return {"META_APP_EVENTS_TEST_ENABLED": "YES", "META_APP_ID": app_id, "META_CLIENT_TOKEN": token}


def write_configuration(env, shared_path, local_path):
    settings = configuration(env, shared_path.read_text(encoding="utf-8"))
    with local_path.open("a", encoding="utf-8") as output:
        output.write("\n")
        for name, value in settings.items():
            output.write(f"{name} = {value}\n")
    local_path.chmod(0o600)


if __name__ == "__main__":
    try:
        write_configuration(os.environ, ROOT / "iosApp/Configuration/Shared.xcconfig",
                            ROOT / "iosApp/Configuration/Local.xcconfig")
    except ValueError as error:
        raise SystemExit(str(error)) from None
