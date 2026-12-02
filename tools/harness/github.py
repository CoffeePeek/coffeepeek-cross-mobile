"""Read exact-SHA workflow evidence and retry only a matching failed run."""
import json
import re
from urllib.parse import urlencode

from workspace import HarnessError, command


WORKFLOWS = {
    "develop": ["android-firebase-develop.yml"],
    "main": ["android-ci.yml", "android-apk.yml", "ios-verify.yml", "ios-testflight.yml"],
}


class GitHub:
    def __init__(self, repo, repository="CoffeePeek/coffeepeek-cross-mobile"):
        if not re.fullmatch(r"[\w.-]+/[\w.-]+", repository):
            raise HarnessError("Invalid GitHub repository")
        self.repo, self.repository = repo, repository

    def api(self, endpoint, method="GET", fields=None):
        argv = ["gh", "api", "--method", method, "repos/" + self.repository + "/" + endpoint]
        for key, value in (fields or {}).items():
            argv += ["--raw-field", key + "=" + value]
        text = command(argv, self.repo.root)
        return json.loads(text) if text.strip() else None

    def runs(self, sha, branch):
        query = urlencode({"head_sha": sha, "branch": branch, "per_page": 100})
        response = self.api("actions/runs?" + query)
        return [run for run in response["workflow_runs"] if run["head_sha"] == sha and run["head_branch"] == branch]

    def jobs(self, run_id):
        return self.api(f"actions/runs/{int(run_id)}/jobs?per_page=100")["jobs"]

    def dispatch_testflight(self, branch, sha):
        head = self.api("git/ref/heads/" + branch)["object"]["sha"]
        if head != sha:
            raise HarnessError("Branch moved before TestFlight dispatch")
        result = self.api("actions/workflows/ios-testflight.yml/dispatches", "POST", {"ref": branch})
        run_id = result.get("workflow_run_id") if result else None
        if run_id and self.api(f"actions/runs/{int(run_id)}")["head_sha"] != sha:
            raise HarnessError("Dispatched run uses a different SHA; do not treat it as release evidence")
        return {"status": "dispatch-requested", "expected_sha": sha, "run_id": run_id}

    def retry_failed(self, run_id, sha, execute=False, branches=None):
        run = self.api(f"actions/runs/{int(run_id)}")
        if run["head_sha"] != sha:
            raise HarnessError("Run uses an older/different SHA; publish the fix to start a new run")
        if branches is not None and run["head_branch"] not in branches:
            raise HarnessError("Run branch is outside the publication targets")
        if run["conclusion"] not in ("failure", "timed_out", "cancelled"):
            raise HarnessError("Only failed/cancelled runs can be retried")
        suffix = "rerun" if run["conclusion"] == "cancelled" else "rerun-failed-jobs"
        if execute:
            self.api(f"actions/runs/{int(run_id)}/{suffix}", "POST")
        return {"id": run_id, "sha": sha, "status": "retry-requested" if execute else "planned", "url": run["html_url"]}


def run_evidence(run, jobs):
    steps = {step["name"]: step.get("conclusion") for job in jobs for step in (job.get("steps") or [])}
    result = {key: run.get(key) for key in ("id", "head_sha", "head_branch", "status", "conclusion", "html_url")}
    build_steps = ("Archive signed iOS app", "Build signed release artifacts", "Build Direct Debug",
                   "Compile Kotlin and native Swift for iOS Simulator")
    result.update(built=any(steps.get(name) == "success" for name in build_steps),
                  uploaded=steps.get("Upload to App Store Connect") == "success",
                  apple_processed=steps.get("Wait for Apple processing") == "success",
                  available_to_testers="unverified", delivery_steps={name: steps[name] for name in
                  ("Publish to Play internal testing", "Distribute APK to Firebase", "Publish stable and immutable APK") if name in steps})
    return result


def publication_status(heads_match, evidence):
    if not heads_match:
        return "superseded"
    if any(item.get("conclusion") in ("failure", "timed_out", "cancelled", "action_required", "startup_failure") for item in evidence):
        return "failed"
    if not evidence or any(item.get("status") != "completed" or item.get("conclusion") != "success" for item in evidence):
        return "pending"
    return "ci-passed"


def workflow_evidence(client, sha, branch, expected):
    runs = client.runs(sha, branch)
    result = []
    for workflow in expected:
        matching = [run for run in runs if (run.get("path") or "").split("@", 1)[0].endswith("/" + workflow)]
        if not matching:
            result.append({"workflow": workflow, "status": "not-observed", "head_sha": sha})
            continue
        run = max(matching, key=lambda value: value["id"])
        result.append({"workflow": workflow, **run_evidence(run, client.jobs(run["id"]))})
    return result
