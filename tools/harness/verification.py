"""Sequential checks with immutable source identity and retained failure evidence."""
from contextlib import contextmanager, nullcontext
import os
from pathlib import Path
import platform
import re
import signal
import subprocess
import tempfile
import time
import uuid
import xml.etree.ElementTree as ET

from checks import create_plan
from workspace import HarnessError, write_json


def assert_current(repo, plan):
    actual = create_plan(repo, plan["base"], plan["workspace"]["root"], plan["workspace"].get("ide_project"))
    for key in ("files", "fingerprint", "checks"):
        if actual[key] != plan[key]:
            raise HarnessError("Verification plan is stale or modified: " + key)
    if actual["workspace"]["head"] != plan["workspace"]["head"]:
        raise HarnessError("HEAD changed; regenerate the verification plan")
    if actual["workspace"]["branch"] != plan["workspace"]["branch"]:
        raise HarnessError("Branch changed; regenerate the verification plan")


@contextmanager
def gradle_lock(repo):
    import fcntl
    import hashlib
    directory = (repo.root / repo.git("rev-parse", "--git-common-dir").strip()).resolve()
    key = hashlib.sha256(str(directory).encode()).hexdigest()[:20]
    path = Path(tempfile.gettempdir()) / ("coffeepeek-gradle-" + key + ".lock")
    with path.open("a") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            raise HarnessError("Another harness Gradle check is running") from None
        try:
            yield
        finally:
            fcntl.flock(lock, fcntl.LOCK_UN)


def stop_process(process):
    try:
        os.killpg(process.pid, signal.SIGTERM)
        process.wait(timeout=5)
    except subprocess.TimeoutExpired:
        os.killpg(process.pid, signal.SIGKILL)
        process.wait()
    except ProcessLookupError:
        process.wait()


def execute_check(root, spec, log):
    started = time.monotonic()
    with log.open("wb") as stream:
        try:
            process = subprocess.Popen(spec["argv"], cwd=root, stdout=stream, stderr=stream, start_new_session=True)
        except OSError:
            return {"status": "failed", "reason": "Command unavailable", "log": str(log)}
        try:
            code = process.wait(timeout=spec["timeout"])
        except KeyboardInterrupt:
            stop_process(process)
            raise HarnessError("Verification interrupted; remaining checks were not started") from None
        except subprocess.TimeoutExpired as error:
            stop_process(process)
            return {"status": "failed", "reason": type(error).__name__, "log": str(log)}
    return {"status": "passed" if code == 0 else "failed", "exit_code": code,
            "elapsed_seconds": round(time.monotonic() - started, 2), "log": str(log)}


def junit_summary(root, text):
    result = []
    pattern = r"^> Task (:[\w:-]+:(?:test\w*UnitTest|iosSimulatorArm64Test))(?: (UP-TO-DATE|FROM-CACHE|NO-SOURCE|SKIPPED|FAILED))?$"
    for task, mode in re.findall(pattern, text, re.M):
        parts = task.strip(":").split(":")
        folder = root.joinpath(*parts[:-1], "build", "test-results", parts[-1])
        counts = {key: 0 for key in ("tests", "failures", "errors", "skipped")}
        reports = [] if mode in ("NO-SOURCE", "SKIPPED") else folder.glob("TEST-*.xml")
        for path in reports:
            suite = ET.parse(path).getroot()
            for key in counts:
                counts[key] += int(suite.get(key, 0))
        result.append({"task": task, "execution": mode or "executed", **counts})
    return result


def run_one(repo, spec, directory):
    if spec["platform"] == "macos" and platform.system() != "Darwin":
        return {"id": spec["id"], "status": "pending", "reason": "Requires macOS/Xcode or matching CI run"}
    lock = gradle_lock(repo) if spec["argv"][0] == "./gradlew" else nullcontext()
    with lock:
        result = execute_check(repo.root, spec, directory / (spec["id"] + ".log"))
    if "log" in result:
        text = Path(result["log"]).read_text(encoding="utf-8", errors="replace")
        result["junit"] = junit_summary(repo.root, text)
        result["python_cases"] = [int(value) for value in re.findall(r"Ran (\d+) tests? in", text)]
        if result["status"] == "passed" and any(item["execution"] == "SKIPPED" for item in result["junit"]):
            result.update(status="pending", reason="Required Gradle test task was skipped")
    return {"id": spec["id"], **result}


def run_plan(repo, plan):
    assert_current(repo, plan)
    directory = repo.root / ".coffeepeek-harness" / "runs" / uuid.uuid4().hex
    directory.mkdir(parents=True)
    report = {"schema": 1, "kind": "verification-result", "plan": plan, "checks": [], "status": "running"}
    try:
        for spec in plan["checks"]:
            assert_current(repo, plan)
            report["checks"].append(run_one(repo, spec, directory))
        assert_current(repo, plan)
        report["status"] = overall_status(report["checks"])
    except (HarnessError, ValueError, ET.ParseError) as error:
        report.update(status="failed", error=str(error))
    write_json(directory / "result.json", report)
    return {**report, "receipt": str(directory / "result.json")}


def overall_status(checks):
    statuses = {item["status"] for item in checks}
    return "failed" if "failed" in statuses else "pending" if "pending" in statuses else "passed"
