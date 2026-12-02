"""Derive commands from repository changes, never from user-supplied shell strings."""
from pathlib import Path
import sys

from workspace import fingerprint


def check(key, argv, platform="any", reason="", timeout=1800):
    return {"id": key, "argv": argv, "platform": platform, "reason": reason, "timeout": timeout}


def python_suite(directory):
    return check(directory.replace("/", "-"), [sys.executable, "-m", "unittest", "discover",
                 "-s", directory, "-p", "test_*.py"], reason="Changed Python/tooling contracts", timeout=180)


def module_for(path, root):
    parts = Path(path).parts
    for size in range(len(parts) - 1, 0, -1):
        parent = Path(*parts[:size])
        if (root / parent / "build.gradle.kts").is_file():
            return ":" + ":".join(parent.parts)
    return None


def gradle(tasks, key, platform="android"):
    return check(key, ["./gradlew", "--no-daemon", "--max-workers=6", "--console=plain", *sorted(set(tasks))],
                 platform, "Changed application/library sources or build configuration", 2400)


def source_platform(path):
    parts = Path(path).parts
    if any(part.startswith("android") for part in parts):
        return "android"
    if any(part.startswith("ios") and part.endswith(("Main", "Test")) for part in parts):
        return "macos"
    return "shared"


def build_configuration(path):
    return (path.endswith((".gradle.kts", "gradle.properties")) or
            path.startswith(("build-logic/", "gradle/")) or path in ("gradlew", "gradlew.bat"))


def application_source(path):
    return path.startswith(("core/", "feature/", "composeApp/")) and not path.endswith(".md")


def tool_checks(files):
    result = []
    for directory in ("tools/harness", "tools/ci", "tools/ios", "tools/release"):
        if any(path.startswith(directory + "/") for path in files):
            result.append(python_suite(directory))
    if any(path.startswith("tools/project-status/") for path in files):
        result.append(check("project-status", ["node", "--test", "tools/project-status/sync.test.mjs",
                                              "tools/project-status/lifecycle.test.mjs"]))
    return result


def android_checks(root, files, full):
    sources = [path for path in files if application_source(path) and source_platform(path) != "macos"]
    if not sources and not full:
        return []
    modules = {module_for(path, root) for path in sources} - {None}
    tasks = [":verifyFunctionBodyLimits", ":composeApp:assembleDirectDebug"]
    tasks += android_test_tasks(modules, full)
    tasks.append(":composeApp:testDirectDebugUnitTest")
    lint = [module + ":lintDebug" for module in modules if module != ":composeApp"]
    if full or ":composeApp" in modules:
        lint += [":composeApp:lintDirectDebug", ":composeApp:lintPlayDebug"]
    if full:
        lint.append("lintDebug")
    return [gradle(tasks, "android")] + ([gradle(lint, "android-lint")] if lint else [])


def android_test_tasks(modules, full):
    tasks = [module + ":testDebugUnitTest" for module in modules if module != ":composeApp"]
    if full:
        tasks = ["testDebugUnitTest"]
    if full or ":composeApp" in modules:
        tasks += [":composeApp:testDirectDebugUnitTest", ":composeApp:testPlayDebugUnitTest"]
    return tasks


def native_checks(root, files, full):
    sources = [path for path in files if application_source(path) and source_platform(path) != "android"]
    swift = any(path.startswith(("iosApp/", "iosXtool/")) and not path.endswith(".md") for path in files)
    if not sources and not swift and not full:
        return []
    modules = {module_for(path, root) for path in sources} - {None}
    result = [python_suite("tools/ios"), xcode_check()]
    if modules or full:
        tasks = [module + ":iosSimulatorArm64Test" for module in modules] if not full else [":composeApp:iosSimulatorArm64Test"]
        tasks.append(":composeApp:iosSimulatorArm64Test")
        result.append(gradle(tasks, "kotlin-native", "macos"))
    return result


def xcode_check():
    return check("xcode-simulator", ["xcodebuild", "-project", "iosApp/iosApp.xcodeproj", "-scheme", "iosApp",
                 "-configuration", "Debug", "-destination", "generic/platform=iOS Simulator",
                 "-derivedDataPath", ".coffeepeek-harness/xcode", "CODE_SIGNING_ALLOWED=NO", "build"],
                 "macos", "SwiftUI/UIKit type checking and native linking; parse alone is insufficient", 3600)


def selected_checks(root, files, base="HEAD"):
    full = any(build_configuration(path) for path in files)
    result = tool_checks(files) + android_checks(root, files, full) + native_checks(root, files, full)
    workflows = [path for path in files if path.startswith(".github/workflows/")]
    if workflows:
        result += [python_suite("tools/ci"), python_suite("tools/release"), python_suite("tools/harness")]
    if any("/ios-" in path for path in workflows):
        result += [python_suite("tools/ios"), xcode_check()]
    result.append(check("diff-whitespace", ["git", "diff", "--check", base], reason="Whitespace validation including staged/committed changes"))
    if any(path.endswith(".md") for path in files):
        result.append(check("document-paths", [sys.executable, "tools/harness/documents.py", *files], timeout=60))
    return list({item["id"]: item for item in result}.values())


def create_plan(repo, base, expected=None, ide_project=None):
    identity = repo.identity(expected, ide_project)
    base_sha, files = repo.changed(base)
    return {"schema": 1, "kind": "verification", "workspace": identity, "base": base_sha, "files": files,
            "fingerprint": fingerprint(repo.root, files), "checks": selected_checks(repo.root, files, base_sha)}
