import json
from pathlib import Path
import sys
from unittest.mock import patch

from checks import check, create_plan, xcode_check
from test_workspace import GitFixture
from verification import assert_current, execute_check, junit_summary, run_one, run_plan
from workspace import HarnessError


class VerificationTest(GitFixture):
    def test_edit_after_plan_cannot_be_certified(self):
        self.put("note.md", "before")
        plan = create_plan(self.repo, "HEAD")
        self.put("note.md", "after")
        with self.assertRaisesRegex(HarnessError, "stale"):
            assert_current(self.repo, plan)

    def test_injected_command_in_json_cannot_execute(self):
        plan = create_plan(self.repo, "HEAD")
        plan["checks"][0]["argv"] = ["unexpected-command"]
        with self.assertRaisesRegex(HarnessError, "modified"):
            assert_current(self.repo, plan)

    def test_new_commit_invalidates_old_plan(self):
        plan = create_plan(self.repo, "HEAD")
        self.git("commit", "--allow-empty", "-m", "Different revision")
        with self.assertRaisesRegex(HarnessError, "HEAD changed"):
            assert_current(self.repo, plan)

    def test_branch_switch_at_same_sha_invalidates_plan(self):
        plan = create_plan(self.repo, "HEAD")
        self.git("switch", "-c", "codex/migration-other-task")
        with self.assertRaisesRegex(HarnessError, "Branch changed"):
            assert_current(self.repo, plan)

    def test_native_requirement_remains_pending_on_linux(self):
        with patch("verification.platform.system", return_value="Linux"):
            result = run_one(self.repo, xcode_check(), self.root)
        self.assertEqual("pending", result["status"])

    def test_nonzero_process_exit_and_original_log_are_retained(self):
        log = self.root / "failed.log"
        result = execute_check(self.root, check("failure", [sys.executable, "-c", "print('failure evidence'); exit(7)"]), log)
        self.assertEqual("failed", result["status"])
        self.assertEqual(7, result["exit_code"])
        self.assertIn("failure evidence", log.read_text())

    def test_timed_out_process_is_not_a_pass(self):
        result = execute_check(self.root, check("timeout", [sys.executable, "-c", "import time; time.sleep(20)"],
                                              timeout=0.1), self.root / "timeout.log")
        self.assertEqual("failed", result["status"])
        self.assertEqual("TimeoutExpired", result["reason"])

    def test_successful_retry_does_not_replace_first_receipt(self):
        plan = create_plan(self.repo, "HEAD")
        with patch("verification.run_one", return_value={"id": "fixture", "status": "failed"}):
            first = run_plan(self.repo, plan)
        with patch("verification.run_one", return_value={"id": "fixture", "status": "passed"}):
            second = run_plan(self.repo, plan)
        self.assertNotEqual(first["receipt"], second["receipt"])
        self.assertEqual("failed", json.loads(Path(first["receipt"]).read_text())["status"])
        self.assertEqual("passed", second["status"])

    def test_cached_tests_are_distinct_from_executed(self):
        self.put("feature/shop/data/build/test-results/testDebugUnitTest/TEST-fixture.xml",
                 '<testsuite tests="3" failures="0" errors="0" skipped="0"/>')
        result = junit_summary(self.root, "> Task :feature:shop:data:testDebugUnitTest FROM-CACHE\n")
        self.assertEqual("FROM-CACHE", result[0]["execution"])
        self.assertEqual(3, result[0]["tests"])

    def test_skipped_task_cannot_reuse_old_xml_as_fresh_evidence(self):
        self.put("feature/shop/data/build/test-results/testDebugUnitTest/TEST-fixture.xml",
                 '<testsuite tests="3" failures="0" errors="0" skipped="0"/>')
        result = junit_summary(self.root, "> Task :feature:shop:data:testDebugUnitTest SKIPPED\n")
        self.assertEqual("SKIPPED", result[0]["execution"])
        self.assertEqual(0, result[0]["tests"])
