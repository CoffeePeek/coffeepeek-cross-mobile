"""Explicit, fast-forward-only publication; planning/status never publish artifacts."""
import re
import uuid
import hashlib

from github import WORKFLOWS, workflow_evidence, publication_status
from verification import assert_current
from workspace import HarnessError, read_json, write_json


def validate_remote(remote):
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]*", remote):
        raise HarnessError("Use a configured Git remote name")


def remote_fingerprint(repo, remote):
    return hashlib.sha256(repo.git("remote", "get-url", remote).strip().encode()).hexdigest()


def remote_heads(repo, remote, targets):
    validate_remote(remote)
    lines = repo.git("ls-remote", "--heads", remote, *["refs/heads/" + target for target in targets]).splitlines()
    heads = {line.split()[1].removeprefix("refs/heads/"): line.split()[0] for line in lines}
    if set(heads) != set(targets):
        raise HarnessError("Every publication target must already exist")
    return heads


def version(repo, sha):
    if repo.git("rev-parse", "--is-shallow-repository").strip() == "true":
        raise HarnessError("Full Git history is required for the release build number; fetch --unshallow first")
    text = repo.git("show", sha + ":iosApp/Configuration/Shared.xcconfig")
    marketing = re.search(r"^MARKETING_VERSION = (\d+\.\d+\.\d+)$", text, re.M)
    offset = re.search(r"^BUILD_NUMBER_OFFSET = (\d+)$", text, re.M)
    if not marketing or not offset:
        raise HarnessError("Shared release version is not configured")
    count = int(repo.git("rev-list", "--count", sha).strip())
    return {"marketing": marketing[1], "build_number": count + int(offset[1])}


def expected_workflows(repo, before, sha, target):
    expected = list(WORKFLOWS[target])
    paths = repo.git("diff", "--name-only", before, sha, "--").splitlines()
    eligible = [path for path in paths if not path.endswith((".md", "proguard-rules.pro")) and "/src/android" not in path]
    prefixes = ("composeApp/", "core/", "feature/", "features/", "gradle/", "build-logic/", "buildSrc/", "iosApp/", "iosXtool/CoffeePeek/Sources/", "tools/ios/")
    explicit = {".github/workflows/ios-testflight.yml", "settings.gradle.kts", "build.gradle.kts", "gradle.properties", "gradlew", "gradlew.bat", "tools/release/test_versioning.py", "tools/release/test_ios_signing_profile.py"}
    if target == "main" and not any(path.startswith(prefixes) or path in explicit for path in eligible):
        expected.remove("ios-testflight.yml")
    if any(path.startswith("tools/harness/") or path in ("AGENTS.md", "docs/VERIFICATION_FLOW.md", ".github/workflows/harness.yml") for path in paths):
        expected.append("harness.yml")
    return expected


def release_workflows(repo, heads, sha, testflight):
    workflows = {branch: expected_workflows(repo, before, sha, branch) for branch, before in heads.items()}
    automatic = testflight is None or "ios-testflight.yml" in workflows[testflight]
    if testflight and not automatic:
        workflows[testflight].append("ios-testflight.yml")
    return workflows, bool(testflight and not automatic)


def local_verification(repo, heads, sha, receipt):
    if receipt is None:
        return {"status": "unverified", "receipt": None}
    report = read_json(repo.root / receipt)
    if report.get("kind") != "verification-result" or report.get("status") not in ("passed", "pending"):
        raise HarnessError("Verification receipt has not passed local checks")
    assert_current(repo, report["plan"])
    covered = set(report["plan"]["files"])
    for before in heads.values():
        changed = set(repo.git("diff", "--name-only", before, sha, "--").splitlines())
        if not changed <= covered:
            raise HarnessError("Verification receipt does not cover the publication diff")
    return {"status": report["status"], "receipt": str((repo.root / receipt).resolve())}


def validate_targets(targets, testflight):
    if not targets or len(set(targets)) != len(targets) or not set(targets) <= set(WORKFLOWS):
        raise HarnessError("Targets must be unique develop/main branches")
    if testflight is not None and testflight not in targets:
        raise HarnessError("TestFlight branch must be a publication target")


def require_committed_source(repo, identity):
    if identity["tracked_dirty"]:
        raise HarnessError("Commit the intended changes before publication; no files are auto-staged")
    paths = repo.git("ls-files", "--others", "--exclude-standard", "-z").split("\0")
    app = ("core/", "feature/", "composeApp/", "iosApp/", "iosXtool/")
    if any(path and (not path.endswith(".md") or path.startswith(app)) for path in paths):
        raise HarnessError("Untracked source may affect the build; commit or move it explicitly before publication")


