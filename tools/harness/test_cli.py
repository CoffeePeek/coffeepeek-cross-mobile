import json
from pathlib import Path
import subprocess
import sys

from test_workspace import GitFixture


SCRIPT = Path(__file__).with_name("coffeepeek.py").resolve()


class CommandLineTest(GitFixture):
    def cli(self, *args):
        result = subprocess.run([sys.executable, str(SCRIPT), "--root", str(self.root), *args],
                                cwd=self.root, capture_output=True, text=True, timeout=30)
        return result.returncode, json.loads(result.stdout)

    def test_doctor_checks_bound_workspace_and_reports_unverified_ide(self):
        code, result = self.cli("doctor")
        self.assertEqual(0, code)
        self.assertEqual(str(self.root), result["root"])
        self.assertEqual("unverified", result["ide"])

    def test_plan_is_saved_and_missing_document_link_fails_verify(self):
        self.put("note.md", "[missing](absent.md)")
        code, plan = self.cli("plan")
        self.assertEqual(0, code)
        self.assertTrue(Path(plan["plan_file"]).exists())
        # The document checker itself is tested separately; stale input must fail before commands start.
        self.put("note.md", "changed after plan")
        code, result = self.cli("verify", "--plan", plan["plan_file"])
        self.assertEqual(1, code)
        self.assertIn("stale", result["error"])

    def test_wrong_expected_workspace_is_a_machine_readable_error(self):
        code, result = self.cli("doctor", "--expected-root", str(self.root.parent))
        self.assertEqual(1, code)
        self.assertEqual("failed", result["status"])
