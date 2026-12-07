from pathlib import Path
import json
import subprocess
from unittest.mock import patch

from publication import expected_workflows, prepare_release, publish, remote_heads, version
from test_workspace import GitFixture
from workspace import HarnessError
from checks import create_plan
from verification import run_plan


class PublicationTest(GitFixture):
    def setUp(self):
        super().setUp()
        remote = self.root.parent / "remote.git"
        subprocess.check_call(["git", "init", "--bare", "-q", str(remote)])
        self.git("remote", "add", "origin", str(remote))
        for branch in ("develop", "main"):
            self.git("push", "origin", "HEAD:refs/heads/" + branch)
        self.before = self.repo.commit()
        self.put("iosXtool/CoffeePeek/Sources/CoffeePeek/Fix.swift", "@MainActor\nfunc fixture() {}\n")
        self.sha = self.commit()
        self.plan = prepare_release(self.repo, ["develop", "main"])

    def test_prepare_and_default_publish_are_read_only(self):
        self.assertEqual("planned", publish(self.repo, self.plan)["status"])
        self.assertEqual({"develop": self.before, "main": self.before}, remote_heads(self.repo, "origin", ["develop", "main"]))

    def test_explicit_publish_updates_only_requested_heads_to_exact_sha(self):
        result = publish(self.repo, self.plan, execute=True)
        self.assertEqual("published-awaiting-ci", result["status"])
        self.assertEqual(["develop", "main"], result["published"])
        self.assertEqual({"develop": self.sha, "main": self.sha}, remote_heads(self.repo, "origin", ["develop", "main"]))

    def test_dirty_tracked_file_cannot_be_published(self):
        self.put("iosApp/Configuration/Shared.xcconfig", "dirty")
        with self.assertRaisesRegex(HarnessError, "Commit"):
            publish(self.repo, self.plan, execute=True)

    def test_local_head_change_invalidates_release_plan(self):
        self.git("commit", "--allow-empty", "-m", "New candidate")
        with self.assertRaisesRegex(HarnessError, "stale"):
            publish(self.repo, self.plan, execute=True)

    def test_moved_remote_is_not_overwritten(self):
        tree = self.git("rev-parse", "HEAD^{tree}")
        moved = self.git("commit-tree", tree, "-p", self.sha, "-m", "Remote advancement")
        self.git("push", "origin", moved + ":refs/heads/main")
        with self.assertRaises(HarnessError):
            publish(self.repo, self.plan, execute=True)
        self.assertEqual(moved, remote_heads(self.repo, "origin", ["main"])["main"])
        self.assertEqual(self.before, remote_heads(self.repo, "origin", ["develop"])["develop"])

    def test_partial_failure_records_already_published_develop(self):
        original = self.repo.git
        def guarded(*args):
            if args[0] == "push" and args[-1].endswith(":refs/heads/main"):
                raise HarnessError("Simulated transport failure")
            return original(*args)
        with patch.object(self.repo, "git", side_effect=guarded):
            result = publish(self.repo, self.plan, execute=True)
        self.assertEqual("failed", result["status"])
        self.assertEqual(["develop"], result["published"])
        self.assertTrue(Path(result["receipt"]).exists())

    def test_unknown_targets_and_duplicate_targets_are_rejected(self):
        for targets in (["production"], ["main", "main"], []):
            with self.assertRaises(HarnessError):
                prepare_release(self.repo, targets)

    def test_swift_change_expects_testflight_but_docs_only_does_not(self):
        self.assertIn("ios-testflight.yml", self.plan["workflows"]["main"])
        self.put("README.md", "Docs")
        docs_sha = self.commit()
        self.assertNotIn("ios-testflight.yml", expected_workflows(self.repo, self.sha, docs_sha, "main"))

    def test_untracked_notes_are_not_auto_committed_or_pushed(self):
        self.put("private-local-note.md", "fixture")
        result = publish(self.repo, self.plan, execute=True)
        self.assertEqual("published-awaiting-ci", result["status"])
        self.assertNotIn("private-local-note.md", self.git("ls-tree", "-r", "--name-only", self.sha))

    def test_develop_testflight_is_explicit_and_needs_a_client_before_writing(self):
        plan = prepare_release(self.repo, ["develop"], testflight="develop")
        self.assertTrue(plan["dispatch_testflight"])
        with self.assertRaises(HarnessError):
            publish(self.repo, plan, execute=True)
        self.assertEqual(self.before, remote_heads(self.repo, "origin", ["develop"])["develop"])

    def test_main_swift_push_does_not_dispatch_duplicate_testflight(self):
        plan = prepare_release(self.repo, ["main"], testflight="main")
        self.assertFalse(plan["dispatch_testflight"])

    def test_changed_remote_url_invalidates_plan(self):
        self.git("remote", "set-url", "origin", str(self.root.parent / "other.git"))
        with self.assertRaises(HarnessError):
            publish(self.repo, self.plan, execute=True)

    def test_untracked_source_cannot_change_the_tested_build_silently(self):
        self.put("feature/shop/Unexpected.kt", "uncommitted source")
        with self.assertRaisesRegex(HarnessError, "Untracked source"):
            prepare_release(self.repo, ["main"])

    def test_release_can_reference_exact_source_verification(self):
        plan = create_plan(self.repo, self.before)
        with patch("verification.run_one", return_value={"id": "fixture", "status": "passed"}):
            report = run_plan(self.repo, plan)
        release = prepare_release(self.repo, ["main"], verification=report["receipt"])
        self.assertEqual("passed", release["verification"]["status"])

    def test_empty_diff_receipt_cannot_certify_unchecked_release_changes(self):
        plan = create_plan(self.repo, "HEAD")
        with patch("verification.run_one", return_value={"id": "fixture", "status": "passed"}):
            report = run_plan(self.repo, plan)
        with self.assertRaisesRegex(HarnessError, "does not cover"):
            prepare_release(self.repo, ["main"], verification=report["receipt"])

    def test_shallow_history_cannot_produce_a_wrong_release_build_number(self):
        original = self.repo.git
        def shallow(*args):
            return "true" if args == ("rev-parse", "--is-shallow-repository") else original(*args)
        with patch.object(self.repo, "git", side_effect=shallow):
            with self.assertRaisesRegex(HarnessError, "Full Git history"):
                version(self.repo, self.sha)