def prepare_release(repo, targets, remote="origin", expected=None, testflight=None, verification=None):
    validate_targets(targets, testflight)
    identity = repo.identity(expected)
    require_committed_source(repo, identity)
    sha = identity["head"]
    heads = remote_heads(repo, remote, targets)
    for branch, before in heads.items():
        try:
            repo.git("merge-base", "--is-ancestor", before, sha)
        except HarnessError:
            raise HarnessError("Fetch/integrate " + branch + " first; publication never forces or merges") from None
    workflows, dispatch = release_workflows(repo, heads, sha, testflight)
    return {"schema": 1, "kind": "release", "workspace": identity, "sha": sha, "tree": repo.git("rev-parse", sha + "^{tree}").strip(),
            "remote": remote, "remote_fingerprint": remote_fingerprint(repo, remote), "targets": targets,
            "expected_heads": heads, "version": version(repo, sha), "workflows": workflows,
            "testflight": testflight, "dispatch_testflight": dispatch,
            "verification": local_verification(repo, heads, sha, verification)}


def validate_release(repo, plan):
    if plan.get("schema") != 1 or plan.get("kind") != "release":
        raise HarnessError("Not a supported release plan")
    actual = prepare_release(repo, plan["targets"], plan["remote"], plan["workspace"]["root"],
                             plan.get("testflight"), plan["verification"]["receipt"])
    for key in ("sha", "tree", "expected_heads", "version", "workflows", "remote_fingerprint", "dispatch_testflight", "verification"):
        if actual[key] != plan[key]:
            raise HarnessError("Release plan is stale or modified: " + key)
    if actual["workspace"]["branch"] != plan["workspace"]["branch"]:
        raise HarnessError("Active branch changed since release planning")


def observe_publication(repo, plan, receipt):
    try:
        observed = remote_heads(repo, plan["remote"], plan["targets"])
        receipt["observed_heads"] = observed
        receipt["published"] = [branch for branch, sha in observed.items() if sha == plan["sha"]]
    except HarnessError:
        receipt["observed_heads"] = "unverified; a failed/timeout write may still have reached the server"


def publish(repo, plan, execute=False, client=None):
    validate_release(repo, plan)
    if not execute:
        return {"status": "planned", "sha": plan["sha"], "targets": plan["targets"], "mutation": False}
    if plan["dispatch_testflight"] and client is None:
        raise HarnessError("GitHub Actions client required for the requested TestFlight dispatch")
    path = repo.root / ".coffeepeek-harness" / "releases" / (uuid.uuid4().hex + ".json")
    receipt = {"plan": plan, "published": [], "attempted": [], "status": "publishing", "local_verification": plan["verification"]}
    try:
        publish_targets(repo, plan, receipt, path, client)
        receipt["status"] = "published-awaiting-ci"
    except (HarnessError, ValueError, TypeError) as error:
        receipt.update(status="failed", error=str(error))
        observe_publication(repo, plan, receipt)
    write_json(path, receipt)
    return {**receipt, "receipt": str(path)}


def publish_targets(repo, plan, receipt, path, client):
    for branch in plan["targets"]:
        receipt["attempted"].append(branch)
        write_json(path, receipt)
        publish_branch(repo, plan, branch)
        receipt["published"].append(branch)
        write_json(path, receipt)
    if plan["dispatch_testflight"]:
        receipt["testflight"] = client.dispatch_testflight(plan["testflight"], plan["sha"])


def publish_branch(repo, plan, branch):
    identity = repo.identity(plan["workspace"]["root"])
    require_committed_source(repo, identity)
    if repo.commit() != plan["sha"] or identity["branch"] != plan["workspace"]["branch"]:
        raise HarnessError("Working source changed during publication")
    if remote_fingerprint(repo, plan["remote"]) != plan["remote_fingerprint"]:
        raise HarnessError("Remote URL changed since release planning")
    current = remote_heads(repo, plan["remote"], [branch])[branch]
    if current != plan["expected_heads"][branch]:
        raise HarnessError("Remote " + branch + " moved; prepare a new plan")
    repo.git("push", "--no-follow-tags", plan["remote"], plan["sha"] + ":refs/heads/" + branch)
    if remote_heads(repo, plan["remote"], [branch])[branch] != plan["sha"]:
        raise HarnessError("Remote head does not match the published SHA")


def release_status(repo, plan, client):
    repo.identity(plan["workspace"]["root"])
    heads = remote_heads(repo, plan["remote"], plan["targets"])
    result = {"sha": plan["sha"], "remote_heads": heads, "workflows": {}}
    for branch in plan["targets"]:
        result["workflows"][branch] = workflow_evidence(client, plan["sha"], branch, plan["workflows"][branch])
    result["heads_match"] = all(value == plan["sha"] for value in heads.values())
    evidence = [item for values in result["workflows"].values() for item in values]
    result["status"] = publication_status(result["heads_match"], evidence)
    return result
