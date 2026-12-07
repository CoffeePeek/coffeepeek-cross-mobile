import unittest
from unittest.mock import patch

from github import GitHub, run_evidence, workflow_evidence, publication_status
from workspace import HarnessError


class FakeGitHub(GitHub):
    def __init__(self, sha="correct", conclusion="failure"):
        self.run = {"id": 17, "head_sha": sha, "head_branch": "main", "conclusion": conclusion,
                    "html_url": "https://github.com/example/repo/actions/runs/17"}
        self.posts = []

    def api(self, endpoint, method="GET"):
        if method == "POST":
            self.posts.append(endpoint)
            return None
        return self.run


class GitHubEvidenceTest(unittest.TestCase):
    def test_old_sha_cannot_be_retried_after_fix(self):
        client = FakeGitHub("old")
        with self.assertRaisesRegex(HarnessError, "different SHA"):
            client.retry_failed(17, "correct", execute=True)
        self.assertEqual([], client.posts)

    def test_retry_is_read_only_without_execute(self):
        client = FakeGitHub()
        self.assertEqual("planned", client.retry_failed(17, "correct")["status"])
        self.assertEqual([], client.posts)

    def test_retry_mutates_only_matching_failed_run(self):
        client = FakeGitHub()
        client.retry_failed(17, "correct", execute=True)
        self.assertEqual(["actions/runs/17/rerun-failed-jobs"], client.posts)

    def test_successful_run_is_not_retried(self):
        with self.assertRaises(HarnessError):
            FakeGitHub(conclusion="success").retry_failed(17, "correct", execute=True)

    def test_upload_and_apple_processing_are_different_states(self):
        steps = [{"name": "Archive signed iOS app", "conclusion": "success"},
                 {"name": "Upload to App Store Connect", "conclusion": "success"},
                 {"name": "Wait for Apple processing", "conclusion": "failure"}]
        result = run_evidence(FakeGitHub().run, [{"steps": steps}])
        self.assertTrue(result["built"])
        self.assertTrue(result["uploaded"])
        self.assertFalse(result["apple_processed"])
        self.assertEqual("unverified", result["available_to_testers"])

    def test_missing_workflow_is_not_success(self):
        client = FakeGitHub()
        client.runs = lambda sha, branch: []
        result = workflow_evidence(client, "correct", "main", ["ios-testflight.yml"])
        self.assertEqual("not-observed", result[0]["status"])

    def test_other_sha_is_filtered_even_if_server_filter_is_ignored(self):
        client = GitHub(None)
        client.api = lambda endpoint: {"workflow_runs": [FakeGitHub("old").run, FakeGitHub().run]}
        self.assertEqual(["correct"], [run["head_sha"] for run in client.runs("correct", "main")])

    def test_manual_testflight_dispatch_checks_branch_and_returned_run_sha(self):
        client = GitHub(None)
        with patch.object(client, "api", side_effect=[{"object": {"sha": "correct"}},
                                                    {"workflow_run_id": 88}, {"head_sha": "correct"}]) as api:
            result = client.dispatch_testflight("develop", "correct")
        self.assertEqual(88, result["run_id"])
        self.assertEqual("dispatch-requested", result["status"])
        self.assertEqual(("actions/workflows/ios-testflight.yml/dispatches", "POST", {"ref": "develop"}), api.call_args_list[1].args)

    def test_branch_move_prevents_testflight_dispatch(self):
        client = GitHub(None)
        with patch.object(client, "api", return_value={"object": {"sha": "other"}}) as api:
            with self.assertRaises(HarnessError):
                client.dispatch_testflight("develop", "correct")
        self.assertEqual(1, api.call_count)

    def test_dispatch_race_never_certifies_another_commit(self):
        client = GitHub(None)
        with patch.object(client, "api", side_effect=[{"object": {"sha": "correct"}},
                                                    {"workflow_run_id": 88}, {"head_sha": "other"}]):
            with self.assertRaisesRegex(HarnessError, "different SHA"):
                client.dispatch_testflight("develop", "correct")

    def test_release_status_distinguishes_ci_failure_pending_and_success(self):
        self.assertEqual("failed", publication_status(True, [{"status": "completed", "conclusion": "failure"}]))
        self.assertEqual("pending", publication_status(True, [{"status": "queued", "conclusion": None}]))
        self.assertEqual("pending", publication_status(True, [{"status": "not-observed"}]))
        self.assertEqual("ci-passed", publication_status(True, [{"status": "completed", "conclusion": "success"}]))
        self.assertEqual("superseded", publication_status(False, [{"status": "completed", "conclusion": "success"}]))

    def test_android_build_is_not_reported_as_missing_ios_archive(self):
        result = run_evidence(FakeGitHub().run, [{"steps": [{"name": "Build signed release artifacts", "conclusion": "success"}]}])
        self.assertTrue(result["built"])

    def test_skipped_job_with_null_steps_is_valid_pending_evidence(self):
        result = run_evidence(FakeGitHub().run, [{"steps": None}])
        self.assertFalse(result["built"])

    def test_matching_sha_on_unrequested_branch_cannot_be_retried(self):
        client = FakeGitHub()
        with self.assertRaisesRegex(HarnessError, "outside"):
            client.retry_failed(17, "correct", execute=True, branches=["develop"])
        self.assertEqual([], client.posts)
